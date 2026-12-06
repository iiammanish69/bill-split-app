package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.ActivityType
import com.example.domain.CurrencyCode
import com.example.domain.CurrencyFormatter
import com.example.domain.ExpenseRecord
import com.example.ui.components.EditorialEmptyState
import com.example.ui.components.HairlineCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusChip
import com.example.ui.components.categoryIcon
import com.example.ui.theme.LedgerMonoFont
import com.example.ui.theme.SplitUpColors
import com.example.viewmodel.AssistantMessage
import com.example.viewmodel.SplitUpUiState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ActivityScreen(
    state: SplitUpUiState,
    initialFocusSearch: Boolean = false,
    onOpenGroup: (String) -> Unit,
    onOpenExpenseDetail: (ExpenseRecord) -> Unit,
    modifier: Modifier = Modifier
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedFilter by remember { mutableStateOf("ALL") }
    val masked = state.profile.privacyEnabled
    val ext = SplitUpColors.current

    val q = searchQuery.trim().lowercase(Locale.getDefault())
    val matchingExpenses = remember(state.expenses, q) {
        if (q.isEmpty()) emptyList()
        else state.expenses.filter { exp ->
            exp.title.lowercase(Locale.getDefault()).contains(q) ||
                exp.groupName.lowercase(Locale.getDefault()).contains(q) ||
                exp.category.lowercase(Locale.getDefault()).contains(q) ||
                exp.notes.lowercase(Locale.getDefault()).contains(q) ||
                exp.merchantName.orEmpty().lowercase(Locale.getDefault()).contains(q)
        }
    }
    val matchingGroups = remember(state.groups, q) {
        if (q.isEmpty()) emptyList()
        else state.groups.filter { grp ->
            grp.name.lowercase(Locale.getDefault()).contains(q) ||
                grp.memberNames.any { it.lowercase(Locale.getDefault()).contains(q) } ||
                grp.destination.orEmpty().lowercase(Locale.getDefault()).contains(q)
        }
    }

    val filteredActivities = remember(state.activities, selectedFilter) {
        when (selectedFilter) {
            "EXPENSES" -> state.activities.filter { it.activityType.startsWith("EXPENSE") }
            "SETTLEMENTS" -> state.activities.filter { it.activityType.startsWith("SETTLEMENT") }
            "GROUPS" -> state.activities.filter { it.activityType == ActivityType.GROUP_CREATED.name }
            else -> state.activities
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Activity & Search", style = MaterialTheme.typography.headlineLarge)
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search expenses, groups, people, merchants…") },
                    leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = "Search") },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Outlined.Close, contentDescription = "Clear search")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().testTag("activity_search_input")
                )
            }
        }

        if (q.isNotEmpty()) {
            if (matchingGroups.isNotEmpty()) {
                item { SectionHeader(title = "Matching Groups (${matchingGroups.size})") }
                items(matchingGroups, key = { "sg_${it.id}" }) { grp ->
                    HairlineCard(onClick = { onOpenGroup(grp.id) }, contentPadding = 14.dp) {
                        Text(grp.name, style = MaterialTheme.typography.titleMedium)
                        Text(
                            "${grp.memberNames.joinToString(", ")}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            if (matchingExpenses.isNotEmpty()) {
                item { SectionHeader(title = "Matching Expenses (${matchingExpenses.size})") }
                items(matchingExpenses, key = { "se_${it.id}" }) { exp ->
                    ExpenseRowCard(expense = exp, masked = masked, onClick = { onOpenExpenseDetail(exp) })
                }
            }
            if (matchingGroups.isEmpty() && matchingExpenses.isEmpty()) {
                item {
                    EditorialEmptyState(
                        icon = Icons.Outlined.Search,
                        title = "No results for \"$searchQuery\"",
                        subtitle = "Try searching by merchant name, friend, category, or group title."
                    )
                }
            }
        } else {
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("ALL" to "All", "EXPENSES" to "Expenses", "SETTLEMENTS" to "Settlements", "GROUPS" to "Groups").forEach { (key, label) ->
                        item {
                            FilterChip(
                                selected = selectedFilter == key,
                                onClick = { selectedFilter = key },
                                label = { Text(label) }
                            )
                        }
                    }
                }
            }

            if (filteredActivities.isEmpty()) {
                item {
                    EditorialEmptyState(
                        icon = Icons.Outlined.History,
                        title = "No activity yet",
                        subtitle = "Every expense, edit, dispute, settlement, and group action is logged chronologically here."
                    )
                }
            } else {
                items(filteredActivities, key = { it.id }) { entry ->
                    val type = ActivityType.safeValueOf(entry.activityType)
                    val curr = CurrencyCode.safeValueOf(entry.currency)
                    val tsMillis = entry.createdAt?.toDate()?.time ?: System.currentTimeMillis()
                    val timeLabel = SimpleDateFormat("dd MMM · hh:mm a", Locale.getDefault()).format(Date(tsMillis))
                    HairlineCard(contentPadding = 14.dp) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Top
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                StatusChip(
                                    text = type.label.uppercase(),
                                    containerColor = when (type) {
                                        ActivityType.SETTLEMENT_CONFIRMED -> ext.positiveContainer
                                        ActivityType.EXPENSE_DISPUTED, ActivityType.EXPENSE_DELETED -> ext.negativeContainer
                                        else -> MaterialTheme.colorScheme.surfaceVariant
                                    },
                                    contentColor = when (type) {
                                        ActivityType.SETTLEMENT_CONFIRMED -> ext.positive
                                        ActivityType.EXPENSE_DISPUTED, ActivityType.EXPENSE_DELETED -> ext.negative
                                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                )
                                Spacer(Modifier.height(6.dp))
                                Text(entry.title, style = MaterialTheme.typography.titleMedium)
                                if (entry.subtitle.isNotBlank()) {
                                    Text(entry.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Spacer(Modifier.height(4.dp))
                                Text(timeLabel, style = MaterialTheme.typography.labelSmall, color = ext.subtleText)
                            }
                            if (entry.amountMinor > 0L) {
                                Text(
                                    text = CurrencyFormatter.formatCompactMinor(entry.amountMinor, curr, masked),
                                    style = MaterialTheme.typography.titleSmall.copy(fontFamily = LedgerMonoFont)
                                )
                            }
                        }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
fun AnalyticsScreen(
    state: SplitUpUiState,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    val summary = state.summary
    val curr = summary.currency
    val masked = state.profile.privacyEnabled
    val ext = SplitUpColors.current
    val primaryBarColor = MaterialTheme.colorScheme.onSurface
    val secondaryBarColor = ext.positive

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("analytics_back_button")) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                }
                Column {
                    Text("Spending Analytics", style = MaterialTheme.typography.headlineLarge)
                    Text("Personal share vs upfront paid · ${curr.name}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }

        // Key Metrics Grid
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                HairlineCard(modifier = Modifier.weight(1f), contentPadding = 14.dp) {
                    Text("PERSONAL SHARE", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        CurrencyFormatter.formatCompactMinor(summary.monthlyPersonalShareMinor, curr, masked),
                        style = MaterialTheme.typography.headlineMedium.copy(fontFamily = LedgerMonoFont)
                    )
                    Text("True monthly cost", style = MaterialTheme.typography.labelSmall, color = ext.subtleText)
                }
                HairlineCard(modifier = Modifier.weight(1f), contentPadding = 14.dp) {
                    Text("UPFRONT PAID", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        CurrencyFormatter.formatCompactMinor(summary.monthlyUpfrontPaidMinor, curr, masked),
                        style = MaterialTheme.typography.headlineMedium.copy(fontFamily = LedgerMonoFont),
                        color = ext.positive
                    )
                    Text("Includes group bills", style = MaterialTheme.typography.labelSmall, color = ext.subtleText)
                }
            }
        }

        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                HairlineCard(modifier = Modifier.weight(1f), contentPadding = 14.dp) {
                    Text("AVG DAILY SPEND", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        CurrencyFormatter.formatCompactMinor(summary.averageDailyMinor, curr, masked),
                        style = MaterialTheme.typography.titleLarge.copy(fontFamily = LedgerMonoFont)
                    )
                }
                HairlineCard(modifier = Modifier.weight(1f), contentPadding = 14.dp) {
                    Text("RECURRING / MO", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        CurrencyFormatter.formatCompactMinor(summary.recurringMonthlyMinor, curr, masked),
                        style = MaterialTheme.typography.titleLarge.copy(fontFamily = LedgerMonoFont)
                    )
                }
            }
        }

        // 6-Month Bar Chart (Personal Share vs Upfront Paid)
        item {
            HairlineCard(contentPadding = 16.dp) {
                Text("6-MONTH SPENDING TREND", style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.sp), color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Box(Modifier.size(8.dp).clip(CircleShape).background(primaryBarColor))
                        Text("Your Share", style = MaterialTheme.typography.labelSmall)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Box(Modifier.size(8.dp).clip(CircleShape).background(secondaryBarColor))
                        Text("Upfront Paid", style = MaterialTheme.typography.labelSmall)
                    }
                }
                Spacer(Modifier.height(14.dp))
                val maxVal = summary.monthlyPoints.maxOfOrNull { maxOf(it.personalShareMinor, it.upfrontPaidMinor) }?.coerceAtLeast(1L) ?: 1L
                Canvas(modifier = Modifier.fillMaxWidth().height(140.dp)) {
                    val count = summary.monthlyPoints.size.coerceAtLeast(1)
                    val groupW = size.width / count
                    val barW = (groupW * 0.28f).coerceAtMost(24f)
                    summary.monthlyPoints.forEachIndexed { idx, pt ->
                        val centerX = groupW * idx + groupW / 2f
                        val h1 = (pt.personalShareMinor.toFloat() / maxVal.toFloat()) * (size.height - 8f)
                        val h2 = (pt.upfrontPaidMinor.toFloat() / maxVal.toFloat()) * (size.height - 8f)
                        drawRoundRect(
                            color = primaryBarColor,
                            topLeft = Offset(centerX - barW - 2f, size.height - h1.coerceAtLeast(4f)),
                            size = Size(barW, h1.coerceAtLeast(4f)),
                            cornerRadius = CornerRadius(6f, 6f)
                        )
                        drawRoundRect(
                            color = secondaryBarColor,
                            topLeft = Offset(centerX + 2f, size.height - h2.coerceAtLeast(4f)),
                            size = Size(barW, h2.coerceAtLeast(4f)),
                            cornerRadius = CornerRadius(6f, 6f)
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround) {
                    summary.monthlyPoints.forEach { pt ->
                        Text(pt.monthLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }

        // Category Breakdown with Accessible Textual Summary
        item {
            HairlineCard(contentPadding = 16.dp) {
                Text("CATEGORY BREAKDOWN (THIS MONTH)", style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.sp), color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(12.dp))
                if (summary.categoryBreakdowns.isEmpty()) {
                    Text("No expenses recorded this month yet.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    summary.categoryBreakdowns.forEach { item ->
                        val animatedWidth by animateFloatAsState(
                            targetValue = item.sharePercent,
                            animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                            label = "cat_bar_${item.category.name}"
                        )
                        Column(modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Icon(categoryIcon(item.category), contentDescription = item.category.label, modifier = Modifier.size(16.dp))
                                    Text(item.category.label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                                }
                                Text(
                                    "${CurrencyFormatter.formatCompactMinor(item.amountMinor, curr, masked)} (${(item.sharePercent * 100).toInt()}%)",
                                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = LedgerMonoFont)
                                )
                            }
                            Spacer(Modifier.height(5.dp))
                            Box(
                                modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)).background(MaterialTheme.colorScheme.surfaceVariant)
                            ) {
                                Box(
                                    modifier = Modifier.fillMaxWidth(animatedWidth.coerceIn(0.03f, 1f)).height(6.dp).clip(RoundedCornerShape(3.dp)).background(primaryBarColor)
                                )
                            }
                        }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(20.dp)) }
    }
}

@Composable
fun AiAssistantScreen(
    consentGranted: Boolean,
    messages: List<AssistantMessage>,
    loading: Boolean,
    error: String?,
    onGrantConsent: () -> Unit,
    onAskQuestion: (String) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    var input by remember { mutableStateOf("") }
    val quickPrompts = listOf(
        "How much did I spend on food this month?",
        "Who owes me the most money?",
        "Am I exceeding my monthly budget?",
        "Compare my personal share vs upfront paid."
    )

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("assistant_back_button")) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
            }
            Column {
                Text("Financial Assistant", style = MaterialTheme.typography.headlineSmall)
                Text("Grounded strictly on your verified ledger totals", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        HorizontalDivider(color = SplitUpColors.current.hairline)

        if (!consentGranted) {
            Box(
                modifier = Modifier.fillMaxSize().padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                HairlineCard(contentPadding = 22.dp) {
                    Icon(Icons.Outlined.Lock, contentDescription = "Privacy consent", modifier = Modifier.size(28.dp))
                    Spacer(Modifier.height(12.dp))
                    Text("Explicit AI Data Permission", style = MaterialTheme.typography.headlineSmall)
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "SplitUp calculates your balances and category totals deterministically on-device. Grant permission to share your aggregated summary with Gemini via Firebase AI Logic so it can explain your finances.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(16.dp))
                    Button(
                        onClick = onGrantConsent,
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("grant_ai_consent_button"),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text("Allow AI Summary Analysis")
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (messages.isEmpty()) {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("SUGGESTED QUESTIONS", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            quickPrompts.forEach { q ->
                                HairlineCard(
                                    onClick = { onAskQuestion(q) },
                                    contentPadding = 14.dp
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        Icon(Icons.Outlined.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Text(q, style = MaterialTheme.typography.bodyMedium)
                                    }
                                }
                            }
                        }
                    }
                }

                items(messages, key = { it.id }) { msg ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = if (msg.fromUser) Arrangement.End else Arrangement.Start
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    if (msg.fromUser) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.surface
                                )
                                .border(
                                    width = if (msg.fromUser) 0.dp else 1.dp,
                                    color = SplitUpColors.current.hairline,
                                    shape = RoundedCornerShape(12.dp)
                                )
                                .padding(horizontal = 14.dp, vertical = 10.dp)
                        ) {
                            if (msg.streaming && msg.text.isBlank()) {
                                CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                            } else {
                                Text(
                                    text = msg.text,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (msg.fromUser) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }

                if (error != null) {
                    item {
                        Text(error, style = MaterialTheme.typography.bodySmall, color = SplitUpColors.current.negative)
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it },
                    placeholder = { Text("Ask about your balances, trips, budgets…") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f).testTag("assistant_input")
                )
                IconButton(
                    onClick = {
                        if (input.isNotBlank() && !loading) {
                            val q = input
                            input = ""
                            onAskQuestion(q)
                        }
                    },
                    enabled = input.isNotBlank() && !loading,
                    modifier = Modifier.testTag("assistant_send_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send question")
                }
            }
        }
    }
}
