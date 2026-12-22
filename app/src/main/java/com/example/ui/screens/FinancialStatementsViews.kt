package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.Balance
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.TrendingDown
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
import com.example.model.AppState
import com.example.model.ChartOfAccounts
import com.example.model.Party
import com.example.model.PartyType
import com.example.model.PartyVoucher
import com.example.ui.components.*
import com.example.ui.theme.*
import com.example.util.Formatters
import com.example.util.PrintHelper

@Composable
fun TrialBalanceView(state: AppState) {
    val rows = remember(state.journalEntries) {
        AccountingEngine.computeTrialBalance(state.journalEntries)
    }
    val totalDr = rows.sumOf { it.totalDebit }
    val totalCr = rows.sumOf { it.totalCredit }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        AlAmirCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("ميزان المراجعة الفعلي", style = MaterialTheme.typography.titleMedium, color = DarkInk)
                StatusPill(
                    label = if (kotlin.math.abs(totalDr - totalCr) < 0.01) "متزن 100%" else "غير متزن",
                    bgColor = VaultGreenSoft,
                    textColor = Color(0xFF065F46)
                )
            }
            Spacer(modifier = Modifier.height(10.dp))

            rows.forEach { row ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = SlateBg,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 3.dp)
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                MonoDarkBadge(code = row.accountCode)
                                Text(row.accountName, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            }
                            Text(
                                text = Formatters.money(row.netBalance),
                                fontWeight = FontWeight.ExtraBold,
                                color = if (row.netBalance < 0) DangerRed else DarkInk
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("مدين: ${Formatters.number(row.totalDebit)}", fontSize = 11.sp, color = VaultGreen)
                            Text("دائن: ${Formatters.number(row.totalCredit)}", fontSize = 11.sp, color = RoyalBlue)
                        }
                    }
                }
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp), color = CardBorder)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("إجمالي المدين: ${Formatters.money(totalDr)}", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = VaultGreen)
                Text("إجمالي الدائن: ${Formatters.money(totalCr)}", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = RoyalBlue)
            }
        }
    }
}

@Composable
fun BalanceSheetView(state: AppState) {
    val bs = remember(state.journalEntries) {
        AccountingEngine.computeBalanceSheet(state)
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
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
                    Icon(Icons.Filled.Balance, contentDescription = null, tint = ToolsIndigo)
                    Text("الميزانية العمومية", style = MaterialTheme.typography.titleMedium, color = DarkInk)
                }
                StatusPill(
                    label = if (bs.isBalanced) "متوازنة (الأصول = الخصوم + الملكية)" else "يوجد فرق",
                    bgColor = if (bs.isBalanced) VaultGreenSoft else DangerRedSoft,
                    textColor = if (bs.isBalanced) Color(0xFF065F46) else DangerRed
                )
            }
        }

        AlAmirCard {
            Text("الأصول", style = MaterialTheme.typography.titleMedium, color = VaultBlue)
            Spacer(modifier = Modifier.height(6.dp))
            Text("الأصول المتداولة", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = MutedText)
            bs.currentAssets.forEach { row ->
                BsLineRow("${row.accountCode} • ${row.accountName}", row.netBalance)
            }
            BsLineRow("إجمالي الأصول المتداولة", bs.totalCurrentAssets, isBold = true)

            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp), color = CardBorder)
            Text("الأصول الثابتة (بالصافي)", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = MutedText)
            BsLineRow("1500 • الأصول الثابتة (بالتكلفة)", bs.fixedAssetsGross)
            BsLineRow("1590 • (-) مجمع الإهلاك", -bs.accumDepreciation)
            BsLineRow("صافي الأصول الثابتة", bs.netFixedAssets, isBold = true)

            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp), color = CardBorder)
            BsLineRow("إجمالي الأصول", bs.totalAssets, isBold = true, highlightColor = VaultBlue)
        }

        AlAmirCard {
            Text("الالتزامات وحقوق الملكية", style = MaterialTheme.typography.titleMedium, color = VaultPurple)
            Spacer(modifier = Modifier.height(6.dp))
            bs.liabilities.forEach { row ->
                BsLineRow("${row.accountCode} • ${row.accountName}", row.netBalance)
            }
            BsLineRow("3010 • رأس المال", bs.capital)
            BsLineRow("صافي الأرباح (الإيرادات - المصاريف)", bs.netProfit)
            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp), color = CardBorder)
            BsLineRow("إجمالي الالتزامات وحقوق الملكية", bs.totalLiabilitiesAndEquity, isBold = true, highlightColor = VaultPurple)
        }
    }
}

@Composable
private fun BsLineRow(
    label: String,
    amount: Double,
    isBold: Boolean = false,
    highlightColor: Color? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            fontWeight = if (isBold) FontWeight.Bold else FontWeight.Normal,
            fontSize = if (isBold) 14.sp else 13.sp,
            color = highlightColor ?: DarkInk
        )
        Text(
            text = Formatters.money(amount),
            fontWeight = if (isBold) FontWeight.ExtraBold else FontWeight.Medium,
            fontSize = if (isBold) 14.sp else 13.sp,
            color = when {
                amount < 0 -> DangerRed
                highlightColor != null -> highlightColor
                else -> DarkInk
            }
        )
    }
}

@Composable
fun FixedAssetsView(
    state: AppState,
    onAddAsset: (name: String, cost: Double, monthlyDep: Double, vaultCode: String) -> Boolean,
    onPostDepreciation: (assetId: String?) -> Boolean
) {
    var showAddModal by remember { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            PillButton(
                text = "+ شراء أصل ثابت",
                containerColor = NavyDeep,
                icon = Icons.Filled.AddCircle,
                onClick = { showAddModal = true },
                modifier = Modifier.weight(1f),
                testTag = "add_fixed_asset_button"
            )
            PillButton(
                text = "ترحيل إهلاك شهري للكل",
                containerColor = ToolsIndigo,
                icon = Icons.Filled.TrendingDown,
                onClick = { onPostDepreciation(null) },
                modifier = Modifier.weight(1f),
                testTag = "post_all_depreciation_button"
            )
        }

        state.fixedAssets.forEach { asset ->
            AlAmirCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(asset.name, style = MaterialTheme.typography.titleMedium, color = DarkInk, modifier = Modifier.weight(1f))
                    MonoDarkBadge(code = "1500")
                }
                Text("تاريخ الشراء: ${asset.purchasedAtText}", style = MaterialTheme.typography.bodySmall, color = MutedText)
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(shape = RoundedCornerShape(10.dp), color = SlateBg, modifier = Modifier.weight(1f)) {
                        Column(modifier = Modifier.padding(8.dp)) {
                            Text("التكلفة", fontSize = 11.sp, color = MutedText)
                            Text(Formatters.money(asset.purchaseCost), fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }
                    }
                    Surface(shape = RoundedCornerShape(10.dp), color = DangerRedSoft, modifier = Modifier.weight(1f)) {
                        Column(modifier = Modifier.padding(8.dp)) {
                            Text("مجمع الإهلاك", fontSize = 11.sp, color = DangerRed)
                            Text(Formatters.money(asset.accumulatedDepreciation), fontWeight = FontWeight.Bold, fontSize = 12.sp, color = DangerRed)
                        }
                    }
                    Surface(shape = RoundedCornerShape(10.dp), color = VaultGreenSoft, modifier = Modifier.weight(1f)) {
                        Column(modifier = Modifier.padding(8.dp)) {
                            Text("القيمة الدفترية", fontSize = 11.sp, color = Color(0xFF065F46))
                            Text(Formatters.money(asset.bookValue), fontWeight = FontWeight.Bold, fontSize = 12.sp, color = Color(0xFF065F46))
                        }
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("الإهلاك الشهري: ${Formatters.money(asset.monthlyDepreciation)}", fontSize = 12.sp, color = MutedText)
                    PillButton(
                        text = "ترحيل إهلاك",
                        containerColor = ToolsIndigo,
                        onClick = { onPostDepreciation(asset.id) }
                    )
                }
            }
        }
    }

    if (showAddModal) {
        var name by remember { mutableStateOf("") }
        var costStr by remember { mutableStateOf("") }
        var depStr by remember { mutableStateOf("") }
        var vaultCode by remember { mutableStateOf(ChartOfAccounts.MAIN_TREASURY) }

        AlAmirModalDialog(title = "شراء أصل ثابت جديد", badgeCode = "1500", onDismiss = { showAddModal = false }) {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("اسم الأصل الثابت *") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(8.dp))
            MoneyTextField(costStr, { costStr = it }, "تكلفة الشراء (ر.ي) *")
            Spacer(modifier = Modifier.height(8.dp))
            MoneyTextField(depStr, { depStr = it }, "قسط الإهلاك الشهري (ر.ي)")
            Spacer(modifier = Modifier.height(8.dp))
            Text("طريقة الدفع / الصندوق:", fontSize = 12.sp, fontWeight = FontWeight.Bold)
            VaultSelectorRow(selectedCode = vaultCode, onSelect = { vaultCode = it })
            Spacer(modifier = Modifier.height(14.dp))
            PillButton(
                text = "إثبات شراء الأصل",
                containerColor = NavyDeep,
                onClick = {
                    val ok = onAddAsset(name, costStr.toDoubleOrNull() ?: 0.0, depStr.toDoubleOrNull() ?: 0.0, vaultCode)
                    if (ok) showAddModal = false
                },
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
fun DebtsAndPartiesView(
    state: AppState,
    isClosedDay: (Long) -> Boolean,
    onRecordVoucher: (partyId: String, amount: Double, vaultCode: String, note: String) -> Boolean,
    onEditVoucher: (voucherId: String, amount: Double, vaultCode: String, note: String, managerPassword: String?) -> Boolean,
    onDeleteVoucher: (voucherId: String, managerPassword: String?) -> Boolean,
    onAddParty: (name: String, phone: String, type: PartyType) -> Boolean
) {
    val context = LocalContext.current
    var voucherParty by remember { mutableStateOf<Party?>(null) }
    var statementParty by remember { mutableStateOf<Party?>(null) }
    var editVoucherTarget by remember { mutableStateOf<PartyVoucher?>(null) }
    var deleteVoucherTarget by remember { mutableStateOf<PartyVoucher?>(null) }
    var showAddPartyModal by remember { mutableStateOf(false) }

    val customers = state.parties.filter { it.type == PartyType.CUSTOMER }
    val suppliers = state.parties.filter { it.type == PartyType.SUPPLIER }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        PillButton(
            text = "+ إضافة عميل أو مورد جديد",
            containerColor = NavyDeep,
            icon = Icons.Filled.AddCircle,
            onClick = { showAddPartyModal = true },
            modifier = Modifier.fillMaxWidth()
        )

        AlAmirCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("العملاء (ذمم مدينة)", style = MaterialTheme.typography.titleMedium, color = VaultBlue)
                MonoDarkBadge(code = "1100")
            }
            Spacer(modifier = Modifier.height(8.dp))
            customers.forEach { c ->
                PartyRow(
                    party = c,
                    buttonLabel = "سند قبض",
                    buttonColor = VaultGreen,
                    onVoucherClick = { voucherParty = c },
                    onStatementClick = { statementParty = c }
                )
            }
        }

        AlAmirCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("الموردون (ذمم دائنة)", style = MaterialTheme.typography.titleMedium, color = VaultOrange)
                MonoDarkBadge(code = "2010")
            }
            Spacer(modifier = Modifier.height(8.dp))
            suppliers.forEach { s ->
                PartyRow(
                    party = s,
                    buttonLabel = "سند صرف",
                    buttonColor = VaultOrange,
                    onVoucherClick = { voucherParty = s },
                    onStatementClick = { statementParty = s }
                )
            }
        }

        if (state.partyVouchers.isNotEmpty()) {
            AlAmirCard {
                Text("سجل سندات القبض والصرف", style = MaterialTheme.typography.titleMedium, color = DarkInk)
                Spacer(modifier = Modifier.height(6.dp))
                state.partyVouchers.forEach { v ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (v.isCancelled) DangerRedSoft.copy(alpha = 0.4f) else SlateBg,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        MonoDarkBadge(code = v.id)
                                        Text("${v.type.label} (${v.partyName})", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                        if (v.isCancelled) {
                                            StatusPill("ملغى", DangerRedSoft, DangerRed)
                                        }
                                    }
                                    Text(
                                        text = "${Formatters.dateTime(v.createdAtMillis)} • صندوق: ${v.vaultCode}${if (v.note.isNotBlank()) " • ${v.note}" else ""}",
                                        fontSize = 11.sp,
                                        color = MutedText
                                    )
                                }
                                Text(Formatters.money(v.amount), fontWeight = FontWeight.ExtraBold, color = DarkInk)
                            }
                            if (!v.isCancelled) {
                                Spacer(modifier = Modifier.height(8.dp))
                                EditDeleteActionRow(
                                    onEdit = { editVoucherTarget = v },
                                    onDelete = { deleteVoucherTarget = v },
                                    editTestTag = "edit_voucher_${v.id}",
                                    deleteTestTag = "delete_voucher_${v.id}"
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    voucherParty?.let { party ->
        var amountStr by remember { mutableStateOf(party.balance.coerceAtLeast(0.0).toLong().toString()) }
        var vaultCode by remember { mutableStateOf(ChartOfAccounts.MAIN_TREASURY) }
        var note by remember { mutableStateOf("") }
        val isCustomer = party.type == PartyType.CUSTOMER

        AlAmirModalDialog(
            title = if (isCustomer) "سند قبض من عميل" else "سند صرف لمورد",
            badgeCode = if (isCustomer) "1100" else "2010",
            onDismiss = { voucherParty = null }
        ) {
            Text("الطرف: ${party.name}", fontWeight = FontWeight.Bold)
            Text("الرصيد الحالي: ${Formatters.money(party.balance)}", color = MutedText, fontSize = 13.sp)
            Spacer(modifier = Modifier.height(10.dp))
            MoneyTextField(amountStr, { amountStr = it }, "المبلغ (ر.ي) *", testTag = "voucher_amount_input")
            Spacer(modifier = Modifier.height(8.dp))
            Text(if (isCustomer) "الصندوق المستلم (مدين):" else "الصندوق الدافع (دائن):", fontSize = 12.sp, fontWeight = FontWeight.Bold)
            VaultSelectorRow(selectedCode = vaultCode, onSelect = { vaultCode = it })
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text("بيان السند") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(14.dp))
            PillButton(
                text = if (isCustomer) "اعتماد سند القبض" else "اعتماد سند الصرف",
                containerColor = if (isCustomer) VaultGreen else VaultOrange,
                onClick = {
                    val ok = onRecordVoucher(party.id, amountStr.toDoubleOrNull() ?: 0.0, vaultCode, note)
                    if (ok) voucherParty = null
                },
                modifier = Modifier.fillMaxWidth(),
                testTag = "confirm_voucher_button"
            )
        }
    }

    statementParty?.let { party ->
        val partyVouchers = state.partyVouchers.filter { it.partyId == party.id && !it.isCancelled }
        AlAmirModalDialog(
            title = "كشف حساب: ${party.name}",
            badgeCode = if (party.type == PartyType.CUSTOMER) "1100" else "2010",
            onDismiss = { statementParty = null }
        ) {
            Text(
                text = "${state.shopSettings.shopName.ifBlank { "الأصيل فون" }} • ${party.type.label}",
                fontWeight = FontWeight.Bold,
                color = NavyDeep
            )
            Text("الهاتف: ${party.phone.ifBlank { "غير مسجل" }}", fontSize = 12.sp, color = MutedText)
            Spacer(modifier = Modifier.height(8.dp))
            Surface(shape = RoundedCornerShape(12.dp), color = SlateBg, modifier = Modifier.fillMaxWidth()) {
                Row(modifier = Modifier.padding(10.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("الرصيد الحالي:", fontWeight = FontWeight.Bold)
                    Text(
                        Formatters.money(party.balance),
                        fontWeight = FontWeight.ExtraBold,
                        color = if (party.balance > 0) DangerRed else VaultGreen
                    )
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            if (partyVouchers.isEmpty()) {
                Text("لا توجد سندات نشطة مسجلة لهذا الطرف.", fontSize = 12.sp, color = MutedText)
            } else {
                partyVouchers.forEach { v ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("${v.id} (${v.type.label})", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        Text(Formatters.money(v.amount), fontSize = 12.sp)
                    }
                }
            }
            Spacer(modifier = Modifier.height(14.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PillButton(
                    text = "طباعة كشف الحساب",
                    containerColor = ToolsIndigo,
                    icon = Icons.Filled.Print,
                    onClick = { PrintHelper.printAccountStatement(context, party, state.partyVouchers, state.shopSettings) },
                    modifier = Modifier.weight(1f),
                    testTag = "print_statement_${party.id}"
                )
                PillButton(
                    text = "إغلاق",
                    containerColor = NavyDeep,
                    onClick = { statementParty = null },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }

    editVoucherTarget?.let { v ->
        var amtStr by remember { mutableStateOf(v.amount.toLong().toString()) }
        var vaultCode by remember { mutableStateOf(v.vaultCode) }
        var note by remember { mutableStateOf(v.note) }
        var password by remember { mutableStateOf("") }
        val closed = isClosedDay(v.createdAtMillis)

        AlAmirModalDialog(
            title = "تعديل ${v.type.label}",
            badgeCode = v.id,
            onDismiss = { editVoucherTarget = null }
        ) {
            Text("الطرف: ${v.partyName}", fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(8.dp))
            MoneyTextField(amtStr, { amtStr = it }, "المبلغ (ر.ي) *", testTag = "edit_voucher_amount")
            Spacer(modifier = Modifier.height(8.dp))
            Text("الصندوق:", fontSize = 12.sp, fontWeight = FontWeight.Bold)
            VaultSelectorRow(selectedCode = vaultCode, onSelect = { vaultCode = it })
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text("بيان السند") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            )
            ClosedDayPasswordField(
                isClosedDay = closed,
                password = password,
                onPasswordChange = { password = it }
            )
            Spacer(modifier = Modifier.height(14.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PillButton(
                    text = "حفظ التعديل",
                    containerColor = RoyalBlue,
                    icon = Icons.Filled.Save,
                    onClick = {
                        val ok = onEditVoucher(v.id, amtStr.toDoubleOrNull() ?: 0.0, vaultCode, note, if (closed) password else null)
                        if (ok) editVoucherTarget = null
                    },
                    modifier = Modifier.weight(1f),
                    testTag = "save_edit_voucher_button"
                )
                OutlinedButton(
                    onClick = { editVoucherTarget = null },
                    shape = RoundedCornerShape(50),
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                ) {
                    Text("إلغاء")
                }
            }
        }
    }

    deleteVoucherTarget?.let { v ->
        ConfirmDeleteDialog(
            title = "حذف / إلغاء سند ${v.id}",
            summary = "${v.type.label} — ${v.partyName}: ${Formatters.money(v.amount)}",
            isClosedDay = isClosedDay(v.createdAtMillis),
            onDismiss = { deleteVoucherTarget = null },
            onConfirm = { pwd -> onDeleteVoucher(v.id, pwd) }
        )
    }

    if (showAddPartyModal) {
        var name by remember { mutableStateOf("") }
        var phone by remember { mutableStateOf("") }
        var type by remember { mutableStateOf(PartyType.CUSTOMER) }

        AlAmirModalDialog(title = "إضافة عميل / مورد", onDismiss = { showAddPartyModal = false }) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = type == PartyType.CUSTOMER,
                    onClick = { type = PartyType.CUSTOMER },
                    label = { Text("عميل (1100)") },
                    modifier = Modifier.weight(1f)
                )
                FilterChip(
                    selected = type == PartyType.SUPPLIER,
                    onClick = { type = PartyType.SUPPLIER },
                    label = { Text("مورد (2010)") },
                    modifier = Modifier.weight(1f)
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("الاسم الكامل *") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedTextField(
                value = phone,
                onValueChange = { phone = it },
                label = { Text("رقم الهاتف") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(14.dp))
            PillButton(
                text = "حفظ",
                containerColor = NavyDeep,
                onClick = {
                    val ok = onAddParty(name, phone, type)
                    if (ok) showAddPartyModal = false
                },
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun PartyRow(
    party: Party,
    buttonLabel: String,
    buttonColor: Color,
    onVoucherClick: () -> Unit,
    onStatementClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = SlateBg,
        border = BorderStroke(1.dp, CardBorder),
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(party.name, fontWeight = FontWeight.Bold, color = DarkInk)
                    Text(
                        "الرصيد: ${Formatters.money(party.balance)}",
                        fontWeight = FontWeight.ExtraBold,
                        color = if (party.balance > 0) DangerRed else VaultGreen,
                        fontSize = 13.sp
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    PillButton(
                        text = "كشف حساب",
                        containerColor = ToolsIndigo,
                        icon = Icons.Filled.ReceiptLong,
                        onClick = onStatementClick,
                        testTag = "party_statement_${party.id}"
                    )
                    PillButton(
                        text = buttonLabel,
                        containerColor = buttonColor,
                        onClick = onVoucherClick,
                        testTag = "party_voucher_${party.id}"
                    )
                }
            }
        }
    }
}
