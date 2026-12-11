package com.example

import android.app.Application
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.DeliveryDining
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.hisab.data.prefs.SecurityAndPrefsStore
import com.example.hisab.notifications.HisabNotificationListenerService
import com.example.hisab.ui.screens.AllocationsAndBillsScreen
import com.example.hisab.ui.screens.AuthScreen
import com.example.hisab.ui.screens.DashboardScreen
import com.example.hisab.ui.screens.DebtsAndLedgerScreen
import com.example.hisab.ui.screens.EarningsAndOrdersScreen
import com.example.hisab.ui.screens.PinAndBiometricLockScreen
import com.example.hisab.ui.screens.SettingsAndSecurityScreen
import com.example.hisab.ui.screens.signOutUser
import com.example.hisab.ui.viewmodel.HisabViewModel
import com.example.ui.theme.HisabTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth

private enum class HisabTab(val route: String, val label: String, val icon: ImageVector) {
    DASHBOARD("dashboard", "Home", Icons.Filled.Dashboard),
    ORDERS("orders", "Orders", Icons.Filled.DeliveryDining),
    BILLS("bills", "Bills", Icons.Filled.AccountBalanceWallet),
    DEBTS("debts", "Debts", Icons.Filled.ReceiptLong),
    SETTINGS("settings", "Settings", Icons.Filled.Settings)
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            AppRoot()
        }
    }
}

@Composable
fun AppRoot() {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        HisabTheme(darkTheme = true) {
            AuthScreen(
                onAuthSuccess = { currentUser = Firebase.auth.currentUser }
            )
        }
    } else {
        key(user.uid) {
            AuthenticatedWorkspace(firebaseUser = user)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AuthenticatedWorkspace(firebaseUser: FirebaseUser) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: HisabViewModel = viewModel(
        key = firebaseUser.uid,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) as Application
                HisabViewModel.create(
                    application = app,
                    uid = firebaseUser.uid,
                    displayName = firebaseUser.displayName.orEmpty(),
                    email = firebaseUser.email.orEmpty(),
                    isEmailVerified = firebaseUser.isEmailVerified
                )
            }
        }
    )

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val pinEnabled by viewModel.pinEnabled.collectAsStateWithLifecycle()
    val biometricEnabled by viewModel.biometricEnabled.collectAsStateWithLifecycle()
    val billRemindersEnabled by viewModel.billRemindersEnabled.collectAsStateWithLifecycle()
    val darkTheme by viewModel.darkTheme.collectAsStateWithLifecycle()
    val isUnlocked by viewModel.isUnlocked.collectAsStateWithLifecycle()
    val snackbarMessage by viewModel.snackbarMessage.collectAsStateWithLifecycle()

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshNotificationAccess()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val performLogout: () -> Unit = {
        signOutUser(
            credentialManager = credentialManager,
            scope = scope,
            onBeforeSignOut = {
                SecurityAndPrefsStore(context.applicationContext).setActiveUserId(null)
            }
        )
    }

    HisabTheme(darkTheme = darkTheme) {
        if (pinEnabled && !isUnlocked) {
            PinAndBiometricLockScreen(
                biometricEnabled = biometricEnabled,
                onVerifyPin = { pin, onErr -> viewModel.verifyPinAndUnlock(pin, onErr) },
                onBiometricSuccess = { viewModel.unlockWithBiometric() },
                onLogout = performLogout
            )
            return@HisabTheme
        }

        val navController = rememberNavController()
        val backStackEntry by navController.currentBackStackEntryAsState()
        val currentRoute = backStackEntry?.destination?.route ?: HisabTab.DASHBOARD.route
        val snackbarHostState = remember { SnackbarHostState() }

        var openQuickOrderDialog by remember { mutableStateOf(false) }
        var openQuickExpenseDialog by remember { mutableStateOf(false) }

        LaunchedEffect(snackbarMessage) {
            snackbarMessage?.let {
                snackbarHostState.showSnackbar(it)
                viewModel.clearSnackbar()
            }
        }

        val navigateToTab: (HisabTab) -> Unit = { tab ->
            navController.navigate(tab.route) {
                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                launchSingleTop = true
                restoreState = true
            }
        }

        val openNotificationSettings: () -> Unit = {
            context.startActivity(HisabNotificationListenerService.openNotificationListenerSettingsIntent())
        }

        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useRail = maxWidth >= 680.dp

            Scaffold(
                topBar = {
                    TopAppBar(
                        title = {
                            val title = HisabTab.entries.firstOrNull { it.route == currentRoute }?.let {
                                if (it == HisabTab.DASHBOARD) "HISAB Ledger" else it.label
                            } ?: "HISAB"
                            Text(title)
                        }
                    )
                },
                snackbarHost = { SnackbarHost(snackbarHostState) },
                bottomBar = {
                    if (!useRail) {
                        NavigationBar(windowInsets = WindowInsets(0, 0, 0, 0)) {
                            HisabTab.entries.forEach { tab ->
                                NavigationBarItem(
                                    selected = currentRoute == tab.route,
                                    onClick = { navigateToTab(tab) },
                                    icon = { Icon(tab.icon, contentDescription = tab.label) },
                                    label = { Text(tab.label) },
                                    modifier = Modifier.testTag("nav_${tab.route}")
                                )
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (useRail) {
                        NavigationRail {
                            HisabTab.entries.forEach { tab ->
                                NavigationRailItem(
                                    selected = currentRoute == tab.route,
                                    onClick = { navigateToTab(tab) },
                                    icon = { Icon(tab.icon, contentDescription = tab.label) },
                                    label = { Text(tab.label) },
                                    modifier = Modifier.testTag("rail_${tab.route}")
                                )
                            }
                        }
                    }

                    NavHost(
                        navController = navController,
                        startDestination = HisabTab.DASHBOARD.route,
                        modifier = Modifier.weight(1f)
                    ) {
                        composable(HisabTab.DASHBOARD.route) {
                            DashboardScreen(
                                state = uiState,
                                onOpenNotificationSettings = openNotificationSettings,
                                onNavigateToOrders = { navigateToTab(HisabTab.ORDERS) },
                                onNavigateToAllocationsBills = { navigateToTab(HisabTab.BILLS) },
                                onNavigateToDebtsLedger = { navigateToTab(HisabTab.DEBTS) },
                                onQuickAddManualOrder = {
                                    openQuickOrderDialog = true
                                    navigateToTab(HisabTab.ORDERS)
                                },
                                onQuickAddExpense = {
                                    openQuickExpenseDialog = true
                                    navigateToTab(HisabTab.DEBTS)
                                }
                            )
                        }

                        composable(HisabTab.ORDERS.route) {
                            EarningsAndOrdersScreen(
                                state = uiState,
                                openAddDialogImmediately = openQuickOrderDialog,
                                onDismissQuickAdd = { openQuickOrderDialog = false },
                                onOpenNotificationSettings = openNotificationSettings,
                                onAddManualOrder = viewModel::addManualOrder,
                                onVerifyOrCorrectOrder = viewModel::verifyOrCorrectOrder,
                                onTestSampleNotification = viewModel::testSampleNotification,
                                onClearLogs = viewModel::clearNotificationLogs
                            )
                        }

                        composable(HisabTab.BILLS.route) {
                            AllocationsAndBillsScreen(
                                state = uiState,
                                onUpdateAllocationRule = viewModel::updateAllocationRule,
                                onSaveBill = viewModel::saveBill,
                                onDeleteBill = viewModel::deleteBill,
                                onRecordBillPayment = viewModel::recordBillPayment,
                                onStartNewBillCycle = viewModel::startNewBillCycle
                            )
                        }

                        composable(HisabTab.DEBTS.route) {
                            DebtsAndLedgerScreen(
                                state = uiState,
                                openAddExpenseImmediately = openQuickExpenseDialog,
                                onDismissQuickExpense = { openQuickExpenseDialog = false },
                                onAddDebt = viewModel::addDebt,
                                onDeleteDebt = viewModel::deleteDebt,
                                onRecordDebtRepayment = viewModel::recordDebtRepayment,
                                onAddExpense = viewModel::addExpense,
                                onDeleteExpense = viewModel::deleteExpense
                            )
                        }

                        composable(HisabTab.SETTINGS.route) {
                            SettingsAndSecurityScreen(
                                state = uiState,
                                pinEnabled = pinEnabled,
                                biometricEnabled = biometricEnabled,
                                billRemindersEnabled = billRemindersEnabled,
                                darkTheme = darkTheme,
                                onOpenNotificationSettings = openNotificationSettings,
                                onUpdatePlatformConfig = viewModel::updatePlatformConfig,
                                onAddCustomPlatform = viewModel::addCustomPlatform,
                                onSetPin = viewModel::setPin,
                                onDisablePin = viewModel::disablePin,
                                onSetBiometric = viewModel::setBiometricEnabled,
                                onSetBillReminders = viewModel::setBillRemindersEnabled,
                                onSetDarkTheme = viewModel::setDarkTheme,
                                onUploadCloudBackup = viewModel::uploadCloudBackup,
                                onRestoreCloudBackup = viewModel::restoreCloudBackup,
                                onDeleteCloudBackup = viewModel::deleteCloudBackup,
                                onExportBackupJson = { viewModel.exportBackupJson() },
                                onLogout = performLogout
                            )
                        }
                    }
                }
            }
        }
    }
}
