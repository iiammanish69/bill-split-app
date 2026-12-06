package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.TrendingDown
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Calculate
import androidx.compose.material.icons.outlined.DocumentScanner
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.ApprovalStatus
import com.example.domain.CurrencyCode
import com.example.domain.CurrencyFormatter
import com.example.domain.ExpenseCategory
import com.example.domain.ExpenseGroup
import com.example.domain.ExpenseRecord
import com.example.domain.GroupType
import com.example.domain.SettlementRecord
import com.example.domain.SettlementStatus
import com.example.domain.SettlementSuggestion
import com.example.ui.components.AnimatedBalanceText
import com.example.ui.components.BalanceDirectionBadge
import com.example.ui.components.EditorialEmptyState
import com.example.ui.components.HairlineCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.SplitUpBrandRow
import com.example.ui.components.StatusChip
import com.example.ui.components.categoryIcon
import com.example.ui.components.groupTypeIcon
import com.example.ui.theme.LedgerMonoFont
import com.example.ui.theme.SplitUpColors
import com.example.viewmodel.SplitUpUiState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun HomeDashboardScreen(
    state: SplitUpUiState,
    onTogglePrivacy: () -> Unit,
    onOpenSearch: () -> Unit,
    onOpenAnalytics: () -> Unit,
    onOpenAssistant: () -> Unit,
    onOpenAddExpense: (initialMode: Int) -> Unit,
    onOpenQuickCalculator: () -> Unit,
    onOpenGroup: (String) -> Unit,
    onOpenGroupsTab: () -> Unit,
    onOpenExpenseDetail: (ExpenseRecord) -> Unit,
    onSettleSuggestion: (SettlementSuggestion) -> Unit,
    onConfirmSettlement: (SettlementRecord) -> Unit,
    onRequestSignInFromDemo: () -> Unit,
    modifier: Modifier = Modifier
) {
    val masked = state.profile.privacyEnabled
    val curr = state.summary.currency
    val ext = SplitUpColors.current
    val activeGroups = state.groups.filter { !it.archived }
    val pendingConfirmations = state.settlements.filter {
        val st = SettlementStatus.safeValueOf(it.status)
        st == SettlementStatus.INITIATED || st == SettlementStatus.AWAITING_CONFIRMATION || st == SettlementStatus.MARKED_PAID
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        // Editorial Top Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SplitUpBrandRow(compact = true)
                    if (state.demoMode) {
                        StatusChip(
                            text = "DEMO",
                            containerColor = ext.warningContainer,
                            contentColor = ext.warning,
                            modifier = Modifier
                                .clickable(onClick = onRequestSignInFromDemo)
                                .testTag("demo_badge_chip")
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onTogglePrivacy,
                        modifier = Modifier.testTag("privacy_toggle_button")
                    ) {
                        Icon(
                            imageVector = if (masked) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                            contentDescription = if (masked) "Show amounts" else "Hide amounts",
                            tint = MaterialTheme.colorScheme.onBackground
                        )
                    }
                    IconButton(
                        onClick = onOpenSearch,
                        modifier = Modifier.testTag("global_search_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Search,
                            contentDescription = "Search expenses and groups",
                            tint = MaterialTheme.colorScheme.onBackground
                        )
                    }
                    IconButton(
                        onClick = onOpenAssistant,
                        modifier = Modifier.testTag("ai_assistant_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.AutoAwesome,
                            contentDescription = "AI Financial Assistant",
                            tint = MaterialTheme.colorScheme.onBackground
                        )
                    }
                }
            }
        }

        // Demo Mode Notice Strip (when exploring locally before signing in)
        if (state.demoMode) {
            item {
                HairlineCard(
                    onClick = onRequestSignInFromDemo,
                    backgroundColor = MaterialTheme.colorScheme.surfaceVariant,
                    contentPadding = 12.dp
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Local Demo Workspace",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Exploring sample data on-device. Tap to sign in with Google for cloud sync.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = "Sign in with Google",
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }

        // Hero Net Balance Module
        item {
            HairlineCard(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = 20.dp
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "NET BALANCE",
                        style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 1.3.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    BalanceDirectionBadge(
                        netMinor = state.summary.netBalanceMinor,
                        currency = curr,
                        masked = masked
                    )
                }

                Spacer(Modifier.height(10.dp))

                AnimatedBalanceText(
                    amountMinor = state.summary.netBalanceMinor,
                    currency = curr,
                    masked = masked,
                    showSign = state.summary.netBalanceMinor != 0L,
                    style = MaterialTheme.typography.displayLarge,
                    color = when {
                        state.summary.netBalanceMinor > 0L -> ext.positive
                        state.summary.netBalanceMinor < 0L -> ext.negative
                        else -> MaterialTheme.colorScheme.onSurface
                    }
                )

                Spacer(Modifier.height(18.dp))
                HorizontalDivider(color = ext.hairline, thickness = 1.dp)
                Spacer(Modifier.height(16.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                Icons.AutoMirrored.Filled.TrendingUp,
                                contentDescription = "Owed to you",
                                tint = ext.positive,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "OWED TO YOU",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.height(4.dp))
                        AnimatedBalanceText(
                            amountMinor = state.summary.totalOwedToYouMinor,
                            currency = curr,
                            masked = masked,
                            style = MaterialTheme.typography.headlineMedium,
                            color = ext.positive
                        )
                    }

                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .height(42.dp)
                            .background(ext.hairline)
                    )

                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                Icons.AutoMirrored.Filled.TrendingDown,
                                contentDescription = "You owe",
                                tint = ext.negative,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "YOU OWE",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.height(4.dp))
                        AnimatedBalanceText(
                            amountMinor = state.summary.totalYouOweMinor,
                            currency = curr,
                            masked = masked,
                            style = MaterialTheme.typography.headlineMedium,
                            color = ext.negative
                        )
                    }
                }
            }
        }

        // Quick Action Utility Row
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                QuickActionTile(
                    icon = Icons.Outlined.DocumentScanner,
                    label = "Scan Bill",
                    modifier = Modifier.weight(1f).testTag("quick_scan_receipt"),
                    onClick = { onOpenAddExpense(1) }
                )
                QuickActionTile(
                    icon = Icons.Outlined.Mic,
                    label = "Voice / AI",
                    modifier = Modifier.weight(1f).testTag("quick_voice_add"),
                    onClick = { onOpenAddExpense(2) }
                )
                QuickActionTile(
                    icon = Icons.Outlined.Calculate,
                    label = "Quick Split",
                    modifier = Modifier.weight(1f).testTag("quick_calculator"),
                    onClick = onOpenQuickCalculator
                )
                QuickActionTile(
                    icon = Icons.Outlined.BarChart,
                    label = "Analytics",
                    modifier = Modifier.weight(1f).testTag("quick_analytics"),
                    onClick = onOpenAnalytics
                )
            }
        }

        // Personal Spending Summary & Budget Gauge (Personal Share vs Upfront Paid)
        item {
            val budget = state.profile.monthlyBudgetMinor
            val share = state.summary.monthlyPersonalShareMinor
            val progress = if (budget > 0L) (share.toFloat() / budget.toFloat()).coerceIn(0f, 1f) else 0f
            val overBudget = budget > 0L && share > budget

            HairlineCard(
                modifier = Modifier.fillMaxWidth(),
                onClick = onOpenAnalytics,
                contentPadding = 16.dp
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "THIS MONTH · PERSONAL SHARE",
                        style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "Insights →",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom
                ) {
                    AnimatedBalanceText(
                        amountMinor = share,
                        currency = curr,
                        masked = masked,
                        style = MaterialTheme.typography.headlineLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (budget > 0L) {
                        Text(
                            text = "of ${CurrencyFormatter.formatCompactMinor(budget, curr, masked)}",
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = LedgerMonoFont),
                            color = if (overBudget) ext.negative else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                if (budget > 0L) {
                    Spacer(Modifier.height(10.dp))
                    LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(4.dp)),
                        color = if (overBudget) ext.negative else MaterialTheme.colorScheme.onSurface,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant,
                        strokeCap = StrokeCap.Round
                    )
                }
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Paid upfront: ${CurrencyFormatter.formatCompactMinor(state.summary.monthlyUpfrontPaidMinor, curr, masked)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "Avg/day: ${CurrencyFormatter.formatCompactMinor(state.summary.averageDailyMinor, curr, masked)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Pending Payment Confirmations (Multi-stage UPI/Manual workflow)
        if (pendingConfirmations.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionHeader(title = "Pending Confirmations")
                    pendingConfirmations.take(3).forEach { settlement ->
                        val sCurr = CurrencyCode.safeValueOf(settlement.currency)
                        val st = SettlementStatus.safeValueOf(settlement.status)
                        HairlineCard(contentPadding = 14.dp) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${settlement.fromMember} → ${settlement.toMember}",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "${st.label} · ${settlement.groupName.ifBlank { "Direct" }}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = ext.warning
                                    )
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = CurrencyFormatter.formatCompactMinor(settlement.amountMinor, sCurr, masked),
                                        style = MaterialTheme.typography.labelLarge.copy(fontFamily = LedgerMonoFont),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(ext.positive)
                                            .clickable { onConfirmSettlement(settlement) }
                                            .padding(horizontal = 10.dp, vertical = 6.dp)
                                            .testTag("confirm_settlement_${settlement.id}")
                                    ) {
                                        Text(
                                            text = "Confirm",
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                            color = MaterialTheme.colorScheme.onPrimary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Upcoming Simplified Settlements
        if (state.allSuggestions.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionHeader(title = "Suggested Settlements")
                    state.allSuggestions.take(4).forEach { suggestion ->
                        val isIncoming = suggestion.toMember == "You"
                        HairlineCard(
                            onClick = { onSettleSuggestion(suggestion) },
                            contentPadding = 14.dp
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(38.dp)
                                            .clip(CircleShape)
                                            .background(if (isIncoming) ext.positiveContainer else ext.negativeContainer),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            Icons.Outlined.Payments,
                                            contentDescription = "Settle",
                                            tint = if (isIncoming) ext.positive else ext.negative,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    Column {
                                        Text(
                                            text = "${suggestion.fromMember} pays ${suggestion.toMember}",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = suggestion.groupName.ifBlank { "Direct split" },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = CurrencyFormatter.formatCompactMinor(suggestion.amountMinor, suggestion.currency, masked),
                                        style = MaterialTheme.typography.titleMedium.copy(fontFamily = LedgerMonoFont),
                                        color = if (isIncoming) ext.positive else ext.negative
                                    )
                                    Text(
                                        text = if (isIncoming) "Remind / Confirm" else "Settle via UPI →",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Active Groups Horizontal Rail
        if (activeGroups.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionHeader(
                        title = "Active Groups",
                        actionLabel = "View all",
                        onActionClick = onOpenGroupsTab
                    )
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(activeGroups, key = { it.id }) { grp ->
                            val grpCurr = CurrencyCode.safeValueOf(grp.currency)
                            val grpExp = state.expenses.filter { it.groupId == grp.id }
                            val totalSpent = grpExp.sumOf { it.amountMinor }
                            val type = GroupType.safeValueOf(grp.groupType)
                            HairlineCard(
                                modifier = Modifier.width(204.dp),
                                onClick = { onOpenGroup(grp.id) },
                                contentPadding = 14.dp
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = groupTypeIcon(type),
                                        contentDescription = type.label,
                                        tint = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    StatusChip(
                                        text = type.label.uppercase(),
                                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Spacer(Modifier.height(12.dp))
                                Text(
                                    text = grp.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${grp.memberNames.size} members",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(Modifier.height(10.dp))
                                Text(
                                    text = CurrencyFormatter.formatCompactMinor(totalSpent, grpCurr, masked),
                                    style = MaterialTheme.typography.titleMedium.copy(fontFamily = LedgerMonoFont),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }
        }

        // Frequent Contacts
        if (state.frequentContacts.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionHeader(title = "Frequent People")
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(state.frequentContacts) { person ->
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(20.dp))
                                    .background(MaterialTheme.colorScheme.surface)
                                    .border(1.dp, ext.hairline, RoundedCornerShape(20.dp))
                                    .clickable { onOpenAddExpense(0) }
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(24.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primary),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = person.take(1).uppercase(),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onPrimary
                                    )
                                }
                                Text(
                                    text = person,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }
        }

        // Recent Expenses or Clean New-User Empty State
        item {
            SectionHeader(
                title = "Recent Expenses",
                actionLabel = if (state.expenses.isNotEmpty()) "+ New" else null,
                onActionClick = { onOpenAddExpense(0) }
            )
        }

        if (state.expenses.isEmpty()) {
            item {
                EditorialEmptyState(
                    icon = Icons.Outlined.ReceiptLong,
                    title = "Your ledger is clean",
                    subtitle = "Add your first shared expense, scan a restaurant receipt, or create a trip group to begin tracking balances.",
                    actionLabel = "Add First Expense",
                    onAction = { onOpenAddExpense(0) }
                )
            }
        } else {
            items(state.expenses.take(12), key = { it.id }) { expense ->
                ExpenseRowCard(
                    expense = expense,
                    masked = masked,
                    onClick = { onOpenExpenseDetail(expense) }
                )
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
private fun QuickActionTile(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    HairlineCard(
        modifier = modifier,
        onClick = onClick,
        contentPadding = 12.dp
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun ExpenseRowCard(
    expense: ExpenseRecord,
    masked: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = SplitUpColors.current
    val curr = CurrencyCode.safeValueOf(expense.currency)
    val cat = ExpenseCategory.safeValueOf(expense.category)
    val status = ApprovalStatus.safeValueOf(expense.approvalStatus)
    val dateLabel = SimpleDateFormat("dd MMM", Locale.getDefault()).format(Date(expense.expenseEpochMillis))

    val myPaid = expense.payersMap["You"] ?: 0L
    val myShare = expense.sharesMap["You"] ?: 0L
    val netImpact = myPaid - myShare

    HairlineCard(
        modifier = modifier.fillMaxWidth(),
        onClick = onClick,
        contentPadding = 14.dp
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = categoryIcon(cat),
                    contentDescription = cat.label,
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(20.dp)
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = expense.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (status == ApprovalStatus.DISPUTED) {
                        StatusChip("DISPUTED", ext.negativeContainer, ext.negative)
                    } else if (status == ApprovalStatus.PENDING) {
                        StatusChip("REVIEW", ext.warningContainer, ext.warning)
                    }
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "$dateLabel · ${expense.groupName.ifBlank { "Personal" }} · ${expense.payersMap.keys.joinToString(" & ")} paid",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = CurrencyFormatter.formatCompactMinor(expense.amountMinor, curr, masked),
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontFamily = LedgerMonoFont,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = MaterialTheme.colorScheme.onSurface
                )
                val impactLabel = when {
                    expense.splitMethod == "PERSONAL" -> "Personal"
                    netImpact > 0L -> "Lent ${CurrencyFormatter.formatCompactMinor(netImpact, curr, masked)}"
                    netImpact < 0L -> "Owe ${CurrencyFormatter.formatCompactMinor(-netImpact, curr, masked)}"
                    else -> "Settled"
                }
                Text(
                    text = impactLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = when {
                        expense.splitMethod == "PERSONAL" -> MaterialTheme.colorScheme.onSurfaceVariant
                        netImpact > 0L -> ext.positive
                        netImpact < 0L -> ext.negative
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
            }
        }
    }
}
