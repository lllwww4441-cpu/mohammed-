package com.example.data

import com.example.model.AppState
import com.example.model.AuthSession
import com.example.model.ChartOfAccounts
import com.example.model.FixedAsset
import com.example.model.InventoryItem
import com.example.model.InvoiceLine
import com.example.model.InvoiceStatus
import com.example.model.ItemCategory
import com.example.model.JournalEntry
import com.example.model.JournalLine
import com.example.model.Party
import com.example.model.PartyType
import com.example.model.PaymentMethod
import com.example.model.PosInvoice
import com.example.model.PurchaseInvoice
import com.example.model.RepairTicket
import com.example.model.RepairType
import com.example.model.ShopSettings
import com.example.model.TicketPart
import com.example.model.TicketStatus
import com.example.model.ToolSubscription
import com.example.model.WalletAccount
import com.example.model.WalletTransaction
import com.example.model.WalletTxType

object SeedData {
    fun createInitialState(session: AuthSession = AuthSession()): AppState {
        val now = System.currentTimeMillis()
        val dayMs = 86_400_000L

        val openingEntry = JournalEntry(
            id = "JV-00001",
            timestampMillis = now - 5 * dayMs,
            description = "القيد الافتتاحي — رأس المال والأرصدة الافتتاحية",
            reference = "OPEN-2026",
            lines = listOf(
                JournalLine(ChartOfAccounts.MAIN_TREASURY, 45_000.0, 0.0, "رصيد الخزينة الرئيسية الافتتاحي"),
                JournalLine(ChartOfAccounts.VAULT_ACCESSORIES, 40_000.0, 0.0, "رصيد صندوق الإكسسوارات"),
                JournalLine(ChartOfAccounts.VAULT_REPAIR, 35_000.0, 0.0, "رصيد صندوق الصيانة والبرمجة"),
                JournalLine(ChartOfAccounts.VAULT_WALLETS, 15_000.0, 0.0, "رصيد صندوق الرصيد والمحافظ"),
                JournalLine(ChartOfAccounts.VAULT_EXPENSES, 10_000.0, 0.0, "عهدة المصروفات التشغيلية"),
                JournalLine(ChartOfAccounts.VAULT_PRINT, 5_000.0, 0.0, "رصيد صندوق الطباعة الافتتاحي"),
                JournalLine(ChartOfAccounts.DIGITAL_WALLETS, 95_000.0, 0.0, "أرصدة المحافظ الإلكترونية والبنك"),
                JournalLine(ChartOfAccounts.INVENTORY, 260_000.0, 0.0, "تقييم مخزون قطع الغيار والإكسسوارات"),
                JournalLine(ChartOfAccounts.FIXED_ASSETS, 180_000.0, 0.0, "الأصول الثابتة للمركز"),
                JournalLine(ChartOfAccounts.EXP_TOOLS, 25_000.0, 0.0, "اشتراكات وأدوات البرمجة السنوية"),
                JournalLine(ChartOfAccounts.SUPPLIERS_AP, 0.0, 85_000.0, "ذمم الموردين الافتتاحية"),
                JournalLine(ChartOfAccounts.CAPITAL, 0.0, 625_000.0, "رأس المال المستثمر")
            )
        )

        val creditInvoiceEntry = JournalEntry(
            id = "JV-00002",
            timestampMillis = now - 2 * dayMs,
            description = "فاتورة مبيعات آجل INV-10021 - العميل عمر باوزير",
            reference = "INV-10021",
            lines = listOf(
                JournalLine(ChartOfAccounts.CUSTOMERS_AR, 32_000.0, 0.0, "ذمة العميل عمر باوزير"),
                JournalLine(ChartOfAccounts.REV_ACCESSORIES, 0.0, 32_000.0, "مبيعات إكسسوارات وملحقات")
            )
        )

        val inventory = listOf(
            InventoryItem(
                id = "itm_iphone13_oled",
                code = "PRT-101",
                barcode = "6291000101",
                name = "شاشة آيفون 13 Pro OLED",
                category = ItemCategory.SPARE_PARTS,
                costPrice = 24_000.0,
                sellPrice = 38_000.0,
                quantity = 6,
                minAlertQty = 3
            ),
            InventoryItem(
                id = "itm_s22_bat",
                code = "PRT-102",
                barcode = "6291000102",
                name = "بطارية S22 Ultra",
                category = ItemCategory.SPARE_PARTS,
                costPrice = 8_000.0,
                sellPrice = 15_000.0,
                quantity = 2,
                minAlertQty = 3
            ),
            InventoryItem(
                id = "itm_chg_20w",
                code = "ACC-201",
                barcode = "6291000201",
                name = "شاحن 20W",
                category = ItemCategory.ACCESSORIES,
                costPrice = 4_000.0,
                sellPrice = 7_000.0,
                quantity = 20,
                minAlertQty = 5
            ),
            InventoryItem(
                id = "itm_nano_glass",
                code = "ACC-202",
                barcode = "6291000202",
                name = "لزقة نانو سيراميك",
                category = ItemCategory.ACCESSORIES,
                costPrice = 500.0,
                sellPrice = 1_500.0,
                quantity = 35,
                minAlertQty = 10
            ),
            InventoryItem(
                id = "itm_typec_cable",
                code = "ACC-203",
                barcode = "6291000203",
                name = "كابل Type-C أصلي",
                category = ItemCategory.ACCESSORIES,
                costPrice = 1_250.0,
                sellPrice = 2_500.0,
                quantity = 2,
                minAlertQty = 4
            )
        )

        val tickets = listOf(
            RepairTicket(
                id = "REC-2026-0001",
                type = RepairType.MAINTENANCE_4010,
                deviceModel = "iPhone 13 Pro Max",
                customerName = "أحمد محمود",
                customerPhone = "777123456",
                faultDescription = "استبدال شاشة OLED مكسورة وفحص التاتش والفيس آي دي",
                lockPattern = "1-2-5-8-9",
                accessories = "حافظة شفافة + شريحة اتصال",
                laborFee = 12_000.0,
                parts = listOf(
                    TicketPart(
                        itemId = null,
                        name = "شاشة آيفون 13 Pro OLED",
                        quantity = 1,
                        costPrice = 24_000.0,
                        sellPrice = 38_000.0
                    )
                ),
                status = TicketStatus.READY,
                createdAtMillis = now - dayMs
            ),
            RepairTicket(
                id = "REC-2026-0002",
                type = RepairType.PROGRAMMING_4015,
                deviceModel = "Xiaomi 13 Pro",
                customerName = "عمر خليل",
                customerPhone = "773654321",
                faultDescription = "تفليش روم عالمي وتخطي حساب Mi وإصلاح الشبكة",
                lockPattern = "",
                accessories = "بدون ملحقات",
                laborFee = 8_000.0,
                parts = emptyList(),
                status = TicketStatus.IN_PROGRESS,
                createdAtMillis = now - 6 * 3_600_000L
            )
        )

        val invoices = listOf(
            PosInvoice(
                id = "INV-10021",
                customerId = "pty_cust_omar",
                customerName = "عمر باوزير",
                lines = listOf(
                    InvoiceLine(
                        itemId = "itm_chg_20w",
                        itemName = "شاحن 20W",
                        quantity = 4,
                        unitPrice = 7_000.0,
                        unitCost = 4_000.0
                    ),
                    InvoiceLine(
                        itemId = "itm_nano_glass",
                        itemName = "لزقة نانو سيراميك",
                        quantity = 2,
                        unitPrice = 2_000.0,
                        unitCost = 500.0
                    )
                ),
                discount = 0.0,
                paymentMethod = PaymentMethod.CREDIT,
                status = InvoiceStatus.COMPLETED,
                createdAtMillis = now - 2 * dayMs,
                journalEntryId = "JV-00002"
            )
        )

        val purchases = listOf(
            PurchaseInvoice(
                id = "PUR-4012",
                supplierId = "pty_sup_alnajm",
                supplierName = "مؤسسة النجم لقطع الغيار",
                itemsSummary = "شاشات OLED وبطاريات سامسونج (توريد افتتاحي)",
                totalAmount = 45_000.0,
                paymentMethod = PaymentMethod.CREDIT,
                vaultCode = ChartOfAccounts.MAIN_TREASURY,
                createdAtMillis = now - 4 * dayMs
            )
        )

        val wallets = listOf(
            WalletAccount(
                id = "wal_jawali",
                name = "جوالي / كليك",
                providerNote = "محفظة الدفع الإلكتروني والتحويلات الفورية",
                balance = 55_000.0,
                operationsCount = 12
            ),
            WalletAccount(
                id = "wal_zain_kuraimi",
                name = "زين كاش / كريمي",
                providerNote = "حساب الكريمي جوال وسداد الفواتير",
                balance = 40_000.0,
                operationsCount = 8
            )
        )

        val walletTxs = listOf(
            WalletTransaction(
                id = "WTX-1001",
                walletId = "wal_jawali",
                walletName = "جوالي / كليك",
                type = WalletTxType.CHARGE_SALE,
                amount = 5_000.0,
                commission = 250.0,
                referencePhone = "777001122",
                createdAtMillis = now - dayMs
            )
        )

        val tools = listOf(
            ToolSubscription(
                id = "tool_unlock",
                name = "UnlockTool",
                type = "سيرفر برمجة وفك شفرات",
                annualFee = 10_000.0,
                expiryDateText = "2027-06-15",
                isActive = true
            ),
            ToolSubscription(
                id = "tool_chimera",
                name = "Chimera Tool Pro",
                type = "برمجة سامسونج وشاومي وهواوي",
                annualFee = 10_000.0,
                expiryDateText = "2027-03-20",
                isActive = true
            ),
            ToolSubscription(
                id = "tool_borneo",
                name = "Borneo Schematics",
                type = "مخططات هاردوير وتتبع أعطال",
                annualFee = 5_000.0,
                expiryDateText = "2027-01-10",
                isActive = true
            )
        )

        val assets = listOf(
            FixedAsset(
                id = "ast_microscope",
                name = "ميكروسكوب احترافي ثلاثي العدسات",
                purchaseCost = 110_000.0,
                accumulatedDepreciation = 0.0,
                monthlyDepreciation = 2_000.0,
                purchasedAtText = "2026-01-01"
            ),
            FixedAsset(
                id = "ast_hotair",
                name = "محطة لحام هواء ساخن رقمية",
                purchaseCost = 70_000.0,
                accumulatedDepreciation = 0.0,
                monthlyDepreciation = 1_500.0,
                purchasedAtText = "2026-01-01"
            )
        )

        val parties = listOf(
            Party(
                id = "pty_cust_omar",
                name = "عمر باوزير",
                phone = "771234000",
                type = PartyType.CUSTOMER,
                balance = 32_000.0
            ),
            Party(
                id = "pty_sup_alnajm",
                name = "مؤسسة النجم لقطع الغيار",
                phone = "01223344",
                type = PartyType.SUPPLIER,
                balance = 45_000.0
            ),
            Party(
                id = "pty_sup_alofoq",
                name = "شركة الأفق للإلكترونيات",
                phone = "01556677",
                type = PartyType.SUPPLIER,
                balance = 40_000.0
            )
        )

        return AppState(
            session = session,
            shopSettings = ShopSettings(),
            journalEntries = listOf(creditInvoiceEntry, openingEntry),
            repairTickets = tickets,
            inventoryItems = inventory,
            posInvoices = invoices,
            purchaseInvoices = purchases,
            wallets = wallets,
            walletTransactions = walletTxs,
            tools = tools,
            operatingExpenses = emptyList(),
            printOperations = emptyList(),
            fixedAssets = assets,
            parties = parties,
            partyVouchers = emptyList(),
            closingReports = emptyList(),
            auditLogs = emptyList(),
            nextJournalSeq = 3,
            nextTicketSeq = 3,
            nextInvoiceSeq = 10022,
            nextPurchaseSeq = 4013,
            nextClosingSeq = 1,
            nextPrintSeq = 1001,
            nextAuditSeq = 1
        )
    }
}
