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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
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
import com.kuota.app.domain.ExpensePlanRecord
import com.kuota.app.domain.IndexType
import com.kuota.app.domain.KuotaState
import com.kuota.app.domain.MonotributoCategory
import com.kuota.app.domain.MonotributoHelper
import java.time.LocalDate

private data class PaymentRowUi(
    val installmentId: String,
    val plan: ExpensePlanRecord,
    val effectiveCardId: String?,
    val installmentNumber: Int,
    val amount: Double,
    val isPaid: Boolean,
)

private data class PaymentGroupUi(
    val key: String,
    val title: String,
    val dueLabel: String,
    val colorHex: String?,
    val cardId: String?,
    val items: List<PaymentRowUi>,
)

private fun installmentBadgeColor(current: Int, total: Int): Color {
    val ratio = if (total > 0) current.toDouble() / total else 0.0
    return when {
        ratio >= 1.0 -> KuotaColors.Emerald
        ratio >= 0.75 -> Color(0xFF2DD4BF)
        ratio >= 0.4 -> KuotaColors.Amber
        else -> KuotaColors.TextSecondary
    }
}

@Composable
fun PaymentsScreen(
    year: Int,
    month: Int,
    state: KuotaState,
    monotributoCategories: List<MonotributoCategory>,
    onLoadMonotributo: () -> Unit,
    onSyncIndices: () -> Unit,
    onToggleInstallmentPaid: (String) -> Unit,
    onToggleCardPaid: (String?, Boolean) -> Unit,
    onCreateExpense: (
        description: String,
        kind: ExpenseKind,
        paymentMethodId: String?,
        spaceId: String?,
        paymentDateId: String?,
        purchaseDate: String?,
        amount: Double,
        totalInstallments: Int,
        startInstallment: Int,
        indexType: IndexType,
        indexPeriodMonths: Int?,
    ) -> Unit,
    onUpdateExpense: (
        planId: String,
        installmentId: String,
        description: String,
        purchaseDate: String?,
        amount: Double,
        indexType: IndexType,
        indexPeriodMonths: Int?,
    ) -> Unit,
    onDeleteExpense: (String) -> Unit,
    onSetPlanPaymentDate: (String, String?) -> Unit,
) {
    val fmt: (Double) -> String = {
        Calculations.formatCurrency(it, state.profile.currency, state.profile.currencyFormat)
    }

    var spaceFilter by remember { mutableStateOf("all") } // all | personal | spaceId
    var kindFilter by remember { mutableStateOf<ExpenseKind?>(null) }
    val collapsedOverrides = remember { mutableStateMapOf<String, Boolean>() }

    var addingForCardId by remember { mutableStateOf<String?>(null) }
    var showAddDialog by remember { mutableStateOf(false) }
    var editingRow by remember { mutableStateOf<PaymentRowUi?>(null) }

    val rows = remember(state, year, month, spaceFilter, kindFilter) {
        val list = mutableListOf<PaymentRowUi>()
        for (inst in state.installments) {
            if (inst.year != year || inst.month != month) continue
            val plan = state.plans.firstOrNull { it.id == inst.planId } ?: continue
            if (plan.kind == ExpenseKind.FIXED) continue
            if (kindFilter != null && plan.kind != kindFilter) continue

            val card = inst.paymentMethodId?.let { id -> state.cards.firstOrNull { it.id == id } }
            val effectiveSpaceId = card?.spaceId ?: plan.spaceId
            if (spaceFilter == "personal" && effectiveSpaceId != null) continue
            if (spaceFilter != "all" && spaceFilter != "personal" && effectiveSpaceId != spaceFilter) continue

            list.add(
                PaymentRowUi(
                    installmentId = inst.id,
                    plan = plan,
                    effectiveCardId = inst.paymentMethodId,
                    installmentNumber = inst.installmentNumber,
                    amount = inst.amount,
                    isPaid = inst.isPaid,
                ),
            )
        }

        for (plan in state.plans) {
            if (!Calculations.isFixedPlanActiveInMonth(plan, year, month)) continue
            if (kindFilter != null && plan.kind != kindFilter) continue
            val ov = state.fixedCardOverrides.firstOrNull {
                it.planId == plan.id && it.year == year && it.month == month
            }
            val effectiveCardId = ov?.paymentMethodId ?: plan.paymentMethodId
            val card = effectiveCardId?.let { id -> state.cards.firstOrNull { it.id == id } }
            val effectiveSpaceId = card?.spaceId ?: plan.spaceId
            if (spaceFilter == "personal" && effectiveSpaceId != null) continue
            if (spaceFilter != "all" && spaceFilter != "personal" && effectiveSpaceId != spaceFilter) continue

            val existing = state.installments.firstOrNull {
                it.planId == plan.id && it.year == year && it.month == month
            }
            val resolvedAmt = Calculations.resolveFixedAmountForMonth(
                plan,
                state.fixedValues.filter { it.planId == plan.id },
                state.indexRates,
                year,
                month,
            )
            list.add(
                PaymentRowUi(
                    installmentId = existing?.id ?: "fixed:${plan.id}:$year-$month",
                    plan = plan,
                    effectiveCardId = effectiveCardId,
                    installmentNumber = 1,
                    amount = resolvedAmt,
                    isPaid = existing?.isPaid == true,
                ),
            )
        }
        list
    }

    val groups = remember(rows, state.cards, year, month, spaceFilter) {
        val out = mutableListOf<PaymentGroupUi>()
        val noCardItems = rows.filter { it.effectiveCardId == null }.sortedBy { it.isPaid }
        out.add(
            PaymentGroupUi(
                key = "no-card",
                title = "Sin tarjeta",
                dueLabel = "Mensual",
                colorHex = "#64748B",
                cardId = null,
                items = noCardItems,
            ),
        )

        val sortedCards = Calculations.sortCardRecordsByDueDate(state.cards, year, month)
        for (card in sortedCards) {
            if (spaceFilter == "personal" && card.spaceId != null) continue
            if (spaceFilter != "all" && spaceFilter != "personal" && card.spaceId != spaceFilter) continue
            val items = rows.filter { it.effectiveCardId == card.id }.sortedBy { it.isPaid }
            val resolved = Calculations.resolveCardDatesForMonth(card, year, month)
            out.add(
                PaymentGroupUi(
                    key = card.id,
                    title = card.name,
                    dueLabel = "Vence ${resolved.dueDate.dayOfMonth}/${resolved.dueDate.monthValue}",
                    colorHex = card.colorHex,
                    cardId = card.id,
                    items = items,
                ),
            )
        }
        out
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Pagos", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = KuotaColors.TextPrimary)
            OutlinedButton(onClick = onSyncIndices) {
                Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(15.dp))
                Text(" Índices", style = MaterialTheme.typography.labelMedium)
            }
        }

        // Space + Kind filters
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            FilterChip(selected = spaceFilter == "all", onClick = { spaceFilter = "all" }, label = { Text("Todos") })
            FilterChip(selected = spaceFilter == "personal", onClick = { spaceFilter = "personal" }, label = { Text("Personal") })
            state.spaces.forEach { sp ->
                FilterChip(selected = spaceFilter == sp.id, onClick = { spaceFilter = sp.id }, label = { Text(sp.name) })
            }
        }

        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            FilterChip(selected = kindFilter == null, onClick = { kindFilter = null }, label = { Text("Todos") })
            FilterChip(selected = kindFilter == ExpenseKind.SINGLE, onClick = { kindFilter = ExpenseKind.SINGLE }, label = { Text("Único") })
            FilterChip(selected = kindFilter == ExpenseKind.INSTALLMENTS, onClick = { kindFilter = ExpenseKind.INSTALLMENTS }, label = { Text("Cuotas") })
            FilterChip(selected = kindFilter == ExpenseKind.FIXED, onClick = { kindFilter = ExpenseKind.FIXED }, label = { Text("Fijo") })
        }

        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(groups, key = { it.key }) { group ->
                val groupTotal = group.items.sumOf { it.amount }
                val groupPaid = group.items.filter { it.isPaid }.sumOf { it.amount }
                val allPaid = group.items.isNotEmpty() && group.items.all { it.isPaid }
                val isCollapsed = collapsedOverrides[group.key] ?: (group.items.isEmpty() || allPaid)
                val accent = parseHexColor(group.colorHex)

                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, accent.copy(alpha = 0.25f), RoundedCornerShape(14.dp)),
                    colors = CardDefaults.cardColors(containerColor = KuotaColors.SurfaceCard),
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        // Header
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(accent.copy(alpha = 0.10f))
                                .clickable { collapsedOverrides[group.key] = !isCollapsed }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(
                                    imageVector = if (isCollapsed) Icons.AutoMirrored.Filled.KeyboardArrowRight else Icons.Default.KeyboardArrowDown,
                                    contentDescription = null,
                                    tint = KuotaColors.TextSecondary,
                                    modifier = Modifier.size(18.dp),
                                )
                                Box(modifier = Modifier.size(10.dp).clip(CircleShape).background(accent))
                                Column {
                                    Text(group.title, fontWeight = FontWeight.SemiBold, color = KuotaColors.TextPrimary)
                                    Text(
                                        "${group.dueLabel} · ${group.items.size} ítems",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = KuotaColors.TextSecondary,
                                    )
                                }
                            }

                            Column(horizontalAlignment = Alignment.End) {
                                Text(fmt(groupTotal), fontWeight = FontWeight.Bold, color = KuotaColors.TextPrimary)
                                Text(
                                    "Pend.: ${fmt(groupTotal - groupPaid)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (allPaid) KuotaColors.Emerald else KuotaColors.TextSecondary,
                                )
                            }
                        }

                        if (!isCollapsed) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                TextButton(onClick = {
                                    addingForCardId = group.cardId
                                    showAddDialog = true
                                }) {
                                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(15.dp))
                                    Text(" Agregar")
                                }
                                if (group.items.isNotEmpty()) {
                                    TextButton(onClick = { onToggleCardPaid(group.cardId, !allPaid) }) {
                                        Text(
                                            if (allPaid) "Desmarcar todo" else "Pagar todo",
                                            color = if (allPaid) KuotaColors.TextSecondary else KuotaColors.Emerald,
                                        )
                                    }
                                }
                            }

                            group.items.forEach { row ->
                                HorizontalDivider(color = KuotaColors.BorderSubtle)
                                PaymentItemRow(
                                    row = row,
                                    paymentDates = state.paymentDates,
                                    fmt = fmt,
                                    onTogglePaid = { onToggleInstallmentPaid(row.installmentId) },
                                    onEdit = { editingRow = row },
                                    onDelete = { onDeleteExpense(row.plan.id) },
                                    onSetPaymentDate = { pdId -> onSetPlanPaymentDate(row.plan.id, pdId) },
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        AddExpenseDialog(
            cardId = addingForCardId,
            spaces = state.spaces,
            paymentDates = state.paymentDates,
            monotributoCategories = monotributoCategories,
            onLoadMonotributo = onLoadMonotributo,
            fmt = fmt,
            onDismiss = { showAddDialog = false },
            onSave = { desc, kind, spaceId, pdId, date, amount, totalInst, startInst, idxType, idxPeriod ->
                onCreateExpense(desc, kind, addingForCardId, spaceId, pdId, date, amount, totalInst, startInst, idxType, idxPeriod)
                showAddDialog = false
            },
        )
    }

    editingRow?.let { target ->
        EditExpenseDialog(
            row = target,
            onDismiss = { editingRow = null },
            onSave = { desc, date, amount, idxType, idxPeriod ->
                onUpdateExpense(target.plan.id, target.installmentId, desc, date, amount, idxType, idxPeriod)
                editingRow = null
            },
        )
    }
}

@Composable
private fun PaymentItemRow(
    row: PaymentRowUi,
    paymentDates: List<com.kuota.app.domain.PaymentDateConfig>,
    fmt: (Double) -> String,
    onTogglePaid: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onSetPaymentDate: (String?) -> Unit,
) {
    var showPayDateMenu by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            IconButton(onClick = onTogglePaid, modifier = Modifier.size(28.dp)) {
                Icon(
                    imageVector = if (row.isPaid) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                    contentDescription = "Marcar pagado",
                    tint = if (row.isPaid) KuotaColors.Emerald else KuotaColors.TextMuted,
                    modifier = Modifier.size(20.dp),
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = row.plan.description,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    color = if (row.isPaid) KuotaColors.TextMuted else KuotaColors.TextPrimary,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (row.plan.kind == ExpenseKind.INSTALLMENTS) {
                        val badgeCol = installmentBadgeColor(row.installmentNumber, row.plan.totalInstallments)
                        Text(
                            "${row.installmentNumber}/${row.plan.totalInstallments}",
                            style = MaterialTheme.typography.labelSmall,
                            color = badgeCol,
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(badgeCol.copy(alpha = 0.15f))
                                .padding(horizontal = 6.dp, vertical = 1.dp),
                        )
                    } else {
                        val label = if (row.plan.kind == ExpenseKind.FIXED) {
                            if (row.plan.indexType != IndexType.NONE && row.plan.indexPeriodMonths != null) {
                                "Fijo · ${row.plan.indexType.value.uppercase()} c/${row.plan.indexPeriodMonths}m"
                            } else {
                                "Fijo"
                            }
                        } else {
                            "Único"
                        }
                        Text(label, style = MaterialTheme.typography.labelSmall, color = KuotaColors.TextSecondary)
                    }

                    if (row.effectiveCardId == null && paymentDates.isNotEmpty()) {
                        val pdLabel = paymentDates.firstOrNull { it.id == row.plan.paymentDateId }
                            ?.let { "Día ${it.dayOfMonth}" } ?: "Día 1 (def)"
                        Box {
                            Text(
                                text = pdLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = KuotaColors.Sky,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(KuotaColors.Sky.copy(alpha = 0.12f))
                                    .clickable { showPayDateMenu = true }
                                    .padding(horizontal = 5.dp, vertical = 1.dp),
                            )
                            DropdownMenu(expanded = showPayDateMenu, onDismissRequest = { showPayDateMenu = false }) {
                                DropdownMenuItem(
                                    text = { Text("1.º (default)") },
                                    onClick = {
                                        onSetPaymentDate(null)
                                        showPayDateMenu = false
                                    },
                                )
                                paymentDates.forEach { pd ->
                                    DropdownMenuItem(
                                        text = { Text("Día ${pd.dayOfMonth} · ${pd.label}") },
                                        onClick = {
                                            onSetPaymentDate(pd.id)
                                            showPayDateMenu = false
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                fmt(row.amount),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = if (row.isPaid) KuotaColors.TextMuted else KuotaColors.TextPrimary,
            )
            IconButton(onClick = onEdit, modifier = Modifier.size(28.dp)) {
                Icon(Icons.Default.Edit, contentDescription = "Editar", tint = KuotaColors.TextSecondary, modifier = Modifier.size(16.dp))
            }
            IconButton(onClick = onDelete, modifier = Modifier.size(28.dp)) {
                Icon(Icons.Default.Delete, contentDescription = "Eliminar", tint = KuotaColors.Rose, modifier = Modifier.size(16.dp))
            }
        }
    }
}

@Composable
private fun AddExpenseDialog(
    cardId: String?,
    spaces: List<com.kuota.app.domain.PaymentSpaceRecord>,
    paymentDates: List<com.kuota.app.domain.PaymentDateConfig>,
    monotributoCategories: List<MonotributoCategory>,
    onLoadMonotributo: () -> Unit,
    fmt: (Double) -> String,
    onDismiss: () -> Unit,
    onSave: (
        description: String,
        kind: ExpenseKind,
        spaceId: String?,
        paymentDateId: String?,
        purchaseDate: String?,
        amount: Double,
        totalInstallments: Int,
        startInstallment: Int,
        indexType: IndexType,
        indexPeriodMonths: Int?,
    ) -> Unit,
) {
    var mode by remember { mutableStateOf("single") } // single | installments | fixed | monotributo
    var desc by remember { mutableStateOf("") }
    var date by remember { mutableStateOf(LocalDate.now().toString()) }
    var amountStr by remember { mutableStateOf("") }
    var startInst by remember { mutableStateOf("1") }
    var totalInst by remember { mutableStateOf("3") }
    var indexType by remember { mutableStateOf(IndexType.NONE) }
    var indexPeriod by remember { mutableStateOf("4") }
    var spaceId by remember { mutableStateOf<String?>(null) }
    var paymentDateId by remember { mutableStateOf<String?>(null) }
    var selectedProv by remember { mutableStateOf("none") }
    var selectedCat by remember { mutableStateOf("A") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = KuotaColors.SurfaceCard,
        title = { Text("Agregar gasto", color = KuotaColors.TextPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(selected = mode == "single", onClick = { mode = "single" }, label = { Text("Único") })
                    FilterChip(selected = mode == "installments", onClick = { mode = "installments" }, label = { Text("Cuotas") })
                    FilterChip(selected = mode == "fixed", onClick = { mode = "fixed" }, label = { Text("Fijo") })
                    FilterChip(
                        selected = mode == "monotributo",
                        onClick = {
                            mode = "monotributo"
                            onLoadMonotributo()
                        },
                        label = { Text("Monotributo") },
                    )
                }

                if (mode == "monotributo") {
                    Text("Provincia IIBB:", style = MaterialTheme.typography.labelSmall, color = KuotaColors.TextSecondary)
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        MonotributoHelper.provinces.forEach { p ->
                            FilterChip(
                                selected = selectedProv == p.id,
                                onClick = { selectedProv = p.id },
                                label = { Text(p.label.substringBefore(" (")) },
                            )
                        }
                    }
                    Text("Categoría:", style = MaterialTheme.typography.labelSmall, color = KuotaColors.TextSecondary)
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        monotributoCategories.forEach { cat ->
                            val iibb = MonotributoHelper.getIibbForCategory(selectedProv, cat.categoria)
                            FilterChip(
                                selected = selectedCat == cat.categoria,
                                onClick = {
                                    selectedCat = cat.categoria
                                    desc = if (iibb > 0) "Monotributo Cat. ${cat.categoria} + IIBB" else "Monotributo Cat. ${cat.categoria}"
                                    amountStr = (cat.total + iibb).toString()
                                },
                                label = { Text("${cat.categoria} (${fmt(cat.total + iibb)})") },
                            )
                        }
                    }
                }

                OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("Descripción") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = amountStr, onValueChange = { amountStr = it }, label = { Text("Monto") }, singleLine = true, modifier = Modifier.fillMaxWidth())

                if (mode == "installments") {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = startInst, onValueChange = { startInst = it }, label = { Text("Cuota ini.") }, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = totalInst, onValueChange = { totalInst = it }, label = { Text("Total") }, modifier = Modifier.weight(1f))
                    }
                }
                if (mode == "fixed") {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        IndexType.entries.forEach { idx ->
                            FilterChip(selected = indexType == idx, onClick = { indexType = idx }, label = { Text(idx.value.uppercase()) })
                        }
                        if (indexType != IndexType.NONE) {
                            OutlinedTextField(value = indexPeriod, onValueChange = { indexPeriod = it }, label = { Text("Meses") }, modifier = Modifier.weight(1f))
                        }
                    }
                }

                if (cardId == null) {
                    if (spaces.isNotEmpty()) {
                        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            FilterChip(selected = spaceId == null, onClick = { spaceId = null }, label = { Text("Personal") })
                            spaces.forEach { sp ->
                                FilterChip(selected = spaceId == sp.id, onClick = { spaceId = sp.id }, label = { Text(sp.name) })
                            }
                        }
                    }
                    if (paymentDates.isNotEmpty()) {
                        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            FilterChip(selected = paymentDateId == null, onClick = { paymentDateId = null }, label = { Text("1.º (def)") })
                            paymentDates.forEach { pd ->
                                FilterChip(selected = paymentDateId == pd.id, onClick = { paymentDateId = pd.id }, label = { Text("Día ${pd.dayOfMonth}") })
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val amt = amountStr.replace(",", ".").toDoubleOrNull() ?: return@TextButton
                    if (desc.isBlank()) return@TextButton
                    val kind = when (mode) {
                        "installments" -> ExpenseKind.INSTALLMENTS
                        "fixed", "monotributo" -> ExpenseKind.FIXED
                        else -> ExpenseKind.SINGLE
                    }
                    onSave(
                        desc,
                        kind,
                        spaceId,
                        paymentDateId,
                        date.takeIf { it.isNotBlank() },
                        amt,
                        totalInst.toIntOrNull() ?: 2,
                        startInst.toIntOrNull() ?: 1,
                        if (kind == ExpenseKind.FIXED) indexType else IndexType.NONE,
                        if (kind == ExpenseKind.FIXED && indexType != IndexType.NONE) (indexPeriod.toIntOrNull() ?: 4) else null,
                    )
                },
            ) { Text("Guardar") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
    )
}

@Composable
private fun EditExpenseDialog(
    row: PaymentRowUi,
    onDismiss: () -> Unit,
    onSave: (String, String?, Double, IndexType, Int?) -> Unit,
) {
    var desc by remember { mutableStateOf(row.plan.description) }
    var date by remember { mutableStateOf(row.plan.purchaseDate.orEmpty()) }
    var amountStr by remember { mutableStateOf(row.amount.toString()) }
    var indexType by remember { mutableStateOf(row.plan.indexType) }
    var indexPeriod by remember { mutableStateOf((row.plan.indexPeriodMonths ?: 4).toString()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = KuotaColors.SurfaceCard,
        title = { Text("Editar gasto", color = KuotaColors.TextPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("Descripción") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = date, onValueChange = { date = it }, label = { Text("Fecha (YYYY-MM-DD)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = amountStr, onValueChange = { amountStr = it }, label = { Text("Monto") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                if (row.plan.kind == ExpenseKind.FIXED) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        IndexType.entries.forEach { idx ->
                            FilterChip(selected = indexType == idx, onClick = { indexType = idx }, label = { Text(idx.value.uppercase()) })
                        }
                        if (indexType != IndexType.NONE) {
                            OutlinedTextField(value = indexPeriod, onValueChange = { indexPeriod = it }, label = { Text("Meses") }, modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val amt = amountStr.replace(",", ".").toDoubleOrNull() ?: return@TextButton
                if (desc.isBlank()) return@TextButton
                onSave(desc, date.takeIf { it.isNotBlank() }, amt, indexType, indexPeriod.toIntOrNull())
            }) { Text("Guardar") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
    )
}
