package io.github.ak800i.bodybuildinglog.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import io.github.ak800i.bblog.core.model.Measurement
import io.github.ak800i.bblog.core.model.MeasurementType
import io.github.ak800i.bodybuildinglog.ui.Fmt
import io.github.ak800i.bodybuildinglog.ui.LocalSettings
import io.github.ak800i.bodybuildinglog.ui.Routes
import io.github.ak800i.bodybuildinglog.ui.components.AppTopBar
import io.github.ak800i.bodybuildinglog.ui.components.ChartPoint
import io.github.ak800i.bodybuildinglog.ui.components.ChoiceChips
import io.github.ak800i.bodybuildinglog.ui.components.ConfirmDialog
import io.github.ak800i.bodybuildinglog.ui.components.DateTimePickerDialog
import io.github.ak800i.bodybuildinglog.ui.components.EmptyChart
import io.github.ak800i.bodybuildinglog.ui.components.LineChart
import io.github.ak800i.bodybuildinglog.ui.components.LoadingBox
import io.github.ak800i.bodybuildinglog.ui.components.LocalContainer
import io.github.ak800i.bodybuildinglog.ui.components.SectionCard
import io.github.ak800i.bodybuildinglog.ui.components.Sparkline
import io.github.ak800i.bodybuildinglog.ui.components.StatTile
import io.github.ak800i.bodybuildinglog.ui.components.TileGrid
import kotlinx.coroutines.launch

private fun Measurement.side(left: Boolean): Double? = if (left) valueLeft else value

private fun fmtValue(m: Measurement, unit: String): String =
    if (m.type.paired && m.valueLeft != null) "L ${Fmt.num(m.valueLeft!!)} · R ${Fmt.num(m.value)} $unit" else "${Fmt.num(m.value)} $unit"

@Composable
fun MeasurementsScreen(nav: NavController) {
    val data = rememberData()
    val settings = LocalSettings.current
    var adding by remember { mutableStateOf(false) }
    Scaffold(
        topBar = { AppTopBar("Body measurements") },
        floatingActionButton = {
            ExtendedFloatingActionButton(onClick = { adding = true }, icon = { Icon(Icons.Filled.Add, "Add") }, text = { Text("Add") })
        },
    ) { padding ->
        if (data == null) {
            LoadingBox(Modifier.padding(padding))
            return@Scaffold
        }
        val byType = remember(data.measurements) { data.measurements.groupBy { it.type }.mapValues { (_, l) -> l.sortedBy { it.timestamp } } }
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = padding.calculateTopPadding() + 4.dp, bottom = padding.calculateBottomPadding() + 96.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            val weights = byType[MeasurementType.WEIGHT].orEmpty()
            if (weights.size >= 2) item {
                SectionCard(title = "Body weight", subtitle = "Tap for details", modifier = Modifier.clickable { nav.navigate(Routes.measurement(MeasurementType.WEIGHT.name)) }) {
                    LineChart(
                        weights.takeLast(60).map { ChartPoint(it.timestamp.toDouble(), it.value, Fmt.dateMed(it.timestamp)) },
                        height = 150.dp, yFormat = { Fmt.num(Math.round(it * 10) / 10.0) }, xFormat = { Fmt.dateShort(it.toLong()) },
                        selectedText = { "${it.label}: ${Fmt.num(it.y)} ${MeasurementType.WEIGHT.unit(settings)}" },
                    )
                }
            }
            if (data.measurements.isEmpty()) item {
                Text(
                    "Track body weight, body fat and circumferences over time. Tap Add to record your first measurement.",
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 8.dp),
                )
            }
            items(MeasurementType.entries, key = { it.name }) { type ->
                val list = byType[type].orEmpty()
                val last = list.lastOrNull()
                val prev = list.getOrNull(list.size - 2)
                val unit = type.unit(settings)
                SectionCard(
                    Modifier.clickable { nav.navigate(Routes.measurement(type.name)) },
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(type.label, style = MaterialTheme.typography.titleMedium)
                            Text(
                                last?.let { "${Fmt.dateMed(it.timestamp)} · ${list.size} entr${if (list.size == 1) "y" else "ies"}" } ?: "No entries",
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (list.size >= 2) {
                            Sparkline(list.takeLast(20).map { it.value }, Modifier.width(60.dp).height(26.dp))
                            Spacer(Modifier.width(12.dp))
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(last?.let { fmtValue(it, unit) } ?: "—", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            if (last != null && prev != null) {
                                Text(Fmt.delta(Math.round((last.value - prev.value) * 10) / 10.0, " $unit"), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }
    }
    if (adding) MeasurementDialog(null, null, onDismiss = { adding = false })
}

@Composable
fun MeasurementDetailScreen(nav: NavController, typeName: String) {
    val type = MeasurementType.entries.firstOrNull { it.name == typeName } ?: MeasurementType.WEIGHT
    val data = rememberData()
    val settings = LocalSettings.current
    val unit = type.unit(settings)
    var editing by remember { mutableStateOf<Measurement?>(null) }
    var adding by remember { mutableStateOf(false) }
    var period by rememberSaveable { mutableStateOf(Period.ALL) }
    var left by rememberSaveable { mutableStateOf(false) }
    Scaffold(
        topBar = { AppTopBar(type.label, onBack = { nav.popBackStack() }, subtitle = unit) },
        floatingActionButton = {
            ExtendedFloatingActionButton(onClick = { adding = true }, icon = { Icon(Icons.Filled.Add, "Add") }, text = { Text("Add") })
        },
    ) { padding ->
        if (data == null) {
            LoadingBox(Modifier.padding(padding))
            return@Scaffold
        }
        val all = remember(data.measurements, type) { data.measurements.filter { it.type == type }.sortedBy { it.timestamp } }
        val from = period.from()
        val shown = all.filter { from == null || it.timestamp >= from }
        val series = shown.mapNotNull { m -> m.side(left && type.paired)?.let { m to it } }
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = padding.calculateTopPadding() + 4.dp, bottom = padding.calculateBottomPadding() + 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item { ChoiceChips(Period.entries, period, { it.label }, { period = it }) }
            item {
                SectionCard(Modifier.padding(horizontal = 16.dp)) {
                    if (type.paired) {
                        ChoiceChips(listOf(false, true), left, { if (it) "Left" else "Right" }, { left = it }, contentPadding = PaddingValues(0.dp))
                        Spacer(Modifier.height(8.dp))
                    }
                    if (series.size < 2) {
                        EmptyChart(200.dp)
                        Text("Add at least two entries to see a trend.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        LineChart(
                            series.map { (m, v) -> ChartPoint(m.timestamp.toDouble(), v, Fmt.dateMed(m.timestamp)) },
                            height = 220.dp, yFormat = { Fmt.num(Math.round(it * 10) / 10.0) }, xFormat = { Fmt.dateShort(it.toLong()) },
                            selectedText = { "${it.label}: ${Fmt.num(it.y)} $unit" },
                        )
                    }
                }
            }
            if (series.isNotEmpty()) item {
                val values = series.map { it.second }
                val change = values.last() - values.first()
                Column(Modifier.padding(horizontal = 16.dp)) {
                    TileGrid(listOf(
                        { m -> StatTile("Current", "${Fmt.num(values.last())} $unit", m, sub = Fmt.dateMed(series.last().first.timestamp)) },
                        { m -> StatTile("Change", Fmt.delta(Math.round(change * 10) / 10.0, " $unit"), m, sub = "since ${Fmt.dateMed(series.first().first.timestamp)}") },
                        { m -> StatTile("Lowest", "${Fmt.num(values.min())} $unit", m) },
                        { m -> StatTile("Highest", "${Fmt.num(values.max())} $unit", m) },
                    ))
                }
            }
            item {
                Text(
                    "Entries", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                )
            }
            if (all.isEmpty()) item {
                Text("No entries yet.", modifier = Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            val rows = all.reversed()
            items(rows.size, key = { rows[it].id }) { i ->
                val m = rows[i]
                val prev = rows.getOrNull(i + 1)
                Column {
                    Row(
                        Modifier.fillMaxWidth().clickable { editing = m }.padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(Fmt.dateLong(m.timestamp), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                        Column(horizontalAlignment = Alignment.End) {
                            Text(fmtValue(m, unit), style = MaterialTheme.typography.titleSmall)
                            if (prev != null) Text(
                                Fmt.delta(Math.round((m.value - prev.value) * 10) / 10.0, " $unit"),
                                style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    HorizontalDivider(Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                }
            }
        }
    }
    if (adding) MeasurementDialog(null, type, onDismiss = { adding = false })
    editing?.let { m -> MeasurementDialog(m, type, onDismiss = { editing = null }) }
}

/** Add or edit one measurement. [fixedType] hides the type selector. */
@Composable
fun MeasurementDialog(existing: Measurement?, fixedType: MeasurementType?, onDismiss: () -> Unit) {
    val container = LocalContainer.current
    val settings = LocalSettings.current
    val scope = container.scope
    var type by remember { mutableStateOf(existing?.type ?: fixedType ?: MeasurementType.WEIGHT) }
    var value by remember { mutableStateOf(existing?.value?.let { Fmt.plain(it) } ?: "") }
    var leftValue by remember { mutableStateOf(existing?.valueLeft?.let { Fmt.plain(it) } ?: "") }
    var timestamp by remember { mutableLongStateOf(existing?.timestamp ?: System.currentTimeMillis()) }
    var pickDate by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var typeMenu by remember { mutableStateOf(false) }
    val unit = type.unit(settings)
    val right = parseNumber(value)
    val leftNum = parseNumber(leftValue)
    val valid = if (type.paired) (right != null || leftNum != null) else right != null
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "Add measurement" else "Edit measurement") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (fixedType == null && existing == null) {
                    ExposedDropdownMenuBox(typeMenu, { typeMenu = it }) {
                        OutlinedTextField(
                            type.label, {}, readOnly = true, label = { Text("Type") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(typeMenu) },
                            modifier = Modifier.fillMaxWidth().menuAnchor(MenuAnchorType.PrimaryNotEditable),
                        )
                        ExposedDropdownMenu(typeMenu, { typeMenu = false }) {
                            MeasurementType.entries.forEach { t ->
                                DropdownMenuItem(text = { Text(t.label) }, onClick = { type = t; typeMenu = false })
                            }
                        }
                    }
                }
                if (type.paired) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            leftValue, { leftValue = it }, label = { Text("Left") }, suffix = { Text(unit) }, singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f),
                        )
                        OutlinedTextField(
                            value, { value = it }, label = { Text("Right") }, suffix = { Text(unit) }, singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f),
                        )
                    }
                } else {
                    OutlinedTextField(
                        value, { value = it }, label = { Text(type.label) }, suffix = { Text(unit) }, singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth(),
                    )
                }
                OutlinedButton(onClick = { pickDate = true }, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Filled.CalendarMonth, null)
                    Spacer(Modifier.width(8.dp))
                    Text(Fmt.dateLong(timestamp))
                }
                Text("One entry per type and day — saving on a day that already has a value replaces it.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
        confirmButton = {
            TextButton(enabled = valid, onClick = {
                val m = Measurement(
                    id = existing?.id ?: 0L, type = type, timestamp = timestamp,
                    value = right ?: leftNum ?: 0.0,
                    valueLeft = if (type.paired) (leftNum ?: right) else null,
                )
                scope.launch { container.repo.saveMeasurement(m) }
                onDismiss()
            }) { Text("Save") }
        },
        dismissButton = {
            Row {
                if (existing != null) TextButton(onClick = { confirmDelete = true }) { Text("Delete", color = MaterialTheme.colorScheme.error) }
                TextButton(onClick = onDismiss) { Text("Cancel") }
            }
        },
    )
    if (pickDate) DateTimePickerDialog(timestamp, { timestamp = it }, { pickDate = false }, withTime = false)
    if (confirmDelete && existing != null) ConfirmDialog(
        "Delete entry?", "${type.label} on ${Fmt.dateMed(existing.timestamp)} will be removed.", "Delete",
        onConfirm = { scope.launch { container.repo.deleteMeasurement(existing.id) }; onDismiss() },
        onDismiss = { confirmDelete = false }, destructive = true,
    )
}
