package com.uladzislau.breatheforest.ui.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.uladzislau.breatheforest.AppContainer
import com.uladzislau.breatheforest.R
import com.uladzislau.breatheforest.data.Settings
import com.uladzislau.breatheforest.domain.Backup
import com.uladzislau.breatheforest.domain.BackupData
import com.uladzislau.breatheforest.ui.appLocale
import com.uladzislau.breatheforest.ui.components.ForestCard
import com.uladzislau.breatheforest.ui.formatDateTime
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate

/** Export to a JSON file the user picks, and import (replace everything) from one. */
@Composable
fun DataSection(container: AppContainer, settings: Settings) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val locale = appLocale()
    var message by remember { mutableStateOf<Int?>(null) }
    var pending by remember { mutableStateOf<BackupData?>(null) }

    val export = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        uri ?: return@rememberLauncherForActivityResult
        scope.launch {
            val text = container.export(container.history.history.first(), settings)
            val ok = withContext(Dispatchers.IO) {
                runCatching { context.contentResolver.openOutputStream(uri, "wt")!!.use { it.write(text.toByteArray()) } }.isSuccess
            }
            message = if (ok) R.string.export_done else R.string.export_failed
        }
    }
    val import = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri ?: return@rememberLauncherForActivityResult
        scope.launch {
            val text = withContext(Dispatchers.IO) {
                // Backups are small; anything huge is not ours.
                runCatching { context.contentResolver.openInputStream(uri)!!.use { it.readBytes().takeIf { b -> b.size < 10_000_000 }?.decodeToString() } }.getOrNull()
            }
            val data = text?.let { Backup.decode(it, container.backupKey) }
            if (data == null) message = R.string.import_invalid else pending = data
        }
    }

    ForestCard(Modifier.fillMaxWidth()) {
        Text(
            stringResource(R.string.export_title),
            Modifier.fillMaxWidth().clickable(role = Role.Button) { export.launch("breathe-forest-${LocalDate.now()}.json") }.padding(vertical = 10.dp),
        )
        Text(
            stringResource(R.string.import_title),
            Modifier.fillMaxWidth().clickable(role = Role.Button) { import.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) }.padding(vertical = 10.dp),
        )
    }

    message?.let {
        AlertDialog(
            onDismissRequest = { message = null },
            text = { Text(stringResource(it)) },
            confirmButton = { TextButton({ message = null }) { Text(stringResource(R.string.ok)) } },
        )
    }
    pending?.let { d ->
        AlertDialog(
            onDismissRequest = { pending = null },
            title = { Text(stringResource(R.string.import_title)) },
            text = {
                Column {
                    Text(stringResource(R.string.import_summary, formatDateTime(d.exportedAt, locale), d.attempts.size, d.relapses.size, d.items.size))
                    Text(stringResource(R.string.import_replace), Modifier.padding(top = 8.dp), color = MaterialTheme.colorScheme.error)
                }
            },
            confirmButton = {
                TextButton({
                    pending = null
                    scope.launch {
                        container.import(d)
                        message = R.string.import_done
                    }
                }) { Text(stringResource(R.string.import_confirm)) }
            },
            dismissButton = { TextButton({ pending = null }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}
