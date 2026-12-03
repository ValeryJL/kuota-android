package com.kuota.app.ui

import android.content.Intent
import android.net.Uri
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.kuota.app.BuildConfig
import com.kuota.app.data.UpdateCheckResult
import com.kuota.app.domain.AccentId
import com.kuota.app.domain.KuotaState
import com.kuota.app.domain.PayPeriodType

@Composable
fun SettingsScreen(
    state: KuotaState,
    userEmail: String?,
    updateResult: UpdateCheckResult?,
    updateChecking: Boolean,
    updateDownloading: Boolean,
    onSelectAccent: (AccentId) -> Unit,
    onSetPayPeriod: (PayPeriodType) -> Unit,
    onSetHourlyRate: (Double) -> Unit,
    onCheckUpdates: () -> Unit,
    onInstallUpdate: () -> Unit,
    onSignOut: () -> Unit,
) {
    val context = LocalContext.current
    var rateText by remember(state.profile.defaultHourlyRate) {
        mutableStateOf(state.profile.defaultHourlyRate.toString())
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Text("Ajustes", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = KuotaColors.TextPrimary)
            if (!userEmail.isNullOrBlank()) {
                Text(userEmail, style = MaterialTheme.typography.bodySmall, color = KuotaColors.TextSecondary)
            }
        }

        // Accent color
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = KuotaColors.SurfaceCard),
                shape = RoundedCornerShape(14.dp),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Color de acento", fontWeight = FontWeight.SemiBold, color = KuotaColors.TextPrimary)
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        AccentId.entries.forEach { acc ->
                            val selected = acc == state.profile.accentId
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .background(Color(acc.hex))
                                    .then(if (selected) Modifier.border(2.5.dp, Color.White, CircleShape) else Modifier)
                                    .clickable { onSelectAccent(acc) },
                            )
                        }
                    }
                }
            }
        }

        // Salary defaults
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = KuotaColors.SurfaceCard),
                shape = RoundedCornerShape(14.dp),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Sueldo y frecuencia", fontWeight = FontWeight.SemiBold, color = KuotaColors.TextPrimary)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = state.profile.payPeriod == PayPeriodType.BIWEEKLY,
                            onClick = { onSetPayPeriod(PayPeriodType.BIWEEKLY) },
                            label = { Text("Quincenal") },
                        )
                        FilterChip(
                            selected = state.profile.payPeriod == PayPeriodType.MONTHLY,
                            onClick = { onSetPayPeriod(PayPeriodType.MONTHLY) },
                            label = { Text("Mensual") },
                        )
                        FilterChip(
                            selected = state.profile.payPeriod == PayPeriodType.WEEKLY,
                            onClick = { onSetPayPeriod(PayPeriodType.WEEKLY) },
                            label = { Text("Semanal") },
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = rateText,
                            onValueChange = { rateText = it },
                            label = { Text("Valor hora") },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                        Button(
                            onClick = { rateText.replace(",", ".").toDoubleOrNull()?.let(onSetHourlyRate) },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(state.profile.accentId.hex)),
                        ) {
                            Text("Guardar")
                        }
                    }
                }
            }
        }

        // GitHub Releases Auto-Updater (NO GitHub API!)
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = KuotaColors.SurfaceCard),
                shape = RoundedCornerShape(14.dp),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Actualizaciones (GitHub Releases)", fontWeight = FontWeight.SemiBold, color = KuotaColors.TextPrimary)
                    Text(
                        "Versión instalada: v${BuildConfig.VERSION_NAME} · Canal sin API",
                        style = MaterialTheme.typography.bodySmall,
                        color = KuotaColors.TextSecondary,
                    )

                    if (updateResult != null) {
                        if (updateResult.error != null) {
                            Text(updateResult.error, style = MaterialTheme.typography.bodySmall, color = KuotaColors.Amber)
                        } else if (updateResult.hasUpdate) {
                            Text(
                                "¡Nueva versión disponible: v${updateResult.latestVersion}!",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = KuotaColors.Emerald,
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = onInstallUpdate,
                                    enabled = !updateDownloading,
                                    colors = ButtonDefaults.buttonColors(containerColor = KuotaColors.Emerald),
                                ) {
                                    if (updateDownloading) {
                                        CircularProgressIndicator(modifier = Modifier.size(16.dp), color = Color.White)
                                    } else {
                                        Text("Descargar e instalar APK")
                                    }
                                }
                                OutlinedButton(onClick = {
                                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(updateResult.releasePageUrl))
                                    context.startActivity(intent)
                                }) {
                                    Text("Ver en GitHub")
                                }
                            }
                        } else {
                            Text(
                                "Tenés la última versión (v${updateResult.latestVersion ?: BuildConfig.VERSION_NAME}).",
                                style = MaterialTheme.typography.bodySmall,
                                color = KuotaColors.Emerald,
                            )
                        }
                    }

                    OutlinedButton(onClick = onCheckUpdates, enabled = !updateChecking) {
                        if (updateChecking) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp))
                        } else {
                            Text("Buscar actualizaciones")
                        }
                    }
                }
            }
        }

        item {
            OutlinedButton(
                onClick = onSignOut,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Cerrar sesión", color = KuotaColors.Rose)
            }
        }
    }
}
