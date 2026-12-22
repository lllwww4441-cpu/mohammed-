package com.example.ui.components

import android.graphics.BitmapFactory
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.model.ChartOfAccounts
import com.example.model.ShopSettings
import com.example.ui.theme.*
import com.example.util.Formatters
import com.example.util.QrCodeGenerator
import com.example.viewmodel.MainTab
import java.io.File

fun vaultAccentColor(code: String): Color = when (code) {
    ChartOfAccounts.VAULT_ACCESSORIES -> VaultGreen
    ChartOfAccounts.VAULT_REPAIR -> VaultBlue
    ChartOfAccounts.VAULT_WALLETS -> VaultPurple
    ChartOfAccounts.VAULT_EXPENSES -> VaultOrange
    ChartOfAccounts.VAULT_PRINT -> VaultTeal
    ChartOfAccounts.DIGITAL_WALLETS -> VaultPurple
    else -> NavyDeep
}

fun vaultSoftColor(code: String): Color = when (code) {
    ChartOfAccounts.VAULT_ACCESSORIES -> VaultGreenSoft
    ChartOfAccounts.VAULT_REPAIR -> VaultBlueSoft
    ChartOfAccounts.VAULT_WALLETS -> VaultPurpleSoft
    ChartOfAccounts.VAULT_EXPENSES -> VaultOrangeSoft
    ChartOfAccounts.VAULT_PRINT -> VaultTealSoft
    ChartOfAccounts.DIGITAL_WALLETS -> VaultPurpleSoft
    else -> SlateBg
}

@Composable
fun ShopLogoAvatar(
    shopSettings: ShopSettings,
    sizeDp: Dp = 44.dp
) {
    val logoBitmap = remember(shopSettings.logoUri) {
        if (shopSettings.logoUri.isNotBlank()) {
            val file = File(shopSettings.logoUri)
            if (file.exists()) {
                runCatching { BitmapFactory.decodeFile(file.absolutePath)?.asImageBitmap() }.getOrNull()
            } else null
        } else null
    }
    Box(
        modifier = Modifier
            .size(sizeDp)
            .clip(RoundedCornerShape(12.dp))
            .background(NavyDeep),
        contentAlignment = Alignment.Center
    ) {
        if (logoBitmap != null) {
            Image(
                bitmap = logoBitmap,
                contentDescription = shopSettings.shopName,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            val shortLabel = shopSettings.shopName.trim().split(" ").firstOrNull()?.take(6) ?: "المحل"
            Text(
                text = shortLabel,
                color = Color.White,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 11.sp,
                maxLines = 1
            )
        }
    }
}

@Composable
fun AlAmirHeader(
    screenTitle: String,
    shopSettings: ShopSettings,
    capitalText: String,
    isCloudAuthenticated: Boolean,
    isCloudSyncing: Boolean,
    hasCloudError: Boolean,
    showMenuButton: Boolean,
    onMenuClick: () -> Unit,
    onCapitalBadgeClick: () -> Unit,
    onBackupClick: () -> Unit,
    onLogoutClick: () -> Unit
) {
    Surface(
        color = CardWhite,
        shadowElevation = 2.dp,
        border = BorderStroke(1.dp, CardBorder)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 10.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                if (showMenuButton) {
                    IconButton(
                        onClick = onMenuClick,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("header_drawer_toggle")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Menu,
                            contentDescription = "فتح القائمة الرئيسية",
                            tint = NavyDeep
                        )
                    }
                }
                ShopLogoAvatar(shopSettings = shopSettings, sizeDp = 42.dp)
                Spacer(modifier = Modifier.width(8.dp))
                Column {
                    Text(
                        text = screenTitle,
                        style = MaterialTheme.typography.titleMedium,
                        color = DarkInk,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = shopSettings.shopName.ifBlank { "الأصيل فون" },
                        style = MaterialTheme.typography.bodySmall,
                        color = MutedText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = VaultGreenSoft,
                    border = BorderStroke(1.dp, VaultGreen.copy(alpha = 0.35f)),
                    modifier = Modifier
                        .defaultMinSize(minHeight = 40.dp)
                        .clip(RoundedCornerShape(50))
                        .clickable { onCapitalBadgeClick() }
                        .testTag("header_closing_badge")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(VaultGreen)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = "رأس مال $capitalText | إقفال",
                            color = Color(0xFF065F46),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                    }
                }

                IconButton(
                    onClick = onBackupClick,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("header_backup_button")
                ) {
                    if (isCloudSyncing) {
                        CircularProgressIndicator(
                            color = RoyalBlue,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(20.dp)
                        )
                    } else {
                        Icon(
                            imageVector = when {
                                !isCloudAuthenticated -> Icons.Filled.CloudSync
                                hasCloudError -> Icons.Filled.CloudOff
                                else -> Icons.Filled.CloudDone
                            },
                            contentDescription = "الحفظ السحابي والنسخ الاحتياطي",
                            tint = when {
                                !isCloudAuthenticated -> RoyalBlue
                                hasCloudError -> DangerRed
                                else -> VaultGreen
                            }
                        )
                    }
                }

                IconButton(
                    onClick = onLogoutClick,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("header_logout_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Logout,
                        contentDescription = "تسجيل الخروج",
                        tint = MutedText
                    )
                }
            }
        }
    }
}

@Composable
fun AlAmirSideDrawerContent(
    activeTab: MainTab,
    shopSettings: ShopSettings,
    operatorEmail: String,
    onSelectTab: (MainTab) -> Unit
) {
    val tabsWithIcons = remember {
        listOf(
            MainTab.HOME to Icons.Filled.Dashboard,
            MainTab.VAULTS to Icons.Filled.AccountBalanceWallet,
            MainTab.REPAIRS to Icons.Filled.Build,
            MainTab.POS to Icons.Filled.PointOfSale,
            MainTab.INVENTORY to Icons.Filled.Inventory2,
            MainTab.WALLETS to Icons.Filled.PhoneAndroid,
            MainTab.STOCKTAKE to Icons.Filled.FactCheck,
            MainTab.REPORTS_TOOLS to Icons.Filled.Assessment,
            MainTab.SETTINGS to Icons.Filled.Settings
        )
    }

    ModalDrawerSheet(
        drawerContainerColor = CardWhite,
        modifier = Modifier.width(276.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxHeight()
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = SlateBg,
                border = BorderStroke(1.dp, CardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ShopLogoAvatar(shopSettings = shopSettings, sizeDp = 46.dp)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = shopSettings.shopName.ifBlank { "الأصيل فون" },
                            style = MaterialTheme.typography.titleMedium,
                            color = DarkInk,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = shopSettings.phone.ifBlank { operatorEmail.ifBlank { "الوضع المحلي" } },
                            style = MaterialTheme.typography.bodySmall,
                            color = MutedText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "الأقسام الرئيسية",
                style = MaterialTheme.typography.labelMedium,
                color = MutedText,
                modifier = Modifier.padding(horizontal = 8.dp)
            )

            tabsWithIcons.forEach { (tab, icon) ->
                val selected = tab == activeTab
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (selected) NavyDeep else Color.Transparent,
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { onSelectTab(tab) }
                        .testTag("nav_tab_${tab.name.lowercase()}")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = tab.title,
                            tint = if (selected) Color.White else MutedText,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = tab.title,
                            color = if (selected) Color.White else DarkInk,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            fontSize = 14.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        if (selected) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(VaultGreen)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun EditDeleteActionRow(
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    enabled: Boolean = true,
    editTestTag: String = "",
    deleteTestTag: String = ""
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        PillButton(
            text = "تعديل",
            containerColor = RoyalBlue,
            icon = Icons.Filled.Edit,
            enabled = enabled,
            onClick = onEdit,
            testTag = editTestTag
        )
        PillButton(
            text = "حذف",
            containerColor = DangerRed,
            icon = Icons.Filled.DeleteOutline,
            enabled = enabled,
            onClick = onDelete,
            testTag = deleteTestTag
        )
    }
}

@Composable
fun ClosedDayPasswordField(
    isClosedDay: Boolean,
    password: String,
    onPasswordChange: (String) -> Unit
) {
    if (!isClosedDay) return
    Spacer(modifier = Modifier.height(10.dp))
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = ExpenseYellowSoft,
        border = BorderStroke(1.dp, ExpenseYellow),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(Icons.Filled.Lock, contentDescription = null, tint = Color(0xFF92400E), modifier = Modifier.size(18.dp))
                Text(
                    text = "تنبيه: هذا السند ضمن يومية مقفلة — سيتم تسجيل قيد تسوية بعد إدخال كلمة سر المدير.",
                    color = Color(0xFF92400E),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedTextField(
                value = password,
                onValueChange = onPasswordChange,
                label = { Text("كلمة سر المدير (الافتراضية 1234) *") },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("closed_day_password_input")
            )
        }
    }
}

@Composable
fun ConfirmDeleteDialog(
    title: String,
    summary: String,
    isClosedDay: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (managerPassword: String?) -> Boolean
) {
    var password by remember { mutableStateOf("") }

    AlAmirModalDialog(
        title = title,
        badgeCode = "إلغاء",
        onDismiss = onDismiss
    ) {
        Text(
            text = "هل أنت متأكد من حذف/إلغاء هذا السند؟ سيتم عكس أثره المالي والمخزني وحفظه كسند ملغي في السجل دون إعادة استخدام رقمه.",
            color = DarkInk,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium
        )
        Spacer(modifier = Modifier.height(8.dp))
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = DangerRedSoft,
            border = BorderStroke(1.dp, DangerRed.copy(alpha = 0.35f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = summary,
                color = DangerRed,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp,
                modifier = Modifier.padding(10.dp)
            )
        }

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
                text = "تأكيد الحذف والإلغاء",
                containerColor = DangerRed,
                icon = Icons.Filled.DeleteForever,
                onClick = {
                    val ok = onConfirm(if (isClosedDay) password else null)
                    if (ok) onDismiss()
                },
                modifier = Modifier.weight(1f),
                testTag = "confirm_delete_button"
            )
            OutlinedButton(
                onClick = onDismiss,
                shape = RoundedCornerShape(50),
                modifier = Modifier.defaultMinSize(minHeight = 48.dp)
            ) {
                Text("تراجع")
            }
        }
    }
}

@Composable
fun AlAmirCard(
    modifier: Modifier = Modifier,
    padding: Dp = 16.dp,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = CardWhite,
        shadowElevation = 2.dp,
        border = BorderStroke(1.dp, CardBorder)
    ) {
        Column(
            modifier = Modifier.padding(padding),
            content = content
        )
    }
}

@Composable
fun PillButton(
    text: String,
    containerColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    contentColor: Color = Color.White,
    enabled: Boolean = true,
    testTag: String = ""
) {
    val primaryContainer = NavyDeep
    val primaryContent = GoldPrimary
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(50),
        colors = ButtonDefaults.buttonColors(
            containerColor = primaryContainer,
            contentColor = primaryContent,
            disabledContainerColor = primaryContainer.copy(alpha = 0.45f),
            disabledContentColor = primaryContent.copy(alpha = 0.8f)
        ),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
        modifier = modifier
            .defaultMinSize(minHeight = 48.dp)
            .then(if (testTag.isNotEmpty()) Modifier.testTag(testTag) else Modifier)
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
        }
        Text(
            text = text,
            fontWeight = FontWeight.Bold,
            fontSize = 13.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun MonoDarkBadge(
    code: String,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = NavyDeep,
        modifier = modifier
    ) {
        Text(
            text = code,
            color = Color.White,
            fontFamily = MonoFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 12.sp,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}

@Composable
fun StatusPill(
    label: String,
    bgColor: Color,
    textColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(50),
        color = bgColor,
        modifier = modifier
    ) {
        Text(
            text = label,
            color = textColor,
            fontWeight = FontWeight.Bold,
            fontSize = 11.sp,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            maxLines = 1
        )
    }
}

@Composable
fun AlAmirModalDialog(
    title: String,
    onDismiss: () -> Unit,
    badgeCode: String? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.55f))
                .clickable(onClick = onDismiss)
                .padding(16.dp),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = CardWhite,
                shadowElevation = 10.dp,
                modifier = Modifier
                    .widthIn(max = 560.dp)
                    .fillMaxWidth()
                    .clickable(enabled = false) {}
            ) {
                Column(
                    modifier = Modifier
                        .padding(18.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = title,
                                style = MaterialTheme.typography.titleLarge,
                                color = DarkInk
                            )
                            if (badgeCode != null) {
                                MonoDarkBadge(code = badgeCode)
                            }
                        }
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = "إغلاق",
                                tint = MutedText
                            )
                        }
                    }
                    HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp), color = CardBorder)
                    content()
                }
            }
        }
    }
}

@Composable
fun LockPatternPad(
    selectedNodes: List<Int>,
    onNodeTap: (Int) -> Unit,
    onClear: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.fillMaxWidth()
    ) {
        Box(
            modifier = Modifier
                .size(210.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(SlateBg)
                .border(1.dp, CardBorder, RoundedCornerShape(16.dp))
                .padding(14.dp)
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                if (selectedNodes.size >= 2) {
                    fun centerOf(node: Int): Offset {
                        val idx = node - 1
                        val row = idx / 3
                        val col = idx % 3
                        val stepX = size.width / 3f
                        val stepY = size.height / 3f
                        return Offset(col * stepX + stepX / 2f, row * stepY + stepY / 2f)
                    }
                    for (i in 0 until selectedNodes.size - 1) {
                        drawLine(
                            color = VaultBlue,
                            start = centerOf(selectedNodes[i]),
                            end = centerOf(selectedNodes[i + 1]),
                            strokeWidth = 8f,
                            cap = StrokeCap.Round
                        )
                    }
                }
            }
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.SpaceEvenly
            ) {
                for (r in 0..2) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        for (c in 0..2) {
                            val num = r * 3 + c + 1
                            val isSelected = selectedNodes.contains(num)
                            val order = selectedNodes.indexOf(num) + 1
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(if (isSelected) VaultBlue else CardWhite)
                                    .border(
                                        width = 2.dp,
                                        color = if (isSelected) RoyalBlue else CardBorder,
                                        shape = CircleShape
                                    )
                                    .clickable { onNodeTap(num) }
                                    .testTag("lock_node_$num"),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = if (isSelected) "$num ($order)" else "$num",
                                    color = if (isSelected) Color.White else DarkInk,
                                    fontFamily = MonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = if (isSelected) 11.sp else 14.sp
                                )
                            }
                        }
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            MonoDarkBadge(
                code = if (selectedNodes.isEmpty()) "بدون نمط" else selectedNodes.joinToString("-")
            )
            TextButton(onClick = onClear) {
                Text("مسح النمط", color = DangerRed, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
fun QrCodeCanvas(
    payload: String,
    sizeDp: Dp = 200.dp
) {
    val matrix = remember(payload) { QrCodeGenerator.encode(payload) }
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = Color.White,
        border = BorderStroke(1.dp, CardBorder),
        modifier = Modifier.size(sizeDp)
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .padding(14.dp)
        ) {
            val count = matrix.size
            val cellSize = size.width / count
            for (y in 0 until count) {
                for (x in 0 until count) {
                    if (matrix[y][x]) {
                        drawRect(
                            color = NavyDeep,
                            topLeft = Offset(x * cellSize, y * cellSize),
                            size = Size(cellSize + 0.5f, cellSize + 0.5f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun MoneyTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    testTag: String = ""
) {
    OutlinedTextField(
        value = value,
        onValueChange = { input ->
            val filtered = input.filter { it.isDigit() || it == '.' }
            onValueChange(filtered)
        },
        label = { Text(label) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        shape = RoundedCornerShape(12.dp),
        modifier = modifier
            .fillMaxWidth()
            .then(if (testTag.isNotEmpty()) Modifier.testTag(testTag) else Modifier)
    )
}

@Composable
fun VaultSelectorRow(
    selectedCode: String,
    onSelect: (String) -> Unit,
    includeMainAndWallet: Boolean = true
) {
    val codes = if (includeMainAndWallet) {
        listOf(
            ChartOfAccounts.MAIN_TREASURY,
            ChartOfAccounts.VAULT_ACCESSORIES,
            ChartOfAccounts.VAULT_REPAIR,
            ChartOfAccounts.VAULT_WALLETS,
            ChartOfAccounts.VAULT_EXPENSES,
            ChartOfAccounts.VAULT_PRINT,
            ChartOfAccounts.DIGITAL_WALLETS
        )
    } else {
        ChartOfAccounts.vaultCodes
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        codes.forEach { code ->
            val selected = code == selectedCode
            val acc = ChartOfAccounts.find(code)
            FilterChip(
                selected = selected,
                onClick = { onSelect(code) },
                label = {
                    Text(
                        text = "$code - ${acc.name}",
                        fontSize = 12.sp,
                        maxLines = 1
                    )
                },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = NavyDeep,
                    selectedLabelColor = Color.White
                )
            )
        }
    }
}

@Composable
fun BackupAndExportModal(
    currentEmail: String,
    isCloudAuthenticated: Boolean,
    isCloudSyncing: Boolean,
    cloudSyncError: String?,
    lastBackupMillis: Long?,
    onSyncCloudNow: () -> Unit,
    onDismiss: () -> Unit,
    onExportJson: () -> Unit,
    onImportJson: () -> Unit,
    onExportEncrypted: (String) -> Unit,
    onImportEncrypted: (String) -> Unit
) {
    var keyEmail by remember { mutableStateOf(currentEmail.ifBlank { "" }) }

    AlAmirModalDialog(
        title = "السحابة والنسخ الاحتياطي",
        badgeCode = if (isCloudAuthenticated) "CLOUD SYNC" else "AES-256",
        onDismiss = onDismiss
    ) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = if (isCloudAuthenticated && cloudSyncError == null) VaultGreenSoft else SlateBg,
            border = BorderStroke(
                1.dp,
                if (isCloudAuthenticated && cloudSyncError == null) VaultGreen.copy(alpha = 0.35f) else CardBorder
            ),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = if (isCloudAuthenticated) Icons.Filled.CloudDone else Icons.Filled.Storage,
                        contentDescription = null,
                        tint = if (isCloudAuthenticated) VaultGreen else NavyDeep,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = if (isCloudAuthenticated) {
                            if (isCloudSyncing) {
                                "متصل بـ Google — جاري المزامنة"
                            } else if (cloudSyncError != null) {
                                "متصل بـ Google — المزامنة تحتاج مراجعة"
                            } else {
                                "متصل بـ Google — تمت المزامنة"
                            }
                        } else {
                            "الوضع المحلي (بدون مزامنة سحابية)"
                        },
                        fontWeight = FontWeight.Bold,
                        color = DarkInk,
                        fontSize = 13.sp
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = when {
                        !isCloudAuthenticated -> "سجّل الخروج ثم ادخل بحساب Google لحفظ جميع العمليات تلقائياً في السحابة."
                        cloudSyncError != null -> "تنبيه المزامنة: $cloudSyncError"
                        isCloudSyncing -> "جاري حفظ ومزامنة العمليات سحابياً..."
                        else -> "جميع القيود والفواتير وسندات الصيانة والمخزون محفوظة سحابياً تلقائياً."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (cloudSyncError != null) DangerRed else MutedText
                )
                if (isCloudAuthenticated && lastBackupMillis != null) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "آخر مزامنة ناجحة: ${Formatters.dateTime(lastBackupMillis)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MutedText
                    )
                }
                if (isCloudAuthenticated) {
                    Spacer(modifier = Modifier.height(10.dp))
                    PillButton(
                        text = if (isCloudSyncing) "جاري المزامنة..." else "مزامنة جميع العمليات الآن",
                        containerColor = VaultGreen,
                        icon = Icons.Filled.CloudSync,
                        enabled = !isCloudSyncing,
                        onClick = onSyncCloudNow,
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "cloud_sync_now_button"
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))
        Text(
            text = "كما يمكنك تصدير أو استيراد نسخة JSON أو نسخة مشفّرة AES-256-GCM لحفظها في مجلد Google Drive عبر مدير الملفات:",
            style = MaterialTheme.typography.bodySmall,
            color = MutedText
        )
        Spacer(modifier = Modifier.height(10.dp))
        OutlinedTextField(
            value = keyEmail,
            onValueChange = { keyEmail = it },
            label = { Text("بريد التشفير (Gmail / مفتاح النسخة)") },
            placeholder = { Text("example@gmail.com") },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = RoyalBlue,
                unfocusedBorderColor = MutedText.copy(alpha = 0.55f),
                focusedLabelColor = RoyalBlue,
                unfocusedLabelColor = MutedText
            ),
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(14.dp))
        Text("نسخة Drive المشفّرة (AES-256)", fontWeight = FontWeight.Bold, color = DarkInk)
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            PillButton(
                text = "تصدير مشفّر Drive",
                containerColor = RoyalBlue,
                icon = Icons.Filled.EnhancedEncryption,
                onClick = { onExportEncrypted(keyEmail) },
                modifier = Modifier.weight(1f),
                testTag = "export_encrypted_button"
            )
            PillButton(
                text = "استيراد مشفّر",
                containerColor = VaultPurple,
                icon = Icons.Filled.LockOpen,
                onClick = { onImportEncrypted(keyEmail) },
                modifier = Modifier.weight(1f),
                testTag = "import_encrypted_button"
            )
        }

        Spacer(modifier = Modifier.height(16.dp))
        Text("نسخة JSON مفتوحة (نقل سريع)", fontWeight = FontWeight.Bold, color = DarkInk)
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            PillButton(
                text = "تصدير JSON",
                containerColor = VaultGreen,
                icon = Icons.Filled.Download,
                onClick = onExportJson,
                modifier = Modifier.weight(1f),
                testTag = "export_json_button"
            )
            PillButton(
                text = "استيراد JSON",
                containerColor = NavyDeep,
                icon = Icons.Filled.UploadFile,
                onClick = onImportJson,
                modifier = Modifier.weight(1f),
                testTag = "import_json_button"
            )
        }
    }
}
