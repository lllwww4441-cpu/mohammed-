package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.*
import com.example.ui.components.*
import com.example.ui.theme.*
import com.example.util.Formatters
import com.example.util.PrintHelper

@Composable
fun PosAndInvoicesScreen(
    state: AppState,
    isSubmitting: Boolean,
    isClosedDay: (Long) -> Boolean,
    onCheckout: (
        cart: Map<String, Int>,
        discount: Double,
        method: PaymentMethod,
        customerId: String?,
        newCustName: String,
        newCustPhone: String,
        onCreated: (String) -> Unit
    ) -> Boolean,
    onReturnInvoice: (String) -> Boolean,
    onEditInvoice: (
        invoiceId: String,
        newLines: List<InvoiceLine>,
        discount: Double,
        paymentMethod: PaymentMethod,
        customerId: String?,
        newCustomerName: String,
        newCustomerPhone: String,
        managerPassword: String?
    ) -> Boolean,
    onDeleteInvoice: (invoiceId: String, managerPassword: String?) -> Boolean
) {
    val context = LocalContext.current
    var subTab by remember { mutableStateOf(0) } // 0 = POS, 1 = Invoices & Returns
    var search by remember { mutableStateOf("") }
    val cart = remember { mutableStateMapOf<String, Int>() }
    var discountStr by remember { mutableStateOf("0") }
    var paymentMethod by remember { mutableStateOf(PaymentMethod.CASH) }
    var selectedCustomerId by remember { mutableStateOf<String?>(null) }
    var newCustomerName by remember { mutableStateOf("") }
    var newCustomerPhone by remember { mutableStateOf("") }
    var printLastInvoiceId by remember { mutableStateOf<String?>(null) }
    var editTarget by remember { mutableStateOf<PosInvoice?>(null) }
    var deleteTarget by remember { mutableStateOf<PosInvoice?>(null) }

    val customers = remember(state.parties) {
        state.parties.filter { it.type == PartyType.CUSTOMER }
    }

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
                text = "الكاشير والبيع السريع",
                containerColor = if (subTab == 0) NavyDeep else Color.White,
                contentColor = if (subTab == 0) Color.White else DarkInk,
                icon = Icons.Filled.PointOfSale,
                onClick = { subTab = 0 },
                modifier = Modifier.weight(1f),
                testTag = "pos_subtab_cashier"
            )
            PillButton(
                text = "الفواتير والمرتجع (${state.posInvoices.size})",
                containerColor = if (subTab == 1) NavyDeep else Color.White,
                contentColor = if (subTab == 1) Color.White else DarkInk,
                icon = Icons.Filled.Receipt,
                onClick = { subTab = 1 },
                modifier = Modifier.weight(1f),
                testTag = "pos_subtab_invoices"
            )
        }

        if (subTab == 0) {
            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                label = { Text("بحث عن صنف أو باركود...") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            val visibleItems = state.inventoryItems.filter {
                search.isBlank() || it.name.contains(search, true) || it.code.contains(search, true) || it.barcode.contains(search, true)
            }

            visibleItems.forEach { item ->
                val inCart = cart[item.id] ?: 0
                AlAmirCard(padding = 12.dp) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${item.category.label} • ${item.code}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MutedText
                            )
                            Text(item.name, fontWeight = FontWeight.Bold, color = DarkInk)
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = Formatters.money(item.sellPrice),
                                    color = VaultGreen,
                                    fontWeight = FontWeight.ExtraBold
                                )
                                Text(
                                    text = "المخزون: ${item.quantity}",
                                    color = if (item.isLowStock) DangerRed else MutedText,
                                    fontSize = 12.sp
                                )
                            }
                        }
                        PillButton(
                            text = if (inCart > 0) "بالسلة ($inCart)" else "+ إضافة للسلة",
                            containerColor = if (item.quantity > 0) VaultBlue else MutedText,
                            enabled = item.quantity > inCart,
                            onClick = { cart[item.id] = inCart + 1 },
                            testTag = "pos_add_${item.code}"
                        )
                    }
                }
            }

            AlAmirCard {
                Text("سلة المبيعات (${cart.values.sum()} قطع)", style = MaterialTheme.typography.titleMedium, color = DarkInk)
                Spacer(modifier = Modifier.height(8.dp))

                if (cart.isEmpty()) {
                    Text("السلة فارغة — أضف أصنافاً من القائمة أعلاه", color = MutedText, style = MaterialTheme.typography.bodySmall)
                } else {
                    var subtotal = 0.0
                    cart.entries.toList().forEach { (id, qty) ->
                        val item = state.inventoryItems.firstOrNull { it.id == id }
                        if (item != null) {
                            subtotal += item.sellPrice * qty
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(item.name, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                    Text("${Formatters.money(item.sellPrice)} × $qty = ${Formatters.money(item.sellPrice * qty)}", fontSize = 12.sp, color = MutedText)
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(onClick = {
                                        if (qty <= 1) cart.remove(id) else cart[id] = qty - 1
                                    }) {
                                        Icon(Icons.Filled.RemoveCircleOutline, contentDescription = "إنقاص")
                                    }
                                    Text("$qty", fontWeight = FontWeight.Bold)
                                    IconButton(onClick = {
                                        if (qty < item.quantity) cart[id] = qty + 1
                                    }) {
                                        Icon(Icons.Filled.AddCircleOutline, contentDescription = "زيادة")
                                    }
                                }
                            }
                        }
                    }

                    val discount = discountStr.toDoubleOrNull() ?: 0.0
                    val netTotal = (subtotal - discount).coerceAtLeast(0.0)

                    HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp), color = CardBorder)
                    MoneyTextField(
                        value = discountStr,
                        onValueChange = { discountStr = it },
                        label = "الخصم (ر.ي)",
                        testTag = "pos_discount_input"
                    )
                    Spacer(modifier = Modifier.height(10.dp))

                    Text("طريقة الدفع", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = paymentMethod == PaymentMethod.CASH,
                            onClick = { paymentMethod = PaymentMethod.CASH },
                            label = { Text("نقداً (صندوق 1011)") },
                            modifier = Modifier.weight(1f)
                        )
                        FilterChip(
                            selected = paymentMethod == PaymentMethod.CREDIT,
                            onClick = { paymentMethod = PaymentMethod.CREDIT },
                            label = { Text("آجل (ذمم 1100)") },
                            modifier = Modifier.weight(1f)
                        )
                    }

                    if (paymentMethod == PaymentMethod.CREDIT) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text("اختر العميل أو أضف عميلاً جديداً:", fontSize = 12.sp, color = MutedText)
                        customers.forEach { c ->
                            FilterChip(
                                selected = selectedCustomerId == c.id,
                                onClick = { selectedCustomerId = if (selectedCustomerId == c.id) null else c.id },
                                label = { Text("${c.name} (عليه ${Formatters.money(c.balance)})") }
                            )
                        }
                        if (selectedCustomerId == null) {
                            OutlinedTextField(
                                value = newCustomerName,
                                onValueChange = { newCustomerName = it },
                                label = { Text("اسم العميل الجديد *") },
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            OutlinedTextField(
                                value = newCustomerPhone,
                                onValueChange = { newCustomerPhone = it },
                                label = { Text("هاتف العميل") },
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("الصافي المستحق", fontWeight = FontWeight.ExtraBold, fontSize = 16.sp)
                        Text(Formatters.money(netTotal), fontWeight = FontWeight.ExtraBold, fontSize = 18.sp, color = VaultGreen)
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    PillButton(
                        text = if (isSubmitting) "جاري الحفظ..." else "اعتماد وطباعة فاتورة",
                        containerColor = VaultGreen,
                        icon = Icons.Filled.Print,
                        enabled = !isSubmitting && cart.isNotEmpty(),
                        onClick = {
                            onCheckout(
                                cart.toMap(),
                                discount,
                                paymentMethod,
                                selectedCustomerId,
                                newCustomerName,
                                newCustomerPhone
                            ) { createdId ->
                                cart.clear()
                                discountStr = "0"
                                newCustomerName = ""
                                newCustomerPhone = ""
                                printLastInvoiceId = createdId
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "pos_checkout_button"
                    )
                }
            }
        } else {
            state.posInvoices.forEach { inv ->
                val isReturned = inv.status == InvoiceStatus.RETURNED
                val isCancelled = inv.status == InvoiceStatus.CANCELLED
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
                            MonoDarkBadge(code = inv.id)
                            StatusPill(
                                label = inv.paymentMethod.label,
                                bgColor = VaultBlueSoft,
                                textColor = VaultBlue
                            )
                        }
                        StatusPill(
                            label = inv.status.label,
                            bgColor = if (isReturned || isCancelled) DangerRedSoft else VaultGreenSoft,
                            textColor = if (isReturned || isCancelled) DangerRed else Color(0xFF065F46)
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text("العميل: ${inv.customerName}", fontWeight = FontWeight.Bold, color = DarkInk)
                    Text(
                        text = "${Formatters.dateTime(inv.createdAtMillis)} • القيد: ${inv.journalEntryId}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MutedText
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    inv.lines.forEach { line ->
                        Text(
                            text = "• ${line.itemName} × ${line.quantity} (${Formatters.money(line.lineTotal)})",
                            fontSize = 12.sp,
                            color = DarkInk
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "الصافي: ${Formatters.money(inv.netTotal)}",
                            fontWeight = FontWeight.ExtraBold,
                            color = if (isReturned || isCancelled) DangerRed else DarkInk
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            PillButton(
                                text = "طباعة",
                                containerColor = ToolsIndigo,
                                icon = Icons.Filled.Print,
                                onClick = { PrintHelper.printPosInvoice(context, inv, state.shopSettings) }
                            )
                            if (inv.status == InvoiceStatus.COMPLETED) {
                                PillButton(
                                    text = "مرتجع",
                                    containerColor = VaultOrange,
                                    icon = Icons.Filled.Undo,
                                    onClick = { onReturnInvoice(inv.id) },
                                    testTag = "return_invoice_${inv.id}"
                                )
                            }
                        }
                    }

                    if (!isCancelled) {
                        Spacer(modifier = Modifier.height(8.dp))
                        EditDeleteActionRow(
                            onEdit = { editTarget = inv },
                            onDelete = { deleteTarget = inv },
                            editTestTag = "edit_invoice_${inv.id}",
                            deleteTestTag = "delete_invoice_${inv.id}"
                        )
                    }
                }
            }
        }
    }

    printLastInvoiceId?.let { id ->
        val inv = state.posInvoices.firstOrNull { it.id == id }
        if (inv != null) {
            AlAmirModalDialog(
                title = "تم إصدار الفاتورة بنجاح",
                badgeCode = inv.id,
                onDismiss = { printLastInvoiceId = null }
            ) {
                Text("العميل: ${inv.customerName}", fontWeight = FontWeight.Bold)
                Text("الصافي: ${Formatters.money(inv.netTotal)}", color = VaultGreen, fontWeight = FontWeight.ExtraBold, fontSize = 18.sp)
                Spacer(modifier = Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PillButton(
                        text = "طباعة الفاتورة",
                        containerColor = ToolsIndigo,
                        icon = Icons.Filled.Print,
                        onClick = { PrintHelper.printPosInvoice(context, inv, state.shopSettings) },
                        modifier = Modifier.weight(1f)
                    )
                    PillButton(
                        text = "تم",
                        containerColor = NavyDeep,
                        onClick = { printLastInvoiceId = null },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }

    editTarget?.let { inv ->
        EditPosInvoiceModal(
            invoice = inv,
            state = state,
            customers = customers,
            isClosedDay = isClosedDay(inv.createdAtMillis),
            onDismiss = { editTarget = null },
            onSubmit = { lines, disc, method, custId, newName, newPhone, pwd ->
                val ok = onEditInvoice(inv.id, lines, disc, method, custId, newName, newPhone, pwd)
                if (ok) editTarget = null
                ok
            }
        )
    }

    deleteTarget?.let { inv ->
        ConfirmDeleteDialog(
            title = "حذف / إلغاء فاتورة ${inv.id}",
            summary = "العميل: ${inv.customerName} — الصافي: ${Formatters.money(inv.netTotal)}",
            isClosedDay = isClosedDay(inv.createdAtMillis),
            onDismiss = { deleteTarget = null },
            onConfirm = { pwd -> onDeleteInvoice(inv.id, pwd) }
        )
    }
}

@Composable
private fun EditPosInvoiceModal(
    invoice: PosInvoice,
    state: AppState,
    customers: List<Party>,
    isClosedDay: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (
        newLines: List<InvoiceLine>,
        discount: Double,
        paymentMethod: PaymentMethod,
        customerId: String?,
        newCustomerName: String,
        newCustomerPhone: String,
        managerPassword: String?
    ) -> Boolean
) {
    val editableLines = remember { mutableStateListOf<InvoiceLine>().apply { addAll(invoice.lines) } }
    var discountStr by remember { mutableStateOf(invoice.discount.toLong().toString()) }
    var paymentMethod by remember { mutableStateOf(invoice.paymentMethod) }
    var customerId by remember { mutableStateOf(invoice.customerId) }
    var newCustName by remember { mutableStateOf("") }
    var newCustPhone by remember { mutableStateOf("") }
    var selectedAddItemId by remember { mutableStateOf(state.inventoryItems.firstOrNull()?.id) }
    var password by remember { mutableStateOf("") }

    val subtotal = editableLines.sumOf { it.lineTotal }
    val discount = discountStr.toDoubleOrNull() ?: 0.0
    val netTotal = (subtotal - discount).coerceAtLeast(0.0)

    AlAmirModalDialog(
        title = "تعديل فاتورة مبيعات",
        badgeCode = invoice.id,
        onDismiss = onDismiss
    ) {
        Text("أصناف الفاتورة:", fontWeight = FontWeight.Bold, fontSize = 13.sp)
        Spacer(modifier = Modifier.height(6.dp))
        editableLines.forEachIndexed { idx, line ->
            var priceText by remember(idx, editableLines.size) {
                mutableStateOf(line.unitPrice.toLong().toString())
            }
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = SlateBg,
                border = BorderStroke(1.dp, CardBorder),
                modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp)
            ) {
                Column(modifier = Modifier.padding(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(line.itemName, fontWeight = FontWeight.Bold, fontSize = 13.sp, modifier = Modifier.weight(1f))
                        IconButton(onClick = { editableLines.removeAt(idx) }) {
                            Icon(Icons.Filled.DeleteOutline, contentDescription = "إزالة الصنف", tint = DangerRed)
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = {
                                if (line.quantity > 1) {
                                    editableLines[idx] = line.copy(quantity = line.quantity - 1)
                                }
                            }) {
                                Icon(Icons.Filled.RemoveCircleOutline, contentDescription = "إنقاص")
                            }
                            Text("${line.quantity}", fontWeight = FontWeight.Bold)
                            IconButton(onClick = {
                                editableLines[idx] = line.copy(quantity = line.quantity + 1)
                            }) {
                                Icon(Icons.Filled.AddCircleOutline, contentDescription = "زيادة")
                            }
                        }
                        MoneyTextField(
                            value = priceText,
                            onValueChange = { raw ->
                                priceText = raw
                                val p = raw.toDoubleOrNull() ?: 0.0
                                editableLines[idx] = line.copy(unitPrice = p)
                            },
                            label = "سعر الوحدة",
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        if (state.inventoryItems.isNotEmpty()) {
            Spacer(modifier = Modifier.height(6.dp))
            Text("إضافة صنف آخر للفاتورة:", fontSize = 12.sp, color = MutedText)
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                state.inventoryItems.forEach { item ->
                    FilterChip(
                        selected = selectedAddItemId == item.id,
                        onClick = { selectedAddItemId = item.id },
                        label = { Text("${item.name} (${Formatters.number(item.sellPrice)})") }
                    )
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            PillButton(
                text = "+ إدراج الصنف المختار",
                containerColor = NavyDeep,
                onClick = {
                    val item = state.inventoryItems.firstOrNull { it.id == selectedAddItemId }
                    if (item != null) {
                        val existingIdx = editableLines.indexOfFirst { it.itemId == item.id }
                        if (existingIdx >= 0) {
                            val ex = editableLines[existingIdx]
                            editableLines[existingIdx] = ex.copy(quantity = ex.quantity + 1)
                        } else {
                            editableLines.add(
                                InvoiceLine(item.id, item.name, 1, item.sellPrice, item.costPrice)
                            )
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth()
            )
        }

        Spacer(modifier = Modifier.height(8.dp))
        MoneyTextField(discountStr, { discountStr = it }, "الخصم (ر.ي)", testTag = "edit_invoice_discount")
        Spacer(modifier = Modifier.height(8.dp))

        Text("طريقة الدفع:", fontWeight = FontWeight.Bold, fontSize = 12.sp)
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = paymentMethod == PaymentMethod.CASH,
                onClick = { paymentMethod = PaymentMethod.CASH },
                label = { Text("نقداً (1011)") },
                modifier = Modifier.weight(1f)
            )
            FilterChip(
                selected = paymentMethod == PaymentMethod.CREDIT,
                onClick = { paymentMethod = PaymentMethod.CREDIT },
                label = { Text("آجل (1100)") },
                modifier = Modifier.weight(1f)
            )
        }

        if (paymentMethod == PaymentMethod.CREDIT) {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                customers.forEach { c ->
                    FilterChip(
                        selected = customerId == c.id,
                        onClick = { customerId = if (customerId == c.id) null else c.id },
                        label = { Text(c.name) }
                    )
                }
            }
            if (customerId == null) {
                Spacer(modifier = Modifier.height(6.dp))
                OutlinedTextField(
                    value = newCustName,
                    onValueChange = { newCustName = it },
                    label = { Text("اسم العميل الجديد *") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(6.dp))
                OutlinedTextField(
                    value = newCustPhone,
                    onValueChange = { newCustPhone = it },
                    label = { Text("هاتف العميل") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))
        Surface(shape = RoundedCornerShape(12.dp), color = VaultGreenSoft, modifier = Modifier.fillMaxWidth()) {
            Row(modifier = Modifier.padding(10.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("الصافي بعد التعديل:", fontWeight = FontWeight.Bold)
                Text(Formatters.money(netTotal), fontWeight = FontWeight.ExtraBold, color = Color(0xFF065F46))
            }
        }

        ClosedDayPasswordField(
            isClosedDay = isClosedDay,
            password = password,
            onPasswordChange = { password = it }
        )

        Spacer(modifier = Modifier.height(14.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PillButton(
                text = "حفظ تعديل الفاتورة",
                containerColor = RoyalBlue,
                icon = Icons.Filled.Save,
                onClick = {
                    onSubmit(
                        editableLines.toList(),
                        discount,
                        paymentMethod,
                        customerId,
                        newCustName,
                        newCustPhone,
                        if (isClosedDay) password else null
                    )
                },
                modifier = Modifier.weight(1f),
                testTag = "save_edit_invoice_button"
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
