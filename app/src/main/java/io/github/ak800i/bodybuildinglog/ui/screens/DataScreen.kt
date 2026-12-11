package io.github.ak800i.bodybuildinglog.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import io.github.ak800i.bblog.core.backup.InvalidBackupException
import io.github.ak800i.bblog.core.legacy.LegacyFormatException
import io.github.ak800i.bblog.core.legacy.WrongPasswordException
import io.github.ak800i.bblog.core.model.DataBundle
import io.github.ak800i.bblog.core.model.DefaultBodyParts
import io.github.ak800i.bodybuildinglog.data.ParsedImport
import io.github.ak800i.bodybuildinglog.ui.Fmt
import io.github.ak800i.bodybuildinglog.ui.components.AppTopBar
import io.github.ak800i.bodybuildinglog.ui.components.ConfirmDialog
import io.github.ak800i.bodybuildinglog.ui.components.LocalContainer
import io.github.ak800i.bodybuildinglog.ui.components.SectionCard
import io.github.ak800i.bodybuildinglog.ui.components.rememberUiScope
import kotlinx.coroutines.launch
import java.time.LocalDate

@Composable
fun DataScreen(nav: NavController) {
    val container = LocalContainer.current
    val data = rememberData()
    val scope = rememberUiScope()
    val snackbar = remember { SnackbarHostState() }
    var busy by remember { mutableStateOf<String?>(null) }
    var parsed by remember { mutableStateOf<ParsedImport?>(null) }
    var passwordFor by remember { mutableStateOf<Uri?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var confirmWipe by remember { mutableStateOf(false) }

    fun parse(uri: Uri, password: String? = null) {
        busy = "Reading file…"
        scope.launch {
            try {
                parsed = container.transfer.parse(uri, password)
            } catch (e: WrongPasswordException) {
                passwordFor = uri
                if (password != null) error = "That password did not work."
            } catch (e: LegacyFormatException) {
                error = e.message ?: "This file is not a supported backup or CSV export."
            } catch (e: InvalidBackupException) {
                error = e.message ?: "The backup file is damaged."
            } catch (e: Exception) {
                error = "Could not read this file: ${e.message ?: e.javaClass.simpleName}"
            } finally {
                busy = null
            }
        }
    }

    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> uri?.let { parse(it) } }
    val csvLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        uri ?: return@rememberLauncherForActivityResult
        busy = "Exporting…"
        scope.launch {
            runCatching { container.transfer.exportCsv(uri) }
                .onSuccess { snackbar.showSnackbar("CSV exported") }
                .onFailure { snackbar.showSnackbar("Export failed: ${it.message}") }
            busy = null
        }
    }
    val jsonLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        uri ?: return@rememberLauncherForActivityResult
        busy = "Saving backup…"
        scope.launch {
            runCatching { container.transfer.exportJson(uri) }
                .onSuccess { snackbar.showSnackbar("Backup saved") }
                .onFailure { snackbar.showSnackbar("Backup failed: ${it.message}") }
            busy = null
        }
    }
    val today = LocalDate.now().toString()

    Scaffold(topBar = { AppTopBar("Import & export", onBack = { nav.popBackStack() }) }, snackbarHost = { SnackbarHost(snackbar) }) { padding ->
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, top = padding.calculateTopPadding() + 4.dp, bottom = padding.calculateBottomPadding() + 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (data != null) {
                val finished = data.sessions.count { it.finished }
                Text(
                    "On this device: $finished workouts · ${Fmt.int(data.sets.size)} sets · ${data.exercises.size} exercises · ${data.routines.size} routines · ${data.measurements.size} measurements",
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            SectionCard(title = "Import from Bodybuilding Workout Log") {
                Text(
                    "Bring over your full history from the original app (zev.bodybuilding_log). Supported files:",
                    style = MaterialTheme.typography.bodyMedium,
                )
                Spacer(Modifier.height(6.dp))
                Bullet("Backup file bbworkoutlog.db — recommended, includes routines, supersets, rest times, difficulty, comments and measurements")
                Bullet("CSV export (bodybuilding_log.csv) — workouts only: date, exercise, set, weight, reps, rest, routine")
                Bullet("Backups made by this app (.json)")
                Spacer(Modifier.height(8.dp))
                Text(
                    "In the original app tap Export → \"Backup for later restoration\" (or \"Export to CSV\") and choose a folder such as Downloads. Then tap Import file here and pick bbworkoutlog.db from that folder.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(12.dp))
                Button(onClick = { importLauncher.launch(arrayOf("*/*")) }, modifier = Modifier.fillMaxWidth().height(52.dp), enabled = busy == null) {
                    Icon(Icons.Filled.FileUpload, null)
                    Spacer(Modifier.width(8.dp))
                    Text("Import file")
                }
            }
            SectionCard(title = "Export") {
                Text("Spreadsheet-friendly CSV in the same layout as the original app (one row per set).", style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(10.dp))
                OutlinedButton(onClick = { csvLauncher.launch("bodybuilding_log_$today.csv") }, modifier = Modifier.fillMaxWidth(), enabled = busy == null) {
                    Icon(Icons.Filled.TableChart, null)
                    Spacer(Modifier.width(8.dp))
                    Text("Export CSV")
                }
            }
            SectionCard(title = "Backup & restore") {
                Text(
                    "A complete backup of everything in this app — exercises, routines, workouts, measurements. Keep it somewhere safe, e.g. Google Drive.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                Spacer(Modifier.height(10.dp))
                OutlinedButton(onClick = { jsonLauncher.launch("bodybuilding_log_backup_$today.json") }, modifier = Modifier.fillMaxWidth(), enabled = busy == null) {
                    Icon(Icons.Filled.Backup, null)
                    Spacer(Modifier.width(8.dp))
                    Text("Create backup")
                }
                Spacer(Modifier.height(6.dp))
                OutlinedButton(onClick = { importLauncher.launch(arrayOf("*/*")) }, modifier = Modifier.fillMaxWidth(), enabled = busy == null) {
                    Icon(Icons.Filled.Restore, null)
                    Spacer(Modifier.width(8.dp))
                    Text("Restore backup")
                }
            }
            SectionCard(title = "Danger zone") {
                Text("Delete every workout, exercise, routine and measurement from this device. Settings are kept.", style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(10.dp))
                OutlinedButton(onClick = { confirmWipe = true }, modifier = Modifier.fillMaxWidth(), enabled = busy == null) {
                    Icon(Icons.Filled.DeleteForever, null, tint = MaterialTheme.colorScheme.error)
                    Spacer(Modifier.width(8.dp))
                    Text("Delete all data", color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }

    busy?.let { msg ->
        AlertDialog(
            onDismissRequest = {},
            confirmButton = {},
            text = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(Modifier.size(28.dp))
                    Spacer(Modifier.width(16.dp))
                    Text(msg)
                }
            },
        )
    }
    error?.let { msg ->
        AlertDialog(
            onDismissRequest = { error = null },
            title = { Text("Import failed") },
            text = { Text(msg) },
            confirmButton = { TextButton(onClick = { error = null }) { Text("OK") } },
        )
    }
    passwordFor?.let { uri ->
        var pw by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { passwordFor = null },
            title = { Text("Backup password") },
            text = {
                Column {
                    Text("This backup is protected with a different password. Enter the password used when it was created.")
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        pw, { pw = it }, label = { Text("Password") }, singleLine = true, visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password), modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = { TextButton(enabled = pw.isNotEmpty(), onClick = { passwordFor = null; parse(uri, pw) }) { Text("Unlock") } },
            dismissButton = { TextButton(onClick = { passwordFor = null }) { Text("Cancel") } },
        )
    }
    parsed?.let { p ->
        ImportPreviewDialog(
            p, hasData = data != null && (data.sessions.isNotEmpty() || data.routines.isNotEmpty() || data.measurements.isNotEmpty()),
            onImport = { merge ->
                parsed = null
                busy = "Importing…"
                container.scope.launch {
                    val result = runCatching {
                        container.restTimer.cancel()
                        container.transfer.apply(p, merge)
                    }
                    busy = null
                    val workouts = p.bundle.sessions.size
                    snackbar.showSnackbar(
                        result.fold({ "Imported $workouts workout${if (workouts == 1) "" else "s"}" }, { "Import failed: ${it.message}" }),
                    )
                }
            },
            onDismiss = { parsed = null },
        )
    }
    if (confirmWipe) ConfirmDialog(
        "Delete all data?", "This permanently removes all workouts, exercises, routines and measurements. Consider creating a backup first.", "Delete everything",
        onConfirm = {
            container.scope.launch {
                container.restTimer.cancel()
                container.repo.replaceAll(DataBundle(bodyParts = DefaultBodyParts.all))
                container.settings.update { it.copy(activeExerciseId = 0) }
                snackbar.showSnackbar("All data deleted")
            }
        },
        onDismiss = { confirmWipe = false }, destructive = true,
    )
}

@Composable
private fun Bullet(text: String) {
    Row(Modifier.padding(vertical = 2.dp)) {
        Text("•  ", style = MaterialTheme.typography.bodyMedium)
        Text(text, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun ImportPreviewDialog(p: ParsedImport, hasData: Boolean, onImport: (merge: Boolean) -> Unit, onDismiss: () -> Unit) {
    var merge by remember { mutableStateOf(true) }
    val b = p.bundle
    val first = b.sessions.minOfOrNull { it.startTime }
    val last = b.sessions.maxOfOrNull { it.startTime }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Import data") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                p.fileName?.let { Text(it, style = MaterialTheme.typography.titleSmall) }
                Text(p.kind.label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(4.dp))
                Count("Workouts", b.sessions.size)
                Count("Sets", b.sets.size)
                Count("Exercises", b.exercises.size)
                Count("Routines", b.routines.size)
                Count("Measurements", b.measurements.size)
                if (first != null && last != null) Text("${Fmt.dateMed(first)} – ${Fmt.dateMed(last)}", style = MaterialTheme.typography.bodySmall)
                if (p.skippedRows > 0) Text("${p.skippedRows} unreadable rows will be skipped.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                if (hasData) {
                    Spacer(Modifier.height(8.dp))
                    ModeRow("Merge with existing data", "Exercises and body parts with the same name are combined", merge) { merge = true }
                    ModeRow("Replace existing data", "Everything currently in the app is deleted first", !merge) { merge = false }
                }
            }
        },
        confirmButton = { TextButton(onClick = { onImport(hasData && merge) }) { Text("Import", fontWeight = FontWeight.Bold) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun Count(label: String, n: Int) {
    Row {
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Text(Fmt.int(n), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun ModeRow(title: String, sub: String, selected: Boolean, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().selectable(selected, role = Role.RadioButton, onClick = onClick).padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        RadioButton(selected, null)
        Column(Modifier.padding(start = 8.dp)) {
            Text(title, style = MaterialTheme.typography.bodyMedium)
            Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
