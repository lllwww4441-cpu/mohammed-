package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.AddCard
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.AccountingEngine
import com.example.model.AppState
import com.example.model.ChartOfAccounts
import com.example.model.WalletTransaction
import com.example.model.WalletTxType
import com.example.ui.components.*
import com.example.ui.theme.*
import com.example.util.Formatters

@Composable
fun WalletsScreen(
    state: AppState,
    isSubmitting: Boolean,
    isClosedDay: (Long) -> Boolean,
    onRecordWalletOp: (walletId: String, type: WalletTxType, amount: Double, commission: Double, phone: String) -> Boolean,
    onEditWalletOp: (txId: String, walletId: String, type: WalletTxType, amount: Double, commission: Double, phone: String, managerPassword: String?) -> Boolean,
    onDeleteWalletOp: (txId: String, managerPassword: String?) -> Boolean
) {
    var activeModalType by remember { mutableStateOf<WalletTxType?>(null) }
    var editTarget by remember { mutableStateOf<WalletTransaction?>(null) }
    var deleteTarget by remember { mutableStateOf<WalletTransaction?>(null) }
    val vault1013Balance = AccountingEngine.getAccountBalance(state.journalEntries, ChartOfAccounts.VAULT_WALLETS)
    val totalCommissions = AccountingEngine.getAccountBalance(state.journalEntries, ChartOfAccounts.REV_WALLET_COMM)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SlateBg)
            .verticalScroll(rememberScrollState())
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = VaultPurple,
            shadowElevation = 4.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("صندوق الرصيد والمحافظ (1013)", color = Color.White.copy(alpha = 0.85f), fontWeight = FontWeight.Bold)
                    MonoDarkBadge(code = "1013")
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = Formatters.money(vault1013Balance),
                    color = Color.White,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.ExtraBold
                )
                Text(
                    text = "إجمالي العمولات المحققة: ${Formatters.money(totalCommissions)}",
                    color = Color.White.copy(alpha = 0.9f),
                    fontSize = 13.sp
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            PillButton(
                text = "بيع رصيد / كرت شحن",
                containerColor = VaultPurple,
                icon = Icons.Filled.AddCard,
                onClick = { activeModalType = WalletTxType.CHARGE_SALE },
                modifier = Modifier.weight(1f),
                testTag = "wallet_charge_sale_button"
            )
            PillButton(
                text = "تحويل / سحب محفظة",
                containerColor = NavyDeep,
                icon = Icons.Filled.SwapHoriz,
                onClick = { activeModalType = WalletTxType.WALLET_TRANSFER },
                modifier = Modifier.weight(1f),
                testTag = "wallet_transfer_button"
            )
        }

        state.wallets.forEach { wallet ->
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = CardWhite,
                shadowElevation = 2.dp,
                border = BorderStroke(1.dp, VaultPurple.copy(alpha = 0.25f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(modifier = Modifier.height(IntrinsicSize.Min)) {
                    Box(
                        modifier = Modifier
                            .width(8.dp)
                            .fillMaxHeight()
                            .background(VaultPurple)
                    )
                    Column(modifier = Modifier.padding(16.dp).fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Filled.AccountBalanceWallet, contentDescription = null, tint = VaultPurple)
                                Text(wallet.name, style = MaterialTheme.typography.titleMedium, color = DarkInk)
                            }
                            StatusPill(
                                label = "${wallet.operationsCount} عملية",
                                bgColor = VaultPurpleSoft,
                                textColor = VaultPurple
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(wallet.providerNote, style = MaterialTheme.typography.bodySmall, color = MutedText)
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = Formatters.money(wallet.balance),
                            fontSize = 20.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (wallet.balance < 0) DangerRed else VaultPurple
                        )
                    }
                }
            }
        }

        AlAmirCard {
            Text("سجل التحويلات والعمولات", style = MaterialTheme.typography.titleMedium, color = DarkInk)
            Spacer(modifier = Modifier.height(8.dp))
            state.walletTransactions.forEach { tx ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (tx.isCancelled) DangerRedSoft.copy(alpha = 0.4f) else SlateBg,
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
                                    MonoDarkBadge(code = tx.id)
                                    Text(tx.type.label, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                    if (tx.isCancelled) {
                                        StatusPill("ملغاة", DangerRedSoft, DangerRed)
                                    }
                                }
                                Spacer(modifier = Modifier.height(3.dp))
                                Text(
                                    "${tx.walletName}${if (tx.referencePhone.isNotBlank()) " • ${tx.referencePhone}" else ""}",
                                    fontSize = 12.sp,
                                    color = MutedText
                                )
                                Text(Formatters.dateTime(tx.createdAtMillis), fontSize = 11.sp, color = MutedText)
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(Formatters.money(tx.amount), fontWeight = FontWeight.ExtraBold, color = DarkInk)
                                Text("عمولة: ${Formatters.money(tx.commission)}", fontSize = 11.sp, color = VaultGreen, fontWeight = FontWeight.Bold)
                            }
                        }
                        if (!tx.isCancelled) {
                            Spacer(modifier = Modifier.height(8.dp))
                            EditDeleteActionRow(
                                onEdit = { editTarget = tx },
                                onDelete = { deleteTarget = tx },
                                editTestTag = "edit_wallet_tx_${tx.id}",
                                deleteTestTag = "delete_wallet_tx_${tx.id}"
                            )
                        }
                    }
                }
            }
        }
    }

    activeModalType?.let { initialType ->
        WalletOperationModal(
            title = "عملية رصيد / محفظة",
            badgeCode = "1013",
            state = state,
            initialType = initialType,
            initialWalletId = state.wallets.firstOrNull()?.id ?: "",
            initialAmount = "",
            initialCommission = "200",
            initialPhone = "",
            isClosedDay = false,
            isSubmitting = isSubmitting,
            onDismiss = { activeModalType = null },
            onSubmit = { wId, type, amt, comm, phone, _ ->
                val ok = onRecordWalletOp(wId, type, amt, comm, phone)
                if (ok) activeModalType = null
                ok
            }
        )
    }

    editTarget?.let { tx ->
        val closed = isClosedDay(tx.createdAtMillis)
        WalletOperationModal(
            title = "تعديل عملية محفظة",
            badgeCode = tx.id,
            state = state,
            initialType = tx.type,
            initialWalletId = tx.walletId,
            initialAmount = tx.amount.toLong().toString(),
            initialCommission = tx.commission.toLong().toString(),
            initialPhone = tx.referencePhone,
            isClosedDay = closed,
            isSubmitting = false,
            onDismiss = { editTarget = null },
            onSubmit = { wId, type, amt, comm, phone, pwd ->
                val ok = onEditWalletOp(tx.id, wId, type, amt, comm, phone, pwd)
                if (ok) editTarget = null
                ok
            }
        )
    }

    deleteTarget?.let { tx ->
        ConfirmDeleteDialog(
            title = "حذف / إلغاء عملية ${tx.id}",
            summary = "${tx.type.label} (${tx.walletName}) — المبلغ: ${Formatters.money(tx.amount)}",
            isClosedDay = isClosedDay(tx.createdAtMillis),
            onDismiss = { deleteTarget = null },
            onConfirm = { pwd -> onDeleteWalletOp(tx.id, pwd) }
        )
    }
}

@Composable
private fun WalletOperationModal(
    title: String,
    badgeCode: String,
    state: AppState,
    initialType: WalletTxType,
    initialWalletId: String,
    initialAmount: String,
    initialCommission: String,
    initialPhone: String,
    isClosedDay: Boolean,
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (String, WalletTxType, Double, Double, String, String?) -> Boolean
) {
    var selectedType by remember { mutableStateOf(initialType) }
    var selectedWalletId by remember { mutableStateOf(initialWalletId) }
    var amountStr by remember { mutableStateOf(initialAmount) }
    var commissionStr by remember { mutableStateOf(initialCommission) }
    var phone by remember { mutableStateOf(initialPhone) }
    var password by remember { mutableStateOf("") }

    AlAmirModalDialog(
        title = title,
        badgeCode = badgeCode,
        onDismiss = onDismiss
    ) {
        Text("نوع العملية", fontWeight = FontWeight.Bold, fontSize = 13.sp)
        Spacer(modifier = Modifier.height(6.dp))
        WalletTxType.entries.forEach { t ->
            FilterChip(
                selected = selectedType == t,
                onClick = { selectedType = t },
                label = { Text(t.label) },
                modifier = Modifier.fillMaxWidth()
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text("اختر المحفظة", fontWeight = FontWeight.Bold, fontSize = 13.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            state.wallets.forEach { w ->
                FilterChip(
                    selected = selectedWalletId == w.id,
                    onClick = { selectedWalletId = w.id },
                    label = { Text(w.name) },
                    modifier = Modifier.weight(1f)
                )
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        MoneyTextField(amountStr, { amountStr = it }, "المبلغ الأساسي (ر.ي) *", testTag = "wallet_amount_input")
        Spacer(modifier = Modifier.height(8.dp))
        MoneyTextField(commissionStr, { commissionStr = it }, "العمولة / الربح (ر.ي)", testTag = "wallet_comm_input")
        Spacer(modifier = Modifier.height(8.dp))
        OutlinedTextField(
            value = phone,
            onValueChange = { phone = it },
            label = { Text("رقم الهاتف / الحساب") },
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
            text = if (isSubmitting) "جاري التنفيذ..." else "حفظ وترحيل العملية",
            containerColor = VaultPurple,
            icon = Icons.Filled.Save,
            enabled = !isSubmitting,
            onClick = {
                onSubmit(
                    selectedWalletId,
                    selectedType,
                    amountStr.toDoubleOrNull() ?: 0.0,
                    commissionStr.toDoubleOrNull() ?: 0.0,
                    phone,
                    if (isClosedDay) password else null
                )
            },
            modifier = Modifier.fillMaxWidth(),
            testTag = "wallet_confirm_button"
        )
    }
}
