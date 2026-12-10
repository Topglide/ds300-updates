package com.example.cncreport

import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

data class OvertimeEntry(
    val id: String,
    val monthKey: String,
    val dateLabel: String,
    val hours: Double,
    val note: String = ""
)

object OvertimeStorage {
    private const val PREFS_NAME = "cnc_overtime_prefs"
    private const val KEY_SALARY = "saved_salary_rub"
    private const val KEY_ENTRIES = "overtime_entries_json"

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun loadSalary(context: Context, defaultValue: Double = 60000.0): Double {
        val raw = prefs(context).getString(KEY_SALARY, null) ?: return defaultValue
        return raw.replace(',', '.').toDoubleOrNull()?.coerceAtLeast(0.0) ?: defaultValue
    }

    fun saveSalary(context: Context, salary: Double) {
        prefs(context).edit().putString(KEY_SALARY, salary.toString()).commit()
    }

    fun loadEntries(context: Context): List<OvertimeEntry> {
        val rawJson = prefs(context).getString(KEY_ENTRIES, null) ?: return emptyList()
        return try {
            val array = JSONArray(rawJson)
            buildList {
                for (i in 0 until array.length()) {
                    val obj = array.getJSONObject(i)
                    add(
                        OvertimeEntry(
                            id = obj.optString("id"),
                            monthKey = obj.optString("monthKey"),
                            dateLabel = obj.optString("dateLabel"),
                            hours = obj.optDouble("hours", 0.0),
                            note = obj.optString("note", "")
                        )
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun saveEntries(context: Context, entries: List<OvertimeEntry>) {
        val array = JSONArray()
        entries.forEach { entry ->
            val obj = JSONObject().apply {
                put("id", entry.id)
                put("monthKey", entry.monthKey)
                put("dateLabel", entry.dateLabel)
                put("hours", entry.hours)
                put("note", entry.note)
            }
            array.put(obj)
        }
        prefs(context).edit().putString(KEY_ENTRIES, array.toString()).commit()
    }
}

fun calculateDoubleOvertimeHourlyRate(salary: Double): Double {
    if (salary <= 0.0) return 0.0
    val shiftRate = salary / 15.0
    val baseHourRate = shiftRate / 11.25
    return baseHourRate * 2.0
}

@Composable
private fun overtimeFieldColors() = OutlinedTextFieldDefaults.colors(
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
fun OvertimeDialog(
    theme: AppThemePreset,
    currentMonthKey: String,
    currentMonthTitle: String,
    defaultDateLabel: String,
    showBackToBonus: Boolean = false,
    onBackToBonus: () -> Unit = {},
    onDismiss: () -> Unit
) {
    val context = LocalContext.current

    val savedSalary = remember { OvertimeStorage.loadSalary(context) }
    var salaryText by rememberSaveable {
        mutableStateOf(
            if (savedSalary % 1.0 == 0.0) savedSalary.toInt().toString() else savedSalary.toString()
        )
    }

    val allEntries = remember {
        mutableStateListOf<OvertimeEntry>().apply {
            addAll(OvertimeStorage.loadEntries(context))
        }
    }

    var dateInput by rememberSaveable { mutableStateOf(defaultDateLabel) }
    var hoursInput by rememberSaveable { mutableStateOf("") }
    var noteInput by rememberSaveable { mutableStateOf("") }

    val parsedSalary = salaryText.replace(',', '.').trim().toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
    val doubleHourRate = calculateDoubleOvertimeHourlyRate(parsedSalary)
    val baseHourRate = doubleHourRate / 2.0

    val monthEntries = remember(allEntries.toList(), currentMonthKey) {
        allEntries.filter { it.monthKey == currentMonthKey }
    }
    val totalMonthHours = monthEntries.sumOf { it.hours }
    val totalMonthPay = totalMonthHours * doubleHourRate

    val parsedNewHours = hoursInput.replace(',', '.').trim().toDoubleOrNull() ?: 0.0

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
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    IconButton(
                        onClick = if (showBackToBonus) onBackToBonus else onDismiss,
                        modifier = Modifier.size(40.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Назад",
                            tint = CorvettePalette.ElectricBlueBright
                        )
                    }
                    Text(
                        text = "Подработки • $currentMonthTitle",
                        color = CorvettePalette.TextPrimary,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 18.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = onDismiss) {
                        Text(
                            text = "Готово",
                            color = CorvettePalette.AmberGoldLight,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = salaryText,
                        onValueChange = { raw ->
                            val cleaned = raw.filter { it.isDigit() || it == '.' || it == ',' }
                            salaryText = cleaned
                            val num = cleaned.replace(',', '.').trim().toDoubleOrNull()
                            if (num != null && num >= 0.0) {
                                OvertimeStorage.saveSalary(context, num)
                            }
                        },
                        label = { Text("Оклад (₽) — сохраняется") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = overtimeFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        color = CorvettePalette.CardBg,
                        border = BorderStroke(1.dp, CorvettePalette.BorderSubtle)
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "Обычный час: ${String.format(Locale.US, "%.2f", baseHourRate)} ₽ (оклад / 15 / 11.25)",
                                color = CorvettePalette.TextSecondary,
                                fontSize = 12.sp
                            )
                            Text(
                                text = "Час подработки (×2): ${String.format(Locale.US, "%.2f", doubleHourRate)} ₽",
                                color = CorvettePalette.AmberGoldLight,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp
                            )
                        }
                    }

                    HorizontalDivider(color = CorvettePalette.DividerSubtle)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = dateInput,
                            onValueChange = { dateInput = it },
                            label = { Text("Дата") },
                            placeholder = { Text(defaultDateLabel) },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            colors = overtimeFieldColors(),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = hoursInput,
                            onValueChange = { raw ->
                                hoursInput = raw.filter { it.isDigit() || it == '.' || it == ',' }
                            },
                            label = { Text("Часы") },
                            placeholder = { Text("4.0") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            colors = overtimeFieldColors(),
                            modifier = Modifier.weight(1f)
                        )
                    }

                    OutlinedTextField(
                        value = noteInput,
                        onValueChange = { noteInput = it },
                        label = { Text("Комментарий (выходной, за кого и т.д.)") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = overtimeFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Button(
                        colors = ButtonDefaults.buttonColors(
                            containerColor = CorvettePalette.AmberGold,
                            contentColor = Color.Black,
                            disabledContainerColor = CorvettePalette.CardBgElevated,
                            disabledContentColor = CorvettePalette.TextMuted
                        ),
                        shape = RoundedCornerShape(14.dp),
                        enabled = parsedNewHours > 0.0,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp),
                        onClick = {
                            val entry = OvertimeEntry(
                                id = "${System.currentTimeMillis()}_${allEntries.size}",
                                monthKey = currentMonthKey,
                                dateLabel = dateInput.trim().ifEmpty { defaultDateLabel },
                                hours = parsedNewHours,
                                note = noteInput.trim()
                            )
                            allEntries.add(0, entry)
                            OvertimeStorage.saveEntries(context, allEntries)
                            hoursInput = ""
                            noteInput = ""
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = null,
                            tint = Color.Black
                        )
                        Text(
                            text = "Добавить подработку",
                            color = Color.Black,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(start = 6.dp)
                        )
                    }

                    if (monthEntries.isNotEmpty()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 260.dp)
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            monthEntries.forEach { item ->
                                val itemSum = item.hours * doubleHourRate
                                Surface(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(12.dp),
                                    color = CorvettePalette.CardBg,
                                    border = BorderStroke(1.dp, CorvettePalette.BorderSubtle)
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(start = 10.dp, top = 6.dp, bottom = 6.dp, end = 4.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "${item.dateLabel} • ${String.format(Locale.US, "%.2f", item.hours).trimEnd('0').trimEnd('.')} ч = ${String.format(Locale.US, "%.0f", itemSum)} ₽",
                                                color = CorvettePalette.TextPrimary,
                                                fontWeight = FontWeight.SemiBold,
                                                style = MaterialTheme.typography.bodySmall
                                            )
                                            if (item.note.isNotBlank()) {
                                                Text(
                                                    text = item.note,
                                                    color = CorvettePalette.TextSecondary,
                                                    style = MaterialTheme.typography.labelSmall
                                                )
                                            }
                                        }
                                        IconButton(
                                            onClick = {
                                                allEntries.removeAll { it.id == item.id }
                                                OvertimeStorage.saveEntries(context, allEntries)
                                            }
                                        ) {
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

                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        color = CorvettePalette.AmberCardBg,
                        border = BorderStroke(1.dp, CorvettePalette.AmberGoldDark)
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Часов за месяц:", color = CorvettePalette.TextSecondary, style = MaterialTheme.typography.bodySmall)
                                Text(
                                    text = "${String.format(Locale.US, "%.2f", totalMonthHours).trimEnd('0').trimEnd('.')} ч",
                                    color = CorvettePalette.TextPrimary,
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("К доплате (×2):", color = CorvettePalette.TextPrimary, fontWeight = FontWeight.Bold)
                                Text(
                                    text = "${String.format(Locale.US, "%.0f", totalMonthPay)} ₽",
                                    color = CorvettePalette.AmberGoldLight,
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