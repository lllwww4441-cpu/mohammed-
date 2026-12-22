package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FactCheck
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.AppState
import com.example.ui.components.*
import com.example.ui.theme.*
import com.example.util.Formatters

@Composable
fun StocktakeScreen(
    state: AppState,
    onCommitStocktake: (Map<String, Int>) -> Boolean
) {
    val actualInputs = remember(state.inventoryItems) {
        mutableStateMapOf<String, String>().apply {
            state.inventoryItems.forEach { put(it.id, it.quantity.toString()) }
        }
    }

    val totalVarianceValue = state.inventoryItems.sumOf { item ->
        val actual = actualInputs[item.id]?.toIntOrNull() ?: item.quantity
        (actual - item.quantity) * item.costPrice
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
                Column(modifier = Modifier.weight(1f)) {
                    Text("جلسة جرد المخزون الفعلي", style = MaterialTheme.typography.titleMedium, color = DarkInk)
                    Text(
                        "عدّل الكمية الفعلية لكل صنف وسيتم تسوية المخزون (1200) بقيد محاسبي تلقائي.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MutedText
                    )
                }
                MonoDarkBadge(code = "1200")
            }

            Spacer(modifier = Modifier.height(10.dp))
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = when {
                    totalVarianceValue > 0 -> VaultGreenSoft
                    totalVarianceValue < 0 -> DangerRedSoft
                    else -> SlateBg
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("صافي أثر فروقات الجرد بالتكلفة:", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    Text(
                        text = Formatters.money(totalVarianceValue),
                        fontWeight = FontWeight.ExtraBold,
                        color = when {
                            totalVarianceValue > 0 -> VaultGreen
                            totalVarianceValue < 0 -> DangerRed
                            else -> DarkInk
                        }
                    )
                }
            }
        }

        state.inventoryItems.forEach { item ->
            val actual = actualInputs[item.id]?.toIntOrNull() ?: item.quantity
            val diff = actual - item.quantity

            AlAmirCard(padding = 12.dp) {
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
                            MonoDarkBadge(code = item.code)
                            Text(item.name, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            "الرصيد الدفتري: ${item.quantity} • التكلفة: ${Formatters.money(item.costPrice)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MutedText
                        )
                    }

                    StatusPill(
                        label = when {
                            diff > 0 -> "زيادة +$diff"
                            diff < 0 -> "عجز $diff"
                            else -> "مطابق (0)"
                        },
                        bgColor = when {
                            diff > 0 -> VaultGreenSoft
                            diff < 0 -> DangerRedSoft
                            else -> VaultBlueSoft
                        },
                        textColor = when {
                            diff > 0 -> Color(0xFF065F46)
                            diff < 0 -> DangerRed
                            else -> VaultBlue
                        }
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = actualInputs[item.id] ?: item.quantity.toString(),
                    onValueChange = { txt -> actualInputs[item.id] = txt.filter { it.isDigit() } },
                    label = { Text("الكمية الفعلية") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("stocktake_qty_${item.code}")
                )
            }
        }

        PillButton(
            text = "اعتماد جلسة الجرد",
            containerColor = ToolsIndigo,
            icon = Icons.Filled.FactCheck,
            onClick = {
                val counts = state.inventoryItems.associate { item ->
                    item.id to (actualInputs[item.id]?.toIntOrNull() ?: item.quantity)
                }
                onCommitStocktake(counts)
            },
            modifier = Modifier.fillMaxWidth(),
            testTag = "commit_stocktake_button"
        )
    }
}
