package com.example.viewmodel

import android.graphics.Bitmap
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.SplitUpAiService
import com.example.data.SplitUpDataSource
import com.example.domain.ActivityEntry
import com.example.domain.AnalyticsEngine
import com.example.domain.ApprovalStatus
import com.example.domain.CurrencyCode
import com.example.domain.CurrencyFormatter
import com.example.domain.DebtSimplifier
import com.example.domain.EntitlementPlan
import com.example.domain.ExpenseCategory
import com.example.domain.ExpenseGroup
import com.example.domain.ExpenseRecord
import com.example.domain.FinancialEngine
import com.example.domain.GroupType
import com.example.domain.NaturalExpenseDraft
import com.example.domain.ReceiptExtractionDraft
import com.example.domain.SettlementMethod
import com.example.domain.SettlementRecord
import com.example.domain.SettlementStatus
import com.example.domain.SettlementSuggestion
import com.example.domain.SpendingSummary
import com.example.domain.SplitMethod
import com.example.domain.ThemeMode
import com.example.domain.UserProfile
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.content
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private const val VM_TAG = "SplitUpViewModel"

sealed interface AiTaskState<out T> {
    data object Idle : AiTaskState<Nothing>
    data object Loading : AiTaskState<Nothing>
    data class Success<T>(val data: T) : AiTaskState<T>
    data class Error(val message: String) : AiTaskState<Nothing>
}

data class AssistantMessage(
    val id: String,
    val fromUser: Boolean,
    val text: String,
    val streaming: Boolean = false
)

data class SplitUpUiState(
    val loading: Boolean = true,
    val demoMode: Boolean = false,
    val profile: UserProfile = UserProfile(),
    val groups: List<ExpenseGroup> = emptyList(),
    val expenses: List<ExpenseRecord> = emptyList(),
    val settlements: List<SettlementRecord> = emptyList(),
    val activities: List<ActivityEntry> = emptyList(),
    val summary: SpendingSummary = SpendingSummary(
        currency = CurrencyCode.INR,
        totalOwedToYouMinor = 0L,
        totalYouOweMinor = 0L,
        netBalanceMinor = 0L,
        monthlyPersonalShareMinor = 0L,
        monthlyUpfrontPaidMinor = 0L,
        averageDailyMinor = 0L,
        categoryBreakdowns = emptyList(),
        monthlyPoints = emptyList(),
        recurringMonthlyMinor = 0L
    ),
    val allSuggestions: List<SettlementSuggestion> = emptyList(),
    val frequentContacts: List<String> = emptyList(),
    val errorMessage: String? = null,
    val bannerMessage: String? = null,
    val lastDeletedExpense: ExpenseRecord? = null
)

class SplitUpViewModel(
    private val repository: SplitUpDataSource,
    private val aiService: SplitUpAiService,
    defaultDisplayName: String
) : ViewModel() {

    private val _bannerMessage = MutableStateFlow<String?>(null)
    private val _streamError = MutableStateFlow<String?>(null)
    private val _lastDeletedExpense = MutableStateFlow<ExpenseRecord?>(null)

    private val _receiptState = MutableStateFlow<AiTaskState<ReceiptExtractionDraft>>(AiTaskState.Idle)
    val receiptState: StateFlow<AiTaskState<ReceiptExtractionDraft>> = _receiptState.asStateFlow()

    private val _naturalDraftState = MutableStateFlow<AiTaskState<NaturalExpenseDraft>>(AiTaskState.Idle)
    val naturalDraftState: StateFlow<AiTaskState<NaturalExpenseDraft>> = _naturalDraftState.asStateFlow()

    private val _assistantMessages = MutableStateFlow<List<AssistantMessage>>(emptyList())
    val assistantMessages: StateFlow<List<AssistantMessage>> = _assistantMessages.asStateFlow()

    private val _assistantLoading = MutableStateFlow(false)
    val assistantLoading: StateFlow<Boolean> = _assistantLoading.asStateFlow()

    private val _assistantError = MutableStateFlow<String?>(null)
    val assistantError: StateFlow<String?> = _assistantError.asStateFlow()

    private val assistantHistory = mutableListOf<Content>()

    val currentEntitlement = EntitlementPlan(
        tierName = "Free",
        monthlyReceiptScansIncluded = 15,
        voiceEntryEnabled = true,
        pdfExportEnabled = true,
        advancedAnalyticsEnabled = true
    )

    init {
        viewModelScope.launch {
            repository.ensureProfileInitialized(defaultDisplayName)
        }
    }

    private val baseDataFlow = combine(
        repository.observeProfile(),
        repository.observeGroups(),
        repository.observeExpenses(),
        repository.observeSettlements(),
        repository.observeActivities()
    ) { profile, groups, expenses, settlements, activities ->
        val prefCurrency = CurrencyCode.safeValueOf(profile.preferredCurrency)
        val summary = AnalyticsEngine.computeSpendingSummary(expenses, settlements, prefCurrency)

        // Compute settlement suggestions across all active groups using each group's simplifyDebts setting
        val groupMap = groups.associateBy { it.id }
        val groupedExpenses = expenses.groupBy { it.groupId }
        val groupedSettlements = settlements.groupBy { it.groupId }
        val suggestions = mutableListOf<SettlementSuggestion>()

        val allGroupIds = (groupedExpenses.keys + groupedSettlements.keys).filter { it.isNotBlank() }.distinct()
        for (gid in allGroupIds) {
            val grp = groupMap[gid]
            val grpExp = groupedExpenses[gid].orEmpty()
            val grpSet = groupedSettlements[gid].orEmpty()
            val simplify = grp?.simplifyDebts ?: true
            val grpName = grp?.name ?: grpExp.firstOrNull()?.groupName ?: "Group"
            val list = if (simplify) {
                DebtSimplifier.simplifyDebts(grpExp, grpSet, gid, grpName)
            } else {
                DebtSimplifier.computeDirectPairwiseDebts(grpExp, grpSet, gid, grpName)
            }
            suggestions.addAll(list)
        }

        // Also include non-group shared expenses
        val ungroupedShared = groupedExpenses[""].orEmpty().filter {
            SplitMethod.safeValueOf(it.splitMethod) != SplitMethod.PERSONAL
        }
        if (ungroupedShared.isNotEmpty()) {
            suggestions.addAll(
                DebtSimplifier.simplifyDebts(ungroupedShared, groupedSettlements[""].orEmpty(), "", "Direct")
            )
        }

        val contacts = (groups.flatMap { it.memberNames } +
            expenses.flatMap { it.sharesMap.keys + it.payersMap.keys })
            .map { it.trim() }
            .filter { it.isNotEmpty() && !it.equals("You", ignoreCase = true) }
            .groupingBy { it }
            .eachCount()
            .entries
            .sortedByDescending { it.value }
            .map { it.key }
            .take(12)

        SplitUpUiState(
            loading = false,
            demoMode = repository.isDemoMode,
            profile = profile,
            groups = groups,
            expenses = expenses,
            settlements = settlements,
            activities = activities,
            summary = summary,
            allSuggestions = suggestions,
            frequentContacts = contacts
        )
    }.catch { error ->
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val root = firestoreError ?: error
        Log.e(VM_TAG, "Error observing SplitUp data", root)
        _streamError.value = root.message ?: "Unable to sync financial data."
        emit(SplitUpUiState(loading = false, demoMode = repository.isDemoMode, errorMessage = _streamError.value))
    }

    val uiState: StateFlow<SplitUpUiState> = combine(
        baseDataFlow,
        _bannerMessage,
        _streamError,
        _lastDeletedExpense
    ) { base, banner, err, deleted ->
        base.copy(
            bannerMessage = banner,
            errorMessage = base.errorMessage ?: err,
            lastDeletedExpense = deleted
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = SplitUpUiState(loading = true, demoMode = repository.isDemoMode)
    )

    fun clearBanner() {
        _bannerMessage.value = null
    }

    fun clearError() {
        _streamError.value = null
    }

    fun togglePrivacyMode() {
        val p = uiState.value.profile
        viewModelScope.launch {
            repository.updateProfile(
                displayName = p.displayName,
                preferredCurrency = CurrencyCode.safeValueOf(p.preferredCurrency),
                upiId = p.upiId,
                monthlyBudgetMinor = p.monthlyBudgetMinor,
                privacyEnabled = !p.privacyEnabled,
                darkThemeMode = ThemeMode.safeValueOf(p.darkThemeMode),
                aiConsentGranted = p.aiConsentGranted
            )
        }
    }

    fun updateProfileSettings(
        displayName: String,
        preferredCurrency: CurrencyCode,
        upiId: String?,
        monthlyBudgetMinor: Long,
        darkThemeMode: ThemeMode,
        aiConsentGranted: Boolean
    ) {
        val p = uiState.value.profile
        viewModelScope.launch {
            val res = repository.updateProfile(
                displayName = displayName,
                preferredCurrency = preferredCurrency,
                upiId = upiId,
                monthlyBudgetMinor = monthlyBudgetMinor,
                privacyEnabled = p.privacyEnabled,
                darkThemeMode = darkThemeMode,
                aiConsentGranted = aiConsentGranted
            )
            if (res.isSuccess) {
                _bannerMessage.value = "Preferences saved"
            } else {
                _streamError.value = res.exceptionOrNull()?.localizedMessage ?: "Could not save profile"
            }
        }
    }

    fun grantAiConsent(granted: Boolean) {
        val p = uiState.value.profile
        viewModelScope.launch {
            repository.updateProfile(
                displayName = p.displayName,
                preferredCurrency = CurrencyCode.safeValueOf(p.preferredCurrency),
                upiId = p.upiId,
                monthlyBudgetMinor = p.monthlyBudgetMinor,
                privacyEnabled = p.privacyEnabled,
                darkThemeMode = ThemeMode.safeValueOf(p.darkThemeMode),
                aiConsentGranted = granted
            )
        }
    }

    fun createGroup(
        name: String,
        type: GroupType,
        currency: CurrencyCode,
        members: List<String>,
        budgetMinor: Long,
        simplifyDebts: Boolean,
        destination: String?,
        tripStart: String?,
        tripEnd: String?,
        onCreated: (String) -> Unit = {}
    ) {
        viewModelScope.launch {
            val cleanMembers = (listOf("You") + members).map { it.trim() }.filter { it.isNotEmpty() }.distinct()
            val grp = ExpenseGroup(
                name = name.trim(),
                groupType = type.name,
                currency = currency.name,
                memberNames = cleanMembers,
                simplifyDebts = simplifyDebts,
                budgetMinor = budgetMinor.coerceAtLeast(0L),
                destination = destination?.trim()?.ifEmpty { null },
                tripStartLabel = tripStart?.trim()?.ifEmpty { null },
                tripEndLabel = tripEnd?.trim()?.ifEmpty { null },
                archived = false
            )
            val res = repository.createGroup(grp)
            res.onSuccess { id ->
                _bannerMessage.value = "Created group \"$name\""
                onCreated(id)
            }.onFailure {
                _streamError.value = it.localizedMessage ?: "Failed to create group"
            }
        }
    }

    fun addMemberToGroup(group: ExpenseGroup, newMemberName: String) {
        val clean = newMemberName.trim()
        if (clean.isEmpty() || group.memberNames.any { it.equals(clean, ignoreCase = true) }) return
        viewModelScope.launch {
            val res = repository.updateGroup(group.copy(memberNames = group.memberNames + clean))
            if (res.isSuccess) _bannerMessage.value = "Added $clean to ${group.name}"
            else _streamError.value = res.exceptionOrNull()?.localizedMessage ?: "Failed to add member"
        }
    }

    fun toggleGroupSimplifyDebts(groupId: String, enabled: Boolean) {
        viewModelScope.launch {
            repository.toggleGroupSimplifyDebts(groupId, enabled)
        }
    }

    fun setGroupArchived(groupId: String, archived: Boolean) {
        viewModelScope.launch {
            val res = repository.setGroupArchived(groupId, archived)
            if (res.isSuccess) {
                _bannerMessage.value = if (archived) "Group archived" else "Group restored"
            }
        }
    }

    fun checkDuplicateExpense(title: String, amountMinor: Long, epochMillis: Long): ExpenseRecord? =
        AnalyticsEngine.findPotentialDuplicate(uiState.value.expenses, title, amountMinor, epochMillis)

    fun suggestCategoryForTitle(title: String): ExpenseCategory =
        AnalyticsEngine.suggestCategory(title, uiState.value.expenses)

    fun saveExpense(expense: ExpenseRecord, onSaved: () -> Unit = {}) {
        val validationError = FinancialEngine.validatePayersAndShares(
            totalMinor = expense.amountMinor,
            payers = expense.payersMap,
            shares = expense.sharesMap
        )
        if (validationError != null) {
            _streamError.value = validationError
            return
        }
        viewModelScope.launch {
            val res = if (expense.id.isBlank()) {
                repository.addExpense(expense).map { Unit }
            } else {
                repository.updateExpense(expense)
            }
            res.onSuccess {
                _bannerMessage.value = if (expense.id.isBlank()) "Expense saved" else "Expense updated"
                onSaved()
            }.onFailure {
                _streamError.value = it.localizedMessage ?: "Could not save expense"
            }
        }
    }

    fun updateExpenseApproval(expenseId: String, status: ApprovalStatus, disputeNote: String?) {
        viewModelScope.launch {
            val res = repository.updateExpenseApproval(expenseId, status, disputeNote)
            if (res.isSuccess) {
                _bannerMessage.value = when (status) {
                    ApprovalStatus.APPROVED -> "Expense approved"
                    ApprovalStatus.DISPUTED -> "Expense flagged for review"
                    ApprovalStatus.PENDING -> "Marked pending review"
                }
            } else {
                _streamError.value = res.exceptionOrNull()?.localizedMessage ?: "Update failed"
            }
        }
    }

    fun deleteExpenseWithUndo(expense: ExpenseRecord) {
        viewModelScope.launch {
            val res = repository.deleteExpense(expense)
            if (res.isSuccess) {
                _lastDeletedExpense.value = expense
                _bannerMessage.value = "Removed \"${expense.title}\""
            } else {
                _streamError.value = res.exceptionOrNull()?.localizedMessage ?: "Could not delete expense"
            }
        }
    }

    fun undoLastDelete() {
        val deleted = _lastDeletedExpense.value ?: return
        _lastDeletedExpense.value = null
        saveExpense(deleted.copy(id = ""))
    }

    fun dismissUndo() {
        _lastDeletedExpense.value = null
    }

    fun recordSettlement(
        groupId: String,
        groupName: String,
        fromMember: String,
        toMember: String,
        amountMinor: Long,
        currency: CurrencyCode,
        method: SettlementMethod,
        upiId: String?,
        status: SettlementStatus,
        note: String,
        onComplete: () -> Unit = {}
    ) {
        viewModelScope.launch {
            val res = repository.createSettlement(
                SettlementRecord(
                    groupId = groupId,
                    groupName = groupName,
                    fromMember = fromMember,
                    toMember = toMember,
                    amountMinor = amountMinor,
                    currency = currency.name,
                    paymentMethod = method.name,
                    upiId = upiId,
                    status = status.name,
                    note = note
                )
            )
            res.onSuccess {
                _bannerMessage.value = "${status.label}: ${CurrencyFormatter.formatMinor(amountMinor, currency)}"
                onComplete()
            }.onFailure {
                _streamError.value = it.localizedMessage ?: "Could not record settlement"
            }
        }
    }

    fun advanceSettlementStatus(settlement: SettlementRecord, newStatus: SettlementStatus, note: String) {
        viewModelScope.launch {
            val res = repository.updateSettlementStatus(settlement.id, newStatus, note)
            if (res.isSuccess) {
                _bannerMessage.value = "Settlement updated: ${newStatus.label}"
            } else {
                _streamError.value = res.exceptionOrNull()?.localizedMessage ?: "Could not update settlement"
            }
        }
    }

    // --- UPI Deep Link Builder (never assumes completion on app launch) ---
    fun buildUpiPaymentUri(
        payeeUpiId: String,
        payeeName: String,
        amountMinor: Long,
        note: String
    ): Uri {
        val majorAmount = String.format(Locale.US, "%.2f", amountMinor.toDouble() / 100.0)
        return Uri.Builder()
            .scheme("upi")
            .authority("pay")
            .appendQueryParameter("pa", payeeUpiId.trim())
            .appendQueryParameter("pn", payeeName.trim().ifBlank { "SplitUp User" })
            .appendQueryParameter("am", majorAmount)
            .appendQueryParameter("cu", "INR")
            .appendQueryParameter("tn", note.trim().ifBlank { "SplitUp settlement" }.take(50))
            .build()
    }

    // --- AI Receipt Scanner ---
    fun scanReceiptImage(bitmap: Bitmap, groupMembers: List<String>) {
        viewModelScope.launch {
            _receiptState.value = AiTaskState.Loading
            try {
                val prefCurrency = CurrencyCode.safeValueOf(uiState.value.profile.preferredCurrency)
                val draft = aiService.scanReceipt(bitmap, groupMembers, prefCurrency)
                _receiptState.value = AiTaskState.Success(draft)
            } catch (e: TimeoutCancellationException) {
                Log.e(VM_TAG, "Receipt scan timed out", e)
                _receiptState.value = AiTaskState.Error("Receipt scan timed out. Try a clearer crop or enter items manually.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(VM_TAG, "Receipt scan failed", e)
                _receiptState.value = AiTaskState.Error(e.localizedMessage ?: "Receipt scanning failed. Use manual entry instead.")
            }
        }
    }

    fun resetReceiptScan() {
        _receiptState.value = AiTaskState.Idle
    }

    // --- AI Natural Language / Voice Expense Parsing ---
    fun parseNaturalExpenseInput(input: String) {
        if (input.isBlank()) return
        viewModelScope.launch {
            _naturalDraftState.value = AiTaskState.Loading
            try {
                val groupNames = uiState.value.groups.filter { !it.archived }.map { it.name }
                val prefCurrency = CurrencyCode.safeValueOf(uiState.value.profile.preferredCurrency)
                val draft = aiService.parseNaturalExpense(input.trim(), groupNames, prefCurrency)
                _naturalDraftState.value = AiTaskState.Success(draft)
            } catch (e: TimeoutCancellationException) {
                Log.e(VM_TAG, "Natural expense parse timed out", e)
                _naturalDraftState.value = AiTaskState.Error("Parsing timed out. You can still enter the expense manually.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(VM_TAG, "Natural expense parse failed", e)
                _naturalDraftState.value = AiTaskState.Error(e.localizedMessage ?: "Could not parse input.")
            }
        }
    }

    fun resetNaturalDraft() {
        _naturalDraftState.value = AiTaskState.Idle
    }

    // --- Grounded AI Financial Assistant ---
    fun askFinancialAssistant(question: String) {
        val trimmed = question.trim()
        if (trimmed.isEmpty()) return
        if (!uiState.value.profile.aiConsentGranted) {
            _assistantError.value = "Please grant permission to share your financial summary with the AI assistant first."
            return
        }

        val userMsgId = "u_${System.currentTimeMillis()}"
        val botMsgId = "a_${System.currentTimeMillis() + 1}"
        _assistantError.value = null
        _assistantLoading.value = true
        _assistantMessages.update {
            it + AssistantMessage(userMsgId, fromUser = true, text = trimmed) +
                AssistantMessage(botMsgId, fromUser = false, text = "", streaming = true)
        }

        val verifiedContext = buildDeterministicLedgerContext(uiState.value)

        viewModelScope.launch {
            try {
                val reply = aiService.askFinancialAssistantStream(
                    question = trimmed,
                    verifiedLedgerSnapshot = verifiedContext,
                    chatHistory = assistantHistory.toList()
                ) { partial ->
                    _assistantMessages.update { msgs ->
                        msgs.map { m -> if (m.id == botMsgId) m.copy(text = partial, streaming = true) else m }
                    }
                }
                if (reply.isNotBlank()) {
                    assistantHistory.add(content("user") { text(trimmed) })
                    assistantHistory.add(content("model") { text(reply) })
                    _assistantMessages.update { msgs ->
                        msgs.map { m -> if (m.id == botMsgId) m.copy(text = reply, streaming = false) else m }
                    }
                } else {
                    _assistantError.value = "Assistant returned an empty response."
                    _assistantMessages.update { msgs -> msgs.filterNot { it.id == botMsgId } }
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(VM_TAG, "Assistant timed out", e)
                _assistantError.value = "Assistant timed out. Please try again."
                _assistantMessages.update { msgs -> msgs.filterNot { it.id == botMsgId } }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(VM_TAG, "Assistant failed", e)
                _assistantError.value = e.localizedMessage ?: "Assistant failed to respond."
                _assistantMessages.update { msgs -> msgs.filterNot { it.id == botMsgId } }
            } finally {
                _assistantLoading.value = false
            }
        }
    }

    private fun buildDeterministicLedgerContext(state: SplitUpUiState): String {
        val curr = state.summary.currency
        val fmt = { minor: Long -> CurrencyFormatter.formatMinor(minor, curr) }
        val cats = state.summary.categoryBreakdowns.joinToString("; ") {
            "${it.category.label}: ${fmt(it.amountMinor)} (${(it.sharePercent * 100).toInt()}%)"
        }.ifBlank { "No expenses this month" }
        val groupTotals = state.groups.filter { !it.archived }.joinToString("; ") { grp ->
            val grpExp = state.expenses.filter { it.groupId == grp.id }
            val total = grpExp.sumOf { it.amountMinor }
            val grpCurr = CurrencyCode.safeValueOf(grp.currency)
            "${grp.name} (${grp.groupType}): total ${CurrencyFormatter.formatMinor(total, grpCurr)}, ${grpExp.size} expenses"
        }.ifBlank { "No active groups" }
        val debts = state.allSuggestions.joinToString("; ") { s ->
            "${s.fromMember} owes ${s.toMember} ${CurrencyFormatter.formatMinor(s.amountMinor, s.currency)} (${s.groupName})"
        }.ifBlank { "All settled up" }

        return """
            Preferred Currency: ${curr.name}
            Total Owed To User: ${fmt(state.summary.totalOwedToYouMinor)}
            Total User Owes: ${fmt(state.summary.totalYouOweMinor)}
            Overall Net Balance: ${fmt(state.summary.netBalanceMinor)}
            Monthly Personal Share (actual spend): ${fmt(state.summary.monthlyPersonalShareMinor)}
            Monthly Upfront Paid (out of pocket): ${fmt(state.summary.monthlyUpfrontPaidMinor)}
            Monthly Budget Limit: ${fmt(state.profile.monthlyBudgetMinor)}
            Average Daily Spend: ${fmt(state.summary.averageDailyMinor)}
            Monthly Recurring Commitments: ${fmt(state.summary.recurringMonthlyMinor)}
            This Month By Category: $cats
            Active Groups: $groupTotals
            Outstanding Simplified Settlements: $debts
        """.trimIndent()
    }

    // --- Export Generators (CSV & Shareable Text Report) ---
    fun buildCsvExport(): String {
        val state = uiState.value
        val dateFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val sb = StringBuilder()
        sb.appendLine("Date,Title,Group,Category,SplitMethod,Currency,TotalAmount,YourPaid,YourShare,Status,Notes")
        state.expenses.forEach { exp ->
            val curr = CurrencyCode.safeValueOf(exp.currency)
            val date = dateFmt.format(Date(exp.expenseEpochMillis))
            val total = CurrencyFormatter.minorToEditableMajor(exp.amountMinor, curr)
            val paid = CurrencyFormatter.minorToEditableMajor(exp.payersMap["You"] ?: 0L, curr)
            val share = CurrencyFormatter.minorToEditableMajor(exp.sharesMap["You"] ?: 0L, curr)
            fun csv(v: String) = "\"${v.replace("\"", "\"\"")}\""
            sb.appendLine(
                listOf(
                    date, csv(exp.title), csv(exp.groupName), exp.category,
                    exp.splitMethod, exp.currency, total, paid, share, exp.approvalStatus, csv(exp.notes)
                ).joinToString(",")
            )
        }
        return sb.toString()
    }

    fun buildGroupRecapShareText(group: ExpenseGroup): String {
        val state = uiState.value
        val curr = CurrencyCode.safeValueOf(group.currency)
        val grpExpenses = state.expenses.filter { it.groupId == group.id }
        val grpSettlements = state.settlements.filter { it.groupId == group.id }
        val total = grpExpenses.sumOf { it.amountMinor }
        val perPerson = if (group.memberNames.isNotEmpty()) total / group.memberNames.size else total
        val suggestions = if (group.simplifyDebts) {
            DebtSimplifier.simplifyDebts(grpExpenses, grpSettlements, group.id, group.name)
        } else {
            DebtSimplifier.computeDirectPairwiseDebts(grpExpenses, grpSettlements, group.id, group.name)
        }

        return buildString {
            appendLine("SPLITUP RECAP — ${group.name.uppercase(Locale.getDefault())}")
            if (!group.destination.isNullOrBlank()) appendLine("Destination: ${group.destination}")
            appendLine("Total Spend: ${CurrencyFormatter.formatMinor(total, curr)} (${grpExpenses.size} expenses)")
            appendLine("Average Per Person: ${CurrencyFormatter.formatMinor(perPerson, curr)}")
            appendLine()
            appendLine("Settlement Instructions:")
            if (suggestions.isEmpty()) {
                appendLine("All balances are settled.")
            } else {
                suggestions.forEach { s ->
                    appendLine("• ${s.fromMember} pays ${s.toMember} ${CurrencyFormatter.formatMinor(s.amountMinor, s.currency)}")
                }
            }
            appendLine()
            append("Generated with SplitUp — Split expenses, not friendships.")
        }
    }
}
