package com.example.hisab.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CreditScore
import androidx.compose.material.icons.filled.DeliveryDining
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.TrendingDown
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.hisab.model.AccountTier
import com.example.hisab.notifications.BillReminderHelper
import com.example.hisab.ui.components.MetricStatCard
import com.example.hisab.ui.components.NotificationAccessWarningBanner
import com.example.hisab.ui.components.StatusPill
import com.example.hisab.ui.components.VirtualAllocationDisclaimerBanner
import com.example.hisab.ui.components.formatInr
import com.example.hisab.ui.viewmodel.HisabUiState
import com.example.ui.theme.AmberGold
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.RoseAlert
import com.example.ui.theme.SkyInfo
import com.example.ui.theme.TealSecondary

@Composable
fun DashboardScreen(
    state: HisabUiState,
    onOpenNotificationSettings: () -> Unit,
    onNavigateToOrders: () -> Unit,
    onNavigateToAllocationsBills: () -> Unit,
    onNavigateToDebtsLedger: () -> Unit,
    onQuickAddManualOrder: () -> Unit,
    onQuickAddExpense: () -> Unit,
    modifier: Modifier = Modifier
) {
    val dash = state.dashboard
    val userTier = AccountTier.entries.firstOrNull { it.name == state.user?.accountTier } ?: AccountTier.FREE

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("dashboard_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        if (!state.notificationAccessEnabled) {
            item {
                NotificationAccessWarningBanner(onEnableClick = onOpenNotificationSettings)
            }
        }

        // Hero Available Balance Banner
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                border = BorderStroke(1.dp, EmeraldPrimary.copy(alpha = 0.4f))
            ) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    Image(
                        painter = painterResource(id = R.drawable.hisab_dashboard_banner_1796981185552),
                        contentDescription = "HISAB dashboard header",
                        modifier = Modifier.matchParentSize(),
                        contentScale = ContentScale.Crop,
                        alpha = 0.38f
                    )
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .background(
                                Brush.verticalGradient(
                                    listOf(
                                        MaterialTheme.colorScheme.surface.copy(alpha = 0.65f),
                                        MaterialTheme.colorScheme.background.copy(alpha = 0.92f)
                                    )
                                )
                            )
                    )
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = "Namaste, ${state.user?.name ?: "Rider"}",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "Available Balance",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = EmeraldPrimary
                                )
                            }
                            StatusPill(
                                label = if (userTier == AccountTier.FOUNDER) "FOUNDER FREE" else userTier.name,
                                color = if (userTier == AccountTier.FOUNDER) AmberGold else EmeraldPrimary
                            )
                        }

                        Text(
                            text = formatInr(dash.availableBalance),
                            style = MaterialTheme.typography.displaySmall.copy(
                                fontFamily = MonoFontFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = if (dash.availableBalance >= 0) MaterialTheme.colorScheme.onSurface else RoseAlert
                        )

                        Text(
                            text = "Confirmed Payouts (${formatInr(dash.confirmedEarningsTotal)}) minus Actual Outflows (${formatInr(dash.actualExpensesTotal + dash.actualBillPaymentsTotal + dash.actualDebtRepaymentsTotal)}). Virtual budgets are not subtracted.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = onQuickAddManualOrder,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("quick_add_order_button")
                            ) {
                                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.size(6.dp))
                                Text("Log Order")
                            }
                            FilledTonalButton(
                                onClick = onQuickAddExpense,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("quick_add_expense_button")
                            ) {
                                Icon(Icons.Filled.ShoppingCart, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.size(6.dp))
                                Text("Log Expense")
                            }
                        }
                    }
                }
            }
        }

        // Unverified Payouts Alert if any
        if (dash.unverifiedOrdersCount > 0) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = AmberGold.copy(alpha = 0.14f)),
                    border = BorderStroke(1.dp, AmberGold.copy(alpha = 0.5f))
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "${dash.unverifiedOrdersCount} Order(s) Missing Rider Payout",
                                style = MaterialTheme.typography.titleMedium,
                                color = AmberGold
                            )
                            Text(
                                "Notifications did not include verified payout (or mentioned COD only). Tap to enter actual payout.",
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                        OutlinedButton(onClick = onNavigateToOrders) {
                            Text("Verify")
                        }
                    }
                }
            }
        }

        // Daily Financial Metrics Grid (All 11 required metrics!)
        item {
            Text("Today & Earnings Summary", style = MaterialTheme.typography.titleLarge)
        }
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MetricStatCard(
                    title = "Orders Today",
                    value = "${dash.ordersCompletedToday}",
                    subtitle = "${dash.cancelledOrdersCount} cancelled ignored",
                    icon = Icons.Filled.DeliveryDining,
                    accentColor = EmeraldPrimary,
                    modifier = Modifier.weight(1f)
                )
                MetricStatCard(
                    title = "Earnings Today",
                    value = formatInr(dash.earningsToday),
                    subtitle = "Confirmed today",
                    icon = Icons.Filled.CheckCircle,
                    accentColor = EmeraldPrimary,
                    modifier = Modifier.weight(1f)
                )
            }
        }
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MetricStatCard(
                    title = "Pending Earnings",
                    value = formatInr(dash.pendingEarnings),
                    subtitle = "Unconfirmed / in-flight",
                    icon = Icons.Filled.HourglassTop,
                    accentColor = AmberGold,
                    modifier = Modifier.weight(1f)
                )
                MetricStatCard(
                    title = "Confirmed Payouts",
                    value = formatInr(dash.confirmedEarningsTotal),
                    subtitle = "Verified income",
                    icon = Icons.Filled.AccountBalanceWallet,
                    accentColor = TealSecondary,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        item {
            Text("Household, Expenses & Debt", style = MaterialTheme.typography.titleLarge)
        }
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MetricStatCard(
                    title = "Budget Reserved",
                    value = formatInr(dash.householdBudgetReserved),
                    subtitle = "Virtual reservation",
                    icon = Icons.Filled.Savings,
                    accentColor = SkyInfo,
                    modifier = Modifier.weight(1f)
                )
                MetricStatCard(
                    title = "Actual Expenses",
                    value = formatInr(dash.actualExpensesTotal + dash.actualBillPaymentsTotal),
                    subtitle = "Expenses + Bills paid",
                    icon = Icons.Filled.ReceiptLong,
                    accentColor = RoseAlert,
                    modifier = Modifier.weight(1f)
                )
            }
        }
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MetricStatCard(
                    title = "Debt Paid Today",
                    value = formatInr(dash.debtPaidToday),
                    subtitle = "Total repaid: ${formatInr(dash.actualDebtRepaymentsTotal)}",
                    icon = Icons.Filled.CreditScore,
                    accentColor = EmeraldPrimary,
                    modifier = Modifier.weight(1f)
                )
                MetricStatCard(
                    title = "Remaining Debt",
                    value = formatInr(dash.totalRemainingDebt),
                    subtitle = "Auto-calculated",
                    icon = Icons.Filled.TrendingDown,
                    accentColor = RoseAlert,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Smart Debt-Free Forecast Card
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                border = BorderStroke(1.dp, TealSecondary.copy(alpha = 0.45f))
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Estimated Debt-Free Date", style = MaterialTheme.typography.labelLarge, color = TealSecondary)
                        OutlinedButton(onClick = onNavigateToDebtsLedger) { Text("Manage Debts") }
                    }
                    Text(
                        text = dash.debtForecast.estimatedDebtFreeDateText,
                        style = MaterialTheme.typography.headlineSmall.copy(fontFamily = MonoFontFamily),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = dash.debtForecast.explanation,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Upcoming Bills Section
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Upcoming Household Bills", style = MaterialTheme.typography.titleLarge)
                OutlinedButton(onClick = onNavigateToAllocationsBills) { Text("View All") }
            }
        }

        if (dash.upcomingBills.isEmpty()) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("No upcoming household bills", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Add Rent, Electricity, Water, Gas, or Internet bills to auto-reserve funds from verified earnings.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            items(dash.upcomingBills.take(4).size) { idx ->
                val bill = dash.upcomingBills[idx]
                val daysLeft = BillReminderHelper.daysUntilDue(bill.dueDayOfMonth)
                val progress = (bill.amountReserved / bill.monthlyAmount.coerceAtLeast(1.0)).toFloat().coerceIn(0f, 1f)
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(bill.name, style = MaterialTheme.typography.titleMedium)
                            StatusPill(
                                label = if (daysLeft == 0) "Due Today" else "Due in ${daysLeft}d (Day ${bill.dueDayOfMonth})",
                                color = if (daysLeft <= bill.reminderDaysBefore) AmberGold else EmeraldPrimary
                            )
                        }
                        LinearProgressIndicator(
                            progress = { progress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(4.dp)),
                            color = EmeraldPrimary
                        )
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(
                                "Reserved: ${formatInr(bill.amountReserved)} / ${formatInr(bill.monthlyAmount)}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                "Left: ${formatInr(bill.remainingToReserve)}",
                                style = MaterialTheme.typography.labelMedium,
                                color = AmberGold
                            )
                        }
                    }
                }
            }
        }

        item {
            VirtualAllocationDisclaimerBanner()
        }
    }
}
