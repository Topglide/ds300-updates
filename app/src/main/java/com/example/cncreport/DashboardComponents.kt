package com.example.cncreport

import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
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
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

private const val PREFS_BONUS_NAME = "bonus_calculator_prefs"
private const val KEY_SHOP_BONUS_PCT = "shop_bonus_pct"
private const val KEY_BRIGADE_FIXED_PCT = "brigade_fixed_pct"
private const val KEY_BRIGADE_OVER_PCT = "brigade_over_pct"

private fun parseBonusNumber(raw: String): Double =
    raw.replace(',', '.').trim().toDoubleOrNull() ?: 0.0

private fun sanitizeBonusDecimal(raw: String): String {
    val sb = StringBuilder()
    var hasDot = false
    for (ch in raw) {
        when {
            ch.isDigit() -> sb.append(ch)
            (ch == '.' || ch == ',') && !hasDot -> {
                sb.append(ch)
                hasDot = true
            }
        }
    }
    return sb.toString()
}

private fun formatRub(amount: Double): String =
    "${amount.roundToInt()} ₽"

private fun formatHoursCompact(hours: Double): String =
    String.format(Locale.US, "%.2f", hours).trimEnd('0').trimEnd('.')

@Composable
private fun corvetteFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedTextColor = CorvettePalette.TextPrimary,
    unfocusedTextColor = CorvettePalette.TextPrimary,
    focusedContainerColor = CorvettePalette.CardBg,
    unfocusedContainerColor = CorvettePalette.CardBg,
    focusedBorderColor = CorvettePalette.ElectricBlueBright,
    unfocusedBorderColor = CorvettePalette.BorderSubtle,
    focusedLabelColor = CorvettePalette.ElectricBlueBright,
    unfocusedLabelColor = CorvettePalette.TextSecondary,
    cursorColor = CorvettePalette.AmberGoldLight
)

@Composable
private fun ChatAuthorMetaRow(
    author: String,
    linkNumber: Int,
    dateTimeText: String,
    authorFontSize: TextUnit = 16.sp,
    modifier: Modifier = Modifier
) {
    val cleanAuthor = author.trim().ifBlank { "Участник" }
    val isBrigadierAuthor = cleanAuthor.equals("Бригадир", ignoreCase = true)
    val authorColor = if (isBrigadierAuthor) {
        CorvettePalette.AmberGoldLight
    } else {
        CorvettePalette.ElectricBlueBright
    }

    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = cleanAuthor,
            fontSize = authorFontSize,
            fontWeight = FontWeight.ExtraBold,
            color = authorColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )

        if (linkNumber in 1..4) {
            Text(
                text = "• $linkNumber зв",
                style = MaterialTheme.typography.labelMedium,
                color = CorvettePalette.TextSecondary,
                maxLines = 1
            )
        }

        if (dateTimeText.isNotBlank()) {
            Text(
                text = "• $dateTimeText",
                style = MaterialTheme.typography.labelMedium,
                color = CorvettePalette.TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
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
    val clipboard = LocalClipboardManager.current
    val prefs = remember { context.getSharedPreferences(PREFS_BONUS_NAME, Context.MODE_PRIVATE) }

    val savedSalary = remember { OvertimeStorage.loadSalary(context, 60000.0) }
    var salaryText by rememberSaveable {
        mutableStateOf(
            if (savedSalary % 1.0 == 0.0) savedSalary.toInt().toString() else savedSalary.toString()
        )
    }
    var shopPctText by rememberSaveable {
        mutableStateOf(prefs.getString(KEY_SHOP_BONUS_PCT, "30") ?: "30")
    }
    var brigadeFixedPctText by rememberSaveable {
        mutableStateOf(prefs.getString(KEY_BRIGADE_FIXED_PCT, "25") ?: "25")
    }
    var brigadeOverPctText by rememberSaveable {
        mutableStateOf(prefs.getString(KEY_BRIGADE_OVER_PCT, "10") ?: "10")
    }

    val salary = parseBonusNumber(salaryText).coerceAtLeast(0.0)

    fun savePrefs() {
        OvertimeStorage.saveSalary(context, salary)
        prefs.edit()
            .putString(KEY_SHOP_BONUS_PCT, shopPctText.trim())
            .putString(KEY_BRIGADE_FIXED_PCT, brigadeFixedPctText.trim())
            .putString(KEY_BRIGADE_OVER_PCT, brigadeOverPctText.trim())
            .apply()
    }

    val shopPct = parseBonusNumber(shopPctText).coerceAtLeast(0.0)
    val brigadeFixedPct = parseBonusNumber(brigadeFixedPctText).coerceAtLeast(0.0)
    val brigadeOverPct = parseBonusNumber(brigadeOverPctText).coerceAtLeast(0.0)

    val shopBonusRub = salary * (shopPct / 100.0)
    val brigadeFixedRub = salary * (brigadeFixedPct / 100.0)
    val overPlanPct = if (overPlanPercent > 0) overPlanPercent else (monthPlanPercent - 100).coerceAtLeast(0)
    val effectiveOverPct = if (overPlanPct > 0) brigadeOverPct else 0.0
    val brigadeOverRub = salary * (effectiveOverPct / 100.0)

    val monthOvertimeEntries = remember(currentMonthKey, salaryText) {
        OvertimeStorage.loadEntries(context).filter { it.monthKey == currentMonthKey }
    }
    val overtimeHours = remember(monthOvertimeEntries) {
        monthOvertimeEntries.sumOf { it.hours }
    }
    val doubleHourRate = remember(salary) {
        calculateDoubleOvertimeHourlyRate(salary)
    }
    val overtimeRub = remember(overtimeHours, doubleHourRate) {
        overtimeHours * doubleHourRate
    }

    val totalBonusRub = shopBonusRub + brigadeFixedRub + brigadeOverRub
    val totalIncomeRub = salary + totalBonusRub + overtimeRub

    Dialog(
        onDismissRequest = {
            savePrefs()
            onDismiss()
        },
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
                        IconButton(
                            onClick = {
                                savePrefs()
                                onDismiss()
                            }
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Назад",
                                tint = CorvettePalette.ElectricBlueBright
                            )
                        }
                        Text(
                            text = "Расчёт премии",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = CorvettePalette.TextPrimary
                        )
                    }

                    TextButton(
                        onClick = {
                            savePrefs()
                            onDismiss()
                        }
                    ) {
                        Text(
                            text = "Готово",
                            color = CorvettePalette.AmberGoldLight,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                HorizontalDivider(color = CorvettePalette.BorderSubtle)

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        color = CorvettePalette.CardBgElevated,
                        border = BorderStroke(1.dp, CorvettePalette.ElectricBlueBright.copy(alpha = 0.55f))
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Сводка • $currentMonthTitle",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = CorvettePalette.TextPrimary
                                )
                                Text(
                                    text = formatRub(totalIncomeRub),
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = CorvettePalette.AmberGoldLight
                                )
                            }

                            Text(
                                text = "Подработок: ${formatRub(overtimeRub)} (${formatHoursCompact(overtimeHours)} ч) • Ставка ×2: ${formatRub(doubleHourRate)}/ч",
                                style = MaterialTheme.typography.bodySmall,
                                color = CorvettePalette.TextSecondary
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                TextButton(
                                    onClick = {
                                        val summary = buildString {
                                            appendLine("Расчёт премии ($currentMonthTitle)")
                                            appendLine("Оклад: ${formatRub(salary)}")
                                            appendLine("Цеховая (${shopPctText.ifBlank { "0" }}%): ${formatRub(shopBonusRub)}")
                                            appendLine("Фиксированная (${brigadeFixedPctText.ifBlank { "0" }}%): ${formatRub(brigadeFixedRub)}")
                                            appendLine("Бригадная сверх плана ($effectiveOverPct%): ${formatRub(brigadeOverRub)}")
                                            appendLine("Подработки (${formatHoursCompact(overtimeHours)} ч ×2): ${formatRub(overtimeRub)}")
                                            appendLine("Премии всего: ${formatRub(totalBonusRub)}")
                                            appendLine("Итого доход: ${formatRub(totalIncomeRub)}")
                                        }.trim()
                                        clipboard.setText(AnnotatedString(summary))
                                        Toast.makeText(context, "Сводка скопирована", Toast.LENGTH_SHORT).show()
                                    },
                                    contentPadding = PaddingValues(horizontal = 0.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = "Копировать сводку",
                                        color = CorvettePalette.AmberGoldLight,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 13.sp
                                    )
                                }

                                TextButton(
                                    onClick = {
                                        savePrefs()
                                        onOpenOvertime()
                                    },
                                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = "Открыть подработки →",
                                        color = CorvettePalette.ElectricBlueBright,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 13.sp
                                    )
                                }
                            }
                        }
                    }

                    OutlinedTextField(
                        value = salaryText,
                        onValueChange = { raw ->
                            val cleaned = sanitizeBonusDecimal(raw)
                            salaryText = cleaned
                            val parsed = parseBonusNumber(cleaned).coerceAtLeast(0.0)
                            OvertimeStorage.saveSalary(context, parsed)
                        },
                        label = { Text("Оклад (₽)") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = corvetteFieldColors(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = shopPctText,
                        onValueChange = {
                            shopPctText = sanitizeBonusDecimal(it)
                            prefs.edit().putString(KEY_SHOP_BONUS_PCT, shopPctText.trim()).apply()
                        },
                        label = { Text("Цеховая премия (%)") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = corvetteFieldColors(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth()
                    )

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
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Бригадная премия",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = CorvettePalette.TextPrimary
                                )
                                Text(
                                    text = "План: $monthPlanPercent%",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = CorvettePalette.ElectricBlueBright
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                OutlinedTextField(
                                    value = brigadeFixedPctText,
                                    onValueChange = {
                                        brigadeFixedPctText = sanitizeBonusDecimal(it)
                                        prefs.edit().putString(KEY_BRIGADE_FIXED_PCT, brigadeFixedPctText.trim()).apply()
                                    },
                                    label = { Text("Фикс. (%)") },
                                    singleLine = true,
                                    shape = RoundedCornerShape(14.dp),
                                    colors = corvetteFieldColors(),
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = brigadeOverPctText,
                                    onValueChange = {
                                        brigadeOverPctText = sanitizeBonusDecimal(it)
                                        prefs.edit().putString(KEY_BRIGADE_OVER_PCT, brigadeOverPctText.trim()).apply()
                                    },
                                    label = { Text("Сверх 100% (%)") },
                                    singleLine = true,
                                    shape = RoundedCornerShape(14.dp),
                                    colors = corvetteFieldColors(),
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }

                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        color = CorvettePalette.CardBg,
                        border = BorderStroke(1.dp, CorvettePalette.BorderSubtle)
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            BonusBreakdownLine(
                                label = "Цеховая (${shopPctText.ifBlank { "0" }}%):",
                                value = formatRub(shopBonusRub),
                                valueColor = CorvettePalette.TextPrimary
                            )
                            BonusBreakdownLine(
                                label = "Фиксированная (${brigadeFixedPctText.ifBlank { "0" }}%):",
                                value = formatRub(brigadeFixedRub),
                                valueColor = CorvettePalette.TextPrimary
                            )
                            BonusBreakdownLine(
                                label = "Бригадная сверх плана ($overPlanPct%):",
                                value = formatRub(brigadeOverRub),
                                valueColor = CorvettePalette.TextPrimary
                            )
                            BonusBreakdownLine(
                                label = "Подработки ($currentMonthTitle, ${formatHoursCompact(overtimeHours)} ч):",
                                value = formatRub(overtimeRub),
                                valueColor = CorvettePalette.ElectricBlueBright
                            )

                            HorizontalDivider(
                                color = CorvettePalette.DividerSubtle,
                                modifier = Modifier.padding(vertical = 4.dp)
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Премии всего:",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = CorvettePalette.TextPrimary
                                )
                                Text(
                                    text = formatRub(totalBonusRub),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = CorvettePalette.AmberGoldLight
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Доход:",
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = CorvettePalette.TextPrimary
                                )
                                Text(
                                    text = formatRub(totalIncomeRub),
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = CorvettePalette.EmeraldGreen
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BonusBreakdownLine(
    label: String,
    value: String,
    valueColor: Color
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = CorvettePalette.TextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Bold,
            color = valueColor
        )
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
    onSendComment: (author: String, linkNumber: Int, text: String, parentId: String) -> Unit,
    onToggleResolved: (BrigadeComment) -> Unit,
    onDeleteComment: (BrigadeComment) -> Unit
) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("brigade_chat_prefs", Context.MODE_PRIVATE) }

    var authorName by rememberSaveable {
        mutableStateOf(prefs.getString("author_name", defaultAuthor).orEmpty().ifBlank { defaultAuthor })
    }
    var selectedLink by rememberSaveable { mutableIntStateOf(0) }
    var messageText by rememberSaveable { mutableStateOf("") }
    var replyingTo by remember { mutableStateOf<BrigadeComment?>(null) }

    val topLevelComments = remember(comments) {
        comments.filter { it.parentId.isBlank() }
    }
    val repliesByParent = remember(comments) {
        comments.filter { it.parentId.isNotBlank() }.groupBy { it.parentId }
    }

    fun formatStamp(ts: Long): String {
        if (ts <= 0L) return ""
        return SimpleDateFormat("dd.MM HH:mm", Locale.getDefault()).format(Date(ts))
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
                    .imePadding()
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
                                text = "Чат бригады",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = CorvettePalette.TextPrimary
                            )
                            Text(
                                text = "$monthTitle • Сообщений: ${comments.size}",
                                style = MaterialTheme.typography.labelMedium,
                                color = CorvettePalette.TextSecondary
                            )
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

                HorizontalDivider(color = CorvettePalette.BorderSubtle)

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = authorName,
                        onValueChange = {
                            authorName = it
                            prefs.edit().putString("author_name", it).apply()
                        },
                        label = { Text("Имя / подпись") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = corvetteFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        val chipColors = FilterChipDefaults.filterChipColors(
                            containerColor = CorvettePalette.CardBg,
                            labelColor = CorvettePalette.TextPrimary,
                            selectedContainerColor = CorvettePalette.ElectricBlueBright,
                            selectedLabelColor = Color.White
                        )
                        val chipBorder = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = false,
                            borderColor = CorvettePalette.BorderSubtle,
                            selectedBorderColor = CorvettePalette.ElectricBlueBright
                        )
                        FilterChip(
                            selected = selectedLink == 0,
                            onClick = { selectedLink = 0 },
                            colors = chipColors,
                            border = chipBorder,
                            modifier = Modifier.weight(1f),
                            label = { Text("Общ", maxLines = 1, fontSize = 12.sp) }
                        )
                        (1..4).forEach { ln ->
                            FilterChip(
                                selected = selectedLink == ln,
                                onClick = { selectedLink = ln },
                                colors = chipColors,
                                border = chipBorder,
                                modifier = Modifier.weight(1f),
                                label = { Text("$ln зв", maxLines = 1, fontSize = 12.sp) }
                            )
                        }
                    }
                }

                HorizontalDivider(color = CorvettePalette.BorderSubtle)

                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentPadding = PaddingValues(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (topLevelComments.isEmpty()) {
                        item {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = CorvettePalette.CardBg,
                                border = BorderStroke(1.dp, CorvettePalette.BorderSubtle),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "Пока сообщений нет. Напишите заметку или вопрос по смене.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = CorvettePalette.TextSecondary,
                                    modifier = Modifier.padding(16.dp)
                                )
                            }
                        }
                    } else {
                        items(topLevelComments, key = { it.id }) { comment ->
                            val replies = repliesByParent[comment.id].orEmpty()
                            val stamp = formatStamp(comment.createdAt)

                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = CorvettePalette.CardBg,
                                border = BorderStroke(
                                    1.dp,
                                    if (comment.resolved) {
                                        CorvettePalette.EmeraldGreen.copy(alpha = 0.5f)
                                    } else {
                                        CorvettePalette.BorderSubtle
                                    }
                                ),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        ChatAuthorMetaRow(
                                            author = comment.author,
                                            linkNumber = comment.linkNumber,
                                            dateTimeText = stamp,
                                            authorFontSize = 16.sp,
                                            modifier = Modifier.weight(1f)
                                        )

                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            IconButton(
                                                onClick = { onToggleResolved(comment) },
                                                modifier = Modifier.size(32.dp)
                                            ) {
                                                Icon(
                                                    imageVector = if (comment.resolved) {
                                                        Icons.Default.CheckCircle
                                                    } else {
                                                        Icons.Default.RadioButtonUnchecked
                                                    },
                                                    contentDescription = "Отметить выполненным",
                                                    tint = if (comment.resolved) {
                                                        CorvettePalette.EmeraldGreen
                                                    } else {
                                                        CorvettePalette.TextSecondary
                                                    },
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }

                                            IconButton(
                                                onClick = { replyingTo = comment },
                                                modifier = Modifier.size(32.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.AutoMirrored.Filled.Reply,
                                                    contentDescription = "Ответить",
                                                    tint = CorvettePalette.AmberGoldLight,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }

                                            if (isBrigadierMode) {
                                                IconButton(
                                                    onClick = { onDeleteComment(comment) },
                                                    modifier = Modifier.size(32.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Default.Delete,
                                                        contentDescription = "Удалить",
                                                        tint = CorvettePalette.BadgeRed,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    Text(
                                        text = comment.text,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = CorvettePalette.TextPrimary
                                    )

                                    if (replies.isNotEmpty()) {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(start = 18.dp, top = 4.dp),
                                            verticalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            replies.forEach { reply ->
                                                val replyStamp = formatStamp(reply.createdAt)
                                                Surface(
                                                    shape = RoundedCornerShape(12.dp),
                                                    color = CorvettePalette.CardBgElevated,
                                                    border = BorderStroke(1.dp, CorvettePalette.BorderSubtle),
                                                    modifier = Modifier.fillMaxWidth()
                                                ) {
                                                    Column(
                                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                                        verticalArrangement = Arrangement.spacedBy(3.dp)
                                                    ) {
                                                        ChatAuthorMetaRow(
                                                            author = reply.author,
                                                            linkNumber = reply.linkNumber,
                                                            dateTimeText = replyStamp,
                                                            authorFontSize = 14.sp
                                                        )
                                                        Text(
                                                            text = reply.text,
                                                            style = MaterialTheme.typography.bodyMedium,
                                                            color = CorvettePalette.TextPrimary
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

                replyingTo?.let { target ->
                    Surface(
                        color = CorvettePalette.CardBgElevated,
                        border = BorderStroke(1.dp, CorvettePalette.BorderSubtle),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 4.dp),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Ответ для ${target.author.ifBlank { "Участник" }}: ${target.text}",
                                style = MaterialTheme.typography.labelMedium,
                                color = CorvettePalette.AmberGoldLight,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = { replyingTo = null },
                                modifier = Modifier.size(24.dp)
                            ) {
                                Icon(
                                    Icons.Default.Close,
                                    contentDescription = "Отменить ответ",
                                    tint = CorvettePalette.TextSecondary,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(CorvettePalette.CardBg)
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = messageText,
                        onValueChange = { messageText = it },
                        placeholder = {
                            Text(
                                if (replyingTo != null) "Написать ответ..." else "Сообщение бригаде...",
                                color = CorvettePalette.TextMuted
                            )
                        },
                        maxLines = 3,
                        shape = RoundedCornerShape(14.dp),
                        colors = corvetteFieldColors(),
                        modifier = Modifier.weight(1f)
                    )

                    Surface(
                        onClick = {
                            val cleanText = messageText.trim()
                            if (cleanText.isNotEmpty()) {
                                val cleanAuthor = authorName.trim().ifEmpty { defaultAuthor }
                                onSendComment(
                                    cleanAuthor,
                                    selectedLink,
                                    cleanText,
                                    replyingTo?.id.orEmpty()
                                )
                                messageText = ""
                                replyingTo = null
                            }
                        },
                        shape = RoundedCornerShape(14.dp),
                        color = if (messageText.isNotBlank()) {
                            CorvettePalette.ElectricBlueBright
                        } else {
                            CorvettePalette.CardBgElevated
                        },
                        modifier = Modifier.size(50.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Send,
                                contentDescription = "Отправить",
                                tint = if (messageText.isNotBlank()) Color.White else CorvettePalette.TextMuted
                            )
                        }
                    }
                }
            }
        }
    }
}