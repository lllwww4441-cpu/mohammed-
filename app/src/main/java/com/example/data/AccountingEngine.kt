package com.example.data

import com.example.model.AccountCategory
import com.example.model.AppState
import com.example.model.AuditAction
import com.example.model.AuditLogEntry
import com.example.model.ChartOfAccounts
import com.example.model.ClosingReport
import com.example.model.ClosingVaultLine
import com.example.model.FixedAsset
import com.example.model.InventoryItem
import com.example.model.InvoiceLine
import com.example.model.InvoiceStatus
import com.example.model.ItemCategory
import com.example.model.JournalEntry
import com.example.model.JournalLine
import com.example.model.OperatingExpense
import com.example.model.Party
import com.example.model.PartyType
import com.example.model.PartyVoucher
import com.example.model.PaymentMethod
import com.example.model.PosInvoice
import com.example.model.PrintOperation
import com.example.model.PurchaseInvoice
import com.example.model.RepairTicket
import com.example.model.RepairType
import com.example.model.ShopSettings
import com.example.model.TicketPart
import com.example.model.TicketStatus
import com.example.model.ToolSubscription
import com.example.model.VoucherType
import com.example.model.WalletTransaction
import com.example.model.WalletTxType
import com.example.util.Formatters
import kotlin.math.abs

data class TrialBalanceRow(
    val accountCode: String,
    val accountName: String,
    val category: AccountCategory,
    val totalDebit: Double,
    val totalCredit: Double,
    val netBalance: Double // Positive means normal balance side; negative means abnormal
)

data class VaultSummary(
    val code: String,
    val name: String,
    val description: String,
    val balance: Double,
    val totalInDebit: Double,
    val totalOutCredit: Double
)

data class BalanceSheetSummary(
    val currentAssets: List<TrialBalanceRow>,
    val totalCurrentAssets: Double,
    val fixedAssetsGross: Double,
    val accumDepreciation: Double,
    val netFixedAssets: Double,
    val totalAssets: Double,
    val liabilities: List<TrialBalanceRow>,
    val totalLiabilities: Double,
    val capital: Double,
    val netProfit: Double,
    val totalLiabilitiesAndEquity: Double,
    val isBalanced: Boolean
)

data class DashboardKpis(
    val totalLiquidity: Double,       // Vaults (1010..1015) + Wallets (1020)
    val repairRevenue: Double,        // 4010
    val programmingRevenue: Double,   // 4015
    val accessoriesSales: Double,     // 4020
    val walletCommissions: Double,    // 4025
    val printRevenue: Double,         // 4030
    val operatingExpenses: Double,    // 5100
    val toolsExpenses: Double,        // 5150
    val netProfit: Double,
    val activeTicketsCount: Int,
    val totalTicketsCount: Int
)

object AccountingEngine {

    fun isRecordInClosedDay(state: AppState, createdAtMillis: Long): Boolean {
        val lastClosing = state.closingReports.maxOfOrNull { it.createdAtMillis } ?: return false
        return createdAtMillis <= lastClosing
    }

    private fun verifyClosedDayAccess(
        state: AppState,
        createdAtMillis: Long,
        managerPasswordAttempt: String?
    ): Result<Boolean> {
        val isClosed = isRecordInClosedDay(state, createdAtMillis)
        if (!isClosed) return Result.success(false)
        val expected = state.shopSettings.managerPassword.ifBlank { "1234" }
        if (managerPasswordAttempt.isNullOrBlank() || managerPasswordAttempt != expected) {
            return Result.failure(
                IllegalArgumentException("هذا السند ضمن يومية مقفلة — يرجى إدخال كلمة سر المدير الصحيحة لتسجيل قيد تسوية")
            )
        }
        return Result.success(true)
    }

    private fun appendAuditLog(
        state: AppState,
        entityType: String,
        entityId: String,
        action: AuditAction,
        beforeSummary: String,
        afterSummary: String,
        isClosedDay: Boolean,
        operatorEmail: String? = null
    ): AppState {
        val actor = operatorEmail?.takeIf { it.isNotBlank() }
            ?: state.session.email.takeIf { it.isNotBlank() }
            ?: "المستخدم المحلي"
        val log = AuditLogEntry(
            id = "AUD-${state.nextAuditSeq.toString().padStart(5, '0')}",
            timestampMillis = System.currentTimeMillis(),
            userEmail = actor,
            entityType = entityType,
            entityId = entityId,
            action = action,
            beforeSummary = beforeSummary,
            afterSummary = afterSummary,
            isClosedDayAdjustment = isClosedDay
        )
        return state.copy(
            auditLogs = listOf(log) + state.auditLogs,
            nextAuditSeq = state.nextAuditSeq + 1
        )
    }

    fun computeTrialBalance(entries: List<JournalEntry>): List<TrialBalanceRow> {
        val debitMap = mutableMapOf<String, Double>()
        val creditMap = mutableMapOf<String, Double>()
        for (entry in entries) {
            for (line in entry.lines) {
                debitMap[line.accountCode] = (debitMap[line.accountCode] ?: 0.0) + line.debit
                creditMap[line.accountCode] = (creditMap[line.accountCode] ?: 0.0) + line.credit
            }
        }
        return ChartOfAccounts.all.map { acc ->
            val dr = debitMap[acc.code] ?: 0.0
            val cr = creditMap[acc.code] ?: 0.0
            val net = if (acc.isDebitNormal) dr - cr else cr - dr
            TrialBalanceRow(
                accountCode = acc.code,
                accountName = acc.name,
                category = acc.category,
                totalDebit = dr,
                totalCredit = cr,
                netBalance = net
            )
        }
    }

    fun getAccountBalance(entries: List<JournalEntry>, code: String): Double {
        val acc = ChartOfAccounts.find(code)
        var dr = 0.0
        var cr = 0.0
        for (entry in entries) {
            for (line in entry.lines) {
                if (line.accountCode == code) {
                    dr += line.debit
                    cr += line.credit
                }
            }
        }
        return if (acc.isDebitNormal) dr - cr else cr - dr
    }

    fun getVaultSummary(entries: List<JournalEntry>, code: String): VaultSummary {
        val acc = ChartOfAccounts.find(code)
        var dr = 0.0
        var cr = 0.0
        for (entry in entries) {
            for (line in entry.lines) {
                if (line.accountCode == code) {
                    dr += line.debit
                    cr += line.credit
                }
            }
        }
        return VaultSummary(
            code = code,
            name = acc.name,
            description = acc.description,
            balance = dr - cr,
            totalInDebit = dr,
            totalOutCredit = cr
        )
    }

    fun computeKpis(state: AppState): DashboardKpis {
        val tb = computeTrialBalance(state.journalEntries).associateBy { it.accountCode }
        val totalLiquidity = ChartOfAccounts.cashAndVaultCodes.sumOf { tb[it]?.netBalance ?: 0.0 }
        val repairRev = tb[ChartOfAccounts.REV_REPAIR]?.netBalance ?: 0.0
        val progRev = tb[ChartOfAccounts.REV_PROGRAMMING]?.netBalance ?: 0.0
        val accSales = tb[ChartOfAccounts.REV_ACCESSORIES]?.netBalance ?: 0.0
        val walletComm = tb[ChartOfAccounts.REV_WALLET_COMM]?.netBalance ?: 0.0
        val printRev = tb[ChartOfAccounts.REV_PRINTING]?.netBalance ?: 0.0
        val opExp = tb[ChartOfAccounts.EXP_OPERATING]?.netBalance ?: 0.0
        val toolsExp = tb[ChartOfAccounts.EXP_TOOLS]?.netBalance ?: 0.0

        val totalRevenues = tb.values
            .filter { it.category == AccountCategory.REVENUE }
            .sumOf { it.netBalance }
        val totalExpenses = tb.values
            .filter { it.category == AccountCategory.EXPENSE }
            .sumOf { it.netBalance }
        val netProfit = totalRevenues - totalExpenses

        val activeCount = state.repairTickets.count {
            it.status == TicketStatus.IN_PROGRESS || it.status == TicketStatus.READY
        }
        val totalCount = state.repairTickets.count { it.status != TicketStatus.CANCELLED }
        return DashboardKpis(
            totalLiquidity = totalLiquidity,
            repairRevenue = repairRev,
            programmingRevenue = progRev,
            accessoriesSales = accSales,
            walletCommissions = walletComm,
            printRevenue = printRev,
            operatingExpenses = opExp,
            toolsExpenses = toolsExp,
            netProfit = netProfit,
            activeTicketsCount = activeCount,
            totalTicketsCount = totalCount
        )
    }

    fun computeBalanceSheet(state: AppState): BalanceSheetSummary {
        val tb = computeTrialBalance(state.journalEntries)
        val tbMap = tb.associateBy { it.accountCode }
        val currentAssets = tb.filter {
            it.category == AccountCategory.ASSET &&
                it.accountCode != ChartOfAccounts.FIXED_ASSETS
        }
        val totalCurrentAssets = currentAssets.sumOf { it.netBalance }
        val fixedGross = tbMap[ChartOfAccounts.FIXED_ASSETS]?.netBalance ?: 0.0
        val accumDep = tbMap[ChartOfAccounts.ACCUM_DEPRECIATION]?.netBalance ?: 0.0
        val netFixed = fixedGross - accumDep
        val totalAssets = totalCurrentAssets + netFixed

        val liabilities = tb.filter { it.category == AccountCategory.LIABILITY }
        val totalLiabilities = liabilities.sumOf { it.netBalance }
        val capital = tbMap[ChartOfAccounts.CAPITAL]?.netBalance ?: 0.0
        val netProfit = computeKpis(state).netProfit
        val totalLE = totalLiabilities + capital + netProfit

        return BalanceSheetSummary(
            currentAssets = currentAssets,
            totalCurrentAssets = totalCurrentAssets,
            fixedAssetsGross = fixedGross,
            accumDepreciation = accumDep,
            netFixedAssets = netFixed,
            totalAssets = totalAssets,
            liabilities = liabilities,
            totalLiabilities = totalLiabilities,
            capital = capital,
            netProfit = netProfit,
            totalLiabilitiesAndEquity = totalLE,
            isBalanced = abs(totalAssets - totalLE) < 0.01
        )
    }

    fun updateShopSettings(state: AppState, settings: ShopSettings): Result<AppState> {
        if (settings.shopName.isBlank()) {
            return Result.failure(IllegalArgumentException("يرجى إدخال اسم المحل"))
        }
        if (settings.managerPassword.isBlank()) {
            return Result.failure(IllegalArgumentException("يرجى تحديد كلمة سر المدير"))
        }
        return Result.success(
            state.copy(
                shopSettings = settings.copy(
                    shopName = settings.shopName.trim(),
                    phone = settings.phone.trim(),
                    address = settings.address.trim(),
                    invoiceFooter = settings.invoiceFooter.trim(),
                    whatsappTemplate = settings.whatsappTemplate.trim(),
                    managerPassword = settings.managerPassword.trim()
                )
            )
        )
    }

    private fun postEntry(
        state: AppState,
        description: String,
        reference: String,
        lines: List<JournalLine>,
        isManual: Boolean = false
    ): Result<AppState> {
        val cleanLines = lines.filter { it.debit > 0.001 || it.credit > 0.001 }
        if (cleanLines.isEmpty()) {
            return Result.failure(IllegalArgumentException("القيد المحاسبي لا يحتوي على أي بنود مالية صالحة"))
        }
        if (cleanLines.any { it.debit < 0 || it.credit < 0 || (it.debit > 0 && it.credit > 0) }) {
            return Result.failure(IllegalArgumentException("بند القيد يجب أن يكون مديناً أو دائناً بقيمة موجبة"))
        }
        val totalDr = cleanLines.sumOf { it.debit }
        val totalCr = cleanLines.sumOf { it.credit }
        if (abs(totalDr - totalCr) > 0.01) {
            return Result.failure(
                IllegalArgumentException(
                    "القيد غير متوازن: المدين (${Formatters.number(totalDr)}) لا يساوي الدائن (${Formatters.number(totalCr)})"
                )
            )
        }
        val entry = JournalEntry(
            id = Formatters.journalId(state.nextJournalSeq),
            timestampMillis = System.currentTimeMillis(),
            description = description,
            reference = reference,
            lines = cleanLines,
            isManual = isManual
        )
        return Result.success(
            state.copy(
                journalEntries = listOf(entry) + state.journalEntries,
                nextJournalSeq = state.nextJournalSeq + 1
            )
        )
    }

    private fun reverseEntriesByReferenceOrId(
        state: AppState,
        reference: String,
        primaryJournalId: String = "",
        reasonPrefix: String
    ): Pair<AppState, Int> {
        var working = state
        var reversedCount = 0
        val targetIds = state.journalEntries.filter {
            !it.isReversed && (
                (reference.isNotBlank() && it.reference == reference) ||
                    (primaryJournalId.isNotBlank() && it.id == primaryJournalId)
                )
        }.map { it.id }

        for (entryId in targetIds) {
            val original = working.journalEntries.firstOrNull { it.id == entryId } ?: continue
            if (original.isReversed) continue
            val reversalId = Formatters.journalId(working.nextJournalSeq)
            val reversedLines = original.lines.map {
                JournalLine(
                    accountCode = it.accountCode,
                    debit = it.credit,
                    credit = it.debit,
                    memo = "$reasonPrefix: ${it.memo}"
                )
            }
            val reversalEntry = JournalEntry(
                id = reversalId,
                timestampMillis = System.currentTimeMillis(),
                description = "$reasonPrefix (${original.id}): ${original.description}",
                reference = "REV-${original.id}",
                lines = reversedLines,
                isManual = false
            )
            val updatedEntries = working.journalEntries.map {
                if (it.id == original.id) it.copy(isReversed = true, reversedById = reversalId) else it
            }
            working = working.copy(
                journalEntries = listOf(reversalEntry) + updatedEntries,
                nextJournalSeq = working.nextJournalSeq + 1
            )
            reversedCount++
        }
        return working to reversedCount
    }

    fun postManualJournalEntry(
        state: AppState,
        description: String,
        reference: String,
        lines: List<JournalLine>
    ): Result<AppState> {
        if (description.isBlank()) {
            return Result.failure(IllegalArgumentException("يرجى إدخال بيان ووصف القيد"))
        }
        return postEntry(
            state = state,
            description = description.trim(),
            reference = reference.ifBlank { "MANUAL" },
            lines = lines,
            isManual = true
        )
    }

    fun reverseJournalEntry(state: AppState, entryId: String): Result<AppState> {
        val original = state.journalEntries.firstOrNull { it.id == entryId }
            ?: return Result.failure(IllegalArgumentException("القيد غير موجود"))
        if (original.isReversed) {
            return Result.failure(IllegalArgumentException("تم عكس هذا القيد مسبقاً"))
        }
        val (afterReverse, _) = reverseEntriesByReferenceOrId(
            state = state,
            reference = "",
            primaryJournalId = original.id,
            reasonPrefix = "قيد عكسي"
        )
        return Result.success(afterReverse)
    }

    // ==================== 1. Repair & Programming Tickets ====================

    fun createRepairTicket(
        state: AppState,
        type: RepairType,
        customerName: String,
        customerPhone: String,
        deviceModel: String,
        faultDescription: String,
        accessories: String,
        laborFee: Double,
        lockPattern: String
    ): Result<AppState> {
        if (customerName.isBlank() || deviceModel.isBlank() || faultDescription.isBlank()) {
            return Result.failure(IllegalArgumentException("يرجى تعبئة اسم العميل وموديل الجهاز ووصف العطل"))
        }
        if (laborFee < 0) {
            return Result.failure(IllegalArgumentException("الأجرة يجب أن تكون صفراً أو أكثر"))
        }
        val ticket = RepairTicket(
            id = Formatters.ticketId(state.nextTicketSeq),
            type = type,
            deviceModel = deviceModel.trim(),
            customerName = customerName.trim(),
            customerPhone = customerPhone.trim(),
            faultDescription = faultDescription.trim(),
            lockPattern = lockPattern.trim(),
            accessories = accessories.trim().ifBlank { "بدون ملحقات" },
            laborFee = laborFee,
            parts = emptyList(),
            status = TicketStatus.IN_PROGRESS,
            createdAtMillis = System.currentTimeMillis()
        )
        return Result.success(
            state.copy(
                repairTickets = listOf(ticket) + state.repairTickets,
                nextTicketSeq = state.nextTicketSeq + 1
            )
        )
    }

    fun updateTicketStatus(state: AppState, ticketId: String, newStatus: TicketStatus): Result<AppState> {
        val ticket = state.repairTickets.firstOrNull { it.id == ticketId }
            ?: return Result.failure(IllegalArgumentException("السند غير موجود"))
        if (ticket.status == TicketStatus.CANCELLED) {
            return Result.failure(IllegalArgumentException("السند ملغي ولا يمكن تغيير حالته"))
        }
        if (ticket.status == TicketStatus.DELIVERED) {
            return Result.failure(IllegalArgumentException("تم تسليم السند وترحيله مسبقاً، استخدم زر تعديل لتغيير الحالة"))
        }
        if (newStatus == TicketStatus.DELIVERED) {
            return deliverRepairTicket(state, ticketId)
        }
        if (newStatus == TicketStatus.CANCELLED) {
            return deleteRepairTicket(state, ticketId, null, null)
        }
        val updated = state.repairTickets.map {
            if (it.id == ticketId) it.copy(status = newStatus) else it
        }
        return Result.success(state.copy(repairTickets = updated))
    }

    fun addPartToTicket(
        state: AppState,
        ticketId: String,
        inventoryItemId: String?,
        customPartName: String,
        quantity: Int,
        customCost: Double,
        customSell: Double
    ): Result<AppState> {
        val ticket = state.repairTickets.firstOrNull { it.id == ticketId }
            ?: return Result.failure(IllegalArgumentException("السند غير موجود"))
        if (ticket.status == TicketStatus.DELIVERED || ticket.status == TicketStatus.CANCELLED) {
            return Result.failure(IllegalArgumentException("لا يمكن إضافة قطع لسند مسلم أو ملغي، استخدم خيار التعديل"))
        }
        if (quantity <= 0) {
            return Result.failure(IllegalArgumentException("الكمية يجب أن تكون أكبر من صفر"))
        }

        var nextState = state
        val part: TicketPart

        if (inventoryItemId != null) {
            val invItem = state.inventoryItems.firstOrNull { it.id == inventoryItemId }
                ?: return Result.failure(IllegalArgumentException("الصنف غير موجود بالمخزون"))
            if (invItem.quantity < quantity) {
                return Result.failure(IllegalArgumentException("الكمية المتاحة من (${invItem.name}) هي ${invItem.quantity} فقط"))
            }
            val updatedInventory = state.inventoryItems.map {
                if (it.id == invItem.id) it.copy(quantity = it.quantity - quantity) else it
            }
            nextState = nextState.copy(inventoryItems = updatedInventory)
            val totalCost = invItem.costPrice * quantity
            if (totalCost > 0) {
                nextState = postEntry(
                    state = nextState,
                    description = "صرف قطعة غيار (${invItem.name} × $quantity) لسند ${ticket.id}",
                    reference = ticket.id,
                    lines = listOf(
                        JournalLine(ChartOfAccounts.COGS, totalCost, 0.0, "تكلفة قطعة غيار مستخدمة"),
                        JournalLine(ChartOfAccounts.INVENTORY, 0.0, totalCost, "صرف من مخزون قطع الغيار")
                    )
                ).getOrElse { return Result.failure(it) }
            }
            part = TicketPart(
                itemId = invItem.id,
                name = invItem.name,
                quantity = quantity,
                costPrice = invItem.costPrice,
                sellPrice = invItem.sellPrice
            )
        } else {
            if (customPartName.isBlank() || customSell <= 0) {
                return Result.failure(IllegalArgumentException("يرجى إدخال اسم القطعة وسعر البيع"))
            }
            part = TicketPart(
                itemId = null,
                name = customPartName.trim(),
                quantity = quantity,
                costPrice = customCost.coerceAtLeast(0.0),
                sellPrice = customSell
            )
        }

        val updatedTickets = nextState.repairTickets.map {
            if (it.id == ticketId) it.copy(parts = it.parts + part, status = TicketStatus.READY) else it
        }
        return Result.success(nextState.copy(repairTickets = updatedTickets))
    }

    fun deliverRepairTicket(state: AppState, ticketId: String): Result<AppState> {
        val ticket = state.repairTickets.firstOrNull { it.id == ticketId }
            ?: return Result.failure(IllegalArgumentException("السند غير موجود"))
        if (ticket.status == TicketStatus.CANCELLED) {
            return Result.failure(IllegalArgumentException("السند ملغي"))
        }
        if (ticket.status == TicketStatus.DELIVERED) {
            return Result.failure(IllegalArgumentException("تم تسليم السند وترحيل إيراده مسبقاً"))
        }
        val total = ticket.totalAmount
        if (total <= 0) {
            return Result.failure(IllegalArgumentException("إجمالي السند يساوي صفراً، يرجى تحديد الأجرة أو القطع"))
        }
        val lines = mutableListOf<JournalLine>()
        lines.add(JournalLine(ChartOfAccounts.VAULT_REPAIR, total, 0.0, "تحصيل نقدي لسند ${ticket.id} - ${ticket.customerName}"))
        if (ticket.laborFee > 0) {
            lines.add(JournalLine(ticket.type.revenueAccountCode, 0.0, ticket.laborFee, "أجرة ${ticket.type.label} - ${ticket.deviceModel}"))
        }
        if (ticket.partsTotal > 0) {
            lines.add(JournalLine(ChartOfAccounts.REV_ACCESSORIES, 0.0, ticket.partsTotal, "قيمة قطع الغيار لسند ${ticket.id}"))
        }

        val afterEntry = postEntry(
            state = state,
            description = "تسليم سند ${ticket.id} (${ticket.deviceModel}) - ${ticket.customerName}",
            reference = ticket.id,
            lines = lines
        ).getOrElse { return Result.failure(it) }

        val now = System.currentTimeMillis()
        val updatedTickets = afterEntry.repairTickets.map {
            if (it.id == ticketId) it.copy(status = TicketStatus.DELIVERED, deliveredAtMillis = now) else it
        }
        return Result.success(afterEntry.copy(repairTickets = updatedTickets))
    }

    fun editRepairTicket(
        state: AppState,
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
        managerPassword: String? = null,
        operatorEmail: String? = null
    ): Result<AppState> {
        val old = state.repairTickets.firstOrNull { it.id == ticketId }
            ?: return Result.failure(IllegalArgumentException("السند غير موجود"))
        if (old.status == TicketStatus.CANCELLED) {
            return Result.failure(IllegalArgumentException("لا يمكن تعديل سند ملغي"))
        }
        if (status == TicketStatus.CANCELLED) {
            return Result.failure(IllegalArgumentException("استخدم زر الحذف لإلغاء السند"))
        }
        val isClosed = verifyClosedDayAccess(state, old.deliveredAtMillis ?: old.createdAtMillis, managerPassword)
            .getOrElse { return Result.failure(it) }

        if (customerName.isBlank() || deviceModel.isBlank() || faultDescription.isBlank()) {
            return Result.failure(IllegalArgumentException("يرجى تعبئة اسم العميل وموديل الجهاز ووصف العطل"))
        }
        if (laborFee < 0 || parts.any { it.quantity <= 0 || it.sellPrice < 0 || it.costPrice < 0 }) {
            return Result.failure(IllegalArgumentException("الأجرة وكميات وأسعار القطع يجب أن تكون قيماً صالحة"))
        }
        val newPartsTotal = parts.sumOf { it.sellPrice * it.quantity }
        val newTotal = laborFee + newPartsTotal
        if (status == TicketStatus.DELIVERED && newTotal <= 0) {
            return Result.failure(IllegalArgumentException("لإبقاء السند كـ (تم التسليم) يجب أن يكون الإجمالي أكبر من صفر"))
        }

        // 1. Reverse old impact: return old inventory-linked parts & reverse all unreversed journal entries for ticketId
        var workingInventory = state.inventoryItems
        for (oldPart in old.parts) {
            if (oldPart.itemId != null) {
                workingInventory = workingInventory.map { inv ->
                    if (inv.id == oldPart.itemId) inv.copy(quantity = inv.quantity + oldPart.quantity) else inv
                }
            }
        }
        val reasonPrefix = if (isClosed) "تسوية يومية مقفلة - تعديل سند" else "عكس أثر قديم لتعديل سند"
        var (workingState, _) = reverseEntriesByReferenceOrId(
            state = state.copy(inventoryItems = workingInventory),
            reference = old.id,
            reasonPrefix = reasonPrefix
        )

        // 2. Apply new parts inventory deductions & COGS entries
        val resolvedParts = mutableListOf<TicketPart>()
        var updatedInv = workingState.inventoryItems
        for (pt in parts) {
            if (pt.itemId != null) {
                val invItem = updatedInv.firstOrNull { it.id == pt.itemId }
                    ?: return Result.failure(IllegalArgumentException("الصنف (${pt.name}) غير موجود بالمخزون"))
                if (invItem.quantity < pt.quantity) {
                    return Result.failure(IllegalArgumentException("الكمية المتاحة من (${invItem.name}) هي ${invItem.quantity} فقط"))
                }
                updatedInv = updatedInv.map {
                    if (it.id == invItem.id) it.copy(quantity = it.quantity - pt.quantity) else it
                }
                workingState = workingState.copy(inventoryItems = updatedInv)
                val partCost = pt.costPrice * pt.quantity
                if (partCost > 0) {
                    workingState = postEntry(
                        state = workingState,
                        description = "${if (isClosed) "تسوية يومية مقفلة: " else ""}صرف قطعة غيار (${pt.name} × ${pt.quantity}) لسند ${old.id}",
                        reference = old.id,
                        lines = listOf(
                            JournalLine(ChartOfAccounts.COGS, partCost, 0.0, "تكلفة قطعة غيار بعد التعديل"),
                            JournalLine(ChartOfAccounts.INVENTORY, 0.0, partCost, "صرف من المخزون بعد التعديل")
                        )
                    ).getOrElse { return Result.failure(it) }
                }
                resolvedParts.add(pt)
            } else {
                resolvedParts.add(pt)
            }
        }

        // 3. If new status is DELIVERED, post delivery revenue entry
        if (status == TicketStatus.DELIVERED) {
            val revLines = mutableListOf<JournalLine>()
            revLines.add(JournalLine(ChartOfAccounts.VAULT_REPAIR, newTotal, 0.0, "تحصيل سند ${old.id} بعد التعديل - ${customerName.trim()}"))
            if (laborFee > 0) {
                revLines.add(JournalLine(type.revenueAccountCode, 0.0, laborFee, "أجرة ${type.label} - ${deviceModel.trim()}"))
            }
            if (newPartsTotal > 0) {
                revLines.add(JournalLine(ChartOfAccounts.REV_ACCESSORIES, 0.0, newPartsTotal, "قطع غيار سند ${old.id}"))
            }
            workingState = postEntry(
                state = workingState,
                description = "${if (isClosed) "تسوية يومية مقفلة: " else ""}تسليم سند ${old.id} (${deviceModel.trim()}) بعد التعديل - ${customerName.trim()}",
                reference = old.id,
                lines = revLines
            ).getOrElse { return Result.failure(it) }
        }

        val updatedTicket = old.copy(
            type = type,
            customerName = customerName.trim(),
            customerPhone = customerPhone.trim(),
            deviceModel = deviceModel.trim(),
            faultDescription = faultDescription.trim(),
            accessories = accessories.trim().ifBlank { "بدون ملحقات" },
            laborFee = laborFee,
            lockPattern = lockPattern.trim(),
            status = status,
            parts = resolvedParts,
            deliveredAtMillis = if (status == TicketStatus.DELIVERED) (old.deliveredAtMillis ?: System.currentTimeMillis()) else null
        )

        val beforeSummary = "العميل: ${old.customerName} | الجهاز: ${old.deviceModel} | الحالة: ${old.status.label} | الأجرة: ${Formatters.number(old.laborFee)} | الإجمالي: ${Formatters.number(old.totalAmount)}"
        val afterSummary = "العميل: ${updatedTicket.customerName} | الجهاز: ${updatedTicket.deviceModel} | الحالة: ${updatedTicket.status.label} | الأجرة: ${Formatters.number(updatedTicket.laborFee)} | الإجمالي: ${Formatters.number(updatedTicket.totalAmount)}"

        workingState = workingState.copy(
            repairTickets = workingState.repairTickets.map { if (it.id == ticketId) updatedTicket else it }
        )
        workingState = appendAuditLog(
            state = workingState,
            entityType = "سند صيانة/برمجة",
            entityId = old.id,
            action = AuditAction.EDIT,
            beforeSummary = beforeSummary,
            afterSummary = afterSummary,
            isClosedDay = isClosed,
            operatorEmail = operatorEmail
        )
        return Result.success(workingState)
    }

    fun deleteRepairTicket(
        state: AppState,
        ticketId: String,
        managerPassword: String? = null,
        operatorEmail: String? = null
    ): Result<AppState> {
        val old = state.repairTickets.firstOrNull { it.id == ticketId }
            ?: return Result.failure(IllegalArgumentException("السند غير موجود"))
        if (old.status == TicketStatus.CANCELLED) {
            return Result.failure(IllegalArgumentException("السند محذوف/ملغي مسبقاً"))
        }
        val isClosed = verifyClosedDayAccess(state, old.deliveredAtMillis ?: old.createdAtMillis, managerPassword)
            .getOrElse { return Result.failure(it) }

        var workingInventory = state.inventoryItems
        for (oldPart in old.parts) {
            if (oldPart.itemId != null) {
                workingInventory = workingInventory.map { inv ->
                    if (inv.id == oldPart.itemId) inv.copy(quantity = inv.quantity + oldPart.quantity) else inv
                }
            }
        }
        val reasonPrefix = if (isClosed) "تسوية يومية مقفلة - إلغاء سند" else "عكس لإلغاء سند"
        var (workingState, _) = reverseEntriesByReferenceOrId(
            state = state.copy(inventoryItems = workingInventory),
            reference = old.id,
            reasonPrefix = reasonPrefix
        )

        val cancelled = old.copy(status = TicketStatus.CANCELLED)
        workingState = workingState.copy(
            repairTickets = workingState.repairTickets.map { if (it.id == ticketId) cancelled else it }
        )
        workingState = appendAuditLog(
            state = workingState,
            entityType = "سند صيانة/برمجة",
            entityId = old.id,
            action = AuditAction.DELETE,
            beforeSummary = "العميل: ${old.customerName} | الجهاز: ${old.deviceModel} | الإجمالي: ${Formatters.number(old.totalAmount)} | ${old.status.label}",
            afterSummary = "سند ملغي محفوظ بالسجل (دون إعادة استخدام الرقم)",
            isClosedDay = isClosed,
            operatorEmail = operatorEmail
        )
        return Result.success(workingState)
    }

    // ==================== 2. POS Invoices & Returns ====================

    fun checkoutPos(
        state: AppState,
        cartQuantities: Map<String, Int>,
        discount: Double,
        paymentMethod: PaymentMethod,
        customerId: String?,
        newCustomerName: String,
        newCustomerPhone: String
    ): Result<AppState> {
        if (cartQuantities.isEmpty()) {
            return Result.failure(IllegalArgumentException("سلة المبيعات فارغة"))
        }
        if (discount < 0) {
            return Result.failure(IllegalArgumentException("الخصم لا يمكن أن يكون سالباً"))
        }

        val lines = mutableListOf<InvoiceLine>()
        var updatedInventory = state.inventoryItems

        for ((itemId, qty) in cartQuantities) {
            if (qty <= 0) continue
            val item = updatedInventory.firstOrNull { it.id == itemId }
                ?: return Result.failure(IllegalArgumentException("أحد الأصناف غير موجود"))
            if (item.quantity < qty) {
                return Result.failure(IllegalArgumentException("الرصيد المتاح لـ (${item.name}) هو ${item.quantity} فقط"))
            }
            lines.add(
                InvoiceLine(
                    itemId = item.id,
                    itemName = item.name,
                    quantity = qty,
                    unitPrice = item.sellPrice,
                    unitCost = item.costPrice
                )
            )
            updatedInventory = updatedInventory.map {
                if (it.id == itemId) it.copy(quantity = it.quantity - qty) else it
            }
        }
        if (lines.isEmpty()) {
            return Result.failure(IllegalArgumentException("يرجى اختيار كمية صالحة"))
        }

        val subtotal = lines.sumOf { it.lineTotal }
        if (discount >= subtotal) {
            return Result.failure(IllegalArgumentException("الخصم يجب أن يكون أقل من إجمالي الفاتورة"))
        }
        val netTotal = subtotal - discount
        val totalCost = lines.sumOf { it.lineCost }

        var nextParties = state.parties
        var resolvedCustomerId: String? = null
        var resolvedCustomerName = "عميل نقدي"

        if (paymentMethod == PaymentMethod.CREDIT) {
            if (!customerId.isNullOrBlank()) {
                val cust = state.parties.firstOrNull { it.id == customerId && it.type == PartyType.CUSTOMER }
                    ?: return Result.failure(IllegalArgumentException("العميل المحدد غير موجود"))
                resolvedCustomerId = cust.id
                resolvedCustomerName = cust.name
                nextParties = nextParties.map {
                    if (it.id == cust.id) it.copy(balance = it.balance + netTotal) else it
                }
            } else {
                if (newCustomerName.isBlank()) {
                    return Result.failure(IllegalArgumentException("للبيع الآجل يرجى اختيار عميل أو كتابة اسمه"))
                }
                val newCust = Party(
                    id = "pty_cust_${System.currentTimeMillis()}",
                    name = newCustomerName.trim(),
                    phone = newCustomerPhone.trim(),
                    type = PartyType.CUSTOMER,
                    balance = netTotal
                )
                resolvedCustomerId = newCust.id
                resolvedCustomerName = newCust.name
                nextParties = listOf(newCust) + nextParties
            }
        }

        val invoiceId = Formatters.invoiceId(state.nextInvoiceSeq)
        val debitAccount = if (paymentMethod == PaymentMethod.CASH) ChartOfAccounts.VAULT_ACCESSORIES else ChartOfAccounts.CUSTOMERS_AR
        val journalLines = mutableListOf(
            JournalLine(debitAccount, netTotal, 0.0, "فاتورة كاشير $invoiceId ($resolvedCustomerName)"),
            JournalLine(ChartOfAccounts.REV_ACCESSORIES, 0.0, netTotal, "مبيعات كاشير $invoiceId")
        )
        if (totalCost > 0) {
            journalLines.add(JournalLine(ChartOfAccounts.COGS, totalCost, 0.0, "تكلفة مبيعات $invoiceId"))
            journalLines.add(JournalLine(ChartOfAccounts.INVENTORY, 0.0, totalCost, "تخفيض مخزون مبيعات $invoiceId"))
        }

        val jvId = Formatters.journalId(state.nextJournalSeq)
        val afterEntry = postEntry(
            state = state.copy(inventoryItems = updatedInventory, parties = nextParties),
            description = "فاتورة مبيعات كاشير $invoiceId (${paymentMethod.label}) - $resolvedCustomerName",
            reference = invoiceId,
            lines = journalLines
        ).getOrElse { return Result.failure(it) }

        val invoice = PosInvoice(
            id = invoiceId,
            customerId = resolvedCustomerId,
            customerName = resolvedCustomerName,
            lines = lines,
            discount = discount,
            paymentMethod = paymentMethod,
            status = InvoiceStatus.COMPLETED,
            createdAtMillis = System.currentTimeMillis(),
            journalEntryId = jvId
        )

        return Result.success(
            afterEntry.copy(
                posInvoices = listOf(invoice) + afterEntry.posInvoices,
                nextInvoiceSeq = afterEntry.nextInvoiceSeq + 1
            )
        )
    }

    fun returnPosInvoice(state: AppState, invoiceId: String): Result<AppState> {
        val invoice = state.posInvoices.firstOrNull { it.id == invoiceId }
            ?: return Result.failure(IllegalArgumentException("الفاتورة غير موجودة"))
        if (invoice.status != InvoiceStatus.COMPLETED) {
            return Result.failure(IllegalArgumentException("لا يمكن إرجاع فاتورة غير مكتملة"))
        }

        var updatedInventory = state.inventoryItems
        for (line in invoice.lines) {
            updatedInventory = updatedInventory.map { item ->
                if (item.id == line.itemId) item.copy(quantity = item.quantity + line.quantity) else item
            }
        }

        var updatedParties = state.parties
        if (invoice.paymentMethod == PaymentMethod.CREDIT && invoice.customerId != null) {
            updatedParties = updatedParties.map { party ->
                if (party.id == invoice.customerId) {
                    party.copy(balance = party.balance - invoice.netTotal)
                } else party
            }
        }

        val afterReverse = reverseJournalEntry(
            state.copy(inventoryItems = updatedInventory, parties = updatedParties),
            invoice.journalEntryId
        ).getOrElse { return Result.failure(it) }

        val updatedInvoices = afterReverse.posInvoices.map {
            if (it.id == invoiceId) it.copy(status = InvoiceStatus.RETURNED) else it
        }
        return Result.success(afterReverse.copy(posInvoices = updatedInvoices))
    }

    fun editPosInvoice(
        state: AppState,
        invoiceId: String,
        newLinesInput: List<InvoiceLine>,
        discount: Double,
        paymentMethod: PaymentMethod,
        customerId: String?,
        newCustomerName: String,
        newCustomerPhone: String,
        managerPassword: String? = null,
        operatorEmail: String? = null
    ): Result<AppState> {
        val old = state.posInvoices.firstOrNull { it.id == invoiceId }
            ?: return Result.failure(IllegalArgumentException("الفاتورة غير موجودة"))
        if (old.status == InvoiceStatus.CANCELLED) {
            return Result.failure(IllegalArgumentException("لا يمكن تعديل فاتورة ملغاة"))
        }
        val isClosed = verifyClosedDayAccess(state, old.createdAtMillis, managerPassword)
            .getOrElse { return Result.failure(it) }

        if (newLinesInput.isEmpty() || newLinesInput.any { it.quantity <= 0 || it.unitPrice <= 0 }) {
            return Result.failure(IllegalArgumentException("يجب تحديد صنف واحد على الأقل بكمية وسعر موجبين"))
        }
        if (discount < 0) {
            return Result.failure(IllegalArgumentException("الخصم لا يمكن أن يكون سالباً"))
        }

        // 1. Reverse old impact if invoice was COMPLETED
        var workingInventory = state.inventoryItems
        var workingParties = state.parties
        var workingState = state
        if (old.status == InvoiceStatus.COMPLETED) {
            for (line in old.lines) {
                workingInventory = workingInventory.map { item ->
                    if (item.id == line.itemId) item.copy(quantity = item.quantity + line.quantity) else item
                }
            }
            if (old.paymentMethod == PaymentMethod.CREDIT && old.customerId != null) {
                workingParties = workingParties.map { party ->
                    if (party.id == old.customerId) party.copy(balance = party.balance - old.netTotal) else party
                }
            }
            val reason = if (isClosed) "تسوية يومية مقفلة - تعديل فاتورة مبيعات" else "عكس لتعديل فاتورة مبيعات"
            val (revState, _) = reverseEntriesByReferenceOrId(
                state = workingState.copy(inventoryItems = workingInventory, parties = workingParties),
                reference = old.id,
                primaryJournalId = old.journalEntryId,
                reasonPrefix = reason
            )
            workingState = revState
            workingInventory = workingState.inventoryItems
            workingParties = workingState.parties
        }

        // 2. Apply new lines & inventory check
        val finalLines = mutableListOf<InvoiceLine>()
        for (reqLine in newLinesInput) {
            val invItem = workingInventory.firstOrNull { it.id == reqLine.itemId }
                ?: return Result.failure(IllegalArgumentException("الصنف (${reqLine.itemName}) غير موجود بالمخزون"))
            if (invItem.quantity < reqLine.quantity) {
                return Result.failure(IllegalArgumentException("الكمية المتاحة من (${invItem.name}) هي ${invItem.quantity} فقط"))
            }
            workingInventory = workingInventory.map {
                if (it.id == invItem.id) it.copy(quantity = it.quantity - reqLine.quantity) else it
            }
            finalLines.add(
                InvoiceLine(
                    itemId = invItem.id,
                    itemName = invItem.name,
                    quantity = reqLine.quantity,
                    unitPrice = reqLine.unitPrice,
                    unitCost = invItem.costPrice
                )
            )
        }

        val subtotal = finalLines.sumOf { it.lineTotal }
        if (discount >= subtotal) {
            return Result.failure(IllegalArgumentException("الخصم يجب أن يكون أقل من الإجمالي"))
        }
        val netTotal = subtotal - discount
        val totalCost = finalLines.sumOf { it.lineCost }

        var resolvedCustomerId: String? = null
        var resolvedCustomerName = "عميل نقدي"
        if (paymentMethod == PaymentMethod.CREDIT) {
            if (!customerId.isNullOrBlank()) {
                val cust = workingParties.firstOrNull { it.id == customerId && it.type == PartyType.CUSTOMER }
                    ?: return Result.failure(IllegalArgumentException("العميل المحدد غير موجود"))
                resolvedCustomerId = cust.id
                resolvedCustomerName = cust.name
                workingParties = workingParties.map {
                    if (it.id == cust.id) it.copy(balance = it.balance + netTotal) else it
                }
            } else {
                if (newCustomerName.isBlank()) {
                    return Result.failure(IllegalArgumentException("للبيع الآجل يرجى اختيار عميل أو كتابة اسمه"))
                }
                val newCust = Party(
                    id = "pty_cust_${System.currentTimeMillis()}",
                    name = newCustomerName.trim(),
                    phone = newCustomerPhone.trim(),
                    type = PartyType.CUSTOMER,
                    balance = netTotal
                )
                resolvedCustomerId = newCust.id
                resolvedCustomerName = newCust.name
                workingParties = listOf(newCust) + workingParties
            }
        }

        val debitAccount = if (paymentMethod == PaymentMethod.CASH) ChartOfAccounts.VAULT_ACCESSORIES else ChartOfAccounts.CUSTOMERS_AR
        val journalLines = mutableListOf(
            JournalLine(debitAccount, netTotal, 0.0, "فاتورة مبيعات ${old.id} بعد التعديل ($resolvedCustomerName)"),
            JournalLine(ChartOfAccounts.REV_ACCESSORIES, 0.0, netTotal, "مبيعات كاشير ${old.id} بعد التعديل")
        )
        if (totalCost > 0) {
            journalLines.add(JournalLine(ChartOfAccounts.COGS, totalCost, 0.0, "تكلفة مبيعات ${old.id}"))
            journalLines.add(JournalLine(ChartOfAccounts.INVENTORY, 0.0, totalCost, "تخفيض مخزون ${old.id}"))
        }
        val newJvId = Formatters.journalId(workingState.nextJournalSeq)
        workingState = postEntry(
            state = workingState.copy(inventoryItems = workingInventory, parties = workingParties),
            description = "${if (isClosed) "تسوية يومية مقفلة: " else ""}تعديل فاتورة مبيعات ${old.id} (${paymentMethod.label}) - $resolvedCustomerName",
            reference = old.id,
            lines = journalLines
        ).getOrElse { return Result.failure(it) }

        val updatedInvoice = old.copy(
            customerId = resolvedCustomerId,
            customerName = resolvedCustomerName,
            lines = finalLines,
            discount = discount,
            paymentMethod = paymentMethod,
            status = InvoiceStatus.COMPLETED,
            journalEntryId = newJvId
        )

        workingState = workingState.copy(
            posInvoices = workingState.posInvoices.map { if (it.id == invoiceId) updatedInvoice else it }
        )
        workingState = appendAuditLog(
            state = workingState,
            entityType = "فاتورة مبيعات",
            entityId = old.id,
            action = AuditAction.EDIT,
            beforeSummary = "العميل: ${old.customerName} | ${old.paymentMethod.label} | الصافي: ${Formatters.number(old.netTotal)}",
            afterSummary = "العميل: ${updatedInvoice.customerName} | ${updatedInvoice.paymentMethod.label} | الصافي: ${Formatters.number(updatedInvoice.netTotal)}",
            isClosedDay = isClosed,
            operatorEmail = operatorEmail
        )
        return Result.success(workingState)
    }

    fun deletePosInvoice(
        state: AppState,
        invoiceId: String,
        managerPassword: String? = null,
        operatorEmail: String? = null
    ): Result<AppState> {
        val old = state.posInvoices.firstOrNull { it.id == invoiceId }
            ?: return Result.failure(IllegalArgumentException("الفاتورة غير موجودة"))
        if (old.status == InvoiceStatus.CANCELLED) {
            return Result.failure(IllegalArgumentException("الفاتورة محذوفة/ملغاة مسبقاً"))
        }
        val isClosed = verifyClosedDayAccess(state, old.createdAtMillis, managerPassword)
            .getOrElse { return Result.failure(it) }

        var workingState = state
        if (old.status == InvoiceStatus.COMPLETED) {
            var updatedInventory = state.inventoryItems
            for (line in old.lines) {
                updatedInventory = updatedInventory.map { item ->
                    if (item.id == line.itemId) item.copy(quantity = item.quantity + line.quantity) else item
                }
            }
            var updatedParties = state.parties
            if (old.paymentMethod == PaymentMethod.CREDIT && old.customerId != null) {
                updatedParties = updatedParties.map { party ->
                    if (party.id == old.customerId) party.copy(balance = party.balance - old.netTotal) else party
                }
            }
            val reason = if (isClosed) "تسوية يومية مقفلة - إلغاء فاتورة مبيعات" else "عكس لإلغاء فاتورة مبيعات"
            val (revState, _) = reverseEntriesByReferenceOrId(
                state = workingState.copy(inventoryItems = updatedInventory, parties = updatedParties),
                reference = old.id,
                primaryJournalId = old.journalEntryId,
                reasonPrefix = reason
            )
            workingState = revState
        }

        val cancelled = old.copy(status = InvoiceStatus.CANCELLED)
        workingState = workingState.copy(
            posInvoices = workingState.posInvoices.map { if (it.id == invoiceId) cancelled else it }
        )
        workingState = appendAuditLog(
            state = workingState,
            entityType = "فاتورة مبيعات",
            entityId = old.id,
            action = AuditAction.DELETE,
            beforeSummary = "العميل: ${old.customerName} | الصافي: ${Formatters.number(old.netTotal)} | ${old.status.label}",
            afterSummary = "فاتورة ملغاة محفوظة بالسجل (دون إعادة استخدام الرقم)",
            isClosedDay = isClosed,
            operatorEmail = operatorEmail
        )
        return Result.success(workingState)
    }

    // ==================== 3. Inventory & Purchases ====================

    fun addInventoryItem(
        state: AppState,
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
    ): Result<AppState> {
        if (name.isBlank()) return Result.failure(IllegalArgumentException("يرجى إدخال اسم الصنف"))
        if (costPrice <= 0 || sellPrice <= 0) {
            return Result.failure(IllegalArgumentException("سعر التكلفة وسعر البيع يجب أن يكونا أكبر من صفر"))
        }
        if (initialQty < 0) return Result.failure(IllegalArgumentException("الكمية لا يمكن أن تكون سالبة"))

        val newItem = InventoryItem(
            id = "itm_${System.currentTimeMillis()}",
            code = code.ifBlank { "ITM-${state.inventoryItems.size + 101}" },
            barcode = barcode.ifBlank { "${6291000000L + state.inventoryItems.size + 1}" },
            name = name.trim(),
            category = category,
            costPrice = costPrice,
            sellPrice = sellPrice,
            quantity = 0
        )
        val stateWithItem = state.copy(inventoryItems = listOf(newItem) + state.inventoryItems)
        if (initialQty == 0) return Result.success(stateWithItem)

        return supplyInventory(
            state = stateWithItem,
            itemId = newItem.id,
            addQty = initialQty,
            unitCost = costPrice,
            paymentMethod = paymentMethod,
            supplierId = supplierId,
            newSupplierName = "",
            vaultCode = vaultCode
        )
    }

    fun supplyInventory(
        state: AppState,
        itemId: String,
        addQty: Int,
        unitCost: Double,
        paymentMethod: PaymentMethod,
        supplierId: String?,
        newSupplierName: String,
        vaultCode: String
    ): Result<AppState> {
        val item = state.inventoryItems.firstOrNull { it.id == itemId }
            ?: return Result.failure(IllegalArgumentException("الصنف غير موجود"))
        if (addQty <= 0 || unitCost <= 0) {
            return Result.failure(IllegalArgumentException("الكمية وسعر التكلفة يجب أن يكونا أكبر من صفر"))
        }

        val totalCost = addQty * unitCost
        var nextParties = state.parties
        var resolvedSupplierId: String? = null
        var resolvedSupplierName = "مشتريات نقدية"

        if (paymentMethod == PaymentMethod.CREDIT) {
            if (!supplierId.isNullOrBlank()) {
                val sup = state.parties.firstOrNull { it.id == supplierId && it.type == PartyType.SUPPLIER }
                    ?: return Result.failure(IllegalArgumentException("المورد المحدد غير موجود"))
                resolvedSupplierId = sup.id
                resolvedSupplierName = sup.name
                nextParties = nextParties.map {
                    if (it.id == sup.id) it.copy(balance = it.balance + totalCost) else it
                }
            } else {
                if (newSupplierName.isBlank()) {
                    return Result.failure(IllegalArgumentException("للشراء الآجل يرجى اختيار المورد أو كتابة اسمه"))
                }
                val newSup = Party(
                    id = "pty_sup_${System.currentTimeMillis()}",
                    name = newSupplierName.trim(),
                    phone = "",
                    type = PartyType.SUPPLIER,
                    balance = totalCost
                )
                resolvedSupplierId = newSup.id
                resolvedSupplierName = newSup.name
                nextParties = listOf(newSup) + nextParties
            }
        }

        val purchaseId = Formatters.purchaseId(state.nextPurchaseSeq)
        val creditAccount = if (paymentMethod == PaymentMethod.CREDIT) ChartOfAccounts.SUPPLIERS_AP else vaultCode

        val updatedInventory = state.inventoryItems.map {
            if (it.id == itemId) it.copy(quantity = it.quantity + addQty, costPrice = unitCost) else it
        }

        val jvId = Formatters.journalId(state.nextJournalSeq)
        val afterEntry = postEntry(
            state = state.copy(inventoryItems = updatedInventory, parties = nextParties),
            description = "فاتورة مشتريات $purchaseId: توريد ${item.name} × $addQty ($resolvedSupplierName)",
            reference = purchaseId,
            lines = listOf(
                JournalLine(ChartOfAccounts.INVENTORY, totalCost, 0.0, "إضافة مخزون ${item.name}"),
                JournalLine(creditAccount, 0.0, totalCost, "سداد مشتريات $purchaseId (${paymentMethod.label})")
            )
        ).getOrElse { return Result.failure(it) }

        val purchase = PurchaseInvoice(
            id = purchaseId,
            supplierId = resolvedSupplierId,
            supplierName = resolvedSupplierName,
            itemsSummary = "${item.name} × $addQty",
            totalAmount = totalCost,
            paymentMethod = paymentMethod,
            vaultCode = vaultCode,
            createdAtMillis = System.currentTimeMillis(),
            itemId = item.id,
            quantity = addQty,
            unitCost = unitCost,
            journalEntryId = jvId,
            status = InvoiceStatus.COMPLETED
        )
        return Result.success(
            afterEntry.copy(
                purchaseInvoices = listOf(purchase) + afterEntry.purchaseInvoices,
                nextPurchaseSeq = afterEntry.nextPurchaseSeq + 1
            )
        )
    }

    fun editPurchaseInvoice(
        state: AppState,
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
        managerPassword: String? = null,
        operatorEmail: String? = null
    ): Result<AppState> {
        val old = state.purchaseInvoices.firstOrNull { it.id == purchaseId }
            ?: return Result.failure(IllegalArgumentException("فاتورة المشتريات غير موجودة"))
        if (old.status == InvoiceStatus.CANCELLED) {
            return Result.failure(IllegalArgumentException("لا يمكن تعديل فاتورة مشتريات ملغاة"))
        }
        val isClosed = verifyClosedDayAccess(state, old.createdAtMillis, managerPassword)
            .getOrElse { return Result.failure(it) }

        var workingInventory = state.inventoryItems
        // 1. Reverse old inventory stock
        if (old.itemId != null && old.quantity > 0) {
            val oldInv = workingInventory.firstOrNull { it.id == old.itemId }
            if (oldInv != null) {
                val netAfterDelta = if (newItemId == old.itemId) {
                    oldInv.quantity - old.quantity + newQuantity
                } else {
                    oldInv.quantity - old.quantity
                }
                if (netAfterDelta < 0) {
                    return Result.failure(
                        IllegalArgumentException("لا يمكن خصم الكمية القديمة من (${oldInv.name}) لأن جزءاً منها صُرف في مبيعات/صيانة")
                    )
                }
                workingInventory = workingInventory.map {
                    if (it.id == old.itemId) it.copy(quantity = it.quantity - old.quantity) else it
                }
            }
        }

        // 2. Validate & apply new item stock
        val resolvedSummary: String
        val resolvedTotal: Double
        val resolvedItemId: String?
        val resolvedQty: Int
        val resolvedUnitCost: Double
        if (newItemId != null) {
            val targetItem = workingInventory.firstOrNull { it.id == newItemId }
                ?: return Result.failure(IllegalArgumentException("الصنف المحدد غير موجود"))
            if (newQuantity <= 0 || newUnitCost <= 0) {
                return Result.failure(IllegalArgumentException("الكمية وتكلفة الوحدة يجب أن تكونا أكبر من صفر"))
            }
            workingInventory = workingInventory.map {
                if (it.id == targetItem.id) it.copy(quantity = it.quantity + newQuantity, costPrice = newUnitCost) else it
            }
            resolvedItemId = targetItem.id
            resolvedQty = newQuantity
            resolvedUnitCost = newUnitCost
            resolvedTotal = newQuantity * newUnitCost
            resolvedSummary = "${targetItem.name} × $newQuantity"
        } else {
            if (newTotalIfLegacy <= 0 || newSummaryIfLegacy.isBlank()) {
                return Result.failure(IllegalArgumentException("يرجى إدخال وصف المشتريات والمبلغ الإجمالي"))
            }
            resolvedItemId = null
            resolvedQty = 0
            resolvedUnitCost = 0.0
            resolvedTotal = newTotalIfLegacy
            resolvedSummary = newSummaryIfLegacy.trim()
        }

        // 3. Reverse old supplier AP
        var workingParties = state.parties
        if (old.paymentMethod == PaymentMethod.CREDIT && old.supplierId != null) {
            workingParties = workingParties.map { p ->
                if (p.id == old.supplierId) p.copy(balance = p.balance - old.totalAmount) else p
            }
        }

        // 4. Reverse old journal entry (or post explicit reversal if legacy seeded entry had no JV)
        val reason = if (isClosed) "تسوية يومية مقفلة - تعديل مشتريات" else "عكس لتعديل فاتورة مشتريات"
        var (workingState, reversedCount) = reverseEntriesByReferenceOrId(
            state = state.copy(inventoryItems = workingInventory, parties = workingParties),
            reference = old.id,
            primaryJournalId = old.journalEntryId,
            reasonPrefix = reason
        )
        if (reversedCount == 0 && old.totalAmount > 0) {
            val oldCreditAcc = if (old.paymentMethod == PaymentMethod.CREDIT) ChartOfAccounts.SUPPLIERS_AP else old.vaultCode
            workingState = postEntry(
                state = workingState,
                description = "$reason ${old.id}",
                reference = "REV-${old.id}",
                lines = listOf(
                    JournalLine(oldCreditAcc, old.totalAmount, 0.0, "عكس سداد ${old.id}"),
                    JournalLine(ChartOfAccounts.INVENTORY, 0.0, old.totalAmount, "عكس مخزون ${old.id}")
                )
            ).getOrElse { return Result.failure(it) }
        }

        // 5. Apply new supplier AP if CREDIT
        var resolvedSupplierId: String? = null
        var resolvedSupplierName = "مشتريات نقدية"
        workingParties = workingState.parties
        if (paymentMethod == PaymentMethod.CREDIT) {
            if (!supplierId.isNullOrBlank()) {
                val sup = workingParties.firstOrNull { it.id == supplierId && it.type == PartyType.SUPPLIER }
                    ?: return Result.failure(IllegalArgumentException("المورد المحدد غير موجود"))
                resolvedSupplierId = sup.id
                resolvedSupplierName = sup.name
                workingParties = workingParties.map {
                    if (it.id == sup.id) it.copy(balance = it.balance + resolvedTotal) else it
                }
            } else {
                if (newSupplierName.isBlank()) {
                    return Result.failure(IllegalArgumentException("للشراء الآجل يرجى اختيار المورد أو كتابة اسمه"))
                }
                val newSup = Party(
                    id = "pty_sup_${System.currentTimeMillis()}",
                    name = newSupplierName.trim(),
                    phone = "",
                    type = PartyType.SUPPLIER,
                    balance = resolvedTotal
                )
                resolvedSupplierId = newSup.id
                resolvedSupplierName = newSup.name
                workingParties = listOf(newSup) + workingParties
            }
        }

        // 6. Post new purchase journal entry
        val creditAccount = if (paymentMethod == PaymentMethod.CREDIT) ChartOfAccounts.SUPPLIERS_AP else vaultCode
        val newJvId = Formatters.journalId(workingState.nextJournalSeq)
        workingState = postEntry(
            state = workingState.copy(parties = workingParties),
            description = "${if (isClosed) "تسوية يومية مقفلة: " else ""}تعديل مشتريات ${old.id}: $resolvedSummary ($resolvedSupplierName)",
            reference = old.id,
            lines = listOf(
                JournalLine(ChartOfAccounts.INVENTORY, resolvedTotal, 0.0, "مخزون مشتريات ${old.id}"),
                JournalLine(creditAccount, 0.0, resolvedTotal, "سداد مشتريات ${old.id} (${paymentMethod.label})")
            )
        ).getOrElse { return Result.failure(it) }

        val updatedPurchase = old.copy(
            supplierId = resolvedSupplierId,
            supplierName = resolvedSupplierName,
            itemsSummary = resolvedSummary,
            totalAmount = resolvedTotal,
            paymentMethod = paymentMethod,
            vaultCode = vaultCode,
            itemId = resolvedItemId,
            quantity = resolvedQty,
            unitCost = resolvedUnitCost,
            journalEntryId = newJvId,
            status = InvoiceStatus.COMPLETED
        )

        workingState = workingState.copy(
            purchaseInvoices = workingState.purchaseInvoices.map { if (it.id == purchaseId) updatedPurchase else it }
        )
        workingState = appendAuditLog(
            state = workingState,
            entityType = "فاتورة مشتريات",
            entityId = old.id,
            action = AuditAction.EDIT,
            beforeSummary = "${old.itemsSummary} | ${old.supplierName} | ${Formatters.number(old.totalAmount)}",
            afterSummary = "${updatedPurchase.itemsSummary} | ${updatedPurchase.supplierName} | ${Formatters.number(updatedPurchase.totalAmount)}",
            isClosedDay = isClosed,
            operatorEmail = operatorEmail
        )
        return Result.success(workingState)
    }

    fun deletePurchaseInvoice(
        state: AppState,
        purchaseId: String,
        managerPassword: String? = null,
        operatorEmail: String? = null
    ): Result<AppState> {
        val old = state.purchaseInvoices.firstOrNull { it.id == purchaseId }
            ?: return Result.failure(IllegalArgumentException("فاتورة المشتريات غير موجودة"))
        if (old.status == InvoiceStatus.CANCELLED) {
            return Result.failure(IllegalArgumentException("فاتورة المشتريات محذوفة/ملغاة مسبقاً"))
        }
        val isClosed = verifyClosedDayAccess(state, old.createdAtMillis, managerPassword)
            .getOrElse { return Result.failure(it) }

        var workingInventory = state.inventoryItems
        if (old.itemId != null && old.quantity > 0) {
            val inv = workingInventory.firstOrNull { it.id == old.itemId }
            if (inv != null) {
                if (inv.quantity < old.quantity) {
                    return Result.failure(
                        IllegalArgumentException("لا يمكن حذف الفاتورة لأن الكمية (${old.quantity}) من (${inv.name}) تم صرف جزء منها")
                    )
                }
                workingInventory = workingInventory.map {
                    if (it.id == old.itemId) it.copy(quantity = it.quantity - old.quantity) else it
                }
            }
        }

        var workingParties = state.parties
        if (old.paymentMethod == PaymentMethod.CREDIT && old.supplierId != null) {
            workingParties = workingParties.map { p ->
                if (p.id == old.supplierId) p.copy(balance = p.balance - old.totalAmount) else p
            }
        }

        val reason = if (isClosed) "تسوية يومية مقفلة - إلغاء مشتريات" else "عكس لإلغاء فاتورة مشتريات"
        var (workingState, reversedCount) = reverseEntriesByReferenceOrId(
            state = state.copy(inventoryItems = workingInventory, parties = workingParties),
            reference = old.id,
            primaryJournalId = old.journalEntryId,
            reasonPrefix = reason
        )
        if (reversedCount == 0 && old.totalAmount > 0) {
            val oldCreditAcc = if (old.paymentMethod == PaymentMethod.CREDIT) ChartOfAccounts.SUPPLIERS_AP else old.vaultCode
            workingState = postEntry(
                state = workingState,
                description = "$reason ${old.id}",
                reference = "REV-${old.id}",
                lines = listOf(
                    JournalLine(oldCreditAcc, old.totalAmount, 0.0, "عكس سداد ${old.id}"),
                    JournalLine(ChartOfAccounts.INVENTORY, 0.0, old.totalAmount, "عكس مخزون ${old.id}")
                )
            ).getOrElse { return Result.failure(it) }
        }

        workingState = workingState.copy(
            purchaseInvoices = workingState.purchaseInvoices.map {
                if (it.id == purchaseId) it.copy(status = InvoiceStatus.CANCELLED) else it
            }
        )
        workingState = appendAuditLog(
            state = workingState,
            entityType = "فاتورة مشتريات",
            entityId = old.id,
            action = AuditAction.DELETE,
            beforeSummary = "${old.itemsSummary} | ${old.supplierName} | ${Formatters.number(old.totalAmount)}",
            afterSummary = "فاتورة مشتريات ملغاة محفوظة بالسجل (دون إعادة استخدام الرقم)",
            isClosedDay = isClosed,
            operatorEmail = operatorEmail
        )
        return Result.success(workingState)
    }

    // ==================== 4. Wallets & Top-up ====================

    fun recordWalletOperation(
        state: AppState,
        walletId: String,
        type: WalletTxType,
        amount: Double,
        commission: Double,
        referencePhone: String
    ): Result<AppState> {
        val wallet = state.wallets.firstOrNull { it.id == walletId }
            ?: return Result.failure(IllegalArgumentException("المحفظة غير موجودة"))
        if (amount <= 0) {
            return Result.failure(IllegalArgumentException("المبلغ يجب أن يكون أكبر من صفر"))
        }
        if (commission < 0) {
            return Result.failure(IllegalArgumentException("العمولة لا يمكن أن تكون سالبة"))
        }

        val lines = mutableListOf<JournalLine>()
        val deltaWalletBalance: Double

        when (type) {
            WalletTxType.CHARGE_SALE, WalletTxType.WALLET_TRANSFER -> {
                if (wallet.balance < amount) {
                    return Result.failure(IllegalArgumentException("رصيد محفظة (${wallet.name}) غير كافٍ للعملية"))
                }
                lines.add(JournalLine(ChartOfAccounts.VAULT_WALLETS, amount + commission, 0.0, "تحصيل ${type.label} - ${wallet.name}"))
                lines.add(JournalLine(ChartOfAccounts.DIGITAL_WALLETS, 0.0, amount, "خصم من رصيد ${wallet.name}"))
                if (commission > 0) {
                    lines.add(JournalLine(ChartOfAccounts.REV_WALLET_COMM, 0.0, commission, "عمولة ${type.label}"))
                }
                deltaWalletBalance = -amount
            }

            WalletTxType.WALLET_WITHDRAW -> {
                if (commission >= amount) {
                    return Result.failure(IllegalArgumentException("العمولة يجب أن تكون أقل من مبلغ السحب"))
                }
                lines.add(JournalLine(ChartOfAccounts.DIGITAL_WALLETS, amount, 0.0, "استلام تحويل إلى ${wallet.name}"))
                lines.add(JournalLine(ChartOfAccounts.VAULT_WALLETS, 0.0, amount - commission, "صرف نقدي للعميل من صندوق 1013"))
                if (commission > 0) {
                    lines.add(JournalLine(ChartOfAccounts.REV_WALLET_COMM, 0.0, commission, "عمولة سحب نقدي"))
                }
                deltaWalletBalance = amount
            }
        }

        val txId = "WTX-${1001 + state.walletTransactions.size}"
        val jvId = Formatters.journalId(state.nextJournalSeq)
        val afterEntry = postEntry(
            state = state,
            description = "${type.label} (${wallet.name}) ${if (referencePhone.isNotBlank()) "- $referencePhone" else ""}",
            reference = txId,
            lines = lines
        ).getOrElse { return Result.failure(it) }

        val updatedWallets = afterEntry.wallets.map {
            if (it.id == wallet.id) {
                it.copy(balance = it.balance + deltaWalletBalance, operationsCount = it.operationsCount + 1)
            } else it
        }
        val tx = WalletTransaction(
            id = txId,
            walletId = wallet.id,
            walletName = wallet.name,
            type = type,
            amount = amount,
            commission = commission,
            referencePhone = referencePhone.trim(),
            createdAtMillis = System.currentTimeMillis(),
            journalEntryId = jvId,
            isCancelled = false
        )
        return Result.success(
            afterEntry.copy(
                wallets = updatedWallets,
                walletTransactions = listOf(tx) + afterEntry.walletTransactions
            )
        )
    }

    private fun reverseWalletImpact(
        state: AppState,
        old: WalletTransaction,
        reason: String
    ): Result<AppState> {
        val walletDeltaReversal = when (old.type) {
            WalletTxType.CHARGE_SALE, WalletTxType.WALLET_TRANSFER -> old.amount
            WalletTxType.WALLET_WITHDRAW -> -old.amount
        }
        val updatedWallets = state.wallets.map { w ->
            if (w.id == old.walletId) {
                w.copy(
                    balance = w.balance + walletDeltaReversal,
                    operationsCount = (w.operationsCount - 1).coerceAtLeast(0)
                )
            } else w
        }
        var (workingState, reversedCount) = reverseEntriesByReferenceOrId(
            state = state.copy(wallets = updatedWallets),
            reference = old.id,
            primaryJournalId = old.journalEntryId,
            reasonPrefix = reason
        )
        if (reversedCount == 0 && old.amount > 0) {
            // Seeded WTX-1001 fallback explicit balancing reversal
            val revLines = when (old.type) {
                WalletTxType.CHARGE_SALE, WalletTxType.WALLET_TRANSFER -> buildList {
                    add(JournalLine(ChartOfAccounts.DIGITAL_WALLETS, old.amount, 0.0, "عكس محفظة ${old.id}"))
                    if (old.commission > 0) add(JournalLine(ChartOfAccounts.REV_WALLET_COMM, old.commission, 0.0, "عكس عمولة ${old.id}"))
                    add(JournalLine(ChartOfAccounts.VAULT_WALLETS, 0.0, old.amount + old.commission, "عكس تحصيل ${old.id}"))
                }
                WalletTxType.WALLET_WITHDRAW -> buildList {
                    add(JournalLine(ChartOfAccounts.VAULT_WALLETS, old.amount - old.commission, 0.0, "عكس صرف ${old.id}"))
                    if (old.commission > 0) add(JournalLine(ChartOfAccounts.REV_WALLET_COMM, old.commission, 0.0, "عكس عمولة ${old.id}"))
                    add(JournalLine(ChartOfAccounts.DIGITAL_WALLETS, 0.0, old.amount, "عكس إيداع محفظة ${old.id}"))
                }
            }
            workingState = postEntry(
                state = workingState,
                description = "$reason (${old.id})",
                reference = "REV-${old.id}",
                lines = revLines
            ).getOrElse { return Result.failure(it) }
        }
        return Result.success(workingState)
    }

    fun editWalletTransaction(
        state: AppState,
        txId: String,
        walletId: String,
        type: WalletTxType,
        amount: Double,
        commission: Double,
        referencePhone: String,
        managerPassword: String? = null,
        operatorEmail: String? = null
    ): Result<AppState> {
        val old = state.walletTransactions.firstOrNull { it.id == txId }
            ?: return Result.failure(IllegalArgumentException("العملية غير موجودة"))
        if (old.isCancelled) {
            return Result.failure(IllegalArgumentException("لا يمكن تعديل عملية ملغاة"))
        }
        val isClosed = verifyClosedDayAccess(state, old.createdAtMillis, managerPassword)
            .getOrElse { return Result.failure(it) }

        if (amount <= 0 || commission < 0) {
            return Result.failure(IllegalArgumentException("يرجى إدخال مبلغ وعمولة صالحين"))
        }

        val reason = if (isClosed) "تسوية يومية مقفلة - تعديل عملية محفظة" else "عكس لتعديل عملية محفظة"
        var workingState = reverseWalletImpact(state, old, reason).getOrElse { return Result.failure(it) }

        val wallet = workingState.wallets.firstOrNull { it.id == walletId }
            ?: return Result.failure(IllegalArgumentException("المحفظة غير موجودة"))
        val lines = mutableListOf<JournalLine>()
        val deltaWalletBalance: Double
        when (type) {
            WalletTxType.CHARGE_SALE, WalletTxType.WALLET_TRANSFER -> {
                if (wallet.balance < amount) {
                    return Result.failure(IllegalArgumentException("رصيد محفظة (${wallet.name}) غير كافٍ للعملية"))
                }
                lines.add(JournalLine(ChartOfAccounts.VAULT_WALLETS, amount + commission, 0.0, "تحصيل ${type.label} بعد التعديل"))
                lines.add(JournalLine(ChartOfAccounts.DIGITAL_WALLETS, 0.0, amount, "خصم من ${wallet.name} بعد التعديل"))
                if (commission > 0) lines.add(JournalLine(ChartOfAccounts.REV_WALLET_COMM, 0.0, commission, "عمولة بعد التعديل"))
                deltaWalletBalance = -amount
            }
            WalletTxType.WALLET_WITHDRAW -> {
                if (commission >= amount) {
                    return Result.failure(IllegalArgumentException("العمولة يجب أن تكون أقل من مبلغ السحب"))
                }
                lines.add(JournalLine(ChartOfAccounts.DIGITAL_WALLETS, amount, 0.0, "تحويل إلى ${wallet.name} بعد التعديل"))
                lines.add(JournalLine(ChartOfAccounts.VAULT_WALLETS, 0.0, amount - commission, "صرف نقدي بعد التعديل"))
                if (commission > 0) lines.add(JournalLine(ChartOfAccounts.REV_WALLET_COMM, 0.0, commission, "عمولة سحب بعد التعديل"))
                deltaWalletBalance = amount
            }
        }

        val newJvId = Formatters.journalId(workingState.nextJournalSeq)
        workingState = postEntry(
            state = workingState,
            description = "${if (isClosed) "تسوية يومية مقفلة: " else ""}تعديل ${type.label} (${old.id})",
            reference = old.id,
            lines = lines
        ).getOrElse { return Result.failure(it) }

        val updatedWallets = workingState.wallets.map { w ->
            if (w.id == wallet.id) w.copy(balance = w.balance + deltaWalletBalance, operationsCount = w.operationsCount + 1) else w
        }
        val updatedTx = old.copy(
            walletId = wallet.id,
            walletName = wallet.name,
            type = type,
            amount = amount,
            commission = commission,
            referencePhone = referencePhone.trim(),
            journalEntryId = newJvId
        )
        workingState = workingState.copy(
            wallets = updatedWallets,
            walletTransactions = workingState.walletTransactions.map { if (it.id == txId) updatedTx else it }
        )
        workingState = appendAuditLog(
            state = workingState,
            entityType = "عملية رصيد ومحافظ",
            entityId = old.id,
            action = AuditAction.EDIT,
            beforeSummary = "${old.type.label} | ${Formatters.number(old.amount)} + عمولة ${Formatters.number(old.commission)}",
            afterSummary = "${updatedTx.type.label} | ${Formatters.number(updatedTx.amount)} + عمولة ${Formatters.number(updatedTx.commission)}",
            isClosedDay = isClosed,
            operatorEmail = operatorEmail
        )
        return Result.success(workingState)
    }

    fun deleteWalletTransaction(
        state: AppState,
        txId: String,
        managerPassword: String? = null,
        operatorEmail: String? = null
    ): Result<AppState> {
        val old = state.walletTransactions.firstOrNull { it.id == txId }
            ?: return Result.failure(IllegalArgumentException("العملية غير موجودة"))
        if (old.isCancelled) {
            return Result.failure(IllegalArgumentException("العملية ملغاة مسبقاً"))
        }
        val isClosed = verifyClosedDayAccess(state, old.createdAtMillis, managerPassword)
            .getOrElse { return Result.failure(it) }

        val reason = if (isClosed) "تسوية يومية مقفلة - إلغاء عملية محفظة" else "عكس لإلغاء عملية محفظة"
        var workingState = reverseWalletImpact(state, old, reason).getOrElse { return Result.failure(it) }

        workingState = workingState.copy(
            walletTransactions = workingState.walletTransactions.map {
                if (it.id == txId) it.copy(isCancelled = true) else it
            }
        )
        workingState = appendAuditLog(
            state = workingState,
            entityType = "عملية رصيد ومحافظ",
            entityId = old.id,
            action = AuditAction.DELETE,
            beforeSummary = "${old.type.label} (${old.walletName}) | ${Formatters.number(old.amount)}",
            afterSummary = "عملية ملغاة محفوظة بالسجل (دون إعادة استخدام الرقم)",
            isClosedDay = isClosed,
            operatorEmail = operatorEmail
        )
        return Result.success(workingState)
    }

    // ==================== 5. Print Vault (1015) & Print Operations ====================

    fun addPrintVaultOpeningBalance(
        state: AppState,
        amount: Double,
        note: String = ""
    ): Result<AppState> {
        if (amount <= 0) {
            return Result.failure(IllegalArgumentException("المبلغ يجب أن يكون أكبر من صفر"))
        }
        return postEntry(
            state = state,
            description = "رصيد افتتاحي / دعم رأس مال لصندوق الطباعة (1015)${if (note.isNotBlank()) " - $note" else ""}",
            reference = "OPEN-PRINT",
            lines = listOf(
                JournalLine(ChartOfAccounts.VAULT_PRINT, amount, 0.0, "تغذية افتتاحية لصندوق الطباعة 1015"),
                JournalLine(ChartOfAccounts.CAPITAL, 0.0, amount, "زيادة رأس المال لصندوق الطباعة")
            )
        )
    }

    fun recordPrintOperation(
        state: AppState,
        printType: String,
        quantity: Int,
        unitPrice: Double,
        vaultCode: String = ChartOfAccounts.VAULT_PRINT,
        note: String = ""
    ): Result<AppState> {
        if (printType.isBlank()) {
            return Result.failure(IllegalArgumentException("يرجى تحديد نوع الطباعة"))
        }
        if (quantity <= 0 || unitPrice <= 0) {
            return Result.failure(IllegalArgumentException("العدد وسعر الوحدة يجب أن يكونا أكبر من صفر"))
        }
        val total = quantity * unitPrice
        val opId = "PRT-${state.nextPrintSeq}"
        val jvId = Formatters.journalId(state.nextJournalSeq)
        val afterEntry = postEntry(
            state = state,
            description = "عملية طباعة $opId: ${printType.trim()} × $quantity",
            reference = opId,
            lines = listOf(
                JournalLine(vaultCode, total, 0.0, "تحصيل ${printType.trim()} ($opId)"),
                JournalLine(ChartOfAccounts.REV_PRINTING, 0.0, total, "إيراد طباعة وتصوير ($opId)")
            )
        ).getOrElse { return Result.failure(it) }

        val op = PrintOperation(
            id = opId,
            printType = printType.trim(),
            quantity = quantity,
            unitPrice = unitPrice,
            vaultCode = vaultCode,
            note = note.trim(),
            createdAtMillis = System.currentTimeMillis(),
            journalEntryId = jvId,
            isCancelled = false
        )
        return Result.success(
            afterEntry.copy(
                printOperations = listOf(op) + afterEntry.printOperations,
                nextPrintSeq = afterEntry.nextPrintSeq + 1
            )
        )
    }

    fun editPrintOperation(
        state: AppState,
        opId: String,
        printType: String,
        quantity: Int,
        unitPrice: Double,
        vaultCode: String,
        note: String,
        managerPassword: String? = null,
        operatorEmail: String? = null
    ): Result<AppState> {
        val old = state.printOperations.firstOrNull { it.id == opId }
            ?: return Result.failure(IllegalArgumentException("عملية الطباعة غير موجودة"))
        if (old.isCancelled) {
            return Result.failure(IllegalArgumentException("لا يمكن تعديل عملية طباعة ملغاة"))
        }
        val isClosed = verifyClosedDayAccess(state, old.createdAtMillis, managerPassword)
            .getOrElse { return Result.failure(it) }

        if (printType.isBlank() || quantity <= 0 || unitPrice <= 0) {
            return Result.failure(IllegalArgumentException("يرجى إدخال النوع والعدد والسعر بشكل صحيح"))
        }

        val reason = if (isClosed) "تسوية يومية مقفلة - تعديل طباعة" else "عكس لتعديل عملية طباعة"
        var (workingState, _) = reverseEntriesByReferenceOrId(
            state = state,
            reference = old.id,
            primaryJournalId = old.journalEntryId,
            reasonPrefix = reason
        )

        val newTotal = quantity * unitPrice
        val newJvId = Formatters.journalId(workingState.nextJournalSeq)
        workingState = postEntry(
            state = workingState,
            description = "${if (isClosed) "تسوية يومية مقفلة: " else ""}تعديل عملية طباعة ${old.id}: ${printType.trim()} × $quantity",
            reference = old.id,
            lines = listOf(
                JournalLine(vaultCode, newTotal, 0.0, "تحصيل ${printType.trim()} (${old.id})"),
                JournalLine(ChartOfAccounts.REV_PRINTING, 0.0, newTotal, "إيراد طباعة (${old.id})")
            )
        ).getOrElse { return Result.failure(it) }

        val updatedOp = old.copy(
            printType = printType.trim(),
            quantity = quantity,
            unitPrice = unitPrice,
            vaultCode = vaultCode,
            note = note.trim(),
            journalEntryId = newJvId
        )
        workingState = workingState.copy(
            printOperations = workingState.printOperations.map { if (it.id == opId) updatedOp else it }
        )
        workingState = appendAuditLog(
            state = workingState,
            entityType = "عملية طباعة",
            entityId = old.id,
            action = AuditAction.EDIT,
            beforeSummary = "${old.printType} × ${old.quantity} = ${Formatters.number(old.totalAmount)}",
            afterSummary = "${updatedOp.printType} × ${updatedOp.quantity} = ${Formatters.number(updatedOp.totalAmount)}",
            isClosedDay = isClosed,
            operatorEmail = operatorEmail
        )
        return Result.success(workingState)
    }

    fun deletePrintOperation(
        state: AppState,
        opId: String,
        managerPassword: String? = null,
        operatorEmail: String? = null
    ): Result<AppState> {
        val old = state.printOperations.firstOrNull { it.id == opId }
            ?: return Result.failure(IllegalArgumentException("عملية الطباعة غير موجودة"))
        if (old.isCancelled) {
            return Result.failure(IllegalArgumentException("العملية ملغاة مسبقاً"))
        }
        val isClosed = verifyClosedDayAccess(state, old.createdAtMillis, managerPassword)
            .getOrElse { return Result.failure(it) }

        val reason = if (isClosed) "تسوية يومية مقفلة - إلغاء عملية طباعة" else "عكس لإلغاء عملية طباعة"
        var (workingState, _) = reverseEntriesByReferenceOrId(
            state = state,
            reference = old.id,
            primaryJournalId = old.journalEntryId,
            reasonPrefix = reason
        )

        workingState = workingState.copy(
            printOperations = workingState.printOperations.map {
                if (it.id == opId) it.copy(isCancelled = true) else it
            }
        )
        workingState = appendAuditLog(
            state = workingState,
            entityType = "عملية طباعة",
            entityId = old.id,
            action = AuditAction.DELETE,
            beforeSummary = "${old.printType} × ${old.quantity} = ${Formatters.number(old.totalAmount)}",
            afterSummary = "عملية طباعة ملغاة محفوظة بالسجل (دون إعادة استخدام الرقم)",
            isClosedDay = isClosed,
            operatorEmail = operatorEmail
        )
        return Result.success(workingState)
    }

    // ==================== 6. Vault Transfers & Daily Closing ====================

    fun transferBetweenVaults(
        state: AppState,
        fromCode: String,
        toCode: String,
        amount: Double,
        note: String
    ): Result<AppState> {
        if (fromCode == toCode) {
            return Result.failure(IllegalArgumentException("يرجى اختيار صندوقين مختلفين للتحويل"))
        }
        if (amount <= 0) {
            return Result.failure(IllegalArgumentException("مبلغ التحويل يجب أن يكون أكبر من صفر"))
        }
        val fromName = ChartOfAccounts.find(fromCode).name
        val toName = ChartOfAccounts.find(toCode).name
        return postEntry(
            state = state,
            description = "تحويل داخلي من $fromName ($fromCode) إلى $toName ($toCode)${if (note.isNotBlank()) ": $note" else ""}",
            reference = "TRF-${System.currentTimeMillis() % 100000}",
            lines = listOf(
                JournalLine(toCode, amount, 0.0, "تغذية من $fromCode"),
                JournalLine(fromCode, 0.0, amount, "تحويل إلى $toCode")
            )
        )
    }

    fun closeDailyShift(
        state: AppState,
        countedByVault: Map<String, Double>,
        transferPositiveToMain: Boolean
    ): Result<AppState> {
        val now = System.currentTimeMillis()
        val closingId = Formatters.closingId(now, state.nextClosingSeq)

        val vaultLines = ChartOfAccounts.vaultCodes.map { code ->
            val acc = ChartOfAccounts.find(code)
            val expected = getAccountBalance(state.journalEntries, code)
            val counted = countedByVault[code] ?: expected
            if (counted < 0) {
                return Result.failure(IllegalArgumentException("الجرد الفعلي لصندوق ${acc.name} لا يمكن أن يكون سالباً"))
            }
            ClosingVaultLine(
                accountCode = code,
                accountName = acc.name,
                expectedAmount = expected,
                countedAmount = counted
            )
        }

        var workingState = state
        val varianceLines = mutableListOf<JournalLine>()
        for (line in vaultLines) {
            val diff = line.difference
            if (diff > 0.005) {
                varianceLines.add(JournalLine(line.accountCode, diff, 0.0, "زيادة جرد صندوق ${line.accountCode}"))
                varianceLines.add(JournalLine(ChartOfAccounts.REV_SURPLUS, 0.0, diff, "فائض إقفال صندوق ${line.accountCode}"))
            } else if (diff < -0.005) {
                val shortage = abs(diff)
                varianceLines.add(JournalLine(ChartOfAccounts.EXP_SHORTAGE, shortage, 0.0, "عجز إقفال صندوق ${line.accountCode}"))
                varianceLines.add(JournalLine(line.accountCode, 0.0, shortage, "تسوية عجز صندوق ${line.accountCode}"))
            }
        }
        if (varianceLines.isNotEmpty()) {
            workingState = postEntry(
                state = workingState,
                description = "تسوية فروقات جرد الصناديق عند الإقفال $closingId",
                reference = closingId,
                lines = varianceLines
            ).getOrElse { return Result.failure(it) }
        }

        if (transferPositiveToMain) {
            val transferLines = mutableListOf<JournalLine>()
            var totalToMain = 0.0
            for (line in vaultLines) {
                if (line.countedAmount > 0.005) {
                    totalToMain += line.countedAmount
                    transferLines.add(JournalLine(line.accountCode, 0.0, line.countedAmount, "ترحيل إقفال إلى 1010"))
                }
            }
            if (totalToMain > 0.005) {
                transferLines.add(0, JournalLine(ChartOfAccounts.MAIN_TREASURY, totalToMain, 0.0, "ترحيل أرصدة الصناديق الإيجابية $closingId"))
                workingState = postEntry(
                    state = workingState,
                    description = "ترحيل أرصدة الصناديق إلى الخزينة الرئيسية (1010) - $closingId",
                    reference = closingId,
                    lines = transferLines
                ).getOrElse { return Result.failure(it) }
            }
        }

        val kpis = computeKpis(workingState)
        val report = ClosingReport(
            id = closingId,
            createdAtMillis = now,
            operatorEmail = workingState.session.email.ifBlank { "الوضع المحلي (بدون إنترنت)" },
            vaultLines = vaultLines,
            transferredToMainTreasury = transferPositiveToMain,
            repairAndProgRevenue = kpis.repairRevenue + kpis.programmingRevenue,
            accessoriesSales = kpis.accessoriesSales,
            walletCommissions = kpis.walletCommissions,
            operatingExpenses = kpis.operatingExpenses,
            toolsExpenses = kpis.toolsExpenses,
            totalCounted = vaultLines.sumOf { it.countedAmount },
            netProfit = kpis.netProfit,
            printRevenue = kpis.printRevenue
        )

        return Result.success(
            workingState.copy(
                closingReports = listOf(report) + workingState.closingReports,
                nextClosingSeq = workingState.nextClosingSeq + 1
            )
        )
    }

    // ==================== 7. Stocktake ====================

    fun commitStocktake(state: AppState, actualCounts: Map<String, Int>): Result<AppState> {
        var varianceValue = 0.0
        val updatedItems = state.inventoryItems.map { item ->
            val actual = actualCounts[item.id] ?: item.quantity
            if (actual < 0) {
                return Result.failure(IllegalArgumentException("الكمية الفعلية لـ (${item.name}) لا يمكن أن تكون سالبة"))
            }
            varianceValue += (actual - item.quantity) * item.costPrice
            item.copy(quantity = actual)
        }

        var workingState = state.copy(inventoryItems = updatedItems)
        if (abs(varianceValue) > 0.01) {
            val lines = if (varianceValue > 0) {
                listOf(
                    JournalLine(ChartOfAccounts.INVENTORY, varianceValue, 0.0, "تسوية زيادة جرد المخزون"),
                    JournalLine(ChartOfAccounts.REV_SURPLUS, 0.0, varianceValue, "فروقات جرد مخزون إيجابية")
                )
            } else {
                val shortage = abs(varianceValue)
                listOf(
                    JournalLine(ChartOfAccounts.EXP_SHORTAGE, shortage, 0.0, "عجز وتلف جرد المخزون"),
                    JournalLine(ChartOfAccounts.INVENTORY, 0.0, shortage, "تخفيض المخزون بعجز الجرد")
                )
            }
            workingState = postEntry(
                state = workingState,
                description = "اعتماد جلسة جرد المخزون وتعديل قيمة المخزون",
                reference = "STK-${Formatters.compactDate(System.currentTimeMillis())}",
                lines = lines
            ).getOrElse { return Result.failure(it) }
        }
        return Result.success(workingState)
    }

    // ==================== 8. Tools & Operating Expenses ====================

    fun renewToolSubscription(
        state: AppState,
        toolId: String,
        newExpiryDate: String,
        fee: Double,
        vaultCode: String
    ): Result<AppState> {
        val tool = state.tools.firstOrNull { it.id == toolId }
            ?: return Result.failure(IllegalArgumentException("الأداة غير موجودة"))
        if (fee <= 0 || newExpiryDate.isBlank()) {
            return Result.failure(IllegalArgumentException("يرجى إدخال قيمة التجديد وتاريخ الانتهاء"))
        }
        val afterEntry = postEntry(
            state = state,
            description = "تجديد اشتراك أداة ${tool.name} حتى $newExpiryDate",
            reference = "TOOL-${tool.id}",
            lines = listOf(
                JournalLine(ChartOfAccounts.EXP_TOOLS, fee, 0.0, "تجديد اشتراك ${tool.name}"),
                JournalLine(vaultCode, 0.0, fee, "سداد تجديد ${tool.name}")
            )
        ).getOrElse { return Result.failure(it) }

        val updatedTools = afterEntry.tools.map {
            if (it.id == toolId) it.copy(expiryDateText = newExpiryDate.trim(), annualFee = fee, isActive = true) else it
        }
        return Result.success(afterEntry.copy(tools = updatedTools))
    }

    fun addToolSubscription(
        state: AppState,
        name: String,
        type: String,
        annualFee: Double,
        expiryDateText: String,
        vaultCode: String
    ): Result<AppState> {
        if (name.isBlank() || expiryDateText.isBlank() || annualFee <= 0) {
            return Result.failure(IllegalArgumentException("يرجى إدخال اسم الأداة والتكلفة وتاريخ الانتهاء"))
        }
        val tool = ToolSubscription(
            id = "tool_${System.currentTimeMillis()}",
            name = name.trim(),
            type = type.trim().ifBlank { "أداة برمجة وصيانة" },
            annualFee = annualFee,
            expiryDateText = expiryDateText.trim(),
            isActive = true
        )
        val afterEntry = postEntry(
            state = state,
            description = "اشتراك أداة جديدة: ${tool.name}",
            reference = "TOOL-NEW",
            lines = listOf(
                JournalLine(ChartOfAccounts.EXP_TOOLS, annualFee, 0.0, "شراء/اشتراك ${tool.name}"),
                JournalLine(vaultCode, 0.0, annualFee, "سداد اشتراك ${tool.name}")
            )
        ).getOrElse { return Result.failure(it) }
        return Result.success(afterEntry.copy(tools = listOf(tool) + afterEntry.tools))
    }

    fun addOperatingExpense(
        state: AppState,
        category: String,
        description: String,
        amount: Double,
        vaultCode: String = ChartOfAccounts.VAULT_EXPENSES
    ): Result<AppState> {
        if (description.isBlank() || amount <= 0) {
            return Result.failure(IllegalArgumentException("يرجى إدخال وصف المصروف والمبلغ"))
        }
        val expId = "EXP-${101 + state.operatingExpenses.size}"
        val jvId = Formatters.journalId(state.nextJournalSeq)
        val exp = OperatingExpense(
            id = expId,
            category = category.ifBlank { "مصروف عام" },
            description = description.trim(),
            amount = amount,
            vaultCode = vaultCode,
            createdAtMillis = System.currentTimeMillis(),
            journalEntryId = jvId,
            isCancelled = false
        )
        val afterEntry = postEntry(
            state = state,
            description = "مصروف تشغيلي (${exp.category}): ${exp.description}",
            reference = exp.id,
            lines = listOf(
                JournalLine(ChartOfAccounts.EXP_OPERATING, amount, 0.0, exp.description),
                JournalLine(vaultCode, 0.0, amount, "صرف من ${ChartOfAccounts.find(vaultCode).name}")
            )
        ).getOrElse { return Result.failure(it) }
        return Result.success(afterEntry.copy(operatingExpenses = listOf(exp) + afterEntry.operatingExpenses))
    }

    fun editOperatingExpense(
        state: AppState,
        expenseId: String,
        category: String,
        description: String,
        amount: Double,
        vaultCode: String,
        managerPassword: String? = null,
        operatorEmail: String? = null
    ): Result<AppState> {
        val old = state.operatingExpenses.firstOrNull { it.id == expenseId }
            ?: return Result.failure(IllegalArgumentException("المصروف غير موجود"))
        if (old.isCancelled) {
            return Result.failure(IllegalArgumentException("لا يمكن تعديل مصروف ملغي"))
        }
        val isClosed = verifyClosedDayAccess(state, old.createdAtMillis, managerPassword)
            .getOrElse { return Result.failure(it) }
        if (description.isBlank() || amount <= 0) {
            return Result.failure(IllegalArgumentException("يرجى إدخال وصف المصروف والمبلغ"))
        }

        val reason = if (isClosed) "تسوية يومية مقفلة - تعديل مصروف" else "عكس لتعديل مصروف تشغيلي"
        var (workingState, _) = reverseEntriesByReferenceOrId(
            state = state,
            reference = old.id,
            primaryJournalId = old.journalEntryId,
            reasonPrefix = reason
        )

        val resolvedCat = category.ifBlank { "مصروف عام" }
        val newJvId = Formatters.journalId(workingState.nextJournalSeq)
        workingState = postEntry(
            state = workingState,
            description = "${if (isClosed) "تسوية يومية مقفلة: " else ""}مصروف تشغيلي ($resolvedCat): ${description.trim()} (${old.id})",
            reference = old.id,
            lines = listOf(
                JournalLine(ChartOfAccounts.EXP_OPERATING, amount, 0.0, description.trim()),
                JournalLine(vaultCode, 0.0, amount, "صرف من ${ChartOfAccounts.find(vaultCode).name}")
            )
        ).getOrElse { return Result.failure(it) }

        val updatedExp = old.copy(
            category = resolvedCat,
            description = description.trim(),
            amount = amount,
            vaultCode = vaultCode,
            journalEntryId = newJvId
        )
        workingState = workingState.copy(
            operatingExpenses = workingState.operatingExpenses.map { if (it.id == expenseId) updatedExp else it }
        )
        workingState = appendAuditLog(
            state = workingState,
            entityType = "مصروف تشغيلي",
            entityId = old.id,
            action = AuditAction.EDIT,
            beforeSummary = "${old.category}: ${old.description} | ${Formatters.number(old.amount)} (${old.vaultCode})",
            afterSummary = "${updatedExp.category}: ${updatedExp.description} | ${Formatters.number(updatedExp.amount)} (${updatedExp.vaultCode})",
            isClosedDay = isClosed,
            operatorEmail = operatorEmail
        )
        return Result.success(workingState)
    }

    fun deleteOperatingExpense(
        state: AppState,
        expenseId: String,
        managerPassword: String? = null,
        operatorEmail: String? = null
    ): Result<AppState> {
        val old = state.operatingExpenses.firstOrNull { it.id == expenseId }
            ?: return Result.failure(IllegalArgumentException("المصروف غير موجود"))
        if (old.isCancelled) {
            return Result.failure(IllegalArgumentException("المصروف ملغي مسبقاً"))
        }
        val isClosed = verifyClosedDayAccess(state, old.createdAtMillis, managerPassword)
            .getOrElse { return Result.failure(it) }

        val reason = if (isClosed) "تسوية يومية مقفلة - إلغاء مصروف" else "عكس لإلغاء مصروف تشغيلي"
        var (workingState, _) = reverseEntriesByReferenceOrId(
            state = state,
            reference = old.id,
            primaryJournalId = old.journalEntryId,
            reasonPrefix = reason
        )

        workingState = workingState.copy(
            operatingExpenses = workingState.operatingExpenses.map {
                if (it.id == expenseId) it.copy(isCancelled = true) else it
            }
        )
        workingState = appendAuditLog(
            state = workingState,
            entityType = "مصروف تشغيلي",
            entityId = old.id,
            action = AuditAction.DELETE,
            beforeSummary = "${old.category}: ${old.description} | ${Formatters.number(old.amount)}",
            afterSummary = "مصروف ملغي محفوظ بالسجل (دون إعادة استخدام الرقم)",
            isClosedDay = isClosed,
            operatorEmail = operatorEmail
        )
        return Result.success(workingState)
    }

    // ==================== 9. Fixed Assets & Party Vouchers ====================

    fun addFixedAsset(
        state: AppState,
        name: String,
        cost: Double,
        monthlyDepreciation: Double,
        vaultCode: String
    ): Result<AppState> {
        if (name.isBlank() || cost <= 0 || monthlyDepreciation < 0) {
            return Result.failure(IllegalArgumentException("يرجى إدخال اسم الأصل وتكلفة الشراء"))
        }
        val asset = FixedAsset(
            id = "ast_${System.currentTimeMillis()}",
            name = name.trim(),
            purchaseCost = cost,
            accumulatedDepreciation = 0.0,
            monthlyDepreciation = monthlyDepreciation,
            purchasedAtText = Formatters.dateOnly(System.currentTimeMillis())
        )
        val afterEntry = postEntry(
            state = state,
            description = "شراء أصل ثابت: ${asset.name}",
            reference = "AST-BUY",
            lines = listOf(
                JournalLine(ChartOfAccounts.FIXED_ASSETS, cost, 0.0, asset.name),
                JournalLine(vaultCode, 0.0, cost, "سداد قيمة أصل ثابت")
            )
        ).getOrElse { return Result.failure(it) }
        return Result.success(afterEntry.copy(fixedAssets = listOf(asset) + afterEntry.fixedAssets))
    }

    fun postMonthlyDepreciation(state: AppState, assetId: String? = null): Result<AppState> {
        val targets = if (assetId != null) {
            state.fixedAssets.filter { it.id == assetId }
        } else {
            state.fixedAssets
        }
        var totalDep = 0.0
        val updatedAssets = state.fixedAssets.map { asset ->
            if (targets.any { it.id == asset.id } && asset.bookValue > 0 && asset.monthlyDepreciation > 0) {
                val dep = minOf(asset.monthlyDepreciation, asset.bookValue)
                totalDep += dep
                asset.copy(accumulatedDepreciation = asset.accumulatedDepreciation + dep)
            } else asset
        }
        if (totalDep <= 0) {
            return Result.failure(IllegalArgumentException("لا يوجد إهلاك مستحق للترحيل"))
        }
        val afterEntry = postEntry(
            state = state.copy(fixedAssets = updatedAssets),
            description = "ترحيل إهلاك شهري للأصول الثابتة",
            reference = "DEP-${Formatters.compactDate(System.currentTimeMillis())}",
            lines = listOf(
                JournalLine(ChartOfAccounts.EXP_DEPRECIATION, totalDep, 0.0, "مصروف إهلاك الأصول الثابتة"),
                JournalLine(ChartOfAccounts.ACCUM_DEPRECIATION, 0.0, totalDep, "مجمع إهلاك الأصول الثابتة")
            )
        ).getOrElse { return Result.failure(it) }
        return Result.success(afterEntry)
    }

    fun recordPartyVoucher(
        state: AppState,
        partyId: String,
        amount: Double,
        vaultCode: String,
        note: String
    ): Result<AppState> {
        val party = state.parties.firstOrNull { it.id == partyId }
            ?: return Result.failure(IllegalArgumentException("الطرف غير موجود"))
        if (amount <= 0) {
            return Result.failure(IllegalArgumentException("المبلغ يجب أن يكون أكبر من صفر"))
        }

        val isCustomer = party.type == PartyType.CUSTOMER
        val voucherType = if (isCustomer) VoucherType.RECEIPT else VoucherType.PAYMENT
        val voucherId = "VCH-${1001 + state.partyVouchers.size}"
        val jvId = Formatters.journalId(state.nextJournalSeq)

        val lines = if (isCustomer) {
            listOf(
                JournalLine(vaultCode, amount, 0.0, "سند قبض من العميل ${party.name}"),
                JournalLine(ChartOfAccounts.CUSTOMERS_AR, 0.0, amount, "سداد ذمة العميل ${party.name}")
            )
        } else {
            listOf(
                JournalLine(ChartOfAccounts.SUPPLIERS_AP, amount, 0.0, "سند صرف للمورد ${party.name}"),
                JournalLine(vaultCode, 0.0, amount, "دفع مستحقات المورد ${party.name}")
            )
        }

        val updatedParties = state.parties.map {
            if (it.id == partyId) it.copy(balance = it.balance - amount) else it
        }
        val afterEntry = postEntry(
            state = state.copy(parties = updatedParties),
            description = "${voucherType.label} $voucherId - ${party.name}${if (note.isNotBlank()) " ($note)" else ""}",
            reference = voucherId,
            lines = lines
        ).getOrElse { return Result.failure(it) }

        val voucher = PartyVoucher(
            id = voucherId,
            partyId = party.id,
            partyName = party.name,
            type = voucherType,
            amount = amount,
            vaultCode = vaultCode,
            note = note.trim(),
            createdAtMillis = System.currentTimeMillis(),
            journalEntryId = jvId,
            isCancelled = false
        )
        return Result.success(afterEntry.copy(partyVouchers = listOf(voucher) + afterEntry.partyVouchers))
    }

    fun editPartyVoucher(
        state: AppState,
        voucherId: String,
        amount: Double,
        vaultCode: String,
        note: String,
        managerPassword: String? = null,
        operatorEmail: String? = null
    ): Result<AppState> {
        val old = state.partyVouchers.firstOrNull { it.id == voucherId }
            ?: return Result.failure(IllegalArgumentException("السند غير موجود"))
        if (old.isCancelled) {
            return Result.failure(IllegalArgumentException("لا يمكن تعديل سند ملغي"))
        }
        val isClosed = verifyClosedDayAccess(state, old.createdAtMillis, managerPassword)
            .getOrElse { return Result.failure(it) }
        if (amount <= 0) {
            return Result.failure(IllegalArgumentException("المبلغ يجب أن يكون أكبر من صفر"))
        }

        // Restore old party balance & reverse old JV
        val restoredParties = state.parties.map {
            if (it.id == old.partyId) it.copy(balance = it.balance + old.amount) else it
        }
        val reason = if (isClosed) "تسوية يومية مقفلة - تعديل سند طرف" else "عكس لتعديل سند قبض/صرف"
        var (workingState, _) = reverseEntriesByReferenceOrId(
            state = state.copy(parties = restoredParties),
            reference = old.id,
            primaryJournalId = old.journalEntryId,
            reasonPrefix = reason
        )

        val party = workingState.parties.firstOrNull { it.id == old.partyId }
            ?: return Result.failure(IllegalArgumentException("الطرف المرتبط غير موجود"))
        val isCustomer = party.type == PartyType.CUSTOMER
        val lines = if (isCustomer) {
            listOf(
                JournalLine(vaultCode, amount, 0.0, "سند قبض ${old.id} بعد التعديل - ${party.name}"),
                JournalLine(ChartOfAccounts.CUSTOMERS_AR, 0.0, amount, "سداد ذمة العميل ${party.name}")
            )
        } else {
            listOf(
                JournalLine(ChartOfAccounts.SUPPLIERS_AP, amount, 0.0, "سند صرف ${old.id} بعد التعديل - ${party.name}"),
                JournalLine(vaultCode, 0.0, amount, "دفع مستحقات المورد ${party.name}")
            )
        }
        val updatedParties = workingState.parties.map {
            if (it.id == party.id) it.copy(balance = it.balance - amount) else it
        }
        val newJvId = Formatters.journalId(workingState.nextJournalSeq)
        workingState = postEntry(
            state = workingState.copy(parties = updatedParties),
            description = "${if (isClosed) "تسوية يومية مقفلة: " else ""}تعديل ${old.type.label} ${old.id} - ${party.name}",
            reference = old.id,
            lines = lines
        ).getOrElse { return Result.failure(it) }

        val updatedVoucher = old.copy(
            amount = amount,
            vaultCode = vaultCode,
            note = note.trim(),
            journalEntryId = newJvId
        )
        workingState = workingState.copy(
            partyVouchers = workingState.partyVouchers.map { if (it.id == voucherId) updatedVoucher else it }
        )
        workingState = appendAuditLog(
            state = workingState,
            entityType = old.type.label,
            entityId = old.id,
            action = AuditAction.EDIT,
            beforeSummary = "${old.partyName} | ${Formatters.number(old.amount)} (${old.vaultCode})",
            afterSummary = "${updatedVoucher.partyName} | ${Formatters.number(updatedVoucher.amount)} (${updatedVoucher.vaultCode})",
            isClosedDay = isClosed,
            operatorEmail = operatorEmail
        )
        return Result.success(workingState)
    }

    fun deletePartyVoucher(
        state: AppState,
        voucherId: String,
        managerPassword: String? = null,
        operatorEmail: String? = null
    ): Result<AppState> {
        val old = state.partyVouchers.firstOrNull { it.id == voucherId }
            ?: return Result.failure(IllegalArgumentException("السند غير موجود"))
        if (old.isCancelled) {
            return Result.failure(IllegalArgumentException("السند ملغي مسبقاً"))
        }
        val isClosed = verifyClosedDayAccess(state, old.createdAtMillis, managerPassword)
            .getOrElse { return Result.failure(it) }

        val restoredParties = state.parties.map {
            if (it.id == old.partyId) it.copy(balance = it.balance + old.amount) else it
        }
        val reason = if (isClosed) "تسوية يومية مقفلة - إلغاء سند طرف" else "عكس لإلغاء سند قبض/صرف"
        var (workingState, _) = reverseEntriesByReferenceOrId(
            state = state.copy(parties = restoredParties),
            reference = old.id,
            primaryJournalId = old.journalEntryId,
            reasonPrefix = reason
        )

        workingState = workingState.copy(
            partyVouchers = workingState.partyVouchers.map {
                if (it.id == voucherId) it.copy(isCancelled = true) else it
            }
        )
        workingState = appendAuditLog(
            state = workingState,
            entityType = old.type.label,
            entityId = old.id,
            action = AuditAction.DELETE,
            beforeSummary = "${old.partyName} | ${Formatters.number(old.amount)} (${old.vaultCode})",
            afterSummary = "سند ملغي محفوظ بالسجل (دون إعادة استخدام الرقم)",
            isClosedDay = isClosed,
            operatorEmail = operatorEmail
        )
        return Result.success(workingState)
    }

    fun addParty(state: AppState, name: String, phone: String, type: PartyType): Result<AppState> {
        if (name.isBlank()) return Result.failure(IllegalArgumentException("يرجى إدخال اسم العميل أو المورد"))
        val party = Party(
            id = "pty_${System.currentTimeMillis()}",
            name = name.trim(),
            phone = phone.trim(),
            type = type,
            balance = 0.0
        )
        return Result.success(state.copy(parties = listOf(party) + state.parties))
    }
}
