package com.example.hisab.model

enum class AccountTier(val displayName: String) {
    FOUNDER("Founder (All Features Permanently Free)"),
    FREE("Free Plan"),
    PREMIUM("Premium Plan")
}

enum class OrderStatus(val label: String) {
    PENDING("Pending"),
    PICKED_UP("Picked Up"),
    DELIVERED_UNVERIFIED("Needs Payout Verification"),
    CONFIRMED("Confirmed"),
    CANCELLED("Cancelled")
}

enum class DetectionSource(val label: String) {
    AUTO_NOTIFICATION("Auto Notification"),
    MANUAL("Manual Entry")
}

enum class AllocationMode(val label: String) {
    PERCENTAGE("Percentage (%)"),
    FIXED_AMOUNT("Fixed Amount (₹)")
}

enum class AllocationCategory(val label: String, val defaultPercent: Double, val isBillCategory: Boolean) {
    DEBT_REPAYMENT("Debt Repayment", 20.0, false),
    RENT("Rent", 20.0, true),
    ELECTRICITY("Electricity", 5.0, true),
    WATER("Water", 2.0, true),
    GROCERIES("Groceries", 15.0, false),
    GAS("Gas", 4.0, true),
    INTERNET("Internet", 3.0, true),
    FAMILY_EXPENSES("Family Expenses", 12.0, false),
    PERSONAL_EXPENSES("Personal Expenses", 9.0, false),
    EMERGENCY_SAVINGS("Emergency Savings", 10.0, false)
}

enum class BillPaymentStatus(val label: String) {
    UPCOMING("Upcoming"),
    DUE_SOON("Due Soon"),
    PAID("Paid This Cycle"),
    OVERDUE("Overdue")
}

enum class ParseOutcome(val label: String) {
    CREATED("Created Order"),
    UPDATED("Updated Order"),
    UNVERIFIED_NEEDS_INPUT("Missing Payout - Needs Input"),
    CANCELLED_IGNORED("Cancelled - Excluded"),
    DUPLICATE_SKIPPED("Duplicate Skipped"),
    IGNORED_NON_ORDER("Ignored Non-Order")
}

enum class ExpenseCategory(val label: String) {
    FUEL("Fuel / EV Charging"),
    VEHICLE_MAINTENANCE("Bike / Vehicle Maintenance"),
    FOOD("Food & Water on Duty"),
    MOBILE_DATA("Mobile / Data"),
    HOUSEHOLD("Household Expense"),
    OTHER("Other")
}

enum class LedgerEntryType(val label: String) {
    EARNING_CONFIRMED("Confirmed Payout"),
    EXPENSE("Actual Expense"),
    BILL_PAYMENT("Actual Bill Payment"),
    DEBT_REPAYMENT("Actual Debt Repayment"),
    VIRTUAL_ALLOCATION("Virtual Budget Reservation")
}
