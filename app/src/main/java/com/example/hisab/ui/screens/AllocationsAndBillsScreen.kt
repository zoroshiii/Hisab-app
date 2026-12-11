package com.example.hisab.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.hisab.model.AllocationCategory
import com.example.hisab.model.AllocationMode
import com.example.hisab.model.AllocationRuleEntity
import com.example.hisab.model.BillPaymentStatus
import com.example.hisab.model.HouseholdBillEntity
import com.example.hisab.notifications.BillReminderHelper
import com.example.hisab.ui.components.StatusPill
import com.example.hisab.ui.components.VirtualAllocationDisclaimerBanner
import com.example.hisab.ui.components.formatDateTime
import com.example.hisab.ui.components.formatInr
import com.example.hisab.ui.viewmodel.HisabUiState
import com.example.ui.theme.AmberGold
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.SkyInfo

@Composable
fun AllocationsAndBillsScreen(
    state: HisabUiState,
    onUpdateAllocationRule: (AllocationRuleEntity) -> Unit,
    onSaveBill: (HouseholdBillEntity) -> Unit,
    onDeleteBill: (Long) -> Unit,
    onRecordBillPayment: (HouseholdBillEntity, Double, String) -> Unit,
    onStartNewBillCycle: (HouseholdBillEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var editingRule by remember { mutableStateOf<AllocationRuleEntity?>(null) }
    var showAddBillDialog by remember { mutableStateOf(false) }
    var payingBill by remember { mutableStateOf<HouseholdBillEntity?>(null) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .testTag("allocations_bills_screen")
    ) {
        TabRow(selectedTabIndex = selectedTab) {
            Tab(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                text = { Text("Smart Allocations") }
            )
            Tab(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                text = { Text("Household Bills (${state.bills.size})") }
            )
        }

        if (selectedTab == 0) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    VirtualAllocationDisclaimerBanner()
                }
                item {
                    val totalPct = state.allocationRules
                        .filter { it.isEnabled && it.mode == AllocationMode.PERCENTAGE.name }
                        .sumOf { it.value }
                    Text(
                        text = "Allocation Rules (Active % Total: ${"%.1f".format(totalPct)}%)",
                        style = MaterialTheme.typography.titleLarge
                    )
                }
                items(state.categorySummaries, key = { it.category.name }) { summary ->
                    val rule = summary.rule
                    val modeLabel = if (rule?.mode == AllocationMode.FIXED_AMOUNT.name) {
                        "Fixed ₹${"%.0f".format(rule.value)}/payout"
                    } else {
                        "${"%.1f".format(rule?.value ?: summary.category.defaultPercent)}% per payout"
                    }
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(summary.category.label, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = if (rule?.isEnabled == true) modeLabel else "Paused",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (rule?.isEnabled == true) EmeraldPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "Virtually Reserved: ${formatInr(summary.totalReserved)}",
                                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFontFamily),
                                    color = SkyInfo
                                )
                            }
                            if (rule != null) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Switch(
                                        checked = rule.isEnabled,
                                        onCheckedChange = { onUpdateAllocationRule(rule.copy(isEnabled = it)) }
                                    )
                                    IconButton(onClick = { editingRule = rule }) {
                                        Icon(Icons.Filled.Edit, contentDescription = "Edit ${summary.category.label} rule")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Monthly Household Bills", style = MaterialTheme.typography.titleLarge)
                        Button(
                            onClick = { showAddBillDialog = true },
                            modifier = Modifier.testTag("add_bill_button")
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.size(4.dp))
                            Text("Add Bill")
                        }
                    }
                }

                if (state.bills.isEmpty()) {
                    item {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("No household bills added yet", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "Add Rent, Electricity, Water, Gas, or Internet bills. Verified delivery earnings auto-reserve toward matching bills.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                } else {
                    items(state.bills, key = { it.id }) { bill ->
                        val isPaid = bill.paymentStatus == BillPaymentStatus.PAID.name
                        val daysLeft = BillReminderHelper.daysUntilDue(bill.dueDayOfMonth)
                        val progress = (bill.amountReserved / bill.monthlyAmount.coerceAtLeast(1.0)).toFloat().coerceIn(0f, 1f)
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                            border = BorderStroke(1.dp, (if (isPaid) EmeraldPrimary else AmberGold).copy(alpha = 0.45f))
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Column {
                                        Text(bill.name, style = MaterialTheme.typography.titleMedium)
                                        Text(
                                            "Due Day ${bill.dueDayOfMonth} • ${if (bill.isRecurring) "Recurring Monthly" else "One-time"} • Reminder ${bill.reminderDaysBefore}d before",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    StatusPill(
                                        label = if (isPaid) "Paid" else if (daysLeft <= bill.reminderDaysBefore) "Due in ${daysLeft}d" else "Upcoming",
                                        color = if (isPaid) EmeraldPrimary else AmberGold
                                    )
                                }

                                LinearProgressIndicator(
                                    progress = { progress },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(7.dp)
                                        .clip(RoundedCornerShape(4.dp)),
                                    color = EmeraldPrimary
                                )

                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(
                                        "Monthly: ${formatInr(bill.monthlyAmount)} • Reserved: ${formatInr(bill.amountReserved)}",
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                    Text(
                                        "To Reserve: ${formatInr(bill.remainingToReserve)}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = AmberGold
                                    )
                                }

                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    if (!isPaid) {
                                        Button(
                                            onClick = { payingBill = bill },
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Icon(Icons.Filled.Payments, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.size(4.dp))
                                            Text("Pay Bill")
                                        }
                                    } else if (bill.isRecurring) {
                                        OutlinedButton(
                                            onClick = { onStartNewBillCycle(bill) },
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.size(4.dp))
                                            Text("Next Month Cycle")
                                        }
                                    }
                                    IconButton(onClick = { onDeleteBill(bill.id) }) {
                                        Icon(Icons.Filled.Delete, contentDescription = "Delete bill")
                                    }
                                }
                            }
                        }
                    }
                }

                if (state.billPayments.isNotEmpty()) {
                    item {
                        Text("Bill Payment History", style = MaterialTheme.typography.titleLarge)
                    }
                    items(state.billPayments, key = { it.id }) { payment ->
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(payment.billName, style = MaterialTheme.typography.titleMedium)
                                    Text(formatDateTime(payment.paidAt), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Text(
                                    text = "-${formatInr(payment.amount)}",
                                    style = MaterialTheme.typography.titleMedium.copy(fontFamily = MonoFontFamily),
                                    color = EmeraldPrimary
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    editingRule?.let { rule ->
        EditAllocationRuleDialog(
            rule = rule,
            onDismiss = { editingRule = null },
            onSave = { updated ->
                onUpdateAllocationRule(updated)
                editingRule = null
            }
        )
    }

    if (showAddBillDialog) {
        val uid = state.user?.id ?: ""
        AddBillDialog(
            userId = uid,
            onDismiss = { showAddBillDialog = false },
            onSave = { bill ->
                onSaveBill(bill)
                showAddBillDialog = false
            }
        )
    }

    payingBill?.let { bill ->
        RecordPaymentDialog(
            title = "Record Actual Payment: ${bill.name}",
            defaultAmount = bill.monthlyAmount,
            onDismiss = { payingBill = null },
            onConfirm = { amount, note ->
                onRecordBillPayment(bill, amount, note)
                payingBill = null
            }
        )
    }
}

@Composable
private fun EditAllocationRuleDialog(
    rule: AllocationRuleEntity,
    onDismiss: () -> Unit,
    onSave: (AllocationRuleEntity) -> Unit
) {
    var mode by remember { mutableStateOf(rule.mode) }
    var valueText by remember { mutableStateOf(rule.value.toString()) }
    val catLabel = AllocationCategory.entries.firstOrNull { it.name == rule.category }?.label ?: rule.category

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit Rule: $catLabel") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = mode == AllocationMode.PERCENTAGE.name,
                        onClick = { mode = AllocationMode.PERCENTAGE.name },
                        label = { Text("Percentage %") }
                    )
                    FilterChip(
                        selected = mode == AllocationMode.FIXED_AMOUNT.name,
                        onClick = { mode = AllocationMode.FIXED_AMOUNT.name },
                        label = { Text("Fixed ₹") }
                    )
                }
                OutlinedTextField(
                    value = valueText,
                    onValueChange = { valueText = it },
                    label = { Text(if (mode == AllocationMode.PERCENTAGE.name) "Percentage (%)" else "Fixed Amount (₹)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(onClick = {
                val parsed = valueText.toDoubleOrNull()?.coerceAtLeast(0.0) ?: rule.value
                onSave(rule.copy(mode = mode, value = parsed))
            }) { Text("Save Rule") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun AddBillDialog(
    userId: String,
    onDismiss: () -> Unit,
    onSave: (HouseholdBillEntity) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var category by remember { mutableStateOf(AllocationCategory.RENT.name) }
    var amountText by remember { mutableStateOf("") }
    var dueDayText by remember { mutableStateOf("5") }
    var reminderDaysText by remember { mutableStateOf("3") }
    var isRecurring by remember { mutableStateOf(true) }
    var reminderEnabled by remember { mutableStateOf(true) }

    val billCategories = listOf(
        AllocationCategory.RENT,
        AllocationCategory.ELECTRICITY,
        AllocationCategory.WATER,
        AllocationCategory.GAS,
        AllocationCategory.INTERNET,
        AllocationCategory.GROCERIES,
        AllocationCategory.FAMILY_EXPENSES
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Household Bill") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Bill Name (e.g. Home Rent)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    billCategories.forEach { cat ->
                        FilterChip(
                            selected = category == cat.name,
                            onClick = { category = cat.name },
                            label = { Text(cat.label) }
                        )
                    }
                }
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text("Monthly Amount (₹)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = dueDayText,
                        onValueChange = { dueDayText = it },
                        label = { Text("Due Day (1–31)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = reminderDaysText,
                        onValueChange = { reminderDaysText = it },
                        label = { Text("Remind Days Prior") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = isRecurring, onCheckedChange = { isRecurring = it })
                    Text("Recurring Monthly")
                    Spacer(Modifier.size(8.dp))
                    Checkbox(checked = reminderEnabled, onCheckedChange = { reminderEnabled = it })
                    Text("Reminders")
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                onSave(
                    HouseholdBillEntity(
                        userId = userId,
                        name = name.trim(),
                        category = category,
                        monthlyAmount = amountText.toDoubleOrNull() ?: 0.0,
                        dueDayOfMonth = (dueDayText.toIntOrNull() ?: 5).coerceIn(1, 31),
                        isRecurring = isRecurring,
                        reminderEnabled = reminderEnabled,
                        reminderDaysBefore = (reminderDaysText.toIntOrNull() ?: 3).coerceIn(0, 15)
                    )
                )
            }) { Text("Save Bill") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun RecordPaymentDialog(
    title: String,
    defaultAmount: Double,
    onDismiss: () -> Unit,
    onConfirm: (Double, String) -> Unit
) {
    var amountText by remember { mutableStateOf(if (defaultAmount > 0) defaultAmount.toString() else "") }
    var note by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "This records an actual cash/UPI outflow and reduces your Available Balance.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text("Amount Paid (₹)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Payment Note / Reference") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(onClick = {
                onConfirm(amountText.toDoubleOrNull() ?: 0.0, note)
            }) { Text("Confirm Payment") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
