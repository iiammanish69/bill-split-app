package com.example.ui.screens

import android.app.Activity
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.os.Build
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.domain.ApprovalStatus
import com.example.domain.CurrencyCode
import com.example.domain.CurrencyFormatter
import com.example.domain.ExchangeRateSource
import com.example.domain.ExpenseCategory
import com.example.domain.ExpenseRecord
import com.example.domain.FinancialEngine
import com.example.domain.NaturalExpenseDraft
import com.example.domain.ReceiptExtractionDraft
import com.example.domain.ReceiptLineItem
import com.example.domain.RecurrenceRule
import com.example.domain.SplitMethod
import com.example.ui.components.HairlineCard
import com.example.ui.components.StatusChip
import com.example.ui.theme.LedgerMonoFont
import com.example.ui.theme.SplitUpColors
import com.example.viewmodel.AiTaskState
import com.example.viewmodel.SplitUpUiState
import kotlin.math.roundToLong

@Composable
fun AddExpenseScreen(
    state: SplitUpUiState,
    initialTab: Int = 0,
    preselectedGroupId: String? = null,
    presetTitle: String? = null,
    receiptState: AiTaskState<ReceiptExtractionDraft>,
    naturalDraftState: AiTaskState<NaturalExpenseDraft>,
    onScanReceipt: (Bitmap, List<String>) -> Unit,
    onResetReceipt: () -> Unit,
    onParseNaturalText: (String) -> Unit,
    onResetNaturalDraft: () -> Unit,
    onSuggestCategory: (String) -> ExpenseCategory,
    onCheckDuplicate: (String, Long, Long) -> ExpenseRecord?,
    onSaveExpense: (ExpenseRecord) -> Unit,
    modifier: Modifier = Modifier
) {
    var activeTab by remember(initialTab) { mutableIntStateOf(initialTab.coerceIn(0, 3)) }
    val tabs = listOf("Manual", "AI Receipt", "Voice / Text", "Quick Split")

    Column(modifier = modifier.fillMaxSize()) {
        // Header + Mode Selector
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Add Expense", style = MaterialTheme.typography.headlineLarge)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                tabs.forEachIndexed { idx, label ->
                    val selected = activeTab == idx
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (selected) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.surfaceVariant)
                            .clickable { activeTab = idx }
                            .padding(vertical = 9.dp)
                            .testTag("add_mode_tab_$idx"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                            ),
                            color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        when (activeTab) {
            0 -> ManualExpenseForm(
                state = state,
                preselectedGroupId = preselectedGroupId,
                presetTitle = presetTitle,
                onSuggestCategory = onSuggestCategory,
                onCheckDuplicate = onCheckDuplicate,
                onSaveExpense = onSaveExpense
            )
            1 -> AiReceiptScannerTab(
                state = state,
                preselectedGroupId = preselectedGroupId,
                receiptState = receiptState,
                onScanReceipt = onScanReceipt,
                onResetReceipt = onResetReceipt,
                onSaveExpense = onSaveExpense,
                onSwitchToManual = { activeTab = 0 }
            )
            2 -> VoiceAndNaturalTextTab(
                state = state,
                naturalDraftState = naturalDraftState,
                onParseNaturalText = onParseNaturalText,
                onResetNaturalDraft = onResetNaturalDraft,
                onSaveExpense = onSaveExpense,
                onSwitchToManual = { activeTab = 0 }
            )
            3 -> QuickSplitCalculatorTab(
                defaultCurrency = CurrencyCode.safeValueOf(state.profile.preferredCurrency)
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ManualExpenseForm(
    state: SplitUpUiState,
    preselectedGroupId: String?,
    presetTitle: String?,
    onSuggestCategory: (String) -> ExpenseCategory,
    onCheckDuplicate: (String, Long, Long) -> ExpenseRecord?,
    onSaveExpense: (ExpenseRecord) -> Unit
) {
    val activeGroups = state.groups.filter { !it.archived }
    val defaultGroup = activeGroups.firstOrNull { it.id == preselectedGroupId }

    var selectedGroupId by remember(preselectedGroupId) { mutableStateOf(defaultGroup?.id ?: "") }
    var title by remember(presetTitle) { mutableStateOf(presetTitle ?: "") }
    var amountText by remember { mutableStateOf("") }
    var currency by remember {
        mutableStateOf(
            defaultGroup?.let { CurrencyCode.safeValueOf(it.currency) }
                ?: CurrencyCode.safeValueOf(state.profile.preferredCurrency)
        )
    }
    var category by remember { mutableStateOf(ExpenseCategory.FOOD) }
    var categoryManuallyChosen by remember { mutableStateOf(false) }
    var splitMethod by remember { mutableStateOf(if (selectedGroupId.isBlank()) SplitMethod.PERSONAL else SplitMethod.EQUAL) }
    var recurrence by remember { mutableStateOf(RecurrenceRule.NONE) }
    var notes by remember { mutableStateOf("") }
    var merchant by remember { mutableStateOf("") }
    var location by remember { mutableStateOf("") }
    var exchangeRateText by remember { mutableStateOf("1.00") }
    var exchangeRateSource by remember { mutableStateOf(ExchangeRateSource.BASE) }

    val selectedGroup = activeGroups.firstOrNull { it.id == selectedGroupId }
    val groupCurrency = selectedGroup?.let { CurrencyCode.safeValueOf(it.currency) }
        ?: CurrencyCode.safeValueOf(state.profile.preferredCurrency)

    // Available participants for this expense
    val customParticipants = remember { mutableStateListOf<String>() }
    var customPersonInput by remember { mutableStateOf("") }
    val allCandidates = remember(selectedGroup, customParticipants.toList(), state.frequentContacts) {
        val base = selectedGroup?.memberNames ?: (listOf("You") + state.frequentContacts.take(6))
        (base + customParticipants).distinct()
    }

    val selectedParticipants = remember(selectedGroupId) {
        mutableStateListOf<String>().apply {
            addAll(selectedGroup?.memberNames ?: listOf("You"))
        }
    }

    // Multiple payers support
    var multiPayerEnabled by remember { mutableStateOf(false) }
    var singlePayer by remember { mutableStateOf("You") }
    val multiPayerInputs = remember { mutableStateMapOf<String, String>() }

    // Custom split values (exact amounts, percentages, or share weights)
    val customSplitInputs = remember { mutableStateMapOf<String, String>() }

    LaunchedEffect(title) {
        if (!categoryManuallyChosen && title.length >= 3) {
            category = onSuggestCategory(title)
        }
    }

    val amountMinor = CurrencyFormatter.parseMajorToMinor(amountText, currency)
    val potentialDup = remember(title, amountMinor) {
        if (title.isNotBlank() && amountMinor > 0L) onCheckDuplicate(title, amountMinor, System.currentTimeMillis())
        else null
    }

    // Compute live shares preview
    val computedSplit = remember(amountMinor, splitMethod, selectedParticipants.toList(), customSplitInputs.toMap(), currency) {
        when (splitMethod) {
            SplitMethod.PERSONAL -> FinancialEngine.splitEqual(amountMinor, listOf("You"))
            SplitMethod.EQUAL -> FinancialEngine.splitEqual(amountMinor, selectedParticipants.toList())
            SplitMethod.EXACT -> {
                val map = selectedParticipants.associateWith {
                    CurrencyFormatter.parseMajorToMinor(customSplitInputs[it].orEmpty(), currency)
                }
                FinancialEngine.splitExact(amountMinor, map)
            }
            SplitMethod.PERCENTAGE -> {
                val map = selectedParticipants.associateWith {
                    customSplitInputs[it]?.toDoubleOrNull() ?: 0.0
                }
                FinancialEngine.splitByPercentages(amountMinor, map)
            }
            SplitMethod.SHARES -> {
                val map = selectedParticipants.associateWith {
                    customSplitInputs[it]?.toDoubleOrNull() ?: 1.0
                }
                FinancialEngine.splitByShares(amountMinor, map)
            }
            SplitMethod.ITEMIZED -> FinancialEngine.splitEqual(amountMinor, selectedParticipants.toList())
        }
    }

    val payersMap = remember(multiPayerEnabled, singlePayer, amountMinor, multiPayerInputs.toMap(), currency) {
        if (!multiPayerEnabled) {
            if (amountMinor > 0L) mapOf(singlePayer to amountMinor) else emptyMap()
        } else {
            allCandidates.associateWith {
                CurrencyFormatter.parseMajorToMinor(multiPayerInputs[it].orEmpty(), currency)
            }.filterValues { it > 0L }
        }
    }

    val payerError = if (amountMinor > 0L && payersMap.values.sum() != amountMinor) {
        "Payers sum (${CurrencyFormatter.formatMinor(payersMap.values.sum(), currency)}) must equal ${CurrencyFormatter.formatMinor(amountMinor, currency)}"
    } else null

    val ext = SplitUpColors.current

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Amount + Currency
        item {
            HairlineCard(contentPadding = 16.dp) {
                Text("AMOUNT", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = amountText,
                        onValueChange = { amountText = it },
                        placeholder = { Text("0.00") },
                        prefix = { Text("${currency.symbol} ", fontFamily = LedgerMonoFont, fontWeight = FontWeight.Bold) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        textStyle = MaterialTheme.typography.headlineMedium.copy(fontFamily = LedgerMonoFont),
                        modifier = Modifier.weight(1f).testTag("expense_amount_input")
                    )
                }
                Spacer(Modifier.height(10.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(CurrencyCode.entries) { code ->
                        FilterChip(
                            selected = currency == code,
                            onClick = {
                                currency = code
                                if (code == groupCurrency) {
                                    exchangeRateText = "1.00"
                                    exchangeRateSource = ExchangeRateSource.BASE
                                } else {
                                    exchangeRateSource = ExchangeRateSource.MANUAL
                                }
                            },
                            label = { Text("${code.symbol} ${code.name}") }
                        )
                    }
                }
                if (currency != groupCurrency) {
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = exchangeRateText,
                        onValueChange = { exchangeRateText = it },
                        label = { Text("Exchange rate (1 ${currency.name} → ${groupCurrency.name})") },
                        supportingText = { Text("Stored on this expense so historical balances never drift (${exchangeRateSource.label})") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        // Title & Duplicate Warning
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Expense title") },
                    placeholder = { Text("e.g. Dinner at Thalassa, Electricity Bill") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("expense_title_input")
                )
                if (potentialDup != null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(ext.warningContainer)
                            .padding(10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Outlined.WarningAmber, contentDescription = "Possible duplicate", tint = ext.warning, modifier = Modifier.size(18.dp))
                        Text(
                            text = "Possible duplicate: \"${potentialDup.title}\" for ${CurrencyFormatter.formatCompactMinor(potentialDup.amountMinor, currency)} logged within 24h.",
                            style = MaterialTheme.typography.bodySmall,
                            color = ext.warning
                        )
                    }
                }
            }
        }

        // Group Selector (Personal vs Shared Group)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("GROUP OR PERSONAL", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    item {
                        FilterChip(
                            selected = selectedGroupId.isEmpty(),
                            onClick = {
                                selectedGroupId = ""
                                splitMethod = SplitMethod.PERSONAL
                                selectedParticipants.clear()
                                selectedParticipants.add("You")
                            },
                            label = { Text("Personal") }
                        )
                    }
                    items(activeGroups, key = { it.id }) { grp ->
                        FilterChip(
                            selected = selectedGroupId == grp.id,
                            onClick = {
                                selectedGroupId = grp.id
                                currency = CurrencyCode.safeValueOf(grp.currency)
                                if (splitMethod == SplitMethod.PERSONAL) splitMethod = SplitMethod.EQUAL
                                selectedParticipants.clear()
                                selectedParticipants.addAll(grp.memberNames)
                            },
                            label = { Text(grp.name) }
                        )
                    }
                }
            }
        }

        // Category Chips
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("CATEGORY", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(ExpenseCategory.entries) { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = {
                                category = cat
                                categoryManuallyChosen = true
                            },
                            label = { Text(cat.label) }
                        )
                    }
                }
            }
        }

        // Paid By (Single or Multiple Payers)
        item {
            HairlineCard(contentPadding = 14.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("PAID BY", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Multiple payers", style = MaterialTheme.typography.bodySmall)
                        Switch(checked = multiPayerEnabled, onCheckedChange = { multiPayerEnabled = it })
                    }
                }
                Spacer(Modifier.height(8.dp))
                if (!multiPayerEnabled) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        allCandidates.forEach { member ->
                            FilterChip(
                                selected = singlePayer == member,
                                onClick = { singlePayer = member },
                                label = { Text(member) }
                            )
                        }
                    }
                } else {
                    allCandidates.forEach { member ->
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(member, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                            OutlinedTextField(
                                value = multiPayerInputs[member].orEmpty(),
                                onValueChange = { multiPayerInputs[member] = it },
                                placeholder = { Text("0") },
                                prefix = { Text(currency.symbol) },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                modifier = Modifier.width(130.dp)
                            )
                        }
                    }
                    if (payerError != null) {
                        Text(payerError, style = MaterialTheme.typography.bodySmall, color = ext.negative)
                    }
                }
            }
        }

        // Split Engine Selector & Participant Matrix
        item {
            HairlineCard(contentPadding = 14.dp) {
                Text("SPLIT METHOD", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(listOf(SplitMethod.EQUAL, SplitMethod.EXACT, SplitMethod.PERCENTAGE, SplitMethod.SHARES, SplitMethod.PERSONAL)) { m ->
                        FilterChip(
                            selected = splitMethod == m,
                            onClick = { splitMethod = m },
                            label = { Text(m.label) }
                        )
                    }
                }

                if (splitMethod != SplitMethod.PERSONAL) {
                    Spacer(Modifier.height(10.dp))
                    // Quick add participant outside group
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = customPersonInput,
                            onValueChange = { customPersonInput = it },
                            placeholder = { Text("Add another person") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedButton(
                            onClick = {
                                val c = customPersonInput.trim()
                                if (c.isNotEmpty() && !allCandidates.contains(c)) {
                                    customParticipants.add(c)
                                    selectedParticipants.add(c)
                                    customPersonInput = ""
                                }
                            }
                        ) { Text("Add") }
                    }

                    Spacer(Modifier.height(8.dp))
                    allCandidates.forEach { member ->
                        val checked = selectedParticipants.contains(member)
                        val shareMinor = computedSplit.shares[member] ?: 0L
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Checkbox(
                                    checked = checked,
                                    onCheckedChange = { isChecked ->
                                        if (isChecked && !selectedParticipants.contains(member)) selectedParticipants.add(member)
                                        else if (!isChecked) selectedParticipants.remove(member)
                                    }
                                )
                                Text(member, style = MaterialTheme.typography.bodyMedium)
                            }
                            when (splitMethod) {
                                SplitMethod.EQUAL -> {
                                    Text(
                                        text = if (checked) CurrencyFormatter.formatMinor(shareMinor, currency) else "—",
                                        style = MaterialTheme.typography.labelLarge.copy(fontFamily = LedgerMonoFont),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                SplitMethod.EXACT, SplitMethod.PERCENTAGE, SplitMethod.SHARES -> {
                                    if (checked) {
                                        val suffix = when (splitMethod) {
                                            SplitMethod.PERCENTAGE -> "%"
                                            SplitMethod.SHARES -> "x"
                                            else -> ""
                                        }
                                        OutlinedTextField(
                                            value = customSplitInputs[member].orEmpty(),
                                            onValueChange = { customSplitInputs[member] = it },
                                            placeholder = { Text(if (splitMethod == SplitMethod.SHARES) "1" else "0") },
                                            suffix = if (suffix.isNotEmpty()) { { Text(suffix) } } else null,
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                            singleLine = true,
                                            modifier = Modifier.width(116.dp)
                                        )
                                    }
                                }
                                else -> Unit
                            }
                        }
                    }

                    if (!computedSplit.valid && amountMinor > 0L && computedSplit.errorMessage != null) {
                        Spacer(Modifier.height(6.dp))
                        Text(computedSplit.errorMessage, style = MaterialTheme.typography.bodySmall, color = ext.negative)
                    } else if (computedSplit.valid && amountMinor > 0L) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "Verified exact sum: ${CurrencyFormatter.formatMinor(computedSplit.shares.values.sum(), currency)}",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = LedgerMonoFont),
                            color = ext.positive
                        )
                    }
                }
            }
        }

        // Recurrence, Merchant, Location & Notes
        item {
            HairlineCard(contentPadding = 14.dp) {
                Text("DETAILS & RECURRENCE", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(RecurrenceRule.entries) { rule ->
                        FilterChip(
                            selected = recurrence == rule,
                            onClick = { recurrence = rule },
                            label = { Text(rule.label) }
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = merchant,
                    onValueChange = { merchant = it },
                    label = { Text("Merchant (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = location,
                    onValueChange = { location = it },
                    label = { Text("Location (optional, user-entered)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Notes") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        // Save CTA
        item {
            val canSave = title.isNotBlank() && amountMinor > 0L && computedSplit.valid && payerError == null
            Button(
                onClick = {
                    val rateMillis = ((exchangeRateText.toDoubleOrNull() ?: 1.0) * 1000.0).roundToLong().coerceAtLeast(1L)
                    onSaveExpense(
                        ExpenseRecord(
                            groupId = selectedGroupId,
                            groupName = selectedGroup?.name ?: "Personal",
                            title = title.trim(),
                            category = category.name,
                            amountMinor = amountMinor,
                            currency = currency.name,
                            exchangeRateMillis = rateMillis,
                            exchangeRateSource = exchangeRateSource.name,
                            splitMethod = splitMethod.name,
                            payersMap = payersMap,
                            sharesMap = computedSplit.shares,
                            notes = notes.trim(),
                            locationLabel = location.trim().ifEmpty { null },
                            merchantName = merchant.trim().ifEmpty { null },
                            recurrence = recurrence.name,
                            approvalStatus = ApprovalStatus.APPROVED.name,
                            tags = listOf(category.name.lowercase()),
                            expenseEpochMillis = System.currentTimeMillis()
                        )
                    )
                    title = ""
                    amountText = ""
                    notes = ""
                    merchant = ""
                    location = ""
                },
                enabled = canSave,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("save_expense_button"),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(Icons.Outlined.Check, contentDescription = "Save", modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Save Expense", style = MaterialTheme.typography.titleMedium)
            }
        }

        item { Spacer(Modifier.height(20.dp)) }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AiReceiptScannerTab(
    state: SplitUpUiState,
    preselectedGroupId: String?,
    receiptState: AiTaskState<ReceiptExtractionDraft>,
    onScanReceipt: (Bitmap, List<String>) -> Unit,
    onResetReceipt: () -> Unit,
    onSaveExpense: (ExpenseRecord) -> Unit,
    onSwitchToManual: () -> Unit
) {
    val context = LocalContext.current
    val activeGroups = state.groups.filter { !it.archived }
    var selectedGroupId by remember(preselectedGroupId) {
        mutableStateOf(preselectedGroupId ?: activeGroups.firstOrNull()?.id.orEmpty())
    }
    val selectedGroup = activeGroups.firstOrNull { it.id == selectedGroupId }
    val members = selectedGroup?.memberNames ?: listOf("You")

    // Zero-permission Android Photo Picker (Play Policy compliant!)
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            val bitmap = try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    val src = ImageDecoder.createSource(context.contentResolver, uri)
                    ImageDecoder.decodeBitmap(src) { decoder, _, _ ->
                        decoder.isMutableRequired = true
                    }
                } else {
                    context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) }
                }
            } catch (_: Exception) {
                null
            }
            if (bitmap != null) {
                onScanReceipt(bitmap, members)
            }
        }
    }

    // Zero-permission system camera capture preview
    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicturePreview()
    ) { bitmap ->
        if (bitmap != null) {
            onScanReceipt(bitmap, members)
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            HairlineCard(contentPadding = 16.dp) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Outlined.AutoAwesome, contentDescription = "AI Receipt Scanner", modifier = Modifier.size(18.dp))
                    Text("AI RECEIPT SCANNER", style = MaterialTheme.typography.labelMedium)
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Upload or snap a bill to extract line items, taxes, service charges, and tips. You always review and assign items before saving.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(10.dp))
                if (activeGroups.isNotEmpty()) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(activeGroups, key = { it.id }) { g ->
                            FilterChip(
                                selected = selectedGroupId == g.id,
                                onClick = { selectedGroupId = g.id },
                                label = { Text(g.name) }
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = {
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        modifier = Modifier.weight(1f).height(48.dp).testTag("pick_receipt_photo_button"),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(Icons.Outlined.PhotoLibrary, contentDescription = "Upload receipt", modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Pick Photo")
                    }
                    OutlinedButton(
                        onClick = { cameraLauncher.launch(null) },
                        modifier = Modifier.weight(1f).height(48.dp).testTag("capture_receipt_camera_button"),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(Icons.Outlined.CameraAlt, contentDescription = "Take photo", modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Camera")
                    }
                }
            }
        }

        when (receiptState) {
            is AiTaskState.Idle -> Unit
            is AiTaskState.Loading -> {
                item {
                    HairlineCard(contentPadding = 24.dp) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CircularProgressIndicator(strokeWidth = 2.5.dp, modifier = Modifier.size(28.dp))
                            Text("Extracting items, taxes & totals…", style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
            is AiTaskState.Error -> {
                item {
                    HairlineCard(contentPadding = 16.dp) {
                        Text(receiptState.message, style = MaterialTheme.typography.bodyMedium, color = SplitUpColors.current.negative)
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = onResetReceipt) { Text("Dismiss") }
                            Button(onClick = onSwitchToManual) { Text("Enter Manually") }
                        }
                    }
                }
            }
            is AiTaskState.Success -> {
                item {
                    EditableReceiptReviewCard(
                        draft = receiptState.data,
                        members = members,
                        groupId = selectedGroupId,
                        groupName = selectedGroup?.name ?: "Personal",
                        onCancel = onResetReceipt,
                        onConfirmSave = { record ->
                            onSaveExpense(record)
                            onResetReceipt()
                        }
                    )
                }
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EditableReceiptReviewCard(
    draft: ReceiptExtractionDraft,
    members: List<String>,
    groupId: String,
    groupName: String,
    onCancel: () -> Unit,
    onConfirmSave: (ExpenseRecord) -> Unit
) {
    val ext = SplitUpColors.current
    var merchant by remember(draft) { mutableStateOf(draft.merchantName) }
    val editableItems = remember(draft) { mutableStateListOf<ReceiptLineItem>().apply { addAll(draft.items) } }
    var taxText by remember(draft) { mutableStateOf(CurrencyFormatter.minorToEditableMajor(draft.taxMinor, draft.currency)) }
    var serviceText by remember(draft) { mutableStateOf(CurrencyFormatter.minorToEditableMajor(draft.serviceChargeMinor, draft.currency)) }
    var tipText by remember(draft) { mutableStateOf(CurrencyFormatter.minorToEditableMajor(draft.tipMinor, draft.currency)) }
    var discountText by remember(draft) { mutableStateOf(CurrencyFormatter.minorToEditableMajor(draft.discountMinor, draft.currency)) }

    val taxMinor = CurrencyFormatter.parseMajorToMinor(taxText, draft.currency)
    val serviceMinor = CurrencyFormatter.parseMajorToMinor(serviceText, draft.currency)
    val tipMinor = CurrencyFormatter.parseMajorToMinor(tipText, draft.currency)
    val discountMinor = CurrencyFormatter.parseMajorToMinor(discountText, draft.currency)

    val itemizedResult = FinancialEngine.splitItemized(
        items = editableItems.toList(),
        taxMinor = taxMinor,
        serviceChargeMinor = serviceMinor,
        tipMinor = tipMinor,
        discountMinor = discountMinor
    )
    val computedTotal = itemizedResult.shares.values.sum()

    HairlineCard(contentPadding = 16.dp) {
        Text("REVIEW & ASSIGN ITEMS", style = MaterialTheme.typography.labelSmall, color = ext.positive)
        Spacer(Modifier.height(8.dp))

        if (draft.warnings.isNotEmpty() || editableItems.any { it.uncertain }) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(ext.warningContainer)
                    .padding(10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Outlined.WarningAmber, contentDescription = "Verify", tint = ext.warning, modifier = Modifier.size(18.dp))
                Text(
                    text = draft.warnings.firstOrNull() ?: "Highlighted items had low OCR confidence. Verify amounts before saving.",
                    style = MaterialTheme.typography.bodySmall,
                    color = ext.warning
                )
            }
            Spacer(Modifier.height(10.dp))
        }

        OutlinedTextField(
            value = merchant,
            onValueChange = { merchant = it },
            label = { Text("Merchant") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(10.dp))

        editableItems.forEachIndexed { idx, item ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (item.uncertain) ext.warningContainer.copy(alpha = 0.45f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${item.quantity}× ${item.name}",
                        style = MaterialTheme.typography.titleSmall,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = CurrencyFormatter.formatMinor(item.totalMinor, draft.currency),
                        style = MaterialTheme.typography.labelLarge.copy(fontFamily = LedgerMonoFont)
                    )
                }
                if (item.uncertain) {
                    Text("Check OCR accuracy", style = MaterialTheme.typography.labelSmall, color = ext.warning)
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    members.forEach { m ->
                        val assigned = item.assignedMembers.contains(m)
                        FilterChip(
                            selected = assigned,
                            onClick = {
                                val next = if (assigned) item.assignedMembers - m else item.assignedMembers + m
                                editableItems[idx] = item.copy(assignedMembers = next)
                            },
                            label = { Text(m, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = taxText,
                onValueChange = { taxText = it },
                label = { Text("Tax") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = serviceText,
                onValueChange = { serviceText = it },
                label = { Text("Service") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
        }
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = tipText,
                onValueChange = { tipText = it },
                label = { Text("Tip") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = discountText,
                onValueChange = { discountText = it },
                label = { Text("Discount") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(Modifier.height(12.dp))
        HorizontalDivider(color = ext.hairline)
        Spacer(Modifier.height(10.dp))

        if (itemizedResult.valid) {
            Text("PROPORTIONAL SPLIT (INCL. TAX & TIP)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(6.dp))
            itemizedResult.shares.forEach { (member, amt) ->
                Row(modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(member, style = MaterialTheme.typography.bodyMedium)
                    Text(CurrencyFormatter.formatMinor(amt, draft.currency), style = MaterialTheme.typography.labelLarge.copy(fontFamily = LedgerMonoFont))
                }
            }
            Spacer(Modifier.height(6.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Verified Total", style = MaterialTheme.typography.titleMedium)
                Text(CurrencyFormatter.formatMinor(computedTotal, draft.currency), style = MaterialTheme.typography.titleMedium.copy(fontFamily = LedgerMonoFont))
            }
        } else if (itemizedResult.errorMessage != null) {
            Text(itemizedResult.errorMessage, style = MaterialTheme.typography.bodySmall, color = ext.negative)
        }

        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = onCancel, modifier = Modifier.weight(1f)) { Text("Discard") }
            Button(
                onClick = {
                    onConfirmSave(
                        ExpenseRecord(
                            groupId = groupId,
                            groupName = groupName,
                            title = merchant.ifBlank { "Scanned Receipt" },
                            category = ExpenseCategory.FOOD.name,
                            amountMinor = computedTotal,
                            currency = draft.currency.name,
                            splitMethod = SplitMethod.ITEMIZED.name,
                            payersMap = mapOf("You" to computedTotal),
                            sharesMap = itemizedResult.shares,
                            notes = "Itemized from receipt (${editableItems.size} items)",
                            merchantName = merchant.ifBlank { null },
                            approvalStatus = ApprovalStatus.APPROVED.name,
                            tags = listOf("receipt", "itemized"),
                            expenseEpochMillis = System.currentTimeMillis()
                        )
                    )
                },
                enabled = itemizedResult.valid && computedTotal > 0L,
                modifier = Modifier.weight(1f).testTag("confirm_receipt_save_button")
            ) {
                Text("Confirm & Save")
            }
        }
    }
}

@Composable
private fun VoiceAndNaturalTextTab(
    state: SplitUpUiState,
    naturalDraftState: AiTaskState<NaturalExpenseDraft>,
    onParseNaturalText: (String) -> Unit,
    onResetNaturalDraft: () -> Unit,
    onSaveExpense: (ExpenseRecord) -> Unit,
    onSwitchToManual: () -> Unit
) {
    var inputText by remember { mutableStateOf("") }
    var speechLocale by remember { mutableStateOf("en-IN") }
    var micNotice by remember { mutableStateOf<String?>(null) }

    val speechLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val spoken = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
            if (!spoken.isNullOrBlank()) {
                inputText = spoken
                micNotice = null
                onParseNaturalText(spoken)
            }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            HairlineCard(contentPadding = 16.dp) {
                Text("VOICE OR NATURAL TEXT ENTRY", style = MaterialTheme.typography.labelMedium)
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Speak or type naturally — e.g. \"I paid 1,200 rupees for dinner with Priyanshu and Lakshya yesterday\". Supports English and Hindi.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = speechLocale == "en-IN",
                        onClick = { speechLocale = "en-IN" },
                        label = { Text("English") }
                    )
                    FilterChip(
                        selected = speechLocale == "hi-IN",
                        onClick = { speechLocale = "hi-IN" },
                        label = { Text("हिन्दी (Hindi)") }
                    )
                }
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = inputText,
                    onValueChange = { inputText = it },
                    placeholder = { Text("Spent 350 on pizza, split between me and Rahul") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth().testTag("natural_expense_input")
                )
                if (micNotice != null) {
                    Spacer(Modifier.height(6.dp))
                    Text(micNotice!!, style = MaterialTheme.typography.bodySmall, color = SplitUpColors.current.warning)
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                                putExtra(RecognizerIntent.EXTRA_LANGUAGE, speechLocale)
                                putExtra(RecognizerIntent.EXTRA_PROMPT, "Describe your expense…")
                            }
                            try {
                                speechLauncher.launch(intent)
                            } catch (_: Exception) {
                                micNotice = "Speech recognition is unavailable on this device. Type your expense above instead."
                            }
                        },
                        modifier = Modifier.weight(1f).height(48.dp).testTag("voice_mic_button"),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(Icons.Outlined.Mic, contentDescription = "Voice input", modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Speak")
                    }
                    Button(
                        onClick = { onParseNaturalText(inputText) },
                        enabled = inputText.isNotBlank() && naturalDraftState !is AiTaskState.Loading,
                        modifier = Modifier.weight(1f).height(48.dp).testTag("parse_natural_expense_button"),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text("Parse Draft")
                    }
                }
            }
        }

        when (naturalDraftState) {
            is AiTaskState.Idle -> Unit
            is AiTaskState.Loading -> {
                item {
                    HairlineCard(contentPadding = 20.dp) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(22.dp))
                            Text("Structuring expense draft…", style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
            is AiTaskState.Error -> {
                item {
                    HairlineCard(contentPadding = 16.dp) {
                        Text(naturalDraftState.message, style = MaterialTheme.typography.bodyMedium, color = SplitUpColors.current.negative)
                        Spacer(Modifier.height(8.dp))
                        OutlinedButton(onClick = onSwitchToManual) { Text("Use Manual Form") }
                    }
                }
            }
            is AiTaskState.Success -> {
                item {
                    val draft = naturalDraftState.data
                    var editTitle by remember(draft) { mutableStateOf(draft.title) }
                    var editAmount by remember(draft) { mutableStateOf(CurrencyFormatter.minorToEditableMajor(draft.amountMinor, draft.currency)) }
                    val matchedGroup = state.groups.firstOrNull {
                        !it.archived && !draft.groupNameHint.isNullOrBlank() &&
                            it.name.contains(draft.groupNameHint, ignoreCase = true)
                    }
                    val parsedMinor = CurrencyFormatter.parseMajorToMinor(editAmount, draft.currency)
                    val splitRes = FinancialEngine.splitEqual(parsedMinor, draft.participants)

                    HairlineCard(contentPadding = 16.dp) {
                        Text("STRUCTURED DRAFT PREVIEW", style = MaterialTheme.typography.labelSmall, color = SplitUpColors.current.positive)
                        Spacer(Modifier.height(8.dp))
                        if (!draft.uncertainNote.isNullOrBlank()) {
                            Text(draft.uncertainNote, style = MaterialTheme.typography.bodySmall, color = SplitUpColors.current.warning)
                            Spacer(Modifier.height(8.dp))
                        }
                        OutlinedTextField(
                            value = editTitle,
                            onValueChange = { editTitle = it },
                            label = { Text("Title") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(
                            value = editAmount,
                            onValueChange = { editAmount = it },
                            label = { Text("Amount (${draft.currency.symbol})") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "Paid by: ${draft.payerName} · Split (${draft.splitMethod.label}): ${draft.participants.joinToString(", ")}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (matchedGroup != null) {
                            Text("Matched group: ${matchedGroup.name}", style = MaterialTheme.typography.labelSmall, color = SplitUpColors.current.positive)
                        }
                        Spacer(Modifier.height(12.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = onResetNaturalDraft, modifier = Modifier.weight(1f)) { Text("Discard") }
                            Button(
                                onClick = {
                                    onSaveExpense(
                                        ExpenseRecord(
                                            groupId = matchedGroup?.id.orEmpty(),
                                            groupName = matchedGroup?.name ?: if (draft.participants.size <= 1) "Personal" else "Direct",
                                            title = editTitle.trim().ifBlank { "Expense" },
                                            category = draft.category.name,
                                            amountMinor = parsedMinor,
                                            currency = draft.currency.name,
                                            splitMethod = if (draft.participants.size <= 1) SplitMethod.PERSONAL.name else SplitMethod.EQUAL.name,
                                            payersMap = mapOf(draft.payerName to parsedMinor),
                                            sharesMap = splitRes.shares,
                                            notes = draft.notes,
                                            approvalStatus = ApprovalStatus.APPROVED.name,
                                            tags = listOf("smart-entry"),
                                            expenseEpochMillis = draft.resolvedDateMillis
                                        )
                                    )
                                    inputText = ""
                                    onResetNaturalDraft()
                                },
                                enabled = parsedMinor > 0L && splitRes.valid,
                                modifier = Modifier.weight(1f).testTag("confirm_natural_draft_button")
                            ) { Text("Confirm & Save") }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickSplitCalculatorTab(defaultCurrency: CurrencyCode) {
    var totalText by remember { mutableStateOf("2400") }
    var peopleCount by remember { mutableIntStateOf(4) }
    var tipPercent by remember { mutableIntStateOf(10) }

    val baseMinor = CurrencyFormatter.parseMajorToMinor(totalText, defaultCurrency)
    val tipMinor = (baseMinor * tipPercent) / 100L
    val grandTotal = baseMinor + tipMinor
    val perPerson = if (peopleCount > 0) grandTotal / peopleCount else 0L
    val remainder = if (peopleCount > 0) grandTotal % peopleCount else 0L

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            HairlineCard(contentPadding = 18.dp) {
                Text("QUICK SPLIT CALCULATOR", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(6.dp))
                Text("Calculate any split instantly without saving to your ledger.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(14.dp))
                OutlinedTextField(
                    value = totalText,
                    onValueChange = { totalText = it },
                    label = { Text("Bill amount (${defaultCurrency.symbol})") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("quick_calc_amount")
                )
                Spacer(Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("People", style = MaterialTheme.typography.titleMedium)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        OutlinedButton(onClick = { if (peopleCount > 1) peopleCount-- }) { Text("−") }
                        Text("$peopleCount", style = MaterialTheme.typography.headlineSmall.copy(fontFamily = LedgerMonoFont))
                        OutlinedButton(onClick = { if (peopleCount < 30) peopleCount++ }) { Text("+") }
                    }
                }
                Spacer(Modifier.height(12.dp))
                Text("TIP / SERVICE %", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(0, 5, 10, 15, 20).forEach { pct ->
                        FilterChip(
                            selected = tipPercent == pct,
                            onClick = { tipPercent = pct },
                            label = { Text("$pct%") }
                        )
                    }
                }
                Spacer(Modifier.height(16.dp))
                HorizontalDivider(color = SplitUpColors.current.hairline)
                Spacer(Modifier.height(14.dp))
                Text("PER PERSON", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    text = CurrencyFormatter.formatMinor(perPerson, defaultCurrency),
                    style = MaterialTheme.typography.displayMedium.copy(fontFamily = LedgerMonoFont),
                    color = SplitUpColors.current.positive
                )
                Text(
                    text = buildString {
                        append("Total w/ tip: ${CurrencyFormatter.formatMinor(grandTotal, defaultCurrency)}")
                        if (remainder > 0L) append(" · +${remainder} minor unit rounding on first $remainder")
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
