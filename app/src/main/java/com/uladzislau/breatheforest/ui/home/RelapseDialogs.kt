package com.uladzislau.breatheforest.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.uladzislau.breatheforest.R
import com.uladzislau.breatheforest.domain.Attempt
import com.uladzislau.breatheforest.domain.EditRules
import com.uladzislau.breatheforest.domain.MS_PER_HOUR
import com.uladzislau.breatheforest.domain.RelapseReason
import com.uladzislau.breatheforest.domain.RelapseSource
import com.uladzislau.breatheforest.domain.RestartRule
import com.uladzislau.breatheforest.domain.SoftRelapse
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId

val RelapseSource.label: Int
    get() = when (this) {
        RelapseSource.BUMMED -> R.string.source_bummed
        RelapseSource.OWN -> R.string.source_own
        RelapseSource.PACK -> R.string.source_pack
    }

val RelapseReason.label: Int
    get() = when (this) {
        RelapseReason.STRESS -> R.string.reason_stress
        RelapseReason.SOCIAL -> R.string.reason_social
        RelapseReason.ALCOHOL -> R.string.reason_alcohol
        RelapseReason.BOREDOM -> R.string.reason_boredom
        RelapseReason.OTHER -> R.string.reason_other
    }

private const val MAX_COUNT = 200

/** "Smoked a little": records a soft relapse. The timer and attempt stay as they are. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SoftRelapseDialog(
    attempt: Attempt,
    now: Long,
    onDismiss: () -> Unit,
    /** Set to correct an existing relapse (within its 24 h window). */
    initial: SoftRelapse? = null,
    onSave: (SoftRelapse) -> Unit,
) {
    val zone = ZoneId.systemDefault()
    val nowLocal = Instant.ofEpochMilli(now).atZone(zone)
    val was = initial?.let { Instant.ofEpochMilli(it.occurredAt).atZone(zone) }
    var sticks by rememberSaveable { mutableIntStateOf(initial?.sticks ?: 1) }
    var earlier by rememberSaveable { mutableStateOf(initial != null) }
    var yesterday by rememberSaveable { mutableStateOf(was != null && was.toLocalDate() != nowLocal.toLocalDate()) }
    var source by rememberSaveable { mutableStateOf(initial?.source ?: RelapseSource.BUMMED) }
    var packs by rememberSaveable { mutableIntStateOf(initial?.packs?.takeIf { it > 0 } ?: 1) }
    var reason by rememberSaveable { mutableStateOf(initial?.reason) }
    var note by rememberSaveable { mutableStateOf(initial?.note ?: "") }
    val start = was ?: nowLocal
    val time = rememberTimePickerState(start.hour, start.minute, android.text.format.DateFormat.is24HourFormat(LocalContext.current))

    val occurredAt = if (!earlier) now else {
        val day = nowLocal.toLocalDate().minusDays(if (yesterday) 1 else 0)
        day.atTime(LocalTime.of(time.hour, time.minute)).atZone(zone).toInstant().toEpochMilli()
    }
    val timeValid = EditRules.isValidRelapseTime(occurredAt, attempt, initial?.createdAt ?: now, now)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(if (initial == null) R.string.soft_title else R.string.soft_edit_title)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (initial == null) {
                    Text(stringResource(R.string.soft_intro), style = MaterialTheme.typography.bodyMedium)
                } else {
                    Text(editableLeft(EditRules.relapseEditableFor(initial, now)), style = MaterialTheme.typography.bodyMedium)
                }

                Label(R.string.soft_count)
                Stepper(sticks, { sticks = it.coerceIn(1, MAX_COUNT) })

                Label(R.string.soft_when)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(!earlier, { earlier = false }, { Text(stringResource(R.string.soft_now)) })
                    FilterChip(earlier && !yesterday, { earlier = true; yesterday = false }, { Text(stringResource(R.string.soft_today)) })
                    FilterChip(earlier && yesterday, { earlier = true; yesterday = true }, { Text(stringResource(R.string.soft_yesterday)) })
                }
                if (earlier) {
                    TimePicker(time)
                    if (!timeValid) Text(stringResource(R.string.soft_time_invalid), color = MaterialTheme.colorScheme.error)
                }

                Label(R.string.soft_source)
                Column {
                    RelapseSource.entries.forEach { s ->
                        Row(
                            Modifier.fillMaxWidth().selectable(source == s, role = Role.RadioButton) { source = s },
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(source == s, onClick = null)
                            Text(stringResource(s.label), Modifier.padding(start = 8.dp))
                        }
                    }
                }
                if (source == RelapseSource.PACK) {
                    Label(R.string.soft_packs)
                    Stepper(packs, { packs = it.coerceIn(1, MAX_COUNT) })
                }

                Label(R.string.soft_reason)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    RelapseReason.entries.forEach { r ->
                        FilterChip(reason == r, { reason = if (reason == r) null else r }, { Text(stringResource(r.label)) })
                    }
                }
                OutlinedTextField(
                    note, { note = it.take(200) },
                    label = { Text(stringResource(R.string.soft_note)) },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = timeValid,
                onClick = {
                    onSave(
                        SoftRelapse(
                            id = initial?.id ?: 0, attemptId = attempt.id, occurredAt = occurredAt, createdAt = initial?.createdAt ?: now, sticks = sticks,
                            source = source, packs = if (source == RelapseSource.PACK) packs else 0,
                            reason = reason, note = note.trim().ifEmpty { null },
                        ),
                    )
                },
            ) { Text(stringResource(R.string.save)) }
        },
        dismissButton = { TextButton(onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

/** "Can be changed for 5 more h" (rounded up, at least 1). */
@Composable
fun editableLeft(ms: Long): String {
    val hours = ((ms + MS_PER_HOUR - 1) / MS_PER_HOUR).toInt().coerceAtLeast(1)
    return pluralStringResource(R.plurals.editable_hours, hours, hours)
}

@Composable
private fun Label(res: Int) = Text(stringResource(res), style = MaterialTheme.typography.titleSmall)

@Composable
private fun Stepper(value: Int, onChange: (Int) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        FilledTonalIconButton({ onChange(value - 1) }, enabled = value > 1) { Text("−") }
        Text(value.toString(), style = MaterialTheme.typography.headlineSmall, modifier = Modifier.width(48.dp), textAlign = TextAlign.Center)
        FilledTonalIconButton({ onChange(value + 1) }) { Text("+") }
    }
}

@Composable
fun FullRelapseDialog(onDismiss: () -> Unit, onConfirm: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.full_title)) },
        text = { Text(stringResource(R.string.full_text)) },
        confirmButton = { TextButton(onConfirm) { Text(stringResource(R.string.full_confirm)) } },
        dismissButton = { TextButton(onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

/** Shown when any 7 days around a new soft relapse had more than 2 packs bought or smoked. */
@Composable
fun RestartProposalDialog(stats: RestartRule.WindowStats, onKeepGoing: () -> Unit, onRestart: () -> Unit) {
    AlertDialog(
        onDismissRequest = onKeepGoing,
        title = { Text(stringResource(R.string.proposal_title)) },
        text = {
            Text(
                stringResource(
                    R.string.proposal_text,
                    pluralStringResource(R.plurals.packs_count, stats.packs, stats.packs),
                    pluralStringResource(R.plurals.sticks_count, stats.sticks, stats.sticks),
                ),
            )
        },
        confirmButton = { TextButton(onRestart) { Text(stringResource(R.string.full_confirm)) } },
        dismissButton = { TextButton(onKeepGoing) { Text(stringResource(R.string.proposal_keep)) } },
    )
}
