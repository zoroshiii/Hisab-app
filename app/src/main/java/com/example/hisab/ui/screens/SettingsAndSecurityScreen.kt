package com.example.hisab.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Logout
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.hisab.model.AccountTier
import com.example.hisab.model.PlatformConfigEntity
import com.example.hisab.ui.components.StatusPill
import com.example.hisab.ui.components.formatInr
import com.example.hisab.ui.viewmodel.HisabUiState
import com.example.ui.theme.AmberGold
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.RoseAlert
import com.example.ui.theme.SkyInfo
import kotlinx.coroutines.launch

@Composable
fun SettingsAndSecurityScreen(
    state: HisabUiState,
    pinEnabled: Boolean,
    biometricEnabled: Boolean,
    billRemindersEnabled: Boolean,
    darkTheme: Boolean,
    onOpenNotificationSettings: () -> Unit,
    onUpdatePlatformConfig: (PlatformConfigEntity) -> Unit,
    onAddCustomPlatform: (String, String, String, String) -> Unit,
    onSetPin: (String) -> Unit,
    onDisablePin: () -> Unit,
    onSetBiometric: (Boolean) -> Unit,
    onSetBillReminders: (Boolean) -> Unit,
    onSetDarkTheme: (Boolean) -> Unit,
    onUploadCloudBackup: (String) -> Unit,
    onRestoreCloudBackup: (String) -> Unit,
    onDeleteCloudBackup: (String) -> Unit,
    onExportBackupJson: suspend () -> String,
    onLogout: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var showPinDialog by remember { mutableStateOf(false) }
    var editingPlatform by remember { mutableStateOf<PlatformConfigEntity?>(null) }
    var showAddPlatformDialog by remember { mutableStateOf(false) }
    var backupLabel by remember { mutableStateOf("Rider Ledger Backup") }

    val notificationPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        onSetBillReminders(granted)
    }

    val exportJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val json = onExportBackupJson()
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(json.toByteArray())
                }
            }
        }
    }

    val tier = AccountTier.entries.firstOrNull { it.name == state.user?.accountTier } ?: AccountTier.FREE

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("settings_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Account & Subscription Tier
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                border = BorderStroke(1.dp, (if (tier == AccountTier.FOUNDER) AmberGold else EmeraldPrimary).copy(alpha = 0.5f))
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(state.user?.name ?: "HISAB Rider", style = MaterialTheme.typography.titleLarge)
                            Text(state.user?.email.orEmpty(), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        StatusPill(
                            label = if (tier == AccountTier.FOUNDER) "FOUNDER FREE" else tier.name,
                            color = if (tier == AccountTier.FOUNDER) AmberGold else EmeraldPrimary
                        )
                    }
                    Text(
                        text = when (tier) {
                            AccountTier.FOUNDER -> "Founder Account: All automation, multi-platform rules, debt forecasting, and cloud backup features are permanently free."
                            AccountTier.FREE -> "Public Free Plan: Core Pidge automation, manual entry, bills, and debt ledger included. Optional Premium subscription can be connected via Google Play Billing."
                            AccountTier.PREMIUM -> "Premium Plan Active."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Security & Lock
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Filled.Security, contentDescription = null, tint = EmeraldPrimary)
                        Text("Security & Preferences", style = MaterialTheme.typography.titleLarge)
                    }

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("App PIN Lock", style = MaterialTheme.typography.titleMedium)
                            Text(if (pinEnabled) "PIN protection active" else "Protect earnings & debt records", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (pinEnabled) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                OutlinedButton(onClick = { showPinDialog = true }) { Text("Change") }
                                OutlinedButton(onClick = onDisablePin) { Text("Disable") }
                            }
                        } else {
                            Button(onClick = { showPinDialog = true }, modifier = Modifier.testTag("setup_pin_button")) {
                                Text("Set PIN")
                            }
                        }
                    }

                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Biometric Unlock", style = MaterialTheme.typography.titleMedium)
                                Text("Fingerprint / Face unlock (requires PIN enabled)", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Switch(
                                checked = biometricEnabled,
                                enabled = pinEnabled,
                                onCheckedChange = onSetBiometric
                            )
                        }
                    }

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Bill Due-Date Reminders", style = MaterialTheme.typography.titleMedium)
                            Text("Local alerts before monthly due dates", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(
                            checked = billRemindersEnabled,
                            onCheckedChange = { enable ->
                                if (enable && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    notificationPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                } else {
                                    onSetBillReminders(enable)
                                }
                            }
                        )
                    }

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Midnight Fintech Dark Mode", style = MaterialTheme.typography.titleMedium)
                            Text("Switch between Dark & Crisp Light ledger", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(checked = darkTheme, onCheckedChange = onSetDarkTheme)
                    }
                }
            }
        }

        // Notification Access & Platform Configs
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(
                                Icons.Filled.NotificationsActive,
                                contentDescription = null,
                                tint = if (state.notificationAccessEnabled) EmeraldPrimary else RoseAlert
                            )
                            Text("Notification Listener", style = MaterialTheme.typography.titleLarge)
                        }
                        StatusPill(
                            label = if (state.notificationAccessEnabled) "ACTIVE" else "DISABLED",
                            color = if (state.notificationAccessEnabled) EmeraldPrimary else RoseAlert
                        )
                    }
                    Text(
                        "Only notifications from enabled delivery packages below are read locally. All other apps, OTPs, and messages are skipped.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = onOpenNotificationSettings, modifier = Modifier.weight(1f)) {
                            Text("Notification Access")
                        }
                        OutlinedButton(onClick = { showAddPlatformDialog = true }, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.size(4.dp))
                            Text("Custom App")
                        }
                    }
                }
            }
        }

        item {
            Text("Platform Detection & Regex Rules", style = MaterialTheme.typography.titleLarge)
        }

        items(state.platformConfigs, key = { it.id }) { config ->
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(config.platformName, style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Packages: ${config.packageNamesCsv.ifBlank { "Manual entry only" }}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = config.autoDetectEnabled,
                        onCheckedChange = { onUpdatePlatformConfig(config.copy(autoDetectEnabled = it)) }
                    )
                    IconButton(onClick = { editingPlatform = config }) {
                        Icon(Icons.Filled.Edit, contentDescription = "Configure ${config.platformName} patterns")
                    }
                }
            }
        }

        // Offline + Optional Cloud Backup
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                border = BorderStroke(1.dp, SkyInfo.copy(alpha = 0.4f))
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Offline & Optional Cloud Backup", style = MaterialTheme.typography.titleLarge)
                    Text(
                        "Export a local JSON file anytime, or save an optional cloud snapshot to your private Firestore space. Raw notification text is never uploaded.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedButton(
                        onClick = { exportJsonLauncher.launch("hisab_backup_${System.currentTimeMillis()}.json") },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.size(6.dp))
                        Text("Export Local JSON Backup")
                    }
                    OutlinedTextField(
                        value = backupLabel,
                        onValueChange = { backupLabel = it },
                        label = { Text("Cloud Snapshot Label") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = { onUploadCloudBackup(backupLabel) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("upload_cloud_backup_button")
                    ) {
                        Icon(Icons.Filled.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.size(6.dp))
                        Text("Back Up Ledger to Firestore")
                    }
                    if (!state.cloudError.isNullOrBlank()) {
                        Text(
                            text = "Cloud notice: ${state.cloudError}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = RoseAlert
                        )
                    }
                }
            }
        }

        if (state.cloudBackups.isNotEmpty()) {
            item { Text("Cloud Backup Snapshots", style = MaterialTheme.typography.titleMedium) }
            items(state.cloudBackups, key = { it.id }) { bkp ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(bkp.label, style = MaterialTheme.typography.titleMedium)
                            Text(
                                "${bkp.ordersCount} orders • ${bkp.billsCount} bills • ${bkp.debtsCount} debts • Bal ${formatInr(bkp.availableBalance)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(onClick = { onRestoreCloudBackup(bkp.id) }) {
                            Icon(Icons.Filled.Restore, contentDescription = "Restore backup", tint = EmeraldPrimary)
                        }
                        IconButton(onClick = { onDeleteCloudBackup(bkp.id) }) {
                            Icon(Icons.Filled.Delete, contentDescription = "Delete backup", tint = RoseAlert)
                        }
                    }
                }
            }
        }

        item {
            OutlinedButton(
                onClick = onLogout,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("sign_out_button")
            ) {
                Icon(Icons.Filled.Logout, contentDescription = null)
                Spacer(Modifier.size(8.dp))
                Text("Sign Out")
            }
        }
    }

    if (showPinDialog) {
        var newPin by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showPinDialog = false },
            title = { Text("Set 4–6 Digit App PIN") },
            text = {
                OutlinedTextField(
                    value = newPin,
                    onValueChange = { if (it.length <= 6 && it.all(Char::isDigit)) newPin = it },
                    label = { Text("PIN (4–6 digits)") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(onClick = {
                    onSetPin(newPin)
                    showPinDialog = false
                }) { Text("Save PIN") }
            },
            dismissButton = {
                TextButton(onClick = { showPinDialog = false }) { Text("Cancel") }
            }
        )
    }

    editingPlatform?.let { cfg ->
        EditPlatformConfigDialog(
            config = cfg,
            onDismiss = { editingPlatform = null },
            onSave = { updated ->
                onUpdatePlatformConfig(updated)
                editingPlatform = null
            }
        )
    }

    if (showAddPlatformDialog) {
        AddCustomPlatformDialog(
            onDismiss = { showAddPlatformDialog = false },
            onSave = { name, pkg, orderRx, amtRx ->
                onAddCustomPlatform(name, pkg, orderRx, amtRx)
                showAddPlatformDialog = false
            }
        )
    }
}

@Composable
private fun EditPlatformConfigDialog(
    config: PlatformConfigEntity,
    onDismiss: () -> Unit,
    onSave: (PlatformConfigEntity) -> Unit
) {
    var packages by remember { mutableStateOf(config.packageNamesCsv) }
    var orderRegex by remember { mutableStateOf(config.orderIdRegex) }
    var amountRegex by remember { mutableStateOf(config.amountRegex) }
    var deliveredKw by remember { mutableStateOf(config.deliveredKeywordsCsv) }
    var cancelledKw by remember { mutableStateOf(config.cancelledKeywordsCsv) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Configure ${config.platformName}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = packages,
                    onValueChange = { packages = it },
                    label = { Text("Android Package Names (comma separated)") },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = orderRegex,
                    onValueChange = { orderRegex = it },
                    label = { Text("Order ID Regex") },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = amountRegex,
                    onValueChange = { amountRegex = it },
                    label = { Text("Amount Regex") },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = deliveredKw,
                    onValueChange = { deliveredKw = it },
                    label = { Text("Delivered Keywords") },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = cancelledKw,
                    onValueChange = { cancelledKw = it },
                    label = { Text("Cancelled Keywords") },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(onClick = {
                onSave(
                    config.copy(
                        packageNamesCsv = packages.trim(),
                        orderIdRegex = orderRegex.trim(),
                        amountRegex = amountRegex.trim(),
                        deliveredKeywordsCsv = deliveredKw.trim(),
                        cancelledKeywordsCsv = cancelledKw.trim()
                    )
                )
            }) { Text("Save Rules") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun AddCustomPlatformDialog(
    onDismiss: () -> Unit,
    onSave: (String, String, String, String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var pkg by remember { mutableStateOf("") }
    var orderRx by remember { mutableStateOf("") }
    var amtRx by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Custom Delivery Platform") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Platform Name (e.g. Borzo / Dunzo)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = pkg,
                    onValueChange = { pkg = it },
                    label = { Text("Package Name (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = orderRx,
                    onValueChange = { orderRx = it },
                    label = { Text("Custom Order Regex (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = amtRx,
                    onValueChange = { amtRx = it },
                    label = { Text("Custom Amount Regex (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(onClick = { onSave(name, pkg, orderRx, amtRx) }) { Text("Add Platform") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
