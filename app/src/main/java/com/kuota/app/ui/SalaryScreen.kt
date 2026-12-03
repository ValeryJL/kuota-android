package com.kuota.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.kuota.app.data.KuotaRepository
import com.kuota.app.domain.Calculations
import com.kuota.app.domain.KuotaState
import com.kuota.app.domain.MonotributoCategory
import com.kuota.app.domain.MonotributoHelper

@Composable
fun SalaryScreen(
    year: Int,
    month: Int,
    state: KuotaState,
    monotributoCategories: List<MonotributoCategory>,
    onLoadMonotributo: () -> Unit,
    onToggleSalaryEnabled: (Boolean) -> Unit,
    onGenerateWorkingDays: () -> Unit,
    onInvoicePeriod: (Int, Double) -> Unit,
    onAddIncomeItem: (String, String, Double, Int) -> Unit,
    onDeleteIncomeItem: (String) -> Unit,
) {
    val fmt: (Double) -> String = {
        Calculations.formatCurrency(it, state.profile.currency, state.profile.currencyFormat)
    }
    val mk = Calculations.getMonthKey(year, month)
    val entries = state.workEntriesByMonth[mk].orEmpty()
    val settlements = state.salaryPeriodsByMonth[mk].orEmpty()
    val q1Amount = KuotaRepository.computeMonthPeriodIncome(state, year, month, 1)
    val q2Amount = KuotaRepository.computeMonthPeriodIncome(state, year, month, 2)
    val activeItems = state.incomeItems.filter { Calculations.isIncomeItemActiveInMonth(it, year, month) }

    var showAddItem by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text("Horas y Sueldo", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = KuotaColors.TextPrimary)
                    Text(
                        "Valor hora: ${fmt(state.profile.defaultHourlyRate)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = KuotaColors.TextSecondary,
                    )
                }
                Switch(
                    checked = state.profile.salaryEnabled,
                    onCheckedChange = onToggleSalaryEnabled,
                )
            }
        }

        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                val q1Invoiced = settlements.firstOrNull { it.periodIndex == 1 }?.invoiced == true
                val q2Invoiced = settlements.firstOrNull { it.periodIndex == 2 }?.invoiced == true

                Card(
                    modifier = Modifier.weight(1f),
                    colors = CardDefaults.cardColors(containerColor = KuotaColors.SurfaceCard),
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("1.ª Quincena", style = MaterialTheme.typography.labelSmall, color = KuotaColors.TextSecondary)
                        Text(fmt(q1Amount), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = KuotaColors.Emerald)
                        Button(
                            onClick = { onInvoicePeriod(1, q1Amount) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (q1Invoiced) KuotaColors.SurfaceElevated else Color(state.profile.accentId.hex),
                            ),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(if (q1Invoiced) "Facturada" else "Facturar Q1", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }

                Card(
                    modifier = Modifier.weight(1f),
                    colors = CardDefaults.cardColors(containerColor = KuotaColors.SurfaceCard),
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("2.ª Quincena", style = MaterialTheme.typography.labelSmall, color = KuotaColors.TextSecondary)
                        Text(fmt(q2Amount), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = KuotaColors.Sky)
                        Button(
                            onClick = { onInvoicePeriod(2, q2Amount) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (q2Invoiced) KuotaColors.SurfaceElevated else Color(state.profile.accentId.hex),
                            ),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(if (q2Invoiced) "Facturada" else "Facturar Q2", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = KuotaColors.SurfaceCard),
                shape = RoundedCornerShape(14.dp),
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column {
                            Text("Días cargados", fontWeight = FontWeight.SemiBold, color = KuotaColors.TextPrimary)
                            Text(
                                "${entries.size} días · ${entries.sumOf { it.hours }} hs",
                                style = MaterialTheme.typography.labelSmall,
                                color = KuotaColors.TextSecondary,
                            )
                        }
                        OutlinedButton(onClick = onGenerateWorkingDays) {
                            Text("Generar días hábiles")
                        }
                    }
                }
            }
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = KuotaColors.SurfaceCard),
                shape = RoundedCornerShape(14.dp),
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Adicionales (Monotributo, etc.)", fontWeight = FontWeight.SemiBold, color = KuotaColors.TextPrimary)
                        IconButton(onClick = {
                            onLoadMonotributo()
                            showAddItem = true
                        }) {
                            Icon(Icons.Default.Add, contentDescription = "Agregar adicional", tint = KuotaColors.TextPrimary)
                        }
                    }

                    if (activeItems.isEmpty()) {
                        Text("Sin adicionales activos este mes.", style = MaterialTheme.typography.bodySmall, color = KuotaColors.TextMuted)
                    } else {
                        activeItems.forEach { item ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(KuotaColors.BgPrimary)
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column {
                                    Text(item.name, color = KuotaColors.TextPrimary, fontWeight = FontWeight.Medium)
                                    Text(
                                        "Quincena ${item.quincena} · ${if (item.mode == "percent") "${item.value}%" else fmt(item.value)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = KuotaColors.TextSecondary,
                                    )
                                }
                                IconButton(onClick = { onDeleteIncomeItem(item.id) }, modifier = Modifier.size(28.dp)) {
                                    Icon(Icons.Default.Delete, contentDescription = "Eliminar", tint = KuotaColors.Rose, modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddItem) {
        var isMono by remember { mutableStateOf(true) }
        var name by remember { mutableStateOf("") }
        var valueStr by remember { mutableStateOf("") }
        var quincena by remember { mutableIntStateOf(1) }
        var selectedProv by remember { mutableStateOf("none") }

        AlertDialog(
            onDismissRequest = { showAddItem = false },
            containerColor = KuotaColors.SurfaceCard,
            title = { Text("Agregar adicional", color = KuotaColors.TextPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = isMono, onClick = { isMono = true }, label = { Text("Monotributo") })
                        FilterChip(selected = !isMono, onClick = { isMono = false }, label = { Text("Manual") })
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = quincena == 1, onClick = { quincena = 1 }, label = { Text("Q1") })
                        FilterChip(selected = quincena == 2, onClick = { quincena = 2 }, label = { Text("Q2") })
                    }
                    if (isMono) {
                        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            MonotributoHelper.provinces.forEach { p ->
                                FilterChip(
                                    selected = selectedProv == p.id,
                                    onClick = { selectedProv = p.id },
                                    label = { Text(p.label.substringBefore(" (")) },
                                )
                            }
                        }
                        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            monotributoCategories.forEach { cat ->
                                val iibb = MonotributoHelper.getIibbForCategory(selectedProv, cat.categoria)
                                FilterChip(
                                    selected = name.contains("Cat. ${cat.categoria}"),
                                    onClick = {
                                        name = if (iibb > 0) "Monotributo Cat. ${cat.categoria} + IIBB" else "Monotributo Cat. ${cat.categoria}"
                                        valueStr = (cat.total + iibb).toString()
                                    },
                                    label = { Text("${cat.categoria} (${fmt(cat.total + iibb)})") },
                                )
                            }
                        }
                    }
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Concepto") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = valueStr, onValueChange = { valueStr = it }, label = { Text("Monto") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val v = valueStr.replace(",", ".").toDoubleOrNull() ?: return@TextButton
                    if (name.isBlank()) return@TextButton
                    onAddIncomeItem(name, "fixed", v, quincena)
                    showAddItem = false
                }) { Text("Guardar") }
            },
            dismissButton = { TextButton(onClick = { showAddItem = false }) { Text("Cancelar") } },
        )
    }
}
