package com.example

import android.os.Bundle
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkRequest
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.AccountingEngine
import com.example.data.AlAmirRepository
import com.example.data.CloudLedgerRepository
import com.example.data.GoogleAuthHelper
import com.example.model.ChartOfAccounts
import com.example.model.ShopSettings
import com.example.ui.components.*
import com.example.ui.screens.*
import com.example.ui.theme.*
import com.example.util.Formatters
import com.example.viewmodel.AlAmirViewModel
import com.example.viewmodel.MainTab
import com.example.viewmodel.ReportsSubTab
import kotlinx.coroutines.launch
import kotlinx.coroutines.awaitCancellation
import android.content.Context

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            AlAmirProTheme {
                AlAmirRoot()
            }
        }
    }
}

@Composable
fun AlAmirRoot() {
    val context = LocalContext.current
    val appContext = context.applicationContext
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val activityScope = rememberCoroutineScope()

    val firebaseUser by remember(appContext) {
        GoogleAuthHelper.authStateFlow(appContext)
    }.collectAsStateWithLifecycle(initialValue = null)

    var isGoogleSigningIn by remember { mutableStateOf(false) }
    var hasAttemptedAutoSignIn by rememberSaveable { mutableStateOf(false) }
    var initialShopSettings by remember { mutableStateOf(ShopSettings()) }

    val loginSnackbarHostState = remember { SnackbarHostState() }
    var loginSnackbarIsError by remember { mutableStateOf(false) }

    fun showLoginMessage(message: String, isError: Boolean) {
        loginSnackbarIsError = isError
        activityScope.launch {
            loginSnackbarHostState.currentSnackbarData?.dismiss()
            loginSnackbarHostState.showSnackbar(message = message, duration = SnackbarDuration.Short)
        }
    }

    LaunchedEffect(Unit) {
        if (firebaseUser == null && !hasAttemptedAutoSignIn) {
            hasAttemptedAutoSignIn = true
            if (!GoogleAuthHelper.isInternetAvailable(appContext)) {
                showLoginMessage(
                    "الاتصال بالإنترنت مطلوب لإتمام تسجيل الدخول الأول بحساب Google.",
                    isError = true
                )
            } else {
                GoogleAuthHelper.attemptAutoSignIn(
                    context = context,
                    credentialManager = credentialManager,
                    scope = activityScope,
                    onAuthSuccess = { user ->
                        showLoginMessage(
                            "مرحباً ${user.displayName ?: "بك"} — تم تفعيل الحفظ السحابي",
                            isError = false
                        )
                    },
                    onUnauthenticated = { /* Stay on LoginScreen */ }
                )
            }
        }
    }

    val isFirebaseConfigured = remember(appContext) {
        GoogleAuthHelper.isFirebaseConfigured(appContext)
    }
    val isGoogleConfigured = remember(appContext) {
        GoogleAuthHelper.isGoogleConfigured(appContext)
    }

    if (firebaseUser == null) {
        Box(modifier = Modifier.fillMaxSize()) {
            LoginScreen(
                shopSettings = initialShopSettings,
                isAuthenticating = isGoogleSigningIn,
                isFirebaseConfigured = isFirebaseConfigured,
                isGoogleConfigured = isGoogleConfigured,
                onGoogleSignInClick = {
                    if (!isGoogleSigningIn) {
                        if (!isFirebaseConfigured) {
                            showLoginMessage(
                                "تعذرت تهيئة Firebase. تحقق من google-services.json وإعداد Google Services.",
                                isError = true
                            )
                        } else if (!isGoogleConfigured) {
                            showLoginMessage(
                                "تعذر العثور على معرّف Google Web Client من موارد التطبيق.",
                                isError = true
                            )
                        } else if (!GoogleAuthHelper.isInternetAvailable(appContext)) {
                            showLoginMessage(
                                "الاتصال بالإنترنت مطلوب لإتمام تفعيل حساب Google لأول مرة.",
                                isError = true
                            )
                        } else {
                            isGoogleSigningIn = true
                            GoogleAuthHelper.onGoogleSignInClicked(
                                context = context,
                                credentialManager = credentialManager,
                                scope = activityScope,
                                onAuthSuccess = { user ->
                                    isGoogleSigningIn = false
                                    showLoginMessage(
                                        "تم تسجيل الدخول بحساب Google وحفظ العمليات سحابياً",
                                        isError = false
                                    )
                                },
                                onAuthError = { errorMsg ->
                                    isGoogleSigningIn = false
                                    showLoginMessage(errorMsg, isError = true)
                                },
                                onAuthCancelled = {
                                    isGoogleSigningIn = false
                                }
                            )
                        }
                    }
                },
                onEmailSignIn = { email, password ->
                    if (!isGoogleSigningIn) {
                        if (!GoogleAuthHelper.isInternetAvailable(appContext)) {
                            showLoginMessage(
                                "الاتصال بالإنترنت مطلوب لتسجيل الدخول بالبريد.",
                                isError = true
                            )
                        } else {
                            isGoogleSigningIn = true
                            GoogleAuthHelper.signInWithEmail(
                                context = appContext,
                                scope = activityScope,
                                email = email,
                                password = password,
                                onSuccess = {
                                    isGoogleSigningIn = false
                                    showLoginMessage("تم تسجيل الدخول بنجاح.", isError = false)
                                },
                                onError = { message ->
                                    isGoogleSigningIn = false
                                    showLoginMessage(message, isError = true)
                                }
                            )
                        }
                    }
                },
                onEmailSignUp = { email, password ->
                    if (!isGoogleSigningIn) {
                        if (!GoogleAuthHelper.isInternetAvailable(appContext)) {
                            showLoginMessage(
                                "الاتصال بالإنترنت مطلوب لإنشاء الحساب وتفعيله.",
                                isError = true
                            )
                        } else {
                            isGoogleSigningIn = true
                            GoogleAuthHelper.createEmailAccount(
                                context = appContext,
                                scope = activityScope,
                                email = email,
                                password = password,
                                onVerificationSent = {
                                    isGoogleSigningIn = false
                                    showLoginMessage(
                                        "أُنشئ الحساب. افتح رسالة التفعيل في بريدك ثم سجّل الدخول.",
                                        isError = false
                                    )
                                },
                                onError = { message ->
                                    isGoogleSigningIn = false
                                    showLoginMessage(message, isError = true)
                                }
                            )
                        }
                    }
                },
                onPasswordReset = { email ->
                    if (!isGoogleSigningIn) {
                        isGoogleSigningIn = true
                        GoogleAuthHelper.sendPasswordReset(
                            context = appContext,
                            scope = activityScope,
                            email = email,
                            onSent = {
                                isGoogleSigningIn = false
                                showLoginMessage(
                                    "أُرسل رابط إعادة تعيين كلمة المرور إلى بريدك.",
                                    isError = false
                                )
                            },
                            onError = { message ->
                                isGoogleSigningIn = false
                                showLoginMessage(message, isError = true)
                            }
                        )
                    }
                }
            )
            SnackbarHost(
                hostState = loginSnackbarHostState,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(16.dp)
            ) { data ->
                Snackbar(
                    snackbarData = data,
                    containerColor = if (loginSnackbarIsError) DangerRed else NavyDeep,
                    contentColor = Color.White
                )
            }
        }
        return
    }

    val activeUser = firebaseUser
    val sessionKey = activeUser?.uid ?: "local"

    key(sessionKey) {
        val viewModel: AlAmirViewModel = viewModel(
            key = sessionKey,
            factory = viewModelFactory {
                initializer {
                    AlAmirViewModel(
                        appContext = appContext,
                        repository = AlAmirRepository(appContext, activeUser?.uid),
                        cloudRepo = if (activeUser != null) CloudLedgerRepository(appContext) else null,
                        authUid = activeUser?.uid,
                        authEmail = activeUser?.email,
                        authDisplayName = activeUser?.displayName
                    )
                }
            }
        )

        AlAmirProAuthenticatedApp(
            viewModel = viewModel,
            onLogoutClick = {
                if (activeUser != null) {
                    GoogleAuthHelper.signOut(credentialManager, activityScope)
                }
            }
        )
    }
}

@Composable
fun AlAmirProAuthenticatedApp(
    viewModel: AlAmirViewModel,
    onLogoutClick: () -> Unit
) {
    val appContext = LocalContext.current.applicationContext
    val state by viewModel.appState.collectAsStateWithLifecycle()
    val isLoaded by viewModel.isLoaded.collectAsStateWithLifecycle()
    val isCloudSyncing by viewModel.isCloudSyncing.collectAsStateWithLifecycle()
    val cloudSyncError by viewModel.lastCloudSyncError.collectAsStateWithLifecycle()
    val isSubmitting by viewModel.isSubmittingOperation.collectAsStateWithLifecycle()
    val activeTab by viewModel.activeTab.collectAsStateWithLifecycle()
    val activeReportTab by viewModel.activeReportTab.collectAsStateWithLifecycle()
    val showNewTicketModal by viewModel.showNewTicketModal.collectAsStateWithLifecycle()
    val showClosingModal by viewModel.showClosingModal.collectAsStateWithLifecycle()
    val showTransferModal by viewModel.showTransferModal.collectAsStateWithLifecycle()
    val selectedReport by viewModel.selectedClosingReport.collectAsStateWithLifecycle()
    val showBackupModal by viewModel.showBackupModal.collectAsStateWithLifecycle()

    var inventoryInitialSubTab by remember { mutableStateOf(0) }
    var pendingEncryptKey by remember { mutableStateOf("") }

    val snackbarHostState = remember { SnackbarHostState() }
    var lastToastIsError by remember { mutableStateOf(false) }

    LaunchedEffect(viewModel) {
        viewModel.toastEvents.collect { event ->
            lastToastIsError = event.isError
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(
                message = event.message,
                duration = SnackbarDuration.Short
            )
        }
    }

    LaunchedEffect(viewModel) {
        val cm = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                viewModel.syncNowToCloud()
            }
        }
        cm?.registerNetworkCallback(NetworkRequest.Builder().build(), callback)
        try {
            awaitCancellation()
        } finally {
            cm?.unregisterNetworkCallback(callback)
        }
    }

    val exportJsonLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri -> uri?.let { viewModel.exportPlainJsonToUri(it) } }

    val importJsonLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri -> uri?.let { viewModel.importPlainJsonFromUri(it) } }

    val exportEncryptedLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { uri -> uri?.let { viewModel.exportEncryptedToUri(it, pendingEncryptKey) } }

    val importEncryptedLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri -> uri?.let { viewModel.importEncryptedFromUri(it, pendingEncryptKey) } }

    if (!isLoaded) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(NavyDeep),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                CircularProgressIndicator(color = Color.White)
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = if (viewModel.authUid != null) {
                        "جاري تحميل بيانات الحساب من السحابة..."
                    } else {
                        "جاري تجهيز السجل المحاسبي..."
                    },
                    color = Color.White,
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }
        return
    }

    val capitalBalance = AccountingEngine.getAccountBalance(state.journalEntries, ChartOfAccounts.CAPITAL)
    val isCloudAuthenticated = viewModel.authUid != null
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val uiScope = rememberCoroutineScope()

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isTablet = maxWidth >= 768.dp

        BackHandler(enabled = !isTablet && drawerState.isOpen) {
            uiScope.launch { drawerState.close() }
        }
        BackHandler(enabled = activeTab != MainTab.HOME && (isTablet || !drawerState.isOpen)) {
            viewModel.selectTab(MainTab.HOME)
        }

        val appScaffold: @Composable () -> Unit = {
            Scaffold(
                containerColor = SlateBg,
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
                topBar = {
                    AlAmirHeader(
                        screenTitle = activeTab.title,
                        shopSettings = state.shopSettings,
                        capitalText = Formatters.number(capitalBalance),
                        isCloudAuthenticated = isCloudAuthenticated,
                        isCloudSyncing = isCloudSyncing,
                        hasCloudError = cloudSyncError != null,
                        showMenuButton = !isTablet,
                        onMenuClick = { uiScope.launch { drawerState.open() } },
                        onCapitalBadgeClick = { viewModel.setShowClosingModal(true) },
                        onBackupClick = { viewModel.setShowBackupModal(true) },
                        onLogoutClick = onLogoutClick
                    )
                },
                snackbarHost = {
                    SnackbarHost(
                        hostState = snackbarHostState,
                        modifier = Modifier.navigationBarsPadding()
                    ) { data ->
                        Snackbar(
                            snackbarData = data,
                            containerColor = if (lastToastIsError) DangerRed else VaultGreen,
                            contentColor = Color.White
                        )
                    }
                }
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .navigationBarsPadding()
                ) {
                    when (activeTab) {
                        MainTab.HOME -> DashboardScreen(
                            state = state,
                            onQuickNewTicket = { viewModel.setShowNewTicketModal(true) },
                            onQuickPos = { viewModel.selectTab(MainTab.POS) },
                            onQuickWallet = { viewModel.selectTab(MainTab.WALLETS) },
                            onQuickPurchases = {
                                inventoryInitialSubTab = 1
                                viewModel.selectTab(MainTab.INVENTORY)
                            },
                            onQuickTools = { viewModel.selectReportSubTab(ReportsSubTab.TOOLS) },
                            onQuickExpense = { viewModel.selectReportSubTab(ReportsSubTab.EXPENSES) },
                            onQuickPrintVault = { viewModel.selectTab(MainTab.VAULTS) },
                            onOpenTransfer = { viewModel.setShowTransferModal(true) },
                            onOpenClosing = { viewModel.setShowClosingModal(true) },
                            onGoToRepairs = { viewModel.selectTab(MainTab.REPAIRS) }
                        )

                        MainTab.VAULTS -> VaultsScreen(
                            state = state,
                            isSubmitting = isSubmitting,
                            isClosedDay = { viewModel.isRecordInClosedDay(it) },
                            onOpenTransfer = { viewModel.setShowTransferModal(true) },
                            onOpenClosing = { viewModel.setShowClosingModal(true) },
                            onViewReport = { viewModel.setSelectedClosingReport(it) },
                            onAddPrintOpeningBalance = { amt, note ->
                                viewModel.addPrintVaultOpeningBalance(amt, note)
                            },
                            onRecordPrintOp = { type, qty, price, vault, note ->
                                viewModel.recordPrintOperation(type, qty, price, vault, note)
                            },
                            onEditPrintOp = { id, type, qty, price, vault, note, pwd ->
                                viewModel.editPrintOperation(id, type, qty, price, vault, note, pwd)
                            },
                            onDeletePrintOp = { id, pwd ->
                                viewModel.deletePrintOperation(id, pwd)
                            }
                        )

                        MainTab.REPAIRS -> RepairsScreen(
                            state = state,
                            isClosedDay = { viewModel.isRecordInClosedDay(it) },
                            onOpenNewTicket = { viewModel.setShowNewTicketModal(true) },
                            onUpdateStatus = { id, st -> viewModel.updateTicketStatus(id, st) },
                            onAddPart = { tId, iId, name, qty, cost, sell ->
                                viewModel.addPartToTicket(tId, iId, name, qty, cost, sell)
                            },
                            onDeliverTicket = { id -> viewModel.deliverRepairTicket(id) },
                            onEditTicket = { id, type, name, phone, dev, fault, acc, fee, pat, status, parts, pwd ->
                                viewModel.editRepairTicket(
                                    id, type, name, phone, dev, fault, acc, fee, pat, status, parts, pwd
                                )
                            },
                            onDeleteTicket = { id, pwd ->
                                viewModel.deleteRepairTicket(id, pwd)
                            },
                            onNotify = { msg, err -> viewModel.notify(msg, err) }
                        )

                        MainTab.POS -> PosAndInvoicesScreen(
                            state = state,
                            isSubmitting = isSubmitting,
                            isClosedDay = { viewModel.isRecordInClosedDay(it) },
                            onCheckout = { cart, disc, method, cId, newName, newPhone, onCreated ->
                                viewModel.checkoutPos(cart, disc, method, cId, newName, newPhone, onCreated)
                            },
                            onReturnInvoice = { id -> viewModel.returnPosInvoice(id) },
                            onEditInvoice = { id, lines, disc, method, custId, newName, newPhone, pwd ->
                                viewModel.editPosInvoice(id, lines, disc, method, custId, newName, newPhone, pwd)
                            },
                            onDeleteInvoice = { id, pwd ->
                                viewModel.deletePosInvoice(id, pwd)
                            }
                        )

                        MainTab.INVENTORY -> InventoryScreen(
                            state = state,
                            initialSubTab = inventoryInitialSubTab,
                            isSubmitting = isSubmitting,
                            isClosedDay = { viewModel.isRecordInClosedDay(it) },
                            onAddItem = { code, bar, name, cat, cost, sell, qty, method, supId, vault ->
                                viewModel.addInventoryItem(code, bar, name, cat, cost, sell, qty, method, supId, vault)
                            },
                            onSupplyItem = { id, qty, cost, method, supId, newSup, vault ->
                                viewModel.supplyInventory(id, qty, cost, method, supId, newSup, vault)
                            },
                            onEditPurchase = { id, itemId, qty, unitCost, legacyTotal, legacySummary, method, supId, newSup, vault, pwd ->
                                viewModel.editPurchaseInvoice(
                                    id, itemId, qty, unitCost, legacyTotal, legacySummary,
                                    method, supId, newSup, vault, pwd
                                )
                            },
                            onDeletePurchase = { id, pwd ->
                                viewModel.deletePurchaseInvoice(id, pwd)
                            }
                        )

                        MainTab.WALLETS -> WalletsScreen(
                            state = state,
                            isSubmitting = isSubmitting,
                            isClosedDay = { viewModel.isRecordInClosedDay(it) },
                            onRecordWalletOp = { wId, type, amt, comm, phone ->
                                viewModel.recordWalletOperation(wId, type, amt, comm, phone)
                            },
                            onEditWalletOp = { txId, wId, type, amt, comm, phone, pwd ->
                                viewModel.editWalletTransaction(txId, wId, type, amt, comm, phone, pwd)
                            },
                            onDeleteWalletOp = { txId, pwd ->
                                viewModel.deleteWalletTransaction(txId, pwd)
                            }
                        )

                        MainTab.STOCKTAKE -> StocktakeScreen(
                            state = state,
                            onCommitStocktake = { counts -> viewModel.commitStocktake(counts) }
                        )

                        MainTab.REPORTS_TOOLS -> ReportsAndToolsScreen(
                            state = state,
                            activeSubTab = activeReportTab,
                            isSubmitting = isSubmitting,
                            isClosedDay = { viewModel.isRecordInClosedDay(it) },
                            onSelectSubTab = { viewModel.selectReportSubTab(it) },
                            onOpenClosing = { viewModel.setShowClosingModal(true) },
                            onViewReport = { viewModel.setSelectedClosingReport(it) },
                            onRenewTool = { id, exp, fee, vault -> viewModel.renewTool(id, exp, fee, vault) },
                            onAddTool = { name, type, fee, exp, vault -> viewModel.addTool(name, type, fee, exp, vault) },
                            onAddExpense = { cat, desc, amt, vault -> viewModel.addOperatingExpense(cat, desc, amt, vault) },
                            onEditExpense = { id, cat, desc, amt, vault, pwd ->
                                viewModel.editOperatingExpense(id, cat, desc, amt, vault, pwd)
                            },
                            onDeleteExpense = { id, pwd -> viewModel.deleteOperatingExpense(id, pwd) },
                            onPostManualJournal = { desc, ref, lines -> viewModel.postManualJournal(desc, ref, lines) },
                            onReverseJournal = { id -> viewModel.reverseJournal(id) },
                            onAddFixedAsset = { name, cost, dep, vault -> viewModel.addFixedAsset(name, cost, dep, vault) },
                            onPostDepreciation = { id -> viewModel.postDepreciation(id) },
                            onRecordPartyVoucher = { pId, amt, vault, note -> viewModel.recordPartyVoucher(pId, amt, vault, note) },
                            onEditPartyVoucher = { id, amt, vault, note, pwd ->
                                viewModel.editPartyVoucher(id, amt, vault, note, pwd)
                            },
                            onDeletePartyVoucher = { id, pwd -> viewModel.deletePartyVoucher(id, pwd) },
                            onAddParty = { name, phone, type -> viewModel.addParty(name, phone, type) }
                        )

                        MainTab.SETTINGS -> SettingsScreen(
                            state = state,
                            onSaveSettings = { settings -> viewModel.updateShopSettings(settings) },
                            onPickLogo = { uri -> viewModel.savePickedLogo(uri) },
                            onRemoveLogo = { viewModel.removeLogo() },
                            onOpenAuditLog = { viewModel.selectReportSubTab(ReportsSubTab.AUDIT_LOG) },
                            onOpenBackup = { viewModel.setShowBackupModal(true) }
                        )
                    }
                }
            }
        }

        if (isTablet) {
            PermanentNavigationDrawer(
                drawerContent = {
                    AlAmirSideDrawerContent(
                        activeTab = activeTab,
                        shopSettings = state.shopSettings,
                        operatorEmail = viewModel.currentOperatorEmail,
                        onSelectTab = { tab ->
                            if (tab == MainTab.INVENTORY) inventoryInitialSubTab = 0
                            viewModel.selectTab(tab)
                        }
                    )
                },
                content = appScaffold
            )
        } else {
            ModalNavigationDrawer(
                drawerState = drawerState,
                drawerContent = {
                    AlAmirSideDrawerContent(
                        activeTab = activeTab,
                        shopSettings = state.shopSettings,
                        operatorEmail = viewModel.currentOperatorEmail,
                        onSelectTab = { tab ->
                            if (tab == MainTab.INVENTORY) inventoryInitialSubTab = 0
                            viewModel.selectTab(tab)
                            uiScope.launch { drawerState.close() }
                        }
                    )
                },
                content = appScaffold
            )
        }
    }

    // Global Modals
    if (showNewTicketModal) {
        NewTicketModal(
            onDismiss = { viewModel.setShowNewTicketModal(false) },
            onCreate = { type, name, phone, dev, fault, acc, fee, pat ->
                viewModel.createRepairTicket(type, name, phone, dev, fault, acc, fee, pat)
            }
        )
    }

    if (showTransferModal) {
        VaultTransferModal(
            state = state,
            onDismiss = { viewModel.setShowTransferModal(false) },
            onSubmit = { from, to, amt, note -> viewModel.transferVault(from, to, amt, note) }
        )
    }

    if (showClosingModal) {
        DailyClosingModal(
            state = state,
            onDismiss = { viewModel.setShowClosingModal(false) },
            onConfirmClosing = { counted, transfer -> viewModel.closeDailyShift(counted, transfer) }
        )
    }

    selectedReport?.let { report ->
        ClosingReportModal(
            report = report,
            shopSettings = state.shopSettings,
            onDismiss = { viewModel.setSelectedClosingReport(null) }
        )
    }

    if (showBackupModal) {
        BackupAndExportModal(
            isCloudAuthenticated = isCloudAuthenticated,
            isCloudSyncing = isCloudSyncing,
            cloudSyncError = cloudSyncError,
            lastBackupMillis = state.session.lastBackupMillis,
            onSyncCloudNow = { viewModel.syncNowToCloud() },
            onDismiss = { viewModel.setShowBackupModal(false) },
            onExportJson = { exportJsonLauncher.launch("shop_backup.json") },
            onImportJson = { importJsonLauncher.launch(arrayOf("application/json", "*/*")) },
            onExportEncrypted = { key ->
                pendingEncryptKey = key
                exportEncryptedLauncher.launch("shop_drive_encrypted.enc")
            },
            onImportEncrypted = { key ->
                pendingEncryptKey = key
                importEncryptedLauncher.launch(arrayOf("*/*"))
            }
        )
    }
}
