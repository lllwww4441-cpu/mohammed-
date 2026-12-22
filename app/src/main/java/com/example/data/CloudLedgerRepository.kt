package com.example.data

import android.content.Context
import com.example.R
import com.example.model.*
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.tasks.await

class CloudLedgerRepository(private val db: FirebaseFirestore) {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return Firebase.auth.currentUser?.uid
            ?: throw IllegalStateException("يجب تسجيل الدخول بحساب Google قبل المزامنة السحابية.")
    }

    fun observeCloudState(userId: String): Flow<Result<AppState?>> = flow {
        val uid = requireUserId()
        if (uid != userId) throw IllegalStateException("تبديل الحساب غير مصرح به")

        val userDocRef = db.collection("users").document(uid)
        val recordsColRef = userDocRef.collection("accounting_records")

        val combined = combine(
            userDocRef.snapshots(),
            recordsColRef.snapshots()
        ) { userSnap, recordsSnap ->
            if (!userSnap.exists()) {
                null
            } else {
                assembleState(userSnap, recordsSnap.documents)
            }
        }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val exToLog = firestoreError ?: (error as? Exception)
                if (exToLog != null && Firebase.auth.currentUser?.uid == uid) {
                    handleFirestoreError(exToLog, OperationType.LIST, "users/$uid/accounting_records")
                }
                emit(Result.failure<AppState?>(firestoreError ?: error))
            }

        combined.collect { state ->
            emit(Result.success(state))
        }
    }

    suspend fun loadCloudStateOnce(userId: String): Result<AppState?> {
        val path = "users/$userId/accounting_records"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "عدم تطابق المستخدم المسجل" }
            val userSnap = db.collection("users").document(uid).get().await()
            if (!userSnap.exists()) {
                return Result.success(null)
            }
            val recordsSnap = db.collection("users").document(uid)
                .collection("accounting_records").get().await()
            Result.success(assembleState(userSnap, recordsSnap.documents))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }

    suspend fun syncStateToCloud(
        state: AppState,
        email: String,
        displayName: String
    ): Result<Unit> {
        var currentPath = "users/${Firebase.auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val userDocRef = db.collection("users").document(uid)
            currentPath = userDocRef.path

            val userSnap = userDocRef.get().await()
            val existingDocs = db.collection("users").document(uid)
                .collection("accounting_records").get().await()
                .documents.associateBy { it.id }

            // Collect all write operations
            val ops = mutableListOf<(com.google.firebase.firestore.WriteBatch) -> Unit>()

            val shopMap = mapOf(
                "shopName" to state.shopSettings.shopName,
                "logoUri" to state.shopSettings.logoUri,
                "phone" to state.shopSettings.phone,
                "address" to state.shopSettings.address,
                "invoiceFooter" to state.shopSettings.invoiceFooter,
                "whatsappTemplate" to state.shopSettings.whatsappTemplate,
                "managerPassword" to state.shopSettings.managerPassword
            )

            if (!userSnap.exists()) {
                val createUserMap = mapOf(
                    "userId" to uid,
                    "email" to email.ifBlank { "user@gmail.com" },
                    "displayName" to displayName.ifBlank { state.shopSettings.shopName },
                    "nextJournalSeq" to state.nextJournalSeq,
                    "nextTicketSeq" to state.nextTicketSeq,
                    "nextInvoiceSeq" to state.nextInvoiceSeq,
                    "nextPurchaseSeq" to state.nextPurchaseSeq,
                    "nextClosingSeq" to state.nextClosingSeq,
                    "nextPrintSeq" to state.nextPrintSeq,
                    "nextAuditSeq" to state.nextAuditSeq,
                    "shopSettings" to shopMap,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                ops.add { batch -> batch.set(userDocRef, createUserMap) }
            } else {
                val updateUserMap = mapOf(
                    "email" to email.ifBlank { "user@gmail.com" },
                    "displayName" to displayName.ifBlank { state.shopSettings.shopName },
                    "nextJournalSeq" to state.nextJournalSeq,
                    "nextTicketSeq" to state.nextTicketSeq,
                    "nextInvoiceSeq" to state.nextInvoiceSeq,
                    "nextPurchaseSeq" to state.nextPurchaseSeq,
                    "nextClosingSeq" to state.nextClosingSeq,
                    "nextPrintSeq" to state.nextPrintSeq,
                    "nextAuditSeq" to state.nextAuditSeq,
                    "shopSettings" to shopMap,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                ops.add { batch -> batch.update(userDocRef, updateUserMap) }
            }

            val desiredRecords = flattenRecords(state)
            for ((docId, pair) in desiredRecords) {
                val (recordType, payload) = pair
                val docRef = userDocRef.collection("accounting_records").document(docId)
                val existing = existingDocs[docId]
                if (existing == null) {
                    val createPayload = mapOf(
                        "userId" to uid,
                        "recordType" to recordType,
                        "payload" to payload,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                    ops.add { batch -> batch.set(docRef, createPayload) }
                } else {
                    val prevPayload = existing.get("payload") as? Map<*, *>
                    if (prevPayload != payload) {
                        val updatePayload = mapOf(
                            "payload" to payload,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                        ops.add { batch -> batch.update(docRef, updatePayload) }
                    }
                }
            }

            // Commit in chunks of 400 (well under Firestore's 500-op batch limit)
            for (chunk in ops.chunked(400)) {
                val batch = db.batch()
                chunk.forEach { it(batch) }
                batch.commit().await()
            }

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, currentPath)
            Result.failure(e)
        }
    }

    private fun flattenRecords(state: AppState): Map<String, Pair<String, Map<String, Any>>> {
        val out = linkedMapOf<String, Pair<String, Map<String, Any>>>()

        state.journalEntries.forEach { e ->
            val map = linkedMapOf<String, Any>(
                "id" to e.id,
                "timestampMillis" to e.timestampMillis,
                "description" to e.description,
                "reference" to e.reference,
                "isManual" to e.isManual,
                "isReversed" to e.isReversed,
                "lines" to e.lines.map { l ->
                    mapOf(
                        "accountCode" to l.accountCode,
                        "debit" to l.debit,
                        "credit" to l.credit,
                        "memo" to l.memo
                    )
                }
            )
            e.reversedById?.let { map["reversedById"] = it }
            out["JOURNAL_${safeDocId(e.id)}"] = "JOURNAL" to map
        }

        state.repairTickets.forEach { t ->
            val map = linkedMapOf<String, Any>(
                "id" to t.id,
                "type" to t.type.name,
                "deviceModel" to t.deviceModel,
                "customerName" to t.customerName,
                "customerPhone" to t.customerPhone,
                "faultDescription" to t.faultDescription,
                "lockPattern" to t.lockPattern,
                "accessories" to t.accessories,
                "laborFee" to t.laborFee,
                "status" to t.status.name,
                "createdAtMillis" to t.createdAtMillis,
                "parts" to t.parts.map { p ->
                    val pm = linkedMapOf<String, Any>(
                        "name" to p.name,
                        "quantity" to p.quantity,
                        "costPrice" to p.costPrice,
                        "sellPrice" to p.sellPrice
                    )
                    p.itemId?.let { pm["itemId"] = it }
                    pm
                }
            )
            t.deliveredAtMillis?.let { map["deliveredAtMillis"] = it }
            out["TICKET_${safeDocId(t.id)}"] = "TICKET" to map
        }

        state.inventoryItems.forEach { i ->
            out["ITEM_${safeDocId(i.id)}"] = "ITEM" to mapOf(
                "id" to i.id,
                "code" to i.code,
                "barcode" to i.barcode,
                "name" to i.name,
                "category" to i.category.name,
                "costPrice" to i.costPrice,
                "sellPrice" to i.sellPrice,
                "quantity" to i.quantity,
                "minAlertQty" to i.minAlertQty
            )
        }

        state.posInvoices.forEach { inv ->
            val map = linkedMapOf<String, Any>(
                "id" to inv.id,
                "customerName" to inv.customerName,
                "discount" to inv.discount,
                "paymentMethod" to inv.paymentMethod.name,
                "status" to inv.status.name,
                "createdAtMillis" to inv.createdAtMillis,
                "journalEntryId" to inv.journalEntryId,
                "lines" to inv.lines.map { l ->
                    mapOf(
                        "itemId" to l.itemId,
                        "itemName" to l.itemName,
                        "quantity" to l.quantity,
                        "unitPrice" to l.unitPrice,
                        "unitCost" to l.unitCost
                    )
                }
            )
            inv.customerId?.let { map["customerId"] = it }
            out["INVOICE_${safeDocId(inv.id)}"] = "INVOICE" to map
        }

        state.purchaseInvoices.forEach { p ->
            val map = linkedMapOf<String, Any>(
                "id" to p.id,
                "supplierName" to p.supplierName,
                "itemsSummary" to p.itemsSummary,
                "totalAmount" to p.totalAmount,
                "paymentMethod" to p.paymentMethod.name,
                "vaultCode" to p.vaultCode,
                "createdAtMillis" to p.createdAtMillis,
                "quantity" to p.quantity,
                "unitCost" to p.unitCost,
                "journalEntryId" to p.journalEntryId,
                "status" to p.status.name
            )
            p.supplierId?.let { map["supplierId"] = it }
            p.itemId?.let { map["itemId"] = it }
            out["PURCHASE_${safeDocId(p.id)}"] = "PURCHASE" to map
        }

        state.wallets.forEach { w ->
            out["WALLET_${safeDocId(w.id)}"] = "WALLET" to mapOf(
                "id" to w.id,
                "name" to w.name,
                "providerNote" to w.providerNote,
                "balance" to w.balance,
                "operationsCount" to w.operationsCount
            )
        }

        state.walletTransactions.forEach { tx ->
            out["WALLET_TX_${safeDocId(tx.id)}"] = "WALLET_TX" to mapOf(
                "id" to tx.id,
                "walletId" to tx.walletId,
                "walletName" to tx.walletName,
                "type" to tx.type.name,
                "amount" to tx.amount,
                "commission" to tx.commission,
                "referencePhone" to tx.referencePhone,
                "createdAtMillis" to tx.createdAtMillis,
                "journalEntryId" to tx.journalEntryId,
                "isCancelled" to tx.isCancelled
            )
        }

        state.tools.forEach { t ->
            out["TOOL_${safeDocId(t.id)}"] = "TOOL" to mapOf(
                "id" to t.id,
                "name" to t.name,
                "type" to t.type,
                "annualFee" to t.annualFee,
                "expiryDateText" to t.expiryDateText,
                "isActive" to t.isActive
            )
        }

        state.operatingExpenses.forEach { ex ->
            out["EXPENSE_${safeDocId(ex.id)}"] = "EXPENSE" to mapOf(
                "id" to ex.id,
                "category" to ex.category,
                "description" to ex.description,
                "amount" to ex.amount,
                "vaultCode" to ex.vaultCode,
                "createdAtMillis" to ex.createdAtMillis,
                "journalEntryId" to ex.journalEntryId,
                "isCancelled" to ex.isCancelled
            )
        }

        state.printOperations.forEach { po ->
            out["PRINT_OP_${safeDocId(po.id)}"] = "PRINT_OP" to mapOf(
                "id" to po.id,
                "printType" to po.printType,
                "quantity" to po.quantity,
                "unitPrice" to po.unitPrice,
                "vaultCode" to po.vaultCode,
                "note" to po.note,
                "createdAtMillis" to po.createdAtMillis,
                "journalEntryId" to po.journalEntryId,
                "isCancelled" to po.isCancelled
            )
        }

        state.fixedAssets.forEach { a ->
            out["ASSET_${safeDocId(a.id)}"] = "ASSET" to mapOf(
                "id" to a.id,
                "name" to a.name,
                "purchaseCost" to a.purchaseCost,
                "accumulatedDepreciation" to a.accumulatedDepreciation,
                "monthlyDepreciation" to a.monthlyDepreciation,
                "purchasedAtText" to a.purchasedAtText
            )
        }

        state.parties.forEach { p ->
            out["PARTY_${safeDocId(p.id)}"] = "PARTY" to mapOf(
                "id" to p.id,
                "name" to p.name,
                "phone" to p.phone,
                "type" to p.type.name,
                "balance" to p.balance
            )
        }

        state.partyVouchers.forEach { v ->
            out["VOUCHER_${safeDocId(v.id)}"] = "VOUCHER" to mapOf(
                "id" to v.id,
                "partyId" to v.partyId,
                "partyName" to v.partyName,
                "type" to v.type.name,
                "amount" to v.amount,
                "vaultCode" to v.vaultCode,
                "note" to v.note,
                "createdAtMillis" to v.createdAtMillis,
                "journalEntryId" to v.journalEntryId,
                "isCancelled" to v.isCancelled
            )
        }

        state.closingReports.forEach { r ->
            out["CLOSING_${safeDocId(r.id)}"] = "CLOSING" to mapOf(
                "id" to r.id,
                "createdAtMillis" to r.createdAtMillis,
                "operatorEmail" to r.operatorEmail,
                "transferredToMainTreasury" to r.transferredToMainTreasury,
                "repairAndProgRevenue" to r.repairAndProgRevenue,
                "accessoriesSales" to r.accessoriesSales,
                "walletCommissions" to r.walletCommissions,
                "printRevenue" to r.printRevenue,
                "operatingExpenses" to r.operatingExpenses,
                "toolsExpenses" to r.toolsExpenses,
                "totalCounted" to r.totalCounted,
                "netProfit" to r.netProfit,
                "vaultLines" to r.vaultLines.map { vl ->
                    mapOf(
                        "accountCode" to vl.accountCode,
                        "accountName" to vl.accountName,
                        "expectedAmount" to vl.expectedAmount,
                        "countedAmount" to vl.countedAmount
                    )
                }
            )
        }

        state.auditLogs.forEach { log ->
            out["AUDIT_LOG_${safeDocId(log.id)}"] = "AUDIT_LOG" to mapOf(
                "id" to log.id,
                "timestampMillis" to log.timestampMillis,
                "userEmail" to log.userEmail,
                "entityType" to log.entityType,
                "entityId" to log.entityId,
                "action" to log.action.name,
                "beforeSummary" to log.beforeSummary,
                "afterSummary" to log.afterSummary,
                "isClosedDayAdjustment" to log.isClosedDayAdjustment
            )
        }

        return out
    }

    private fun assembleState(
        userSnap: DocumentSnapshot,
        docs: List<DocumentSnapshot>
    ): AppState {
        val email = userSnap.getString("email") ?: ""
        val updatedTs = userSnap.getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        val rawShop = userSnap.get("shopSettings") as? Map<*, *>
        val defaults = ShopSettings()
        val shopSettings = if (rawShop != null) {
            ShopSettings(
                shopName = (rawShop["shopName"] as? String)?.ifBlank { defaults.shopName } ?: defaults.shopName,
                logoUri = rawShop["logoUri"] as? String ?: defaults.logoUri,
                phone = rawShop["phone"] as? String ?: defaults.phone,
                address = rawShop["address"] as? String ?: defaults.address,
                invoiceFooter = (rawShop["invoiceFooter"] as? String)?.ifBlank { defaults.invoiceFooter } ?: defaults.invoiceFooter,
                whatsappTemplate = (rawShop["whatsappTemplate"] as? String)?.ifBlank { defaults.whatsappTemplate } ?: defaults.whatsappTemplate,
                managerPassword = (rawShop["managerPassword"] as? String)?.ifBlank { defaults.managerPassword } ?: defaults.managerPassword
            )
        } else {
            defaults
        }

        val journals = mutableListOf<JournalEntry>()
        val tickets = mutableListOf<RepairTicket>()
        val items = mutableListOf<InventoryItem>()
        val invoices = mutableListOf<PosInvoice>()
        val purchases = mutableListOf<PurchaseInvoice>()
        val wallets = mutableListOf<WalletAccount>()
        val walletTxs = mutableListOf<WalletTransaction>()
        val tools = mutableListOf<ToolSubscription>()
        val expenses = mutableListOf<OperatingExpense>()
        val printOps = mutableListOf<PrintOperation>()
        val assets = mutableListOf<FixedAsset>()
        val parties = mutableListOf<Party>()
        val vouchers = mutableListOf<PartyVoucher>()
        val closings = mutableListOf<ClosingReport>()
        val auditLogs = mutableListOf<AuditLogEntry>()

        for (doc in docs) {
            val type = doc.getString("recordType") ?: continue
            val p = doc.get("payload") as? Map<*, *> ?: continue
            when (type) {
                "JOURNAL" -> {
                    val rawLines = (p["lines"] as? List<*>)?.mapNotNull { it as? Map<*, *> } ?: emptyList()
                    journals.add(
                        JournalEntry(
                            id = p["id"] as? String ?: "",
                            timestampMillis = (p["timestampMillis"] as? Number)?.toLong() ?: 0L,
                            description = p["description"] as? String ?: "",
                            reference = p["reference"] as? String ?: "",
                            isManual = p["isManual"] as? Boolean ?: false,
                            isReversed = p["isReversed"] as? Boolean ?: false,
                            reversedById = p["reversedById"] as? String,
                            lines = rawLines.map { l ->
                                JournalLine(
                                    accountCode = l["accountCode"] as? String ?: "",
                                    debit = (l["debit"] as? Number)?.toDouble() ?: 0.0,
                                    credit = (l["credit"] as? Number)?.toDouble() ?: 0.0,
                                    memo = l["memo"] as? String ?: ""
                                )
                            }
                        )
                    )
                }
                "TICKET" -> {
                    val rawParts = (p["parts"] as? List<*>)?.mapNotNull { it as? Map<*, *> } ?: emptyList()
                    val rtRaw = p["type"] as? String ?: RepairType.MAINTENANCE_4010.name
                    val stRaw = p["status"] as? String ?: TicketStatus.IN_PROGRESS.name
                    tickets.add(
                        RepairTicket(
                            id = p["id"] as? String ?: "",
                            type = RepairType.entries.firstOrNull { it.name == rtRaw } ?: RepairType.MAINTENANCE_4010,
                            deviceModel = p["deviceModel"] as? String ?: "",
                            customerName = p["customerName"] as? String ?: "",
                            customerPhone = p["customerPhone"] as? String ?: "",
                            faultDescription = p["faultDescription"] as? String ?: "",
                            lockPattern = p["lockPattern"] as? String ?: "",
                            accessories = p["accessories"] as? String ?: "",
                            laborFee = (p["laborFee"] as? Number)?.toDouble() ?: 0.0,
                            status = TicketStatus.entries.firstOrNull { it.name == stRaw } ?: TicketStatus.IN_PROGRESS,
                            createdAtMillis = (p["createdAtMillis"] as? Number)?.toLong() ?: 0L,
                            deliveredAtMillis = (p["deliveredAtMillis"] as? Number)?.toLong(),
                            parts = rawParts.map { pt ->
                                TicketPart(
                                    itemId = pt["itemId"] as? String,
                                    name = pt["name"] as? String ?: "",
                                    quantity = (pt["quantity"] as? Number)?.toInt() ?: 1,
                                    costPrice = (pt["costPrice"] as? Number)?.toDouble() ?: 0.0,
                                    sellPrice = (pt["sellPrice"] as? Number)?.toDouble() ?: 0.0
                                )
                            }
                        )
                    )
                }
                "ITEM" -> {
                    val catRaw = p["category"] as? String ?: ItemCategory.ACCESSORIES.name
                    items.add(
                        InventoryItem(
                            id = p["id"] as? String ?: "",
                            code = p["code"] as? String ?: "",
                            barcode = p["barcode"] as? String ?: "",
                            name = p["name"] as? String ?: "",
                            category = ItemCategory.entries.firstOrNull { it.name == catRaw } ?: ItemCategory.ACCESSORIES,
                            costPrice = (p["costPrice"] as? Number)?.toDouble() ?: 0.0,
                            sellPrice = (p["sellPrice"] as? Number)?.toDouble() ?: 0.0,
                            quantity = (p["quantity"] as? Number)?.toInt() ?: 0,
                            minAlertQty = (p["minAlertQty"] as? Number)?.toInt() ?: 3
                        )
                    )
                }
                "INVOICE" -> {
                    val rawLines = (p["lines"] as? List<*>)?.mapNotNull { it as? Map<*, *> } ?: emptyList()
                    val pmRaw = p["paymentMethod"] as? String ?: PaymentMethod.CASH.name
                    val stRaw = p["status"] as? String ?: InvoiceStatus.COMPLETED.name
                    invoices.add(
                        PosInvoice(
                            id = p["id"] as? String ?: "",
                            customerId = p["customerId"] as? String,
                            customerName = p["customerName"] as? String ?: "",
                            discount = (p["discount"] as? Number)?.toDouble() ?: 0.0,
                            paymentMethod = PaymentMethod.entries.firstOrNull { it.name == pmRaw } ?: PaymentMethod.CASH,
                            status = InvoiceStatus.entries.firstOrNull { it.name == stRaw } ?: InvoiceStatus.COMPLETED,
                            createdAtMillis = (p["createdAtMillis"] as? Number)?.toLong() ?: 0L,
                            journalEntryId = p["journalEntryId"] as? String ?: "",
                            lines = rawLines.map { l ->
                                InvoiceLine(
                                    itemId = l["itemId"] as? String ?: "",
                                    itemName = l["itemName"] as? String ?: "",
                                    quantity = (l["quantity"] as? Number)?.toInt() ?: 1,
                                    unitPrice = (l["unitPrice"] as? Number)?.toDouble() ?: 0.0,
                                    unitCost = (l["unitCost"] as? Number)?.toDouble() ?: 0.0
                                )
                            }
                        )
                    )
                }
                "PURCHASE" -> {
                    val pmRaw = p["paymentMethod"] as? String ?: PaymentMethod.CASH.name
                    val stRaw = p["status"] as? String ?: InvoiceStatus.COMPLETED.name
                    purchases.add(
                        PurchaseInvoice(
                            id = p["id"] as? String ?: "",
                            supplierId = p["supplierId"] as? String,
                            supplierName = p["supplierName"] as? String ?: "",
                            itemsSummary = p["itemsSummary"] as? String ?: "",
                            totalAmount = (p["totalAmount"] as? Number)?.toDouble() ?: 0.0,
                            paymentMethod = PaymentMethod.entries.firstOrNull { it.name == pmRaw } ?: PaymentMethod.CASH,
                            vaultCode = p["vaultCode"] as? String ?: ChartOfAccounts.MAIN_TREASURY,
                            createdAtMillis = (p["createdAtMillis"] as? Number)?.toLong() ?: 0L,
                            itemId = p["itemId"] as? String,
                            quantity = (p["quantity"] as? Number)?.toInt() ?: 0,
                            unitCost = (p["unitCost"] as? Number)?.toDouble() ?: 0.0,
                            journalEntryId = p["journalEntryId"] as? String ?: "",
                            status = InvoiceStatus.entries.firstOrNull { it.name == stRaw } ?: InvoiceStatus.COMPLETED
                        )
                    )
                }
                "WALLET" -> {
                    wallets.add(
                        WalletAccount(
                            id = p["id"] as? String ?: "",
                            name = p["name"] as? String ?: "",
                            providerNote = p["providerNote"] as? String ?: "",
                            balance = (p["balance"] as? Number)?.toDouble() ?: 0.0,
                            operationsCount = (p["operationsCount"] as? Number)?.toInt() ?: 0
                        )
                    )
                }
                "WALLET_TX" -> {
                    val txRaw = p["type"] as? String ?: WalletTxType.CHARGE_SALE.name
                    walletTxs.add(
                        WalletTransaction(
                            id = p["id"] as? String ?: "",
                            walletId = p["walletId"] as? String ?: "",
                            walletName = p["walletName"] as? String ?: "",
                            type = WalletTxType.entries.firstOrNull { it.name == txRaw } ?: WalletTxType.CHARGE_SALE,
                            amount = (p["amount"] as? Number)?.toDouble() ?: 0.0,
                            commission = (p["commission"] as? Number)?.toDouble() ?: 0.0,
                            referencePhone = p["referencePhone"] as? String ?: "",
                            createdAtMillis = (p["createdAtMillis"] as? Number)?.toLong() ?: 0L,
                            journalEntryId = p["journalEntryId"] as? String ?: "",
                            isCancelled = p["isCancelled"] as? Boolean ?: false
                        )
                    )
                }
                "TOOL" -> {
                    tools.add(
                        ToolSubscription(
                            id = p["id"] as? String ?: "",
                            name = p["name"] as? String ?: "",
                            type = p["type"] as? String ?: "",
                            annualFee = (p["annualFee"] as? Number)?.toDouble() ?: 0.0,
                            expiryDateText = p["expiryDateText"] as? String ?: "",
                            isActive = p["isActive"] as? Boolean ?: true
                        )
                    )
                }
                "EXPENSE" -> {
                    expenses.add(
                        OperatingExpense(
                            id = p["id"] as? String ?: "",
                            category = p["category"] as? String ?: "",
                            description = p["description"] as? String ?: "",
                            amount = (p["amount"] as? Number)?.toDouble() ?: 0.0,
                            vaultCode = p["vaultCode"] as? String ?: ChartOfAccounts.VAULT_EXPENSES,
                            createdAtMillis = (p["createdAtMillis"] as? Number)?.toLong() ?: 0L,
                            journalEntryId = p["journalEntryId"] as? String ?: "",
                            isCancelled = p["isCancelled"] as? Boolean ?: false
                        )
                    )
                }
                "PRINT_OP" -> {
                    printOps.add(
                        PrintOperation(
                            id = p["id"] as? String ?: "",
                            printType = p["printType"] as? String ?: "",
                            quantity = (p["quantity"] as? Number)?.toInt() ?: 1,
                            unitPrice = (p["unitPrice"] as? Number)?.toDouble() ?: 0.0,
                            vaultCode = p["vaultCode"] as? String ?: ChartOfAccounts.VAULT_PRINT,
                            note = p["note"] as? String ?: "",
                            createdAtMillis = (p["createdAtMillis"] as? Number)?.toLong() ?: 0L,
                            journalEntryId = p["journalEntryId"] as? String ?: "",
                            isCancelled = p["isCancelled"] as? Boolean ?: false
                        )
                    )
                }
                "ASSET" -> {
                    assets.add(
                        FixedAsset(
                            id = p["id"] as? String ?: "",
                            name = p["name"] as? String ?: "",
                            purchaseCost = (p["purchaseCost"] as? Number)?.toDouble() ?: 0.0,
                            accumulatedDepreciation = (p["accumulatedDepreciation"] as? Number)?.toDouble() ?: 0.0,
                            monthlyDepreciation = (p["monthlyDepreciation"] as? Number)?.toDouble() ?: 0.0,
                            purchasedAtText = p["purchasedAtText"] as? String ?: ""
                        )
                    )
                }
                "PARTY" -> {
                    val ptRaw = p["type"] as? String ?: PartyType.CUSTOMER.name
                    parties.add(
                        Party(
                            id = p["id"] as? String ?: "",
                            name = p["name"] as? String ?: "",
                            phone = p["phone"] as? String ?: "",
                            type = PartyType.entries.firstOrNull { it.name == ptRaw } ?: PartyType.CUSTOMER,
                            balance = (p["balance"] as? Number)?.toDouble() ?: 0.0
                        )
                    )
                }
                "VOUCHER" -> {
                    val vtRaw = p["type"] as? String ?: VoucherType.RECEIPT.name
                    vouchers.add(
                        PartyVoucher(
                            id = p["id"] as? String ?: "",
                            partyId = p["partyId"] as? String ?: "",
                            partyName = p["partyName"] as? String ?: "",
                            type = VoucherType.entries.firstOrNull { it.name == vtRaw } ?: VoucherType.RECEIPT,
                            amount = (p["amount"] as? Number)?.toDouble() ?: 0.0,
                            vaultCode = p["vaultCode"] as? String ?: ChartOfAccounts.MAIN_TREASURY,
                            note = p["note"] as? String ?: "",
                            createdAtMillis = (p["createdAtMillis"] as? Number)?.toLong() ?: 0L,
                            journalEntryId = p["journalEntryId"] as? String ?: "",
                            isCancelled = p["isCancelled"] as? Boolean ?: false
                        )
                    )
                }
                "CLOSING" -> {
                    val rawVls = (p["vaultLines"] as? List<*>)?.mapNotNull { it as? Map<*, *> } ?: emptyList()
                    closings.add(
                        ClosingReport(
                            id = p["id"] as? String ?: "",
                            createdAtMillis = (p["createdAtMillis"] as? Number)?.toLong() ?: 0L,
                            operatorEmail = p["operatorEmail"] as? String ?: "",
                            transferredToMainTreasury = p["transferredToMainTreasury"] as? Boolean ?: false,
                            repairAndProgRevenue = (p["repairAndProgRevenue"] as? Number)?.toDouble() ?: 0.0,
                            accessoriesSales = (p["accessoriesSales"] as? Number)?.toDouble() ?: 0.0,
                            walletCommissions = (p["walletCommissions"] as? Number)?.toDouble() ?: 0.0,
                            printRevenue = (p["printRevenue"] as? Number)?.toDouble() ?: 0.0,
                            operatingExpenses = (p["operatingExpenses"] as? Number)?.toDouble() ?: 0.0,
                            toolsExpenses = (p["toolsExpenses"] as? Number)?.toDouble() ?: 0.0,
                            totalCounted = (p["totalCounted"] as? Number)?.toDouble() ?: 0.0,
                            netProfit = (p["netProfit"] as? Number)?.toDouble() ?: 0.0,
                            vaultLines = rawVls.map { vl ->
                                ClosingVaultLine(
                                    accountCode = vl["accountCode"] as? String ?: "",
                                    accountName = vl["accountName"] as? String ?: "",
                                    expectedAmount = (vl["expectedAmount"] as? Number)?.toDouble() ?: 0.0,
                                    countedAmount = (vl["countedAmount"] as? Number)?.toDouble() ?: 0.0
                                )
                            }
                        )
                    )
                }
                "AUDIT_LOG" -> {
                    val actRaw = p["action"] as? String ?: AuditAction.EDIT.name
                    auditLogs.add(
                        AuditLogEntry(
                            id = p["id"] as? String ?: "",
                            timestampMillis = (p["timestampMillis"] as? Number)?.toLong() ?: 0L,
                            userEmail = p["userEmail"] as? String ?: "",
                            entityType = p["entityType"] as? String ?: "",
                            entityId = p["entityId"] as? String ?: "",
                            action = AuditAction.entries.firstOrNull { it.name == actRaw } ?: AuditAction.EDIT,
                            beforeSummary = p["beforeSummary"] as? String ?: "",
                            afterSummary = p["afterSummary"] as? String ?: "",
                            isClosedDayAdjustment = p["isClosedDayAdjustment"] as? Boolean ?: false
                        )
                    )
                }
            }
        }

        return AppState(
            session = AuthSession(
                mode = AuthMode.DRIVE_ENCRYPTED,
                email = email,
                lastBackupMillis = updatedTs?.toDate()?.time
            ),
            shopSettings = shopSettings,
            journalEntries = journals.sortedByDescending { it.timestampMillis },
            repairTickets = tickets.sortedByDescending { it.createdAtMillis },
            inventoryItems = items,
            posInvoices = invoices.sortedByDescending { it.createdAtMillis },
            purchaseInvoices = purchases.sortedByDescending { it.createdAtMillis },
            wallets = wallets,
            walletTransactions = walletTxs.sortedByDescending { it.createdAtMillis },
            tools = tools,
            operatingExpenses = expenses.sortedByDescending { it.createdAtMillis },
            printOperations = printOps.sortedByDescending { it.createdAtMillis },
            fixedAssets = assets,
            parties = parties,
            partyVouchers = vouchers.sortedByDescending { it.createdAtMillis },
            closingReports = closings.sortedByDescending { it.createdAtMillis },
            auditLogs = auditLogs.sortedByDescending { it.timestampMillis },
            nextJournalSeq = (userSnap.getLong("nextJournalSeq") ?: 3L).toInt(),
            nextTicketSeq = (userSnap.getLong("nextTicketSeq") ?: 3L).toInt(),
            nextInvoiceSeq = (userSnap.getLong("nextInvoiceSeq") ?: 10022L).toInt(),
            nextPurchaseSeq = (userSnap.getLong("nextPurchaseSeq") ?: 4013L).toInt(),
            nextClosingSeq = (userSnap.getLong("nextClosingSeq") ?: 1L).toInt(),
            nextPrintSeq = (userSnap.getLong("nextPrintSeq") ?: 1001L).toInt(),
            nextAuditSeq = (userSnap.getLong("nextAuditSeq") ?: 1L).toInt()
        )
    }

    private fun safeDocId(raw: String): String =
        raw.replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
}
