package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CompareArrows
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.AccountingEngine
import com.example.data.VaultSummary
import com.example.model.AppState
import com.example.model.ChartOfAccounts
import com.example.ui.components.*
import com.example.ui.theme.*
import com.example.util.Formatters

@Composable
fun DashboardScreen(
    state: AppState,
    onQuickNewTicket: () -> Unit,
    onQuickPos: () -> Unit,
    onQuickWallet: () -> Unit,
    onQuickPurchases: () -> Unit,
    onQuickTools: () -> Unit,
    onQuickExpense: () -> Unit,
    onQuickPrintVault: () -> Unit,
    onOpenTransfer: () -> Unit,
    onOpenClosing: () -> Unit,
    onGoToRepairs: () -> Unit
) {
    val kpis = AccountingEngine.computeKpis(state)
    val vaults = ChartOfAccounts.vaultCodes.map {
        AccountingEngine.getVaultSummary(state.journalEntries, it)
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(SlateBg)
    ) {
        val isWide = maxWidth >= 720.dp
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 14.dp)
                .widthIn(max = 1040.dp)
                .align(Alignment.TopCenter),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 1. Dark Hero Liquidity Card
            Surface(
                shape = RoundedCornerShape(20.dp),
                shadowElevation = 6.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Brush.linearGradient(listOf(NavyDeep, NavyMid, RoyalBlue)))
                        .padding(18.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = "إجمالي السيولة النقدية والمحافظ",
                                    color = Color.White.copy(alpha = 0.78f),
                                    fontSize = 13.sp
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = Formatters.money(kpis.totalLiquidity),
                                    color = if (kpis.totalLiquidity < 0) Color(0xFFFCA5A5) else Color.White,
                                    fontSize = 26.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = Color.White.copy(alpha = 0.14f)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.AccountBalance,
                                    contentDescription = "السيولة",
                                    tint = Color.White,
                                    modifier = Modifier.padding(10.dp).size(26.dp)
                                )
                            }
                        }

                        // Mini KPI Tiles inside Hero
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            HeroKpiTile(
                                label = "صيانة وبرمجة",
                                value = Formatters.money(kpis.repairRevenue + kpis.programmingRevenue),
                                valueColor = Color.White,
                                modifier = Modifier.weight(1f)
                            )
                            HeroKpiTile(
                                label = "إيراد الطباعة",
                                value = Formatters.money(kpis.printRevenue),
                                valueColor = Color(0xFF99F6E4),
                                modifier = Modifier.weight(1f)
                            )
                            HeroKpiTile(
                                label = "صافي الربح",
                                value = Formatters.money(kpis.netProfit),
                                valueColor = if (kpis.netProfit < 0) Color(0xFFFCA5A5) else Color(0xFF6EE7B7),
                                modifier = Modifier.weight(1f)
                            )
                        }

                        // Quick Action Pill Buttons
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                PillButton(
                                    text = "استلام صيانة/برمجة",
                                    containerColor = VaultBlue,
                                    icon = Icons.Filled.AddCircle,
                                    onClick = onQuickNewTicket,
                                    modifier = Modifier.weight(1f),
                                    testTag = "quick_new_ticket"
                                )
                                PillButton(
                                    text = "بيع سريع",
                                    containerColor = VaultGreen,
                                    icon = Icons.Filled.PointOfSale,
                                    onClick = onQuickPos,
                                    modifier = Modifier.weight(1f),
                                    testTag = "quick_pos_sale"
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                PillButton(
                                    text = "تحويل محفظة",
                                    containerColor = VaultPurple,
                                    icon = Icons.Filled.PhoneAndroid,
                                    onClick = onQuickWallet,
                                    modifier = Modifier.weight(1f),
                                    testTag = "quick_wallet_transfer"
                                )
                                PillButton(
                                    text = "مشتريات",
                                    containerColor = VaultOrange,
                                    icon = Icons.Filled.ShoppingCart,
                                    onClick = onQuickPurchases,
                                    modifier = Modifier.weight(1f),
                                    testTag = "quick_purchases"
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                PillButton(
                                    text = "الأدوات والاشتراكات",
                                    containerColor = ToolsIndigo,
                                    icon = Icons.Filled.VpnKey,
                                    onClick = onQuickTools,
                                    modifier = Modifier.weight(1f),
                                    testTag = "quick_tools"
                                )
                                PillButton(
                                    text = "مصروف تشغيلي",
                                    containerColor = ExpenseYellow,
                                    contentColor = DarkInk,
                                    icon = Icons.Filled.ReceiptLong,
                                    onClick = onQuickExpense,
                                    modifier = Modifier.weight(1f),
                                    testTag = "quick_expense"
                                )
                            }
                            PillButton(
                                text = "صندوق الطباعة والتصوير (1015)",
                                containerColor = VaultTeal,
                                icon = Icons.Filled.Print,
                                onClick = onQuickPrintVault,
                                modifier = Modifier.fillMaxWidth(),
                                testTag = "quick_print_vault"
                            )
                        }
                    }
                }
            }

            // 2. Live Independent Vaults Grid (1011..1015)
            AlAmirCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "أرصدة الصناديق المستقلة (مباشر)",
                        style = MaterialTheme.typography.titleMedium,
                        color = DarkInk
                    )
                    StatusPill(
                        label = "تحديث فوري",
                        bgColor = VaultGreenSoft,
                        textColor = Color(0xFF065F46)
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))

                if (isWide) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            vaults.take(3).forEach { v ->
                                DashboardVaultMiniCard(vault = v, modifier = Modifier.weight(1f))
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            vaults.drop(3).forEach { v ->
                                DashboardVaultMiniCard(vault = v, modifier = Modifier.weight(1f))
                            }
                        }
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        vaults.chunked(2).forEach { pair ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                pair.forEach { v ->
                                    DashboardVaultMiniCard(vault = v, modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PillButton(
                        text = "تحويل بين الصناديق",
                        containerColor = NavyDeep,
                        icon = Icons.AutoMirrored.Filled.CompareArrows,
                        onClick = onOpenTransfer,
                        modifier = Modifier.weight(1f),
                        testTag = "dash_vault_transfer_button"
                    )
                    PillButton(
                        text = "إقفال اليومية",
                        containerColor = VaultGreen,
                        icon = Icons.Filled.LockClock,
                        onClick = onOpenClosing,
                        modifier = Modifier.weight(1f),
                        testTag = "dash_daily_closing_button"
                    )
                }
            }

            // 3. Repair & Programming Summary Card
            AlAmirCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(46.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(VaultBlueSoft),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.BuildCircle,
                                contentDescription = null,
                                tint = VaultBlue,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                        Column {
                            Text(
                                text = "الصيانة والبرمجة",
                                style = MaterialTheme.typography.titleMedium,
                                color = DarkInk
                            )
                            Text(
                                text = "النشط: ${kpis.activeTicketsCount} أجهزة | الإجمالي: ${kpis.totalTicketsCount} سندات",
                                style = MaterialTheme.typography.bodySmall,
                                color = MutedText
                            )
                        }
                    }
                    PillButton(
                        text = "فتح القسم",
                        containerColor = VaultBlue,
                        onClick = onGoToRepairs,
                        testTag = "dash_open_repairs_button"
                    )
                }
            }
        }
    }
}

@Composable
private fun HeroKpiTile(
    label: String,
    value: String,
    valueColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = Color.White.copy(alpha = 0.11f),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Text(
                text = label,
                color = Color.White.copy(alpha = 0.75f),
                fontSize = 11.sp,
                maxLines = 1
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = value,
                color = valueColor,
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun DashboardVaultMiniCard(
    vault: VaultSummary,
    modifier: Modifier = Modifier
) {
    val accent = vaultAccentColor(vault.code)
    val isNegative = vault.balance < 0
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = Color(0xFFF8FAFC),
        border = BorderStroke(1.dp, CardBorder),
        modifier = modifier
    ) {
        Row(modifier = Modifier.height(IntrinsicSize.Min)) {
            Box(
                modifier = Modifier
                    .width(6.dp)
                    .fillMaxHeight()
                    .background(accent)
            )
            Column(modifier = Modifier.padding(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    MonoDarkBadge(code = vault.code)
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = vault.name,
                    style = MaterialTheme.typography.bodySmall,
                    color = MutedText,
                    maxLines = 2
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = Formatters.money(vault.balance),
                    color = if (isNegative) DangerRed else DarkInk,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 15.sp,
                    maxLines = 1
                )
            }
        }
    }
}
