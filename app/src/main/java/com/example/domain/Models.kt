package com.example.domain

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class CurrencyCode(val symbol: String, val decimals: Int, val displayName: String) {
    INR("₹", 2, "Indian Rupee"),
    USD("$", 2, "US Dollar"),
    EUR("€", 2, "Euro"),
    GBP("£", 2, "British Pound"),
    JPY("¥", 0, "Japanese Yen"),
    AED("AED ", 2, "UAE Dirham");

    companion object {
        fun safeValueOf(raw: String?): CurrencyCode =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: INR
    }
}

enum class GroupType(val label: String, val tagline: String) {
    TRIP("Trip", "Multi-currency travel & itinerary"),
    ROOMMATE("Roommate", "Rent, utilities & recurring bills"),
    COUPLE("Couple", "Shared goals & custom split ratios"),
    HOSTEL("Hostel", "Mess, outings & dorm supplies"),
    FRIENDS("Friends", "Dinners, weekends & hangouts"),
    FAMILY("Family", "Household & shared expenses"),
    EVENT("Event", "Parties, tickets & celebrations"),
    OFFICE("Office", "Team lunches & work trips"),
    CUSTOM("Custom", "Flexible shared group");

    companion object {
        fun safeValueOf(raw: String?): GroupType =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: CUSTOM
    }
}

enum class ExpenseCategory(val label: String) {
    FOOD("Food & Dining"),
    TRAVEL("Travel & Transport"),
    STAY("Stay & Hotels"),
    RENT("Rent & Housing"),
    UTILITIES("Bills & Utilities"),
    GROCERIES("Groceries"),
    ENTERTAINMENT("Entertainment"),
    SHOPPING("Shopping"),
    SUBSCRIPTION("Subscriptions"),
    DATE("Dates & Outings"),
    GIFT("Gifts"),
    HEALTH("Health & Wellness"),
    OTHER("Other");

    companion object {
        fun safeValueOf(raw: String?): ExpenseCategory =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: OTHER
    }
}

enum class SplitMethod(val label: String) {
    EQUAL("Equal"),
    EXACT("Exact"),
    PERCENTAGE("Percent"),
    SHARES("Shares"),
    ITEMIZED("Itemized"),
    PERSONAL("Personal");

    companion object {
        fun safeValueOf(raw: String?): SplitMethod =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: EQUAL
    }
}

enum class RecurrenceRule(val label: String) {
    NONE("One-time"),
    WEEKLY("Weekly"),
    MONTHLY("Monthly"),
    YEARLY("Yearly");

    companion object {
        fun safeValueOf(raw: String?): RecurrenceRule =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: NONE
    }
}

enum class ApprovalStatus(val label: String) {
    APPROVED("Approved"),
    PENDING("Pending"),
    DISPUTED("Disputed");

    companion object {
        fun safeValueOf(raw: String?): ApprovalStatus =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: APPROVED
    }
}

enum class ExchangeRateSource(val label: String) {
    BASE("Base currency"),
    MANUAL("Manual rate"),
    ESTIMATED("Estimated rate");

    companion object {
        fun safeValueOf(raw: String?): ExchangeRateSource =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: BASE
    }
}

enum class SettlementMethod(val label: String) {
    UPI("UPI"),
    CASH("Cash"),
    BANK("Bank Transfer"),
    OTHER("Other");

    companion object {
        fun safeValueOf(raw: String?): SettlementMethod =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: UPI
    }
}

enum class SettlementStatus(val label: String) {
    INITIATED("Payment initiated"),
    AWAITING_CONFIRMATION("Awaiting confirmation"),
    MARKED_PAID("Marked as paid"),
    CONFIRMED("Confirmed");

    companion object {
        fun safeValueOf(raw: String?): SettlementStatus =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: INITIATED
    }
}

enum class ActivityType(val label: String) {
    EXPENSE_ADDED("Expense added"),
    EXPENSE_UPDATED("Expense updated"),
    EXPENSE_DISPUTED("Expense disputed"),
    EXPENSE_DELETED("Expense deleted"),
    SETTLEMENT_INITIATED("Settlement initiated"),
    SETTLEMENT_CONFIRMED("Settlement confirmed"),
    GROUP_CREATED("Group created"),
    BUDGET_UPDATED("Budget updated");

    companion object {
        fun safeValueOf(raw: String?): ActivityType =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: EXPENSE_ADDED
    }
}

enum class ThemeMode(val label: String) {
    SYSTEM("System"),
    LIGHT("Light"),
    DARK("Dark");

    companion object {
        fun safeValueOf(raw: String?): ThemeMode =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: SYSTEM
    }
}

// --- Firestore Persisted Models (Zero `is`-prefixed Booleans, @Keep, @IgnoreExtraProperties) ---

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "You",
    val preferredCurrency: String = CurrencyCode.INR.name,
    val upiId: String? = null,
    val monthlyBudgetMinor: Long = 3500000L, // ₹35,000.00 default
    val privacyEnabled: Boolean = false,
    val darkThemeMode: String = ThemeMode.SYSTEM.name,
    val aiConsentGranted: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ExpenseGroup(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val groupType: String = GroupType.FRIENDS.name,
    val currency: String = CurrencyCode.INR.name,
    val memberNames: List<String> = listOf("You"),
    val simplifyDebts: Boolean = true,
    val budgetMinor: Long = 0L,
    val destination: String? = null,
    val tripStartLabel: String? = null,
    val tripEndLabel: String? = null,
    val archived: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ExpenseRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val groupId: String = "",
    val groupName: String = "Personal",
    val title: String = "",
    val category: String = ExpenseCategory.OTHER.name,
    val amountMinor: Long = 0L,
    val currency: String = CurrencyCode.INR.name,
    val exchangeRateMillis: Long = 1000L,
    val exchangeRateSource: String = ExchangeRateSource.BASE.name,
    val splitMethod: String = SplitMethod.EQUAL.name,
    val payersMap: Map<String, Long> = emptyMap(),
    val sharesMap: Map<String, Long> = emptyMap(),
    val notes: String = "",
    val locationLabel: String? = null,
    val merchantName: String? = null,
    val recurrence: String = RecurrenceRule.NONE.name,
    val approvalStatus: String = ApprovalStatus.APPROVED.name,
    val disputeNote: String? = null,
    val tags: List<String> = emptyList(),
    val expenseEpochMillis: Long = System.currentTimeMillis(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SettlementRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val groupId: String = "",
    val groupName: String = "",
    val fromMember: String = "",
    val toMember: String = "",
    val amountMinor: Long = 0L,
    val currency: String = CurrencyCode.INR.name,
    val paymentMethod: String = SettlementMethod.UPI.name,
    val upiId: String? = null,
    val status: String = SettlementStatus.INITIATED.name,
    val note: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ActivityEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val activityType: String = ActivityType.EXPENSE_ADDED.name,
    val title: String = "",
    val subtitle: String = "",
    val groupId: String = "",
    val amountMinor: Long = 0L,
    val currency: String = CurrencyCode.INR.name,
    @ServerTimestamp val createdAt: Timestamp? = null
)

// --- Domain Computation & AI Draft Models ---

data class MemberBalance(
    val memberName: String,
    val currency: CurrencyCode,
    val netMinor: Long // >0 means owed money, <0 means owes money
)

data class SettlementSuggestion(
    val fromMember: String,
    val toMember: String,
    val amountMinor: Long,
    val currency: CurrencyCode,
    val groupId: String = "",
    val groupName: String = ""
)

data class ReceiptLineItem(
    val id: String,
    val name: String,
    val quantity: Int = 1,
    val totalMinor: Long,
    val assignedMembers: List<String> = listOf("You"),
    val uncertain: Boolean = false
)

data class ReceiptExtractionDraft(
    val merchantName: String,
    val receiptDateLabel: String,
    val currency: CurrencyCode,
    val items: List<ReceiptLineItem>,
    val discountMinor: Long = 0L,
    val taxMinor: Long = 0L,
    val serviceChargeMinor: Long = 0L,
    val tipMinor: Long = 0L,
    val extractedTotalMinor: Long = 0L,
    val warnings: List<String> = emptyList()
)

data class NaturalExpenseDraft(
    val title: String,
    val amountMinor: Long,
    val currency: CurrencyCode,
    val category: ExpenseCategory,
    val payerName: String,
    val participants: List<String>,
    val splitMethod: SplitMethod,
    val groupNameHint: String?,
    val resolvedDateMillis: Long,
    val notes: String,
    val uncertainNote: String? = null
)

data class CategoryBreakdown(
    val category: ExpenseCategory,
    val amountMinor: Long,
    val sharePercent: Float
)

data class MonthlySpendPoint(
    val monthLabel: String,
    val personalShareMinor: Long,
    val upfrontPaidMinor: Long
)

data class SpendingSummary(
    val currency: CurrencyCode,
    val totalOwedToYouMinor: Long,
    val totalYouOweMinor: Long,
    val netBalanceMinor: Long,
    val monthlyPersonalShareMinor: Long,
    val monthlyUpfrontPaidMinor: Long,
    val averageDailyMinor: Long,
    val categoryBreakdowns: List<CategoryBreakdown>,
    val monthlyPoints: List<MonthlySpendPoint>,
    val recurringMonthlyMinor: Long
)

data class EntitlementPlan(
    val tierName: String,
    val monthlyReceiptScansIncluded: Int,
    val voiceEntryEnabled: Boolean,
    val pdfExportEnabled: Boolean,
    val advancedAnalyticsEnabled: Boolean
)
