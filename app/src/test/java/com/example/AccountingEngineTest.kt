package com.example

import com.example.data.AccountingEngine
import com.example.data.SeedData
import com.example.model.*
import com.example.util.QrCodeGenerator
import org.junit.Assert.*
import org.junit.Test

class AccountingEngineTest {

    @Test
    fun seedDataBalancesInTrialBalanceAndBalanceSheet() {
        val state = SeedData.createInitialState()
        val tb = AccountingEngine.computeTrialBalance(state.journalEntries)
        val totalDr = tb.sumOf { it.totalDebit }
        val totalCr = tb.sumOf { it.totalCredit }
        assertEquals(totalDr, totalCr, 0.01)
        assertEquals(742_000.0, totalDr, 0.01)

        val bs = AccountingEngine.computeBalanceSheet(state)
        assertTrue("Balance sheet must balance", bs.isBalanced)
        assertEquals(bs.totalAssets, bs.totalLiabilitiesAndEquity, 0.01)
        assertEquals(625_000.0, bs.capital, 0.01)
        assertEquals(45_000.0, AccountingEngine.getAccountBalance(state.journalEntries, ChartOfAccounts.MAIN_TREASURY), 0.01)
        assertEquals(5_000.0, AccountingEngine.getAccountBalance(state.journalEntries, ChartOfAccounts.VAULT_PRINT), 0.01)
        val kpis = AccountingEngine.computeKpis(state)
        val vaultTotal = ChartOfAccounts.vaultCodes.sumOf {
            AccountingEngine.getVaultSummary(state.journalEntries, it).balance
        }
        assertEquals(vaultTotal, kpis.totalLiquidity, 0.01)
        assertEquals("الأصيل فون", state.shopSettings.shopName)
    }

    @Test
    fun editAndDeleteDeliveredRepairTicketReversesAndReappliesInventoryAndVault() {
        var state = SeedData.createInitialState()
        val screenItem = state.inventoryItems.first()
        val initialQty = screenItem.quantity
        val initial1012 = AccountingEngine.getAccountBalance(state.journalEntries, ChartOfAccounts.VAULT_REPAIR)

        state = AccountingEngine.createRepairTicket(
            state, RepairType.MAINTENANCE_4010, "أحمد", "777111222",
            "iPhone 13", "تبديل شاشة", "شاحن", 10_000.0, "1-2-3"
        ).getOrThrow()
        val ticketId = state.repairTickets.first().id
        val seqAfterCreate = state.nextTicketSeq

        state = AccountingEngine.addPartToTicket(
            state, ticketId, screenItem.id, "", 1, 0.0, 0.0
        ).getOrThrow()
        assertEquals(initialQty - 1, state.inventoryItems.first { it.id == screenItem.id }.quantity)

        state = AccountingEngine.deliverRepairTicket(state, ticketId).getOrThrow()
        val deliveredTotal = 10_000.0 + screenItem.sellPrice
        assertEquals(initial1012 + deliveredTotal, AccountingEngine.getAccountBalance(state.journalEntries, ChartOfAccounts.VAULT_REPAIR), 0.01)

        // Edit DELIVERED ticket: double part qty to 2, raise labor to 15,000, switch to PROGRAMMING_4015
        val newParts = listOf(
            TicketPart(screenItem.id, screenItem.name, 2, screenItem.costPrice, screenItem.sellPrice)
        )
        state = AccountingEngine.editRepairTicket(
            state = state,
            ticketId = ticketId,
            type = RepairType.PROGRAMMING_4015,
            customerName = "أحمد المعدل",
            customerPhone = "777111333",
            deviceModel = "iPhone 13 Pro",
            faultDescription = "شاشة + برمجة",
            accessories = "كفر",
            laborFee = 15_000.0,
            lockPattern = "1-4-7",
            status = TicketStatus.DELIVERED,
            parts = newParts,
            operatorEmail = "tester@shop.com"
        ).getOrThrow()

        assertEquals(initialQty - 2, state.inventoryItems.first { it.id == screenItem.id }.quantity)
        val editedTotal = 15_000.0 + (screenItem.sellPrice * 2)
        assertEquals(initial1012 + editedTotal, AccountingEngine.getAccountBalance(state.journalEntries, ChartOfAccounts.VAULT_REPAIR), 0.01)
        assertTrue(AccountingEngine.computeBalanceSheet(state).isBalanced)
        assertEquals(AuditAction.EDIT, state.auditLogs.first().action)
        assertEquals(ticketId, state.auditLogs.first().entityId)

        // Delete ticket: must restore inventory & reverse vault 1012, mark CANCELLED, preserve nextTicketSeq
        state = AccountingEngine.deleteRepairTicket(state, ticketId, operatorEmail = "tester@shop.com").getOrThrow()
        assertEquals(initialQty, state.inventoryItems.first { it.id == screenItem.id }.quantity)
        assertEquals(initial1012, AccountingEngine.getAccountBalance(state.journalEntries, ChartOfAccounts.VAULT_REPAIR), 0.01)
        assertEquals(TicketStatus.CANCELLED, state.repairTickets.first { it.id == ticketId }.status)
        assertEquals(seqAfterCreate, state.nextTicketSeq)
        assertEquals(AuditAction.DELETE, state.auditLogs.first().action)
        assertTrue(AccountingEngine.computeBalanceSheet(state).isBalanced)
    }

    @Test
    fun editAndDeletePosInvoiceUpdatesInventoryVaultAndCustomerDebt() {
        var state = SeedData.createInitialState()
        val item = state.inventoryItems.first()
        val customer = state.parties.first { it.type == PartyType.CUSTOMER }
        val initialQty = item.quantity
        val initialCustBal = customer.balance
        val initial1011 = AccountingEngine.getAccountBalance(state.journalEntries, ChartOfAccounts.VAULT_ACCESSORIES)

        // Cash invoice with 2 units
        state = AccountingEngine.checkoutPos(
            state, mapOf(item.id to 2), 0.0, PaymentMethod.CASH, null, "", ""
        ).getOrThrow()
        val invId = state.posInvoices.first().id
        val seqAfterCreate = state.nextInvoiceSeq
        assertEquals(initialQty - 2, state.inventoryItems.first { it.id == item.id }.quantity)
        assertEquals(initial1011 + (item.sellPrice * 2), AccountingEngine.getAccountBalance(state.journalEntries, ChartOfAccounts.VAULT_ACCESSORIES), 0.01)

        // Edit invoice: change to 3 units, discount 500, CREDIT to existing customer
        state = AccountingEngine.editPosInvoice(
            state = state,
            invoiceId = invId,
            newLinesInput = listOf(InvoiceLine(item.id, item.name, 3, item.sellPrice, item.costPrice)),
            discount = 500.0,
            paymentMethod = PaymentMethod.CREDIT,
            customerId = customer.id,
            newCustomerName = "",
            newCustomerPhone = ""
        ).getOrThrow()

        val expectedNet = (item.sellPrice * 3) - 500.0
        assertEquals(initialQty - 3, state.inventoryItems.first { it.id == item.id }.quantity)
        assertEquals(initial1011, AccountingEngine.getAccountBalance(state.journalEntries, ChartOfAccounts.VAULT_ACCESSORIES), 0.01)
        assertEquals(initialCustBal + expectedNet, state.parties.first { it.id == customer.id }.balance, 0.01)
        assertTrue(AccountingEngine.computeBalanceSheet(state).isBalanced)

        // Delete invoice: restores inventory & customer AR balance, marks CANCELLED, keeps sequence
        state = AccountingEngine.deletePosInvoice(state, invId).getOrThrow()
        assertEquals(initialQty, state.inventoryItems.first { it.id == item.id }.quantity)
        assertEquals(initialCustBal, state.parties.first { it.id == customer.id }.balance, 0.01)
        assertEquals(InvoiceStatus.CANCELLED, state.posInvoices.first { it.id == invId }.status)
        assertEquals(seqAfterCreate, state.nextInvoiceSeq)
        assertTrue(AccountingEngine.computeBalanceSheet(state).isBalanced)
    }

    @Test
    fun editAndDeletePurchaseInvoiceUpdatesInventorySupplierAndVault() {
        var state = SeedData.createInitialState()
        val item = state.inventoryItems.first()
        val supplier = state.parties.first { it.type == PartyType.SUPPLIER }
        val initialQty = item.quantity
        val initialSupBal = supplier.balance
        val initialMain = AccountingEngine.getAccountBalance(state.journalEntries, ChartOfAccounts.MAIN_TREASURY)

        state = AccountingEngine.supplyInventory(
            state, item.id, 4, 2_000.0, PaymentMethod.CREDIT, supplier.id, "", ChartOfAccounts.MAIN_TREASURY
        ).getOrThrow()
        val purId = state.purchaseInvoices.first().id
        val seqAfterCreate = state.nextPurchaseSeq
        assertEquals(initialQty + 4, state.inventoryItems.first { it.id == item.id }.quantity)
        assertEquals(initialSupBal + 8_000.0, state.parties.first { it.id == supplier.id }.balance, 0.01)

        // Edit purchase: 6 units @ 2,500 CASH from 1010
        state = AccountingEngine.editPurchaseInvoice(
            state = state,
            purchaseId = purId,
            newItemId = item.id,
            newQuantity = 6,
            newUnitCost = 2_500.0,
            newTotalIfLegacy = 0.0,
            newSummaryIfLegacy = "",
            paymentMethod = PaymentMethod.CASH,
            supplierId = supplier.id,
            newSupplierName = "",
            vaultCode = ChartOfAccounts.MAIN_TREASURY
        ).getOrThrow()

        assertEquals(initialQty + 6, state.inventoryItems.first { it.id == item.id }.quantity)
        assertEquals(initialSupBal, state.parties.first { it.id == supplier.id }.balance, 0.01)
        assertEquals(initialMain - 15_000.0, AccountingEngine.getAccountBalance(state.journalEntries, ChartOfAccounts.MAIN_TREASURY), 0.01)
        assertTrue(AccountingEngine.computeBalanceSheet(state).isBalanced)

        // Delete purchase: restores inventory & 1010, preserves sequence
        state = AccountingEngine.deletePurchaseInvoice(state, purId).getOrThrow()
        assertEquals(initialQty, state.inventoryItems.first { it.id == item.id }.quantity)
        assertEquals(initialMain, AccountingEngine.getAccountBalance(state.journalEntries, ChartOfAccounts.MAIN_TREASURY), 0.01)
        assertEquals(InvoiceStatus.CANCELLED, state.purchaseInvoices.first { it.id == purId }.status)
        assertEquals(seqAfterCreate, state.nextPurchaseSeq)
        assertTrue(AccountingEngine.computeBalanceSheet(state).isBalanced)
    }

    @Test
    fun editAndDeleteWalletExpenseAndPartyVoucherPreserveLedgerInvariant() {
        var state = SeedData.createInitialState()
        val wallet = state.wallets.first()
        val initialWalletBal = wallet.balance
        val initial1013 = AccountingEngine.getAccountBalance(state.journalEntries, ChartOfAccounts.VAULT_WALLETS)

        // Wallet op -> edit -> delete
        state = AccountingEngine.recordWalletOperation(
            state, wallet.id, WalletTxType.CHARGE_SALE, 5_000.0, 250.0, "777000999"
        ).getOrThrow()
        val wtxId = state.walletTransactions.first().id
        state = AccountingEngine.editWalletTransaction(
            state, wtxId, wallet.id, WalletTxType.WALLET_TRANSFER, 8_000.0, 400.0, "777888999"
        ).getOrThrow()
        assertEquals(initialWalletBal - 8_000.0, state.wallets.first { it.id == wallet.id }.balance, 0.01)
        assertEquals(initial1013 + 8_400.0, AccountingEngine.getAccountBalance(state.journalEntries, ChartOfAccounts.VAULT_WALLETS), 0.01)

        state = AccountingEngine.deleteWalletTransaction(state, wtxId).getOrThrow()
        assertEquals(initialWalletBal, state.wallets.first { it.id == wallet.id }.balance, 0.01)
        assertEquals(initial1013, AccountingEngine.getAccountBalance(state.journalEntries, ChartOfAccounts.VAULT_WALLETS), 0.01)
        assertTrue(state.walletTransactions.first { it.id == wtxId }.isCancelled)

        // Operating expense -> edit -> delete
        val initial1014 = AccountingEngine.getAccountBalance(state.journalEntries, ChartOfAccounts.VAULT_EXPENSES)
        state = AccountingEngine.addOperatingExpense(state, "أحبار", "حبر طابعة", 3_000.0, ChartOfAccounts.VAULT_EXPENSES).getOrThrow()
        val expId = state.operatingExpenses.first().id
        state = AccountingEngine.editOperatingExpense(state, expId, "أحبار", "طقم حبر كامل", 4_500.0, ChartOfAccounts.VAULT_EXPENSES).getOrThrow()
        assertEquals(initial1014 - 4_500.0, AccountingEngine.getAccountBalance(state.journalEntries, ChartOfAccounts.VAULT_EXPENSES), 0.01)
        state = AccountingEngine.deleteOperatingExpense(state, expId).getOrThrow()
        assertEquals(initial1014, AccountingEngine.getAccountBalance(state.journalEntries, ChartOfAccounts.VAULT_EXPENSES), 0.01)
        assertTrue(state.operatingExpenses.first { it.id == expId }.isCancelled)

        // Party voucher -> edit -> delete
        val cust = state.parties.first { it.type == PartyType.CUSTOMER }
        val initialCustBal = cust.balance
        val initialMain = AccountingEngine.getAccountBalance(state.journalEntries, ChartOfAccounts.MAIN_TREASURY)
        state = AccountingEngine.recordPartyVoucher(state, cust.id, 5_000.0, ChartOfAccounts.MAIN_TREASURY, "دفعة").getOrThrow()
        val vchId = state.partyVouchers.first().id
        state = AccountingEngine.editPartyVoucher(state, vchId, 7_000.0, ChartOfAccounts.MAIN_TREASURY, "دفعة معدلة").getOrThrow()
        assertEquals(initialCustBal - 7_000.0, state.parties.first { it.id == cust.id }.balance, 0.01)
        assertEquals(initialMain + 7_000.0, AccountingEngine.getAccountBalance(state.journalEntries, ChartOfAccounts.MAIN_TREASURY), 0.01)

        state = AccountingEngine.deletePartyVoucher(state, vchId).getOrThrow()
        assertEquals(initialCustBal, state.parties.first { it.id == cust.id }.balance, 0.01)
        assertEquals(initialMain, AccountingEngine.getAccountBalance(state.journalEntries, ChartOfAccounts.MAIN_TREASURY), 0.01)
        assertTrue(state.partyVouchers.first { it.id == vchId }.isCancelled)
        assertTrue(AccountingEngine.computeBalanceSheet(state).isBalanced)
    }

    @Test
    fun printVaultOperationsClosingAndClosedDayPasswordEnforcementWork() {
        var state = SeedData.createInitialState()
        val initial1015 = AccountingEngine.getAccountBalance(state.journalEntries, ChartOfAccounts.VAULT_PRINT)

        // 1. Opening balance & print operation
        state = AccountingEngine.addPrintVaultOpeningBalance(state, 10_000.0, "دعم أول المدة").getOrThrow()
        state = AccountingEngine.recordPrintOperation(state, "طباعة ملون", 10, 300.0, ChartOfAccounts.VAULT_PRINT, "عميل").getOrThrow()
        val prtId = state.printOperations.first().id
        assertEquals(initial1015 + 13_000.0, AccountingEngine.getAccountBalance(state.journalEntries, ChartOfAccounts.VAULT_PRINT), 0.01)
        assertEquals(3_000.0, AccountingEngine.computeKpis(state).printRevenue, 0.01)

        // Edit print operation before closing (no password needed)
        state = AccountingEngine.editPrintOperation(state, prtId, "طباعة ليزر", 12, 350.0, ChartOfAccounts.VAULT_PRINT, "محدث").getOrThrow()
        assertEquals(initial1015 + 14_200.0, AccountingEngine.getAccountBalance(state.journalEntries, ChartOfAccounts.VAULT_PRINT), 0.01)
        assertEquals(4_200.0, AccountingEngine.computeKpis(state).printRevenue, 0.01)

        // Transfer from 1015 to 1010
        state = AccountingEngine.transferBetweenVaults(state, ChartOfAccounts.VAULT_PRINT, ChartOfAccounts.MAIN_TREASURY, 2_000.0, "ترحيل").getOrThrow()
        assertEquals(initial1015 + 12_200.0, AccountingEngine.getAccountBalance(state.journalEntries, ChartOfAccounts.VAULT_PRINT), 0.01)

        // 2. Close daily shift including 1015
        val counted = ChartOfAccounts.vaultCodes.associateWith {
            AccountingEngine.getAccountBalance(state.journalEntries, it)
        }
        state = AccountingEngine.closeDailyShift(state, counted, false).getOrThrow()
        val report = state.closingReports.first()
        assertTrue(report.vaultLines.any { it.accountCode == ChartOfAccounts.VAULT_PRINT })
        assertEquals(4_200.0, report.printRevenue, 0.01)

        // 3. Closed-day guard: attempting edit or delete without password or with wrong password must FAIL
        val failNoPwd = AccountingEngine.editPrintOperation(state, prtId, "طباعة ليزر", 15, 350.0, ChartOfAccounts.VAULT_PRINT, "بدون سر", null)
        assertTrue(failNoPwd.isFailure)
        val failWrongPwd = AccountingEngine.deletePrintOperation(state, prtId, "9999")
        assertTrue(failWrongPwd.isFailure)

        // Custom shop settings & manager password update
        state = AccountingEngine.updateShopSettings(
            state,
            state.shopSettings.copy(shopName = "الأصيل فون الحديث", managerPassword = "7890")
        ).getOrThrow()
        assertEquals("الأصيل فون الحديث", state.shopSettings.shopName)

        // Correct password succeeds and marks isClosedDayAdjustment = true
        state = AccountingEngine.editPrintOperation(
            state, prtId, "طباعة ليزر", 10, 400.0, ChartOfAccounts.VAULT_PRINT, "تسوية مقفلة", "7890", "manager@shop.com"
        ).getOrThrow()
        assertEquals(4_000.0, AccountingEngine.computeKpis(state).printRevenue, 0.01)
        assertTrue(state.auditLogs.first().isClosedDayAdjustment)

        state = AccountingEngine.deletePrintOperation(state, prtId, "7890", "manager@shop.com").getOrThrow()
        assertTrue(state.printOperations.first { it.id == prtId }.isCancelled)
        assertEquals(0.0, AccountingEngine.computeKpis(state).printRevenue, 0.01)
        assertTrue(state.auditLogs.first().isClosedDayAdjustment)
        assertTrue(AccountingEngine.computeBalanceSheet(state).isBalanced)
    }

    @Test
    fun allBusinessOperationsPreserveBalanceSheetInvariant() {
        var state = SeedData.createInitialState()

        state = AccountingEngine.createRepairTicket(
            state, RepairType.PROGRAMMING_4015, "سالم", "777000111",
            "Samsung S23", "فك FRP", "شاحن", 10_000.0, "1-2-5-8-9"
        ).getOrThrow()
        val newTicketId = state.repairTickets.first().id
        state = AccountingEngine.deliverRepairTicket(state, newTicketId).getOrThrow()
        assertTrue(AccountingEngine.computeBalanceSheet(state).isBalanced)

        val item = state.inventoryItems.first()
        val initialQty = item.quantity
        state = AccountingEngine.checkoutPos(
            state, mapOf(item.id to 2), 1_000.0, PaymentMethod.CASH, null, "", ""
        ).getOrThrow()
        assertEquals(initialQty - 2, state.inventoryItems.first { it.id == item.id }.quantity)
        assertTrue(AccountingEngine.computeBalanceSheet(state).isBalanced)

        val invId = state.posInvoices.first().id
        state = AccountingEngine.returnPosInvoice(state, invId).getOrThrow()
        assertEquals(initialQty, state.inventoryItems.first { it.id == item.id }.quantity)
        assertTrue(AccountingEngine.computeBalanceSheet(state).isBalanced)

        val walletId = state.wallets.first().id
        state = AccountingEngine.recordWalletOperation(
            state, walletId, WalletTxType.CHARGE_SALE, 5_000.0, 250.0, "777999888"
        ).getOrThrow()
        assertTrue(AccountingEngine.computeBalanceSheet(state).isBalanced)

        val counted = mapOf(
            ChartOfAccounts.VAULT_ACCESSORIES to 39_500.0,
            ChartOfAccounts.VAULT_REPAIR to 45_000.0,
            ChartOfAccounts.VAULT_WALLETS to 20_250.0,
            ChartOfAccounts.VAULT_EXPENSES to 10_000.0,
            ChartOfAccounts.VAULT_PRINT to 5_000.0
        )
        state = AccountingEngine.closeDailyShift(state, counted, true).getOrThrow()
        assertEquals(1, state.closingReports.size)
        assertTrue(AccountingEngine.computeBalanceSheet(state).isBalanced)

        state = AccountingEngine.commitStocktake(state, mapOf(item.id to initialQty - 1)).getOrThrow()
        state = AccountingEngine.postMonthlyDepreciation(state, null).getOrThrow()
        assertTrue(AccountingEngine.computeBalanceSheet(state).isBalanced)

        val badEntry = AccountingEngine.postManualJournalEntry(
            state, "قيد غير متوازن", "TEST",
            listOf(
                JournalLine(ChartOfAccounts.EXP_OPERATING, 5000.0, 0.0),
                JournalLine(ChartOfAccounts.MAIN_TREASURY, 0.0, 4000.0)
            )
        )
        assertTrue(badEntry.isFailure)
    }

    @Test
    fun qrCodeMatrixGeneratesSquareGrid() {
        val matrix = QrCodeGenerator.encode("REC-2026-0001|iPhone 13 Pro Max|50000")
        assertTrue(matrix.isNotEmpty())
        assertEquals(matrix.size, matrix[0].size)
    }
}
