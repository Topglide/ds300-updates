package com.example.cncreport

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

private const val REPAIR_LABEL_PREFIX = "Ремонт оборудования"
private const val DOWNTIME_LABEL_PREFIX = "Простой оборудования"

internal fun isRepairPartName(name: String): Boolean {
    val clean = name.trim()
    return clean.startsWith(REPAIR_LABEL_PREFIX, ignoreCase = true) ||
            clean.contains("ремонт", ignoreCase = true)
}

internal fun isStoppagePartName(name: String): Boolean {
    val clean = name.trim()
    return isRepairPartName(clean) ||
            clean.startsWith(DOWNTIME_LABEL_PREFIX, ignoreCase = true) ||
            clean.contains("простой", ignoreCase = true)
}

internal fun buildShiftSummaryText(items: List<ShiftItemRecord>): String {
    if (items.isEmpty()) return ""
    return items.joinToString("; ") { item ->
        val name = item.partName.trim()
        if (isStoppagePartName(name)) {
            val mins = (item.pieceTimeMin * item.pieceCount.coerceAtLeast(1.0)).roundToInt().coerceAtLeast(0)
            val h = mins / 60
            val m = mins % 60
            val dur = when {
                h > 0 && m > 0 -> "$h ч $m мин"
                h > 0 -> "$h ч"
                else -> "$m мин"
            }
            "$name ($dur)"
        } else {
            val parts = buildList {
                if (item.pieceCount > 0.0) add("${formatCleanDouble(item.pieceCount)} шт")
                if (item.setupCount > 0.0) add("${formatCleanDouble(item.setupCount)} нал")
            }
            if (parts.isEmpty()) name else "$name (${parts.joinToString(", ")})"
        }
    }
}

private fun formatCleanDouble(v: Double): String {
    val rounded = v.roundToInt().toDouble()
    return if (abs(v - rounded) < 1e-6) {
        rounded.toInt().toString()
    } else {
        String.format(Locale.US, "%.2f", v).trimEnd('0').trimEnd('.')
    }
}

internal fun extractRepairMinutesFromEntry(entry: ShiftEntry): Double {
    val fromItems = entry.items
        .filter { isRepairPartName(it.partName) }
        .sumOf { it.pieceTimeMin * it.pieceCount.coerceAtLeast(1.0) }
    if (fromItems > 0.0) return fromItems
    return extractMinutesFromSummary(entry.itemsSummary, isRepair = true)
}

internal fun extractDowntimeMinutesFromEntry(entry: ShiftEntry): Double {
    val fromItems = entry.items
        .filter { !isRepairPartName(it.partName) && isStoppagePartName(it.partName) }
        .sumOf { it.pieceTimeMin * it.pieceCount.coerceAtLeast(1.0) }
    if (fromItems > 0.0) return fromItems
    return extractMinutesFromSummary(entry.itemsSummary, isRepair = false)
}

private fun extractMinutesFromSummary(summary: String, isRepair: Boolean): Double {
    if (summary.isBlank()) return 0.0
    var total = 0.0
    for (chunk in summary.split(";")) {
        val part = chunk.trim()
        if (part.isEmpty()) continue
        val matches = if (isRepair) isRepairPartName(part) else (!isRepairPartName(part) && isStoppagePartName(part))
        if (!matches) continue
        val h = Regex("""(\d+)\s*ч""").find(part)?.groupValues?.get(1)?.toIntOrNull() ?: 0
        val m = Regex("""(\d+)\s*мин""").find(part)?.groupValues?.get(1)?.toIntOrNull() ?: 0
        total += (h * 60 + m).toDouble()
    }
    return total
}

@Composable
internal fun SettingsSectionCard(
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
        color = CorvettePalette.CardBg,
        border = BorderStroke(1.dp, CorvettePalette.BorderSubtle)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Параметры смены и оформления",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = CorvettePalette.TextPrimary
            )
            Text(
                text = "Проект: $appTitle • Тема: ${theme.name} •$monthTitle",
                style = MaterialTheme.typography.bodySmall,
                color = CorvettePalette.TextSecondary
            )
            Text(
                text = "Месячный план: ${formatCleanDouble(monthlyPlanHours)} н/ч",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = CorvettePalette.ElectricBlueBright
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onOpenThemePicker,
                    modifier = Modifier.weight(1f),
                    border = BorderStroke(1.dp, CorvettePalette.BorderSubtle)
                ) {
                    Text("Выбрать тему", color = CorvettePalette.TextPrimary)
                }
                OutlinedButton(
                    onClick = onOpenOrb,
                    modifier = Modifier.weight(1f),
                    border = BorderStroke(1.dp, CorvettePalette.BorderSubtle)
                ) {
                    Text("Экран плана", color = CorvettePalette.AmberGoldLight)
                }
            }

            if (isBrigadierMode) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onEditPlan,
                        modifier = Modifier.weight(1f),
                        border = BorderStroke(1.dp, CorvettePalette.ElectricBlueBright)
                    ) {
                        Text("План месяца", color = CorvettePalette.ElectricBlueBright)
                    }
                    OutlinedButton(
                        onClick = onPublishUpdate,
                        modifier = Modifier.weight(1f),
                        border = BorderStroke(1.dp, CorvettePalette.AmberGold)
                    ) {
                        Text("Публикация APK", color = CorvettePalette.AmberGoldLight)
                    }
                }
            }
        }
    }
}

@Composable
internal fun PartsCatalogDialog(
    theme: AppThemePreset,
    parts: List<PartEntity>,
    canEdit: Boolean,
    onDismiss: () -> Unit,
    onAddPart: () -> Unit,
    onEditPart: (PartEntity) -> Unit,
    onDeletePart: (PartEntity) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    val filtered = remember(parts, searchQuery) {
        if (searchQuery.isBlank()) parts
        else parts.filter { it.name.contains(searchQuery.trim(), ignoreCase = true) }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = CorvettePalette.DeepBgBottom
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(CorvettePalette.DeepBgTop, CorvettePalette.DeepBgBottom)
                        )
                    )
                    .statusBarsPadding()
                    .navigationBarsPadding()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = onDismiss) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Назад",
                                tint = CorvettePalette.ElectricBlueBright
                            )
                        }
                        Column {
                            Text(
                                text = "База деталей",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = CorvettePalette.TextPrimary
                            )
                            Text(
                                text = if (canEdit) {
                                    "Всего: ${parts.size} • Режим бригадира"
                                } else {
                                    "Всего: ${parts.size} • Просмотр"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = if (canEdit) {
                                    CorvettePalette.AmberGoldLight
                                } else {
                                    CorvettePalette.TextSecondary
                                }
                            )
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (canEdit) {
                            Button(
                                onClick = onAddPart,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = CorvettePalette.AmberGold,
                                    contentColor = Color.Black
                                ),
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Add,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text("Добавить", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            }
                        }
                        IconButton(onClick = onDismiss) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Закрыть",
                                tint = CorvettePalette.TextSecondary
                            )
                        }
                    }
                }

                HorizontalDivider(color = CorvettePalette.BorderSubtle)

                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = {
                        Text(
                            text = "Поиск по названию или чертежу...",
                            color = CorvettePalette.TextSecondary
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = null,
                            tint = CorvettePalette.ElectricBlueBright
                        )
                    },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Очистить",
                                    tint = CorvettePalette.TextSecondary
                                )
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = CorvettePalette.TextPrimary,
                        unfocusedTextColor = CorvettePalette.TextPrimary,
                        focusedContainerColor = CorvettePalette.CardBg,
                        unfocusedContainerColor = CorvettePalette.CardBg,
                        focusedBorderColor = CorvettePalette.ElectricBlueBright,
                        unfocusedBorderColor = CorvettePalette.BorderSubtle,
                        cursorColor = CorvettePalette.AmberGoldLight
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                )

                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (filtered.isEmpty()) {
                        item {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = CorvettePalette.CardBg,
                                border = BorderStroke(1.dp, CorvettePalette.BorderSubtle),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = if (parts.isEmpty()) {
                                        "В базе пока нет ни одной детали."
                                    } else {
                                        "По запросу «$searchQuery» ничего не найдено."
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = CorvettePalette.TextSecondary,
                                    modifier = Modifier.padding(16.dp)
                                )
                            }
                        }
                    } else {
                        items(filtered, key = { it.id }) { part ->
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(14.dp),
                                color = CorvettePalette.CardBg,
                                border = BorderStroke(1.dp, CorvettePalette.BorderSubtle)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text(
                                            text = part.name,
                                            color = CorvettePalette.TextPrimary,
                                            fontWeight = FontWeight.Bold,
                                            style = MaterialTheme.typography.titleSmall,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                            Text(
                                                text = "Шт: ${formatCleanDouble(part.pieceTimeMin)} мин",
                                                color = CorvettePalette.ElectricBlueBright,
                                                fontWeight = FontWeight.SemiBold,
                                                style = MaterialTheme.typography.bodySmall
                                            )
                                            Text(
                                                text = "Нал: ${formatCleanDouble(part.setupTimeMin)} мин",
                                                color = CorvettePalette.AmberGoldLight,
                                                fontWeight = FontWeight.SemiBold,
                                                style = MaterialTheme.typography.bodySmall
                                            )
                                        }
                                    }

                                    if (canEdit) {
                                        IconButton(onClick = { onEditPart(part) }) {
                                            Icon(
                                                imageVector = Icons.Default.Edit,
                                                contentDescription = "Редактировать",
                                                tint = CorvettePalette.AmberGold
                                            )
                                        }
                                        IconButton(onClick = { onDeletePart(part) }) {
                                            Icon(
                                                imageVector = Icons.Default.Delete,
                                                contentDescription = "Удалить",
                                                tint = CorvettePalette.BadgeRed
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
    }
}

@Composable
internal fun StoppageTimeDialog(
    theme: AppThemePreset,
    title: String,
    initialLink: Int,
    initialDate: String,
    onDismiss: () -> Unit,
    onAddToCurrentShift: (linkNum: Int, dateStr: String, hrs: Int, mins: Int, note: String) -> Unit,
    onSaveImmediately: ((linkNum: Int, dateStr: String, hrs: Int, mins: Int, note: String) -> Unit)? = null
) {
    var linkNum by remember { mutableIntStateOf(initialLink.coerceIn(1, 4)) }
    var dateStr by remember { mutableStateOf(initialDate) }
    var hoursText by remember { mutableStateOf("0") }
    var minutesText by remember { mutableStateOf("30") }
    var noteText by remember { mutableStateOf("") }

    val hrs = hoursText.filter { it.isDigit() }.toIntOrNull() ?: 0
    val mins = minutesText.filter { it.isDigit() }.toIntOrNull() ?: 0
    val isValid = (hrs * 60 + mins) > 0

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CorvettePalette.CardBg,
        shape = RoundedCornerShape(20.dp),
        title = {
            Text(
                text = title,
                color = CorvettePalette.AmberGoldLight,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = linkNum.toString(),
                        onValueChange = { raw ->
                            val parsed = raw.filter { it.isDigit() }.toIntOrNull()
                            if (parsed != null && parsed in 1..4) linkNum = parsed
                        },
                        label = { Text("Звено (1–4)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = dateStr,
                        onValueChange = { dateStr = it },
                        label = { Text("Дата") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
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
                    label = { Text("Причина / примечание") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (onSaveImmediately != null) {
                    Button(
                        enabled = isValid,
                        colors = ButtonDefaults.buttonColors(containerColor = CorvettePalette.AmberGold),
                        onClick = { onSaveImmediately(linkNum, dateStr.trim(), hrs, mins, noteText.trim()) }
                    ) {
                        Text("Записать", color = Color.Black, fontWeight = FontWeight.Bold)
                    }
                }
                Button(
                    enabled = isValid,
                    colors = ButtonDefaults.buttonColors(containerColor = CorvettePalette.ElectricBlueBright),
                    onClick = { onAddToCurrentShift(linkNum, dateStr.trim(), hrs, mins, noteText.trim()) }
                ) {
                    Text("В смену", color = Color.White, fontWeight = FontWeight.Bold)
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Отмена", color = CorvettePalette.TextSecondary)
            }
        }
    )
}

@Composable
internal fun EditShiftEntryDialog(
    theme: AppThemePreset,
    entry: ShiftEntry,
    savedParts: List<PartEntity>,
    onDismiss: () -> Unit,
    onSave: (ShiftEntry) -> Unit
) {
    var dateText by remember(entry) { mutableStateOf(entry.dateLabel) }
    var linkText by remember(entry) { mutableStateOf(entry.linkNumber.toString()) }
    var hoursText by remember(entry) { mutableStateOf(formatCleanDouble(entry.shiftHours)) }
    var summaryText by remember(entry) { mutableStateOf(entry.itemsSummary) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CorvettePalette.CardBg,
        shape = RoundedCornerShape(20.dp),
        title = {
            Text(
                text = "Редактировать смену",
                color = CorvettePalette.TextPrimary,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = dateText,
                        onValueChange = { dateText = it },
                        label = { Text("Дата") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = linkText,
                        onValueChange = { linkText = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Звено (1–4)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                OutlinedTextField(
                    value = hoursText,
                    onValueChange = { hoursText = it },
                    label = { Text("Часы смены") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = summaryText,
                    onValueChange = { summaryText = it },
                    label = { Text("Состав / описание смены") },
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                colors = ButtonDefaults.buttonColors(containerColor = CorvettePalette.ElectricBlueBright),
                onClick = {
                    val parsedLink = (linkText.toIntOrNull() ?: entry.linkNumber).coerceIn(1, 4)
                    val parsedHours = hoursText.replace(',', '.').toDoubleOrNull() ?: entry.shiftHours
                    val cleanSummary = summaryText.trim().ifEmpty { entry.itemsSummary }
                    onSave(
                        entry.copy(
                            dateLabel = dateText.trim().ifEmpty { entry.dateLabel },
                            linkNumber = parsedLink,
                            shiftHours = parsedHours.coerceAtLeast(0.0),
                            itemsSummary = cleanSummary
                        )
                    )
                }
            ) {
                Text("Сохранить", color = Color.White, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Отмена", color = CorvettePalette.TextSecondary)
            }
        }
    )
}