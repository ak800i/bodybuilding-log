package io.github.ak800i.bodybuildinglog.ui.screens

import android.app.Activity
import android.content.Intent
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.SaveAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.IntentCompat
import androidx.navigation.NavController
import io.github.ak800i.bblog.core.data.UnitConversion
import io.github.ak800i.bblog.core.OneRmFormula
import io.github.ak800i.bodybuildinglog.BuildConfig
import io.github.ak800i.bodybuildinglog.data.AppSettings
import io.github.ak800i.bodybuildinglog.data.LengthUnit
import io.github.ak800i.bodybuildinglog.data.ThemeMode
import io.github.ak800i.bodybuildinglog.data.WeightUnit
import io.github.ak800i.bodybuildinglog.timer.RestTimer
import io.github.ak800i.bodybuildinglog.ui.Fmt
import io.github.ak800i.bodybuildinglog.ui.LocalSettings
import io.github.ak800i.bodybuildinglog.ui.Routes
import io.github.ak800i.bodybuildinglog.ui.components.AppTopBar
import io.github.ak800i.bodybuildinglog.ui.components.LocalContainer
import io.github.ak800i.bodybuildinglog.ui.components.TextInputDialog
import io.github.ak800i.bodybuildinglog.ui.components.rememberUiScope
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(nav: NavController) {
    val container = LocalContainer.current
    val settings = LocalSettings.current
    val context = LocalContext.current
    val scope = rememberUiScope()
    val snackbar = remember { SnackbarHostState() }
    fun update(f: (AppSettings) -> AppSettings) { scope.launch { container.settings.update(f) } }

    var weightUnitChange by remember { mutableStateOf<WeightUnit?>(null) }
    var lengthUnitChange by remember { mutableStateOf<LengthUnit?>(null) }
    var choosing by remember { mutableStateOf<String?>(null) }
    var editingPreset by remember { mutableStateOf<Int?>(null) }
    var editingNumber by remember { mutableStateOf<String?>(null) }

    val ringtoneLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val uri = result.data?.let { IntentCompat.getParcelableExtra(it, RingtoneManager.EXTRA_RINGTONE_PICKED_URI, Uri::class.java) }
            update { it.copy(soundUri = uri?.toString() ?: "") }
        }
    }
    val soundName = remember(settings.soundUri) {
        runCatching {
            val uri = settings.soundUri.takeIf { it.isNotBlank() }?.let(Uri::parse) ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            RingtoneManager.getRingtone(context, uri)?.getTitle(context)
        }.getOrNull() ?: "Default notification sound"
    }

    Scaffold(topBar = { AppTopBar("Settings", onBack = { nav.popBackStack() }) }, snackbarHost = { SnackbarHost(snackbar) }) { padding ->
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState())
                .padding(top = padding.calculateTopPadding(), bottom = padding.calculateBottomPadding() + 24.dp),
        ) {
            Group("Units")
            SettingRow("Weight unit", "Used for sets, volume and body weight") {
                Segments(WeightUnit.entries, settings.weightUnit, { it.label }) { if (it != settings.weightUnit) weightUnitChange = it }
            }
            SettingRow("Length unit", "Used for body measurements") {
                Segments(LengthUnit.entries, settings.lengthUnit, { it.label }) { if (it != settings.lengthUnit) lengthUnitChange = it }
            }
            ValueRow("Weight increment", "Step of the − / + buttons", Fmt.weight(settings.weightStep, settings.weightUnit)) { editingNumber = "step" }
            ValueRow("Bar weight", "Used by the plate calculator", Fmt.weight(settings.barWeight, settings.weightUnit)) { editingNumber = "bar" }

            Group("Workout")
            SwitchRow("Ask for rest after each set", "Off: start the suggested rest automatically", settings.askRest) { v -> update { it.copy(askRest = v) } }
            SwitchRow("End rest automatically", "Off: keep counting overtime until you tap Continue", settings.autoContinue) { v -> update { it.copy(autoContinue = v) } }
            SwitchRow("Keep screen on", "While a workout is in progress", settings.keepScreenOn) { v -> update { it.copy(keepScreenOn = v) } }
            SwitchRow("Show on lock screen", "Show the workout over the lock screen", settings.showOnLockScreen) { v -> update { it.copy(showOnLockScreen = v) } }
            ValueRow("Recent workouts on home", null, if (settings.lastWorkoutsCount == 0) "Hidden" else "${settings.lastWorkoutsCount}") { choosing = "last" }

            Group("Rest timer")
            settings.restPresets.forEachIndexed { i, sec ->
                ValueRow("${AppSettings.PRESET_NAMES.getOrElse(i) { "Preset ${i + 1}" }} rest", null, Fmt.rest(sec)) { editingPreset = i }
            }
            SwitchRow("Sound", "Play a sound when the rest is over", settings.sound) { v -> update { it.copy(sound = v) } }
            ValueRow("Alert sound", null, soundName, enabled = settings.sound) {
                val intent = Intent(RingtoneManager.ACTION_RINGTONE_PICKER).apply {
                    putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_NOTIFICATION or RingtoneManager.TYPE_ALARM)
                    putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, true)
                    putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, false)
                    putExtra(RingtoneManager.EXTRA_RINGTONE_TITLE, "Rest timer sound")
                    putExtra(
                        RingtoneManager.EXTRA_RINGTONE_EXISTING_URI,
                        settings.soundUri.takeIf { it.isNotBlank() }?.let(Uri::parse) ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION),
                    )
                }
                runCatching { ringtoneLauncher.launch(intent) }.onFailure { scope.launch { snackbar.showSnackbar("No sound picker available on this device") } }
            }
            SwitchRow("Vibrate", "Vibrate when the rest is over", settings.vibrate) { v -> update { it.copy(vibrate = v) } }
            SwitchRow(
                "Repeat until acknowledged", "Repeat the alert until you open the app or dismiss the notification",
                settings.nag,
            ) { v -> update { it.copy(nag = v) } }
            ValueRow("Repeat every", null, Fmt.rest(settings.nagSeconds), enabled = settings.nag) { editingNumber = "nag" }

            Group("Statistics")
            ValueRow("1RM formula", "Used for estimated one-rep max and records", settings.formula.label) { choosing = "formula" }
            SwitchRow("Exclude warm-up sets", "Ignore sets marked as warm-up in volume, records and charts", settings.excludeWarmups) { v -> update { it.copy(excludeWarmups = v) } }
            ValueRow(
                "Ignore long workouts", "Workouts that ran longer than this (e.g. never finished) are left out of duration stats",
                longWorkoutLabel(settings.longWorkoutMinutes),
            ) { choosing = "long" }

            Group("Appearance")
            ValueRow("Theme", null, settings.theme.label) { choosing = "theme" }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                SwitchRow("Dynamic colours", "Use colours from your wallpaper", settings.dynamicColor) { v -> update { it.copy(dynamicColor = v) } }
            }

            Group("Data")
            ListItem(
                headlineContent = { Text("Import, export & backup") },
                supportingContent = { Text("Import from Bodybuilding Workout Log, export CSV, JSON backup") },
                leadingContent = { Icon(Icons.Filled.SaveAlt, null) },
                trailingContent = { Icon(Icons.AutoMirrored.Filled.ArrowForward, null) },
                modifier = Modifier.clickable { nav.navigate(Routes.DATA) },
            )

            Group("About")
            ListItem(
                headlineContent = { Text("Bodybuilding Log ${BuildConfig.VERSION_NAME}") },
                supportingContent = {
                    Text("An offline workout log with analytics. Compatible with backups from Bodybuilding Workout Log (zev.bodybuilding_log); not affiliated with it.")
                },
                leadingContent = { Icon(Icons.Filled.Info, null) },
            )
        }
    }

    weightUnitChange?.let { target ->
        UnitChangeDialog(
            "Switch to ${target.label}?",
            "Convert all logged weights and body-weight entries to ${target.label}, or only change the label (if your numbers were already entered in ${target.label}).",
            onConvert = {
                val factor = if (target == WeightUnit.LB) UnitConversion.KG_TO_LB else UnitConversion.LB_TO_KG
                container.scope.launch {
                    container.repo.replaceAll(UnitConversion.convertWeights(container.repo.snapshot(), factor))
                    container.settings.update { it.copy(weightUnit = target, weightStep = defaultStep(target), barWeight = defaultBar(target)) }
                }
            },
            onLabelOnly = { update { it.copy(weightUnit = target, weightStep = defaultStep(target), barWeight = defaultBar(target)) } },
            onDismiss = { weightUnitChange = null },
        )
    }
    lengthUnitChange?.let { target ->
        UnitChangeDialog(
            "Switch to ${target.label}?",
            "Convert all body measurements to ${target.label}, or only change the label.",
            onConvert = {
                val factor = if (target == LengthUnit.IN) UnitConversion.CM_TO_IN else UnitConversion.IN_TO_CM
                container.scope.launch {
                    container.repo.replaceAll(UnitConversion.convertLengths(container.repo.snapshot(), factor))
                    container.settings.update { it.copy(lengthUnit = target) }
                }
            },
            onLabelOnly = { update { it.copy(lengthUnit = target) } },
            onDismiss = { lengthUnitChange = null },
        )
    }
    when (choosing) {
        "formula" -> ChoiceDialog("1RM formula", OneRmFormula.entries, settings.formula, { "${it.label} — 100 × 8 = ${Fmt.num(Math.round(it.estimate(100.0, 8) * 10) / 10.0)}" }, { v -> update { it.copy(formula = v) } }) { choosing = null }
        "theme" -> ChoiceDialog("Theme", ThemeMode.entries, settings.theme, { it.label }, { v -> update { it.copy(theme = v) } }) { choosing = null }
        "long" -> ChoiceDialog(
            "Ignore workouts longer than",
            (AppSettings.LONG_WORKOUT_CHOICES + settings.longWorkoutMinutes).distinct().sortedBy { if (it == 0) Int.MAX_VALUE else it } + CUSTOM,
            settings.longWorkoutMinutes,
            { if (it == CUSTOM) "Custom…" else longWorkoutLabel(it) },
            { v -> if (v == CUSTOM) editingNumber = "long" else update { it.copy(longWorkoutMinutes = v) } },
        ) { choosing = null }
        "last" -> ChoiceDialog("Recent workouts on home", AppSettings.LAST_WORKOUT_CHOICES, settings.lastWorkoutsCount, { if (it == 0) "Hidden" else "$it" }, { v -> update { it.copy(lastWorkoutsCount = v) } }) { choosing = null }
    }
    editingPreset?.let { i ->
        TextInputDialog(
            "${AppSettings.PRESET_NAMES.getOrElse(i) { "Preset" }} rest", Fmt.clock(settings.restPresets[i].toLong()), "m:ss or seconds",
            onConfirm = { t ->
                parseDuration(t)?.takeIf { it in 1..3600 }?.let { sec ->
                    update { s -> s.copy(restPresets = s.restPresets.toMutableList().also { it[i] = sec }) }
                } ?: scope.launch { snackbar.showSnackbar("Enter a time between 0:01 and 60:00") }
            },
            onDismiss = { editingPreset = null }, keyboardType = KeyboardType.Number,
        )
    }
    if (editingNumber == "long") {
        TextInputDialog(
            "Ignore workouts longer than",
            if (settings.longWorkoutMinutes > 0) "%d:%02d".format(settings.longWorkoutMinutes / 60, settings.longWorkoutMinutes % 60) else "",
            "Hours, e.g. 4.5 or 4:30",
            onConfirm = { t ->
                val minutes = parseHours(t)
                if (minutes == null) scope.launch { snackbar.showSnackbar("Enter a time between 0:30 and 48:00") }
                else update { it.copy(longWorkoutMinutes = minutes) }
            },
            onDismiss = { editingNumber = null }, keyboardType = KeyboardType.Text,
        )
    }
    if (editingNumber == "nag") {
        TextInputDialog(
            "Repeat every", Fmt.clock(settings.nagSeconds.toLong()), "m:ss or seconds",
            onConfirm = { t ->
                parseDuration(t)?.takeIf { it in RestTimer.MIN_NAG_SECONDS..600 }?.let { sec -> update { it.copy(nagSeconds = sec) } }
                    ?: scope.launch { snackbar.showSnackbar("Enter a time between 0:05 and 10:00") }
            },
            onDismiss = { editingNumber = null }, keyboardType = KeyboardType.Number,
        )
    }
    editingNumber?.takeIf { it != "long" && it != "nag" }?.let { which ->
        TextInputDialog(
            if (which == "step") "Weight increment" else "Bar weight",
            Fmt.plain(if (which == "step") settings.weightStep else settings.barWeight), settings.weightUnit.label,
            onConfirm = { t ->
                val v = parseNumber(t)
                if (v == null || v < 0 || (which == "step" && v <= 0)) scope.launch { snackbar.showSnackbar("Enter a valid number") }
                else update { if (which == "step") it.copy(weightStep = v) else it.copy(barWeight = v) }
            },
            onDismiss = { editingNumber = null }, keyboardType = KeyboardType.Decimal,
        )
    }
}

private const val CUSTOM = -1

private fun longWorkoutLabel(minutes: Int) = if (minutes <= 0) "Never" else "Over ${Fmt.hours(minutes)}"

/** A cutoff from 30 minutes to 48 hours, entered as h:mm or decimal hours. */
internal fun parseHours(text: String): Int? {
    val t = text.trim().removeSuffix("h").trim()
    val minutes = if (':' in t) {
        val (h, m) = t.split(':', limit = 2).map { it.trim().toIntOrNull() ?: return null }
        if (h !in 0..48 || m !in 0..59) return null
        h * 60 + m
    } else {
        val hours = parseNumber(t)?.takeIf { it in 0.5..48.0 } ?: return null
        Math.round(hours * 60).toInt()
    }
    return minutes.takeIf { it in 30..48 * 60 }
}

private fun defaultStep(u: WeightUnit) = if (u == WeightUnit.LB) 5.0 else 2.5
private fun defaultBar(u: WeightUnit) = if (u == WeightUnit.LB) 45.0 else 20.0

@Composable
private fun Group(title: String) {
    HorizontalDivider(Modifier.padding(top = 8.dp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
    Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(start = 16.dp, top = 16.dp, bottom = 4.dp))
}

@Composable
private fun SettingRow(title: String, sub: String?, content: @Composable () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            if (sub != null) Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        content()
    }
}

@Composable
private fun <T> Segments(options: List<T>, selected: T, label: (T) -> String, onSelect: (T) -> Unit) {
    SingleChoiceSegmentedButtonRow {
        options.forEachIndexed { i, o ->
            SegmentedButton(selected = o == selected, onClick = { onSelect(o) }, shape = SegmentedButtonDefaults.itemShape(i, options.size)) { Text(label(o)) }
        }
    }
}

@Composable
private fun SwitchRow(title: String, sub: String?, checked: Boolean, onChange: (Boolean) -> Unit) {
    ListItem(
        headlineContent = { Text(title) },
        supportingContent = sub?.let { { Text(it) } },
        trailingContent = { Switch(checked, null) },
        modifier = Modifier.clickable(role = Role.Switch) { onChange(!checked) },
    )
}

@Composable
private fun ValueRow(title: String, sub: String?, value: String, enabled: Boolean = true, onClick: () -> Unit) {
    val alpha = if (enabled) 1f else 0.45f
    ListItem(
        headlineContent = { Text(title) },
        supportingContent = sub?.let { { Text(it) } },
        trailingContent = { Text(value, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary.copy(alpha = alpha)) },
        colors = ListItemDefaults.colors(headlineColor = MaterialTheme.colorScheme.onSurface.copy(alpha = alpha)),
        modifier = Modifier.clickable(enabled = enabled, onClick = onClick),
    )
}

@Composable
private fun <T> ChoiceDialog(title: String, options: List<T>, selected: T, label: (T) -> String, onSelect: (T) -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                options.forEach { o ->
                    Row(
                        Modifier.fillMaxWidth().selectable(o == selected, role = Role.RadioButton) { onSelect(o); onDismiss() }.padding(vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(o == selected, null)
                        Text(label(o), modifier = Modifier.padding(start = 12.dp))
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } },
    )
}

@Composable
private fun UnitChangeDialog(title: String, text: String, onConvert: () -> Unit, onLabelOnly: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(text) },
        confirmButton = { TextButton(onClick = { onConvert(); onDismiss() }) { Text("Convert data") } },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(0.dp)) {
                TextButton(onClick = onDismiss) { Text("Cancel") }
                TextButton(onClick = { onLabelOnly(); onDismiss() }) { Text("Label only") }
            }
        },
    )
}

