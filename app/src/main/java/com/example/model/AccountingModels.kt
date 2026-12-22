package com.example.model

enum class AccountCategory {
    ASSET,
    CONTRA_ASSET,
    LIABILITY,
    EQUITY,
    REVENUE,
    EXPENSE
}

data class Account(
    val code: String,
    val name: String,
    val description: String,
    val category: AccountCategory
) {
    val isDebitNormal: Boolean
        get() = category == AccountCategory.ASSET || category == AccountCategory.EXPENSE
}

object ChartOfAccounts {
    const val MAIN_TREASURY = "1010"
    const val VAULT_ACCESSORIES = "1011"
    const val VAULT_REPAIR = "1012"
    const val VAULT_WALLETS = "1013"
    const val VAULT_EXPENSES = "1014"
    const val VAULT_PRINT = "1015"
    const val DIGITAL_WALLETS = "1020"
    const val CUSTOMERS_AR = "1100"
    const val INVENTORY = "1200"
    const val FIXED_ASSETS = "1500"
    const val ACCUM_DEPRECIATION = "1590"
    const val SUPPLIERS_AP = "2010"
    const val CAPITAL = "3010"
    const val REV_REPAIR = "4010"
    const val REV_PROGRAMMING = "4015"
    const val REV_ACCESSORIES = "4020"
    const val REV_WALLET_COMM = "4025"
    const val REV_PRINTING = "4030"
    const val REV_SURPLUS = "4090"
    const val COGS = "5010"
    const val EXP_OPERATING = "5100"
    const val EXP_TOOLS = "5150"
    const val EXP_DEPRECIATION = "5200"
    const val EXP_SHORTAGE = "5300"

    val all: List<Account> = listOf(
        Account(MAIN_TREASURY, "الخزينة الرئيسية", "الخزينة المركزية لترحيل الإقفال والسيولة العامة", AccountCategory.ASSET),
        Account(VAULT_ACCESSORIES, "صندوق الإكسسوارات والمبيعات", "مبيعات الكاشير والإكسسوارات اليومية", AccountCategory.ASSET),
        Account(VAULT_REPAIR, "صندوق الصيانة والبرمجة", "متحصلات سندات الصيانة والسوفتوير", AccountCategory.ASSET),
        Account(VAULT_WALLETS, "صندوق الرصيد والمحافظ", "مبيعات كروت الشحن وعمولات المحافظ", AccountCategory.ASSET),
        Account(VAULT_EXPENSES, "صندوق المصروفات (العهدة)", "عهدة المصاريف التشغيلية والنثرية اليومية", AccountCategory.ASSET),
        Account(VAULT_PRINT, "صندوق الطباعة", "متحصلات ومصروفات خدمات الطباعة والتصوير والتغليف", AccountCategory.ASSET),
        Account(DIGITAL_WALLETS, "المحافظ الإلكترونية والبنك", "أرصدة جوالي وكليك وزين كاش والكريمي", AccountCategory.ASSET),
        Account(CUSTOMERS_AR, "ذمم العملاء", "المستحقات الآجلة على العملاء", AccountCategory.ASSET),
        Account(INVENTORY, "مخزون قطع الغيار", "قيمة قطع الغيار والإكسسوارات بالتكلفة", AccountCategory.ASSET),
        Account(FIXED_ASSETS, "الأصول الثابتة", "المعدات والأجهزة والتجهيزات الفنية", AccountCategory.ASSET),
        Account(ACCUM_DEPRECIATION, "مجمع الإهلاك", "مجمع إهلاك الأصول الثابتة", AccountCategory.CONTRA_ASSET),
        Account(SUPPLIERS_AP, "ذمم الموردين", "المبالغ المستحقة للموردين بالآجل", AccountCategory.LIABILITY),
        Account(CAPITAL, "رأس المال", "رأس مال المنشأة المستثمر", AccountCategory.EQUITY),
        Account(REV_REPAIR, "إيرادات الصيانة", "أجور وإيرادات صيانة الهاردوير", AccountCategory.REVENUE),
        Account(REV_PROGRAMMING, "إيرادات البرمجة والسوفتوير", "خدمات البرمجة وفك الشفرات والسوفتوير", AccountCategory.REVENUE),
        Account(REV_ACCESSORIES, "مبيعات الإكسسوارات والقطع", "إيرادات مبيعات الكاشير وقطع الغيار", AccountCategory.REVENUE),
        Account(REV_WALLET_COMM, "عمولات الرصيد والمحافظ", "العمولات الصافية لخدمات الشحن والتحويل", AccountCategory.REVENUE),
        Account(REV_PRINTING, "إيرادات الطباعة والتصوير", "إيرادات الطباعة والنسخ والتغليف والمستندات", AccountCategory.REVENUE),
        Account(REV_SURPLUS, "زيادة وفائض الجرد والصناديق", "فروقات الجرد والإقفال الإيجابية", AccountCategory.REVENUE),
        Account(COGS, "تكلفة البضاعة وقطع الغيار", "تكلفة الأصناف والقطع المباعة والمستهلكة", AccountCategory.EXPENSE),
        Account(EXP_OPERATING, "مصاريف تشغيلية", "الإيجار والكهرباء والرواتب والمستلزمات", AccountCategory.EXPENSE),
        Account(EXP_TOOLS, "اشتراكات وأدوات", "أدوات الصيانة السحابية وبوكسات البرمجة", AccountCategory.EXPENSE),
        Account(EXP_DEPRECIATION, "مصروف الإهلاك", "الإهلاك الدوري للأصول الثابتة", AccountCategory.EXPENSE),
        Account(EXP_SHORTAGE, "عجز الصناديق وتلف المخزون", "فروقات الجرد والإقفال السلبية", AccountCategory.EXPENSE)
    )

    val vaultCodes = listOf(VAULT_ACCESSORIES, VAULT_REPAIR, VAULT_WALLETS, VAULT_EXPENSES, VAULT_PRINT)
    val cashAndVaultCodes = listOf(MAIN_TREASURY, VAULT_ACCESSORIES, VAULT_REPAIR, VAULT_WALLETS, VAULT_EXPENSES, VAULT_PRINT, DIGITAL_WALLETS)

    fun find(code: String): Account =
        all.firstOrNull { it.code == code }
            ?: Account(code, "حساب $code", "", AccountCategory.ASSET)
}

data class JournalLine(
    val accountCode: String,
    val debit: Double,
    val credit: Double,
    val memo: String = ""
)

data class JournalEntry(
    val id: String,              // JV-00001
    val timestampMillis: Long,
    val description: String,
    val reference: String,       // REC-..., INV-..., CLS-...
    val lines: List<JournalLine>,
    val isManual: Boolean = false,
    val isReversed: Boolean = false,
    val reversedById: String? = null
) {
    val totalDebit: Double get() = lines.sumOf { it.debit }
    val totalCredit: Double get() = lines.sumOf { it.credit }
}

enum class RepairType(val label: String, val revenueAccountCode: String) {
    MAINTENANCE_4010("صيانة (4010)", ChartOfAccounts.REV_REPAIR),
    PROGRAMMING_4015("برمجة (4015)", ChartOfAccounts.REV_PROGRAMMING)
}

enum class TicketStatus(val label: String) {
    IN_PROGRESS("قيد العمل"),
    READY("جاهز للتسليم"),
    DELIVERED("تم التسليم"),
    CANCELLED("ملغي")
}

data class TicketPart(
    val itemId: String?,
    val name: String,
    val quantity: Int,
    val costPrice: Double,
    val sellPrice: Double
)

data class RepairTicket(
    val id: String,              // REC-2026-0001
    val type: RepairType,
    val deviceModel: String,
    val customerName: String,
    val customerPhone: String,
    val faultDescription: String,
    val lockPattern: String,     // e.g. "1-2-5-8-9"
    val accessories: String,
    val laborFee: Double,
    val parts: List<TicketPart>,
    val status: TicketStatus,
    val createdAtMillis: Long,
    val deliveredAtMillis: Long? = null
) {
    val partsTotal: Double get() = parts.sumOf { it.sellPrice * it.quantity }
    val totalAmount: Double get() = laborFee + partsTotal
}

enum class ItemCategory(val label: String) {
    SPARE_PARTS("قطع غيار"),
    ACCESSORIES("إكسسوارات")
}

data class InventoryItem(
    val id: String,
    val code: String,
    val barcode: String,
    val name: String,
    val category: ItemCategory,
    val costPrice: Double,
    val sellPrice: Double,
    val quantity: Int,
    val minAlertQty: Int = 3
) {
    val unitProfit: Double get() = sellPrice - costPrice
    val isLowStock: Boolean get() = quantity <= minAlertQty
}

enum class PaymentMethod(val label: String) {
    CASH("نقداً"),
    CREDIT("آجل")
}

enum class InvoiceStatus(val label: String) {
    COMPLETED("مكتملة"),
    RETURNED("مرتجع"),
    CANCELLED("ملغاة")
}

data class InvoiceLine(
    val itemId: String,
    val itemName: String,
    val quantity: Int,
    val unitPrice: Double,
    val unitCost: Double
) {
    val lineTotal: Double get() = quantity * unitPrice
    val lineCost: Double get() = quantity * unitCost
}

data class PosInvoice(
    val id: String,              // INV-10021
    val customerId: String?,
    val customerName: String,
    val lines: List<InvoiceLine>,
    val discount: Double,
    val paymentMethod: PaymentMethod,
    val status: InvoiceStatus,
    val createdAtMillis: Long,
    val journalEntryId: String
) {
    val subtotal: Double get() = lines.sumOf { it.lineTotal }
    val netTotal: Double get() = (subtotal - discount).coerceAtLeast(0.0)
    val totalCost: Double get() = lines.sumOf { it.lineCost }
}

data class PurchaseInvoice(
    val id: String,              // PUR-4012
    val supplierId: String?,
    val supplierName: String,
    val itemsSummary: String,
    val totalAmount: Double,
    val paymentMethod: PaymentMethod,
    val vaultCode: String,
    val createdAtMillis: Long,
    val itemId: String? = null,
    val quantity: Int = 0,
    val unitCost: Double = 0.0,
    val journalEntryId: String = "",
    val status: InvoiceStatus = InvoiceStatus.COMPLETED
)

data class WalletAccount(
    val id: String,
    val name: String,
    val providerNote: String,
    val balance: Double,
    val operationsCount: Int
)

enum class WalletTxType(val label: String) {
    CHARGE_SALE("بيع رصيد / كرت شحن"),
    WALLET_TRANSFER("تحويل / إرسال محفظة"),
    WALLET_WITHDRAW("سحب نقدي من محفظة")
}

data class WalletTransaction(
    val id: String,
    val walletId: String,
    val walletName: String,
    val type: WalletTxType,
    val amount: Double,
    val commission: Double,
    val referencePhone: String,
    val createdAtMillis: Long,
    val journalEntryId: String = "",
    val isCancelled: Boolean = false
)

data class ToolSubscription(
    val id: String,
    val name: String,
    val type: String,
    val annualFee: Double,
    val expiryDateText: String,
    val isActive: Boolean = true
)

data class OperatingExpense(
    val id: String,
    val category: String,
    val description: String,
    val amount: Double,
    val vaultCode: String,
    val createdAtMillis: Long,
    val journalEntryId: String = "",
    val isCancelled: Boolean = false
)

data class PrintOperation(
    val id: String,              // PRT-1001
    val printType: String,
    val quantity: Int,
    val unitPrice: Double,
    val vaultCode: String = ChartOfAccounts.VAULT_PRINT,
    val note: String = "",
    val createdAtMillis: Long,
    val journalEntryId: String = "",
    val isCancelled: Boolean = false
) {
    val totalAmount: Double get() = quantity * unitPrice
}

data class FixedAsset(
    val id: String,
    val name: String,
    val purchaseCost: Double,
    val accumulatedDepreciation: Double,
    val monthlyDepreciation: Double,
    val purchasedAtText: String
) {
    val bookValue: Double get() = (purchaseCost - accumulatedDepreciation).coerceAtLeast(0.0)
}

enum class PartyType(val label: String) {
    CUSTOMER("عميل"),
    SUPPLIER("مورد")
}

data class Party(
    val id: String,
    val name: String,
    val phone: String,
    val type: PartyType,
    val balance: Double // Customer: positive = owes us; Supplier: positive = we owe them
)

enum class VoucherType(val label: String) {
    RECEIPT("سند قبض"),
    PAYMENT("سند صرف")
}

data class PartyVoucher(
    val id: String,
    val partyId: String,
    val partyName: String,
    val type: VoucherType,
    val amount: Double,
    val vaultCode: String,
    val note: String,
    val createdAtMillis: Long,
    val journalEntryId: String = "",
    val isCancelled: Boolean = false
)

data class ClosingVaultLine(
    val accountCode: String,
    val accountName: String,
    val expectedAmount: Double,
    val countedAmount: Double
) {
    val difference: Double get() = countedAmount - expectedAmount
    val isMatched: Boolean get() = kotlin.math.abs(difference) < 0.01
}

data class ClosingReport(
    val id: String,              // CLS-20261211-01
    val createdAtMillis: Long,
    val operatorEmail: String,
    val vaultLines: List<ClosingVaultLine>,
    val transferredToMainTreasury: Boolean,
    val repairAndProgRevenue: Double,
    val accessoriesSales: Double,
    val walletCommissions: Double,
    val operatingExpenses: Double,
    val toolsExpenses: Double,
    val totalCounted: Double,
    val netProfit: Double,
    val printRevenue: Double = 0.0
)

enum class AuditAction(val label: String) {
    EDIT("تعديل"),
    DELETE("حذف / إلغاء")
}

data class AuditLogEntry(
    val id: String,
    val timestampMillis: Long,
    val userEmail: String,
    val entityType: String,
    val entityId: String,
    val action: AuditAction,
    val beforeSummary: String,
    val afterSummary: String,
    val isClosedDayAdjustment: Boolean = false
)

data class ShopSettings(
    val shopName: String = "الأصيل فون",
    val logoUri: String = "",
    val phone: String = "",
    val address: String = "",
    val invoiceFooter: String = "شكراً لتعاملكم معنا — الضمان حسب الشروط المعتمدة",
    val whatsappTemplate: String = "مرحباً {customer}،\nإشعار من *{shop}* بخصوص جهازكم:\nرقم السند: {id}\nالجهاز: {device}\nالحالة: {status}\nالإجمالي: {total}\nشكراً لتعاملكم معنا.",
    val managerPassword: String = "1234"
)

enum class AuthMode {
    NONE,
    LOCAL,
    DRIVE_ENCRYPTED
}

data class AuthSession(
    val mode: AuthMode = AuthMode.NONE,
    val email: String = "",
    val lastBackupMillis: Long? = null
)

data class AppState(
    val session: AuthSession = AuthSession(),
    val shopSettings: ShopSettings = ShopSettings(),
    val journalEntries: List<JournalEntry> = emptyList(),
    val repairTickets: List<RepairTicket> = emptyList(),
    val inventoryItems: List<InventoryItem> = emptyList(),
    val posInvoices: List<PosInvoice> = emptyList(),
    val purchaseInvoices: List<PurchaseInvoice> = emptyList(),
    val wallets: List<WalletAccount> = emptyList(),
    val walletTransactions: List<WalletTransaction> = emptyList(),
    val tools: List<ToolSubscription> = emptyList(),
    val operatingExpenses: List<OperatingExpense> = emptyList(),
    val printOperations: List<PrintOperation> = emptyList(),
    val fixedAssets: List<FixedAsset> = emptyList(),
    val parties: List<Party> = emptyList(),
    val partyVouchers: List<PartyVoucher> = emptyList(),
    val closingReports: List<ClosingReport> = emptyList(),
    val auditLogs: List<AuditLogEntry> = emptyList(),
    val nextJournalSeq: Int = 3,
    val nextTicketSeq: Int = 3,
    val nextInvoiceSeq: Int = 10022,
    val nextPurchaseSeq: Int = 4013,
    val nextClosingSeq: Int = 1,
    val nextPrintSeq: Int = 1001,
    val nextAuditSeq: Int = 1
)
