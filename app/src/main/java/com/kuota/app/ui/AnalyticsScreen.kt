package com.kuota.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.kuota.app.domain.Calculations
import com.kuota.app.domain.ExpenseKind
import com.kuota.app.domain.KuotaState
import java.time.LocalDate

@Composable
fun AnalyticsScreen(
    year: Int,
    month: Int,
    state: KuotaState,
) {
    val fmt: (Double) -> String = {
        Calculations.formatCurrency(it, state.profile.currency, state.profile.currencyFormat)
    }

    var selectedSpaceId by remember { mutableStateOf<String?>(null) }
    val filteredPlans = if (selectedSpaceId == null) {
        state.plans
    } else {
        state.plans.filter { it.spaceId == selectedSpaceId }
    }
    val filteredPlanIds = filteredPlans.map { it.id }.toSet()

    // 1. Current month breakdown by card
    val sliceMap = linkedMapOf<String, Pair<String, Double>>()
    for (inst in state.installments) {
        if (inst.year != year || inst.month != month) continue
        if (inst.planId !in filteredPlanIds) continue
        val plan = filteredPlans.firstOrNull { it.id == inst.planId }
        if (plan?.kind == ExpenseKind.FIXED) continue
        val card = inst.paymentMethodId?.let { id -> state.cards.firstOrNull { it.id == id } }
        val key = card?.id ?: "no-card"
        val label = card?.name ?: "Sin tarjeta"
        val prev = sliceMap[key]?.second ?: 0.0
        sliceMap[key] = label to (prev + inst.amount)
    }
    for (plan in filteredPlans) {
        if (!Calculations.isFixedPlanActiveInMonth(plan, year, month)) continue
        val amt = Calculations.resolveFixedAmountForMonth(
            plan,
            state.fixedValues.filter { it.planId == plan.id },
            state.indexRates,
            year,
            month,
        )
        val card = plan.paymentMethodId?.let { id -> state.cards.firstOrNull { it.id == id } }
        val key = card?.id ?: "no-card"
        val label = card?.name ?: "Sin tarjeta"
        val prev = sliceMap[key]?.second ?: 0.0
        sliceMap[key] = label to (prev + amt)
    }

    val totalMonth = sliceMap.values.sumOf { it.second }.coerceAtLeast(1.0)

    // 2. Projection next 6 months
    val projection = (1..6).map { offset ->
        val d = LocalDate.of(year, month, 1).plusMonths(offset.toLong())
        val y = d.year
        val m = d.monthValue
        var instSum = 0.0
        for (p in filteredPlans) {
            if (p.kind != ExpenseKind.INSTALLMENTS) continue
            val startTotal = p.startYear * 12 + p.startMonth
            val targetTotal = y * 12 + m
            val instNum = p.startInstallment + (targetTotal - startTotal)
            if (instNum in p.startInstallment..p.totalInstallments) {
                instSum += p.installmentAmount
            }
        }
        var fixedSum = 0.0
        for (p in filteredPlans) {
            if (!Calculations.isFixedPlanActiveInMonth(p, y, m)) continue
            fixedSum += Calculations.resolveFixedAmountForMonth(
                p,
                state.fixedValues.filter { it.planId == p.id },
                state.indexRates,
                y,
                m,
            )
        }
        Triple("${Calculations.getMonthName(m).take(3)} ${y % 100}", instSum, fixedSum)
    }
    val maxProj = projection.maxOfOrNull { it.second + it.third }?.coerceAtLeast(1.0) ?: 1.0

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Text("Analítica", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = KuotaColors.TextPrimary)
        }

        if (state.spaces.isNotEmpty()) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FilterChip(
                        selected = selectedSpaceId == null,
                        onClick = { selectedSpaceId = null },
                        label = { Text("Todos") },
                    )
                    state.spaces.forEach { space ->
                        FilterChip(
                            selected = selectedSpaceId == space.id,
                            onClick = { selectedSpaceId = space.id },
                            label = { Text(space.name) },
                        )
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
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Distribución del mes", fontWeight = FontWeight.SemiBold, color = KuotaColors.TextPrimary)
                    sliceMap.entries.sortedByDescending { it.value.second }.forEach { (_, pair) ->
                        val (label, amt) = pair
                        val pct = (amt / totalMonth).toFloat().coerceIn(0f, 1f)
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(label, style = MaterialTheme.typography.bodySmall, color = KuotaColors.TextPrimary)
                                Text("${fmt(amt)} (${(pct * 100).toInt()}%)", style = MaterialTheme.typography.bodySmall, color = KuotaColors.TextSecondary)
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(7.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(KuotaColors.BgPrimary),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(pct)
                                        .fillMaxHeight()
                                        .background(Color(state.profile.accentId.hex)),
                                )
                            }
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
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Proyección próximos 6 meses", fontWeight = FontWeight.SemiBold, color = KuotaColors.TextPrimary)
                    projection.forEach { (label, instSum, fixedSum) ->
                        val tot = instSum + fixedSum
                        val pct = (tot / maxProj).toFloat().coerceIn(0f, 1f)
                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(label, style = MaterialTheme.typography.bodySmall, color = KuotaColors.TextPrimary, fontWeight = FontWeight.Medium)
                                Text(fmt(tot), style = MaterialTheme.typography.bodySmall, color = KuotaColors.TextPrimary, fontWeight = FontWeight.SemiBold)
                            }
                            Text(
                                "Cuotas: ${fmt(instSum)} · Fijos: ${fmt(fixedSum)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = KuotaColors.TextMuted,
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(KuotaColors.BgPrimary),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(pct)
                                        .fillMaxHeight()
                                        .background(KuotaColors.Emerald),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
