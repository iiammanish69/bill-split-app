package com.example.domain

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.pow
import kotlin.math.roundToLong

object CurrencyFormatter {

    fun formatMinor(
        amountMinor: Long,
        currency: CurrencyCode = CurrencyCode.INR,
        masked: Boolean = false,
        showSign: Boolean = false
    ): String {
        if (masked) return "••••••"
        val isNegative = amountMinor < 0
        val absMinor = abs(amountMinor)
        val signPrefix = when {
            isNegative -> "−"
            showSign && amountMinor > 0 -> "+"
            else -> ""
        }
        if (currency.decimals == 0) {
            return "$signPrefix${currency.symbol}${formatIntegerWithGrouping(absMinor, currency == CurrencyCode.INR)}"
        }
        val divisor = 10.0.pow(currency.decimals).toLong()
        val major = absMinor / divisor
        val minor = absMinor % divisor
        val majorFormatted = formatIntegerWithGrouping(major, currency == CurrencyCode.INR)
        val minorStr = minor.toString().padStart(currency.decimals, '0')
        return "$signPrefix${currency.symbol}$majorFormatted.$minorStr"
    }

    fun formatCompactMinor(
        amountMinor: Long,
        currency: CurrencyCode = CurrencyCode.INR,
        masked: Boolean = false
    ): String {
        if (masked) return "••••"
        val absMinor = abs(amountMinor)
        val sign = if (amountMinor < 0) "−" else ""
        val divisor = if (currency.decimals == 0) 1L else 10.0.pow(currency.decimals).toLong()
        val major = absMinor / divisor
        val minor = absMinor % divisor
        val majorStr = formatIntegerWithGrouping(major, currency == CurrencyCode.INR)
        return if (minor == 0L || currency.decimals == 0) {
            "$sign${currency.symbol}$majorStr"
        } else {
            val minorStr = minor.toString().padStart(currency.decimals, '0')
            "$sign${currency.symbol}$majorStr.$minorStr"
        }
    }

    fun parseMajorToMinor(input: String, currency: CurrencyCode = CurrencyCode.INR): Long {
        val cleaned = input.replace(",", "").replace(" ", "").trim()
        if (cleaned.isEmpty()) return 0L
        val parsed = cleaned.toDoubleOrNull() ?: return 0L
        if (parsed < 0.0) return 0L
        val multiplier = 10.0.pow(currency.decimals)
        return (parsed * multiplier).roundToLong()
    }

    fun minorToEditableMajor(amountMinor: Long, currency: CurrencyCode = CurrencyCode.INR): String {
        if (amountMinor <= 0L) return ""
        if (currency.decimals == 0) return amountMinor.toString()
        val divisor = 10.0.pow(currency.decimals).toLong()
        val major = amountMinor / divisor
        val minor = amountMinor % divisor
        return if (minor == 0L) major.toString()
        else "$major.${minor.toString().padStart(currency.decimals, '0')}"
    }

    private fun formatIntegerWithGrouping(value: Long, indianGrouping: Boolean): String {
        val raw = value.toString()
        if (raw.length <= 3) return raw
        return if (indianGrouping) {
            val lastThree = raw.takeLast(3)
            val rest = raw.dropLast(3)
            val groupedRest = rest.reversed().chunked(2).joinToString(",").reversed()
            "$groupedRest,$lastThree"
        } else {
            raw.reversed().chunked(3).joinToString(",").reversed()
        }
    }
}

data class SplitValidationResult(
    val valid: Boolean,
    val shares: Map<String, Long>,
    val errorMessage: String? = null
)

object FinancialEngine {

    /**
     * Exact equal split in minor units.
     * Distributes remainder deterministically (+1 minor unit to first `r` participants in sorted order).
     */
    fun splitEqual(totalMinor: Long, participants: List<String>): SplitValidationResult {
        val clean = participants.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        if (totalMinor <= 0L) return SplitValidationResult(false, emptyMap(), "Amount must be greater than zero.")
        if (clean.isEmpty()) return SplitValidationResult(false, emptyMap(), "Select at least one participant.")

        val sorted = clean.sorted()
        val base = totalMinor / sorted.size
        val remainder = (totalMinor % sorted.size).toInt()
        val result = linkedMapOf<String, Long>()
        sorted.forEachIndexed { index, member ->
            result[member] = base + if (index < remainder) 1L else 0L
        }
        return SplitValidationResult(true, result)
    }

    /**
     * Exact amount split: validates that all entered shares sum strictly to totalMinor.
     */
    fun splitExact(totalMinor: Long, exactSharesMinor: Map<String, Long>): SplitValidationResult {
        if (totalMinor <= 0L) return SplitValidationResult(false, emptyMap(), "Amount must be greater than zero.")
        val cleaned = exactSharesMinor.filterValues { it >= 0L }
        if (cleaned.isEmpty()) return SplitValidationResult(false, emptyMap(), "Enter exact shares for participants.")
        if (exactSharesMinor.values.any { it < 0L }) {
            return SplitValidationResult(false, emptyMap(), "Shares cannot be negative.")
        }
        val sum = cleaned.values.sum()
        if (sum != totalMinor) {
            val diff = totalMinor - sum
            val hint = if (diff > 0) "Remaining to assign: $diff minor units" else "Exceeds total by ${abs(diff)} minor units"
            return SplitValidationResult(false, cleaned, "Exact shares do not match total. $hint")
        }
        return SplitValidationResult(true, cleaned.filterValues { it > 0L }.ifEmpty { cleaned })
    }

    /**
     * Percentage split using basis points (100.00% = 10_000 bps) or Double percentages summing to 100.0.
     * Uses Largest Remainder Method (Hamilton's method) with alphabetical tie-breaking so sum == totalMinor ALWAYS.
     */
    fun splitByPercentages(totalMinor: Long, percentages: Map<String, Double>): SplitValidationResult {
        if (totalMinor <= 0L) return SplitValidationResult(false, emptyMap(), "Amount must be greater than zero.")
        if (percentages.isEmpty()) return SplitValidationResult(false, emptyMap(), "Assign percentages to participants.")
        if (percentages.values.any { it < 0.0 }) {
            return SplitValidationResult(false, emptyMap(), "Percentages cannot be negative.")
        }
        val totalPct = percentages.values.sum()
        if (abs(totalPct - 100.0) > 0.01) {
            return SplitValidationResult(
                false,
                emptyMap(),
                "Percentages must add up to 100% (currently ${String.format(Locale.US, "%.2f", totalPct)}%)."
            )
        }
        val allocated = allocateByWeights(totalMinor, percentages)
        return SplitValidationResult(true, allocated)
    }

    /**
     * Share-based split (e.g., 2 shares, 1 share, 1 share).
     * Uses Largest Remainder Method deterministically.
     */
    fun splitByShares(totalMinor: Long, shareWeights: Map<String, Double>): SplitValidationResult {
        if (totalMinor <= 0L) return SplitValidationResult(false, emptyMap(), "Amount must be greater than zero.")
        val positive = shareWeights.filterValues { it > 0.0 }
        if (positive.isEmpty()) return SplitValidationResult(false, emptyMap(), "At least one participant needs > 0 shares.")
        if (shareWeights.values.any { it < 0.0 }) {
            return SplitValidationResult(false, emptyMap(), "Shares cannot be negative.")
        }
        val allocated = allocateByWeights(totalMinor, positive)
        return SplitValidationResult(true, allocated)
    }

    /**
     * Item-by-item split with proportional tax, service charge, tip, and discount distribution.
     * Supports multiple participants sharing the same line item.
     */
    fun splitItemized(
        items: List<ReceiptLineItem>,
        taxMinor: Long = 0L,
        serviceChargeMinor: Long = 0L,
        tipMinor: Long = 0L,
        discountMinor: Long = 0L
    ): SplitValidationResult {
        if (items.isEmpty()) return SplitValidationResult(false, emptyMap(), "Add at least one item.")
        val subtotalByMember = linkedMapOf<String, Long>()
        var subtotalTotal = 0L

        for (item in items) {
            if (item.totalMinor < 0L) {
                return SplitValidationResult(false, emptyMap(), "Item '${item.name}' cannot have negative price.")
            }
            val assignees = item.assignedMembers.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
            if (assignees.isEmpty()) {
                return SplitValidationResult(false, emptyMap(), "Assign '${item.name}' to at least one person.")
            }
            val lineTotal = item.totalMinor
            subtotalTotal += lineTotal
            val itemSplit = splitEqual(lineTotal, assignees)
            if (itemSplit.valid) {
                itemSplit.shares.forEach { (member, share) ->
                    subtotalByMember[member] = (subtotalByMember[member] ?: 0L) + share
                }
            }
        }

        val extrasMinor = taxMinor + serviceChargeMinor + tipMinor - discountMinor
        val grandTotal = subtotalTotal + extrasMinor
        if (grandTotal <= 0L) {
            return SplitValidationResult(false, emptyMap(), "Total after discount must be positive.")
        }

        if (extrasMinor == 0L || subtotalByMember.isEmpty()) {
            return SplitValidationResult(true, subtotalByMember)
        }

        val weights = subtotalByMember.mapValues { it.value.toDouble().coerceAtLeast(1.0) }
        val finalShares = allocateByWeights(grandTotal, weights)
        return SplitValidationResult(true, finalShares)
    }

    /**
     * Validates both payers and shares add up strictly to totalMinor.
     */
    fun validatePayersAndShares(
        totalMinor: Long,
        payers: Map<String, Long>,
        shares: Map<String, Long>
    ): String? {
        if (totalMinor <= 0L) return "Total amount must be greater than zero."
        if (payers.isEmpty()) return "Specify at least one payer."
        if (shares.isEmpty()) return "Specify at least one participant."
        if (payers.values.any { it < 0L } || shares.values.any { it < 0L }) {
            return "Amounts cannot be negative."
        }
        val payerSum = payers.values.sum()
        if (payerSum != totalMinor) {
            return "Payer contributions ($payerSum) must equal total ($totalMinor)."
        }
        val shareSum = shares.values.sum()
        if (shareSum != totalMinor) {
            return "Participant shares ($shareSum) must equal total ($totalMinor)."
        }
        return null
    }

    /**
     * Largest Remainder Method (Hamilton's method) with deterministic alphabetical tie-breaking.
     * Guarantees sum(result.values) == totalMinor with zero floating-point drift.
     */
    fun allocateByWeights(totalMinor: Long, weights: Map<String, Double>): Map<String, Long> {
        val entriesSorted = weights.entries
            .filter { it.value > 0.0 }
            .sortedBy { it.key }
        if (entriesSorted.isEmpty() || totalMinor <= 0L) return emptyMap()

        val totalWeight = entriesSorted.sumOf { it.value }
        data class Allocation(val key: String, val floorVal: Long, val remainder: Double)

        val allocations = entriesSorted.map { (key, weight) ->
            val exact = (totalMinor.toDouble() * weight) / totalWeight
            val floorVal = floor(exact).toLong()
            Allocation(key, floorVal, exact - floorVal)
        }

        var remaining = totalMinor - allocations.sumOf { it.floorVal }
        val sortedByRemainder = allocations.sortedWith(
            compareByDescending<Allocation> { it.remainder }.thenBy { it.key }
        )

        val result = linkedMapOf<String, Long>()
        allocations.forEach { result[it.key] = it.floorVal }

        var idx = 0
        while (remaining > 0L && sortedByRemainder.isNotEmpty()) {
            val target = sortedByRemainder[idx % sortedByRemainder.size]
            result[target.key] = (result[target.key] ?: 0L) + 1L
            remaining--
            idx++
        }
        return result
    }

    fun convertToBaseCurrencyMinor(amountMinor: Long, exchangeRateMillis: Long): Long {
        if (exchangeRateMillis == 1000L || exchangeRateMillis <= 0L) return amountMinor
        return ((amountMinor.toDouble() * exchangeRateMillis.toDouble()) / 1000.0).roundToLong()
    }
}

object DebtSimplifier {

    /**
     * Computes exact net balance per participant per currency.
     * Positive = participant is owed money; Negative = participant owes money.
     * Personal expenses (SplitMethod.PERSONAL) are excluded from group debts.
     * Settlements with status CONFIRMED or MARKED_PAID reduce balances accordingly.
     */
    fun computeBalancesByCurrency(
        expenses: List<ExpenseRecord>,
        settlements: List<SettlementRecord>
    ): Map<CurrencyCode, List<MemberBalance>> {
        val byCurrency = linkedMapOf<CurrencyCode, MutableMap<String, Long>>()

        for (expense in expenses) {
            if (SplitMethod.safeValueOf(expense.splitMethod) == SplitMethod.PERSONAL) continue
            val currency = CurrencyCode.safeValueOf(expense.currency)
            val ledger = byCurrency.getOrPut(currency) { linkedMapOf() }

            expense.payersMap.forEach { (member, paidMinor) ->
                ledger[member] = (ledger[member] ?: 0L) + paidMinor
            }
            expense.sharesMap.forEach { (member, shareMinor) ->
                ledger[member] = (ledger[member] ?: 0L) - shareMinor
            }
        }

        for (settlement in settlements) {
            val status = SettlementStatus.safeValueOf(settlement.status)
            if (status != SettlementStatus.CONFIRMED && status != SettlementStatus.MARKED_PAID) continue
            val currency = CurrencyCode.safeValueOf(settlement.currency)
            val ledger = byCurrency.getOrPut(currency) { linkedMapOf() }

            // fromMember paid toMember -> fromMember's debt decreases (+), toMember's credit decreases (-)
            ledger[settlement.fromMember] = (ledger[settlement.fromMember] ?: 0L) + settlement.amountMinor
            ledger[settlement.toMember] = (ledger[settlement.toMember] ?: 0L) - settlement.amountMinor
        }

        return byCurrency.mapValues { (currency, map) ->
            map.entries
                .sortedBy { it.key }
                .map { (member, net) -> MemberBalance(member, currency, net) }
        }
    }

    /**
     * Deterministic greedy debtor-to-creditor matching per currency.
     * Preserves every participant's exact net balance and never mixes incompatible currencies.
     */
    fun simplifyDebts(
        expenses: List<ExpenseRecord>,
        settlements: List<SettlementRecord>,
        groupId: String = "",
        groupName: String = ""
    ): List<SettlementSuggestion> {
        val balancesByCurrency = computeBalancesByCurrency(expenses, settlements)
        val suggestions = mutableListOf<SettlementSuggestion>()

        for ((currency, balances) in balancesByCurrency) {
            val debtors = balances
                .filter { it.netMinor < 0L }
                .map { it.memberName to abs(it.netMinor) }
                .sortedWith(compareByDescending<Pair<String, Long>> { it.second }.thenBy { it.first })
                .toMutableList()

            val creditors = balances
                .filter { it.netMinor > 0L }
                .map { it.memberName to it.netMinor }
                .sortedWith(compareByDescending<Pair<String, Long>> { it.second }.thenBy { it.first })
                .toMutableList()

            var d = 0
            var c = 0
            while (d < debtors.size && c < creditors.size) {
                val (debtorName, debtAmount) = debtors[d]
                val (creditorName, creditAmount) = creditors[c]
                val transfer = minOf(debtAmount, creditAmount)
                if (transfer > 0L) {
                    suggestions.add(
                        SettlementSuggestion(
                            fromMember = debtorName,
                            toMember = creditorName,
                            amountMinor = transfer,
                            currency = currency,
                            groupId = groupId,
                            groupName = groupName
                        )
                    )
                }
                val newDebt = debtAmount - transfer
                val newCredit = creditAmount - transfer
                debtors[d] = debtorName to newDebt
                creditors[c] = creditorName to newCredit
                if (newDebt == 0L) d++
                if (newCredit == 0L) c++
            }
        }
        return suggestions
    }

    /**
     * Raw (unsimplified) pairwise debts when debt simplification is toggled OFF for a group.
     */
    fun computeDirectPairwiseDebts(
        expenses: List<ExpenseRecord>,
        settlements: List<SettlementRecord>,
        groupId: String = "",
        groupName: String = ""
    ): List<SettlementSuggestion> {
        // Pair key: (debtor, creditor, currency) -> amountMinor
        val pairwise = linkedMapOf<Triple<String, String, CurrencyCode>, Long>()

        for (expense in expenses) {
            if (SplitMethod.safeValueOf(expense.splitMethod) == SplitMethod.PERSONAL) continue
            val currency = CurrencyCode.safeValueOf(expense.currency)
            val totalPaid = expense.payersMap.values.sum().coerceAtLeast(1L)

            for ((participant, shareMinor) in expense.sharesMap) {
                if (shareMinor <= 0L) continue
                // Attribute participant's share proportionally to each payer
                val payerWeights = expense.payersMap.mapValues { it.value.toDouble() }
                val allocatedToPayers = FinancialEngine.allocateByWeights(shareMinor, payerWeights)
                for ((payer, owedToPayer) in allocatedToPayers) {
                    if (participant == payer || owedToPayer <= 0L) continue
                    val key = Triple(participant, payer, currency)
                    pairwise[key] = (pairwise[key] ?: 0L) + owedToPayer
                }
            }
        }

        // Subtract confirmed/marked settlements directly from pairwise edges
        for (settlement in settlements) {
            val status = SettlementStatus.safeValueOf(settlement.status)
            if (status != SettlementStatus.CONFIRMED && status != SettlementStatus.MARKED_PAID) continue
            val currency = CurrencyCode.safeValueOf(settlement.currency)
            val key = Triple(settlement.fromMember, settlement.toMember, currency)
            pairwise[key] = (pairwise[key] ?: 0L) - settlement.amountMinor
        }

        // Net opposing edges between same pair (A->B and B->A)
        val processed = mutableSetOf<Triple<String, String, CurrencyCode>>()
        val result = mutableListOf<SettlementSuggestion>()
        for ((key, amt) in pairwise) {
            val (a, b, curr) = key
            val reverseKey = Triple(b, a, curr)
            if (key in processed || reverseKey in processed) continue
            processed.add(key)
            processed.add(reverseKey)
            val netAB = amt - (pairwise[reverseKey] ?: 0L)
            if (netAB > 0L) {
                result.add(SettlementSuggestion(a, b, netAB, curr, groupId, groupName))
            } else if (netAB < 0L) {
                result.add(SettlementSuggestion(b, a, abs(netAB), curr, groupId, groupName))
            }
        }
        return result.sortedWith(compareByDescending<SettlementSuggestion> { it.amountMinor }.thenBy { it.fromMember })
    }
}

object AnalyticsEngine {

    private const val YOU = "You"

    fun computeSpendingSummary(
        expenses: List<ExpenseRecord>,
        settlements: List<SettlementRecord>,
        preferredCurrency: CurrencyCode
    ): SpendingSummary {
        val nowCal = Calendar.getInstance()
        val currentYear = nowCal.get(Calendar.YEAR)
        val currentMonth = nowCal.get(Calendar.MONTH)
        val dayOfMonth = nowCal.get(Calendar.DAY_OF_MONTH).coerceAtLeast(1)

        var monthlyPersonalShare = 0L
        var monthlyUpfrontPaid = 0L
        var recurringMonthly = 0L
        val categoryTotals = linkedMapOf<ExpenseCategory, Long>()

        // Compute balances strictly for preferred currency (and convert multi-currency via stored exchangeRateMillis)
        val normalizedExpenses = expenses.map { exp ->
            if (CurrencyCode.safeValueOf(exp.currency) == preferredCurrency) {
                exp
            } else {
                val factor = exp.exchangeRateMillis
                exp.copy(
                    currency = preferredCurrency.name,
                    amountMinor = FinancialEngine.convertToBaseCurrencyMinor(exp.amountMinor, factor),
                    payersMap = exp.payersMap.mapValues { FinancialEngine.convertToBaseCurrencyMinor(it.value, factor) },
                    sharesMap = exp.sharesMap.mapValues { FinancialEngine.convertToBaseCurrencyMinor(it.value, factor) }
                )
            }
        }

        val normalizedSettlements = settlements.filter {
            CurrencyCode.safeValueOf(it.currency) == preferredCurrency
        }

        // Compute per-person net balances relative to "You"
        val balances = DebtSimplifier.computeBalancesByCurrency(normalizedExpenses, normalizedSettlements)[preferredCurrency].orEmpty()
        val suggestions = DebtSimplifier.simplifyDebts(normalizedExpenses, normalizedSettlements)

        val owedToYou = suggestions
            .filter { it.toMember == YOU && it.currency == preferredCurrency }
            .sumOf { it.amountMinor }
        val youOwe = suggestions
            .filter { it.fromMember == YOU && it.currency == preferredCurrency }
            .sumOf { it.amountMinor }
        val youNet = balances.firstOrNull { it.memberName == YOU }?.netMinor ?: (owedToYou - youOwe)

        val monthBuckets = linkedMapOf<String, Pair<Long, Long>>()
        val monthFormatter = SimpleDateFormat("MMM", Locale.getDefault())
        for (i in 5 downTo 0) {
            val c = Calendar.getInstance().apply { add(Calendar.MONTH, -i) }
            monthBuckets[monthFormatter.format(c.time)] = 0L to 0L
        }

        for (exp in normalizedExpenses) {
            val cal = Calendar.getInstance().apply { timeInMillis = exp.expenseEpochMillis }
            val myShare = if (SplitMethod.safeValueOf(exp.splitMethod) == SplitMethod.PERSONAL) {
                exp.amountMinor
            } else {
                exp.sharesMap[YOU] ?: 0L
            }
            val myUpfront = exp.payersMap[YOU] ?: 0L

            val cat = ExpenseCategory.safeValueOf(exp.category)
            if (cal.get(Calendar.YEAR) == currentYear && cal.get(Calendar.MONTH) == currentMonth) {
                monthlyPersonalShare += myShare
                monthlyUpfrontPaid += myUpfront
                categoryTotals[cat] = (categoryTotals[cat] ?: 0L) + myShare
            }

            when (RecurrenceRule.safeValueOf(exp.recurrence)) {
                RecurrenceRule.MONTHLY -> recurringMonthly += myShare
                RecurrenceRule.WEEKLY -> recurringMonthly += myShare * 4L
                RecurrenceRule.YEARLY -> recurringMonthly += myShare / 12L
                RecurrenceRule.NONE -> Unit
            }

            val label = monthFormatter.format(Date(exp.expenseEpochMillis))
            if (label in monthBuckets) {
                val (prevShare, prevUpfront) = monthBuckets[label]!!
                monthBuckets[label] = (prevShare + myShare) to (prevUpfront + myUpfront)
            }
        }

        val totalCat = categoryTotals.values.sum().coerceAtLeast(1L)
        val breakdowns = categoryTotals.entries
            .sortedByDescending { it.value }
            .map { (cat, amt) ->
                CategoryBreakdown(
                    category = cat,
                    amountMinor = amt,
                    sharePercent = (amt.toFloat() / totalCat.toFloat()).coerceIn(0f, 1f)
                )
            }

        val monthlyPoints = monthBuckets.map { (label, pair) ->
            MonthlySpendPoint(label, pair.first, pair.second)
        }

        return SpendingSummary(
            currency = preferredCurrency,
            totalOwedToYouMinor = owedToYou,
            totalYouOweMinor = youOwe,
            netBalanceMinor = youNet,
            monthlyPersonalShareMinor = monthlyPersonalShare,
            monthlyUpfrontPaidMinor = monthlyUpfrontPaid,
            averageDailyMinor = monthlyPersonalShare / dayOfMonth,
            categoryBreakdowns = breakdowns,
            monthlyPoints = monthlyPoints,
            recurringMonthlyMinor = recurringMonthly
        )
    }

    /**
     * Detects potentially duplicated expenses (same amount & similar title within 24 hours).
     */
    fun findPotentialDuplicate(
        existing: List<ExpenseRecord>,
        title: String,
        amountMinor: Long,
        epochMillis: Long
    ): ExpenseRecord? {
        val normTitle = title.trim().lowercase(Locale.getDefault())
        if (normTitle.isEmpty() || amountMinor <= 0L) return null
        val windowMs = 24L * 60L * 60L * 1000L
        return existing.firstOrNull { exp ->
            exp.amountMinor == amountMinor &&
                abs(exp.expenseEpochMillis - epochMillis) <= windowMs &&
                (exp.title.trim().lowercase(Locale.getDefault()) == normTitle ||
                    exp.title.trim().lowercase(Locale.getDefault()).contains(normTitle) ||
                    normTitle.contains(exp.title.trim().lowercase(Locale.getDefault())))
        }
    }

    /**
     * Suggests category intelligently from merchant/title keywords and past history.
     */
    fun suggestCategory(title: String, history: List<ExpenseRecord>): ExpenseCategory {
        val q = title.trim().lowercase(Locale.getDefault())
        if (q.length < 2) return ExpenseCategory.OTHER
        // Check historical expense memory first
        history.firstOrNull { it.title.lowercase(Locale.getDefault()).contains(q) }?.let {
            return ExpenseCategory.safeValueOf(it.category)
        }
        return when {
            listOf("dinner", "lunch", "breakfast", "pizza", "coffee", "cafe", "swiggy", "zomato", "restaurant", "burger", "chai", "tea", "bar", "food").any { it in q } -> ExpenseCategory.FOOD
            listOf("uber", "ola", "flight", "train", "metro", "cab", "taxi", "petrol", "fuel", "bus", "auto", "toll").any { it in q } -> ExpenseCategory.TRAVEL
            listOf("hotel", "airbnb", "resort", "hostel", "stay", "villa", "booking").any { it in q } -> ExpenseCategory.STAY
            listOf("rent", "deposit", "maintenance", "flat", "society").any { it in q } -> ExpenseCategory.RENT
            listOf("electricity", "wifi", "wi-fi", "broadband", "water", "gas", "bill", "recharge", "airtel", "jio").any { it in q } -> ExpenseCategory.UTILITIES
            listOf("grocery", "groceries", "blinkit", "zepto", "instamart", "milk", "veggies", "supermarket", "dmart").any { it in q } -> ExpenseCategory.GROCERIES
            listOf("movie", "netflix", "spotify", "concert", "ticket", "club", "game", "bowling").any { it in q } -> ExpenseCategory.ENTERTAINMENT
            listOf("subscription", "icloud", "youtube", "prime", "chatgpt", "gym").any { it in q } -> ExpenseCategory.SUBSCRIPTION
            listOf("date", "anniversary", "flowers", "romantic").any { it in q } -> ExpenseCategory.DATE
            listOf("gift", "birthday", "present").any { it in q } -> ExpenseCategory.GIFT
            listOf("pharmacy", "doctor", "medicine", "hospital").any { it in q } -> ExpenseCategory.HEALTH
            listOf("amazon", "flipkart", "myntra", "zara", "nike", "clothes", "shoes").any { it in q } -> ExpenseCategory.SHOPPING
            else -> ExpenseCategory.OTHER
        }
    }
}
