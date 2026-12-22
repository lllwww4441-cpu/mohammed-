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
import com.example.model.AppState
import com.example.model.RepairTicket
import com.example.model.RepairType
import com.example.model.TicketPart
import com.example.model.TicketStatus
import com.example.ui.components.*
import com.example.ui.theme.*
import com.example.util.Formatters
import com.example.util.PrintHelper

@Composable
fun RepairsScreen(
    state: AppState,
    isClosedDay: (Long) -> Boolean,
    onOpenNewTicket: () -> Unit,
    onUpdateStatus: (String, TicketStatus) -> Boolean,
    onAddPart: (ticketId: String, itemId: String?, customName: String, qty: Int, customCost: Double, customSell: Double) -> Boolean,
    onDeliverTicket: (String) -> Boolean,
    onEditTicket: (
        ticketId: String,
        type: RepairType,
        customerName: String,
        customerPhone: String,
        deviceModel: String,
        faultDescription: String,
        accessories: String,
        laborFee: Double,
        lockPattern: String,
        status: TicketStatus,
        parts: List<TicketPart>,
        managerPassword: String?
    ) -> Boolean,
    onDeleteTicket: (ticketId: String, managerPassword: String?) -> Boolean,
    onNotify: (String, Boolean) -> Unit
) {
    val context = LocalContext.current
    var filterStatus by remember { mutableStateOf<TicketStatus?>(null) }
    var qrTicket by remember { mutableStateOf<RepairTicket?>(null) }
    var partTicket by remember { mutableStateOf<RepairTicket?>(null) }
    var editTicket by remember { mutableStateOf<RepairTicket?>(null) }
    var deleteTicket by remember { mutableStateOf<RepairTicket?>(null) }

    val filteredTickets = remember(state.repairTickets, filterStatus) {
        if (filterStatus == null) state.repairTickets
        else state.repairTickets.filter { it.status == filterStatus }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SlateBg)
            .verticalScroll(rememberScrollState())
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        PillButton(
            text = "+ سند استلام جديد",
            containerColor = VaultBlue,
            icon = Icons.Filled.AddCircle,
            onClick = onOpenNewTicket,
            modifier = Modifier.fillMaxWidth(),
            testTag = "repairs_new_ticket_button"
        )

        // Filter Chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = filterStatus == null,
                onClick = { filterStatus = null },
                label = { Text("الكل (${state.repairTickets.size})") }
            )
            TicketStatus.entries.forEach { st ->
                val count = state.repairTickets.count { it.status == st }
                FilterChip(
                    selected = filterStatus == st,
                    onClick = { filterStatus = st },
                    label = { Text("${st.label} ($count)") }
                )
            }
        }

        if (filteredTickets.isEmpty()) {
            AlAmirCard {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        imageVector = Icons.Filled.Build,
                        contentDescription = null,
                        tint = MutedText,
                        modifier = Modifier.size(40.dp)
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text("لا توجد سندات مطابقة للفلتر الحالي", color = MutedText)
                }
            }
        } else {
            filteredTickets.forEach { ticket ->
                RepairTicketCard(
                    ticket = ticket,
                    onQrClick = { qrTicket = ticket },
                    onPrintClick = { PrintHelper.printRepairTicket(context, ticket, state.shopSettings) },
                    onWhatsAppClick = {
                        val opened = PrintHelper.openWhatsApp(context, ticket, state.shopSettings)
                        if (!opened) onNotify("تعذر فتح تطبيق واتساب على هذا الجهاز", true)
                    },
                    onAddPartClick = { partTicket = ticket },
                    onMarkReadyClick = { onUpdateStatus(ticket.id, TicketStatus.READY) },
                    onDeliverClick = { onDeliverTicket(ticket.id) },
                    onEditClick = { editTicket = ticket },
                    onDeleteClick = { deleteTicket = ticket }
                )
            }
        }
    }

    qrTicket?.let { t ->
        val shopName = state.shopSettings.shopName.ifBlank { "الأصيل فون" }
        AlAmirModalDialog(
            title = "سند QR للاستلام والمتابعة",
            badgeCode = t.id,
            onDismiss = { qrTicket = null }
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(shopName, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp, color = NavyDeep)
                if (state.shopSettings.phone.isNotBlank() || state.shopSettings.address.isNotBlank()) {
                    Text(
                        text = listOf(state.shopSettings.phone, state.shopSettings.address)
                            .filter { it.isNotBlank() }
                            .joinToString(" • "),
                        fontSize = 12.sp,
                        color = MutedText
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                val payload = "${t.id}|$shopName|${t.deviceModel}|${t.customerName}|${t.totalAmount.toLong()}"
                QrCodeCanvas(payload = payload, sizeDp = 210.dp)
                Spacer(modifier = Modifier.height(12.dp))
                Text(t.deviceModel, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = DarkInk)
                Text("العميل: ${t.customerName} (${t.customerPhone})", color = MutedText, fontSize = 13.sp)
                Text("الحالة: ${t.status.label}", color = MutedText, fontSize = 12.sp)
                Text("الإجمالي: ${Formatters.money(t.totalAmount)}", fontWeight = FontWeight.ExtraBold, color = VaultBlue)
                Spacer(modifier = Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PillButton(
                        text = "طباعة السند",
                        containerColor = ToolsIndigo,
                        icon = Icons.Filled.Print,
                        onClick = { PrintHelper.printRepairTicket(context, t, state.shopSettings) },
                        modifier = Modifier.weight(1f)
                    )
                    PillButton(
                        text = "إغلاق",
                        containerColor = NavyDeep,
                        onClick = { qrTicket = null },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }

    partTicket?.let { t ->
        AddPartToTicketModal(
            ticket = t,
            state = state,
            onDismiss = { partTicket = null },
            onSubmit = { itemId, customName, qty, customCost, customSell ->
                val ok = onAddPart(t.id, itemId, customName, qty, customCost, customSell)
                if (ok) partTicket = null
                ok
            }
        )
    }

    editTicket?.let { t ->
        val refTime = t.deliveredAtMillis ?: t.createdAtMillis
        EditRepairTicketModal(
            ticket = t,
            state = state,
            isClosedDay = isClosedDay(refTime),
            onDismiss = { editTicket = null },
            onSubmit = { type, custName, custPhone, device, fault, acc, labor, pattern, status, parts, pwd ->
                val ok = onEditTicket(
                    t.id, type, custName, custPhone, device, fault, acc, labor, pattern, status, parts, pwd
                )
                if (ok) editTicket = null
                ok
            }
        )
    }

    deleteTicket?.let { t ->
        val refTime = t.deliveredAtMillis ?: t.createdAtMillis
        ConfirmDeleteDialog(
            title = "حذف / إلغاء سند ${t.id}",
            summary = "${t.deviceModel} — العميل: ${t.customerName} (${Formatters.money(t.totalAmount)})",
            isClosedDay = isClosedDay(refTime),
            onDismiss = { deleteTicket = null },
            onConfirm = { pwd -> onDeleteTicket(t.id, pwd) }
        )
    }
}

@Composable
private fun RepairTicketCard(
    ticket: RepairTicket,
    onQrClick: () -> Unit,
    onPrintClick: () -> Unit,
    onWhatsAppClick: () -> Unit,
    onAddPartClick: () -> Unit,
    onMarkReadyClick: () -> Unit,
    onDeliverClick: () -> Unit,
    onEditClick: () -> Unit,
    onDeleteClick: () -> Unit
) {
    val isCancelled = ticket.status == TicketStatus.CANCELLED
    val (statusBg, statusFg) = when (ticket.status) {
        TicketStatus.IN_PROGRESS -> VaultBlueSoft to VaultBlue
        TicketStatus.READY -> ExpenseYellowSoft to Color(0xFF92400E)
        TicketStatus.DELIVERED -> VaultGreenSoft to Color(0xFF065F46)
        TicketStatus.CANCELLED -> DangerRedSoft to DangerRed
    }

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
                MonoDarkBadge(code = ticket.id)
                StatusPill(
                    label = ticket.type.label,
                    bgColor = if (ticket.type == RepairType.MAINTENANCE_4010) VaultBlueSoft else VaultPurpleSoft,
                    textColor = if (ticket.type == RepairType.MAINTENANCE_4010) VaultBlue else VaultPurple
                )
            }
            StatusPill(
                label = ticket.status.label,
                bgColor = statusBg,
                textColor = statusFg
            )
        }

        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = ticket.deviceModel,
            style = MaterialTheme.typography.titleMedium,
            color = DarkInk
        )
        Text(
            text = "العميل: ${ticket.customerName} • هاتف: ${ticket.customerPhone.ifBlank { "غير مسجل" }}",
            style = MaterialTheme.typography.bodySmall,
            color = MutedText
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "العطل / الخدمة: ${ticket.faultDescription}",
            style = MaterialTheme.typography.bodyMedium,
            color = DarkInk
        )

        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = SlateBg,
                modifier = Modifier.weight(1f)
            ) {
                Column(modifier = Modifier.padding(8.dp)) {
                    Text("نمط القفل", fontSize = 11.sp, color = MutedText)
                    Text(
                        text = ticket.lockPattern.ifBlank { "بدون" },
                        fontFamily = MonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        color = DarkInk
                    )
                }
            }
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = SlateBg,
                modifier = Modifier.weight(1f)
            ) {
                Column(modifier = Modifier.padding(8.dp)) {
                    Text("الملحقات", fontSize = 11.sp, color = MutedText)
                    Text(
                        text = ticket.accessories.ifBlank { "بدون" },
                        fontWeight = FontWeight.Medium,
                        fontSize = 12.sp,
                        color = DarkInk
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = Color(0xFFF8FAFC),
            border = BorderStroke(1.dp, CardBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("الأجرة الفنية", fontSize = 12.sp, color = MutedText)
                    Text(Formatters.money(ticket.laborFee), fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
                if (ticket.parts.isNotEmpty()) {
                    ticket.parts.forEach { p ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("قطعة: ${p.name} × ${p.quantity}", fontSize = 12.sp, color = MutedText)
                            Text(Formatters.money(p.sellPrice * p.quantity), fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }
                    }
                }
                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp), color = CardBorder)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("الإجمالي المستحق", fontWeight = FontWeight.ExtraBold, color = DarkInk)
                    Text(Formatters.money(ticket.totalAmount), fontWeight = FontWeight.ExtraBold, color = VaultBlue)
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            PillButton(
                text = "سند QR",
                containerColor = NavyDeep,
                icon = Icons.Filled.QrCode2,
                onClick = onQrClick,
                testTag = "ticket_qr_${ticket.id}"
            )
            PillButton(
                text = "طباعة",
                containerColor = ToolsIndigo,
                icon = Icons.Filled.Print,
                onClick = onPrintClick,
                testTag = "ticket_print_${ticket.id}"
            )
            PillButton(
                text = "واتساب",
                containerColor = VaultGreen,
                icon = Icons.Filled.Chat,
                onClick = onWhatsAppClick,
                testTag = "ticket_wa_${ticket.id}"
            )
            if (ticket.status == TicketStatus.IN_PROGRESS || ticket.status == TicketStatus.READY) {
                PillButton(
                    text = "+ قطعة غيار",
                    containerColor = VaultOrange,
                    icon = Icons.Filled.AddShoppingCart,
                    onClick = onAddPartClick,
                    testTag = "ticket_add_part_${ticket.id}"
                )
                if (ticket.status == TicketStatus.IN_PROGRESS) {
                    PillButton(
                        text = "تحديد كجاهز",
                        containerColor = ExpenseYellow,
                        contentColor = DarkInk,
                        icon = Icons.Filled.CheckCircle,
                        onClick = onMarkReadyClick
                    )
                }
                val deliverLabel = if (ticket.type == RepairType.MAINTENANCE_4010) {
                    "تسليم وترحيل إيراد صيانة"
                } else {
                    "تسليم وترحيل إيراد برمجة"
                }
                PillButton(
                    text = deliverLabel,
                    containerColor = VaultBlue,
                    icon = Icons.Filled.DoneAll,
                    onClick = onDeliverClick,
                    testTag = "ticket_deliver_${ticket.id}"
                )
            }
        }

        if (!isCancelled) {
            Spacer(modifier = Modifier.height(8.dp))
            EditDeleteActionRow(
                onEdit = onEditClick,
                onDelete = onDeleteClick,
                editTestTag = "ticket_edit_${ticket.id}",
                deleteTestTag = "ticket_delete_${ticket.id}"
            )
        }
    }
}

@Composable
fun NewTicketModal(
    onDismiss: () -> Unit,
    onCreate: (
        type: RepairType,
        customerName: String,
        customerPhone: String,
        deviceModel: String,
        faultDescription: String,
        accessories: String,
        laborFee: Double,
        lockPattern: String
    ) -> Boolean
) {
    var selectedType by remember { mutableStateOf(RepairType.MAINTENANCE_4010) }
    var customerName by remember { mutableStateOf("") }
    var customerPhone by remember { mutableStateOf("") }
    var deviceModel by remember { mutableStateOf("") }
    var faultDesc by remember { mutableStateOf("") }
    var accessories by remember { mutableStateOf("") }
    var laborFeeStr by remember { mutableStateOf("") }
    val patternNodes = remember { mutableStateListOf<Int>() }

    AlAmirModalDialog(
        title = "سند استلام جديد",
        badgeCode = "REC-NEW",
        onDismiss = onDismiss
    ) {
        Text("نوع الخدمة والتوجيه المحاسبي", fontWeight = FontWeight.Bold, fontSize = 13.sp)
        Spacer(modifier = Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = selectedType == RepairType.MAINTENANCE_4010,
                onClick = { selectedType = RepairType.MAINTENANCE_4010 },
                label = { Text("صيانة هاردوير (4010)") },
                modifier = Modifier.weight(1f)
            )
            FilterChip(
                selected = selectedType == RepairType.PROGRAMMING_4015,
                onClick = { selectedType = RepairType.PROGRAMMING_4015 },
                label = { Text("برمجة وسوفتوير (4015)") },
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(modifier = Modifier.height(8.dp))
        OutlinedTextField(
            value = customerName,
            onValueChange = { customerName = it },
            label = { Text("اسم العميل *") },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("ticket_customer_input")
        )
        Spacer(modifier = Modifier.height(8.dp))
        OutlinedTextField(
            value = customerPhone,
            onValueChange = { customerPhone = it },
            label = { Text("رقم الهاتف") },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(8.dp))
        OutlinedTextField(
            value = deviceModel,
            onValueChange = { deviceModel = it },
            label = { Text("موديل الجهاز *") },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("ticket_device_input")
        )
        Spacer(modifier = Modifier.height(8.dp))
        OutlinedTextField(
            value = faultDesc,
            onValueChange = { faultDesc = it },
            label = { Text("وصف العطل / العمل المطلوب *") },
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("ticket_fault_input")
        )
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = accessories,
                onValueChange = { accessories = it },
                label = { Text("الملحقات") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.weight(1f)
            )
            MoneyTextField(
                value = laborFeeStr,
                onValueChange = { laborFeeStr = it },
                label = "الأجرة (ر.ي)",
                modifier = Modifier.weight(1f),
                testTag = "ticket_labor_input"
            )
        }

        Spacer(modifier = Modifier.height(12.dp))
        Text("توثيق نمط القفل (اضغط النقاط بالتسلسل)", fontWeight = FontWeight.Bold, fontSize = 13.sp)
        Spacer(modifier = Modifier.height(8.dp))
        LockPatternPad(
            selectedNodes = patternNodes,
            onNodeTap = { num ->
                if (!patternNodes.contains(num)) {
                    patternNodes.add(num)
                }
            },
            onClear = { patternNodes.clear() }
        )

        Spacer(modifier = Modifier.height(14.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            PillButton(
                text = "حفظ سند الاستلام",
                containerColor = VaultBlue,
                onClick = {
                    val fee = laborFeeStr.toDoubleOrNull() ?: 0.0
                    val pattern = patternNodes.joinToString("-")
                    if (onCreate(selectedType, customerName, customerPhone, deviceModel, faultDesc, accessories, fee, pattern)) {
                        onDismiss()
                    }
                },
                modifier = Modifier.weight(1f),
                testTag = "save_new_ticket_button"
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
private fun EditRepairTicketModal(
    ticket: RepairTicket,
    state: AppState,
    isClosedDay: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (
        type: RepairType,
        customerName: String,
        customerPhone: String,
        deviceModel: String,
        faultDescription: String,
        accessories: String,
        laborFee: Double,
        lockPattern: String,
        status: TicketStatus,
        parts: List<TicketPart>,
        managerPassword: String?
    ) -> Boolean
) {
    var selectedType by remember { mutableStateOf(ticket.type) }
    var selectedStatus by remember { mutableStateOf(ticket.status) }
    var customerName by remember { mutableStateOf(ticket.customerName) }
    var customerPhone by remember { mutableStateOf(ticket.customerPhone) }
    var deviceModel by remember { mutableStateOf(ticket.deviceModel) }
    var faultDesc by remember { mutableStateOf(ticket.faultDescription) }
    var accessories by remember { mutableStateOf(ticket.accessories) }
    var laborFeeStr by remember { mutableStateOf(ticket.laborFee.toLong().toString()) }
    val patternNodes = remember {
        mutableStateListOf<Int>().apply {
            ticket.lockPattern.split("-").mapNotNull { it.trim().toIntOrNull() }
                .filter { it in 1..9 }
                .forEach { add(it) }
        }
    }
    val editableParts = remember {
        mutableStateListOf<TicketPart>().apply { addAll(ticket.parts) }
    }
    var showAddPartInline by remember { mutableStateOf(false) }
    var addItemId by remember { mutableStateOf(state.inventoryItems.firstOrNull()?.id) }
    var password by remember { mutableStateOf("") }

    AlAmirModalDialog(
        title = "تعديل سند الاستلام",
        badgeCode = ticket.id,
        onDismiss = onDismiss
    ) {
        Text("نوع الخدمة:", fontWeight = FontWeight.Bold, fontSize = 12.sp)
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = selectedType == RepairType.MAINTENANCE_4010,
                onClick = { selectedType = RepairType.MAINTENANCE_4010 },
                label = { Text("صيانة (4010)") },
                modifier = Modifier.weight(1f)
            )
            FilterChip(
                selected = selectedType == RepairType.PROGRAMMING_4015,
                onClick = { selectedType = RepairType.PROGRAMMING_4015 },
                label = { Text("برمجة (4015)") },
                modifier = Modifier.weight(1f)
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text("حالة السند:", fontWeight = FontWeight.Bold, fontSize = 12.sp)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            listOf(TicketStatus.IN_PROGRESS, TicketStatus.READY, TicketStatus.DELIVERED).forEach { st ->
                FilterChip(
                    selected = selectedStatus == st,
                    onClick = { selectedStatus = st },
                    label = { Text(st.label) }
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))
        OutlinedTextField(
            value = customerName,
            onValueChange = { customerName = it },
            label = { Text("اسم العميل *") },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth().testTag("edit_ticket_customer")
        )
        Spacer(modifier = Modifier.height(8.dp))
        OutlinedTextField(
            value = customerPhone,
            onValueChange = { customerPhone = it },
            label = { Text("رقم الهاتف") },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(8.dp))
        OutlinedTextField(
            value = deviceModel,
            onValueChange = { deviceModel = it },
            label = { Text("موديل الجهاز *") },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(8.dp))
        OutlinedTextField(
            value = faultDesc,
            onValueChange = { faultDesc = it },
            label = { Text("وصف العطل / العمل *") },
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = accessories,
                onValueChange = { accessories = it },
                label = { Text("الملحقات") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.weight(1f)
            )
            MoneyTextField(
                value = laborFeeStr,
                onValueChange = { laborFeeStr = it },
                label = "الأجرة (ر.ي)",
                modifier = Modifier.weight(1f),
                testTag = "edit_ticket_labor"
            )
        }

        Spacer(modifier = Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("قطع الغيار المرفقة (${editableParts.size}):", fontWeight = FontWeight.Bold, fontSize = 13.sp)
            TextButton(onClick = { showAddPartInline = !showAddPartInline }) {
                Text(if (showAddPartInline) "إخفاء الإضافة" else "+ إضافة قطعة", fontWeight = FontWeight.Bold)
            }
        }
        if (showAddPartInline && state.inventoryItems.isNotEmpty()) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = SlateBg,
                border = BorderStroke(1.dp, CardBorder),
                modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)
            ) {
                Column(modifier = Modifier.padding(10.dp)) {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        state.inventoryItems.forEach { item ->
                            FilterChip(
                                selected = addItemId == item.id,
                                onClick = { addItemId = item.id },
                                label = { Text("${item.name} (${item.quantity})") }
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    PillButton(
                        text = "إدراج القطعة",
                        containerColor = VaultOrange,
                        onClick = {
                            val item = state.inventoryItems.firstOrNull { it.id == addItemId }
                            if (item != null) {
                                editableParts.add(
                                    TicketPart(
                                        itemId = item.id,
                                        name = item.name,
                                        quantity = 1,
                                        costPrice = item.costPrice,
                                        sellPrice = item.sellPrice
                                    )
                                )
                                showAddPartInline = false
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
        editableParts.forEachIndexed { index, part ->
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = SlateBg,
                border = BorderStroke(1.dp, CardBorder),
                modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp)
            ) {
                Row(
                    modifier = Modifier.padding(8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(part.name, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        Text("السعر: ${Formatters.money(part.sellPrice)} × ${part.quantity}", fontSize = 11.sp, color = MutedText)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = {
                            if (part.quantity > 1) {
                                editableParts[index] = part.copy(quantity = part.quantity - 1)
                            }
                        }) {
                            Icon(Icons.Filled.RemoveCircleOutline, contentDescription = "إنقاص الكمية")
                        }
                        Text("${part.quantity}", fontWeight = FontWeight.Bold)
                        IconButton(onClick = {
                            editableParts[index] = part.copy(quantity = part.quantity + 1)
                        }) {
                            Icon(Icons.Filled.AddCircleOutline, contentDescription = "زيادة الكمية")
                        }
                        IconButton(onClick = { editableParts.removeAt(index) }) {
                            Icon(Icons.Filled.DeleteOutline, contentDescription = "حذف القطعة", tint = DangerRed)
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))
        Text("نمط القفل:", fontWeight = FontWeight.Bold, fontSize = 13.sp)
        Spacer(modifier = Modifier.height(6.dp))
        LockPatternPad(
            selectedNodes = patternNodes,
            onNodeTap = { num -> if (!patternNodes.contains(num)) patternNodes.add(num) },
            onClear = { patternNodes.clear() }
        )

        ClosedDayPasswordField(
            isClosedDay = isClosedDay,
            password = password,
            onPasswordChange = { password = it }
        )

        Spacer(modifier = Modifier.height(14.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            PillButton(
                text = "حفظ التعديلات",
                containerColor = RoyalBlue,
                icon = Icons.Filled.Save,
                onClick = {
                    val fee = laborFeeStr.toDoubleOrNull() ?: 0.0
                    val pattern = patternNodes.joinToString("-")
                    onSubmit(
                        selectedType,
                        customerName,
                        customerPhone,
                        deviceModel,
                        faultDesc,
                        accessories,
                        fee,
                        pattern,
                        selectedStatus,
                        editableParts.toList(),
                        if (isClosedDay) password else null
                    )
                },
                modifier = Modifier.weight(1f),
                testTag = "save_edit_ticket_button"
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
private fun AddPartToTicketModal(
    ticket: RepairTicket,
    state: AppState,
    onDismiss: () -> Unit,
    onSubmit: (itemId: String?, customName: String, qty: Int, customCost: Double, customSell: Double) -> Boolean
) {
    var useFromInventory by remember { mutableStateOf(true) }
    var selectedItemId by remember { mutableStateOf(state.inventoryItems.firstOrNull()?.id) }
    var customName by remember { mutableStateOf("") }
    var qtyStr by remember { mutableStateOf("1") }
    var customCostStr by remember { mutableStateOf("") }
    var customSellStr by remember { mutableStateOf("") }

    AlAmirModalDialog(
        title = "إضافة قطعة غيار للسند",
        badgeCode = ticket.id,
        onDismiss = onDismiss
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = useFromInventory,
                onClick = { useFromInventory = true },
                label = { Text("من المخزون (1200)") },
                modifier = Modifier.weight(1f)
            )
            FilterChip(
                selected = !useFromInventory,
                onClick = { useFromInventory = false },
                label = { Text("قطعة خارجية مخصصة") },
                modifier = Modifier.weight(1f)
            )
        }
        Spacer(modifier = Modifier.height(10.dp))

        if (useFromInventory) {
            Text("اختر الصنف من المخزون:", fontWeight = FontWeight.Bold, fontSize = 13.sp)
            Spacer(modifier = Modifier.height(6.dp))
            state.inventoryItems.forEach { item ->
                val selected = item.id == selectedItemId
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (selected) VaultBlueSoft else SlateBg,
                    border = BorderStroke(1.dp, if (selected) VaultBlue else CardBorder),
                    onClick = { selectedItemId = item.id },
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
                            Text(item.name, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            Text("المتاح: ${item.quantity} | البيع: ${Formatters.money(item.sellPrice)}", fontSize = 11.sp, color = MutedText)
                        }
                        if (selected) {
                            Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = VaultBlue)
                        }
                    }
                }
            }
        } else {
            OutlinedTextField(
                value = customName,
                onValueChange = { customName = it },
                label = { Text("اسم القطعة") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MoneyTextField(
                    value = customCostStr,
                    onValueChange = { customCostStr = it },
                    label = "التكلفة",
                    modifier = Modifier.weight(1f)
                )
                MoneyTextField(
                    value = customSellStr,
                    onValueChange = { customSellStr = it },
                    label = "سعر البيع",
                    modifier = Modifier.weight(1f)
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))
        MoneyTextField(
            value = qtyStr,
            onValueChange = { qtyStr = it },
            label = "الكمية"
        )
        Spacer(modifier = Modifier.height(14.dp))
        PillButton(
            text = "إضافة القطعة للسند",
            containerColor = VaultOrange,
            onClick = {
                val qty = qtyStr.toIntOrNull() ?: 1
                onSubmit(
                    if (useFromInventory) selectedItemId else null,
                    customName,
                    qty,
                    customCostStr.toDoubleOrNull() ?: 0.0,
                    customSellStr.toDoubleOrNull() ?: 0.0
                )
            },
            modifier = Modifier.fillMaxWidth()
        )
    }
}
