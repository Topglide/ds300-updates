package com.example.cncreport

import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

enum class AppThemePreset(
    val id: String,
    val title: String,
    val subtitle: String,
    val isLight: Boolean,
    val topBarBg: Color,
    val cardSurface: Color,
    val mintAccent: Color,
    val peachAccent: Color,
    val mintTintBg: Color,
    val peachTintBg: Color,
    val mintBorder: Color,
    val peachBorder: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val dividerColor: Color,
    val orbCoreGradient: List<Color>,
    val backgroundGradient: Brush
) {
    MINT_DARK(
        id = "mint_dark",
        title = "Тёмная",
        subtitle = "Базовая тёмная тема цеха",
        isLight = false,
        topBarBg = Color(0xFF0A1413),
        cardSurface = Color(0xFF10201E),
        mintAccent = Color(0xFF3CE5A7),
        peachAccent = Color(0xFFF5B461),
        mintTintBg = Color(0xFF15342B),
        peachTintBg = Color(0xFF332616),
        mintBorder = Color(0xFF28594A),
        peachBorder = Color(0xFF694B27),
        textPrimary = Color(0xFFEAF6F2),
        textSecondary = Color(0xFF8FAEA4),
        dividerColor = Color(0xFF233A36),
        orbCoreGradient = listOf(Color(0xFF1F3B36), Color(0xFF10201E), Color(0xFF0A1214)),
        backgroundGradient = Brush.verticalGradient(
            listOf(Color(0xFF070E0D), Color(0xFF0D1B19), Color(0xFF070E0D))
        )
    ),
    LIGHT_BASE(
        id = "light_base",
        title = "Светлая",
        subtitle = "Светлая тема для дневного света",
        isLight = true,
        topBarBg = Color(0xFFFFFFFF),
        cardSurface = Color(0xFFFFFFFF),
        mintAccent = Color(0xFF079B73),
        peachAccent = Color(0xFFD97732),
        mintTintBg = Color(0xFFE6F5F0),
        peachTintBg = Color(0xFFFDF0E6),
        mintBorder = Color(0xFF9CD9C5),
        peachBorder = Color(0xFFF3C39C),
        textPrimary = Color(0xFF202B3C),
        textSecondary = Color(0xFF788397),
        dividerColor = Color(0xFFDCE2E8),
        orbCoreGradient = listOf(Color(0xFFFFFFFF), Color(0xFFF1F4F7), Color(0xFFDCE2E8)),
        backgroundGradient = Brush.verticalGradient(
            listOf(Color(0xFFF1F4F7), Color(0xFFF1F4F7), Color(0xFFF1F4F7))
        )
    );

    val opposite: AppThemePreset
        get() = if (isLight) MINT_DARK else LIGHT_BASE

    fun toColorScheme(): ColorScheme {
        return if (isLight) {
            lightColorScheme(
                primary = mintAccent,
                secondary = peachAccent,
                background = Color(0xFFF1F4F7),
                surface = cardSurface,
                error = Color(0xFFDC2626)
            )
        } else {
            darkColorScheme(
                primary = mintAccent,
                secondary = peachAccent,
                background = topBarBg,
                surface = cardSurface,
                error = CncColors.ErrorRed
            )
        }
    }

    companion object {
        private const val PREFS_NAME = "cncreport_prefs"
        private const val KEY_THEME_ID = "selected_theme_id"

        fun fromId(id: String?): AppThemePreset {
            return when (id) {
                LIGHT_BASE.id, "daylight", "tz_light" -> LIGHT_BASE
                else -> MINT_DARK
            }
        }

        fun load(context: Context): AppThemePreset {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            return fromId(prefs.getString(KEY_THEME_ID, MINT_DARK.id))
        }

        fun save(context: Context, preset: AppThemePreset) {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_THEME_ID, preset.id)
                .apply()
        }
    }
}

@Composable
fun ThemeModeSwitchRow(
    currentTheme: AppThemePreset,
    onToggleTheme: (AppThemePreset) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clickable { onToggleTheme(currentTheme.opposite) },
        shape = RoundedCornerShape(14.dp),
        color = currentTheme.cardSurface,
        border = BorderStroke(1.dp, currentTheme.dividerColor)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(18.dp)
                        .clip(CircleShape)
                        .background(currentTheme.mintAccent)
                )
                Column {
                    Text(
                        text = if (currentTheme.isLight) "Светлая тема" else "Тёмная тема",
                        color = currentTheme.textPrimary,
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Text(
                        text = "Переключить на ${currentTheme.opposite.title.lowercase()}",
                        color = currentTheme.textSecondary,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
            Switch(
                checked = currentTheme.isLight,
                onCheckedChange = { checked ->
                    onToggleTheme(if (checked) AppThemePreset.LIGHT_BASE else AppThemePreset.MINT_DARK)
                },
                colors = SwitchDefaults.colors(
                    checkedThumbColor = Color.White,
                    checkedTrackColor = currentTheme.mintAccent,
                    uncheckedThumbColor = currentTheme.textPrimary,
                    uncheckedTrackColor = currentTheme.dividerColor
                )
            )
        }
    }
}

@Composable
fun ThemePickerDialog(
    currentTheme: AppThemePreset,
    onDismiss: () -> Unit,
    onSelectTheme: (AppThemePreset) -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = currentTheme.cardSurface,
        title = {
            Text(
                text = "Оформление",
                color = currentTheme.textPrimary,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ThemeModeSwitchRow(
                    currentTheme = currentTheme,
                    onToggleTheme = onSelectTheme
                )
                AppThemePreset.entries.forEach { preset ->
                    val selected = preset == currentTheme
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelectTheme(preset) },
                        shape = RoundedCornerShape(14.dp),
                        color = if (selected) preset.mintTintBg else currentTheme.topBarBg.copy(alpha = 0.7f),
                        border = BorderStroke(
                            width = if (selected) 1.5.dp else 1.dp,
                            color = if (selected) preset.mintAccent else currentTheme.dividerColor
                        )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (selected) "${preset.title} ✓" else preset.title,
                                    color = if (selected) preset.mintAccent else currentTheme.textPrimary,
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.bodyMedium
                                )
                                Text(
                                    text = preset.subtitle,
                                    color = currentTheme.textSecondary,
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Box(
                                    modifier = Modifier
                                        .size(18.dp)
                                        .clip(CircleShape)
                                        .background(preset.mintAccent)
                                )
                                Box(
                                    modifier = Modifier
                                        .size(18.dp)
                                        .clip(CircleShape)
                                        .background(preset.peachAccent)
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Закрыть", color = currentTheme.mintAccent, fontWeight = FontWeight.Bold)
            }
        }
    )
}