package com.example.data

import com.example.model.*
import org.json.JSONArray
import org.json.JSONObject

object StateSerializer {

    fun toJsonString(state: AppState): String {
        val root = JSONObject()
        root.put("version", 2)

        val sessionObj = JSONObject().apply {
            put("mode", state.session.mode.name)
            put("email", state.session.email)
            put("lastBackupMillis", state.session.lastBackupMillis ?: JSONObject.NULL)
        }
        root.put("session", sessionObj)

        val settingsObj = JSONObject().apply {
            put("shopName", state.shopSettings.shopName)
            put("logoUri", state.shopSettings.logoUri)
            put("phone", state.shopSettings.phone)
            put("address", state.shopSettings.address)
            put("invoiceFooter", state.shopSettings.invoiceFooter)
            put("whatsappTemplate", state.shopSettings.whatsappTemplate)
            put("managerPassword", state.shopSettings.managerPassword)
        }
        root.put("shopSettings", settingsObj)

        root.put("nextJournalSeq", state.nextJournalSeq)
        root.put("nextTicketSeq", state.nextTicketSeq)
        root.put("nextInvoiceSeq", state.nextInvoiceSeq)
        root.put("nextPurchaseSeq", state.nextPurchaseSeq)
        root.put("nextClosingSeq", state.nextClosingSeq)
        root.put("nextPrintSeq", state.nextPrintSeq)
        root.put("nextAuditSeq", state.nextAuditSeq)

        root.put("journalEntries", JSONArray().apply {
            state.journalEntries.forEach { e ->
                put(JSONObject().apply {
                    put("id", e.id)
                    put("timestampMillis", e.timestampMillis)
                    put("description", e.description)
                    put("reference", e.reference)
                    put("isManual", e.isManual)
                    put("isReversed", e.isReversed)
                    put("reversedById", e.reversedById ?: JSONObject.NULL)
                    put("lines", JSONArray().apply {
                        e.lines.forEach { l ->
                            put(JSONObject().apply {
                                put("accountCode", l.accountCode)
                                put("debit", l.debit)
                                put("credit", l.credit)
                                put("memo", l.memo)
                            })
                        }
                    })
                })
            }
        })

        root.put("repairTickets", JSONArray().apply {
            state.repairTickets.forEach { t ->
                put(JSONObject().apply {
                    put("id", t.id)
                    put("type", t.type.name)
                    put("deviceModel", t.deviceModel)
                    put("customerName", t.customerName)
                    put("customerPhone", t.customerPhone)
                    put("faultDescription", t.faultDescription)
                    put("lockPattern", t.lockPattern)
                    put("accessories", t.accessories)
                    put("laborFee", t.laborFee)
                    put("status", t.status.name)
                    put("createdAtMillis", t.createdAtMillis)
                    put("deliveredAtMillis", t.deliveredAtMillis ?: JSONObject.NULL)
                    put("parts", JSONArray().apply {
                        t.parts.forEach { p ->
                            put(JSONObject().apply {
                                put("itemId", p.itemId ?: JSONObject.NULL)
                                put("name", p.name)
                                put("quantity", p.quantity)
                                put("costPrice", p.costPrice)
                                put("sellPrice", p.sellPrice)
                            })
                        }
                    })
                })
            }
        })

        root.put("inventoryItems", JSONArray().apply {
            state.inventoryItems.forEach { i ->
                put(JSONObject().apply {
                    put("id", i.id)
                    put("code", i.code)
                    put("barcode", i.barcode)
                    put("name", i.name)
                    put("category", i.category.name)
                    put("costPrice", i.costPrice)
                    put("sellPrice", i.sellPrice)
                    put("quantity", i.quantity)
                    put("minAlertQty", i.minAlertQty)
                })
            }
        })

        root.put("posInvoices", JSONArray().apply {
            state.posInvoices.forEach { inv ->
                put(JSONObject().apply {
                    put("id", inv.id)
                    put("customerId", inv.customerId ?: JSONObject.NULL)
                    put("customerName", inv.customerName)
                    put("discount", inv.discount)
                    put("paymentMethod", inv.paymentMethod.name)
                    put("status", inv.status.name)
                    put("createdAtMillis", inv.createdAtMillis)
                    put("journalEntryId", inv.journalEntryId)
                    put("lines", JSONArray().apply {
                        inv.lines.forEach { l ->
                            put(JSONObject().apply {
                                put("itemId", l.itemId)
                                put("itemName", l.itemName)
                                put("quantity", l.quantity)
                                put("unitPrice", l.unitPrice)
                                put("unitCost", l.unitCost)
                            })
                        }
                    })
                })
            }
        })

        root.put("purchaseInvoices", JSONArray().apply {
            state.purchaseInvoices.forEach { p ->
                put(JSONObject().apply {
                    put("id", p.id)
                    put("supplierId", p.supplierId ?: JSONObject.NULL)
                    put("supplierName", p.supplierName)
                    put("itemsSummary", p.itemsSummary)
                    put("totalAmount", p.totalAmount)
                    put("paymentMethod", p.paymentMethod.name)
                    put("vaultCode", p.vaultCode)
                    put("createdAtMillis", p.createdAtMillis)
                    put("itemId", p.itemId ?: JSONObject.NULL)
                    put("quantity", p.quantity)
                    put("unitCost", p.unitCost)
                    put("journalEntryId", p.journalEntryId)
                    put("status", p.status.name)
                })
            }
        })

        root.put("wallets", JSONArray().apply {
            state.wallets.forEach { w ->
                put(JSONObject().apply {
                    put("id", w.id)
                    put("name", w.name)
                    put("providerNote", w.providerNote)
                    put("balance", w.balance)
                    put("operationsCount", w.operationsCount)
                })
            }
        })

        root.put("walletTransactions", JSONArray().apply {
            state.walletTransactions.forEach { tx ->
                put(JSONObject().apply {
                    put("id", tx.id)
                    put("walletId", tx.walletId)
                    put("walletName", tx.walletName)
                    put("type", tx.type.name)
                    put("amount", tx.amount)
                    put("commission", tx.commission)
                    put("referencePhone", tx.referencePhone)
                    put("createdAtMillis", tx.createdAtMillis)
                    put("journalEntryId", tx.journalEntryId)
                    put("isCancelled", tx.isCancelled)
                })
            }
        })

        root.put("tools", JSONArray().apply {
            state.tools.forEach { t ->
                put(JSONObject().apply {
                    put("id", t.id)
                    put("name", t.name)
                    put("type", t.type)
                    put("annualFee", t.annualFee)
                    put("expiryDateText", t.expiryDateText)
                    put("isActive", t.isActive)
                })
            }
        })

        root.put("operatingExpenses", JSONArray().apply {
            state.operatingExpenses.forEach { ex ->
                put(JSONObject().apply {
                    put("id", ex.id)
                    put("category", ex.category)
                    put("description", ex.description)
                    put("amount", ex.amount)
                    put("vaultCode", ex.vaultCode)
                    put("createdAtMillis", ex.createdAtMillis)
                    put("journalEntryId", ex.journalEntryId)
                    put("isCancelled", ex.isCancelled)
                })
            }
        })

        root.put("printOperations", JSONArray().apply {
            state.printOperations.forEach { pr ->
                put(JSONObject().apply {
                    put("id", pr.id)
                    put("printType", pr.printType)
                    put("quantity", pr.quantity)
                    put("unitPrice", pr.unitPrice)
                    put("vaultCode", pr.vaultCode)
                    put("note", pr.note)
                    put("createdAtMillis", pr.createdAtMillis)
                    put("journalEntryId", pr.journalEntryId)
                    put("isCancelled", pr.isCancelled)
                })
            }
        })

        root.put("fixedAssets", JSONArray().apply {
            state.fixedAssets.forEach { a ->
                put(JSONObject().apply {
                    put("id", a.id)
                    put("name", a.name)
                    put("purchaseCost", a.purchaseCost)
                    put("accumulatedDepreciation", a.accumulatedDepreciation)
                    put("monthlyDepreciation", a.monthlyDepreciation)
                    put("purchasedAtText", a.purchasedAtText)
                })
            }
        })

        root.put("parties", JSONArray().apply {
            state.parties.forEach { p ->
                put(JSONObject().apply {
                    put("id", p.id)
                    put("name", p.name)
                    put("phone", p.phone)
                    put("type", p.type.name)
                    put("balance", p.balance)
                })
            }
        })

        root.put("partyVouchers", JSONArray().apply {
            state.partyVouchers.forEach { v ->
                put(JSONObject().apply {
                    put("id", v.id)
                    put("partyId", v.partyId)
                    put("partyName", v.partyName)
                    put("type", v.type.name)
                    put("amount", v.amount)
                    put("vaultCode", v.vaultCode)
                    put("note", v.note)
                    put("createdAtMillis", v.createdAtMillis)
                    put("journalEntryId", v.journalEntryId)
                    put("isCancelled", v.isCancelled)
                })
            }
        })

        root.put("closingReports", JSONArray().apply {
            state.closingReports.forEach { r ->
                put(JSONObject().apply {
                    put("id", r.id)
                    put("createdAtMillis", r.createdAtMillis)
                    put("operatorEmail", r.operatorEmail)
                    put("transferredToMainTreasury", r.transferredToMainTreasury)
                    put("repairAndProgRevenue", r.repairAndProgRevenue)
                    put("accessoriesSales", r.accessoriesSales)
                    put("walletCommissions", r.walletCommissions)
                    put("operatingExpenses", r.operatingExpenses)
                    put("toolsExpenses", r.toolsExpenses)
                    put("totalCounted", r.totalCounted)
                    put("netProfit", r.netProfit)
                    put("printRevenue", r.printRevenue)
                    put("vaultLines", JSONArray().apply {
                        r.vaultLines.forEach { vl ->
                            put(JSONObject().apply {
                                put("accountCode", vl.accountCode)
                                put("accountName", vl.accountName)
                                put("expectedAmount", vl.expectedAmount)
                                put("countedAmount", vl.countedAmount)
                            })
                        }
                    })
                })
            }
        })

        root.put("auditLogs", JSONArray().apply {
            state.auditLogs.forEach { log ->
                put(JSONObject().apply {
                    put("id", log.id)
                    put("timestampMillis", log.timestampMillis)
                    put("userEmail", log.userEmail)
                    put("entityType", log.entityType)
                    put("entityId", log.entityId)
                    put("action", log.action.name)
                    put("beforeSummary", log.beforeSummary)
                    put("afterSummary", log.afterSummary)
                    put("isClosedDayAdjustment", log.isClosedDayAdjustment)
                })
            }
        })

        return root.toString()
    }

    fun fromJsonString(jsonStr: String): AppState {
        val root = JSONObject(jsonStr)
        val sObj = root.optJSONObject("session")
        val session = if (sObj != null) {
            AuthSession(
                mode = AuthMode.valueOf(sObj.optString("mode", AuthMode.NONE.name)),
                email = sObj.optString("email", ""),
                lastBackupMillis = if (sObj.isNull("lastBackupMillis")) null else sObj.optLong("lastBackupMillis")
            )
        } else AuthSession()

        val setObj = root.optJSONObject("shopSettings")
        val shopSettings = if (setObj != null) {
            ShopSettings(
                shopName = setObj.optString("shopName", "الأصيل فون").ifBlank { "الأصيل فون" },
                logoUri = setObj.optString("logoUri", ""),
                phone = setObj.optString("phone", ""),
                address = setObj.optString("address", ""),
                invoiceFooter = setObj.optString("invoiceFooter", ShopSettings().invoiceFooter),
                whatsappTemplate = setObj.optString("whatsappTemplate", ShopSettings().whatsappTemplate),
                managerPassword = setObj.optString("managerPassword", "1234").ifBlank { "1234" }
            )
        } else ShopSettings()

        val journals = root.getJSONArray("journalEntries").mapObjects { o ->
            JournalEntry(
                id = o.getString("id"),
                timestampMillis = o.getLong("timestampMillis"),
                description = o.getString("description"),
                reference = o.getString("reference"),
                isManual = o.optBoolean("isManual", false),
                isReversed = o.optBoolean("isReversed", false),
                reversedById = if (o.isNull("reversedById")) null else o.optString("reversedById"),
                lines = o.getJSONArray("lines").mapObjects { l ->
                    JournalLine(
                        accountCode = l.getString("accountCode"),
                        debit = l.getDouble("debit"),
                        credit = l.getDouble("credit"),
                        memo = l.optString("memo", "")
                    )
                }
            )
        }

        val tickets = root.getJSONArray("repairTickets").mapObjects { o ->
            RepairTicket(
                id = o.getString("id"),
                type = RepairType.valueOf(o.getString("type")),
                deviceModel = o.getString("deviceModel"),
                customerName = o.getString("customerName"),
                customerPhone = o.optString("customerPhone", ""),
                faultDescription = o.getString("faultDescription"),
                lockPattern = o.optString("lockPattern", ""),
                accessories = o.optString("accessories", ""),
                laborFee = o.getDouble("laborFee"),
                status = TicketStatus.valueOf(o.getString("status")),
                createdAtMillis = o.getLong("createdAtMillis"),
                deliveredAtMillis = if (o.isNull("deliveredAtMillis")) null else o.optLong("deliveredAtMillis"),
                parts = o.getJSONArray("parts").mapObjects { p ->
                    TicketPart(
                        itemId = if (p.isNull("itemId")) null else p.optString("itemId"),
                        name = p.getString("name"),
                        quantity = p.getInt("quantity"),
                        costPrice = p.getDouble("costPrice"),
                        sellPrice = p.getDouble("sellPrice")
                    )
                }
            )
        }

        val inventory = root.getJSONArray("inventoryItems").mapObjects { o ->
            InventoryItem(
                id = o.getString("id"),
                code = o.getString("code"),
                barcode = o.getString("barcode"),
                name = o.getString("name"),
                category = ItemCategory.valueOf(o.getString("category")),
                costPrice = o.getDouble("costPrice"),
                sellPrice = o.getDouble("sellPrice"),
                quantity = o.getInt("quantity"),
                minAlertQty = o.optInt("minAlertQty", 3)
            )
        }

        val invoices = root.getJSONArray("posInvoices").mapObjects { o ->
            PosInvoice(
                id = o.getString("id"),
                customerId = if (o.isNull("customerId")) null else o.optString("customerId"),
                customerName = o.getString("customerName"),
                discount = o.getDouble("discount"),
                paymentMethod = PaymentMethod.valueOf(o.getString("paymentMethod")),
                status = InvoiceStatus.valueOf(o.getString("status")),
                createdAtMillis = o.getLong("createdAtMillis"),
                journalEntryId = o.getString("journalEntryId"),
                lines = o.getJSONArray("lines").mapObjects { l ->
                    InvoiceLine(
                        itemId = l.getString("itemId"),
                        itemName = l.getString("itemName"),
                        quantity = l.getInt("quantity"),
                        unitPrice = l.getDouble("unitPrice"),
                        unitCost = l.getDouble("unitCost")
                    )
                }
            )
        }

        val purchases = root.getJSONArray("purchaseInvoices").mapObjects { o ->
            PurchaseInvoice(
                id = o.getString("id"),
                supplierId = if (o.isNull("supplierId")) null else o.optString("supplierId"),
                supplierName = o.getString("supplierName"),
                itemsSummary = o.getString("itemsSummary"),
                totalAmount = o.getDouble("totalAmount"),
                paymentMethod = PaymentMethod.valueOf(o.getString("paymentMethod")),
                vaultCode = o.getString("vaultCode"),
                createdAtMillis = o.getLong("createdAtMillis"),
                itemId = if (o.isNull("itemId")) null else o.optString("itemId", "").ifBlank { null },
                quantity = o.optInt("quantity", 0),
                unitCost = o.optDouble("unitCost", 0.0),
                journalEntryId = o.optString("journalEntryId", ""),
                status = runCatching {
                    InvoiceStatus.valueOf(o.optString("status", InvoiceStatus.COMPLETED.name))
                }.getOrDefault(InvoiceStatus.COMPLETED)
            )
        }

        val wallets = root.getJSONArray("wallets").mapObjects { o ->
            WalletAccount(
                id = o.getString("id"),
                name = o.getString("name"),
                providerNote = o.optString("providerNote", ""),
                balance = o.getDouble("balance"),
                operationsCount = o.getInt("operationsCount")
            )
        }

        val walletTxs = root.getJSONArray("walletTransactions").mapObjects { o ->
            WalletTransaction(
                id = o.getString("id"),
                walletId = o.getString("walletId"),
                walletName = o.getString("walletName"),
                type = WalletTxType.valueOf(o.getString("type")),
                amount = o.getDouble("amount"),
                commission = o.getDouble("commission"),
                referencePhone = o.optString("referencePhone", ""),
                createdAtMillis = o.getLong("createdAtMillis"),
                journalEntryId = o.optString("journalEntryId", ""),
                isCancelled = o.optBoolean("isCancelled", false)
            )
        }

        val tools = root.getJSONArray("tools").mapObjects { o ->
            ToolSubscription(
                id = o.getString("id"),
                name = o.getString("name"),
                type = o.getString("type"),
                annualFee = o.getDouble("annualFee"),
                expiryDateText = o.getString("expiryDateText"),
                isActive = o.optBoolean("isActive", true)
            )
        }

        val expenses = root.getJSONArray("operatingExpenses").mapObjects { o ->
            OperatingExpense(
                id = o.getString("id"),
                category = o.getString("category"),
                description = o.getString("description"),
                amount = o.getDouble("amount"),
                vaultCode = o.getString("vaultCode"),
                createdAtMillis = o.getLong("createdAtMillis"),
                journalEntryId = o.optString("journalEntryId", ""),
                isCancelled = o.optBoolean("isCancelled", false)
            )
        }

        val printOps = root.optJSONArray("printOperations")?.mapObjects { o ->
            PrintOperation(
                id = o.getString("id"),
                printType = o.getString("printType"),
                quantity = o.getInt("quantity"),
                unitPrice = o.getDouble("unitPrice"),
                vaultCode = o.optString("vaultCode", ChartOfAccounts.VAULT_PRINT),
                note = o.optString("note", ""),
                createdAtMillis = o.getLong("createdAtMillis"),
                journalEntryId = o.optString("journalEntryId", ""),
                isCancelled = o.optBoolean("isCancelled", false)
            )
        } ?: emptyList()

        val assets = root.getJSONArray("fixedAssets").mapObjects { o ->
            FixedAsset(
                id = o.getString("id"),
                name = o.getString("name"),
                purchaseCost = o.getDouble("purchaseCost"),
                accumulatedDepreciation = o.getDouble("accumulatedDepreciation"),
                monthlyDepreciation = o.getDouble("monthlyDepreciation"),
                purchasedAtText = o.getString("purchasedAtText")
            )
        }

        val parties = root.getJSONArray("parties").mapObjects { o ->
            Party(
                id = o.getString("id"),
                name = o.getString("name"),
                phone = o.optString("phone", ""),
                type = PartyType.valueOf(o.getString("type")),
                balance = o.getDouble("balance")
            )
        }

        val vouchers = root.getJSONArray("partyVouchers").mapObjects { o ->
            PartyVoucher(
                id = o.getString("id"),
                partyId = o.getString("partyId"),
                partyName = o.getString("partyName"),
                type = VoucherType.valueOf(o.getString("type")),
                amount = o.getDouble("amount"),
                vaultCode = o.getString("vaultCode"),
                note = o.optString("note", ""),
                createdAtMillis = o.getLong("createdAtMillis"),
                journalEntryId = o.optString("journalEntryId", ""),
                isCancelled = o.optBoolean("isCancelled", false)
            )
        }

        val reports = root.getJSONArray("closingReports").mapObjects { o ->
            ClosingReport(
                id = o.getString("id"),
                createdAtMillis = o.getLong("createdAtMillis"),
                operatorEmail = o.getString("operatorEmail"),
                transferredToMainTreasury = o.getBoolean("transferredToMainTreasury"),
                repairAndProgRevenue = o.getDouble("repairAndProgRevenue"),
                accessoriesSales = o.getDouble("accessoriesSales"),
                walletCommissions = o.getDouble("walletCommissions"),
                operatingExpenses = o.getDouble("operatingExpenses"),
                toolsExpenses = o.getDouble("toolsExpenses"),
                totalCounted = o.getDouble("totalCounted"),
                netProfit = o.getDouble("netProfit"),
                printRevenue = o.optDouble("printRevenue", 0.0),
                vaultLines = o.getJSONArray("vaultLines").mapObjects { vl ->
                    ClosingVaultLine(
                        accountCode = vl.getString("accountCode"),
                        accountName = vl.getString("accountName"),
                        expectedAmount = vl.getDouble("expectedAmount"),
                        countedAmount = vl.getDouble("countedAmount")
                    )
                }
            )
        }

        val auditLogs = root.optJSONArray("auditLogs")?.mapObjects { o ->
            AuditLogEntry(
                id = o.getString("id"),
                timestampMillis = o.getLong("timestampMillis"),
                userEmail = o.optString("userEmail", ""),
                entityType = o.getString("entityType"),
                entityId = o.getString("entityId"),
                action = runCatching {
                    AuditAction.valueOf(o.optString("action", AuditAction.EDIT.name))
                }.getOrDefault(AuditAction.EDIT),
                beforeSummary = o.optString("beforeSummary", ""),
                afterSummary = o.optString("afterSummary", ""),
                isClosedDayAdjustment = o.optBoolean("isClosedDayAdjustment", false)
            )
        } ?: emptyList()

        return AppState(
            session = session,
            shopSettings = shopSettings,
            journalEntries = journals,
            repairTickets = tickets,
            inventoryItems = inventory,
            posInvoices = invoices,
            purchaseInvoices = purchases,
            wallets = wallets,
            walletTransactions = walletTxs,
            tools = tools,
            operatingExpenses = expenses,
            printOperations = printOps,
            fixedAssets = assets,
            parties = parties,
            partyVouchers = vouchers,
            closingReports = reports,
            auditLogs = auditLogs,
            nextJournalSeq = root.getInt("nextJournalSeq"),
            nextTicketSeq = root.getInt("nextTicketSeq"),
            nextInvoiceSeq = root.getInt("nextInvoiceSeq"),
            nextPurchaseSeq = root.getInt("nextPurchaseSeq"),
            nextClosingSeq = root.getInt("nextClosingSeq"),
            nextPrintSeq = root.optInt("nextPrintSeq", 1001),
            nextAuditSeq = root.optInt("nextAuditSeq", 1)
        )
    }

    private inline fun <T> JSONArray.mapObjects(transform: (JSONObject) -> T): List<T> {
        val list = ArrayList<T>(length())
        for (i in 0 until length()) {
            list.add(transform(getJSONObject(i)))
        }
        return list
    }
}
