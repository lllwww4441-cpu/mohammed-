package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.AppState
import com.example.model.ShopSettings
import com.example.ui.components.*
import com.example.ui.theme.*

@Composable
fun SettingsScreen(
    state: AppState,
    onSaveSettings: (ShopSettings) -> Boolean,
    onPickLogo: (Uri) -> Unit,
    onRemoveLogo: () -> Unit,
    onOpenAuditLog: () -> Unit,
    onOpenBackup: () -> Unit
) {
    val current = state.shopSettings
    var shopName by remember(current.shopName) { mutableStateOf(current.shopName) }
    var phone by remember(current.phone) { mutableStateOf(current.phone) }
    var address by remember(current.address) { mutableStateOf(current.address) }
    var invoiceFooter by remember(current.invoiceFooter) { mutableStateOf(current.invoiceFooter) }
    var whatsappTemplate by remember(current.whatsappTemplate) { mutableStateOf(current.whatsappTemplate) }
    var managerPassword by remember(current.managerPassword) { mutableStateOf(current.managerPassword) }
    var showPassword by remember { mutableStateOf(false) }

    val logoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) onPickLogo(uri)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SlateBg)
            .verticalScroll(rememberScrollState())
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        AlAmirCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    ShopLogoAvatar(shopSettings = current, sizeDp = 58.dp)
                    Column {
                        Text(
                            text = "هوية وشعار المحل",
                            style = MaterialTheme.typography.titleMedium,
                            color = DarkInk
                        )
                        Text(
                            text = "تظهر البيانات والشعار في الواجهة والفواتير وسندات QR والواتساب والتقارير",
                            style = MaterialTheme.typography.bodySmall,
                            color = MutedText
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PillButton(
                    text = "اختيار شعار من المعرض",
                    containerColor = RoyalBlue,
                    icon = Icons.Filled.Image,
                    onClick = {
                        logoPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    modifier = Modifier.weight(1f),
                    testTag = "settings_pick_logo_button"
                )
                if (current.logoUri.isNotBlank()) {
                    PillButton(
                        text = "إزالة الشعار",
                        containerColor = DangerRed,
                        icon = Icons.Filled.DeleteOutline,
                        onClick = onRemoveLogo
                    )
                }
            }
        }

        AlAmirCard {
            Text("بيانات المحل الأساسية", style = MaterialTheme.typography.titleMedium, color = DarkInk)
            Spacer(modifier = Modifier.height(10.dp))

            OutlinedTextField(
                value = shopName,
                onValueChange = { shopName = it },
                label = { Text("اسم المحل *") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("settings_shop_name_input")
            )
            Spacer(modifier = Modifier.height(8.dp))

            OutlinedTextField(
                value = phone,
                onValueChange = { phone = it },
                label = { Text("رقم هاتف المحل") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("settings_shop_phone_input")
            )
            Spacer(modifier = Modifier.height(8.dp))

            OutlinedTextField(
                value = address,
                onValueChange = { address = it },
                label = { Text("العنوان") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("settings_shop_address_input")
            )
            Spacer(modifier = Modifier.height(8.dp))

            OutlinedTextField(
                value = invoiceFooter,
                onValueChange = { invoiceFooter = it },
                label = { Text("تذييل الفاتورة والتقارير") },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("settings_invoice_footer_input")
            )
        }

        AlAmirCard {
            Text("قالب رسالة واتساب للعملاء", style = MaterialTheme.typography.titleMedium, color = DarkInk)
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "المتغيرات المتاحة: {customer} العميل، {shop} اسم المحل، {device} الجهاز، {id} رقم السند، {status} الحالة، {total} الإجمالي",
                style = MaterialTheme.typography.bodySmall,
                color = MutedText
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf("{customer}", "{shop}", "{device}", "{id}", "{status}", "{total}").forEach { token ->
                    FilterChip(
                        selected = false,
                        onClick = { whatsappTemplate = "$whatsappTemplate $token" },
                        label = { Text(token, fontFamily = MonoFontFamily, fontSize = 11.sp) }
                    )
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedTextField(
                value = whatsappTemplate,
                onValueChange = { whatsappTemplate = it },
                label = { Text("نص رسالة واتساب") },
                minLines = 3,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("settings_whatsapp_template_input")
            )
        }

        AlAmirCard {
            Text("الأمان وصلاحية اليوميات المقفلة", style = MaterialTheme.typography.titleMedium, color = DarkInk)
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "تُطلب كلمة سر المدير عند تعديل أو حذف أي سند بعد إقفال اليومية وتسجل العملية كقيد تسوية في سجل التدقيق.",
                style = MaterialTheme.typography.bodySmall,
                color = MutedText
            )
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedTextField(
                value = managerPassword,
                onValueChange = { managerPassword = it },
                label = { Text("كلمة سر المدير *") },
                singleLine = true,
                visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                trailingIcon = {
                    IconButton(onClick = { showPassword = !showPassword }) {
                        Icon(
                            imageVector = if (showPassword) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                            contentDescription = "إظهار أو إخفاء كلمة السر"
                        )
                    }
                },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("settings_manager_password_input")
            )
            Spacer(modifier = Modifier.height(14.dp))
            PillButton(
                text = "حفظ جميع الإعدادات",
                containerColor = VaultGreen,
                icon = Icons.Filled.Save,
                onClick = {
                    onSaveSettings(
                        current.copy(
                            shopName = shopName,
                            phone = phone,
                            address = address,
                            invoiceFooter = invoiceFooter,
                            whatsappTemplate = whatsappTemplate,
                            managerPassword = managerPassword
                        )
                    )
                },
                modifier = Modifier.fillMaxWidth(),
                testTag = "settings_save_button"
            )
        }

        AlAmirCard {
            Text("أدوات المراقبة والنسخ الاحتياطي", style = MaterialTheme.typography.titleMedium, color = DarkInk)
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PillButton(
                    text = "سجل التعديلات (${state.auditLogs.size})",
                    containerColor = ToolsIndigo,
                    icon = Icons.Filled.History,
                    onClick = onOpenAuditLog,
                    modifier = Modifier.weight(1f),
                    testTag = "settings_open_audit_button"
                )
                PillButton(
                    text = "السحابة والنسخ",
                    containerColor = NavyDeep,
                    icon = Icons.Filled.CloudSync,
                    onClick = onOpenBackup,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}
