package com.kuota.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.material3.Checkbox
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kuota.app.data.KuotaRepository
import com.kuota.app.domain.Calculations
import com.kuota.app.domain.KuotaState
import com.kuota.app.domain.MonotributoCategory
import com.kuota.app.domain.MonotributoHelper
import java.time.YearMonth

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
    onUpsertWorkEntry: (Int, String, String) -> Unit,
    onRemoveWorkEntry: (Int) -> Unit,
    onToggleHoliday: (Int) -> Unit,
) {
    val fmt: (Double) -> String = {
        Calculations.formatCurrency(it, state.profile.currency, state.profile.currencyFormat)
    }
    val mk = Calculations.getMonthKey(year, month)
    val entries = state.workEntriesByMonth[mk].orEmpty()
    val entryByDay = remember(entries) { entries.associateBy { it.day } }
    val holidays = remember(state.holidaysByMonth, mk, month) {
        (state.holidaysByMonth[mk] ?: Calculations.getDefaultArgentinaHolidays(month)).toSet()
    }
    val settlements = state.salaryPeriodsByMonth[mk].orEmpty()
    val q1Amount = KuotaRepository.computeMonthPeriodIncome(state, year, month, 1)
    val q2Amount = KuotaRepository.computeMonthPeriodIncome(state, year, month, 2)
    val activeItems = state.incomeItems.filter { Calculations.isIncomeItemActiveInMonth(it, year, month) }

    var showAddItem by remember { mutableStateOf(false) }
    var editingDay by remember { mutableStateOf<Int?>(null) }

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

                    val ym = remember(year, month) { YearMonth.of(year, month) }
                    val daysInMonth = ym.lengthOfMonth()
                    val firstOffset = ym.atDay(1).dayOfWeek.value - 1 // Monday = 0
                    val totalCells = firstOffset + daysInMonth
                    val rows = (totalCells + 6) / 7
                    val weekdays = listOf("L", "M", "M", "J", "V", "S", "D")

                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        weekdays.forEach { w ->
                            Text(
                                w,
                                modifier = Modifier.weight(1f),
                                textAlign = TextAlign.Center,
                                style = MaterialTheme.typography.labelSmall,
                                color = KuotaColors.TextMuted,
                            )
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        for (r in 0 until rows) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                for (c in 0 until 7) {
                                    val cellIdx = r * 7 + c
                                    val day = cellIdx - firstOffset + 1
                                    if (day < 1 || day > daysInMonth) {
                                        Box(modifier = Modifier.weight(1f).height(46.dp))
                                    } else {
                                        val entry = entryByDay[day]
                                        val isHoliday = holidays.contains(day)
                                        val isQ1 = day <= 15
                                        val bg = when {
                                            entry != null && isQ1 -> KuotaColors.Emerald.copy(alpha = 0.18f)
                                            entry != null -> KuotaColors.Sky.copy(alpha = 0.18f)
                                            isHoliday -> KuotaColors.Amber.copy(alpha = 0.14f)
                                            else -> KuotaColors.BgPrimary
                                        }
                                        val borderColor = when {
                                            entry != null && isQ1 -> KuotaColors.Emerald.copy(alpha = 0.5f)
                                            entry != null -> KuotaColors.Sky.copy(alpha = 0.5f)
                                            isHoliday -> KuotaColors.Amber.copy(alpha = 0.5f)
                                            else -> Color.White.copy(alpha = 0.06f)
                                        }
                                        Column(
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(46.dp)
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(bg)
                                                .border(1.dp, borderColor, RoundedCornerShape(8.dp))
                                                .clickable { editingDay = day }
                                                .padding(2.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.Center,
                                        ) {
                                            Text(
                                                "$day",
                                                fontSize = 12.sp,
                                                fontWeight = if (entry != null) FontWeight.Bold else FontWeight.Normal,
                                                color = if (isHoliday && entry == null) KuotaColors.Amber else KuotaColors.TextPrimary,
                                            )
                                            if (entry != null) {
                                                val hLabel = if (entry.hours % 1.0 == 0.0) "${entry.hours.toInt()}h" else "${entry.hours}h"
                                                Text(
                                                    hLabel,
                                                    fontSize = 10.sp,
                                                    color = if (isQ1) KuotaColors.Emerald else KuotaColors.Sky,
                                                )
                                            } else if (isHoliday) {
                                                Text("Fer.", fontSize = 9.sp, color = KuotaColors.Amber)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    Text(
                        "Tocá cualquier día para cargar/editar horas o marcar feriado.",
                        style = MaterialTheme.typography.labelSmall,
                        color = KuotaColors.TextMuted,
                    )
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

    editingDay?.let { day ->
        val existing = entryByDay[day]
        var inTime by remember(day) { mutableStateOf(existing?.inTime ?: state.profile.defaultStartTime) }
        var outTime by remember(day) { mutableStateOf(existing?.outTime ?: state.profile.defaultEndTime) }
        val isHol = holidays.contains(day)
        val previewHours = Calculations.calculateHoursFromTimes(inTime, outTime)

        AlertDialog(
            onDismissRequest = { editingDay = null },
            containerColor = KuotaColors.SurfaceCard,
            title = { Text("Día $day/$month/$year", color = KuotaColors.TextPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = inTime,
                            onValueChange = { inTime = it },
                            label = { Text("Entrada") },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                        OutlinedTextField(
                            value = outTime,
                            onValueChange = { outTime = it },
                            label = { Text("Salida") },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Text(
                        if (previewHours > 0) "Horas calculadas: $previewHours hs" else "Formato esperado HH:MM (ej. 07:00)",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (previewHours > 0) KuotaColors.Emerald else KuotaColors.Rose,
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.clickable { onToggleHoliday(day) },
                    ) {
                        Checkbox(checked = isHol, onCheckedChange = { onToggleHoliday(day) })
                        Text("Marcar como feriado", color = KuotaColors.TextPrimary, style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (existing != null) {
                        TextButton(onClick = {
                            onRemoveWorkEntry(day)
                            editingDay = null
                        }) { Text("Quitar", color = KuotaColors.Rose) }
                    }
                    TextButton(onClick = {
                        if (previewHours > 0) {
                            onUpsertWorkEntry(day, inTime, outTime)
                            editingDay = null
                        }
                    }) { Text("Guardar") }
                }
            },
            dismissButton = { TextButton(onClick = { editingDay = null }) { Text("Cerrar") } },
        )
    }
}
