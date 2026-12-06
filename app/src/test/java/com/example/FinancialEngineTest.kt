package com.example

import com.example.domain.AnalyticsEngine
import com.example.domain.CurrencyCode
import com.example.domain.CurrencyFormatter
import com.example.domain.DebtSimplifier
import com.example.domain.ExpenseCategory
import com.example.domain.ExpenseRecord
import com.example.domain.FinancialEngine
import com.example.domain.QrMatrixGenerator
import com.example.domain.ReceiptLineItem
import com.example.domain.SettlementRecord
import com.example.domain.SettlementStatus
import com.example.domain.SplitMethod
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FinancialEngineTest {

    @Test
    fun equalSplit_handlesNonDivisibleAmountDeterministically() {
        // ₹100.00 (10000 paise) split among 3 people -> 3334, 3333, 3333
        val result = FinancialEngine.splitEqual(10000L, listOf("Priyanshu", "Aarav", "Lakshya"))
        assertTrue(result.valid)
        assertEquals(10000L, result.shares.values.sum())
        assertEquals(3334L, result.shares["Aarav"])
        assertEquals(3333L, result.shares["Lakshya"])
        assertEquals(3333L, result.shares["Priyanshu"])
    }

    @Test
    fun exactSplit_rejectsMismatchedTotal() {
        val bad = FinancialEngine.splitExact(10000L, mapOf("You" to 4000L, "Rohan" to 5000L))
        assertFalse(bad.valid)
        assertNotNull(bad.errorMessage)

        val good = FinancialEngine.splitExact(10000L, mapOf("You" to 4000L, "Rohan" to 6000L))
        assertTrue(good.valid)
        assertEquals(10000L, good.shares.values.sum())
    }

    @Test
    fun percentageSplit_usesHamiltonRoundingAndPreservesExactTotal() {
        val res = FinancialEngine.splitByPercentages(
            totalMinor = 10001L,
            percentages = mapOf("A" to 33.33, "B" to 33.33, "C" to 33.34)
        )
        assertTrue(res.valid)
        assertEquals(10001L, res.shares.values.sum())
    }

    @Test
    fun shareSplit_allocatesExactly() {
        val res = FinancialEngine.splitByShares(
            totalMinor = 120000L,
            shareWeights = mapOf("You" to 2.0, "Priyanshu" to 1.0, "Lakshya" to 1.0)
        )
        assertTrue(res.valid)
        assertEquals(60000L, res.shares["You"])
        assertEquals(30000L, res.shares["Priyanshu"])
        assertEquals(30000L, res.shares["Lakshya"])
    }

    @Test
    fun itemizedSplit_distributesTaxAndTipProportionallyWithSharedItem() {
        val items = listOf(
            ReceiptLineItem("1", "Pasta", 1, 60000L, listOf("You")),
            ReceiptLineItem("2", "Pizza", 1, 40000L, listOf("You", "Rahul"))
        )
        // Subtotal = 1000.00 -> You: 800.00, Rahul: 200.00 (80% / 20%)
        // Tax = 100.00, Tip = 100.00 -> Grand total = 1200.00 -> You: 960.00, Rahul: 240.00
        val res = FinancialEngine.splitItemized(
            items = items,
            taxMinor = 10000L,
            tipMinor = 10000L
        )
        assertTrue(res.valid)
        assertEquals(120000L, res.shares.values.sum())
        assertEquals(96000L, res.shares["You"])
        assertEquals(24000L, res.shares["Rahul"])
    }

    @Test
    fun debtSimplification_transitiveChainSimplifiesToSingleTransfer() {
        // A owes B ₹500 (B paid 500 for A), B owes C ₹500 (C paid 500 for B)
        // Simplified: A pays C ₹500
        val e1 = ExpenseRecord(
            id = "e1",
            title = "Dinner",
            amountMinor = 50000L,
            currency = CurrencyCode.INR.name,
            splitMethod = SplitMethod.EXACT.name,
            payersMap = mapOf("B" to 50000L),
            sharesMap = mapOf("A" to 50000L)
        )
        val e2 = ExpenseRecord(
            id = "e2",
            title = "Cab",
            amountMinor = 50000L,
            currency = CurrencyCode.INR.name,
            splitMethod = SplitMethod.EXACT.name,
            payersMap = mapOf("C" to 50000L),
            sharesMap = mapOf("B" to 50000L)
        )
        val simplified = DebtSimplifier.simplifyDebts(listOf(e1, e2), emptyList())
        assertEquals(1, simplified.size)
        assertEquals("A", simplified[0].fromMember)
        assertEquals("C", simplified[0].toMember)
        assertEquals(50000L, simplified[0].amountMinor)
    }

    @Test
    fun debtSimplification_partialSettlementAndMultiCurrencyIsolation() {
        val inrExp = ExpenseRecord(
            id = "e1",
            amountMinor = 100000L,
            currency = CurrencyCode.INR.name,
            payersMap = mapOf("You" to 100000L),
            sharesMap = mapOf("You" to 50000L, "Rohan" to 50000L)
        )
        val usdExp = ExpenseRecord(
            id = "e2",
            amountMinor = 2000L,
            currency = CurrencyCode.USD.name,
            payersMap = mapOf("Rohan" to 2000L),
            sharesMap = mapOf("You" to 1000L, "Rohan" to 1000L)
        )
        val partialInrSettlement = SettlementRecord(
            id = "s1",
            fromMember = "Rohan",
            toMember = "You",
            amountMinor = 20000L,
            currency = CurrencyCode.INR.name,
            status = SettlementStatus.CONFIRMED.name
        )

        val suggestions = DebtSimplifier.simplifyDebts(listOf(inrExp, usdExp), listOf(partialInrSettlement))
        assertEquals(2, suggestions.size)
        val inrSug = suggestions.first { it.currency == CurrencyCode.INR }
        val usdSug = suggestions.first { it.currency == CurrencyCode.USD }
        assertEquals(30000L, inrSug.amountMinor)
        assertEquals("Rohan", inrSug.fromMember)
        assertEquals(1000L, usdSug.amountMinor)
        assertEquals("You", usdSug.fromMember)
    }

    @Test
    fun analytics_distinguishesPersonalShareVsUpfrontPaid() {
        val groupDinner = ExpenseRecord(
            id = "e1",
            title = "Group Dinner",
            category = ExpenseCategory.FOOD.name,
            amountMinor = 120000L,
            currency = CurrencyCode.INR.name,
            splitMethod = SplitMethod.EQUAL.name,
            payersMap = mapOf("You" to 120000L),
            sharesMap = mapOf("You" to 40000L, "Priyanshu" to 40000L, "Lakshya" to 40000L),
            expenseEpochMillis = System.currentTimeMillis()
        )
        val summary = AnalyticsEngine.computeSpendingSummary(listOf(groupDinner), emptyList(), CurrencyCode.INR)
        assertEquals(120000L, summary.monthlyUpfrontPaidMinor)
        assertEquals(40000L, summary.monthlyPersonalShareMinor)
        assertEquals(80000L, summary.totalOwedToYouMinor)
        assertEquals(0L, summary.totalYouOweMinor)
    }

    @Test
    fun currencyFormatter_formatsIndianGroupingAccurately() {
        assertEquals("₹1,25,000.50", CurrencyFormatter.formatMinor(12500050L, CurrencyCode.INR))
        assertEquals("$1,250.00", CurrencyFormatter.formatMinor(125000L, CurrencyCode.USD))
        assertEquals("••••••", CurrencyFormatter.formatMinor(125000L, CurrencyCode.INR, masked = true))
    }

    @Test
    fun qrMatrixGenerator_producesValidSquareMatrixForUpiUri() {
        val upi = "upi://pay?pa=aarav@okaxis&pn=Aarav&am=450.00&cu=INR&tn=SplitUp"
        val matrix = QrMatrixGenerator.generate(upi)
        assertTrue(matrix.size >= 21)
        assertEquals(matrix.size, matrix[0].size)
        // Top-left finder pattern corner must be dark
        assertTrue(matrix[0][0])
        assertTrue(matrix[6][6])
    }
}
