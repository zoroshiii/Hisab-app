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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.hisab.model.DeliveryOrderEntity
import com.example.hisab.model.OrderStatus
import com.example.hisab.model.ParseOutcome
import com.example.hisab.ui.components.NotificationAccessWarningBanner
import com.example.hisab.ui.components.StatusPill
import com.example.hisab.ui.components.formatDateTime
import com.example.hisab.ui.components.formatInr
import com.example.hisab.ui.viewmodel.HisabUiState
import com.example.ui.theme.AmberGold
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.RoseAlert
import com.example.ui.theme.SkyInfo

@Composable
fun EarningsAndOrdersScreen(
    state: HisabUiState,
    openAddDialogImmediately: Boolean,
    onDismissQuickAdd: () -> Unit,
    onOpenNotificationSettings: () -> Unit,
    onAddManualOrder: (String, String, OrderStatus, Double, String) -> Unit,
    onVerifyOrCorrectOrder: (DeliveryOrderEntity, OrderStatus, Double, String) -> Unit,
    onTestSampleNotification: (String, String, String) -> Unit,
    onClearLogs: () -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var selectedPlatform by remember { mutableStateOf("All") }
    var showAddDialog by remember(openAddDialogImmediately) { mutableStateOf(openAddDialogImmediately) }
    var editingOrder by remember { mutableStateOf<DeliveryOrderEntity?>(null) }

    val platformNames = remember(state.platformConfigs) {
        listOf("All") + state.platformConfigs.map { it.platformName }
    }

    val filteredOrders = remember(state.orders, selectedPlatform) {
        if (selectedPlatform == "All") state.orders
        else state.orders.filter { it.platformName == selectedPlatform }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .testTag("orders_screen")
    ) {
        TabRow(selectedTabIndex = selectedTab) {
            Tab(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                modifier = Modifier.testTag("orders_list_tab"),
                text = { Text("Orders (${state.orders.size})") }
            )
            Tab(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                modifier = Modifier.testTag("notification_logs_tab"),
                text = { Text("Listener Logs (${state.notificationLogs.size})") }
            )
        }

        if (selectedTab == 0) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (!state.notificationAccessEnabled) {
                    item {
                        NotificationAccessWarningBanner(onEnableClick = onOpenNotificationSettings)
                    }
                }

                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Platforms & Orders", style = MaterialTheme.typography.titleLarge)
                        Button(
                            onClick = { showAddDialog = true },
                            modifier = Modifier.testTag("add_manual_order_button")
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.size(4.dp))
                            Text("Manual Entry")
                        }
                    }
                }

                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        platformNames.forEach { name ->
                            FilterChip(
                                selected = selectedPlatform == name,
                                onClick = { selectedPlatform = name },
                                label = { Text(name) }
                            )
                        }
                    }
                }

                if (filteredOrders.isEmpty()) {
                    item {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                        ) {
                            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("No orders recorded for $selectedPlatform", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "Pidge & other enabled delivery notifications will appear here automatically, or tap Manual Entry to record a trip.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                } else {
                    items(filteredOrders, key = { it.id }) { order ->
                        OrderCard(
                            order = order,
                            onEditClick = { editingOrder = order }
                        )
                    }
                }
            }
        } else {
            NotificationLogsAndTesterTab(
                state = state,
                onTestSampleNotification = onTestSampleNotification,
                onClearLogs = onClearLogs
            )
        }
    }

    if (showAddDialog) {
        ManualOrderDialog(
            platforms = state.platformConfigs.map { it.platformName }.ifEmpty { listOf("Pidge") },
            onDismiss = {
                showAddDialog = false
                onDismissQuickAdd()
            },
            onSave = { platform, extId, status, amount, notes ->
                onAddManualOrder(platform, extId, status, amount, notes)
                showAddDialog = false
                onDismissQuickAdd()
            }
        )
    }

    editingOrder?.let { target ->
        ManualCorrectionDialog(
            order = target,
            onDismiss = { editingOrder = null },
            onConfirm = { newStatus, newAmount, reason ->
                onVerifyOrCorrectOrder(target, newStatus, newAmount, reason)
                editingOrder = null
            }
        )
    }
}

@Composable
private fun OrderCard(
    order: DeliveryOrderEntity,
    onEditClick: () -> Unit
) {
    val statusEnum = OrderStatus.entries.firstOrNull { it.name == order.status } ?: OrderStatus.PENDING
    val statusColor = when (statusEnum) {
        OrderStatus.CONFIRMED -> EmeraldPrimary
        OrderStatus.DELIVERED_UNVERIFIED -> AmberGold
        OrderStatus.CANCELLED -> RoseAlert
        OrderStatus.PENDING, OrderStatus.PICKED_UP -> SkyInfo
    }
    val displayAmount = when {
        statusEnum == OrderStatus.CANCELLED -> 0.0
        order.confirmedPayout > 0.0 -> order.confirmedPayout
        else -> order.reportedAmount
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        border = BorderStroke(1.dp, statusColor.copy(alpha = 0.4f))
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("${order.platformName} • #${order.externalOrderId}", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "${order.detectionSource.replace("_", " ")} • ${formatDateTime(order.updatedAt)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    text = if (statusEnum == OrderStatus.CANCELLED) "₹0 (Excluded)" else formatInr(displayAmount),
                    style = MaterialTheme.typography.titleMedium.copy(fontFamily = MonoFontFamily),
                    color = statusColor
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    StatusPill(label = statusEnum.label, color = statusColor)
                    if (order.isManuallyCorrected) {
                        StatusPill(label = "Corrected", color = SkyInfo)
                    }
                }
                OutlinedButton(onClick = onEditClick) {
                    Icon(Icons.Filled.Edit, contentDescription = "Verify or correct order", modifier = Modifier.size(16.dp))
                    Spacer(Modifier.size(4.dp))
                    Text(if (statusEnum == OrderStatus.DELIVERED_UNVERIFIED) "Enter Payout" else "Correct")
                }
            }

            if (order.rawNotificationText.isNotBlank()) {
                Text(
                    text = "Local alert: ${order.rawNotificationTitle} — ${order.rawNotificationText}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NotificationLogsAndTesterTab(
    state: HisabUiState,
    onTestSampleNotification: (String, String, String) -> Unit,
    onClearLogs: () -> Unit
) {
    val platforms = state.platformConfigs.map { it.platformName }.ifEmpty { listOf("Pidge") }
    var selectedPlatform by remember { mutableStateOf(platforms.first()) }
    var expanded by remember { mutableStateOf(false) }
    var sampleTitle by remember { mutableStateOf("Pidge Order Delivered") }
    var sampleText by remember { mutableStateOf("Order #PDG-84921 delivered successfully. Rider payout ₹85 credited.") }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                border = BorderStroke(1.dp, EmeraldPrimary.copy(alpha = 0.4f))
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Configurable Parser Tester (Local Only)", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Verify Pidge & multi-platform regex patterns locally before live shifts.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = !expanded }) {
                        OutlinedTextField(
                            value = selectedPlatform,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Platform") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
                            modifier = Modifier
                                .menuAnchor()
                                .fillMaxWidth()
                        )
                        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                            platforms.forEach { name ->
                                DropdownMenuItem(
                                    text = { Text(name) },
                                    onClick = { selectedPlatform = name; expanded = false }
                                )
                            }
                        }
                    }
                    OutlinedTextField(
                        value = sampleTitle,
                        onValueChange = { sampleTitle = it },
                        label = { Text("Sample Notification Title") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = sampleText,
                        onValueChange = { sampleText = it },
                        label = { Text("Sample Notification Text") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                        OutlinedButton(onClick = {
                            sampleTitle = "Pidge Task Assigned"
                            sampleText = "New order #PDG-84921 assigned. Estimated fare ₹85."
                        }) { Text("Pending") }
                        OutlinedButton(onClick = {
                            sampleTitle = "Pidge Order Delivered"
                            sampleText = "Order #PDG-84921 delivered. Rider payout ₹85 credited."
                        }) { Text("Delivered") }
                        OutlinedButton(onClick = {
                            sampleTitle = "Pidge COD Order"
                            sampleText = "Order #PDG-84922 delivered. Collect COD cash ₹640 from customer."
                        }) { Text("COD Unverified") }
                        OutlinedButton(onClick = {
                            sampleTitle = "Pidge Order Cancelled"
                            sampleText = "Order #PDG-84921 has been cancelled by customer."
                        }) { Text("Cancelled") }
                    }
                    Button(
                        onClick = { onTestSampleNotification(selectedPlatform, sampleTitle, sampleText) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("run_sample_notification_test_button")
                    ) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = null)
                        Spacer(Modifier.size(6.dp))
                        Text("Run Local Notification Parse")
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Notification Processing Logs", style = MaterialTheme.typography.titleLarge)
                IconButton(onClick = onClearLogs) {
                    Icon(Icons.Filled.DeleteSweep, contentDescription = "Clear notification logs")
                }
            }
        }

        if (state.notificationLogs.isEmpty()) {
            item {
                Text(
                    "No notification logs yet. Only enabled delivery app alerts are logged locally.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            items(state.notificationLogs, key = { it.id }) { log ->
                val outcomeEnum = ParseOutcome.entries.firstOrNull { it.name == log.outcome } ?: ParseOutcome.IGNORED_NON_ORDER
                val pillColor = when (outcomeEnum) {
                    ParseOutcome.CREATED, ParseOutcome.UPDATED -> EmeraldPrimary
                    ParseOutcome.UNVERIFIED_NEEDS_INPUT -> AmberGold
                    ParseOutcome.CANCELLED_IGNORED -> RoseAlert
                    else -> SkyInfo
                }
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("${log.platformName} (${log.packageName})", style = MaterialTheme.typography.labelLarge)
                            StatusPill(label = outcomeEnum.label, color = pillColor)
                        }
                        Text(log.message, style = MaterialTheme.typography.bodyMedium)
                        Text(
                            "${log.rawTitle}: ${log.rawText} • ${formatDateTime(log.receivedAt)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ManualOrderDialog(
    platforms: List<String>,
    onDismiss: () -> Unit,
    onSave: (String, String, OrderStatus, Double, String) -> Unit
) {
    var platform by remember { mutableStateOf(platforms.first()) }
    var expanded by remember { mutableStateOf(false) }
    var orderId by remember { mutableStateOf("") }
    var amountText by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var status by remember { mutableStateOf(OrderStatus.CONFIRMED) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Delivery Order") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = !expanded }) {
                    OutlinedTextField(
                        value = platform,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Platform") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
                        modifier = Modifier
                            .menuAnchor()
                            .fillMaxWidth()
                    )
                    ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                        platforms.forEach { item ->
                            DropdownMenuItem(text = { Text(item) }, onClick = { platform = item; expanded = false })
                        }
                    }
                }
                OutlinedTextField(
                    value = orderId,
                    onValueChange = { orderId = it },
                    label = { Text("Order / Trip ID (e.g. PDG-1024)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text("Rider Payout Amount (₹)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    listOf(OrderStatus.CONFIRMED, OrderStatus.PENDING, OrderStatus.DELIVERED_UNVERIFIED, OrderStatus.CANCELLED).forEach { st ->
                        FilterChip(
                            selected = status == st,
                            onClick = { status = st },
                            label = { Text(st.label) }
                        )
                    }
                }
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
                val amt = amountText.toDoubleOrNull() ?: 0.0
                onSave(platform, orderId, status, amt, notes)
            }) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun ManualCorrectionDialog(
    order: DeliveryOrderEntity,
    onDismiss: () -> Unit,
    onConfirm: (OrderStatus, Double, String) -> Unit
) {
    val initialStatus = OrderStatus.entries.firstOrNull { it.name == order.status } ?: OrderStatus.DELIVERED_UNVERIFIED
    var status by remember {
        mutableStateOf(if (initialStatus == OrderStatus.DELIVERED_UNVERIFIED) OrderStatus.CONFIRMED else initialStatus)
    }
    val initialAmt = if (order.confirmedPayout > 0) order.confirmedPayout else order.reportedAmount
    var amountText by remember { mutableStateOf(if (initialAmt > 0) initialAmt.toString() else "") }
    var reason by remember { mutableStateOf("Verified rider payout manually") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Verify / Correct #${order.externalOrderId}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Platform: ${order.platformName}. All edits are saved to your Correction Audit Log.", style = MaterialTheme.typography.bodyMedium)
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text("Actual Rider Payout (₹)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    listOf(OrderStatus.CONFIRMED, OrderStatus.PENDING, OrderStatus.CANCELLED).forEach { st ->
                        FilterChip(
                            selected = status == st,
                            onClick = { status = st },
                            label = { Text(st.label) }
                        )
                    }
                }
                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it },
                    label = { Text("Reason for correction") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(onClick = {
                onConfirm(status, amountText.toDoubleOrNull() ?: 0.0, reason)
            }) { Text("Save Correction") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
