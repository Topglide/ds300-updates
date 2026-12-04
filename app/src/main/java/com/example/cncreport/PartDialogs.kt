package com.example.cncreport

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp

private fun sanitizeDecimalField(raw: String): String {
    val sb = StringBuilder()
    var hasSep = false
    for (ch in raw) {
        when {
            ch.isDigit() -> sb.append(ch)
            (ch == '.' || ch == ',') && !hasSep -> {
                sb.append(ch)
                hasSep = true
            }
        }
    }
    return sb.toString()
}

private fun parseDecimalField(raw: String): Double =
    raw.replace(',', '.').trim().toDoubleOrNull() ?: 0.0

@Composable
fun PartEditorDialog(
    initialPart: PartEntity? = null,
    onDismiss: () -> Unit,
    onConfirm: (name: String, pieceMin: Double, setupMin: Double) -> Unit
) {
    var name by remember(initialPart) { mutableStateOf(initialPart?.name ?: "") }
    var pieceMinText by remember(initialPart) {
        mutableStateOf(initialPart?.pieceTimeMin?.toString() ?: "")
    }
    var setupMinText by remember(initialPart) {
        mutableStateOf(initialPart?.setupTimeMin?.toString() ?: "")
    }

    val pieceVal = pieceMinText.replace(',', '.').toDoubleOrNull()
    val setupVal = setupMinText.replace(',', '.').toDoubleOrNull()
    val isValid = name.isNotBlank() && pieceVal != null && pieceVal >= 0.0 && setupVal != null && setupVal >= 0.0

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(if (initialPart == null) "Новая деталь в базу" else "Редактировать деталь")
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Обозначение и наименование") },
                    placeholder = { Text("Напр.: 6А.3.ЗМС1-65*35.00.010 Корпус") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = pieceMinText,
                    onValueChange = { pieceMinText = sanitizeDecimalField(it) },
                    label = { Text("Штучное время (мин)") },
                    placeholder = { Text("Напр.: 228.759") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = setupMinText,
                    onValueChange = { setupMinText = sanitizeDecimalField(it) },
                    label = { Text("Время наладки (мин)") },
                    placeholder = { Text("Напр.: 763") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(name.trim(), pieceVal!!, setupVal!!) },
                enabled = isValid
            ) {
                Text(if (initialPart == null) "Сохранить в базу" else "Сохранить изменения")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Отмена")
            }
        }
    )
}

@Composable
fun PickPartForReportDialog(
    parts: List<PartEntity>,
    canManageBase: Boolean = false,
    onDismiss: () -> Unit,
    onEditInBase: (PartEntity) -> Unit,
    onDeleteFromBase: (PartEntity) -> Unit,
    onAddRow: (part: PartEntity, pieces: Double, setups: Double) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedPart by remember { mutableStateOf<PartEntity?>(null) }
    var piecesText by remember { mutableStateOf("") }
    var setupsText by remember { mutableStateOf("") }

    val filteredParts = remember(parts, searchQuery) {
        if (searchQuery.isBlank()) parts
        else parts.filter { it.name.contains(searchQuery, ignoreCase = true) }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(if (selectedPart == null) "Выберите деталь из базы" else "Количество за смену")
        },
        text = {
            if (selectedPart == null) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 380.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (parts.isEmpty()) {
                        Text(
                            text = "База пока пуста. Нажмите «Новая деталь», чтобы добавить первую позицию.",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    } else {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            label = { Text("Поиск по номеру или названию") },
                            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )

                        LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(filteredParts, key = { it.id }) { part ->
                                Card(
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            piecesText = ""
                                            setupsText = ""
                                            selectedPart = part
                                        }
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(start = 12.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = part.name,
                                                fontWeight = FontWeight.SemiBold,
                                                style = MaterialTheme.typography.bodyMedium
                                            )
                                            Text(
                                                text = "Шт: ${part.pieceTimeMin} мин | Нал: ${part.setupTimeMin} мин",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        if (canManageBase) {
                                            IconButton(onClick = { onEditInBase(part) }) {
                                                Icon(
                                                    Icons.Default.Edit,
                                                    contentDescription = "Редактировать в базе",
                                                    tint = MaterialTheme.colorScheme.primary
                                                )
                                            }
                                            IconButton(onClick = { onDeleteFromBase(part) }) {
                                                Icon(
                                                    Icons.Default.Delete,
                                                    contentDescription = "Удалить из базы",
                                                    tint = MaterialTheme.colorScheme.error
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                val part = selectedPart!!
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = part.name,
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleSmall
                    )
                    Text(
                        text = "Норма: шт. ${part.pieceTimeMin} мин | нал. ${part.setupTimeMin} мин",
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedTextField(
                        value = piecesText,
                        onValueChange = { piecesText = sanitizeDecimalField(it) },
                        label = { Text("Количество деталей (шт)") },
                        placeholder = { Text("0") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = setupsText,
                        onValueChange = { setupsText = sanitizeDecimalField(it) },
                        label = { Text("Количество наладок") },
                        placeholder = { Text("0") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        },
        confirmButton = {
            if (selectedPart != null) {
                val pieces = parseDecimalField(piecesText)
                val setups = parseDecimalField(setupsText)
                Button(
                    onClick = {
                        onAddRow(selectedPart!!, pieces, setups)
                        piecesText = ""
                        setupsText = ""
                        selectedPart = null
                    },
                    enabled = pieces > 0.0 || setups > 0.0
                ) {
                    Text("Добавить в отчёт")
                }
            }
        },
        dismissButton = {
            if (selectedPart != null) {
                TextButton(
                    onClick = {
                        piecesText = ""
                        setupsText = ""
                        selectedPart = null
                    }
                ) {
                    Text("Назад к списку")
                }
            } else {
                TextButton(onClick = onDismiss) {
                    Text("Закрыть")
                }
            }
        }
    )
}