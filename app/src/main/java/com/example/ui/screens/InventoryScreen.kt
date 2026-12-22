package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddBox
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.*
import com.example.ui.components.*
import com.example.ui.theme.*
import com.example.util.Formatters

@Composable
fun InventoryScreen(
    state: AppState,
    initialSubTab: Int = 0,
    isSubmitting: Boolean,
    isClosedDay: (Long) -> Boolean,
    onAddItem: (
        code: String,
        barcode: String,
        name: String,
        category: ItemCategory,
        cost: Double,
        sell: Double,
        qty: Int,
        method: PaymentMethod,
        supplierId: String?,
        vaultCode: String
    ) -> Boolean,
    onSupplyItem: (
        itemId: String,
        addQty: Int,
        unitCost: Double,
        method: PaymentMethod,
        supplierId: String?,
        newSupplierName: String,
        vaultCode: String
    ) -> Boolean,
    onEditPurchase: (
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
        managerPassword: String?
    ) -> Boolean,
    onDeletePurchase: (purchaseId: String, managerPassword: String?) -> Boolean
) {
    var subTab by remember(initialSubTab) { mutableStateOf(initialSubTab) }
    var search by remember { mutableStateOf("") }
    var categoryFilter by remember { mutableStateOf<ItemCategory?>(null) }
    var showAddItemModal by remember { mutableStateOf(false) }
    var supplyTargetItem by remember { mutableStateOf<InventoryItem?>(null) }
    var showNewPurchaseModal by remember { mutableStateOf(false) }
    var editPurchaseTarget by remember { mutableStateOf<PurchaseInvoice?>(null) }
    var deletePurchaseTarget by remember { mutableStateOf<PurchaseInvoice?>(null) }

    val suppliers = remember(state.parties) {
        state.parties.filter { it.type == PartyType.SUPPLIER }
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
                text = "الأصناف والمخزون (${state.inventoryItems.size})",
                containerColor = if (subTab == 0) NavyDeep else Color.White,
                contentColor = if (subTab == 0) Color.White else DarkInk,
                icon = Icons.Filled.Inventory2,
                onClick = { subTab = 0 },
                modifier = Modifier.weight(1f),
                testTag = "inventory_subtab_items"
            )
            PillButton(
                text = "فواتير المشتريات (${state.purchaseInvoices.size})",
                containerColor = if (subTab == 1) NavyDeep else Color.White,
                contentColor = if (subTab == 1) Color.White else DarkInk,
                icon = Icons.Filled.ShoppingCart,
                onClick = { subTab = 1 },
                modifier = Modifier.weight(1f),
                testTag = "inventory_subtab_purchases"
            )
        }

        if (subTab == 0) {
            PillButton(
                text = "+ صنف جديد",
                containerColor = VaultBlue,
                icon = Icons.Filled.AddBox,
                onClick = { showAddItemModal = true },
                modifier = Modifier.fillMaxWidth(),
                testTag = "inventory_add_item_button"
            )

            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                label = { Text("بحث بالاسم أو الباركود...") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = categoryFilter == null,
                    onClick = { categoryFilter = null },
                    label = { Text("الكل") }
                )
                ItemCategory.entries.forEach { cat ->
                    FilterChip(
                        selected = categoryFilter == cat,
                        onClick = { categoryFilter = cat },
                        label = { Text(cat.label) }
                    )
                }
            }

            val items = state.inventoryItems.filter { item ->
                val matchesCat = categoryFilter == null || item.category == categoryFilter
                val matchesSearch = search.isBlank() ||
                    item.name.contains(search, true) ||
                    item.barcode.contains(search, true) ||
                    item.code.contains(search, true)
                matchesCat && matchesSearch
            }

            items.forEach { item ->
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
                            MonoDarkBadge(code = item.code)
                            StatusPill(
                                label = item.category.label,
                                bgColor = VaultBlueSoft,
                                textColor = VaultBlue
                            )
                        }
                        StatusPill(
                            label = if (item.isLowStock) "نقص مخزون: ${item.quantity}" else "الكمية: ${item.quantity}",
                            bgColor = if (item.isLowStock) DangerRedSoft else VaultGreenSoft,
                            textColor = if (item.isLowStock) DangerRed else Color(0xFF065F46)
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    Text(item.name, style = MaterialTheme.typography.titleMedium, color = DarkInk)
                    Text("باركود: ${item.barcode}", fontFamily = MonoFontFamily, fontSize = 11.sp, color = MutedText)
                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        MiniMetricBox("التكلفة", Formatters.money(item.costPrice), Modifier.weight(1f))
                        MiniMetricBox("البيع", Formatters.money(item.sellPrice), Modifier.weight(1f))
                        MiniMetricBox("الربح", Formatters.money(item.unitProfit), Modifier.weight(1f), VaultGreen)
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    PillButton(
                        text = "+ توريد كمية",
                        containerColor = VaultOrange,
                        icon = Icons.Filled.ShoppingCart,
                        onClick = { supplyTargetItem = item },
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "supply_item_${item.code}"
                    )
                }
            }
        } else {
            PillButton(
                text = "+ تسجيل فاتورة مشتريات جديدة",
                containerColor = VaultOrange,
                icon = Icons.Filled.ShoppingCart,
                onClick = { showNewPurchaseModal = true },
                modifier = Modifier.fillMaxWidth(),
                testTag = "new_purchase_invoice_button"
            )

            state.purchaseInvoices.forEach { pur ->
                val isCancelled = pur.status == InvoiceStatus.CANCELLED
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
                            MonoDarkBadge(code = pur.id)
                            StatusPill(
                                label = pur.paymentMethod.label,
                                bgColor = if (pur.paymentMethod == PaymentMethod.CREDIT) VaultOrangeSoft else VaultGreenSoft,
                                textColor = if (pur.paymentMethod == PaymentMethod.CREDIT) Color(0xFF9A3412) else Color(0xFF065F46)
                            )
                        }
                        if (isCancelled) {
                            StatusPill("ملغاة", DangerRedSoft, DangerRed)
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text("المورد: ${pur.supplierName}", fontWeight = FontWeight.Bold, color = DarkInk)
                    Text("الأصناف: ${pur.itemsSummary}", style = MaterialTheme.typography.bodySmall, color = MutedText)
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(Formatters.dateTime(pur.createdAtMillis), fontSize = 11.sp, color = MutedText)
                        Text(
                            Formatters.money(pur.totalAmount),
                            fontWeight = FontWeight.ExtraBold,
                            color = if (isCancelled) DangerRed else VaultOrange
                        )
                    }
                    if (!isCancelled) {
                        Spacer(modifier = Modifier.height(8.dp))
                        EditDeleteActionRow(
                            onEdit = { editPurchaseTarget = pur },
                            onDelete = { deletePurchaseTarget = pur },
                            editTestTag = "edit_purchase_${pur.id}",
                            deleteTestTag = "delete_purchase_${pur.id}"
                        )
                    }
                }
            }
        }
    }

    if (showAddItemModal) {
        AddInventoryItemModal(
            suppliers = suppliers,
            onDismiss = { showAddItemModal = false },
            onSubmit = { code, barcode, name, cat, cost, sell, qty, method, supId, vault ->
                val ok = onAddItem(code, barcode, name, cat, cost, sell, qty, method, supId, vault)
                if (ok) showAddItemModal = false
                ok
            }
        )
    }

    supplyTargetItem?.let { item ->
        SupplyInventoryModal(
            fixedItem = item,
            allItems = state.inventoryItems,
            suppliers = suppliers,
            isSubmitting = isSubmitting,
            onDismiss = { supplyTargetItem = null },
            onSubmit = { itemId, qty, cost, method, supId, newSup, vault ->
                val ok = onSupplyItem(itemId, qty, cost, method, supId, newSup, vault)
                if (ok) supplyTargetItem = null
                ok
            }
        )
    }

    if (showNewPurchaseModal && state.inventoryItems.isNotEmpty()) {
        SupplyInventoryModal(
            fixedItem = null,
            allItems = state.inventoryItems,
            suppliers = suppliers,
            isSubmitting = isSubmitting,
            onDismiss = { showNewPurchaseModal = false },
            onSubmit = { itemId, qty, cost, method, supId, newSup, vault ->
                val ok = onSupplyItem(itemId, qty, cost, method, supId, newSup, vault)
                if (ok) showNewPurchaseModal = false
                ok
            }
        )
    }

    editPurchaseTarget?.let { pur ->
        EditPurchaseInvoiceModal(
            purchase = pur,
            allItems = state.inventoryItems,
            suppliers = suppliers,
            isClosedDay = isClosedDay(pur.createdAtMillis),
            onDismiss = { editPurchaseTarget = null },
            onSubmit = { newItemId, qty, unitCost, legacyTotal, legacySummary, method, supId, newSupName, vault, pwd ->
                val ok = onEditPurchase(
                    pur.id, newItemId, qty, unitCost, legacyTotal, legacySummary,
                    method, supId, newSupName, vault, pwd
                )
                if (ok) editPurchaseTarget = null
                ok
            }
        )
    }

    deletePurchaseTarget?.let { pur ->
        ConfirmDeleteDialog(
            title = "حذف / إلغاء فاتورة مشتريات ${pur.id}",
            summary = "${pur.supplierName} — ${pur.itemsSummary} (${Formatters.money(pur.totalAmount)})",
            isClosedDay = isClosedDay(pur.createdAtMillis),
            onDismiss = { deletePurchaseTarget = null },
            onConfirm = { pwd -> onDeletePurchase(pur.id, pwd) }
        )
    }
}

@Composable
private fun MiniMetricBox(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    valueColor: Color = DarkInk
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = SlateBg,
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(8.dp)) {
            Text(label, fontSize = 11.sp, color = MutedText)
            Text(value, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = valueColor)
        }
    }
}

@Composable
private fun AddInventoryItemModal(
    suppliers: List<Party>,
    onDismiss: () -> Unit,
    onSubmit: (String, String, String, ItemCategory, Double, Double, Int, PaymentMethod, String?, String) -> Boolean
) {
    var name by remember { mutableStateOf("") }
    var code by remember { mutableStateOf("") }
    var barcode by remember { mutableStateOf("") }
    var category by remember { mutableStateOf(ItemCategory.SPARE_PARTS) }
    var costStr by remember { mutableStateOf("") }
    var sellStr by remember { mutableStateOf("") }
    var qtyStr by remember { mutableStateOf("1") }
    var method by remember { mutableStateOf(PaymentMethod.CASH) }
    var supplierId by remember { mutableStateOf(suppliers.firstOrNull()?.id) }
    var vaultCode by remember { mutableStateOf(ChartOfAccounts.MAIN_TREASURY) }

    AlAmirModalDialog(title = "إضافة صنف جديد", badgeCode = "1200", onDismiss = onDismiss) {
        OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            label = { Text("اسم الصنف *") },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = code,
                onValueChange = { code = it },
                label = { Text("الكود") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = barcode,
                onValueChange = { barcode = it },
                label = { Text("الباركود") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.weight(1f)
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ItemCategory.entries.forEach { c ->
                FilterChip(
                    selected = category == c,
                    onClick = { category = c },
                    label = { Text(c.label) },
                    modifier = Modifier.weight(1f)
                )
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MoneyTextField(costStr, { costStr = it }, "التكلفة *", Modifier.weight(1f))
            MoneyTextField(sellStr, { sellStr = it }, "سعر البيع *", Modifier.weight(1f))
        }
        Spacer(modifier = Modifier.height(8.dp))
        MoneyTextField(qtyStr, { qtyStr = it }, "الكمية الافتتاحية")
        Spacer(modifier = Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = method == PaymentMethod.CASH,
                onClick = { method = PaymentMethod.CASH },
                label = { Text("نقداً") },
                modifier = Modifier.weight(1f)
            )
            FilterChip(
                selected = method == PaymentMethod.CREDIT,
                onClick = { method = PaymentMethod.CREDIT },
                label = { Text("آجل للمورد") },
                modifier = Modifier.weight(1f)
            )
        }
        if (method == PaymentMethod.CASH) {
            VaultSelectorRow(selectedCode = vaultCode, onSelect = { vaultCode = it })
        } else {
            suppliers.forEach { s ->
                FilterChip(
                    selected = supplierId == s.id,
                    onClick = { supplierId = s.id },
                    label = { Text(s.name) }
                )
            }
        }
        Spacer(modifier = Modifier.height(14.dp))
        PillButton(
            text = "حفظ الصنف",
            containerColor = VaultBlue,
            onClick = {
                onSubmit(
                    code, barcode, name, category,
                    costStr.toDoubleOrNull() ?: 0.0,
                    sellStr.toDoubleOrNull() ?: 0.0,
                    qtyStr.toIntOrNull() ?: 0,
                    method, supplierId, vaultCode
                )
            },
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun SupplyInventoryModal(
    fixedItem: InventoryItem?,
    allItems: List<InventoryItem>,
    suppliers: List<Party>,
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (String, Int, Double, PaymentMethod, String?, String, String) -> Boolean
) {
    var selectedItemId by remember { mutableStateOf(fixedItem?.id ?: allItems.first().id) }
    val activeItem = allItems.firstOrNull { it.id == selectedItemId } ?: allItems.first()
    var qtyStr by remember { mutableStateOf("5") }
    var costStr by remember { mutableStateOf(activeItem.costPrice.toLong().toString()) }
    var method by remember { mutableStateOf(PaymentMethod.CREDIT) }
    var supplierId by remember { mutableStateOf(suppliers.firstOrNull()?.id) }
    var newSupName by remember { mutableStateOf("") }
    var vaultCode by remember { mutableStateOf(ChartOfAccounts.MAIN_TREASURY) }

    AlAmirModalDialog(
        title = if (fixedItem != null) "توريد كمية: ${fixedItem.name}" else "فاتورة مشتريات جديدة",
        badgeCode = "PUR",
        onDismiss = onDismiss
    ) {
        if (fixedItem == null) {
            Text("اختر الصنف:", fontWeight = FontWeight.Bold, fontSize = 13.sp)
            allItems.forEach { it ->
                FilterChip(
                    selected = selectedItemId == it.id,
                    onClick = {
                        selectedItemId = it.id
                        costStr = it.costPrice.toLong().toString()
                    },
                    label = { Text("${it.name} (الحالي: ${it.quantity})") }
                )
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MoneyTextField(qtyStr, { qtyStr = it }, "الكمية الموردة", Modifier.weight(1f))
            MoneyTextField(costStr, { costStr = it }, "تكلفة الوحدة", Modifier.weight(1f))
        }
        Spacer(modifier = Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = method == PaymentMethod.CASH,
                onClick = { method = PaymentMethod.CASH },
                label = { Text("نقداً (من الصندوق)") },
                modifier = Modifier.weight(1f)
            )
            FilterChip(
                selected = method == PaymentMethod.CREDIT,
                onClick = { method = PaymentMethod.CREDIT },
                label = { Text("آجل (ذمم 2010)") },
                modifier = Modifier.weight(1f)
            )
        }
        if (method == PaymentMethod.CASH) {
            VaultSelectorRow(selectedCode = vaultCode, onSelect = { vaultCode = it })
        } else {
            suppliers.forEach { s ->
                FilterChip(
                    selected = supplierId == s.id,
                    onClick = { supplierId = if (supplierId == s.id) null else s.id },
                    label = { Text(s.name) }
                )
            }
            if (supplierId == null) {
                OutlinedTextField(
                    value = newSupName,
                    onValueChange = { newSupName = it },
                    label = { Text("اسم المورد الجديد") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
        Spacer(modifier = Modifier.height(14.dp))
        PillButton(
            text = if (isSubmitting) "جاري الحفظ..." else "اعتماد التوريد وفاتورة المشتريات",
            containerColor = VaultOrange,
            enabled = !isSubmitting,
            onClick = {
                onSubmit(
                    selectedItemId,
                    qtyStr.toIntOrNull() ?: 0,
                    costStr.toDoubleOrNull() ?: 0.0,
                    method,
                    supplierId,
                    newSupName,
                    vaultCode
                )
            },
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun EditPurchaseInvoiceModal(
    purchase: PurchaseInvoice,
    allItems: List<InventoryItem>,
    suppliers: List<Party>,
    isClosedDay: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (
        newItemId: String?,
        newQuantity: Int,
        newUnitCost: Double,
        newTotalIfLegacy: Double,
        newSummaryIfLegacy: String,
        paymentMethod: PaymentMethod,
        supplierId: String?,
        newSupplierName: String,
        vaultCode: String,
        managerPassword: String?
    ) -> Boolean
) {
    val isItemLinked = purchase.itemId != null && allItems.any { it.id == purchase.itemId }
    var selectedItemId by remember { mutableStateOf(purchase.itemId) }
    var qtyStr by remember { mutableStateOf(purchase.quantity.coerceAtLeast(1).toString()) }
    var costStr by remember { mutableStateOf(purchase.unitCost.toLong().toString()) }
    var legacySummary by remember { mutableStateOf(purchase.itemsSummary) }
    var legacyTotalStr by remember { mutableStateOf(purchase.totalAmount.toLong().toString()) }
    var method by remember { mutableStateOf(purchase.paymentMethod) }
    var supplierId by remember { mutableStateOf(purchase.supplierId) }
    var newSupName by remember { mutableStateOf(if (purchase.supplierId == null) purchase.supplierName else "") }
    var vaultCode by remember { mutableStateOf(purchase.vaultCode.ifBlank { ChartOfAccounts.MAIN_TREASURY }) }
    var password by remember { mutableStateOf("") }

    AlAmirModalDialog(
        title = "تعديل فاتورة مشتريات",
        badgeCode = purchase.id,
        onDismiss = onDismiss
    ) {
        if (isItemLinked) {
            Text("الصنف المرتبط:", fontWeight = FontWeight.Bold, fontSize = 12.sp)
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                allItems.forEach { item ->
                    FilterChip(
                        selected = selectedItemId == item.id,
                        onClick = { selectedItemId = item.id },
                        label = { Text("${item.name} (${item.quantity})") }
                    )
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MoneyTextField(qtyStr, { qtyStr = it.filter { ch -> ch.isDigit() } }, "الكمية *", Modifier.weight(1f))
                MoneyTextField(costStr, { costStr = it }, "تكلفة الوحدة *", Modifier.weight(1f))
            }
        } else {
            OutlinedTextField(
                value = legacySummary,
                onValueChange = { legacySummary = it },
                label = { Text("بيان الأصناف *") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(8.dp))
            MoneyTextField(legacyTotalStr, { legacyTotalStr = it }, "الإجمالي (ر.ي) *")
        }

        Spacer(modifier = Modifier.height(8.dp))
        Text("طريقة الدفع:", fontWeight = FontWeight.Bold, fontSize = 12.sp)
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = method == PaymentMethod.CASH,
                onClick = { method = PaymentMethod.CASH },
                label = { Text("نقداً") },
                modifier = Modifier.weight(1f)
            )
            FilterChip(
                selected = method == PaymentMethod.CREDIT,
                onClick = { method = PaymentMethod.CREDIT },
                label = { Text("آجل (2010)") },
                modifier = Modifier.weight(1f)
            )
        }
        if (method == PaymentMethod.CASH) {
            VaultSelectorRow(selectedCode = vaultCode, onSelect = { vaultCode = it })
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text("المورد:", fontWeight = FontWeight.Bold, fontSize = 12.sp)
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            suppliers.forEach { s ->
                FilterChip(
                    selected = supplierId == s.id,
                    onClick = { supplierId = if (supplierId == s.id) null else s.id },
                    label = { Text(s.name) }
                )
            }
        }
        if (supplierId == null) {
            OutlinedTextField(
                value = newSupName,
                onValueChange = { newSupName = it },
                label = { Text("اسم المورد *") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            )
        }

        ClosedDayPasswordField(
            isClosedDay = isClosedDay,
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
                    onSubmit(
                        if (isItemLinked) selectedItemId else null,
                        qtyStr.toIntOrNull() ?: 0,
                        costStr.toDoubleOrNull() ?: 0.0,
                        legacyTotalStr.toDoubleOrNull() ?: 0.0,
                        legacySummary,
                        method,
                        supplierId,
                        newSupName,
                        vaultCode,
                        if (isClosedDay) password else null
                    )
                },
                modifier = Modifier.weight(1f),
                testTag = "save_edit_purchase_button"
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
