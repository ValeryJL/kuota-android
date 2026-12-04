package com.kuota.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import com.kuota.app.domain.Calculations
import com.kuota.app.domain.CardRecord
import com.kuota.app.domain.ClosingRuleType
import com.kuota.app.domain.KuotaState

private val CARD_COLORS = listOf(
    "#2563EB", "#0EA5E9", "#10B981", "#F59E0B", "#EC4899", "#8B5CF6", "#EF4444", "#64748B",
)

private val ORDINAL_OPTIONS = listOf(
    1 to "1er",
    2 to "2do",
    3 to "3er",
    4 to "4to",
    -2 to "Penúltimo",
    -1 to "Último",
)

private val WEEKDAY_OPTIONS = listOf(
    1 to "Lunes",
    2 to "Martes",
    3 to "Miércoles",
    4 to "Jueves",
    5 to "Viernes",
    6 to "Sábado",
    0 to "Domingo",
)

@Composable
fun CardsScreen(
    year: Int,
    month: Int,
    state: KuotaState,
    currentUserId: String?,
    onSaveCard: (CardRecord, Boolean) -> Unit,
    onDeleteCard: (String) -> Unit,
) {
    val sorted = Calculations.sortCardRecordsByDueDate(state.cards, year, month)
    var editingCard by remember { mutableStateOf<CardRecord?>(null) }
    var creatingNew by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Tarjetas", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = KuotaColors.TextPrimary)
            Button(
                onClick = { creatingNew = true },
                colors = ButtonDefaults.buttonColors(containerColor = Color(state.profile.accentId.hex)),
            ) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Text(" Nueva")
            }
        }

        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(sorted, key = { it.id }) { card ->
                val resolved = Calculations.resolveCardDatesForMonth(card, year, month)
                val isOwner = card.userId == null || card.userId == currentUserId
                val spaceName = state.spaces.firstOrNull { it.id == card.spaceId }?.name
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = KuotaColors.SurfaceCard),
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Box(
                                modifier = Modifier
                                    .size(14.dp)
                                    .clip(CircleShape)
                                    .background(parseHexColor(card.colorHex)),
                            )
                            Column {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Text(card.name, fontWeight = FontWeight.SemiBold, color = KuotaColors.TextPrimary)
                                    if (spaceName != null) {
                                        Text(
                                            spaceName,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = KuotaColors.Sky,
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(50))
                                                .background(KuotaColors.Sky.copy(alpha = 0.14f))
                                                .padding(horizontal = 6.dp, vertical = 2.dp),
                                        )
                                    }
                                }
                                val closingLabel = resolved.closingDate?.let { "${it.dayOfMonth}/${it.monthValue}" } ?: "—"
                                Text(
                                    "Cierre: $closingLabel · Vence: ${resolved.dueDate.dayOfMonth}/${resolved.dueDate.monthValue}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = KuotaColors.TextSecondary,
                                )
                            }
                        }

                        if (isOwner) {
                            Row {
                                IconButton(onClick = { editingCard = card }) {
                                    Icon(Icons.Default.Edit, contentDescription = "Editar", tint = KuotaColors.TextSecondary)
                                }
                                IconButton(onClick = { onDeleteCard(card.id) }) {
                                    Icon(Icons.Default.Delete, contentDescription = "Eliminar", tint = KuotaColors.Rose)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (creatingNew || editingCard != null) {
        CardEditorDialog(
            initial = editingCard,
            spaces = state.spaces,
            onDismiss = {
                creatingNew = false
                editingCard = null
            },
            onConfirm = { card ->
                onSaveCard(card, editingCard == null)
                creatingNew = false
                editingCard = null
            },
        )
    }
}

@Composable
private fun CardEditorDialog(
    initial: CardRecord?,
    spaces: List<com.kuota.app.domain.PaymentSpaceRecord>,
    onDismiss: () -> Unit,
    onConfirm: (CardRecord) -> Unit,
) {
    var name by remember { mutableStateOf(initial?.name.orEmpty()) }
    var ruleType by remember { mutableStateOf(initial?.closingRuleType ?: ClosingRuleType.FIXED_DAY) }
    var dueDay by remember { mutableStateOf((initial?.dueDay ?: 10).toString()) }
    var closingDay by remember { mutableStateOf(initial?.closingDay?.toString().orEmpty()) }
    var ordinal by remember { mutableIntStateOf(initial?.closingOrdinal ?: 3) }
    var weekday by remember { mutableIntStateOf(initial?.closingWeekday ?: 4) }
    var offsetDays by remember { mutableStateOf((initial?.dueOffsetDays ?: 13).toString()) }
    var colorHex by remember { mutableStateOf(initial?.colorHex ?: CARD_COLORS.first()) }
    var spaceId by remember { mutableStateOf(initial?.spaceId) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = KuotaColors.SurfaceCard,
        title = { Text(if (initial == null) "Nueva tarjeta" else "Editar tarjeta", color = KuotaColors.TextPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nombre (ej. bna visa)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = ruleType == ClosingRuleType.FIXED_DAY,
                        onClick = { ruleType = ClosingRuleType.FIXED_DAY },
                        label = { Text("Día fijo") },
                    )
                    FilterChip(
                        selected = ruleType == ClosingRuleType.NTH_WEEKDAY,
                        onClick = { ruleType = ClosingRuleType.NTH_WEEKDAY },
                        label = { Text("Día semana (BNA)") },
                    )
                }
                if (ruleType == ClosingRuleType.FIXED_DAY) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = dueDay,
                            onValueChange = { dueDay = it },
                            label = { Text("Día venc.") },
                            modifier = Modifier.weight(1f),
                        )
                        OutlinedTextField(
                            value = closingDay,
                            onValueChange = { closingDay = it },
                            label = { Text("Cierre (opc.)") },
                            modifier = Modifier.weight(1f),
                        )
                    }
                } else {
                    Text("Ordinal de cierre:", style = MaterialTheme.typography.labelSmall, color = KuotaColors.TextSecondary)
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        ORDINAL_OPTIONS.take(3).forEach { (ord, lbl) ->
                            FilterChip(selected = ordinal == ord, onClick = { ordinal = ord }, label = { Text(lbl) })
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        ORDINAL_OPTIONS.drop(3).forEach { (ord, lbl) ->
                            FilterChip(selected = ordinal == ord, onClick = { ordinal = ord }, label = { Text(lbl) })
                        }
                    }
                    Text("Día de la semana:", style = MaterialTheme.typography.labelSmall, color = KuotaColors.TextSecondary)
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        WEEKDAY_OPTIONS.take(4).forEach { (wd, lbl) ->
                            FilterChip(selected = weekday == wd, onClick = { weekday = wd }, label = { Text(lbl.take(3)) })
                        }
                    }
                    OutlinedTextField(
                        value = offsetDays,
                        onValueChange = { offsetDays = it },
                        label = { Text("Días hasta vencimiento (ej. 13)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                if (spaces.isNotEmpty()) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(selected = spaceId == null, onClick = { spaceId = null }, label = { Text("Personal") })
                        spaces.forEach { sp ->
                            FilterChip(selected = spaceId == sp.id, onClick = { spaceId = sp.id }, label = { Text(sp.name) })
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CARD_COLORS.forEach { hex ->
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .clip(CircleShape)
                                .background(parseHexColor(hex))
                                .then(if (colorHex == hex) Modifier.border(2.dp, Color.White, CircleShape) else Modifier)
                                .clickable { colorHex = hex },
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (name.isBlank()) return@TextButton
                    onConfirm(
                        CardRecord(
                            id = initial?.id.orEmpty(),
                            userId = initial?.userId,
                            name = name.trim(),
                            dueDay = dueDay.toIntOrNull()?.coerceIn(1, 31) ?: 10,
                            closingDay = closingDay.toIntOrNull()?.coerceIn(1, 31),
                            closingRuleType = ruleType,
                            closingOrdinal = if (ruleType == ClosingRuleType.NTH_WEEKDAY) ordinal else null,
                            closingWeekday = if (ruleType == ClosingRuleType.NTH_WEEKDAY) weekday else null,
                            dueOffsetDays = if (ruleType == ClosingRuleType.NTH_WEEKDAY) (offsetDays.toIntOrNull() ?: 13) else null,
                            colorHex = colorHex,
                            network = initial?.network ?: "other",
                            spaceId = spaceId,
                        ),
                    )
                },
            ) {
                Text("Guardar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        },
    )
}
