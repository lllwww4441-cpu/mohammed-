package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CompareArrows
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.LockClock
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.AccountingEngine
import com.example.data.VaultSummary
import com.example.model.AppState
import com.example.model.ChartOfAccounts
import com.example.model.ClosingReport
import com.example.model.PrintOperation
import com.example.model.ShopSettings
import com.example.ui.components.*
import com.example.ui.theme.*
import com.example.util.Formatters
import com.example.util.PrintHelper

@Composable
fun VaultsScreen(
    state: AppState,
    isSubmitting: Boolean,
    isClosedDay: (Long) -> Boolean,
    onOpenTransfer: () -> Unit,
    onOpenClosing: () -> Unit,
    onViewReport: (ClosingReport) -> Unit,
    onAddPrintOpeningBalance: (amount: Double, note: String) -> Boolean,
    onRecordPrintOp: (printType: String, quantity: Int, unitPrice: Double, vaultCode: String, note: String) -> Boolean,
    onEditPrintOp: (opId: String, printType: String, quantity: Int, unitPrice: Double, vaultCode: String, note: String, managerPassword: String?) -> Boolean,
    onDeletePrintOp: (opId: String, managerPassword: String?) -> Boolean
) {
    var showNewPrintModal by remember { mutableStateOf(false) }
    var showPrintOpeningModal by remember { mutableStateOf(false) }
    var editPrintTarget by remember { mutableStateOf<PrintOperation?>(null) }
    var deletePrintTarget by remember { mutableStateOf<PrintOperation?>(null) }

    val allVaults = listOf(
        ChartOfAccounts.MAIN_TREASURY,
        ChartOfAccounts.VAULT_ACCESSORIES,
        ChartOfAccounts.VAULT_REPAIR,
        ChartOfAccounts.VAULT_WALLETS,
        ChartOfAccounts.VAULT_EXPENSES,
        ChartOfAccounts.VAULT_PRINT
    ).map { AccountingEngine.getVaultSummary(state.journalEntries, it) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SlateBg)
            .verticalScroll(rememberScrollState())
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            PillButton(
                text = "تحويل / تغذية صندوق",
                containerColor = NavyDeep,
                icon = Icons.AutoMirrored.Filled.CompareArrows,
                onClick = onOpenTransfer,
                modifier = Modifier.weight(1f),
                testTag = "vaults_transfer_button"
            )
            PillButton(
                text = "إقفال اليومية وإصدار التقرير",
                containerColor = VaultGreen,
                icon = Icons.Filled.LockClock,
                onClick = onOpenClosing,
                modifier = Modifier.weight(1f),
                testTag = "vaults_close_day_button"
            )
        }

        // Print Vault Dedicated Operations Card (1015)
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
                    MonoDarkBadge(code = ChartOfAccounts.VAULT_PRINT)
                    Text(
                        text = "عمليات صندوق الطباعة والتصوير",
                        style = MaterialTheme.typography.titleMedium,
                        color = DarkInk
                    )
                }
                StatusPill(
                    label = "${state.printOperations.count { !it.isCancelled }} نشطة",
                    bgColor = VaultTealSoft,
                    textColor = VaultTeal
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PillButton(
                    text = "+ عملية طباعة",
                    containerColor = VaultTeal,
                    icon = Icons.Filled.Print,
                    onClick = { showNewPrintModal = true },
                    modifier = Modifier.weight(1f),
                    testTag = "new_print_op_button"
                )
                PillButton(
                    text = "+ رصيد افتتاحي",
                    containerColor = NavyDeep,
                    icon = Icons.Filled.Savings,
                    onClick = { showPrintOpeningModal = true },
                    modifier = Modifier.weight(1f),
                    testTag = "print_vault_opening_button"
                )
            }

            if (state.printOperations.isNotEmpty()) {
                Spacer(modifier = Modifier.height(12.dp))
                state.printOperations.forEach { op ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (op.isCancelled) DangerRedSoft.copy(alpha = 0.45f) else SlateBg,
                        border = BorderStroke(1.dp, CardBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    MonoDarkBadge(code = op.id)
                                    Text(op.printType, fontWeight = FontWeight.Bold, color = DarkInk, fontSize = 13.sp)
                                }
                                if (op.isCancelled) {
                                    StatusPill("ملغاة", DangerRedSoft, DangerRed)
                                } else {
                                    Text(
                                        text = Formatters.money(op.totalAmount),
                                        fontWeight = FontWeight.ExtraBold,
                                        color = VaultTeal
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "العدد: ${op.quantity} × ${Formatters.money(op.unitPrice)} | الصندوق: ${op.vaultCode}${if (op.note.isNotBlank()) " | ${op.note}" else ""}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MutedText
                            )
                            Text(
                                text = Formatters.dateTime(op.createdAtMillis),
                                fontSize = 11.sp,
                                color = MutedText
                            )
                            if (!op.isCancelled) {
                                Spacer(modifier = Modifier.height(8.dp))
                                EditDeleteActionRow(
                                    onEdit = { editPrintTarget = op },
                                    onDelete = { deletePrintTarget = op },
                                    editTestTag = "edit_print_${op.id}",
                                    deleteTestTag = "delete_print_${op.id}"
                                )
                            }
                        }
                    }
                }
            }
        }

        allVaults.forEach { vault ->
            VaultFullCard(vault)
        }

        if (state.closingReports.isNotEmpty()) {
            AlAmirCard {
                Text(
                    text = "آخر تقارير الإقفال الصادرة",
                    style = MaterialTheme.typography.titleMedium,
                    color = DarkInk
                )
                Spacer(modifier = Modifier.height(8.dp))
                state.closingReports.take(5).forEach { report ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = SlateBg,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                MonoDarkBadge(code = report.id)
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "${Formatters.dateTime(report.createdAtMillis)} • ${Formatters.money(report.totalCounted)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MutedText
                                )
                            }
                            PillButton(
                                text = "عرض التقرير",
                                containerColor = ToolsIndigo,
                                onClick = { onViewReport(report) }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showNewPrintModal) {
        PrintOperationModal(
            title = "تسجيل عملية طباعة جديدة",
            badgeCode = "PRT-NEW",
            initialType = "طباعة مستندات ملون",
            initialQty = 1,
            initialPrice = 200.0,
            initialVaultCode = ChartOfAccounts.VAULT_PRINT,
            initialNote = "",
            isClosedDay = false,
            isSubmitting = isSubmitting,
            onDismiss = { showNewPrintModal = false },
            onSubmit = { type, qty, price, vault, note, _ ->
                val ok = onRecordPrintOp(type, qty, price, vault, note)
                if (ok) showNewPrintModal = false
                ok
            }
        )
    }

    editPrintTarget?.let { target ->
        val closed = isClosedDay(target.createdAtMillis)
        PrintOperationModal(
            title = "تعديل عملية طباعة",
            badgeCode = target.id,
            initialType = target.printType,
            initialQty = target.quantity,
            initialPrice = target.unitPrice,
            initialVaultCode = target.vaultCode,
            initialNote = target.note,
            isClosedDay = closed,
            isSubmitting = false,
            onDismiss = { editPrintTarget = null },
            onSubmit = { type, qty, price, vault, note, pwd ->
                val ok = onEditPrintOp(target.id, type, qty, price, vault, note, pwd)
                if (ok) editPrintTarget = null
                ok
            }
        )
    }

    deletePrintTarget?.let { target ->
        ConfirmDeleteDialog(
            title = "حذف عملية طباعة ${target.id}",
            summary = "${target.printType} × ${target.quantity} — ${Formatters.money(target.totalAmount)}",
            isClosedDay = isClosedDay(target.createdAtMillis),
            onDismiss = { deletePrintTarget = null },
            onConfirm = { pwd -> onDeletePrintOp(target.id, pwd) }
        )
    }

    if (showPrintOpeningModal) {
        var amtStr by remember { mutableStateOf("") }
        var note by remember { mutableStateOf("") }
        AlAmirModalDialog(
            title = "رصيد افتتاحي / دعم لصندوق الطباعة",
            badgeCode = "1015",
            onDismiss = { showPrintOpeningModal = false }
        ) {
            MoneyTextField(
                value = amtStr,
                onValueChange = { amtStr = it },
                label = "المبلغ (ر.ي) *",
                testTag = "print_opening_amount_input"
            )
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text("ملاحظة (اختياري)") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(14.dp))
            PillButton(
                text = "اعتماد الرصيد الافتتاحي",
                containerColor = VaultTeal,
                icon = Icons.Filled.AddCircle,
                onClick = {
                    val ok = onAddPrintOpeningBalance(amtStr.toDoubleOrNull() ?: 0.0, note)
                    if (ok) showPrintOpeningModal = false
                },
                modifier = Modifier.fillMaxWidth(),
                testTag = "confirm_print_opening_button"
            )
        }
    }
}

@Composable
private fun PrintOperationModal(
    title: String,
    badgeCode: String,
    initialType: String,
    initialQty: Int,
    initialPrice: Double,
    initialVaultCode: String,
    initialNote: String,
    isClosedDay: Boolean,
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (type: String, qty: Int, price: Double, vaultCode: String, note: String, managerPassword: String?) -> Boolean
) {
    var printType by remember { mutableStateOf(initialType) }
    var qtyStr by remember { mutableStateOf(initialQty.toString()) }
    var priceStr by remember { mutableStateOf(initialPrice.toLong().toString()) }
    var vaultCode by remember { mutableStateOf(initialVaultCode) }
    var note by remember { mutableStateOf(initialNote) }
    var password by remember { mutableStateOf("") }

    val qty = qtyStr.toIntOrNull() ?: 0
    val price = priceStr.toDoubleOrNull() ?: 0.0
    val total = qty * price

    AlAmirModalDialog(title = title, badgeCode = badgeCode, onDismiss = onDismiss) {
        Text("اختر نوع الطباعة أو اكتبه:", fontWeight = FontWeight.Bold, fontSize = 12.sp)
        Spacer(modifier = Modifier.height(6.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            listOf("طباعة مستندات ملون", "تصوير أوراق A4", "تغليف حراري", "سحب صور شخصية", "مسح ضوئي وإرسال").forEach { preset ->
                FilterChip(
                    selected = printType == preset,
                    onClick = { printType = preset },
                    label = { Text(preset, fontSize = 12.sp) }
                )
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        OutlinedTextField(
            value = printType,
            onValueChange = { printType = it },
            label = { Text("نوع الطباعة *") },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("print_type_input")
        )
        Spacer(modifier = Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MoneyTextField(
                value = qtyStr,
                onValueChange = { qtyStr = it.filter { c -> c.isDigit() } },
                label = "العدد *",
                modifier = Modifier.weight(1f),
                testTag = "print_qty_input"
            )
            MoneyTextField(
                value = priceStr,
                onValueChange = { priceStr = it },
                label = "سعر الوحدة *",
                modifier = Modifier.weight(1f),
                testTag = "print_price_input"
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = VaultTealSoft,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(12.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("الإجمالي المحسوب:", fontWeight = FontWeight.Bold, color = DarkInk)
                Text(Formatters.money(total), fontWeight = FontWeight.ExtraBold, color = VaultTeal)
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text("الصندوق المستلم (افتراضياً صندوق الطباعة 1015):", fontWeight = FontWeight.Bold, fontSize = 12.sp)
        VaultSelectorRow(selectedCode = vaultCode, onSelect = { vaultCode = it })
        Spacer(modifier = Modifier.height(8.dp))
        OutlinedTextField(
            value = note,
            onValueChange = { note = it },
            label = { Text("ملاحظة (اختياري)") },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth()
        )

        ClosedDayPasswordField(
            isClosedDay = isClosedDay,
            password = password,
            onPasswordChange = { password = it }
        )

        Spacer(modifier = Modifier.height(14.dp))
        PillButton(
            text = "حفظ عملية الطباعة",
            containerColor = VaultTeal,
            enabled = !isSubmitting,
            onClick = {
                onSubmit(printType, qty, price, vaultCode, note, if (isClosedDay) password else null)
            },
            modifier = Modifier.fillMaxWidth(),
            testTag = "save_print_op_button"
        )
    }
}

@Composable
private fun VaultFullCard(vault: VaultSummary) {
    val accent = vaultAccentColor(vault.code)
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = CardWhite,
        shadowElevation = 2.dp,
        border = BorderStroke(1.dp, CardBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(modifier = Modifier.height(IntrinsicSize.Min)) {
            Box(
                modifier = Modifier
                    .width(8.dp)
                    .fillMaxHeight()
                    .background(accent)
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        MonoDarkBadge(code = vault.code)
                        Text(
                            text = vault.name,
                            style = MaterialTheme.typography.titleMedium,
                            color = DarkInk
                        )
                    }
                    Text(
                        text = Formatters.money(vault.balance),
                        color = if (vault.balance < 0) DangerRed else DarkInk,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 18.sp
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = vault.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MutedText
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = VaultGreenSoft,
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text("الداخل (مدين)", fontSize = 11.sp, color = Color(0xFF065F46))
                            Text(
                                Formatters.money(vault.totalInDebit),
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF065F46)
                            )
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = DangerRedSoft,
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text("الخارج (دائن)", fontSize = 11.sp, color = DangerRed)
                            Text(
                                Formatters.money(vault.totalOutCredit),
                                fontWeight = FontWeight.Bold,
                                color = DangerRed
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun VaultTransferModal(
    state: AppState,
    onDismiss: () -> Unit,
    onSubmit: (from: String, to: String, amount: Double, note: String) -> Boolean
) {
    var fromCode by remember { mutableStateOf(ChartOfAccounts.MAIN_TREASURY) }
    var toCode by remember { mutableStateOf(ChartOfAccounts.VAULT_PRINT) }
    var amountStr by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }

    AlAmirModalDialog(
        title = "تحويل / تغذية صندوق",
        badgeCode = "TRF",
        onDismiss = onDismiss
    ) {
        Text("من صندوق (المصدر - دائن)", fontWeight = FontWeight.Bold, fontSize = 13.sp)
        Spacer(modifier = Modifier.height(6.dp))
        VaultSelectorRow(selectedCode = fromCode, onSelect = { fromCode = it })
        Text(
            text = "الرصيد الحالي: ${Formatters.money(AccountingEngine.getAccountBalance(state.journalEntries, fromCode))}",
            style = MaterialTheme.typography.bodySmall,
            color = MutedText
        )

        Spacer(modifier = Modifier.height(12.dp))
        Text("إلى صندوق (المستلم - مدين)", fontWeight = FontWeight.Bold, fontSize = 13.sp)
        Spacer(modifier = Modifier.height(6.dp))
        VaultSelectorRow(selectedCode = toCode, onSelect = { toCode = it })

        Spacer(modifier = Modifier.height(12.dp))
        MoneyTextField(
            value = amountStr,
            onValueChange = { amountStr = it },
            label = "المبلغ (ر.ي)",
            testTag = "transfer_amount_input"
        )
        Spacer(modifier = Modifier.height(10.dp))
        OutlinedTextField(
            value = note,
            onValueChange = { note = it },
            label = { Text("ملاحظة التحويل (اختياري)") },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(16.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            PillButton(
                text = "اعتماد التحويل",
                containerColor = NavyDeep,
                onClick = {
                    val amt = amountStr.toDoubleOrNull() ?: 0.0
                    if (onSubmit(fromCode, toCode, amt, note)) onDismiss()
                },
                modifier = Modifier.weight(1f),
                testTag = "confirm_transfer_button"
            )
            OutlinedButton(
                onClick = onDismiss,
                shape = RoundedCornerShape(50),
                modifier = Modifier.defaultMinSize(minHeight = 48.dp)
            ) {
                Text("إلغاء")
            }
        }
    }
}

@Composable
fun DailyClosingModal(
    state: AppState,
    onDismiss: () -> Unit,
    onConfirmClosing: (counted: Map<String, Double>, transferToMain: Boolean) -> Boolean
) {
    val expectedMap = remember(state.journalEntries) {
        ChartOfAccounts.vaultCodes.associateWith {
            AccountingEngine.getAccountBalance(state.journalEntries, it)
        }
    }
    val countedInputs = remember {
        mutableStateMapOf<String, String>().apply {
            expectedMap.forEach { (code, bal) ->
                put(code, bal.toLong().toString())
            }
        }
    }
    var transferPositive by remember { mutableStateOf(true) }

    AlAmirModalDialog(
        title = "إقفال اليومية وتسوية الصناديق",
        badgeCode = "CLS",
        onDismiss = onDismiss
    ) {
        Text(
            text = "أدخل الجرد الفعلي لكل صندوق بما فيها صندوق الطباعة (1015). عند وجود فرق يُسجَّل قيد عجز (5300) أو زيادة (4090) تلقائياً.",
            style = MaterialTheme.typography.bodySmall,
            color = MutedText
        )
        Spacer(modifier = Modifier.height(12.dp))

        ChartOfAccounts.vaultCodes.forEach { code ->
            val acc = ChartOfAccounts.find(code)
            val expected = expectedMap[code] ?: 0.0
            val counted = countedInputs[code]?.toDoubleOrNull() ?: 0.0
            val diff = counted - expected

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = SlateBg,
                border = BorderStroke(1.dp, CardBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp)
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            MonoDarkBadge(code = code)
                            Text(acc.name, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        }
                        Text(
                            text = "المتوقع: ${Formatters.money(expected)}",
                            fontSize = 12.sp,
                            color = MutedText,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    MoneyTextField(
                        value = countedInputs[code] ?: "",
                        onValueChange = { countedInputs[code] = it },
                        label = "الجرد الفعلي لصندوق $code",
                        testTag = "closing_input_$code"
                    )
                    if (kotlin.math.abs(diff) >= 0.01) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = if (diff > 0) "زيادة تلقائية: +${Formatters.money(diff)}" else "عجز تلقائي: ${Formatters.money(diff)}",
                            color = if (diff > 0) VaultGreen else DangerRed,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            Checkbox(
                checked = transferPositive,
                onCheckedChange = { transferPositive = it }
            )
            Text(
                text = "ترحيل أرصدة الصناديق الإيجابية إلى الخزينة الرئيسية (1010)",
                style = MaterialTheme.typography.bodySmall,
                color = DarkInk,
                fontWeight = FontWeight.Medium
            )
        }

        Spacer(modifier = Modifier.height(14.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            PillButton(
                text = "اعتماد الإقفال وإصدار التقرير",
                containerColor = VaultGreen,
                onClick = {
                    val map = ChartOfAccounts.vaultCodes.associateWith {
                        countedInputs[it]?.toDoubleOrNull() ?: 0.0
                    }
                    onConfirmClosing(map, transferPositive)
                },
                modifier = Modifier.weight(1f),
                testTag = "confirm_closing_button"
            )
            OutlinedButton(
                onClick = onDismiss,
                shape = RoundedCornerShape(50),
                modifier = Modifier.defaultMinSize(minHeight = 48.dp)
            ) {
                Text("إلغاء")
            }
        }
    }
}

@Composable
fun ClosingReportModal(
    report: ClosingReport,
    shopSettings: ShopSettings,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current

    AlAmirModalDialog(
        title = "تقرير إقفال اليومية",
        badgeCode = report.id,
        onDismiss = onDismiss
    ) {
        Text(
            text = "${shopSettings.shopName.ifBlank { "الأصيل فون" }} • ${Formatters.dateTime(report.createdAtMillis)}",
            style = MaterialTheme.typography.bodySmall,
            color = MutedText
        )
        Text(
            text = "المسؤول / الحساب: ${report.operatorEmail}",
            style = MaterialTheme.typography.bodySmall,
            color = MutedText
        )
        Spacer(modifier = Modifier.height(12.dp))

        Text("ملخص الصناديق المستقلة", fontWeight = FontWeight.Bold, color = DarkInk)
        Spacer(modifier = Modifier.height(6.dp))

        report.vaultLines.forEach { line ->
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = SlateBg,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 3.dp)
            ) {
                Row(
                    modifier = Modifier.padding(10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("${line.accountCode} • ${line.accountName}", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        Text(
                            "المتوقع: ${Formatters.money(line.expectedAmount)} | المعدود: ${Formatters.money(line.countedAmount)}",
                            fontSize = 11.sp,
                            color = MutedText
                        )
                    }
                    if (line.isMatched) {
                        StatusPill("مطابق", VaultGreenSoft, Color(0xFF065F46))
                    } else {
                        StatusPill(
                            "فرق ${Formatters.number(line.difference)}",
                            DangerRedSoft,
                            DangerRed
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
        ReportSummaryRow("إيراد الصيانة والبرمجة", Formatters.money(report.repairAndProgRevenue))
        ReportSummaryRow("مبيعات الإكسسوارات", Formatters.money(report.accessoriesSales))
        ReportSummaryRow("عمولات الرصيد والمحافظ", Formatters.money(report.walletCommissions))
        ReportSummaryRow("إيرادات الطباعة (1015)", Formatters.money(report.printRevenue))
        ReportSummaryRow("المصاريف التشغيلية", Formatters.money(report.operatingExpenses))
        ReportSummaryRow("أدوات البرمجة والاشتراكات", Formatters.money(report.toolsExpenses))
        ReportSummaryRow("إجمالي المعدود بالصناديق", Formatters.money(report.totalCounted))
        HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp), color = CardBorder)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("صافي الربح التراكمي", fontWeight = FontWeight.ExtraBold, color = DarkInk)
            Text(
                text = Formatters.money(report.netProfit),
                fontWeight = FontWeight.ExtraBold,
                color = if (report.netProfit < 0) DangerRed else VaultGreen
            )
        }

        Spacer(modifier = Modifier.height(16.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            PillButton(
                text = "طباعة التقرير",
                containerColor = ToolsIndigo,
                icon = Icons.Filled.Print,
                onClick = { PrintHelper.printClosingReport(context, report, shopSettings) },
                modifier = Modifier.weight(1f),
                testTag = "print_closing_report_button"
            )
            PillButton(
                text = "إغلاق",
                containerColor = NavyDeep,
                onClick = onDismiss,
                modifier = Modifier.weight(1f),
                testTag = "close_report_modal_button"
            )
        }
    }
}

@Composable
private fun ReportSummaryRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MutedText)
        Text(value, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold, color = DarkInk)
    }
}
