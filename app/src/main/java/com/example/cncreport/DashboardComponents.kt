package com.example.cncreport

import android.widget.Toast
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

private const val REPAIR_LABEL = "Ремонт оборудования"
private const val DOWNTIME_LABEL = "Простой оборудования"
private const val FIXED_BRIGADE_BONUS_PERCENT = 25.0

fun isRepairPartName(name: String): Boolean =
    name.trim().startsWith(REPAIR_LABEL, ignoreCase = true)

fun isDowntimePartName(name: String): Boolean =
    name.trim().startsWith(DOWNTIME_LABEL, ignoreCase = true)

fun isStoppagePartName(name: String): Boolean =
    isRepairPartName(name) || isDowntimePartName(name)

private fun parseMinutesFromSummaryText(summary: String, prefix: String): Double {
    if (summary.isBlank()) return 0.0
    var total = 0.0
    for (chunk in summary.split(";")) {
        val part = chunk.trim()
        if (!part.startsWith(prefix, ignoreCase = true)) continue
        val hMatch = Regex("""(\d+)\s*ч""").find(part)?.groupValues?.get(1)?.toDoubleOrNull() ?: 0.0
        val mMatch = Regex("""(\d+)\s*мин""").find(part)?.groupValues?.get(1)?.toDoubleOrNull() ?: 0.0
        total += hMatch * 60.0 + mMatch
    }
    return total
}

fun extractRepairMinutesFromEntry(entry: ShiftEntry): Double {
    if (entry.items.isNotEmpty()) {
        return entry.items
            .filter { isRepairPartName(it.partName) }
            .sumOf { it.pieceTimeMin * it.pieceCount.coerceAtLeast(1.0) }
    }
    return parseMinutesFromSummaryText(entry.itemsSummary, REPAIR_LABEL)
}

fun extractDowntimeMinutesFromEntry(entry: ShiftEntry): Double {
    if (entry.items.isNotEmpty()) {
        return entry.items
            .filter { isDowntimePartName(it.partName) }
            .sumOf { it.pieceTimeMin * it.pieceCount.coerceAtLeast(1.0) }
    }
    return parseMinutesFromSummaryText(entry.itemsSummary, DOWNTIME_LABEL)
}

fun extractStoppageMinutesFromEntry(entry: ShiftEntry): Double =
    extractRepairMinutesFromEntry(entry) + extractDowntimeMinutesFromEntry(entry)

fun effectiveShiftHours(entry: ShiftEntry): Double =
    if (entry.shiftHours > 0.0) entry.shiftHours else 11.25

private fun fmtNum(value: Double): String {
    val rounded = value.roundToInt().toDouble()
    return if (abs(value - rounded) < 1e-6) {
        rounded.toInt().toString()
    } else {
        String.format(Locale.US, "%.2f", value).trimEnd('0').trimEnd('.')
    }
}

private fun fmtDur(totalMinutes: Double): String {
    val safeMin = totalMinutes.coerceAtLeast(0.0).roundToInt()
    val h = safeMin / 60
    val m = safeMin % 60
    return when {
        h > 0 && m > 0 -> "$h ч $m мин"
        h > 0 -> "$h ч"
        else -> "$m мин"
    }
}

fun buildShiftSummaryText(items: List<ShiftItemRecord>): String {
    if (items.isEmpty()) return ""
    return items.joinToString("; ") { item ->
        when {
            isRepairPartName(item.partName) -> {
                val mins = item.pieceTimeMin * item.pieceCount.coerceAtLeast(1.0)
                "${item.partName} (${fmtDur(mins)})"
            }
            isDowntimePartName(item.partName) -> {
                val mins = item.pieceTimeMin * item.pieceCount.coerceAtLeast(1.0)
                "${item.partName} (${fmtDur(mins)})"
            }
            else -> {
                val partsInfo = buildList {
                    if (item.pieceCount > 0.0) add("${fmtNum(item.pieceCount)} шт")
                    if (item.setupCount > 0.0) add("${fmtNum(item.setupCount)} нал")
                }.joinToString(", ")
                if (partsInfo.isEmpty()) item.partName else "${item.partName} ($partsInfo)"
            }
        }
    }
}

@Composable
fun GlowingPlanOrbScreen(
    theme: AppThemePreset,
    appTitle: String,
    monthTitle: String,
    planPercent: Int,
    normHours: Double,
    planHours: Double,
    onOrbClick: () -> Unit
) {
    val infiniteTransition = rememberInfiniteTransition(label = "orb_anim")
    val pulse by infiniteTransition.animateFloat(
        initialValue = 0.96f,
        targetValue = 1.04f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "orb_pulse"
    )
    val rotation by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 9000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "orb_rotate"
    )
    val sweepFraction by animateFloatAsState(
        targetValue = (planPercent.coerceIn(0, 150) / 100f).coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 800, easing = FastOutSlowInEasing),
        label = "orb_sweep"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(theme.backgroundGradient)
            .statusBarsPadding()
            .navigationBarsPadding()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onOrbClick
            )
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            Text(
                text = appTitle.ifBlank { "DS 300" },
                color = theme.mintAccent,
                fontSize = 22.sp,
                fontWeight = FontWeight.ExtraBold
            )
            Text(
                text = monthTitle,
                color = theme.textSecondary,
                fontSize = 14.sp
            )

            Box(
                modifier = Modifier.size(240.dp * pulse),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val strokeWidth = 12.dp.toPx()
                    val inset = strokeWidth / 2f + 10.dp.toPx()
                    val arcSize = Size(size.width - inset * 2f, size.height - inset * 2f)
                    val topLeft = Offset(inset, inset)

                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = theme.orbCoreGradient + listOf(Color.Transparent)
                        )
                    )

                    drawArc(
                        color = theme.dividerColor.copy(alpha = 0.6f),
                        startAngle = 0f,
                        sweepAngle = 360f,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                    )

                    rotate(degrees = rotation, pivot = center) {
                        drawArc(
                            brush = Brush.sweepGradient(
                                colors = listOf(theme.mintAccent, theme.peachAccent, theme.mintAccent)
                            ),
                            startAngle = -90f,
                            sweepAngle = 360f * sweepFraction,
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                        )
                    }
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "$planPercent%",
                        color = theme.mintAccent,
                        fontSize = 40.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = "${String.format(Locale.US, "%.1f", normHours)} / ${String.format(Locale.US, "%.0f", planHours)} н/ч",
                        color = theme.textPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            Text(
                text = "Нажмите, чтобы перейти к сводке",
                color = theme.textSecondary,
                fontSize = 12.sp
            )
        }
    }
}

@Composable
fun SettingsSectionCard(
    theme: AppThemePreset,
    appTitle: String,
    monthTitle: String,
    monthlyPlanHours: Double,
    isBrigadierMode: Boolean,
    onSelectTheme: (AppThemePreset) -> Unit,
    onOpenThemePicker: () -> Unit,
    onOpenOrb: () -> Unit,
    onEditPlan: () -> Unit,
    onPublishUpdate: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = theme.cardSurface,
        border = BorderStroke(1.dp, theme.dividerColor)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Настройки • $appTitle",
                color = theme.textPrimary,
                fontWeight = FontWeight.ExtraBold,
                style = MaterialTheme.typography.titleMedium
            )
            Text(
                text = "Месяц: $monthTitle • План: ${String.format(Locale.US, "%.1f", monthlyPlanHours)} н/ч",
                color = theme.textSecondary,
                style = MaterialTheme.typography.bodySmall
            )

            ThemeModeSwitchRow(
                currentTheme = theme,
                onToggleTheme = onSelectTheme
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onOpenThemePicker,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Выбор темы", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                OutlinedButton(
                    onClick = onOpenOrb,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Экран плана", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }

            if (isBrigadierMode) {
                HorizontalDivider(color = theme.dividerColor)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onEditPlan,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("План месяца", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Button(
                        colors = ButtonDefaults.buttonColors(containerColor = theme.mintAccent),
                        onClick = onPublishUpdate,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = "Обновление APK",
                            color = theme.topBarBg,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun MonthlyPlanDashboardCard(
    theme: AppThemePreset,
    monthTitle: String,
    monthPlanPercent: Int,
    currentPacePercent: Int,
    totalShifts: Int,
    repairMinutes: Double,
    downtimeMinutes: Double,
    totalNormHours: Double,
    monthlyPlanHours: Double,
    remainingPlanHours: Double,
    isBrigadierMode: Boolean,
    onEditPlan: () -> Unit
) {
    val progress = (monthPlanPercent.coerceAtLeast(0) / 100f).coerceIn(0f, 1f)

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = theme.cardSurface,
        border = BorderStroke(1.dp, theme.dividerColor)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = monthTitle,
                        color = theme.textPrimary,
                        fontWeight = FontWeight.ExtraBold,
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = "Смен: $totalShifts • Средний темп: $currentPacePercent%",
                        color = theme.textSecondary,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = theme.mintTintBg,
                        border = BorderStroke(1.dp, theme.mintBorder)
                    ) {
                        Text(
                            text = "$monthPlanPercent%",
                            color = theme.mintAccent,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 16.sp,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                    if (isBrigadierMode) {
                        IconButton(onClick = onEditPlan, modifier = Modifier.size(32.dp)) {
                            Icon(
                                imageVector = Icons.Default.Edit,
                                contentDescription = "Изменить план месяца",
                                tint = theme.peachAccent,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(4.dp)),
                color = theme.mintAccent,
                trackColor = theme.dividerColor
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Факт: ${String.format(Locale.US, "%.1f", totalNormHours)} н/ч",
                    color = theme.mintAccent,
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.bodySmall
                )
                Text(
                    text = "План: ${String.format(Locale.US, "%.1f", monthlyPlanHours)} н/ч",
                    color = theme.textPrimary,
                    fontWeight = FontWeight.SemiBold,
                    style = MaterialTheme.typography.bodySmall
                )
                Text(
                    text = "Остаток: ${String.format(Locale.US, "%.1f", remainingPlanHours)} н/ч",
                    color = theme.peachAccent,
                    fontWeight = FontWeight.SemiBold,
                    style = MaterialTheme.typography.bodySmall
                )
            }

            if (repairMinutes > 0.0 || downtimeMinutes > 0.0) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (repairMinutes > 0.0) {
                        Text(
                            text = "Ремонт: ${fmtDur(repairMinutes)}",
                            color = theme.peachAccent,
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                    if (downtimeMinutes > 0.0) {
                        Text(
                            text = "Простой: ${fmtDur(downtimeMinutes)}",
                            color = theme.peachAccent,
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun LinksMonthlySummaryRow(
    theme: AppThemePreset,
    monthEntries: List<ShiftEntry>,
    selectedLink: Int?,
    onLinkClick: (Int) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        (1..4).forEach { linkNum ->
            val linkEntries = monthEntries.filter { it.linkNumber == linkNum }
            val normHours = linkEntries.sumOf { it.totalNormHours }
            val shiftHours = linkEntries.sumOf { effectiveShiftHours(it) }
            val pct = if (shiftHours > 0.0) ((normHours / shiftHours) * 100.0).roundToInt() else 0
            val isSelected = selectedLink == linkNum

            Surface(
                onClick = { onLinkClick(linkNum) },
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(12.dp),
                color = if (isSelected) theme.mintTintBg else theme.cardSurface,
                border = BorderStroke(
                    width = if (isSelected) 1.5.dp else 1.dp,
                    color = if (isSelected) theme.mintAccent else theme.dividerColor
                )
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = "$linkNum зв",
                        color = theme.textSecondary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                    Text(
                        text = "$pct%",
                        color = if (pct >= 100) theme.mintAccent else theme.textPrimary,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 14.sp,
                        maxLines = 1
                    )
                    Text(
                        text = "${String.format(Locale.US, "%.1f", normHours)} ч",
                        color = theme.mintAccent,
                        fontSize = 10.sp,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
fun StoppageSummaryRow(
    theme: AppThemePreset,
    repairMinutes: Double,
    downtimeMinutes: Double,
    totalMinutes: Double,
    monthEntries: List<ShiftEntry>,
    expanded: Boolean,
    onToggleExpand: () -> Unit
) {
    val entriesWithStoppage = remember(monthEntries) {
        monthEntries.filter { extractStoppageMinutesFromEntry(it) > 0.0 }
    }

    Surface(
        onClick = onToggleExpand,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = theme.cardSurface,
        border = BorderStroke(1.dp, theme.dividerColor)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Ремонты и простои: ${fmtDur(totalMinutes)}",
                    color = if (totalMinutes > 0.0) theme.peachAccent else theme.textSecondary,
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.bodySmall
                )
                Icon(
                    imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    contentDescription = null,
                    tint = theme.textSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }

            if (expanded) {
                HorizontalDivider(color = theme.dividerColor)
                Text(
                    text = "Ремонт: ${fmtDur(repairMinutes)} • Простой: ${fmtDur(downtimeMinutes)}",
                    color = theme.textPrimary,
                    style = MaterialTheme.typography.bodySmall
                )
                if (entriesWithStoppage.isEmpty()) {
                    Text(
                        text = "Записей о ремонтах и простоях за месяц нет.",
                        color = theme.textSecondary,
                        style = MaterialTheme.typography.labelSmall
                    )
                } else {
                    entriesWithStoppage.forEach { entry ->
                        val rMin = extractRepairMinutesFromEntry(entry)
                        val dMin = extractDowntimeMinutesFromEntry(entry)
                        Text(
                            text = "${entry.linkNumber} зв • ${entry.dateLabel}: ремонт ${fmtDur(rMin)}, простой ${fmtDur(dMin)}",
                            color = theme.peachAccent,
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun CompactShiftHistoryCard(
    theme: AppThemePreset,
    entry: ShiftEntry,
    defaultDateLabel: String,
    isBrigadierMode: Boolean,
    onCardClick: () -> Unit,
    onLinkClick: () -> Unit,
    onEditClick: () -> Unit,
    onDeleteClick: () -> Unit
) {
    val repairMin = extractRepairMinutesFromEntry(entry)
    val downtimeMin = extractDowntimeMinutesFromEntry(entry)

    Surface(
        onClick = onCardClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = theme.cardSurface,
        border = BorderStroke(1.dp, theme.dividerColor)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        onClick = onLinkClick,
                        shape = RoundedCornerShape(8.dp),
                        color = theme.mintTintBg,
                        border = BorderStroke(1.dp, theme.mintBorder)
                    ) {
                        Text(
                            text = "${entry.linkNumber} звено",
                            color = theme.mintAccent,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                    Text(
                        text = entry.dateLabel.ifBlank { defaultDateLabel },
                        color = theme.textSecondary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "${String.format(Locale.US, "%.1f", entry.totalNormHours)} н/ч (${entry.shiftPercent}%)",
                        color = theme.mintAccent,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 13.sp
                    )
                    if (isBrigadierMode) {
                        IconButton(onClick = onEditClick, modifier = Modifier.size(30.dp)) {
                            Icon(
                                imageVector = Icons.Default.Edit,
                                contentDescription = "Редактировать смену",
                                tint = theme.peachAccent,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        IconButton(onClick = onDeleteClick, modifier = Modifier.size(30.dp)) {
                            Icon(
                                imageVector = Icons.Default.Delete,
                                contentDescription = "Удалить смену",
                                tint = CncColors.ErrorRed,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }

            if (entry.itemsSummary.isNotBlank()) {
                Text(
                    text = entry.itemsSummary,
                    color = theme.textPrimary,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (repairMin > 0.0 || downtimeMin > 0.0) {
                Text(
                    text = buildList {
                        if (repairMin > 0.0) add("Ремонт: ${fmtDur(repairMin)}")
                        if (downtimeMin > 0.0) add("Простой: ${fmtDur(downtimeMin)}")
                    }.joinToString(" • "),
                    color = theme.peachAccent,
                    style = MaterialTheme.typography.labelSmall
                )
            }
        }
    }
}

@Composable
fun StoppageTimeDialog(
    theme: AppThemePreset,
    title: String,
    initialLink: Int,
    initialDate: String,
    onDismiss: () -> Unit,
    onAddToCurrentShift: (linkNum: Int, dateStr: String, hrs: Int, mins: Int, note: String) -> Unit,
    onSaveImmediately: ((linkNum: Int, dateStr: String, hrs: Int, mins: Int, note: String) -> Unit)? = null
) {
    var linkNum by rememberSaveable { mutableIntStateOf(initialLink) }
    var dateStr by rememberSaveable { mutableStateOf(initialDate) }
    var hoursText by rememberSaveable { mutableStateOf("0") }
    var minutesText by rememberSaveable { mutableStateOf("30") }
    var noteText by rememberSaveable { mutableStateOf("") }

    val hrs = hoursText.filter { it.isDigit() }.toIntOrNull() ?: 0
    val mins = minutesText.filter { it.isDigit() }.toIntOrNull() ?: 0
    val isValid = (hrs * 60 + mins) > 0

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = theme.cardSurface,
        title = {
            Text(text = title, color = theme.peachAccent, fontWeight = FontWeight.Bold)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    (1..4).forEach { l ->
                        FilterChip(
                            selected = linkNum == l,
                            onClick = { linkNum = l },
                            modifier = Modifier.weight(1f),
                            label = {
                                Text("$l зв", fontSize = 12.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                            }
                        )
                    }
                }
                OutlinedTextField(
                    value = dateStr,
                    onValueChange = { dateStr = it },
                    label = { Text("Дата (дд.мм)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = hoursText,
                        onValueChange = { hoursText = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Часы") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = minutesText,
                        onValueChange = { minutesText = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Минуты") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = noteText,
                    onValueChange = { noteText = it },
                    label = { Text("Причина / комментарий") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (onSaveImmediately != null) {
                    OutlinedButton(
                        enabled = isValid,
                        onClick = { onSaveImmediately(linkNum, dateStr.trim(), hrs, mins, noteText.trim()) }
                    ) {
                        Text("Записать сразу", fontSize = 12.sp)
                    }
                }
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = theme.mintAccent),
                    enabled = isValid,
                    onClick = { onAddToCurrentShift(linkNum, dateStr.trim(), hrs, mins, noteText.trim()) }
                ) {
                    Text("В смену", color = theme.topBarBg, fontWeight = FontWeight.Bold)
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Отмена", color = theme.textSecondary)
            }
        }
    )
}

@Composable
fun EditShiftEntryDialog(
    theme: AppThemePreset,
    entry: ShiftEntry,
    savedParts: List<PartEntity>,
    onDismiss: () -> Unit,
    onSave: (ShiftEntry) -> Unit
) {
    var linkNum by remember(entry.id) { mutableIntStateOf(entry.linkNumber) }
    var dateLabel by remember(entry.id) { mutableStateOf(entry.dateLabel) }
    var hoursText by remember(entry.id) { mutableStateOf(fmtNum(entry.shiftHours)) }
    val editableItems = remember(entry.id) {
        mutableStateListOf<ShiftItemRecord>().apply { addAll(entry.items) }
    }
    var newPartName by remember { mutableStateOf("") }
    var newPiecesText by remember { mutableStateOf("") }
    var newSetupsText by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = theme.cardSurface,
        title = {
            Text("Редактировать смену", color = theme.textPrimary, fontWeight = FontWeight.Bold)
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    (1..4).forEach { l ->
                        FilterChip(
                            selected = linkNum == l,
                            onClick = { linkNum = l },
                            modifier = Modifier.weight(1f),
                            label = {
                                Text("$l зв", fontSize = 12.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                            }
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = dateLabel,
                        onValueChange = { dateLabel = it },
                        label = { Text("Дата") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = hoursText,
                        onValueChange = { raw ->
                            hoursText = raw.filter { it.isDigit() || it == '.' || it == ',' }
                        },
                        label = { Text("Часы") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                editableItems.forEachIndexed { idx, item ->
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp),
                        color = theme.topBarBg.copy(alpha = 0.7f),
                        border = BorderStroke(1.dp, theme.dividerColor)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.partName,
                                    color = theme.textPrimary,
                                    fontWeight = FontWeight.SemiBold,
                                    style = MaterialTheme.typography.bodySmall
                                )
                                Text(
                                    text = "Шт: ${fmtNum(item.pieceCount)} • Нал: ${fmtNum(item.setupCount)}",
                                    color = theme.textSecondary,
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                            IconButton(onClick = { editableItems.removeAt(idx) }, modifier = Modifier.size(32.dp)) {
                                Icon(Icons.Default.Delete, contentDescription = null, tint = CncColors.ErrorRed)
                            }
                        }
                    }
                }

                HorizontalDivider(color = theme.dividerColor)
                Text("Добавить позицию:", color = theme.textSecondary, style = MaterialTheme.typography.labelMedium)
                OutlinedTextField(
                    value = newPartName,
                    onValueChange = { newPartName = it },
                    label = { Text("Наименование детали") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = newPiecesText,
                        onValueChange = { raw ->
                            newPiecesText = raw.filter { it.isDigit() || it == '.' || it == ',' }
                        },
                        label = { Text("Шт") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = newSetupsText,
                        onValueChange = { raw ->
                            newSetupsText = raw.filter { it.isDigit() || it == '.' || it == ',' }
                        },
                        label = { Text("Нал") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Button(
                    onClick = {
                        val cleanName = newPartName.trim()
                        val p = newPiecesText.replace(',', '.').toDoubleOrNull() ?: 0.0
                        val s = newSetupsText.replace(',', '.').toDoubleOrNull() ?: 0.0
                        if (cleanName.isNotEmpty() && (p > 0.0 || s > 0.0)) {
                            val matched = savedParts.firstOrNull { it.name.equals(cleanName, ignoreCase = true) }
                            editableItems.add(
                                ShiftItemRecord(
                                    partName = matched?.name ?: cleanName,
                                    pieceTimeMin = matched?.pieceTimeMin ?: 0.0,
                                    setupTimeMin = matched?.setupTimeMin ?: 0.0,
                                    pieceCount = p,
                                    setupCount = s
                                )
                            )
                            newPartName = ""
                            newPiecesText = ""
                            newSetupsText = ""
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Добавить позицию")
                }
            }
        },
        confirmButton = {
            Button(
                colors = ButtonDefaults.buttonColors(containerColor = theme.mintAccent),
                onClick = {
                    val shiftHrs = hoursText.replace(',', '.').toDoubleOrNull()?.coerceAtLeast(0.25) ?: entry.shiftHours
                    val listCopy = editableItems.toList()
                    onSave(
                        entry.copy(
                            linkNumber = linkNum,
                            dateLabel = dateLabel.trim().ifEmpty { entry.dateLabel },
                            shiftHours = shiftHrs,
                            items = listCopy,
                            itemsSummary = buildShiftSummaryText(listCopy),
                            totalPieceMin = listCopy.sumOf { it.totalPieceMin },
                            totalSetupMin = listCopy.sumOf { it.totalSetupMin }
                        )
                    )
                }
            ) {
                Text("Сохранить", color = theme.topBarBg, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Отмена", color = theme.textSecondary)
            }
        }
    )
}

@Composable
fun PartsCatalogDialog(
    theme: AppThemePreset,
    parts: List<PartEntity>,
    canEdit: Boolean,
    onDismiss: () -> Unit,
    onAddPart: () -> Unit,
    onEditPart: (PartEntity) -> Unit,
    onDeletePart: (PartEntity) -> Unit
) {
    var query by remember { mutableStateOf("") }
    val filtered = remember(parts, query) {
        if (query.isBlank()) parts else parts.filter { it.name.contains(query, ignoreCase = true) }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .background(theme.backgroundGradient)
                .statusBarsPadding()
                .navigationBarsPadding(),
            color = theme.topBarBg
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        IconButton(onClick = onDismiss, modifier = Modifier.size(40.dp)) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Назад",
                                tint = theme.mintAccent
                            )
                        }
                        Text(
                            text = "База деталей (${parts.size})",
                            color = theme.textPrimary,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 18.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (canEdit) {
                        IconButton(onClick = onAddPart, modifier = Modifier.size(40.dp)) {
                            Icon(Icons.Default.Add, contentDescription = "Добавить деталь", tint = theme.mintAccent)
                        }
                    }
                }

                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    label = { Text("Поиск детали") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(filtered, key = { it.id }) { part ->
                        Card(
                            colors = CardDefaults.cardColors(containerColor = theme.cardSurface),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = part.name,
                                        color = theme.textPrimary,
                                        fontWeight = FontWeight.SemiBold,
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                    Text(
                                        text = "Шт: ${part.pieceTimeMin} мин • Нал: ${part.setupTimeMin} мин",
                                        color = theme.textSecondary,
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                }
                                if (canEdit) {
                                    IconButton(onClick = { onEditPart(part) }) {
                                        Icon(Icons.Default.Edit, contentDescription = null, tint = theme.mintAccent)
                                    }
                                    IconButton(onClick = { onDeletePart(part) }) {
                                        Icon(Icons.Default.Delete, contentDescription = null, tint = CncColors.ErrorRed)
                                    }
                                }
                            }
                        }
                    }
                }

                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = theme.cardSurface),
                    onClick = onDismiss,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Назад", color = theme.mintAccent, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
fun BonusCalculatorDialog(
    theme: AppThemePreset,
    currentMonthKey: String,
    currentMonthTitle: String,
    monthPlanPercent: Int,
    overPlanPercent: Int,
    onOpenOvertime: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current
    val prefs = remember { context.getSharedPreferences("cnc_bonus_prefs", 0) }
    val savedSalary = remember { OvertimeStorage.loadSalary(context, 60000.0) }

    var salaryText by rememberSaveable {
        mutableStateOf(
            prefs.getString("bonus_salary_$currentMonthKey", null)
                ?: if (savedSalary % 1.0 == 0.0) savedSalary.toInt().toString() else savedSalary.toString()
        )
    }
    var shopBonusPercentText by rememberSaveable {
        mutableStateOf(prefs.getString("bonus_shop_pct", "30") ?: "30")
    }
    var stepBonusPercentText by rememberSaveable {
        mutableStateOf(prefs.getString("bonus_step_pct", "0") ?: "0")
    }

    val overtimeEntries = remember(currentMonthKey, onOpenOvertime) {
        OvertimeStorage.loadEntries(context).filter { it.monthKey == currentMonthKey }
    }
    val overtimeHours = remember(overtimeEntries) {
        overtimeEntries.sumOf { it.hours }
    }

    val salary = salaryText.replace(',', '.').trim().toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
    val shopPct = shopBonusPercentText.replace(',', '.').trim().toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
    val fixedPct = FIXED_BRIGADE_BONUS_PERCENT
    val stepPct = stepBonusPercentText.replace(',', '.').trim().toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0

    val overPlanPct = if (overPlanPercent > 0) overPlanPercent else (monthPlanPercent - 100).coerceAtLeast(0)
    val shopBonusRub = salary * (shopPct / 100.0)
    val fixedBonusRub = salary * (fixedPct / 100.0)
    val overPlanBonusPct = overPlanPct * stepPct
    val overPlanBonusRub = salary * (overPlanBonusPct / 100.0)

    val doubleHourRate = calculateDoubleOvertimeHourlyRate(salary)
    val overtimeRub = overtimeHours * doubleHourRate

    val totalBonusRub = shopBonusRub + fixedBonusRub + overPlanBonusRub + overtimeRub
    val totalIncomeRub = salary + totalBonusRub

    val summaryText = remember(
        currentMonthTitle, totalIncomeRub, overtimeRub, overtimeHours, doubleHourRate,
        salary, shopPct, shopBonusRub, fixedPct, fixedBonusRub, overPlanBonusPct, overPlanBonusRub, totalBonusRub
    ) {
        buildString {
            appendLine("Сводка • $currentMonthTitle")
            appendLine("Оклад: ${String.format(Locale.US, "%.0f", salary)} ₽")
            appendLine("Цеховая (${fmtNum(shopPct)}%): ${String.format(Locale.US, "%.0f", shopBonusRub)} ₽")
            appendLine("Фиксированная (${fmtNum(fixedPct)}%): ${String.format(Locale.US, "%.0f", fixedBonusRub)} ₽")
            appendLine("Бригадная сверх плана (${fmtNum(overPlanBonusPct)}%): ${String.format(Locale.US, "%.0f", overPlanBonusRub)} ₽")
            appendLine(
                "Подработки ($currentMonthTitle, ${fmtNum(overtimeHours)} ч ×2): ${String.format(Locale.US, "%.0f", overtimeRub)} ₽"
            )
            appendLine("Премии всего: ${String.format(Locale.US, "%.0f", totalBonusRub)} ₽")
            appendLine("Доход: ${String.format(Locale.US, "%.0f", totalIncomeRub)} ₽")
        }.trimEnd()
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .background(theme.backgroundGradient)
                .statusBarsPadding()
                .navigationBarsPadding(),
            color = theme.topBarBg
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    IconButton(onClick = onDismiss, modifier = Modifier.size(40.dp)) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Назад",
                            tint = theme.mintAccent
                        )
                    }
                    Text(
                        text = "Расчёт премии",
                        color = theme.textPrimary,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 20.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = onDismiss) {
                        Text("Готово", color = theme.mintAccent, fontWeight = FontWeight.Bold)
                    }
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        color = theme.cardSurface,
                        border = BorderStroke(1.dp, theme.dividerColor)
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Сводка • $currentMonthTitle",
                                    color = theme.textPrimary,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp
                                )
                                Text(
                                    text = "${String.format(Locale.US, "%.0f", totalIncomeRub)} ₽",
                                    color = theme.mintAccent,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 17.sp
                                )
                            }
                            Text(
                                text = "Подработок: ${String.format(Locale.US, "%.0f", overtimeRub)} ₽ (${fmtNum(overtimeHours)} ч) • Ставка ×2: ${String.format(Locale.US, "%.0f", doubleHourRate)} ₽/ч",
                                color = theme.textSecondary,
                                fontSize = 12.sp
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Копировать сводку",
                                    color = theme.peachAccent,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                    modifier = Modifier.clickable {
                                        clipboardManager.setText(AnnotatedString(summaryText))
                                        Toast.makeText(context, "Сводка скопирована", Toast.LENGTH_SHORT).show()
                                    }
                                )
                                Text(
                                    text = "Открыть подработки →",
                                    color = theme.mintAccent,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                    modifier = Modifier.clickable { onOpenOvertime() }
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = salaryText,
                        onValueChange = { raw ->
                            val cleaned = raw.filter { it.isDigit() || it == '.' || it == ',' }
                            salaryText = cleaned
                            prefs.edit().putString("bonus_salary_$currentMonthKey", cleaned).apply()
                            cleaned.replace(',', '.').trim().toDoubleOrNull()?.let {
                                if (it >= 0.0) OvertimeStorage.saveSalary(context, it)
                            }
                        },
                        label = { Text("Оклад (₽)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = shopBonusPercentText,
                        onValueChange = { raw ->
                            val cleaned = raw.filter { it.isDigit() || it == '.' || it == ',' }
                            shopBonusPercentText = cleaned
                            prefs.edit().putString("bonus_shop_pct", cleaned).apply()
                        },
                        label = { Text("Цеховая премия (%)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        color = theme.cardSurface,
                        border = BorderStroke(1.dp, theme.dividerColor)
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Бригадная премия",
                                    color = theme.textPrimary,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp
                                )
                                Text(
                                    text = "План: $monthPlanPercent%",
                                    color = theme.mintAccent,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(12.dp),
                                    color = theme.topBarBg.copy(alpha = 0.6f),
                                    border = BorderStroke(1.dp, theme.dividerColor)
                                ) {
                                    Column(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Text(
                                            text = "Фикс. (%)",
                                            color = theme.textSecondary,
                                            fontSize = 11.sp
                                        )
                                        Text(
                                            text = "25%",
                                            color = theme.textPrimary,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 16.sp
                                        )
                                    }
                                }
                                OutlinedTextField(
                                    value = stepBonusPercentText,
                                    onValueChange = { raw ->
                                        val cleaned = raw.filter { it.isDigit() || it == '.' || it == ',' }
                                        stepBonusPercentText = cleaned
                                        prefs.edit().putString("bonus_step_pct", cleaned).apply()
                                    },
                                    label = { Text("Сверх 100% (%)") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    singleLine = true,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }

                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        color = theme.cardSurface,
                        border = BorderStroke(1.dp, theme.dividerColor)
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Цеховая (${fmtNum(shopPct)}%):", color = theme.textSecondary, fontSize = 13.sp)
                                Text(
                                    "${String.format(Locale.US, "%.0f", shopBonusRub)} ₽",
                                    color = theme.textPrimary,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Фиксированная (${fmtNum(fixedPct)}%):", color = theme.textSecondary, fontSize = 13.sp)
                                Text(
                                    "${String.format(Locale.US, "%.0f", fixedBonusRub)} ₽",
                                    color = theme.textPrimary,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    "Бригадная сверх плана (${fmtNum(overPlanBonusPct)}%):",
                                    color = theme.textSecondary,
                                    fontSize = 13.sp
                                )
                                Text(
                                    "${String.format(Locale.US, "%.0f", overPlanBonusRub)} ₽",
                                    color = theme.textPrimary,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    "Подработки ($currentMonthTitle, ${fmtNum(overtimeHours)} ч ×2):",
                                    color = theme.textSecondary,
                                    fontSize = 13.sp
                                )
                                Text(
                                    "${String.format(Locale.US, "%.0f", overtimeRub)} ₽",
                                    color = theme.mintAccent,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp
                                )
                            }
                            HorizontalDivider(
                                color = theme.dividerColor,
                                modifier = Modifier.padding(vertical = 4.dp)
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Премии всего:", color = theme.textPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                                Text(
                                    "${String.format(Locale.US, "%.0f", totalBonusRub)} ₽",
                                    color = theme.peachAccent,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 16.sp
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Доход:", color = theme.textPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                                Text(
                                    "${String.format(Locale.US, "%.0f", totalIncomeRub)} ₽",
                                    color = theme.mintAccent,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 18.sp
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(8.dp))
                }
            }
        }
    }
}

@Composable
fun BrigadeChatDialog(
    theme: AppThemePreset,
    monthTitle: String,
    comments: List<BrigadeComment>,
    isBrigadierMode: Boolean,
    defaultAuthor: String,
    onDismiss: () -> Unit,
    onSendComment: (author: String, linkNum: Int, text: String, parentId: String) -> Unit,
    onToggleResolved: (BrigadeComment) -> Unit,
    onDeleteComment: (BrigadeComment) -> Unit
) {
    var authorText by rememberSaveable { mutableStateOf(defaultAuthor) }
    var selectedLink by rememberSaveable { mutableIntStateOf(0) }
    var messageText by rememberSaveable { mutableStateOf("") }
    var replyTo by remember { mutableStateOf<BrigadeComment?>(null) }

    val timeFmt = remember { SimpleDateFormat("dd.MM HH:mm", Locale.US) }
    val rootComments = remember(comments) { comments.filter { it.parentId.isBlank() } }
    val repliesByParent = remember(comments) {
        comments.filter { it.parentId.isNotBlank() }.groupBy { it.parentId }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .background(theme.backgroundGradient)
                .statusBarsPadding()
                .navigationBarsPadding(),
            color = theme.topBarBg
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        IconButton(onClick = onDismiss, modifier = Modifier.size(40.dp)) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Назад",
                                tint = theme.mintAccent
                            )
                        }
                        Column {
                            Text(
                                text = "Чат бригады",
                                color = theme.mintAccent,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 18.sp
                            )
                            Text(
                                text = "$monthTitle • Сообщений: ${comments.size}",
                                color = theme.textSecondary,
                                fontSize = 12.sp
                            )
                        }
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Закрыть", tint = theme.textPrimary)
                    }
                }

                OutlinedTextField(
                    value = authorText,
                    onValueChange = { authorText = it },
                    label = { Text("Имя / подпись") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(0 to "Общ", 1 to "1 зв", 2 to "2 зв", 3 to "3 зв", 4 to "4 зв").forEach { (num, lbl) ->
                        FilterChip(
                            selected = selectedLink == num,
                            onClick = { selectedLink = num },
                            modifier = Modifier.weight(1f),
                            label = {
                                Text(lbl, fontSize = 11.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                            }
                        )
                    }
                }

                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(rootComments, key = { it.id }) { comment ->
                        val dateStr = remember(comment.createdAt) {
                            if (comment.createdAt > 0L) timeFmt.format(Date(comment.createdAt)) else ""
                        }
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            color = theme.cardSurface,
                            border = BorderStroke(
                                1.dp,
                                if (comment.resolved) theme.dividerColor else theme.mintBorder
                            )
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = buildString {
                                            append(comment.author.ifBlank { "Бригада" })
                                            if (comment.linkNumber > 0) append(" • ${comment.linkNumber} зв")
                                            if (dateStr.isNotEmpty()) append(" • $dateStr")
                                        },
                                        color = theme.textSecondary,
                                        fontSize = 11.sp,
                                        modifier = Modifier.weight(1f)
                                    )
                                    IconButton(
                                        onClick = { onToggleResolved(comment) },
                                        modifier = Modifier.size(28.dp)
                                    ) {
                                        Icon(
                                            imageVector = if (comment.resolved) {
                                                Icons.Default.CheckCircle
                                            } else {
                                                Icons.Default.RadioButtonUnchecked
                                            },
                                            contentDescription = "Отметить решённым",
                                            tint = if (comment.resolved) theme.mintAccent else theme.textSecondary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    IconButton(
                                        onClick = { replyTo = comment },
                                        modifier = Modifier.size(28.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.Reply,
                                            contentDescription = "Ответить",
                                            tint = theme.peachAccent,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    if (isBrigadierMode) {
                                        IconButton(
                                            onClick = { onDeleteComment(comment) },
                                            modifier = Modifier.size(28.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Delete,
                                                contentDescription = "Удалить",
                                                tint = CncColors.ErrorRed,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }

                                Text(
                                    text = comment.text,
                                    color = if (comment.resolved) theme.textSecondary else theme.textPrimary,
                                    style = MaterialTheme.typography.bodyMedium
                                )

                                repliesByParent[comment.id].orEmpty().forEach { reply ->
                                    Surface(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(start = 14.dp),
                                        shape = RoundedCornerShape(8.dp),
                                        color = theme.topBarBg.copy(alpha = 0.7f)
                                    ) {
                                        Column(modifier = Modifier.padding(8.dp)) {
                                            Text(
                                                text = reply.author.ifBlank { "Ответ" },
                                                color = theme.peachAccent,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                text = reply.text,
                                                color = theme.textPrimary,
                                                style = MaterialTheme.typography.bodySmall
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                replyTo?.let { target ->
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp),
                        color = theme.peachTintBg
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Ответ для ${target.author}: ${target.text}",
                                color = theme.peachAccent,
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(onClick = { replyTo = null }, modifier = Modifier.size(24.dp)) {
                                Icon(Icons.Default.Close, contentDescription = null, tint = theme.peachAccent, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = messageText,
                        onValueChange = { messageText = it },
                        placeholder = { Text("Написать сообщение...") },
                        maxLines = 3,
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        colors = ButtonDefaults.buttonColors(containerColor = theme.mintAccent),
                        enabled = messageText.isNotBlank(),
                        onClick = {
                            onSendComment(
                                authorText.trim().ifEmpty { defaultAuthor },
                                selectedLink,
                                messageText.trim(),
                                replyTo?.id.orEmpty()
                            )
                            messageText = ""
                            replyTo = null
                        }
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Send,
                            contentDescription = "Отправить",
                            tint = theme.topBarBg
                        )
                    }
                }
            }
        }
    }
}