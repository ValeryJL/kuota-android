package com.kuota.app.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.kuota.app.domain.AccentId

object KuotaColors {
    val BgPrimary = Color(0xFF0F1218)
    val SurfaceCard = Color(0xFF171B24)
    val SurfaceElevated = Color(0xFF1D222E)
    val BorderSubtle = Color(0x1AFFFFFF)
    val TextPrimary = Color(0xFFF1F5F9)
    val TextSecondary = Color(0xFF94A3B8)
    val TextMuted = Color(0xFF64748B)
    val Emerald = Color(0xFF34D399)
    val Rose = Color(0xFFFB7185)
    val Sky = Color(0xFF38BDF8)
    val Amber = Color(0xFFFBBF24)
}

fun parseHexColor(hex: String?, fallback: Color = Color(0xFF2563EB)): Color {
    if (hex.isNullOrBlank()) return fallback
    return runCatching {
        val clean = hex.trim().removePrefix("#")
        val value = when (clean.length) {
            6 -> ("FF$clean").toLong(16)
            8 -> clean.toLong(16)
            else -> return fallback
        }
        Color(value)
    }.getOrDefault(fallback)
}

@Composable
fun KuotaTheme(accentId: AccentId, content: @Composable () -> Unit) {
    val accentColor = Color(accentId.hex)
    val scheme = darkColorScheme(
        primary = accentColor,
        onPrimary = Color.White,
        secondary = KuotaColors.Emerald,
        background = KuotaColors.BgPrimary,
        surface = KuotaColors.SurfaceCard,
        surfaceVariant = KuotaColors.SurfaceElevated,
        onBackground = KuotaColors.TextPrimary,
        onSurface = KuotaColors.TextPrimary,
        onSurfaceVariant = KuotaColors.TextSecondary,
        error = KuotaColors.Rose,
    )
    MaterialTheme(colorScheme = scheme, content = content)
}
