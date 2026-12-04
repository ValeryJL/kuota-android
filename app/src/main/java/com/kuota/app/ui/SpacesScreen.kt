package com.kuota.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import com.kuota.app.domain.KuotaState

@Composable
fun SpacesScreen(
    state: KuotaState,
    currentUserEmail: String?,
    onCreateSpace: (String) -> Unit,
    onInviteMember: (String, String) -> Unit,
    onRespondInvite: (String, Boolean) -> Unit,
) {
    var newSpaceName by remember { mutableStateOf("") }
    val inviteEmails = remember { mutableStateMapOf<String, String>() }

    val pendingForMe = state.spaceMembers.filter {
        it.status == "pending" && it.email.equals(currentUserEmail.orEmpty(), ignoreCase = true)
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Text("Espacios compartidos", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = KuotaColors.TextPrimary)
        }

        if (pendingForMe.isNotEmpty()) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = KuotaColors.SurfaceCard),
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Invitaciones pendientes", fontWeight = FontWeight.SemiBold, color = KuotaColors.Amber)
                        pendingForMe.forEach { inv ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(KuotaColors.BgPrimary)
                                    .padding(10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column {
                                    Text(inv.inviterName.ifBlank { inv.inviterEmail }, color = KuotaColors.TextPrimary, fontWeight = FontWeight.Medium)
                                    Text("Te invitó a un espacio", style = MaterialTheme.typography.labelSmall, color = KuotaColors.TextSecondary)
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    TextButton(onClick = { onRespondInvite(inv.id, true) }) { Text("Aceptar", color = KuotaColors.Emerald) }
                                    TextButton(onClick = { onRespondInvite(inv.id, false) }) { Text("Rechazar", color = KuotaColors.Rose) }
                                }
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
                Row(
                    modifier = Modifier.padding(14.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OutlinedTextField(
                        value = newSpaceName,
                        onValueChange = { newSpaceName = it },
                        label = { Text("Nuevo espacio (ej. Casa)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    Button(
                        onClick = {
                            if (newSpaceName.isNotBlank()) {
                                onCreateSpace(newSpaceName)
                                newSpaceName = ""
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(state.profile.accentId.hex)),
                    ) {
                        Text("Crear")
                    }
                }
            }
        }

        items(state.spaces, key = { it.id }) { space ->
            val members = state.spaceMembers.filter { it.spaceId == space.id }
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = KuotaColors.SurfaceCard),
                shape = RoundedCornerShape(14.dp),
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(space.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = KuotaColors.TextPrimary)
                    members.forEach { m ->
                        Text(
                            "${m.email} · ${if (m.status == "active") "Activo" else "Pendiente"}",
                            style = MaterialTheme.typography.bodySmall,
                            color = KuotaColors.TextSecondary,
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        val currentInviteEmail = inviteEmails[space.id].orEmpty()
                        OutlinedTextField(
                            value = currentInviteEmail,
                            onValueChange = { inviteEmails[space.id] = it },
                            label = { Text("Email a invitar") },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                        OutlinedButton(onClick = {
                            if (currentInviteEmail.isNotBlank()) {
                                onInviteMember(space.id, currentInviteEmail)
                                inviteEmails[space.id] = ""
                            }
                        }) {
                            Text("Invitar")
                        }
                    }
                }
            }
        }
    }
}
