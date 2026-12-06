package com.example.data

import android.content.Context
import com.example.R
import com.example.domain.ActivityEntry
import com.example.domain.ActivityType
import com.example.domain.ApprovalStatus
import com.example.domain.CurrencyCode
import com.example.domain.CurrencyFormatter
import com.example.domain.ExchangeRateSource
import com.example.domain.ExpenseCategory
import com.example.domain.ExpenseGroup
import com.example.domain.ExpenseRecord
import com.example.domain.GroupType
import com.example.domain.RecurrenceRule
import com.example.domain.SettlementMethod
import com.example.domain.SettlementRecord
import com.example.domain.SettlementStatus
import com.example.domain.SplitMethod
import com.example.domain.ThemeMode
import com.example.domain.UserProfile
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.tasks.await
import java.util.UUID

interface SplitUpDataSource {
    val isDemoMode: Boolean
    fun observeProfile(): Flow<UserProfile>
    fun observeGroups(): Flow<List<ExpenseGroup>>
    fun observeExpenses(): Flow<List<ExpenseRecord>>
    fun observeSettlements(): Flow<List<SettlementRecord>>
    fun observeActivities(): Flow<List<ActivityEntry>>

    suspend fun ensureProfileInitialized(defaultDisplayName: String): Result<Unit>
    suspend fun updateProfile(
        displayName: String,
        preferredCurrency: CurrencyCode,
        upiId: String?,
        monthlyBudgetMinor: Long,
        privacyEnabled: Boolean,
        darkThemeMode: ThemeMode,
        aiConsentGranted: Boolean
    ): Result<Unit>

    suspend fun createGroup(group: ExpenseGroup): Result<String>
    suspend fun updateGroup(group: ExpenseGroup): Result<Unit>
    suspend fun toggleGroupSimplifyDebts(groupId: String, simplifyDebts: Boolean): Result<Unit>
    suspend fun setGroupArchived(groupId: String, archived: Boolean): Result<Unit>

    suspend fun addExpense(expense: ExpenseRecord): Result<String>
    suspend fun updateExpense(expense: ExpenseRecord): Result<Unit>
    suspend fun updateExpenseApproval(expenseId: String, status: ApprovalStatus, disputeNote: String?): Result<Unit>
    suspend fun deleteExpense(expense: ExpenseRecord): Result<Unit>

    suspend fun createSettlement(settlement: SettlementRecord): Result<String>
    suspend fun updateSettlementStatus(settlementId: String, status: SettlementStatus, note: String): Result<Unit>
}

/**
 * Production Firestore repository backed by the provisioned named database (`R.string.firestore_database_id`).
 * Enforces all zero-trust security invariants, server timestamps, and structured error handling.
 */
class FirestoreSplitUpRepository(private val db: FirebaseFirestore) : SplitUpDataSource {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    override val isDemoMode: Boolean = false
    private val auth = Firebase.auth

    private fun requireUserId(): String {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank()) {
            throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
        }
        return uid
    }

    private fun userDoc(uid: String) = db.collection("users").document(uid)

    override fun observeProfile(): Flow<UserProfile> = flow {
        val uid = requireUserId()
        val path = "users/$uid"
        emitAll(
            userDoc(uid).snapshots()
                .map { snapshot ->
                    snapshot.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        ?: UserProfile(
                            id = uid,
                            userId = uid,
                            displayName = auth.currentUser?.displayName?.take(80)?.ifBlank { "You" } ?: "You"
                        )
                }
                .catch { error -> handleStreamError(error, uid, OperationType.GET, path) }
        )
    }

    override fun observeGroups(): Flow<List<ExpenseGroup>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/groups"
        emitAll(
            userDoc(uid).collection("groups")
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snap -> snap.toObjects(ExpenseGroup::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error -> handleStreamError(error, uid, OperationType.LIST, path) }
        )
    }

    override fun observeExpenses(): Flow<List<ExpenseRecord>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/expenses"
        emitAll(
            userDoc(uid).collection("expenses")
                .orderBy("expenseEpochMillis", Query.Direction.DESCENDING)
                .limit(250)
                .snapshots()
                .map { snap -> snap.toObjects(ExpenseRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error -> handleStreamError(error, uid, OperationType.LIST, path) }
        )
    }

    override fun observeSettlements(): Flow<List<SettlementRecord>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/settlements"
        emitAll(
            userDoc(uid).collection("settlements")
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .limit(150)
                .snapshots()
                .map { snap -> snap.toObjects(SettlementRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error -> handleStreamError(error, uid, OperationType.LIST, path) }
        )
    }

    override fun observeActivities(): Flow<List<ActivityEntry>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/activities"
        emitAll(
            userDoc(uid).collection("activities")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(100)
                .snapshots()
                .map { snap -> snap.toObjects(ActivityEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error -> handleStreamError(error, uid, OperationType.LIST, path) }
        )
    }

    private fun handleStreamError(error: Throwable, uid: String, op: OperationType, path: String): Nothing {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, op, path)
        }
        throw error
    }

    override suspend fun ensureProfileInitialized(defaultDisplayName: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid)
            docPath = ref.path
            val existing = ref.get().await()
            if (!existing.exists()) {
                val safeName = defaultDisplayName.trim().ifBlank { "You" }.take(80)
                val payload = mapOf<String, Any?>(
                    "userId" to uid,
                    "displayName" to safeName,
                    "preferredCurrency" to CurrencyCode.INR.name,
                    "monthlyBudgetMinor" to 3500000L,
                    "privacyEnabled" to false,
                    "darkThemeMode" to ThemeMode.SYSTEM.name,
                    "aiConsentGranted" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                ref.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun updateProfile(
        displayName: String,
        preferredCurrency: CurrencyCode,
        upiId: String?,
        monthlyBudgetMinor: Long,
        privacyEnabled: Boolean,
        darkThemeMode: ThemeMode,
        aiConsentGranted: Boolean
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid)
            docPath = ref.path
            val safeName = displayName.trim().ifBlank { "You" }.take(80)
            val safeBudget = monthlyBudgetMinor.coerceIn(0L, 100_000_000_000L)
            val cleanUpi = upiId?.trim()?.take(80)?.ifEmpty { null }
            val existing = ref.get().await()
            if (!existing.exists()) {
                val payload = mapOf<String, Any?>(
                    "userId" to uid,
                    "displayName" to safeName,
                    "preferredCurrency" to preferredCurrency.name,
                    "upiId" to cleanUpi,
                    "monthlyBudgetMinor" to safeBudget,
                    "privacyEnabled" to privacyEnabled,
                    "darkThemeMode" to darkThemeMode.name,
                    "aiConsentGranted" to aiConsentGranted,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                ref.set(payload).await()
            } else {
                val updates = mutableMapOf<String, Any?>(
                    "displayName" to safeName,
                    "preferredCurrency" to preferredCurrency.name,
                    "monthlyBudgetMinor" to safeBudget,
                    "privacyEnabled" to privacyEnabled,
                    "darkThemeMode" to darkThemeMode.name,
                    "aiConsentGranted" to aiConsentGranted,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                updates["upiId"] = cleanUpi
                ref.update(updates).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun createGroup(group: ExpenseGroup): Result<String> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/groups"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid).collection("groups").document()
            docPath = ref.path
            val cleanName = group.name.trim().ifBlank { "Untitled Group" }.take(80)
            val members = group.memberNames
                .map { it.trim().take(80) }
                .filter { it.isNotEmpty() }
                .distinct()
                .ifEmpty { listOf("You") }
                .take(30)
            val payload = mapOf<String, Any?>(
                "userId" to uid,
                "name" to cleanName,
                "groupType" to GroupType.safeValueOf(group.groupType).name,
                "currency" to CurrencyCode.safeValueOf(group.currency).name,
                "memberNames" to members,
                "simplifyDebts" to group.simplifyDebts,
                "budgetMinor" to group.budgetMinor.coerceIn(0L, 100_000_000_000L),
                "destination" to group.destination?.trim()?.take(80)?.ifEmpty { null },
                "tripStartLabel" to group.tripStartLabel?.trim()?.take(30)?.ifEmpty { null },
                "tripEndLabel" to group.tripEndLabel?.trim()?.take(30)?.ifEmpty { null },
                "archived" to false,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            ref.set(payload).await()

            logActivity(
                uid = uid,
                type = ActivityType.GROUP_CREATED,
                title = "Created $cleanName",
                subtitle = "${members.size} members • ${GroupType.safeValueOf(group.groupType).label}",
                groupId = ref.id,
                amountMinor = 0L,
                currency = CurrencyCode.safeValueOf(group.currency)
            )
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun updateGroup(group: ExpenseGroup): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/groups/${group.id}"
        return try {
            val uid = requireUserId()
            require(group.id.isNotBlank()) { "Group ID must not be blank" }
            val ref = userDoc(uid).collection("groups").document(group.id)
            docPath = ref.path
            val members = group.memberNames
                .map { it.trim().take(80) }
                .filter { it.isNotEmpty() }
                .distinct()
                .ifEmpty { listOf("You") }
                .take(30)
            val updates = mapOf<String, Any?>(
                "name" to group.name.trim().ifBlank { "Untitled Group" }.take(80),
                "groupType" to GroupType.safeValueOf(group.groupType).name,
                "currency" to CurrencyCode.safeValueOf(group.currency).name,
                "memberNames" to members,
                "simplifyDebts" to group.simplifyDebts,
                "budgetMinor" to group.budgetMinor.coerceIn(0L, 100_000_000_000L),
                "destination" to group.destination?.trim()?.take(80)?.ifEmpty { null },
                "tripStartLabel" to group.tripStartLabel?.trim()?.take(30)?.ifEmpty { null },
                "tripEndLabel" to group.tripEndLabel?.trim()?.take(30)?.ifEmpty { null },
                "archived" to group.archived,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            ref.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun toggleGroupSimplifyDebts(groupId: String, simplifyDebts: Boolean): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/groups/$groupId"
        return try {
            val uid = requireUserId()
            require(groupId.isNotBlank())
            val ref = userDoc(uid).collection("groups").document(groupId)
            docPath = ref.path
            ref.update(mapOf("simplifyDebts" to simplifyDebts, "updatedAt" to FieldValue.serverTimestamp())).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun setGroupArchived(groupId: String, archived: Boolean): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/groups/$groupId"
        return try {
            val uid = requireUserId()
            require(groupId.isNotBlank())
            val ref = userDoc(uid).collection("groups").document(groupId)
            docPath = ref.path
            ref.update(mapOf("archived" to archived, "updatedAt" to FieldValue.serverTimestamp())).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun addExpense(expense: ExpenseRecord): Result<String> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/expenses"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid).collection("expenses").document()
            docPath = ref.path
            val safeTitle = expense.title.trim().ifBlank { "Expense" }.take(120)
            val safeCurrency = CurrencyCode.safeValueOf(expense.currency)
            val safeAmount = expense.amountMinor.coerceIn(1L, 100_000_000_000L)
            val safePayers = expense.payersMap.ifEmpty { mapOf("You" to safeAmount) }
            val safeShares = expense.sharesMap.ifEmpty { mapOf("You" to safeAmount) }

            val payload = mapOf<String, Any?>(
                "userId" to uid,
                "groupId" to expense.groupId.take(128),
                "groupName" to expense.groupName.trim().ifBlank { "Personal" }.take(80),
                "title" to safeTitle,
                "category" to ExpenseCategory.safeValueOf(expense.category).name,
                "amountMinor" to safeAmount,
                "currency" to safeCurrency.name,
                "exchangeRateMillis" to expense.exchangeRateMillis.coerceIn(1L, 100_000_000L),
                "exchangeRateSource" to ExchangeRateSource.safeValueOf(expense.exchangeRateSource).name,
                "splitMethod" to SplitMethod.safeValueOf(expense.splitMethod).name,
                "payersMap" to safePayers,
                "sharesMap" to safeShares,
                "notes" to expense.notes.trim().take(400),
                "locationLabel" to expense.locationLabel?.trim()?.take(100)?.ifEmpty { null },
                "merchantName" to expense.merchantName?.trim()?.take(100)?.ifEmpty { null },
                "recurrence" to RecurrenceRule.safeValueOf(expense.recurrence).name,
                "approvalStatus" to ApprovalStatus.safeValueOf(expense.approvalStatus).name,
                "disputeNote" to expense.disputeNote?.trim()?.take(300)?.ifEmpty { null },
                "tags" to expense.tags.map { it.trim().take(32) }.filter { it.isNotEmpty() }.take(10),
                "expenseEpochMillis" to expense.expenseEpochMillis.coerceAtLeast(1L),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }

            ref.set(payload).await()
            val payerSummary = safePayers.keys.joinToString(" & ")
            logActivity(
                uid = uid,
                type = ActivityType.EXPENSE_ADDED,
                title = safeTitle,
                subtitle = "$payerSummary paid ${CurrencyFormatter.formatMinor(safeAmount, safeCurrency)} • ${expense.groupName.ifBlank { "Personal" }}",
                groupId = expense.groupId.take(128),
                amountMinor = safeAmount,
                currency = safeCurrency
            )
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun updateExpense(expense: ExpenseRecord): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/expenses/${expense.id}"
        return try {
            val uid = requireUserId()
            require(expense.id.isNotBlank())
            val ref = userDoc(uid).collection("expenses").document(expense.id)
            docPath = ref.path
            val safeTitle = expense.title.trim().ifBlank { "Expense" }.take(120)
            val safeCurrency = CurrencyCode.safeValueOf(expense.currency)
            val safeAmount = expense.amountMinor.coerceIn(1L, 100_000_000_000L)
            val updates = mapOf<String, Any?>(
                "groupId" to expense.groupId.take(128),
                "groupName" to expense.groupName.trim().ifBlank { "Personal" }.take(80),
                "title" to safeTitle,
                "category" to ExpenseCategory.safeValueOf(expense.category).name,
                "amountMinor" to safeAmount,
                "currency" to safeCurrency.name,
                "exchangeRateMillis" to expense.exchangeRateMillis.coerceIn(1L, 100_000_000L),
                "exchangeRateSource" to ExchangeRateSource.safeValueOf(expense.exchangeRateSource).name,
                "splitMethod" to SplitMethod.safeValueOf(expense.splitMethod).name,
                "payersMap" to expense.payersMap.ifEmpty { mapOf("You" to safeAmount) },
                "sharesMap" to expense.sharesMap.ifEmpty { mapOf("You" to safeAmount) },
                "notes" to expense.notes.trim().take(400),
                "locationLabel" to expense.locationLabel?.trim()?.take(100)?.ifEmpty { null },
                "merchantName" to expense.merchantName?.trim()?.take(100)?.ifEmpty { null },
                "recurrence" to RecurrenceRule.safeValueOf(expense.recurrence).name,
                "approvalStatus" to ApprovalStatus.safeValueOf(expense.approvalStatus).name,
                "disputeNote" to expense.disputeNote?.trim()?.take(300)?.ifEmpty { null },
                "tags" to expense.tags.map { it.trim().take(32) }.filter { it.isNotEmpty() }.take(10),
                "expenseEpochMillis" to expense.expenseEpochMillis.coerceAtLeast(1L),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            ref.update(updates).await()
            logActivity(
                uid = uid,
                type = ActivityType.EXPENSE_UPDATED,
                title = "Updated $safeTitle",
                subtitle = "${CurrencyFormatter.formatMinor(safeAmount, safeCurrency)} • ${expense.groupName}",
                groupId = expense.groupId.take(128),
                amountMinor = safeAmount,
                currency = safeCurrency
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun updateExpenseApproval(
        expenseId: String,
        status: ApprovalStatus,
        disputeNote: String?
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/expenses/$expenseId"
        return try {
            val uid = requireUserId()
            require(expenseId.isNotBlank())
            val ref = userDoc(uid).collection("expenses").document(expenseId)
            docPath = ref.path
            val updates = mapOf<String, Any?>(
                "approvalStatus" to status.name,
                "disputeNote" to disputeNote?.trim()?.take(300)?.ifEmpty { null },
                "updatedAt" to FieldValue.serverTimestamp()
            )
            ref.update(updates).await()
            if (status == ApprovalStatus.DISPUTED) {
                logActivity(
                    uid = uid,
                    type = ActivityType.EXPENSE_DISPUTED,
                    title = "Expense flagged for review",
                    subtitle = disputeNote?.take(180).orEmpty().ifBlank { "Correction requested" },
                    groupId = "",
                    amountMinor = 0L,
                    currency = CurrencyCode.INR
                )
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun deleteExpense(expense: ExpenseRecord): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/expenses/${expense.id}"
        return try {
            val uid = requireUserId()
            require(expense.id.isNotBlank())
            val ref = userDoc(uid).collection("expenses").document(expense.id)
            docPath = ref.path
            ref.delete().await()
            val curr = CurrencyCode.safeValueOf(expense.currency)
            logActivity(
                uid = uid,
                type = ActivityType.EXPENSE_DELETED,
                title = "Removed ${expense.title.take(90)}",
                subtitle = CurrencyFormatter.formatMinor(expense.amountMinor, curr),
                groupId = expense.groupId.take(128),
                amountMinor = expense.amountMinor.coerceAtLeast(0L),
                currency = curr
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun createSettlement(settlement: SettlementRecord): Result<String> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/settlements"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid).collection("settlements").document()
            docPath = ref.path
            val safeCurr = CurrencyCode.safeValueOf(settlement.currency)
            val safeAmt = settlement.amountMinor.coerceIn(1L, 100_000_000_000L)
            val status = SettlementStatus.safeValueOf(settlement.status)
            val payload = mapOf<String, Any?>(
                "userId" to uid,
                "groupId" to settlement.groupId.take(128),
                "groupName" to settlement.groupName.trim().take(80),
                "fromMember" to settlement.fromMember.trim().ifBlank { "You" }.take(80),
                "toMember" to settlement.toMember.trim().ifBlank { "Member" }.take(80),
                "amountMinor" to safeAmt,
                "currency" to safeCurr.name,
                "paymentMethod" to SettlementMethod.safeValueOf(settlement.paymentMethod).name,
                "upiId" to settlement.upiId?.trim()?.take(80)?.ifEmpty { null },
                "status" to status.name,
                "note" to settlement.note.trim().take(200),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            ref.set(payload).await()
            logActivity(
                uid = uid,
                type = if (status == SettlementStatus.CONFIRMED) ActivityType.SETTLEMENT_CONFIRMED else ActivityType.SETTLEMENT_INITIATED,
                title = "${settlement.fromMember} → ${settlement.toMember}",
                subtitle = "${CurrencyFormatter.formatMinor(safeAmt, safeCurr)} • ${status.label}",
                groupId = settlement.groupId.take(128),
                amountMinor = safeAmt,
                currency = safeCurr
            )
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun updateSettlementStatus(
        settlementId: String,
        status: SettlementStatus,
        note: String
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/settlements/$settlementId"
        return try {
            val uid = requireUserId()
            require(settlementId.isNotBlank())
            val ref = userDoc(uid).collection("settlements").document(settlementId)
            docPath = ref.path
            ref.update(
                mapOf(
                    "status" to status.name,
                    "note" to note.trim().take(200),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            if (status == SettlementStatus.CONFIRMED) {
                logActivity(
                    uid = uid,
                    type = ActivityType.SETTLEMENT_CONFIRMED,
                    title = "Settlement confirmed",
                    subtitle = note.take(180).ifBlank { "Verified by recipient" },
                    groupId = "",
                    amountMinor = 0L,
                    currency = CurrencyCode.INR
                )
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    private suspend fun logActivity(
        uid: String,
        type: ActivityType,
        title: String,
        subtitle: String,
        groupId: String,
        amountMinor: Long,
        currency: CurrencyCode
    ) {
        try {
            val ref = userDoc(uid).collection("activities").document()
            val payload = mapOf<String, Any>(
                "userId" to uid,
                "activityType" to type.name,
                "title" to title.trim().ifBlank { type.label }.take(120),
                "subtitle" to subtitle.trim().take(200),
                "groupId" to groupId.take(128),
                "amountMinor" to amountMinor.coerceIn(0L, 100_000_000_000L),
                "currency" to currency.name,
                "createdAt" to FieldValue.serverTimestamp()
            )
            ref.set(payload).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "users/$uid/activities")
        }
    }
}

/**
 * Isolated strictly in-memory local Demo Repository used ONLY when the user explicitly taps
 * "Explore Local Demo" before creating an account. Performs ZERO Firestore or Auth calls.
 */
class LocalDemoRepository : SplitUpDataSource {
    override val isDemoMode: Boolean = true

    private val now = System.currentTimeMillis()
    private val dayMs = 86_400_000L

    private val _profile = MutableStateFlow(
        UserProfile(
            id = "demo_user",
            userId = "demo_user",
            displayName = "Demo Account",
            preferredCurrency = CurrencyCode.INR.name,
            upiId = "demo.splitup@okaxis",
            monthlyBudgetMinor = 3500000L,
            privacyEnabled = false,
            darkThemeMode = ThemeMode.SYSTEM.name,
            aiConsentGranted = false,
            createdAt = Timestamp.now(),
            updatedAt = Timestamp.now()
        )
    )

    private val _groups = MutableStateFlow(
        listOf(
            ExpenseGroup(
                id = "demo_trip_goa",
                userId = "demo_user",
                name = "Goa Long Weekend",
                groupType = GroupType.TRIP.name,
                currency = CurrencyCode.INR.name,
                memberNames = listOf("You", "Priyanshu", "Lakshya", "Meera"),
                simplifyDebts = true,
                budgetMinor = 4000000L,
                destination = "Assagao & Anjuna",
                tripStartLabel = "Dec 12",
                tripEndLabel = "Dec 15",
                archived = false,
                createdAt = Timestamp.now(),
                updatedAt = Timestamp.now()
            ),
            ExpenseGroup(
                id = "demo_roommates",
                userId = "demo_user",
                name = "Koramangala 4B",
                groupType = GroupType.ROOMMATE.name,
                currency = CurrencyCode.INR.name,
                memberNames = listOf("You", "Rohan", "Kabir"),
                simplifyDebts = true,
                budgetMinor = 6000000L,
                archived = false,
                createdAt = Timestamp.now(),
                updatedAt = Timestamp.now()
            ),
            ExpenseGroup(
                id = "demo_couple",
                userId = "demo_user",
                name = "You & Ananya",
                groupType = GroupType.COUPLE.name,
                currency = CurrencyCode.INR.name,
                memberNames = listOf("You", "Ananya"),
                simplifyDebts = true,
                budgetMinor = 2500000L,
                archived = false,
                createdAt = Timestamp.now(),
                updatedAt = Timestamp.now()
            )
        )
    )

    private val _expenses = MutableStateFlow(
        listOf(
            ExpenseRecord(
                id = "demo_exp_1",
                userId = "demo_user",
                groupId = "demo_trip_goa",
                groupName = "Goa Long Weekend",
                title = "Thalassa Sunset Dinner",
                category = ExpenseCategory.FOOD.name,
                amountMinor = 480000L,
                currency = CurrencyCode.INR.name,
                splitMethod = SplitMethod.EQUAL.name,
                payersMap = mapOf("You" to 480000L),
                sharesMap = mapOf("You" to 120000L, "Priyanshu" to 120000L, "Lakshya" to 120000L, "Meera" to 120000L),
                notes = "Table by the water, includes service charge",
                merchantName = "Thalassa",
                locationLabel = "Siolim, Goa",
                approvalStatus = ApprovalStatus.APPROVED.name,
                tags = listOf("goa", "dinner"),
                expenseEpochMillis = now - dayMs
            ),
            ExpenseRecord(
                id = "demo_exp_2",
                userId = "demo_user",
                groupId = "demo_trip_goa",
                groupName = "Goa Long Weekend",
                title = "Boutique Villa Stay (3 Nights)",
                category = ExpenseCategory.STAY.name,
                amountMinor = 1800000L,
                currency = CurrencyCode.INR.name,
                splitMethod = SplitMethod.EQUAL.name,
                payersMap = mapOf("Priyanshu" to 1800000L),
                sharesMap = mapOf("You" to 450000L, "Priyanshu" to 450000L, "Lakshya" to 450000L, "Meera" to 450000L),
                notes = "Airbnb confirmation #HM92Q",
                merchantName = "Airbnb",
                approvalStatus = ApprovalStatus.APPROVED.name,
                tags = listOf("stay", "villa"),
                expenseEpochMillis = now - 2 * dayMs
            ),
            ExpenseRecord(
                id = "demo_exp_3",
                userId = "demo_user",
                groupId = "demo_roommates",
                groupName = "Koramangala 4B",
                title = "BESCOM Electricity & ACT Wi-Fi",
                category = ExpenseCategory.UTILITIES.name,
                amountMinor = 360000L,
                currency = CurrencyCode.INR.name,
                splitMethod = SplitMethod.EQUAL.name,
                payersMap = mapOf("You" to 360000L),
                sharesMap = mapOf("You" to 120000L, "Rohan" to 120000L, "Kabir" to 120000L),
                notes = "Monthly recurring household utilities",
                recurrence = RecurrenceRule.MONTHLY.name,
                approvalStatus = ApprovalStatus.APPROVED.name,
                tags = listOf("utilities", "monthly"),
                expenseEpochMillis = now - 3 * dayMs
            ),
            ExpenseRecord(
                id = "demo_exp_4",
                userId = "demo_user",
                groupId = "demo_couple",
                groupName = "You & Ananya",
                title = "Third Wave Specialty Coffee & Brunch",
                category = ExpenseCategory.DATE.name,
                amountMinor = 165000L,
                currency = CurrencyCode.INR.name,
                splitMethod = SplitMethod.PERCENTAGE.name,
                payersMap = mapOf("You" to 165000L),
                sharesMap = mapOf("You" to 99000L, "Ananya" to 66000L),
                notes = "60/40 custom couple split",
                merchantName = "Third Wave Coffee",
                approvalStatus = ApprovalStatus.APPROVED.name,
                tags = listOf("date", "coffee"),
                expenseEpochMillis = now - 4 * dayMs
            ),
            ExpenseRecord(
                id = "demo_exp_5",
                userId = "demo_user",
                groupId = "",
                groupName = "Personal",
                title = "Apple One & Cult.fit Membership",
                category = ExpenseCategory.SUBSCRIPTION.name,
                amountMinor = 219900L,
                currency = CurrencyCode.INR.name,
                splitMethod = SplitMethod.PERSONAL.name,
                payersMap = mapOf("You" to 219900L),
                sharesMap = mapOf("You" to 219900L),
                notes = "Auto-renewing monthly personal subscriptions",
                recurrence = RecurrenceRule.MONTHLY.name,
                approvalStatus = ApprovalStatus.APPROVED.name,
                tags = listOf("personal", "subscription"),
                expenseEpochMillis = now - 5 * dayMs
            )
        )
    )

    private val _settlements = MutableStateFlow(
        listOf(
            SettlementRecord(
                id = "demo_set_1",
                userId = "demo_user",
                groupId = "demo_roommates",
                groupName = "Koramangala 4B",
                fromMember = "Rohan",
                toMember = "You",
                amountMinor = 120000L,
                currency = CurrencyCode.INR.name,
                paymentMethod = SettlementMethod.UPI.name,
                upiId = "demo.splitup@okaxis",
                status = SettlementStatus.AWAITING_CONFIRMATION.name,
                note = "Sent via GPay for electricity bill",
                createdAt = Timestamp.now(),
                updatedAt = Timestamp.now()
            )
        )
    )

    private val _activities = MutableStateFlow(
        listOf(
            ActivityEntry(
                id = "demo_act_1",
                userId = "demo_user",
                activityType = ActivityType.EXPENSE_ADDED.name,
                title = "Thalassa Sunset Dinner",
                subtitle = "You paid ₹4,800.00 • Goa Long Weekend",
                groupId = "demo_trip_goa",
                amountMinor = 480000L,
                currency = CurrencyCode.INR.name,
                createdAt = Timestamp.now()
            ),
            ActivityEntry(
                id = "demo_act_2",
                userId = "demo_user",
                activityType = ActivityType.SETTLEMENT_INITIATED.name,
                title = "Rohan → You",
                subtitle = "₹1,200.00 • Awaiting confirmation",
                groupId = "demo_roommates",
                amountMinor = 120000L,
                currency = CurrencyCode.INR.name,
                createdAt = Timestamp.now()
            ),
            ActivityEntry(
                id = "demo_act_3",
                userId = "demo_user",
                activityType = ActivityType.EXPENSE_ADDED.name,
                title = "BESCOM Electricity & ACT Wi-Fi",
                subtitle = "You paid ₹3,600.00 • Koramangala 4B",
                groupId = "demo_roommates",
                amountMinor = 360000L,
                currency = CurrencyCode.INR.name,
                createdAt = Timestamp.now()
            )
        )
    )

    override fun observeProfile(): Flow<UserProfile> = _profile.asStateFlow()
    override fun observeGroups(): Flow<List<ExpenseGroup>> = _groups.asStateFlow()
    override fun observeExpenses(): Flow<List<ExpenseRecord>> = _expenses.asStateFlow()
    override fun observeSettlements(): Flow<List<SettlementRecord>> = _settlements.asStateFlow()
    override fun observeActivities(): Flow<List<ActivityEntry>> = _activities.asStateFlow()

    override suspend fun ensureProfileInitialized(defaultDisplayName: String): Result<Unit> = Result.success(Unit)

    override suspend fun updateProfile(
        displayName: String,
        preferredCurrency: CurrencyCode,
        upiId: String?,
        monthlyBudgetMinor: Long,
        privacyEnabled: Boolean,
        darkThemeMode: ThemeMode,
        aiConsentGranted: Boolean
    ): Result<Unit> {
        _profile.update {
            it.copy(
                displayName = displayName.trim().ifBlank { "Demo Account" },
                preferredCurrency = preferredCurrency.name,
                upiId = upiId?.trim()?.ifEmpty { null },
                monthlyBudgetMinor = monthlyBudgetMinor.coerceAtLeast(0L),
                privacyEnabled = privacyEnabled,
                darkThemeMode = darkThemeMode.name,
                aiConsentGranted = aiConsentGranted,
                updatedAt = Timestamp.now()
            )
        }
        return Result.success(Unit)
    }

    override suspend fun createGroup(group: ExpenseGroup): Result<String> {
        val id = "demo_grp_${UUID.randomUUID().toString().take(8)}"
        val saved = group.copy(id = id, userId = "demo_user", createdAt = Timestamp.now(), updatedAt = Timestamp.now())
        _groups.update { listOf(saved) + it }
        prependActivity(ActivityType.GROUP_CREATED, "Created ${saved.name}", "${saved.memberNames.size} members", id, 0L, saved.currency)
        return Result.success(id)
    }

    override suspend fun updateGroup(group: ExpenseGroup): Result<Unit> {
        _groups.update { list -> list.map { if (it.id == group.id) group.copy(updatedAt = Timestamp.now()) else it } }
        return Result.success(Unit)
    }

    override suspend fun toggleGroupSimplifyDebts(groupId: String, simplifyDebts: Boolean): Result<Unit> {
        _groups.update { list -> list.map { if (it.id == groupId) it.copy(simplifyDebts = simplifyDebts) else it } }
        return Result.success(Unit)
    }

    override suspend fun setGroupArchived(groupId: String, archived: Boolean): Result<Unit> {
        _groups.update { list -> list.map { if (it.id == groupId) it.copy(archived = archived) else it } }
        return Result.success(Unit)
    }

    override suspend fun addExpense(expense: ExpenseRecord): Result<String> {
        val id = "demo_exp_${UUID.randomUUID().toString().take(8)}"
        val saved = expense.copy(id = id, userId = "demo_user", createdAt = Timestamp.now(), updatedAt = Timestamp.now())
        _expenses.update { listOf(saved) + it }
        val curr = CurrencyCode.safeValueOf(saved.currency)
        prependActivity(
            ActivityType.EXPENSE_ADDED,
            saved.title,
            "${saved.payersMap.keys.joinToString(" & ")} paid ${CurrencyFormatter.formatMinor(saved.amountMinor, curr)} • ${saved.groupName}",
            saved.groupId,
            saved.amountMinor,
            saved.currency
        )
        return Result.success(id)
    }

    override suspend fun updateExpense(expense: ExpenseRecord): Result<Unit> {
        _expenses.update { list -> list.map { if (it.id == expense.id) expense.copy(updatedAt = Timestamp.now()) else it } }
        return Result.success(Unit)
    }

    override suspend fun updateExpenseApproval(expenseId: String, status: ApprovalStatus, disputeNote: String?): Result<Unit> {
        _expenses.update { list ->
            list.map {
                if (it.id == expenseId) it.copy(approvalStatus = status.name, disputeNote = disputeNote) else it
            }
        }
        return Result.success(Unit)
    }

    override suspend fun deleteExpense(expense: ExpenseRecord): Result<Unit> {
        _expenses.update { list -> list.filterNot { it.id == expense.id } }
        prependActivity(ActivityType.EXPENSE_DELETED, "Removed ${expense.title}", expense.groupName, expense.groupId, expense.amountMinor, expense.currency)
        return Result.success(Unit)
    }

    override suspend fun createSettlement(settlement: SettlementRecord): Result<String> {
        val id = "demo_set_${UUID.randomUUID().toString().take(8)}"
        val saved = settlement.copy(id = id, userId = "demo_user", createdAt = Timestamp.now(), updatedAt = Timestamp.now())
        _settlements.update { listOf(saved) + it }
        val curr = CurrencyCode.safeValueOf(saved.currency)
        prependActivity(
            ActivityType.SETTLEMENT_INITIATED,
            "${saved.fromMember} → ${saved.toMember}",
            "${CurrencyFormatter.formatMinor(saved.amountMinor, curr)} • ${SettlementStatus.safeValueOf(saved.status).label}",
            saved.groupId,
            saved.amountMinor,
            saved.currency
        )
        return Result.success(id)
    }

    override suspend fun updateSettlementStatus(settlementId: String, status: SettlementStatus, note: String): Result<Unit> {
        _settlements.update { list ->
            list.map {
                if (it.id == settlementId && it.status != SettlementStatus.CONFIRMED.name) {
                    it.copy(status = status.name, note = note, updatedAt = Timestamp.now())
                } else it
            }
        }
        if (status == SettlementStatus.CONFIRMED) {
            prependActivity(ActivityType.SETTLEMENT_CONFIRMED, "Settlement confirmed", note.ifBlank { "Verified" }, "", 0L, CurrencyCode.INR.name)
        }
        return Result.success(Unit)
    }

    private fun prependActivity(type: ActivityType, title: String, subtitle: String, groupId: String, amountMinor: Long, currency: String) {
        val entry = ActivityEntry(
            id = "demo_act_${UUID.randomUUID().toString().take(8)}",
            userId = "demo_user",
            activityType = type.name,
            title = title,
            subtitle = subtitle,
            groupId = groupId,
            amountMinor = amountMinor,
            currency = currency,
            createdAt = Timestamp.now()
        )
        _activities.update { listOf(entry) + it }
    }
}
