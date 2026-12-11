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
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import com.example.hisab.model.DebtEntity
import com.example.hisab.model.ExpenseCategory
import com.example.hisab.model.ExpenseEntity
import com.example.hisab.model.LedgerEntryType
import com.example.hisab.ui.components.StatusPill
import com.example.hisab.ui.components.formatDateTime
import com.example.hisab.ui.components.formatInr
import com.example.hisab.ui.viewmodel.HisabUiState
import com.example.ui.theme.AmberGold
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.RoseAlert
import com.example.ui.theme.SkyInfo
import com.example.ui.theme.TealSecondary

@Composable
fun DebtsAndLedgerScreen(
    state: HisabUiState,
    openAddExpenseImmediately: Boolean,
    onDismissQuickExpense: () -> Unit,
    onAddDebt: (String, Double, Double, Double, Int, String) -> Unit,
    onDeleteDebt: (Long) -> Unit,
    onRecordDebtRepayment: (DebtEntity, Double, String) -> Unit,
    onAddExpense: (String, String, Double, String) -> Unit,
    onDeleteExpense: (ExpenseEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedTab by remember(openAddExpenseImmediately) {
        mutableIntStateOf(if (openAddExpenseImmediately) 1 else 0)
    }
    var showAddDebtDialog by remember { mutableStateOf(false) }
    var payingDebt by remember { mutableStateOf<DebtEntity?>(null) }
    var showAddExpenseDialog by remember(openAddExpenseImmediately) { mutableStateOf(openAddExpenseImmediately) }
    var ledgerFilter by remember { mutableStateOf("All") }

    Column(
        modifier = modifier
            .fillMaxSize()
            .testTag("debts_ledger_screen")
    ) {
        TabRow(selectedTabIndex = selectedTab) {
            Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("Debts (${state.debts.size})") })
            Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("Ledger & Audit") })
        }

        if (selectedTab == 0) {
            val forecast = state.dashboard.debtForecast
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                        border = BorderStroke(1.dp, TealSecondary.copy(alpha = 0.5f))
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Smart Debt Clearance Forecast", style = MaterialTheme.typography.titleLarge, color = TealSecondary)
                            Text(
                                text = "Estimated Debt-Free: ${forecast.estimatedDebtFreeDateText}",
                                style = MaterialTheme.typography.titleMedium.copy(fontFamily = MonoFontFamily)
                            )
                            Text(
                                text = "Total Remaining: ${formatInr(forecast.totalRemainingDebt)} • Avg Daily Confirmed: ${formatInr(forecast.avgDailyConfirmedEarnings)}",
                                style = MaterialTheme.typography.bodyMedium
                            )
                            Text(
                                text = forecast.explanation,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Active Debts", style = MaterialTheme.typography.titleLarge)
                        Button(
                            onClick = { showAddDebtDialog = true },
                            modifier = Modifier.testTag("add_debt_button")
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.size(4.dp))
                            Text("Add Debt")
                        }
                    }
                }

                if (state.debts.isEmpty()) {
                    item {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("No debts recorded", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "Add bike EMIs, personal loans, or family debts to track automatic balances and projected clearance dates.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                } else {
                    items(state.debts, key = { it.id }) { debt ->
                        val paidRatio = if (debt.borrowedAmount > 0) {
                            (debt.totalRepaid / debt.borrowedAmount).toFloat().coerceIn(0f, 1f)
                        } else 1f
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                            border = BorderStroke(1.dp, (if (debt.remainingBalance <= 0.0) EmeraldPrimary else RoseAlert).copy(alpha = 0.4f))
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Column {
                                        Text(debt.creditorName, style = MaterialTheme.typography.titleMedium)
                                        Text(
                                            "Borrowed: ${formatInr(debt.borrowedAmount)} • ${debt.annualInterestRate}% p.a. • Due Day ${debt.dueDayOfMonth}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Text(
                                        text = formatInr(debt.remainingBalance),
                                        style = MaterialTheme.typography.titleMedium.copy(fontFamily = MonoFontFamily),
                                        color = if (debt.remainingBalance <= 0.0) EmeraldPrimary else RoseAlert
                                    )
                                }

                                LinearProgressIndicator(
                                    progress = { paidRatio },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(4.dp)),
                                    color = EmeraldPrimary
                                )

                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("Repaid: ${formatInr(debt.totalRepaid)}", style = MaterialTheme.typography.labelMedium, color = EmeraldPrimary)
                                    Text("Min/Mo: ${formatInr(debt.minimumMonthlyPayment)}", style = MaterialTheme.typography.labelMedium)
                                }

                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    if (debt.remainingBalance > 0.0) {
                                        Button(
                                            onClick = { payingDebt = debt },
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Icon(Icons.Filled.Payments, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.size(4.dp))
                                            Text("Repay")
                                        }
                                    }
                                    IconButton(onClick = { onDeleteDebt(debt.id) }) {
                                        Icon(Icons.Filled.Delete, contentDescription = "Delete debt")
                                    }
                                }
                            }
                        }
                    }
                }

                if (state.debtRepayments.isNotEmpty()) {
                    item { Text("Repayment History", style = MaterialTheme.typography.titleLarge) }
                    items(state.debtRepayments, key = { it.id }) { rep ->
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
                                    Text("Paid to ${rep.creditorName}", style = MaterialTheme.typography.titleMedium)
                                    Text(formatDateTime(rep.paidAt), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Text(
                                    "-${formatInr(rep.amount)}",
                                    style = MaterialTheme.typography.titleMedium.copy(fontFamily = MonoFontFamily),
                                    color = EmeraldPrimary
                                )
                            }
                        }
                    }
                }
            }
        } else {
            val filteredTx = remember(state.ledgerTransactions, ledgerFilter) {
                when (ledgerFilter) {
                    "Payouts" -> state.ledgerTransactions.filter { it.type == LedgerEntryType.EARNING_CONFIRMED }
                    "Actual Outflows" -> state.ledgerTransactions.filter { !it.isInflow && !it.isVirtual }
                    "Virtual Reserves" -> state.ledgerTransactions.filter { it.isVirtual }
                    else -> state.ledgerTransactions
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Financial Ledger", style = MaterialTheme.typography.titleLarge)
                        Button(
                            onClick = { showAddExpenseDialog = true },
                            modifier = Modifier.testTag("add_expense_button")
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.size(4.dp))
                            Text("Log Expense")
                        }
                    }
                }

                item {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf("All", "Payouts", "Actual Outflows", "Virtual Reserves", "Corrections").forEach { tab ->
                            FilterChip(
                                selected = ledgerFilter == tab,
                                onClick = { ledgerFilter = tab },
                                label = { Text(tab) }
                            )
                        }
                    }
                }

                if (ledgerFilter == "Corrections") {
                    if (state.correctionLogs.isEmpty()) {
                        item { Text("No manual corrections recorded.", color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    } else {
                        items(state.correctionLogs, key = { it.id }) { log ->
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                            ) {
                                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text("${log.entityType}: ${log.summary}", style = MaterialTheme.typography.titleMedium)
                                    Text("${log.previousValue} -> ${log.newValue}", style = MaterialTheme.typography.labelMedium, color = SkyInfo)
                                    Text("${log.reason} • ${formatDateTime(log.createdAt)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                } else {
                    if (state.expenses.isNotEmpty() && (ledgerFilter == "All" || ledgerFilter == "Actual Outflows")) {
                        item { Text("Recent Expenses (Tap trash to revert & log)", style = MaterialTheme.typography.labelLarge) }
                        items(state.expenses.take(5), key = { "exp_del_${it.id}" }) { exp ->
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("${exp.title} (${exp.category})", style = MaterialTheme.typography.bodyLarge)
                                        Text("-${formatInr(exp.amount)} • ${formatDateTime(exp.spentAt)}", style = MaterialTheme.typography.labelSmall, color = RoseAlert)
                                    }
                                    IconButton(onClick = { onDeleteExpense(exp) }) {
                                        Icon(Icons.Filled.Delete, contentDescription = "Delete expense")
                                    }
                                }
                            }
                        }
                    }

                    item { Text("Complete Transaction History", style = MaterialTheme.typography.labelLarge) }
                    if (filteredTx.isEmpty()) {
                        item { Text("No transactions yet.", color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    } else {
                        items(filteredTx, key = { it.id }) { tx ->
                            val color = when {
                                tx.isVirtual -> AmberGold
                                tx.isInflow -> EmeraldPrimary
                                else -> RoseAlert
                            }
                            val prefix = when {
                                tx.isVirtual -> "RESERVED "
                                tx.isInflow -> "+"
                                else -> "-"
                            }
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                            Text(tx.title, style = MaterialTheme.typography.titleMedium)
                                            if (tx.isVirtual) StatusPill("Virtual", AmberGold)
                                        }
                                        Text(tx.subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        Text(formatDateTime(tx.timestamp), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Text(
                                        text = "$prefix${formatInr(tx.amount)}",
                                        style = MaterialTheme.typography.titleMedium.copy(fontFamily = MonoFontFamily),
                                        color = color
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddDebtDialog) {
        AddDebtDialog(
            onDismiss = { showAddDebtDialog = false },
            onSave = { creditor, borrowed, rate, minPay, dueDay, notes ->
                onAddDebt(creditor, borrowed, rate, minPay, dueDay, notes)
                showAddDebtDialog = false
            }
        )
    }

    payingDebt?.let { debt ->
        RecordPaymentDialog(
            title = "Repay Debt: ${debt.creditorName}",
            defaultAmount = debt.minimumMonthlyPayment.takeIf { it > 0 } ?: debt.remainingBalance,
            onDismiss = { payingDebt = null },
            onConfirm = { amt, note ->
                onRecordDebtRepayment(debt, amt, note)
                payingDebt = null
            }
        )
    }

    if (showAddExpenseDialog) {
        AddExpenseDialog(
            onDismiss = {
                showAddExpenseDialog = false
                onDismissQuickExpense()
            },
            onSave = { title, cat, amt, note ->
                onAddExpense(title, cat, amt, note)
                showAddExpenseDialog = false
                onDismissQuickExpense()
            }
        )
    }
}

@Composable
private fun AddDebtDialog(
    onDismiss: () -> Unit,
    onSave: (String, Double, Double, Double, Int, String) -> Unit
) {
    var creditor by remember { mutableStateOf("") }
    var borrowedText by remember { mutableStateOf("") }
    var interestText by remember { mutableStateOf("0") }
    var minPayText by remember { mutableStateOf("") }
    var dueDayText by remember { mutableStateOf("10") }
    var notes by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Debt Record") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = creditor,
                    onValueChange = { creditor = it },
                    label = { Text("Creditor / Lender Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = borrowedText,
                    onValueChange = { borrowedText = it },
                    label = { Text("Borrowed Amount (₹)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = interestText,
                        onValueChange = { interestText = it },
                        label = { Text("Interest % p.a.") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = minPayText,
                        onValueChange = { minPayText = it },
                        label = { Text("Min Monthly (₹)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = dueDayText,
                    onValueChange = { dueDayText = it },
                    label = { Text("Monthly Due Day (1–31)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Notes (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(onClick = {
                onSave(
                    creditor,
                    borrowedText.toDoubleOrNull() ?: 0.0,
                    interestText.toDoubleOrNull() ?: 0.0,
                    minPayText.toDoubleOrNull() ?: 0.0,
                    (dueDayText.toIntOrNull() ?: 10).coerceIn(1, 31),
                    notes
                )
            }) { Text("Save Debt") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun AddExpenseDialog(
    onDismiss: () -> Unit,
    onSave: (String, String, Double, String) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var category by remember { mutableStateOf(ExpenseCategory.FUEL.label) }
    var amountText by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Log Actual Expense") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Title (e.g. Petrol Refill)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ExpenseCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = category == cat.label,
                            onClick = { category = cat.label },
                            label = { Text(cat.label) }
                        )
                    }
                }
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text("Amount (₹)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Note (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(onClick = {
                onSave(title, category, amountText.toDoubleOrNull() ?: 0.0, note)
            }) { Text("Save Expense") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
