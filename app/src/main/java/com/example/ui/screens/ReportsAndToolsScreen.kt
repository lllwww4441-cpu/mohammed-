package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.*
import com.example.ui.components.*
import com.example.ui.theme.*
import com.example.util.Formatters
import com.example.viewmodel.ReportsSubTab

@Composable
fun ReportsAndToolsScreen(
    state: AppState,
    activeSubTab: ReportsSubTab,
    isSubmitting: Boolean,
    isClosedDay: (Long) -> Boolean,
    onSelectSubTab: (ReportsSubTab) -> Unit,
    onOpenClosing: () -> Unit,
    onViewReport: (ClosingReport) -> Unit,
    onRenewTool: (toolId: String, newExpiry: String, fee: Double, vaultCode: String) -> Boolean,
    onAddTool: (name: String, type: String, fee: Double, expiry: String, vaultCode: String) -> Boolean,
    onAddExpense: (category: String, description: String, amount: Double, vaultCode: String) -> Boolean,
    onEditExpense: (expenseId: String, category: String, description: String, amount: Double, vaultCode: String, managerPassword: String?) -> Boolean,
    onDeleteExpense: (expenseId: String, managerPassword: String?) -> Boolean,
    onPostManualJournal: (description: String, reference: String, lines: List<JournalLine>) -> Boolean,
    onReverseJournal: (entryId: String) -> Boolean,
    onAddFixedAsset: (name: String, cost: Double, monthlyDep: Double, vaultCode: String) -> Boolean,
    onPostDepreciation: (assetId: String?) -> Boolean,
    onRecordPartyVoucher: (partyId: String, amount: Double, vaultCode: String, note: String) -> Boolean,
    onEditPartyVoucher: (voucherId: String, amount: Double, vaultCode: String, note: String, managerPassword: String?) -> Boolean,
    onDeletePartyVoucher: (voucherId: String, managerPassword: String?) -> Boolean,
    onAddParty: (name: String, phone: String, type: PartyType) -> Boolean
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SlateBg)
    ) {
        Surface(
            color = CardWhite,
            border = BorderStroke(1.dp, CardBorder)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ReportsSubTab.entries.forEach { tab ->
                    val selected = tab == activeSubTab
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = if (selected) ToolsIndigo else SlateBg,
                        modifier = Modifier
                            .defaultMinSize(minHeight = 42.dp)
                            .clip(RoundedCornerShape(50))
                            .clickable { onSelectSubTab(tab) }
                            .testTag("report_subtab_${tab.name.lowercase()}")
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = tab.title,
                                color = if (selected) Color.White else DarkInk,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                fontSize = 12.sp,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            when (activeSubTab) {
                ReportsSubTab.CLOSING_REPORTS -> ClosingReportsSubView(
                    state = state,
                    onOpenClosing = onOpenClosing,
                    onViewReport = onViewReport
                )
                ReportsSubTab.TOOLS -> ToolsSubView(
                    state = state,
                    onRenewTool = onRenewTool,
                    onAddTool = onAddTool
                )
                ReportsSubTab.EXPENSES -> ExpensesSubView(
                    state = state,
                    isSubmitting = isSubmitting,
                    isClosedDay = isClosedDay,
                    onAddExpense = onAddExpense,
                    onEditExpense = onEditExpense,
                    onDeleteExpense = onDeleteExpense
                )
                ReportsSubTab.JOURNAL -> JournalSubView(
                    state = state,
                    onPostManualJournal = onPostManualJournal,
                    onReverseJournal = onReverseJournal
                )
                ReportsSubTab.TRIAL_BALANCE -> TrialBalanceView(state)
                ReportsSubTab.BALANCE_SHEET -> BalanceSheetView(state)
                ReportsSubTab.FIXED_ASSETS -> FixedAssetsView(
                    state = state,
                    onAddAsset = onAddFixedAsset,
                    onPostDepreciation = onPostDepreciation
                )
                ReportsSubTab.DEBTS -> DebtsAndPartiesView(
                    state = state,
                    isClosedDay = isClosedDay,
                    onRecordVoucher = onRecordPartyVoucher,
                    onEditVoucher = onEditPartyVoucher,
                    onDeleteVoucher = onDeletePartyVoucher,
                    onAddParty = onAddParty
                )
                ReportsSubTab.AUDIT_LOG -> AuditLogSubView(state)
            }
        }
    }
}

@Composable
private fun AuditLogSubView(state: AppState) {
    AlAmirCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("سجل التعديلات والحذف والتسويات", style = MaterialTheme.typography.titleMedium, color = DarkInk)
            StatusPill("${state.auditLogs.size} سجل", ToolsIndigoSoft, ToolsIndigo)
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "يُوثَّق تلقائياً كل تعديل أو حذف مع اسم المستخدم والتاريخ والقيمة قبل وبعد التعديل، وحالة قيود التسوية لليوميات المقفلة.",
            style = MaterialTheme.typography.bodySmall,
            color = MutedText
        )
    }

    if (state.auditLogs.isEmpty()) {
        AlAmirCard {
            Column(
                modifier = Modifier.fillMaxWidth().padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(Icons.Filled.History, contentDescription = null, tint = MutedText, modifier = Modifier.size(38.dp))
                Spacer(modifier = Modifier.height(8.dp))
                Text("لا توجد تعديلات أو عمليات حذف مسجلة حتى الآن.", color = MutedText)
            }
        }
    } else {
        state.auditLogs.forEach { log ->
            val isDelete = log.action == AuditAction.DELETE
            AlAmirCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        MonoDarkBadge(code = log.entityId)
                        StatusPill(
                            label = log.action.label,
                            bgColor = if (isDelete) DangerRedSoft else VaultBlueSoft,
                            textColor = if (isDelete) DangerRed else VaultBlue
                        )
                    }
                    if (log.isClosedDayAdjustment) {
                        StatusPill("قيد تسوية (يومية مقفلة)", ExpenseYellowSoft, Color(0xFF92400E))
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text("${log.entityType} • بواسطة: ${log.userEmail}", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = DarkInk)
                Text(Formatters.dateTime(log.timestampMillis), fontSize = 11.sp, color = MutedText)
                Spacer(modifier = Modifier.height(8.dp))
                Surface(shape = RoundedCornerShape(10.dp), color = SlateBg, modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("قبل: ${log.beforeSummary}", fontSize = 12.sp, color = MutedText)
                        Text("بعد: ${log.afterSummary}", fontSize = 12.sp, color = DarkInk, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun ClosingReportsSubView(
    state: AppState,
    onOpenClosing: () -> Unit,
    onViewReport: (ClosingReport) -> Unit
) {
    PillButton(
        text = "إقفال اليومية الآن",
        containerColor = VaultGreen,
        icon = Icons.Filled.LockClock,
        onClick = onOpenClosing,
        modifier = Modifier.fillMaxWidth(),
        testTag = "reports_close_day_now_button"
    )

    if (state.closingReports.isEmpty()) {
        AlAmirCard {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(Icons.Filled.Assessment, contentDescription = null, tint = MutedText, modifier = Modifier.size(40.dp))
                Spacer(modifier = Modifier.height(8.dp))
                Text("لم يتم إصدار تقارير إقفال بعد", fontWeight = FontWeight.Bold, color = DarkInk)
                Text("اضغط «إقفال اليومية الآن» لمطابقة الصناديق وإصدار أول تقرير.", fontSize = 12.sp, color = MutedText)
            }
        }
    } else {
        state.closingReports.forEach { report ->
            AlAmirCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    MonoDarkBadge(code = report.id)
                    Text(Formatters.dateTime(report.createdAtMillis), fontSize = 12.sp, color = MutedText)
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text("المعدود: ${Formatters.money(report.totalCounted)}", fontWeight = FontWeight.Bold, color = DarkInk)
                Text("صافي الربح: ${Formatters.money(report.netProfit)}", fontWeight = FontWeight.Bold, color = VaultGreen)
                Spacer(modifier = Modifier.height(10.dp))
                PillButton(
                    text = "عرض التقرير",
                    containerColor = ToolsIndigo,
                    icon = Icons.Filled.Visibility,
                    onClick = { onViewReport(report) },
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "view_closing_${report.id}"
                )
            }
        }
    }
}

@Composable
private fun ToolsSubView(
    state: AppState,
    onRenewTool: (String, String, Double, String) -> Boolean,
    onAddTool: (String, String, Double, String, String) -> Boolean
) {
    var renewTarget by remember { mutableStateOf<ToolSubscription?>(null) }
    var showAddTool by remember { mutableStateOf(false) }

    PillButton(
        text = "+ اشتراك / أداة جديدة",
        containerColor = ToolsIndigo,
        icon = Icons.Filled.VpnKey,
        onClick = { showAddTool = true },
        modifier = Modifier.fillMaxWidth(),
        testTag = "add_tool_button"
    )

    state.tools.forEach { tool ->
        AlAmirCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MonoDarkBadge(code = "5150")
                    Text(tool.name, style = MaterialTheme.typography.titleMedium, color = DarkInk)
                }
                StatusPill(
                    label = if (tool.isActive) "ساري" else "منتهي",
                    bgColor = ToolsIndigoSoft,
                    textColor = ToolsIndigo
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(tool.type, style = MaterialTheme.typography.bodySmall, color = MutedText)
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("التجديد السنوي: ${Formatters.money(tool.annualFee)}", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    Text("تاريخ الانتهاء: ${tool.expiryDateText}", fontSize = 12.sp, color = MutedText)
                }
                PillButton(
                    text = "تجديد",
                    containerColor = ToolsIndigo,
                    icon = Icons.Filled.Autorenew,
                    onClick = { renewTarget = tool },
                    testTag = "renew_tool_${tool.id}"
                )
            }
        }
    }

    renewTarget?.let { t ->
        var expiry by remember { mutableStateOf("2028-01-01") }
        var feeStr by remember { mutableStateOf(t.annualFee.toLong().toString()) }
        var vaultCode by remember { mutableStateOf(ChartOfAccounts.MAIN_TREASURY) }

        AlAmirModalDialog(title = "تجديد اشتراك: ${t.name}", badgeCode = "5150", onDismiss = { renewTarget = null }) {
            MoneyTextField(feeStr, { feeStr = it }, "رسوم التجديد (ر.ي) *")
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedTextField(
                value = expiry,
                onValueChange = { expiry = it },
                label = { Text("تاريخ الانتهاء الجديد (YYYY-MM-DD)") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(8.dp))
            VaultSelectorRow(selectedCode = vaultCode, onSelect = { vaultCode = it })
            Spacer(modifier = Modifier.height(14.dp))
            PillButton(
                text = "اعتماد التجديد",
                containerColor = ToolsIndigo,
                onClick = {
                    val ok = onRenewTool(t.id, expiry, feeStr.toDoubleOrNull() ?: 0.0, vaultCode)
                    if (ok) renewTarget = null
                },
                modifier = Modifier.fillMaxWidth()
            )
        }
    }

    if (showAddTool) {
        var name by remember { mutableStateOf("") }
        var type by remember { mutableStateOf("") }
        var feeStr by remember { mutableStateOf("") }
        var expiry by remember { mutableStateOf("2027-12-31") }
        var vaultCode by remember { mutableStateOf(ChartOfAccounts.MAIN_TREASURY) }

        AlAmirModalDialog(title = "إضافة أداة / اشتراك جديد", badgeCode = "5150", onDismiss = { showAddTool = false }) {
            OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("اسم الأداة *") }, singleLine = true, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth())
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedTextField(value = type, onValueChange = { type = it }, label = { Text("النوع / التخصص") }, singleLine = true, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth())
            Spacer(modifier = Modifier.height(8.dp))
            MoneyTextField(feeStr, { feeStr = it }, "التكلفة السنوية (ر.ي) *")
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedTextField(value = expiry, onValueChange = { expiry = it }, label = { Text("تاريخ الانتهاء") }, singleLine = true, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth())
            Spacer(modifier = Modifier.height(8.dp))
            VaultSelectorRow(selectedCode = vaultCode, onSelect = { vaultCode = it })
            Spacer(modifier = Modifier.height(14.dp))
            PillButton(
                text = "حفظ الاشتراك",
                containerColor = ToolsIndigo,
                onClick = {
                    val ok = onAddTool(name, type, feeStr.toDoubleOrNull() ?: 0.0, expiry, vaultCode)
                    if (ok) showAddTool = false
                },
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun ExpensesSubView(
    state: AppState,
    isSubmitting: Boolean,
    isClosedDay: (Long) -> Boolean,
    onAddExpense: (String, String, Double, String) -> Boolean,
    onEditExpense: (String, String, String, Double, String, String?) -> Boolean,
    onDeleteExpense: (String, String?) -> Boolean
) {
    var showModal by remember { mutableStateOf(false) }
    var editTarget by remember { mutableStateOf<OperatingExpense?>(null) }
    var deleteTarget by remember { mutableStateOf<OperatingExpense?>(null) }

    PillButton(
        text = "+ تسجيل مصروف تشغيلي",
        containerColor = ExpenseYellow,
        contentColor = DarkInk,
        icon = Icons.Filled.ReceiptLong,
        onClick = { showModal = true },
        modifier = Modifier.fillMaxWidth(),
        testTag = "add_operating_expense_button"
    )

    if (state.operatingExpenses.isEmpty()) {
        AlAmirCard {
            Text("لا توجد مصاريف تشغيلية مسجلة بعد (تُخصم تلقائياً من صندوق العهدة 1014 أو صندوق الطباعة 1015).", color = MutedText)
        }
    } else {
        state.operatingExpenses.forEach { exp ->
            AlAmirCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        MonoDarkBadge(code = exp.id)
                        StatusPill(exp.category, ExpenseYellowSoft, Color(0xFF92400E))
                        if (exp.isCancelled) {
                            StatusPill("ملغاة", DangerRedSoft, DangerRed)
                        }
                    }
                    Text(Formatters.money(exp.amount), fontWeight = FontWeight.ExtraBold, color = DangerRed)
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(exp.description, fontWeight = FontWeight.Bold, color = DarkInk)
                Text("الصندوق: ${exp.vaultCode} • ${Formatters.dateTime(exp.createdAtMillis)}", fontSize = 11.sp, color = MutedText)
                if (!exp.isCancelled) {
                    Spacer(modifier = Modifier.height(8.dp))
                    EditDeleteActionRow(
                        onEdit = { editTarget = exp },
                        onDelete = { deleteTarget = exp },
                        editTestTag = "edit_expense_${exp.id}",
                        deleteTestTag = "delete_expense_${exp.id}"
                    )
                }
            }
        }
    }

    if (showModal) {
        ExpenseModal(
            title = "تسجيل مصروف تشغيلي",
            badgeCode = "5100",
            initialCategory = "كهرباء وإنترنت",
            initialDescription = "",
            initialAmount = "",
            initialVaultCode = ChartOfAccounts.VAULT_EXPENSES,
            isClosedDay = false,
            isSubmitting = isSubmitting,
            onDismiss = { showModal = false },
            onSubmit = { cat, desc, amt, vault, _ ->
                val ok = onAddExpense(cat, desc, amt, vault)
                if (ok) showModal = false
                ok
            }
        )
    }

    editTarget?.let { exp ->
        val closed = isClosedDay(exp.createdAtMillis)
        ExpenseModal(
            title = "تعديل مصروف تشغيلي",
            badgeCode = exp.id,
            initialCategory = exp.category,
            initialDescription = exp.description,
            initialAmount = exp.amount.toLong().toString(),
            initialVaultCode = exp.vaultCode,
            isClosedDay = closed,
            isSubmitting = false,
            onDismiss = { editTarget = null },
            onSubmit = { cat, desc, amt, vault, pwd ->
                val ok = onEditExpense(exp.id, cat, desc, amt, vault, pwd)
                if (ok) editTarget = null
                ok
            }
        )
    }

    deleteTarget?.let { exp ->
        ConfirmDeleteDialog(
            title = "حذف / إلغاء مصروف ${exp.id}",
            summary = "${exp.category} — ${exp.description} (${Formatters.money(exp.amount)})",
            isClosedDay = isClosedDay(exp.createdAtMillis),
            onDismiss = { deleteTarget = null },
            onConfirm = { pwd -> onDeleteExpense(exp.id, pwd) }
        )
    }
}

@Composable
private fun ExpenseModal(
    title: String,
    badgeCode: String,
    initialCategory: String,
    initialDescription: String,
    initialAmount: String,
    initialVaultCode: String,
    isClosedDay: Boolean,
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (category: String, description: String, amount: Double, vaultCode: String, managerPassword: String?) -> Boolean
) {
    var category by remember { mutableStateOf(initialCategory) }
    var description by remember { mutableStateOf(initialDescription) }
    var amountStr by remember { mutableStateOf(initialAmount) }
    var vaultCode by remember { mutableStateOf(initialVaultCode) }
    var password by remember { mutableStateOf("") }

    AlAmirModalDialog(title = title, badgeCode = badgeCode, onDismiss = onDismiss) {
        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("كهرباء وإنترنت", "إيجار المحل", "أحبار وأوراق طباعة", "ضيافة ونظافة", "رواتب وحوافز", "نثرية").forEach { cat ->
                FilterChip(selected = category == cat, onClick = { category = cat }, label = { Text(cat) })
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        OutlinedTextField(
            value = description,
            onValueChange = { description = it },
            label = { Text("بيان المصروف *") },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth().testTag("expense_desc_input")
        )
        Spacer(modifier = Modifier.height(8.dp))
        MoneyTextField(amountStr, { amountStr = it }, "المبلغ (ر.ي) *", testTag = "expense_amount_input")
        Spacer(modifier = Modifier.height(8.dp))
        Text("الصندوق الدافع:", fontSize = 12.sp, fontWeight = FontWeight.Bold)
        VaultSelectorRow(selectedCode = vaultCode, onSelect = { vaultCode = it })
        ClosedDayPasswordField(
            isClosedDay = isClosedDay,
            password = password,
            onPasswordChange = { password = it }
        )
        Spacer(modifier = Modifier.height(14.dp))
        PillButton(
            text = if (isSubmitting) "جاري الحفظ..." else "حفظ المصروف",
            containerColor = ExpenseYellow,
            contentColor = DarkInk,
            icon = Icons.Filled.Save,
            enabled = !isSubmitting,
            onClick = {
                onSubmit(category, description, amountStr.toDoubleOrNull() ?: 0.0, vaultCode, if (isClosedDay) password else null)
            },
            modifier = Modifier.fillMaxWidth(),
            testTag = "confirm_expense_button"
        )
    }
}

@Composable
private fun JournalSubView(
    state: AppState,
    onPostManualJournal: (String, String, List<JournalLine>) -> Boolean,
    onReverseJournal: (String) -> Boolean
) {
    var showManualModal by remember { mutableStateOf(false) }

    PillButton(
        text = "+ قيد يومي يدوي مزدوج",
        containerColor = NavyDeep,
        icon = Icons.Filled.EditNote,
        onClick = { showManualModal = true },
        modifier = Modifier.fillMaxWidth(),
        testTag = "add_manual_journal_button"
    )

    state.journalEntries.forEach { entry ->
        AlAmirCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    MonoDarkBadge(code = entry.id)
                    if (entry.isReversed) {
                        StatusPill("معكوس بـ ${entry.reversedById}", DangerRedSoft, DangerRed)
                    } else if (entry.isManual) {
                        StatusPill("يدوي", VaultPurpleSoft, VaultPurple)
                    } else {
                        StatusPill("تلقائي", VaultBlueSoft, VaultBlue)
                    }
                }
                Text(Formatters.dateTime(entry.timestampMillis), fontSize = 11.sp, color = MutedText)
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(entry.description, fontWeight = FontWeight.Bold, color = DarkInk, fontSize = 13.sp)
            Spacer(modifier = Modifier.height(8.dp))

            entry.lines.forEach { line ->
                val acc = ChartOfAccounts.find(line.accountCode)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "${line.accountCode} • ${acc.name}",
                        fontSize = 12.sp,
                        color = DarkInk,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = if (line.debit > 0) "مدين ${Formatters.number(line.debit)}" else "دائن ${Formatters.number(line.credit)}",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (line.debit > 0) VaultGreen else RoyalBlue
                    )
                }
            }

            if (!entry.isReversed) {
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    PillButton(
                        text = "عكس القيد",
                        containerColor = DangerRed,
                        icon = Icons.Filled.Undo,
                        onClick = { onReverseJournal(entry.id) },
                        testTag = "reverse_jv_${entry.id}"
                    )
                }
            }
        }
    }

    if (showManualModal) {
        var desc by remember { mutableStateOf("") }
        var ref by remember { mutableStateOf("") }
        var debitCode by remember { mutableStateOf(ChartOfAccounts.EXP_OPERATING) }
        var creditCode by remember { mutableStateOf(ChartOfAccounts.MAIN_TREASURY) }
        var amountStr by remember { mutableStateOf("") }

        AlAmirModalDialog(title = "قيد يومي يدوي متوازن", badgeCode = "JV-NEW", onDismiss = { showManualModal = false }) {
            OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("البيان / الوصف *") }, singleLine = true, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth())
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedTextField(value = ref, onValueChange = { ref = it }, label = { Text("المرجع (اختياري)") }, singleLine = true, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth())
            Spacer(modifier = Modifier.height(8.dp))
            Text("الحساب المدين (من حـ/):", fontWeight = FontWeight.Bold, fontSize = 12.sp)
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                ChartOfAccounts.all.forEach { acc ->
                    FilterChip(selected = debitCode == acc.code, onClick = { debitCode = acc.code }, label = { Text("${acc.code} ${acc.name}", fontSize = 11.sp) })
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text("الحساب الدائن (إلى حـ/):", fontWeight = FontWeight.Bold, fontSize = 12.sp)
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                ChartOfAccounts.all.forEach { acc ->
                    FilterChip(selected = creditCode == acc.code, onClick = { creditCode = acc.code }, label = { Text("${acc.code} ${acc.name}", fontSize = 11.sp) })
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            MoneyTextField(amountStr, { amountStr = it }, "المبلغ المتوازن (ر.ي) *")
            Spacer(modifier = Modifier.height(14.dp))
            PillButton(
                text = "ترحيل القيد",
                containerColor = NavyDeep,
                onClick = {
                    val amt = amountStr.toDoubleOrNull() ?: 0.0
                    val ok = onPostManualJournal(
                        desc,
                        ref,
                        listOf(
                            JournalLine(debitCode, amt, 0.0, desc),
                            JournalLine(creditCode, 0.0, amt, desc)
                        )
                    )
                    if (ok) showManualModal = false
                },
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}
