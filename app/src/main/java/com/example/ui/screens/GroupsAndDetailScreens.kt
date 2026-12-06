package com.example.ui.screens

import android.content.Intent
import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material.icons.outlined.QrCode2
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Unarchive
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.CurrencyCode
import com.example.domain.CurrencyFormatter
import com.example.domain.DebtSimplifier
import com.example.domain.ExpenseGroup
import com.example.domain.ExpenseRecord
import com.example.domain.GroupType
import com.example.domain.SettlementRecord
import com.example.domain.SettlementSuggestion
import com.example.ui.components.BalanceDirectionBadge
import com.example.ui.components.DebtNetworkVisualization
import com.example.ui.components.EditorialEmptyState
import com.example.ui.components.HairlineCard
import com.example.ui.components.QrCodeView
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusChip
import com.example.ui.components.groupTypeIcon
import com.example.ui.theme.LedgerMonoFont
import com.example.ui.theme.SplitUpColors
import com.example.viewmodel.SplitUpUiState

@Composable
fun GroupsScreen(
    state: SplitUpUiState,
    onOpenGroup: (String) -> Unit,
    onCreateGroup: (
        name: String,
        type: GroupType,
        currency: CurrencyCode,
        members: List<String>,
        budgetMinor: Long,
        simplifyDebts: Boolean,
        destination: String?,
        tripStart: String?,
        tripEnd: String?
    ) -> Unit,
    modifier: Modifier = Modifier
) {
    var showArchived by remember { mutableStateOf(false) }
    var showCreateDialog by remember { mutableStateOf(false) }
    val masked = state.profile.privacyEnabled

    val displayedGroups = state.groups.filter { it.archived == showArchived }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Groups",
                        style = MaterialTheme.typography.headlineLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "Trips, roommates, couples & shared spaces",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Button(
                    onClick = { showCreateDialog = true },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.testTag("create_group_button")
                ) {
                    Icon(Icons.Outlined.Add, contentDescription = "Create group", modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("New Group", style = MaterialTheme.typography.labelLarge)
                }
            }
        }

        // Active / Archived Filter Row
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = !showArchived,
                    onClick = { showArchived = false },
                    label = { Text("Active (${state.groups.count { !it.archived }})") }
                )
                FilterChip(
                    selected = showArchived,
                    onClick = { showArchived = true },
                    label = { Text("Archived (${state.groups.count { it.archived }})") }
                )
            }
        }

        if (displayedGroups.isEmpty()) {
            item {
                EditorialEmptyState(
                    icon = Icons.Outlined.Groups,
                    title = if (showArchived) "No archived groups" else "No active groups yet",
                    subtitle = if (showArchived) "Completed trips or past flats appear here with full financial history preserved."
                    else "Create a group for a trip, flatmates, couple goals, or weekend outing.",
                    actionLabel = if (!showArchived) "Create First Group" else null,
                    onAction = if (!showArchived) { { showCreateDialog = true } } else null
                )
            }
        } else {
            items(displayedGroups, key = { it.id }) { group ->
                val grpCurr = CurrencyCode.safeValueOf(group.currency)
                val grpExpenses = state.expenses.filter { it.groupId == group.id }
                val grpSettlements = state.settlements.filter { it.groupId == group.id }
                val totalSpend = grpExpenses.sumOf { it.amountMinor }
                val balances = DebtSimplifier.computeBalancesByCurrency(grpExpenses, grpSettlements)[grpCurr].orEmpty()
                val youNet = balances.firstOrNull { it.memberName == "You" }?.netMinor ?: 0L
                val type = GroupType.safeValueOf(group.groupType)

                HairlineCard(
                    modifier = Modifier.fillMaxWidth().testTag("group_card_${group.id}"),
                    onClick = { onOpenGroup(group.id) },
                    contentPadding = 16.dp
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = groupTypeIcon(type),
                                    contentDescription = type.label,
                                    tint = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Column {
                                Text(
                                    text = group.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = buildString {
                                        append(type.label)
                                        if (!group.destination.isNullOrBlank()) append(" · ${group.destination}")
                                        append(" · ${group.memberNames.size} members")
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        BalanceDirectionBadge(netMinor = youNet, currency = grpCurr, masked = masked)
                    }

                    Spacer(Modifier.height(14.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Total spent: ${CurrencyFormatter.formatCompactMinor(totalSpend, grpCurr, masked)}",
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = LedgerMonoFont),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "${grpExpenses.size} expense${if (grpExpenses.size == 1) "" else "s"}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    if (group.budgetMinor > 0L) {
                        val progress = (totalSpend.toFloat() / group.budgetMinor.toFloat()).coerceIn(0f, 1f)
                        Spacer(Modifier.height(8.dp))
                        LinearProgressIndicator(
                            progress = { progress },
                            modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(3.dp)),
                            color = if (totalSpend > group.budgetMinor) SplitUpColors.current.negative else MaterialTheme.colorScheme.onSurface,
                            trackColor = MaterialTheme.colorScheme.surfaceVariant,
                            strokeCap = StrokeCap.Round
                        )
                    }
                }
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }

    if (showCreateDialog) {
        CreateGroupDialog(
            defaultCurrency = CurrencyCode.safeValueOf(state.profile.preferredCurrency),
            onDismiss = { showCreateDialog = false },
            onCreate = { name, type, curr, members, budgetMinor, simplify, dest, start, end ->
                showCreateDialog = false
                onCreateGroup(name, type, curr, members, budgetMinor, simplify, dest, start, end)
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CreateGroupDialog(
    defaultCurrency: CurrencyCode,
    onDismiss: () -> Unit,
    onCreate: (
        name: String,
        type: GroupType,
        currency: CurrencyCode,
        members: List<String>,
        budgetMinor: Long,
        simplifyDebts: Boolean,
        destination: String?,
        tripStart: String?,
        tripEnd: String?
    ) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var selectedType by remember { mutableStateOf(GroupType.TRIP) }
    var selectedCurrency by remember { mutableStateOf(defaultCurrency) }
    var memberInput by remember { mutableStateOf("") }
    val members = remember { mutableStateListOf<String>() }
    var budgetText by remember { mutableStateOf("") }
    var simplifyDebts by remember { mutableStateOf(true) }
    var destination by remember { mutableStateOf("") }
    var tripStart by remember { mutableStateOf("") }
    var tripEnd by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Create Group", style = MaterialTheme.typography.headlineMedium) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Group name") },
                    placeholder = { Text("e.g. Manali Trip, Flat 4B, Weekend") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("group_name_input")
                )

                Text("MODE", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(GroupType.entries) { type ->
                        FilterChip(
                            selected = selectedType == type,
                            onClick = { selectedType = type },
                            label = { Text(type.label) }
                        )
                    }
                }

                Text("CURRENCY", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(CurrencyCode.entries) { code ->
                        FilterChip(
                            selected = selectedCurrency == code,
                            onClick = { selectedCurrency = code },
                            label = { Text("${code.symbol} ${code.name}") }
                        )
                    }
                }

                // Add friends / guest participants
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = memberInput,
                        onValueChange = { memberInput = it },
                        label = { Text("Add member or guest") },
                        placeholder = { Text("Name") },
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("group_member_input")
                    )
                    Button(
                        onClick = {
                            val clean = memberInput.trim()
                            if (clean.isNotEmpty() && !members.contains(clean)) {
                                members.add(clean)
                                memberInput = ""
                            }
                        },
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text("Add")
                    }
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    StatusChip("You (Admin)", MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.onPrimary)
                    members.forEach { m ->
                        StatusChip(
                            text = "$m ×",
                            containerColor = MaterialTheme.colorScheme.surfaceVariant,
                            contentColor = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.clickable { members.remove(m) }
                        )
                    }
                }

                OutlinedTextField(
                    value = budgetText,
                    onValueChange = { budgetText = it },
                    label = { Text("Group budget (${selectedCurrency.symbol}, optional)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                if (selectedType == GroupType.TRIP) {
                    OutlinedTextField(
                        value = destination,
                        onValueChange = { destination = it },
                        label = { Text("Destination (Trip Mode)") },
                        placeholder = { Text("e.g. Goa, Tokyo, Manali") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = tripStart,
                            onValueChange = { tripStart = it },
                            label = { Text("Start") },
                            placeholder = { Text("Dec 12") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = tripEnd,
                            onValueChange = { tripEnd = it },
                            label = { Text("End") },
                            placeholder = { Text("Dec 16") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Smart debt simplification", style = MaterialTheme.typography.titleSmall)
                        Text(
                            "Minimizes transfers by collapsing chained IOUs",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(checked = simplifyDebts, onCheckedChange = { simplifyDebts = it })
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val budgetMinor = CurrencyFormatter.parseMajorToMinor(budgetText, selectedCurrency)
                    onCreate(
                        name.trim().ifBlank { "${selectedType.label} Group" },
                        selectedType,
                        selectedCurrency,
                        members.toList(),
                        budgetMinor,
                        simplifyDebts,
                        destination.ifBlank { null },
                        tripStart.ifBlank { null },
                        tripEnd.ifBlank { null }
                    )
                },
                modifier = Modifier.testTag("confirm_create_group_button")
            ) {
                Text("Create")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun GroupDetailScreen(
    group: ExpenseGroup,
    expenses: List<ExpenseRecord>,
    settlements: List<SettlementRecord>,
    masked: Boolean,
    recapText: String,
    onBack: () -> Unit,
    onToggleSimplifyDebts: (Boolean) -> Unit,
    onAddMember: (String) -> Unit,
    onSetArchived: (Boolean) -> Unit,
    onAddGroupExpense: (presetTitle: String?) -> Unit,
    onOpenExpenseDetail: (ExpenseRecord) -> Unit,
    onSettleSuggestion: (SettlementSuggestion) -> Unit
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val curr = CurrencyCode.safeValueOf(group.currency)
    val type = GroupType.safeValueOf(group.groupType)
    val ext = SplitUpColors.current

    val totalSpent = expenses.sumOf { it.amountMinor }
    val perPersonAvg = if (group.memberNames.isNotEmpty()) totalSpent / group.memberNames.size else totalSpent
    val balances = DebtSimplifier.computeBalancesByCurrency(expenses, settlements)[curr].orEmpty()
    val suggestions = if (group.simplifyDebts) {
        DebtSimplifier.simplifyDebts(expenses, settlements, group.id, group.name)
    } else {
        DebtSimplifier.computeDirectPairwiseDebts(expenses, settlements, group.id, group.name)
    }

    var showInviteQr by remember { mutableStateOf(false) }
    var showAddMember by remember { mutableStateOf(false) }
    var newMemberName by remember { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Top Bar
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("group_back_button")) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                }
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    IconButton(onClick = { showAddMember = true }) {
                        Icon(Icons.Outlined.PersonAdd, contentDescription = "Add member")
                    }
                    IconButton(onClick = { showInviteQr = true }, modifier = Modifier.testTag("group_qr_button")) {
                        Icon(Icons.Outlined.QrCode2, contentDescription = "Invite QR Code")
                    }
                    IconButton(
                        onClick = {
                            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                this.type = "text/plain"
                                putExtra(Intent.EXTRA_SUBJECT, "SplitUp Recap — ${group.name}")
                                putExtra(Intent.EXTRA_TEXT, recapText)
                            }
                            context.startActivity(Intent.createChooser(sendIntent, "Share Group Recap"))
                        }
                    ) {
                        Icon(Icons.Outlined.Share, contentDescription = "Share recap")
                    }
                    IconButton(onClick = { onSetArchived(!group.archived) }) {
                        Icon(
                            if (group.archived) Icons.Outlined.Unarchive else Icons.Outlined.Archive,
                            contentDescription = if (group.archived) "Restore group" else "Archive group"
                        )
                    }
                }
            }
        }

        // Group Hero Header
        item {
            HairlineCard(contentPadding = 18.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    StatusChip(
                        text = "${type.label.uppercase()} MODE · ${curr.name}",
                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (group.archived) {
                        StatusChip("ARCHIVED", ext.warningContainer, ext.warning)
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text(group.name, style = MaterialTheme.typography.displaySmall)
                if (!group.destination.isNullOrBlank() || !group.tripStartLabel.isNullOrBlank()) {
                    Text(
                        text = listOfNotNull(
                            group.destination,
                            listOfNotNull(group.tripStartLabel, group.tripEndLabel).joinToString(" – ").ifBlank { null }
                        ).joinToString(" · "),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text("TOTAL SPENT", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            CurrencyFormatter.formatMinor(totalSpent, curr, masked),
                            style = MaterialTheme.typography.headlineMedium.copy(fontFamily = LedgerMonoFont)
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text("PER PERSON AVG", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            CurrencyFormatter.formatMinor(perPersonAvg, curr, masked),
                            style = MaterialTheme.typography.titleLarge.copy(fontFamily = LedgerMonoFont)
                        )
                    }
                }
                if (group.budgetMinor > 0L) {
                    val pct = (totalSpent.toFloat() / group.budgetMinor.toFloat()).coerceIn(0f, 1f)
                    Spacer(Modifier.height(12.dp))
                    LinearProgressIndicator(
                        progress = { pct },
                        modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
                        color = if (totalSpent > group.budgetMinor) ext.negative else MaterialTheme.colorScheme.onSurface,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant,
                        strokeCap = StrokeCap.Round
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "${(pct * 100).toInt()}% of ${CurrencyFormatter.formatCompactMinor(group.budgetMinor, curr, masked)} group budget",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Mode-Specific Quick Shortcuts (Roommate bills / Trip / Couple)
        item {
            val presets = when (type) {
                GroupType.ROOMMATE, GroupType.HOSTEL -> listOf("Monthly Rent", "Electricity Bill", "Wi-Fi Bill", "Groceries")
                GroupType.TRIP -> listOf("Hotel Stay", "Airport Cab", "Group Dinner", "Activity Tickets")
                GroupType.COUPLE -> listOf("Date Dinner", "Groceries", "Weekend Getaway", "Shared Gift")
                else -> listOf("Dinner", "Drinks", "Cab", "Tickets")
            }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SectionHeader(title = "${type.label} Quick Add")
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(presets) { preset ->
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(MaterialTheme.colorScheme.surface)
                                .border(1.dp, ext.hairline, RoundedCornerShape(10.dp))
                                .clickable { onAddGroupExpense(preset) }
                                .padding(horizontal = 14.dp, vertical = 10.dp)
                        ) {
                            Text("+ $preset", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
        }

        // Smart Debt Simplification & Network Visualization
        item {
            HairlineCard(contentPadding = 16.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("DEBT NETWORK", style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.sp), color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            text = if (group.simplifyDebts) "Simplified settlements active" else "Showing direct pairwise IOUs",
                            style = MaterialTheme.typography.titleSmall
                        )
                    }
                    Switch(
                        checked = group.simplifyDebts,
                        onCheckedChange = onToggleSimplifyDebts,
                        modifier = Modifier.testTag("simplify_debts_switch")
                    )
                }
                Spacer(Modifier.height(12.dp))
                DebtNetworkVisualization(
                    members = group.memberNames,
                    suggestions = suggestions,
                    masked = masked
                )
                if (suggestions.isNotEmpty()) {
                    Spacer(Modifier.height(12.dp))
                    Button(
                        onClick = { onSettleSuggestion(suggestions.first()) },
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("group_settle_button"),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text("Settle Up (${suggestions.first().fromMember} → ${suggestions.first().toMember})")
                    }
                }
            }
        }

        // Member Balances
        item {
            HairlineCard(contentPadding = 16.dp) {
                Text("MEMBER BALANCES", style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.sp), color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(10.dp))
                group.memberNames.forEachIndexed { index, member ->
                    val net = balances.firstOrNull { it.memberName == member }?.netMinor ?: 0L
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Box(
                                modifier = Modifier.size(30.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(member.take(1).uppercase(), style = MaterialTheme.typography.labelMedium)
                            }
                            Text(member, style = MaterialTheme.typography.titleSmall)
                        }
                        BalanceDirectionBadge(netMinor = net, currency = curr, masked = masked)
                    }
                    if (index < group.memberNames.lastIndex) {
                        HorizontalDivider(color = ext.hairline, thickness = 1.dp)
                    }
                }
            }
        }

        // Group Expense Timeline
        item {
            SectionHeader(
                title = "Group Expenses (${expenses.size})",
                actionLabel = "+ Add",
                onActionClick = { onAddGroupExpense(null) }
            )
        }

        if (expenses.isEmpty()) {
            item {
                EditorialEmptyState(
                    icon = groupTypeIcon(type),
                    title = "No expenses in ${group.name}",
                    subtitle = "Add a shared bill or use a quick preset above to start splitting.",
                    actionLabel = "Add Group Expense",
                    onAction = { onAddGroupExpense(null) }
                )
            }
        } else {
            items(expenses, key = { it.id }) { exp ->
                ExpenseRowCard(expense = exp, masked = masked, onClick = { onOpenExpenseDetail(exp) })
            }
        }

        item { Spacer(Modifier.height(20.dp)) }
    }

    if (showInviteQr) {
        val invitePayload = "splitup://join?group=${group.id}&name=${group.name.take(30)}"
        AlertDialog(
            onDismissRequest = { showInviteQr = false },
            title = { Text("Invite to ${group.name}", style = MaterialTheme.typography.headlineSmall) },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    QrCodeView(payload = invitePayload, size = 196.dp)
                    Text(
                        text = invitePayload,
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = LedgerMonoFont),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedButton(
                        onClick = {
                            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                this.type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, "Join my SplitUp group \"${group.name}\": $invitePayload")
                            }
                            context.startActivity(Intent.createChooser(sendIntent, "Share Group Invite"))
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Share Invite Link")
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showInviteQr = false }) { Text("Done") } }
        )
    }

    if (showAddMember) {
        AlertDialog(
            onDismissRequest = { showAddMember = false },
            title = { Text("Add Member or Guest") },
            text = {
                OutlinedTextField(
                    value = newMemberName,
                    onValueChange = { newMemberName = it },
                    label = { Text("Member name") },
                    placeholder = { Text("e.g. Dev, Sara (Guest)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (newMemberName.isNotBlank()) {
                            onAddMember(newMemberName.trim())
                            newMemberName = ""
                            showAddMember = false
                        }
                    }
                ) { Text("Add") }
            },
            dismissButton = { TextButton(onClick = { showAddMember = false }) { Text("Cancel") } }
        )
    }
}
