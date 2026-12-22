package com.example.viewmodel

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AccountingEngine
import com.example.data.AlAmirRepository
import com.example.data.CloudLedgerRepository
import com.example.data.CryptoBackupManager
import com.example.data.SeedData
import com.example.data.StateSerializer
import com.example.model.AppState
import com.example.model.AuthMode
import com.example.model.AuthSession
import com.example.model.ClosingReport
import com.example.model.InvoiceLine
import com.example.model.ItemCategory
import com.example.model.JournalLine
import com.example.model.PartyType
import com.example.model.PaymentMethod
import com.example.model.RepairType
import com.example.model.ShopSettings
import com.example.model.TicketPart
import com.example.model.TicketStatus
import com.example.model.WalletTxType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class MainTab(val title: String) {
    HOME("الرئيسية"),
    VAULTS("الصناديق والإقفال"),
    REPAIRS("الصيانة والبرمجة"),
    POS("المبيعات"),
    INVENTORY("المخزون والمشتريات"),
    WALLETS("الرصيد والمحافظ"),
    STOCKTAKE("الجرد"),
    REPORTS_TOOLS("التقارير والأدوات"),
    SETTINGS("الإعدادات")
}

enum class ReportsSubTab(val title: String) {
    CLOSING_REPORTS("تقارير الإقفال"),
    TOOLS("أدوات واشتراكات (5150)"),
    EXPENSES("المصاريف التشغيلية (5100)"),
    JOURNAL("دفتر القيود"),
    TRIAL_BALANCE("ميزان المراجعة"),
    BALANCE_SHEET("الميزانية العمومية"),
    FIXED_ASSETS("الأصول الثابتة والإهلاك"),
    DEBTS("الديون والذمم"),
    AUDIT_LOG("سجل التعديلات والحذف")
}

data class ToastEvent(
    val message: String,
    val isError: Boolean = false
)

class AlAmirViewModel(
    private val appContext: Context,
    private val repository: AlAmirRepository,
    private val cloudRepo: CloudLedgerRepository?,
    val authUid: String?,
    val authEmail: String?,
    val authDisplayName: String?
) : ViewModel() {

    private val _appState = MutableStateFlow(SeedData.createInitialState())
    val appState: StateFlow<AppState> = _appState.asStateFlow()

    private val _isLoaded = MutableStateFlow(false)
    val isLoaded: StateFlow<Boolean> = _isLoaded.asStateFlow()

    private val _isCloudSyncing = MutableStateFlow(false)
    val isCloudSyncing: StateFlow<Boolean> = _isCloudSyncing.asStateFlow()

    private val _lastCloudSyncError = MutableStateFlow<String?>(null)
    val lastCloudSyncError: StateFlow<String?> = _lastCloudSyncError.asStateFlow()

    private val _isSubmittingOperation = MutableStateFlow(false)
    val isSubmittingOperation: StateFlow<Boolean> = _isSubmittingOperation.asStateFlow()

    private val _activeTab = MutableStateFlow(MainTab.HOME)
    val activeTab: StateFlow<MainTab> = _activeTab.asStateFlow()

    private val _activeReportTab = MutableStateFlow(ReportsSubTab.CLOSING_REPORTS)
    val activeReportTab: StateFlow<ReportsSubTab> = _activeReportTab.asStateFlow()

    private val _showNewTicketModal = MutableStateFlow(false)
    val showNewTicketModal: StateFlow<Boolean> = _showNewTicketModal.asStateFlow()

    private val _showClosingModal = MutableStateFlow(false)
    val showClosingModal: StateFlow<Boolean> = _showClosingModal.asStateFlow()

    private val _showTransferModal = MutableStateFlow(false)
    val showTransferModal: StateFlow<Boolean> = _showTransferModal.asStateFlow()

    private val _selectedClosingReport = MutableStateFlow<ClosingReport?>(null)
    val selectedClosingReport: StateFlow<ClosingReport?> = _selectedClosingReport.asStateFlow()

    private val _showBackupModal = MutableStateFlow(false)
    val showBackupModal: StateFlow<Boolean> = _showBackupModal.asStateFlow()

    private val _toastEvents = MutableSharedFlow<ToastEvent>(extraBufferCapacity = 10)
    val toastEvents: SharedFlow<ToastEvent> = _toastEvents.asSharedFlow()

    private var cloudObserverJob: Job? = null
    private var activeUploadsCount = 0
    private var lastCheckoutAttemptMs = 0L

    val currentOperatorEmail: String
        get() = authEmail?.takeIf { it.isNotBlank() }
            ?: _appState.value.session.email.takeIf { it.isNotBlank() }
            ?: "المستخدم المحلي"

    init {
        viewModelScope.launch {
            val localInitial = repository.ensureInitialized()
            if (authUid == null || cloudRepo == null) {
                val localState = localInitial.copy(
                    session = AuthSession(mode = AuthMode.LOCAL, email = "local@shop.pos")
                )
                if (localState != localInitial) {
                    repository.saveState(localState)
                }
                _appState.value = localState
                _isLoaded.value = true
                return@launch
            }

            _isCloudSyncing.value = true
            val resolvedEmail = authEmail?.takeIf { it.isNotBlank() }
                ?: localInitial.session.email.takeIf { it.isNotBlank() && it != "local@alamir.pro" && it != "local@shop.pos" }
                ?: "user@gmail.com"
            val resolvedName = authDisplayName?.takeIf { it.isNotBlank() }
                ?: localInitial.shopSettings.shopName

            val cloudResult = cloudRepo.loadCloudStateOnce(authUid)
            cloudResult.onSuccess { cloudState ->
                if (cloudState != null) {
                    val merged = cloudState.copy(
                        session = AuthSession(
                            mode = AuthMode.DRIVE_ENCRYPTED,
                            email = resolvedEmail,
                            lastBackupMillis = cloudState.session.lastBackupMillis ?: System.currentTimeMillis()
                        )
                    )
                    _appState.value = merged
                    repository.saveState(merged)
                    _lastCloudSyncError.value = null
                } else {
                    val seeded = localInitial.copy(
                        session = AuthSession(
                            mode = AuthMode.DRIVE_ENCRYPTED,
                            email = resolvedEmail,
                            lastBackupMillis = System.currentTimeMillis()
                        )
                    )
                    _appState.value = seeded
                    repository.saveState(seeded)
                    val uploadRes = cloudRepo.syncStateToCloud(seeded, resolvedEmail, resolvedName)
                    uploadRes.onSuccess {
                        _lastCloudSyncError.value = null
                    }.onFailure { err ->
                        _lastCloudSyncError.value = err.message ?: "فشل المزامنة السحابية الأولية"
                        notify("تعذر رفع البيانات الأولى للسحابة: ${err.message}", isError = true)
                    }
                }
            }.onFailure { err ->
                val fallback = localInitial.copy(
                    session = AuthSession(
                        mode = AuthMode.DRIVE_ENCRYPTED,
                        email = resolvedEmail,
                        lastBackupMillis = localInitial.session.lastBackupMillis
                    )
                )
                _appState.value = fallback
                _lastCloudSyncError.value = err.message ?: "تعذر الاتصال بالسحابة"
                notify("تعذر تحميل السجل السحابي، تم فتح النسخة المحلية: ${err.message}", isError = true)
            }

            _isCloudSyncing.value = false
            _isLoaded.value = true

            startCloudObserver(authUid, resolvedEmail)
        }
    }

    private fun startCloudObserver(uid: String, resolvedEmail: String) {
        val repo = cloudRepo ?: return
        cloudObserverJob?.cancel()
        cloudObserverJob = viewModelScope.launch {
            repo.observeCloudState(uid).collect { res ->
                res.onSuccess { cloudState ->
                    if (cloudState != null && activeUploadsCount == 0) {
                        val current = _appState.value
                        val normalized = cloudState.copy(
                            session = AuthSession(
                                mode = AuthMode.DRIVE_ENCRYPTED,
                                email = resolvedEmail,
                                lastBackupMillis = cloudState.session.lastBackupMillis
                                    ?: current.session.lastBackupMillis
                            )
                        )
                        if (normalized.copy(session = current.session) != current) {
                            _appState.value = normalized
                            repository.saveState(normalized)
                        }
                        _lastCloudSyncError.value = null
                    }
                }.onFailure { err ->
                    _lastCloudSyncError.value = err.message ?: "انقطع الاتصال بالمزامنة السحابية"
                }
            }
        }
    }

    private suspend fun syncStateToCloudInternal(
        state: AppState,
        showSuccessToast: Boolean
    ) {
        val repo = cloudRepo ?: return
        if (authUid == null) return

        activeUploadsCount++
        _isCloudSyncing.value = true
        try {
            val email = authEmail?.takeIf { it.isNotBlank() } ?: state.session.email
            val displayName = authDisplayName?.takeIf { it.isNotBlank() } ?: state.shopSettings.shopName
            val result = repo.syncStateToCloud(state, email, displayName)
            result.onSuccess {
                _lastCloudSyncError.value = null
                val updated = _appState.value.copy(
                    session = _appState.value.session.copy(
                        mode = AuthMode.DRIVE_ENCRYPTED,
                        email = email,
                        lastBackupMillis = System.currentTimeMillis()
                    )
                )
                _appState.value = updated
                repository.saveState(updated)
                if (showSuccessToast) {
                    notify("تم حفظ ومزامنة جميع العمليات سحابياً بنجاح")
                }
            }.onFailure { err ->
                val msg = err.message ?: "فشل الحفظ السحابي"
                _lastCloudSyncError.value = msg
                notify("تم الحفظ محلياً، تعذر الرفع السحابي: $msg", isError = true)
            }
        } finally {
            activeUploadsCount = (activeUploadsCount - 1).coerceAtLeast(0)
            _isCloudSyncing.value = false
        }
    }

    fun syncNowToCloud() {
        if (authUid == null || cloudRepo == null) {
            notify("المزامنة التلقائية متاحة عند تسجيل الدخول بحساب Google", isError = true)
            return
        }
        viewModelScope.launch {
            syncStateToCloudInternal(_appState.value, showSuccessToast = true)
        }
    }

    fun selectTab(tab: MainTab) {
        _activeTab.value = tab
    }

    fun selectReportSubTab(subTab: ReportsSubTab) {
        _activeTab.value = MainTab.REPORTS_TOOLS
        _activeReportTab.value = subTab
    }

    fun setShowNewTicketModal(show: Boolean) { _showNewTicketModal.value = show }
    fun setShowClosingModal(show: Boolean) { _showClosingModal.value = show }
    fun setShowTransferModal(show: Boolean) { _showTransferModal.value = show }
    fun setSelectedClosingReport(report: ClosingReport?) { _selectedClosingReport.value = report }
    fun setShowBackupModal(show: Boolean) { _showBackupModal.value = show }

    fun notify(message: String, isError: Boolean = false) {
        _toastEvents.tryEmit(ToastEvent(message, isError))
    }

    fun isRecordInClosedDay(createdAtMillis: Long): Boolean =
        AccountingEngine.isRecordInClosedDay(_appState.value, createdAtMillis)

    private fun applyMutation(
        successMessage: String,
        onSuccess: ((AppState) -> Unit)? = null,
        block: (AppState) -> Result<AppState>
    ): Boolean {
        val res = block(_appState.value)
        return res.fold(
            onSuccess = { newState ->
                val nextState = if (authUid != null) {
                    newState.copy(
                        session = newState.session.copy(
                            mode = AuthMode.DRIVE_ENCRYPTED,
                            email = authEmail?.takeIf { it.isNotBlank() } ?: newState.session.email,
                            lastBackupMillis = System.currentTimeMillis()
                        )
                    )
                } else {
                    newState
                }
                _appState.value = nextState
                viewModelScope.launch {
                    repository.saveState(nextState)
                    if (authUid != null && cloudRepo != null) {
                        syncStateToCloudInternal(nextState, showSuccessToast = false)
                    }
                }
                notify(successMessage, isError = false)
                onSuccess?.invoke(nextState)
                true
            },
            onFailure = { err ->
                notify(err.message ?: "حدث خطأ غير متوقع", isError = true)
                false
            }
        )
    }

    // --- Shop Settings & Logo ---
    fun updateShopSettings(settings: ShopSettings): Boolean =
        applyMutation("تم حفظ إعدادات المحل بنجاح") { state ->
            AccountingEngine.updateShopSettings(state, settings)
        }

    fun savePickedLogo(uri: Uri) {
        viewModelScope.launch {
            val res = runCatching {
                repository.copyLogoToInternalStorage(uri)
            }
            res.onSuccess { savedPath ->
                val updatedSettings = _appState.value.shopSettings.copy(logoUri = savedPath)
                updateShopSettings(updatedSettings)
            }.onFailure { err ->
                notify("تعذر حفظ صورة الشعار: ${err.message}", isError = true)
            }
        }
    }

    fun removeLogo() {
        val updated = _appState.value.shopSettings.copy(logoUri = "")
        updateShopSettings(updated)
    }

    // --- Backup: JSON Export/Import & AES Encrypted Drive Backup ---
    fun exportPlainJsonToUri(uri: Uri) {
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) {
                runCatching {
                    val json = StateSerializer.toJsonString(_appState.value)
                    appContext.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(json.toByteArray(Charsets.UTF_8))
                    } ?: error("تعذر فتح ملف التصدير")
                }
            }
            res.onSuccess { notify("تم تصدير النسخة الاحتياطية JSON بنجاح") }
                .onFailure { notify("فشل تصدير JSON: ${it.message}", isError = true) }
        }
    }

    fun importPlainJsonFromUri(uri: Uri) {
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) {
                runCatching {
                    val text = appContext.contentResolver.openInputStream(uri)?.use { inp ->
                        inp.bufferedReader(Charsets.UTF_8).readText()
                    } ?: error("تعذر قراءة الملف")
                    val restored = StateSerializer.fromJsonString(text)
                    val withSession = restored.copy(session = _appState.value.session)
                    repository.saveState(withSession)
                    withSession
                }
            }
            res.onSuccess { restored ->
                _appState.value = restored
                _showBackupModal.value = false
                if (authUid != null && cloudRepo != null) {
                    syncStateToCloudInternal(restored, showSuccessToast = false)
                }
                notify("تم استيراد البيانات واستعادتها بنجاح")
            }.onFailure {
                notify("ملف JSON غير صالح: ${it.message}", isError = true)
            }
        }
    }

    fun exportEncryptedToUri(uri: Uri, emailKey: String) {
        val key = emailKey.ifBlank { _appState.value.session.email.ifBlank { "shop-local-key" } }
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) {
                runCatching {
                    val json = StateSerializer.toJsonString(_appState.value)
                    val encrypted = CryptoBackupManager.encryptJson(json, key)
                    appContext.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(encrypted.toByteArray(Charsets.UTF_8))
                    } ?: error("تعذر حفظ الملف المشفر")
                    repository.saveEncryptedDriveVault(_appState.value, key)
                }
            }
            res.onSuccess {
                val updated = _appState.value.copy(
                    session = _appState.value.session.copy(lastBackupMillis = System.currentTimeMillis())
                )
                _appState.value = updated
                repository.saveState(updated)
                notify("تم حفظ النسخة المشفرة AES-256 (جاهزة لمجلد Drive)")
            }.onFailure {
                notify("فشل التشفير: ${it.message}", isError = true)
            }
        }
    }

    fun importEncryptedFromUri(uri: Uri, emailKey: String) {
        val key = emailKey.ifBlank { _appState.value.session.email.ifBlank { "shop-local-key" } }
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) {
                runCatching {
                    val text = appContext.contentResolver.openInputStream(uri)?.use { inp ->
                        inp.bufferedReader(Charsets.UTF_8).readText()
                    } ?: error("تعذر قراءة الملف المشفر")
                    val plain = CryptoBackupManager.decryptJson(text, key)
                    val restored = StateSerializer.fromJsonString(plain)
                    val withSession = restored.copy(session = _appState.value.session)
                    repository.saveState(withSession)
                    withSession
                }
            }
            res.onSuccess { restored ->
                _appState.value = restored
                _showBackupModal.value = false
                if (authUid != null && cloudRepo != null) {
                    syncStateToCloudInternal(restored, showSuccessToast = false)
                }
                notify("تم فك تشفير النسخة واستعادة البيانات بنجاح")
            }.onFailure {
                notify("فشل فك التشفير (تأكد من البريد/المفتاح الصحيح)", isError = true)
            }
        }
    }

    // --- Vaults, Print Vault (1015) & Closing ---
    fun transferVault(fromCode: String, toCode: String, amount: Double, note: String): Boolean =
        applyMutation("تم التحويل بين الصناديق وترحيل القيد المحاسبي") { state ->
            AccountingEngine.transferBetweenVaults(state, fromCode, toCode, amount, note)
        }

    fun addPrintVaultOpeningBalance(amount: Double, note: String): Boolean =
        applyMutation("تم إثبات الرصيد الافتتاحي لصندوق الطباعة (1015)") { state ->
            AccountingEngine.addPrintVaultOpeningBalance(state, amount, note)
        }

    fun recordPrintOperation(
        printType: String,
        quantity: Int,
        unitPrice: Double,
        vaultCode: String,
        note: String
    ): Boolean {
        if (_isSubmittingOperation.value) return false
        _isSubmittingOperation.value = true
        return try {
            applyMutation("تم تسجيل عملية الطباعة وترحيل الإيراد لصندوق 1015") { state ->
                AccountingEngine.recordPrintOperation(state, printType, quantity, unitPrice, vaultCode, note)
            }
        } finally {
            _isSubmittingOperation.value = false
        }
    }

    fun editPrintOperation(
        opId: String,
        printType: String,
        quantity: Int,
        unitPrice: Double,
        vaultCode: String,
        note: String,
        managerPassword: String?
    ): Boolean = applyMutation("تم تعديل عملية الطباعة وتحديث القيود والأرصدة") { state ->
        AccountingEngine.editPrintOperation(
            state, opId, printType, quantity, unitPrice, vaultCode, note, managerPassword, currentOperatorEmail
        )
    }

    fun deletePrintOperation(opId: String, managerPassword: String?): Boolean =
        applyMutation("تم إلغاء عملية الطباعة وحفظها بالسجل") { state ->
            AccountingEngine.deletePrintOperation(state, opId, managerPassword, currentOperatorEmail)
        }

    fun closeDailyShift(countedByVault: Map<String, Double>, transferToMain: Boolean): Boolean =
        applyMutation(
            successMessage = "تم اعتماد إقفال اليومية وإصدار التقرير بنجاح",
            onSuccess = { newState ->
                _showClosingModal.value = false
                _selectedClosingReport.value = newState.closingReports.firstOrNull()
            }
        ) { state ->
            AccountingEngine.closeDailyShift(state, countedByVault, transferToMain)
        }

    // --- Repairs & Programming ---
    fun createRepairTicket(
        type: RepairType,
        customerName: String,
        customerPhone: String,
        deviceModel: String,
        faultDescription: String,
        accessories: String,
        laborFee: Double,
        lockPattern: String
    ): Boolean {
        if (_isSubmittingOperation.value) return false
        _isSubmittingOperation.value = true
        return try {
            applyMutation("تم إنشاء سند الاستلام بنجاح") { state ->
                AccountingEngine.createRepairTicket(
                    state, type, customerName, customerPhone, deviceModel, faultDescription, accessories, laborFee, lockPattern
                )
            }
        } finally {
            _isSubmittingOperation.value = false
        }
    }

    fun updateTicketStatus(ticketId: String, status: TicketStatus): Boolean =
        applyMutation("تم تحديث حالة السند") { state ->
            AccountingEngine.updateTicketStatus(state, ticketId, status)
        }

    fun addPartToTicket(
        ticketId: String,
        inventoryItemId: String?,
        customPartName: String,
        quantity: Int,
        customCost: Double,
        customSell: Double
    ): Boolean = applyMutation("تم إضافة قطعة الغيار للسند وتحديث المخزون") { state ->
        AccountingEngine.addPartToTicket(
            state, ticketId, inventoryItemId, customPartName, quantity, customCost, customSell
        )
    }

    fun deliverRepairTicket(ticketId: String): Boolean =
        applyMutation("تم تسليم الجهاز وترحيل الإيراد إلى صندوق 1012") { state ->
            AccountingEngine.deliverRepairTicket(state, ticketId)
        }

    fun editRepairTicket(
        ticketId: String,
        type: RepairType,
        customerName: String,
        customerPhone: String,
        deviceModel: String,
        faultDescription: String,
        accessories: String,
        laborFee: Double,
        lockPattern: String,
        status: TicketStatus,
        parts: List<TicketPart>,
        managerPassword: String?
    ): Boolean = applyMutation("تم تعديل سند الاستلام وعكس الأثر القديم وتطبيق الجديد") { state ->
        AccountingEngine.editRepairTicket(
            state, ticketId, type, customerName, customerPhone, deviceModel, faultDescription,
            accessories, laborFee, lockPattern, status, parts, managerPassword, currentOperatorEmail
        )
    }

    fun deleteRepairTicket(ticketId: String, managerPassword: String?): Boolean =
        applyMutation("تم إلغاء السند وحفظه بالسجل دون إعادة استخدام رقمه") { state ->
            AccountingEngine.deleteRepairTicket(state, ticketId, managerPassword, currentOperatorEmail)
        }

    // --- POS & Invoices ---
    fun checkoutPos(
        cartQuantities: Map<String, Int>,
        discount: Double,
        paymentMethod: PaymentMethod,
        customerId: String?,
        newCustomerName: String,
        newCustomerPhone: String,
        onInvoiceCreated: (String) -> Unit = {}
    ): Boolean {
        val now = System.currentTimeMillis()
        if (_isSubmittingOperation.value || (now - lastCheckoutAttemptMs) < 900L) {
            return false
        }
        _isSubmittingOperation.value = true
        lastCheckoutAttemptMs = now
        return try {
            applyMutation(
                successMessage = "تم إصدار الفاتورة وترحيل القيد بنجاح",
                onSuccess = { st -> st.posInvoices.firstOrNull()?.let { onInvoiceCreated(it.id) } }
            ) { state ->
                AccountingEngine.checkoutPos(
                    state, cartQuantities, discount, paymentMethod, customerId, newCustomerName, newCustomerPhone
                )
            }
        } finally {
            _isSubmittingOperation.value = false
        }
    }

    fun returnPosInvoice(invoiceId: String): Boolean =
        applyMutation("تم تسجيل المرتجع وإعادة المخزون وعكس القيد") { state ->
            AccountingEngine.returnPosInvoice(state, invoiceId)
        }

    fun editPosInvoice(
        invoiceId: String,
        newLines: List<InvoiceLine>,
        discount: Double,
        paymentMethod: PaymentMethod,
        customerId: String?,
        newCustomerName: String,
        newCustomerPhone: String,
        managerPassword: String?
    ): Boolean = applyMutation("تم تعديل الفاتورة وتحديث المخزون والصندوق والذمم") { state ->
        AccountingEngine.editPosInvoice(
            state, invoiceId, newLines, discount, paymentMethod, customerId,
            newCustomerName, newCustomerPhone, managerPassword, currentOperatorEmail
        )
    }

    fun deletePosInvoice(invoiceId: String, managerPassword: String?): Boolean =
        applyMutation("تم إلغاء الفاتورة وعكس آثارها وحفظها بالسجل") { state ->
            AccountingEngine.deletePosInvoice(state, invoiceId, managerPassword, currentOperatorEmail)
        }

    // --- Inventory & Purchases ---
    fun addInventoryItem(
        code: String,
        barcode: String,
        name: String,
        category: ItemCategory,
        costPrice: Double,
        sellPrice: Double,
        initialQty: Int,
        paymentMethod: PaymentMethod,
        supplierId: String?,
        vaultCode: String
    ): Boolean = applyMutation("تم إضافة الصنف وتحديث المخزون") { state ->
        AccountingEngine.addInventoryItem(
            state, code, barcode, name, category, costPrice, sellPrice, initialQty, paymentMethod, supplierId, vaultCode
        )
    }

    fun supplyInventory(
        itemId: String,
        addQty: Int,
        unitCost: Double,
        paymentMethod: PaymentMethod,
        supplierId: String?,
        newSupplierName: String,
        vaultCode: String
    ): Boolean {
        if (_isSubmittingOperation.value) return false
        _isSubmittingOperation.value = true
        return try {
            applyMutation("تم توريد الكمية وإصدار فاتورة مشتريات") { state ->
                AccountingEngine.supplyInventory(
                    state, itemId, addQty, unitCost, paymentMethod, supplierId, newSupplierName, vaultCode
                )
            }
        } finally {
            _isSubmittingOperation.value = false
        }
    }

    fun editPurchaseInvoice(
        purchaseId: String,
        newItemId: String?,
        newQuantity: Int,
        newUnitCost: Double,
        newTotalIfLegacy: Double,
        newSummaryIfLegacy: String,
        paymentMethod: PaymentMethod,
        supplierId: String?,
        newSupplierName: String,
        vaultCode: String,
        managerPassword: String?
    ): Boolean = applyMutation("تم تعديل فاتورة المشتريات وتحديث المخزون والذمم") { state ->
        AccountingEngine.editPurchaseInvoice(
            state, purchaseId, newItemId, newQuantity, newUnitCost, newTotalIfLegacy,
            newSummaryIfLegacy, paymentMethod, supplierId, newSupplierName, vaultCode,
            managerPassword, currentOperatorEmail
        )
    }

    fun deletePurchaseInvoice(purchaseId: String, managerPassword: String?): Boolean =
        applyMutation("تم إلغاء فاتورة المشتريات وعكس آثارها وحفظها بالسجل") { state ->
            AccountingEngine.deletePurchaseInvoice(state, purchaseId, managerPassword, currentOperatorEmail)
        }

    // --- Wallets ---
    fun recordWalletOperation(
        walletId: String,
        type: WalletTxType,
        amount: Double,
        commission: Double,
        referencePhone: String
    ): Boolean {
        if (_isSubmittingOperation.value) return false
        _isSubmittingOperation.value = true
        return try {
            applyMutation("تم تنفيذ العملية وترحيل القيد لصندوق 1013") { state ->
                AccountingEngine.recordWalletOperation(state, walletId, type, amount, commission, referencePhone)
            }
        } finally {
            _isSubmittingOperation.value = false
        }
    }

    fun editWalletTransaction(
        txId: String,
        walletId: String,
        type: WalletTxType,
        amount: Double,
        commission: Double,
        referencePhone: String,
        managerPassword: String?
    ): Boolean = applyMutation("تم تعديل عملية المحفظة وتحديث الأرصدة") { state ->
        AccountingEngine.editWalletTransaction(
            state, txId, walletId, type, amount, commission, referencePhone, managerPassword, currentOperatorEmail
        )
    }

    fun deleteWalletTransaction(txId: String, managerPassword: String?): Boolean =
        applyMutation("تم إلغاء عملية المحفظة وعكس أثرها وحفظها بالسجل") { state ->
            AccountingEngine.deleteWalletTransaction(state, txId, managerPassword, currentOperatorEmail)
        }

    // --- Stocktake ---
    fun commitStocktake(actualCounts: Map<String, Int>): Boolean =
        applyMutation("تم اعتماد جلسة الجرد وتسوية المخزون محاسبياً") { state ->
            AccountingEngine.commitStocktake(state, actualCounts)
        }

    // --- Reports, Tools, Expenses, Journal, Assets, Parties ---
    fun renewTool(toolId: String, newExpiryDate: String, fee: Double, vaultCode: String): Boolean =
        applyMutation("تم تجديد اشتراك الأداة وترحيل المصروف (5150)") { state ->
            AccountingEngine.renewToolSubscription(state, toolId, newExpiryDate, fee, vaultCode)
        }

    fun addTool(name: String, type: String, annualFee: Double, expiryDate: String, vaultCode: String): Boolean =
        applyMutation("تم إضافة الأداة والاشتراك الجديد") { state ->
            AccountingEngine.addToolSubscription(state, name, type, annualFee, expiryDate, vaultCode)
        }

    fun addOperatingExpense(category: String, description: String, amount: Double, vaultCode: String): Boolean {
        if (_isSubmittingOperation.value) return false
        _isSubmittingOperation.value = true
        return try {
            applyMutation("تم تسجيل المصروف التشغيلي (5100)") { state ->
                AccountingEngine.addOperatingExpense(state, category, description, amount, vaultCode)
            }
        } finally {
            _isSubmittingOperation.value = false
        }
    }

    fun editOperatingExpense(
        expenseId: String,
        category: String,
        description: String,
        amount: Double,
        vaultCode: String,
        managerPassword: String?
    ): Boolean = applyMutation("تم تعديل المصروف التشغيلي وتحديث الصندوق") { state ->
        AccountingEngine.editOperatingExpense(
            state, expenseId, category, description, amount, vaultCode, managerPassword, currentOperatorEmail
        )
    }

    fun deleteOperatingExpense(expenseId: String, managerPassword: String?): Boolean =
        applyMutation("تم إلغاء المصروف التشغيلي وحفظه بالسجل") { state ->
            AccountingEngine.deleteOperatingExpense(state, expenseId, managerPassword, currentOperatorEmail)
        }

    fun postManualJournal(description: String, reference: String, lines: List<JournalLine>): Boolean =
        applyMutation("تم ترحيل القيد اليومي المتوازن") { state ->
            AccountingEngine.postManualJournalEntry(state, description, reference, lines)
        }

    fun reverseJournal(entryId: String): Boolean =
        applyMutation("تم إنشاء قيد عكسي وإلغاء أثر القيد الأصلي") { state ->
            AccountingEngine.reverseJournalEntry(state, entryId)
        }

    fun addFixedAsset(name: String, cost: Double, monthlyDep: Double, vaultCode: String): Boolean =
        applyMutation("تم إثبات شراء الأصل الثابت (1500)") { state ->
            AccountingEngine.addFixedAsset(state, name, cost, monthlyDep, vaultCode)
        }

    fun postDepreciation(assetId: String? = null): Boolean =
        applyMutation("تم ترحيل قيد الإهلاك الشهري (5200 / 1590)") { state ->
            AccountingEngine.postMonthlyDepreciation(state, assetId)
        }

    fun recordPartyVoucher(partyId: String, amount: Double, vaultCode: String, note: String): Boolean =
        applyMutation("تم ترحيل السند وتحديث رصيد الطرف") { state ->
            AccountingEngine.recordPartyVoucher(state, partyId, amount, vaultCode, note)
        }

    fun editPartyVoucher(
        voucherId: String,
        amount: Double,
        vaultCode: String,
        note: String,
        managerPassword: String?
    ): Boolean = applyMutation("تم تعديل السند المالي وتحديث رصيد الطرف والصندوق") { state ->
        AccountingEngine.editPartyVoucher(state, voucherId, amount, vaultCode, note, managerPassword, currentOperatorEmail)
    }

    fun deletePartyVoucher(voucherId: String, managerPassword: String?): Boolean =
        applyMutation("تم إلغاء السند المالي وحفظه بالسجل") { state ->
            AccountingEngine.deletePartyVoucher(state, voucherId, managerPassword, currentOperatorEmail)
        }

    fun addParty(name: String, phone: String, type: PartyType): Boolean =
        applyMutation("تم إضافة الطرف بنجاح") { state ->
            AccountingEngine.addParty(state, name, phone, type)
        }
}
