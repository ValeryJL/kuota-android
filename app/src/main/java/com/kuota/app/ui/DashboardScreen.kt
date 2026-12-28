package com.kuota.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import com.kuota.app.data.KuotaRepository
import com.kuota.app.domain.Calculations
import com.kuota.app.domain.CardRecord
import com.kuota.app.domain.ExpenseKind
import com.kuota.app.domain.KuotaState
import java.time.LocalDate

private data class CardTotals(
    val card: CardRecord,
    val total: Double,
    val paid: Double,
)

private data class NoCardItemSummary(
    val id: String,
    val description: String,
    val total: Double,
    val paid: Double,
    val paymentDateId: String?,
)

@Composable
fun DashboardScreen(
    year: Int,
    month: Int,
    state: KuotaState,
    onSetCarryOver: (Double?) -> Unit,
) {
    val fmt: (Double) -> String = {
        Calculations.formatCurrency(it, state.profile.currency, state.profile.currencyFormat)
    }

    val prevYm = LocalDate.of(year, month, 1).minusMonths(1)
    val monthKey = Calculations.getMonthKey(year, month)
    val lastPeriodIdx = when (state.profile.payPeriod.value) {
        "monthly" -> 1
        "weekly" -> 4
        else -> 2
    }
    val ownPrevMonthQ2 = KuotaRepository.computeMonthPeriodIncome(state, prevYm.year, prevYm.monthValue, lastPeriodIdx)
    val ownCurrentQ1 = if (state.profile.payPeriod.value == "monthly") {
        0.0
    } else {
        KuotaRepository.computeMonthPeriodIncome(state, year, month, 1)
    }
    val ownCurrentQ2 = if (state.profile.payPeriod.value == "monthly") {
        0.0
    } else {
        KuotaRepository.computeMonthPeriodIncome(state, year, month, 2)
    }
    val sideJobsSummary = Calculations.summarizeSideJobsForMonth(
        entries = state.sideJobEntries,
        targetMonthKey = monthKey,
        profileCurrency = state.profile.currency,
    )
    val prevMonthQ2 = ownPrevMonthQ2 + state.sharedPrevMonthQ2Income
    val currentQ1 = ownCurrentQ1 + state.sharedCurrentMonthQ1Income
    val currentQ2 = ownCurrentQ2 + state.sharedCurrentMonthQ2Income
    val wave1Extras = sideJobsSummary.profileCurrency.collectedWave1 + state.sharedExtrasWave1Income
    val wave2Extras = sideJobsSummary.profileCurrency.collectedWave2 + state.sharedExtrasWave2Income
    val extrasAndShared = wave1Extras + wave2Extras
    val pendingExtras = sideJobsSummary.profileCurrency.pending

    val monthCarryOver = state.profile.carryOverByMonth[monthKey]
    val effectivePrevRemainder = monthCarryOver ?: 0.0
    val availableWithoutQ2 = prevMonthQ2 + currentQ1 + effectivePrevRemainder + extrasAndShared

    val cardTotalsMap = mutableMapOf<String, Pair<Double, Double>>()
    val noCardItems = mutableListOf<NoCardItemSummary>()

    for (inst in state.installments) {
        if (inst.year != year || inst.month != month) continue
        val plan = state.plans.firstOrNull { it.id == inst.planId }
        if (plan?.kind == ExpenseKind.FIXED) continue
        val cardId = inst.paymentMethodId
        if (cardId == null) {
            noCardItems.add(
                NoCardItemSummary(
                    id = inst.id,
                    description = plan?.description ?: "Sin tarjeta",
                    total = inst.amount,
                    paid = if (inst.isPaid) inst.amount else 0.0,
                    paymentDateId = plan?.paymentDateId,
                ),
            )
        } else {
            val prev = cardTotalsMap[cardId] ?: (0.0 to 0.0)
            cardTotalsMap[cardId] = (prev.first + inst.amount) to (prev.second + if (inst.isPaid) inst.amount else 0.0)
        }
    }

    for (plan in state.plans) {
        if (!Calculations.isFixedPlanActiveInMonth(plan, year, month)) continue
        val amt = Calculations.resolveFixedAmountForMonth(
            plan,
            state.fixedValues.filter { it.planId == plan.id },
            state.indexRates,
            year,
            month,
        )
        val ov = state.fixedCardOverrides.firstOrNull {
            it.planId == plan.id && it.year == year && it.month == month
        }
        val effectiveCardId = ov?.paymentMethodId ?: plan.paymentMethodId
        val existingInst = state.installments.firstOrNull {
            it.planId == plan.id && it.year == year && it.month == month
        }
        val isPaid = existingInst?.isPaid == true
        if (effectiveCardId == null) {
            noCardItems.add(
                NoCardItemSummary(
                    id = plan.id,
                    description = plan.description,
                    total = amt,
                    paid = if (isPaid) amt else 0.0,
                    paymentDateId = plan.paymentDateId,
                ),
            )
        } else {
            val prev = cardTotalsMap[effectiveCardId] ?: (0.0 to 0.0)
            cardTotalsMap[effectiveCardId] = (prev.first + amt) to (prev.second + if (isPaid) amt else 0.0)
        }
    }

    val cardTotals = Calculations.sortCardRecordsByDueDate(state.cards, year, month).map { card ->
        val t = cardTotalsMap[card.id] ?: (0.0 to 0.0)
        CardTotals(card, t.first, t.second)
    }

    val totalToPay = cardTotals.sumOf { it.total } + noCardItems.sumOf { it.total }
    val totalPaid = cardTotals.sumOf { it.paid } + noCardItems.sumOf { it.paid }
    val pendingToPay = totalToPay - totalPaid
    val availableRemainder = availableWithoutQ2 - totalToPay

    val wave1PayDates = state.paymentDates.filter { it.dayOfMonth <= 15 }
    val wave2PayDates = state.paymentDates.filter { it.dayOfMonth > 15 }
    val wave2PayDateIds = wave2PayDates.map { it.id }.toSet()
    val wave1CardIds = wave1PayDates.flatMap { it.cardIds }.toSet()
    val wave2CardIds = wave2PayDates.flatMap { it.cardIds }.toSet()

    val wave1Cards = cardTotals.filter { it.card.id in wave1CardIds }
    val wave2Cards = cardTotals.filter { it.card.id in wave2CardIds && it.card.id !in wave1CardIds }
    val wave2NoCard = noCardItems.filter { it.paymentDateId != null && it.paymentDateId in wave2PayDateIds }
    val wave1NoCard = noCardItems.filterNot { it.paymentDateId != null && it.paymentDateId in wave2PayDateIds }

    val wave1Total = wave1Cards.sumOf { it.total } + wave1NoCard.sumOf { it.total }
    val wave1Pending = wave1Total - (wave1Cards.sumOf { it.paid } + wave1NoCard.sumOf { it.paid })
    val wave1Income = prevMonthQ2 + effectivePrevRemainder + wave1Extras
    val wave1PostBalance = wave1Income - wave1Total

    val wave2Total = wave2Cards.sumOf { it.total } + wave2NoCard.sumOf { it.total }
    val wave2Pending = wave2Total - (wave2Cards.sumOf { it.paid } + wave2NoCard.sumOf { it.paid })
    val wave2Available = wave1PostBalance + currentQ1 + wave2Extras
    val wave2EndBalance = wave2Available - wave2Total

    var editingCarryOver by remember(year, month) { mutableStateOf(false) }
    var carryInput by remember(year, month) { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Text(
                text = "Flujo real del mes (sin contar 2.ª quincena)",
                style = MaterialTheme.typography.bodySmall,
                color = KuotaColors.TextSecondary,
            )
        }

        // KPIs
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                val availableSubtitle = buildString {
                    append("Q2 ant: ${fmt(prevMonthQ2)}\nQ1 act: ${fmt(currentQ1)}")
                    if (extrasAndShared > 0.0) {
                        append("\nExtras: ${fmt(extrasAndShared)}")
                    }
                    if (pendingExtras > 0.0) {
                        append("\nPend. cobro: ${fmt(pendingExtras)}")
                    }
                    sideJobsSummary.foreignCurrencies.forEach { fx ->
                        val fxFmt: (Double) -> String = {
                            Calculations.formatCurrency(it, fx.currency, state.profile.currencyFormat)
                        }
                        append("\n${fx.currency}: ")
                        val parts = buildList {
                            if (fx.totals.collected > 0.0) add("Cob. ${fxFmt(fx.totals.collected)}")
                            if (fx.totals.pending > 0.0) add("Pend. ${fxFmt(fx.totals.pending)}")
                        }
                        append(parts.joinToString(" · "))
                    }
                }
                KpiCard(
                    modifier = Modifier.weight(1f),
                    title = "Disponible (sin Q2)",
                    value = fmt(availableWithoutQ2),
                    valueColor = KuotaColors.Emerald,
                    subtitle = availableSubtitle,
                )
                KpiCard(
                    modifier = Modifier.weight(1f),
                    title = "Total a pagar",
                    value = fmt(totalToPay),
                    valueColor = KuotaColors.TextPrimary,
                    subtitle = "Pagado: ${fmt(totalPaid)}\nPend.: ${fmt(pendingToPay)}",
                )
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Card(
                    modifier = Modifier.weight(1f),
                    colors = CardDefaults.cardColors(containerColor = KuotaColors.SurfaceCard),
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Resto fin de mes", style = MaterialTheme.typography.labelSmall, color = KuotaColors.TextSecondary)
                        Text(
                            text = fmt(availableRemainder),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (availableRemainder >= 0) KuotaColors.Emerald else KuotaColors.Rose,
                        )
                        HorizontalDivider(color = KuotaColors.BorderSubtle, modifier = Modifier.padding(vertical = 4.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("Resto mes pasado", style = MaterialTheme.typography.labelSmall, color = KuotaColors.TextMuted)
                            Row {
                                IconButton(
                                    onClick = {
                                        carryInput = effectivePrevRemainder.toString()
                                        editingCarryOver = !editingCarryOver
                                    },
                                    modifier = Modifier.size(22.dp),
                                ) {
                                    Icon(Icons.Default.Edit, contentDescription = "Editar resto", tint = KuotaColors.TextSecondary, modifier = Modifier.size(14.dp))
                                }
                                if (monthCarryOver != null) {
                                    IconButton(onClick = { onSetCarryOver(null) }, modifier = Modifier.size(22.dp)) {
                                        Icon(Icons.Default.Restore, contentDescription = "Reset", tint = KuotaColors.Amber, modifier = Modifier.size(14.dp))
                                    }
                                }
                            }
                        }
                        if (editingCarryOver) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                OutlinedTextField(
                                    value = carryInput,
                                    onValueChange = { carryInput = it },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f),
                                )
                                TextButton(onClick = {
                                    carryInput.replace(",", ".").toDoubleOrNull()?.takeIf { it.isFinite() }?.let { onSetCarryOver(it) }
                                    editingCarryOver = false
                                }) {
                                    Text("OK")
                                }
                            }
                        } else {
                            Text(fmt(effectivePrevRemainder), style = MaterialTheme.typography.bodySmall, color = KuotaColors.TextPrimary)
                        }
                    }
                }

                KpiCard(
                    modifier = Modifier.weight(1f),
                    title = "2.ª quincena (próx. 1.º)",
                    value = fmt(currentQ2),
                    valueColor = KuotaColors.Sky,
                    subtitle = "Reservado para el 1.º del próximo mes",
                )
            }
        }

        // Ola 1
        item {
            WaveCard(
                title = "Ola 1 · Pagos del 1.º",
                badge = "Con Q2 anterior",
                badgeColor = KuotaColors.Sky,
                available = fmt(wave1Income),
                toPay = fmt(wave1Total),
                pending = fmt(wave1Pending),
                balanceLabel = "Saldo post-1.º",
                balance = fmt(wave1PostBalance),
                balancePositive = wave1PostBalance >= 0,
                cards = wave1Cards,
                noCardItems = wave1NoCard,
                fmt = fmt,
            )
        }

        // Ola 2
        item {
            WaveCard(
                title = "Ola 2 · Pagos del 16",
                badge = "Con Q1 actual + saldo 1.º",
                badgeColor = KuotaColors.Emerald,
                available = fmt(wave2Available),
                toPay = fmt(wave2Total),
                pending = fmt(wave2Pending),
                balanceLabel = "Resto fin de mes",
                balance = fmt(wave2EndBalance),
                balancePositive = wave2EndBalance >= 0,
                cards = wave2Cards,
                noCardItems = wave2NoCard,
                fmt = fmt,
            )
        }

        // Vencimientos del mes
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = KuotaColors.SurfaceCard),
                shape = RoundedCornerShape(14.dp),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Vencimientos del mes",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = KuotaColors.TextPrimary,
                    )
                    if (cardTotals.isEmpty()) {
                        Text("Sin tarjetas registradas", style = MaterialTheme.typography.bodySmall, color = KuotaColors.TextMuted)
                    } else {
                        cardTotals.forEach { ct ->
                            val resolved = Calculations.resolveCardDatesForMonth(ct.card, year, month)
                            val done = ct.total > 0 && ct.paid >= ct.total
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(KuotaColors.BgPrimary)
                                    .border(1.dp, KuotaColors.BorderSubtle, RoundedCornerShape(10.dp))
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Icon(
                                        imageVector = if (done) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                                        contentDescription = null,
                                        tint = if (done) KuotaColors.Emerald else KuotaColors.TextMuted,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Column {
                                        Text(ct.card.name, color = KuotaColors.TextPrimary, fontWeight = FontWeight.Medium)
                                        Text(
                                            "Vence ${resolved.dueDate.dayOfMonth}/${resolved.dueDate.monthValue}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = KuotaColors.TextMuted,
                                        )
                                    }
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(fmt(ct.total), color = KuotaColors.TextPrimary, fontWeight = FontWeight.SemiBold)
                                    Text(
                                        if (done) "Pagado" else "Pend.: ${fmt(ct.total - ct.paid)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = KuotaColors.TextSecondary,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun KpiCard(
    modifier: Modifier,
    title: String,
    value: String,
    valueColor: Color,
    subtitle: String,
) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = KuotaColors.SurfaceCard),
        shape = RoundedCornerShape(14.dp),
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, style = MaterialTheme.typography.labelSmall, color = KuotaColors.TextSecondary)
            Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = valueColor)
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = KuotaColors.TextMuted)
        }
    }
}

@Composable
private fun WaveCard(
    title: String,
    badge: String,
    badgeColor: Color,
    available: String,
    toPay: String,
    pending: String,
    balanceLabel: String,
    balance: String,
    balancePositive: Boolean,
    cards: List<CardTotals>,
    noCardItems: List<NoCardItemSummary>,
    fmt: (Double) -> String,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = KuotaColors.SurfaceCard),
        shape = RoundedCornerShape(14.dp),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = KuotaColors.TextPrimary)
                Text(
                    badge,
                    style = MaterialTheme.typography.labelSmall,
                    color = badgeColor,
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(badgeColor.copy(alpha = 0.14f))
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(KuotaColors.BgPrimary)
                    .padding(10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column {
                    Text("Disponible", style = MaterialTheme.typography.labelSmall, color = KuotaColors.TextMuted)
                    Text(available, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, color = KuotaColors.Emerald)
                }
                Column {
                    Text("A pagar", style = MaterialTheme.typography.labelSmall, color = KuotaColors.TextMuted)
                    Text(toPay, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, color = KuotaColors.TextPrimary)
                    Text("Pend.: $pending", style = MaterialTheme.typography.labelSmall, color = KuotaColors.TextSecondary)
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(balanceLabel, style = MaterialTheme.typography.labelSmall, color = KuotaColors.TextMuted)
                    Text(
                        balance,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Bold,
                        color = if (balancePositive) KuotaColors.TextPrimary else KuotaColors.Rose,
                    )
                }
            }

            cards.forEach { ct ->
                val done = ct.total > 0 && ct.paid >= ct.total
                WaveItemRow(
                    dotColor = parseHexColor(ct.card.colorHex),
                    title = ct.card.name,
                    subtitle = null,
                    amount = fmt(ct.total),
                    status = if (done) "Pagado" else "Pend. ${fmt(ct.total - ct.paid)}",
                )
            }
            noCardItems.forEach { item ->
                val done = item.total > 0 && item.paid >= item.total
                WaveItemRow(
                    dotColor = KuotaColors.TextMuted,
                    title = item.description,
                    subtitle = "Sin tarjeta",
                    amount = fmt(item.total),
                    status = if (done) "Pagado" else "Pend. ${fmt(item.total - item.paid)}",
                )
            }
        }
    }
}

@Composable
private fun WaveItemRow(
    dotColor: Color,
    title: String,
    subtitle: String?,
    amount: String,
    status: String,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(KuotaColors.BgPrimary)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(modifier = Modifier.size(9.dp).clip(CircleShape).background(dotColor))
            Text(title, style = MaterialTheme.typography.bodySmall, color = KuotaColors.TextPrimary, fontWeight = FontWeight.Medium)
            if (subtitle != null) {
                Text(subtitle, style = MaterialTheme.typography.labelSmall, color = KuotaColors.TextMuted)
            }
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(amount, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, color = KuotaColors.TextPrimary)
            Text(status, style = MaterialTheme.typography.labelSmall, color = KuotaColors.TextSecondary)
        }
    }
}
