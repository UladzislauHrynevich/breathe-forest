package com.uladzislau.breatheforest.ui.history

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.uladzislau.breatheforest.AppContainer
import com.uladzislau.breatheforest.R
import com.uladzislau.breatheforest.data.History
import com.uladzislau.breatheforest.data.Settings
import com.uladzislau.breatheforest.domain.Attempt
import com.uladzislau.breatheforest.domain.EditRules
import com.uladzislau.breatheforest.domain.Equivalents
import com.uladzislau.breatheforest.domain.ForestEngine
import com.uladzislau.breatheforest.domain.PriceHistory
import com.uladzislau.breatheforest.domain.RelapseSource
import com.uladzislau.breatheforest.domain.Savings
import com.uladzislau.breatheforest.domain.SoftRelapse
import com.uladzislau.breatheforest.ui.appLocale
import com.uladzislau.breatheforest.ui.components.ForestCard
import com.uladzislau.breatheforest.ui.equivalents.formatAmount
import com.uladzislau.breatheforest.ui.equivalents.pricesOf
import com.uladzislau.breatheforest.ui.formatDateTime
import com.uladzislau.breatheforest.ui.formatDuration
import com.uladzislau.breatheforest.ui.formatMoney
import com.uladzislau.breatheforest.ui.home.SoftRelapseDialog
import com.uladzislau.breatheforest.ui.home.editableLeft
import com.uladzislau.breatheforest.ui.home.label
import com.uladzislau.breatheforest.ui.rememberNow
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset
import kotlin.math.floor

@Composable
fun HistoryScreen(container: AppContainer, settings: Settings, contentPadding: PaddingValues) {
    val history by container.history.history.collectAsStateWithLifecycle(initialValue = null)
    val now by rememberNow()
    val h = history ?: return
    val prices = h.prices ?: return
    val scope = rememberCoroutineScope()
    var expanded by remember { mutableStateOf(setOf<Long>()) }
    var editing by remember { mutableStateOf<SoftRelapse?>(null) }
    var deleting by remember { mutableStateOf<SoftRelapse?>(null) }
    var editingStart by remember { mutableStateOf<Attempt?>(null) }
    val dir = LocalLayoutDirection.current

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = contentPadding.calculateStartPadding(dir) + 16.dp,
            end = contentPadding.calculateEndPadding(dir) + 16.dp,
            top = contentPadding.calculateTopPadding() + 16.dp,
            bottom = contentPadding.calculateBottomPadding() + 16.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item { Text(stringResource(R.string.history_title), style = MaterialTheme.typography.headlineSmall) }
        item { Totals(h, prices, settings, now) }
        items(h.attempts.asReversed(), key = { it.id }) { a ->
            AttemptCard(
                a, h, prices, settings, now,
                expanded = a.id in expanded,
                onToggle = { expanded = if (a.id in expanded) expanded - a.id else expanded + a.id },
                onEditStart = { editingStart = a },
                onEdit = { editing = it },
                onDelete = { deleting = it },
            )
        }
    }

    editing?.let { r ->
        val attempt = h.attempts.first { it.id == r.attemptId }
        SoftRelapseDialog(attempt, now, { editing = null }, initial = r) { updated ->
            editing = null
            scope.launch { container.history.updateRelapse(updated, container.now()) }
        }
    }
    deleting?.let { r ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text(stringResource(R.string.relapse_delete_title)) },
            text = { Text(editableLeft(EditRules.relapseEditableFor(r, now))) },
            confirmButton = {
                TextButton({
                    deleting = null
                    scope.launch { container.history.deleteRelapse(r.id, container.now()) }
                }) { Text(stringResource(R.string.delete), color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton({ deleting = null }) { Text(stringResource(R.string.cancel)) } },
        )
    }
    editingStart?.let { a ->
        val previousEnd = h.attempts.filter { it.number < a.number }.mapNotNull { it.endAt }.maxOrNull()
        val earliest = h.relapses.filter { it.attemptId == a.id }.minOfOrNull { it.occurredAt }
        StartPicker(a.startAt, { EditRules.isValidAttemptStart(it, previousEnd, earliest, now) }, { editingStart = null }) { t ->
            editingStart = null
            scope.launch { container.history.setAttemptStart(a.id, t, container.now()) }
        }
    }
}

@Composable
private fun Totals(h: History, prices: PriceHistory, settings: Settings, now: Long) {
    val locale = appLocale()
    val forest = ForestEngine.compute(h.attempts, h.relapses, prices, settings.sticksPerTree, now)
    val best = h.attempts.maxByOrNull { Savings.attemptEnd(it, now) - it.startAt }
    val reason = h.relapses.mapNotNull { it.reason }.groupingBy { it }.eachCount().maxByOrNull { it.value }?.key
    val sticks = floor(Savings.totalSticks(h.attempts, h.relapses, prices, now)).toLong()

    ForestCard(Modifier.fillMaxWidth()) {
        Line(R.string.history_total_saved, formatMoney(Savings.toCents(Savings.totalMoney(h.attempts, h.relapses, prices, now)), settings.currency, locale))
        Line(R.string.history_total_sticks, sticks.toString())
        best?.let {
            Line(
                R.string.history_best,
                stringResource(
                    R.string.history_best_value, it.number, formatDuration(Savings.attemptEnd(it, now) - it.startAt),
                    formatMoney(Savings.toCents(Savings.attemptMoney(it, h.relapses, prices, now)), settings.currency, locale),
                ),
            )
        }
        Line(R.string.history_trees, stringResource(R.string.history_trees_value, forest.healthy, forest.sick, forest.withered))
        reason?.let { Line(R.string.history_reason, stringResource(it.label)) }
        h.items.filter { it.showOnHome }.forEach { item ->
            val p = h.pricesOf(item) ?: return@forEach
            Line(item.name, formatAmount(Equivalents.total(h.attempts, h.relapses, prices, p, now), item.unit, locale))
        }
    }
}

@Composable
private fun AttemptCard(
    a: Attempt,
    h: History,
    prices: PriceHistory,
    settings: Settings,
    now: Long,
    expanded: Boolean,
    onToggle: () -> Unit,
    onEditStart: () -> Unit,
    onEdit: (SoftRelapse) -> Unit,
    onDelete: (SoftRelapse) -> Unit,
) {
    val locale = appLocale()
    val relapses = h.relapses.filter { it.attemptId == a.id }
    val declined = h.declined.count { it.attemptId == a.id }
    ForestCard(Modifier.fillMaxWidth()) {
        Text(
            stringResource(if (a.endAt == null) R.string.history_attempt_current else R.string.history_attempt, a.number),
            style = MaterialTheme.typography.titleMedium,
        )
        Text(
            a.endAt?.let { stringResource(R.string.history_range, formatDateTime(a.startAt, locale), formatDateTime(it, locale)) }
                ?: stringResource(R.string.history_since, formatDateTime(a.startAt, locale)),
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(6.dp))
        Line(R.string.history_duration, formatDuration(Savings.attemptEnd(a, now) - a.startAt))
        Line(R.string.history_saved, formatMoney(Savings.toCents(Savings.attemptMoney(a, h.relapses, prices, now)), settings.currency, locale))
        h.items.filter { it.showOnHome }.forEach { item ->
            val p = h.pricesOf(item) ?: return@forEach
            Line(item.name, formatAmount(Equivalents.forAttempt(a, h.relapses, prices, p, now), item.unit, locale))
        }
        Line(R.string.history_soft_count, relapses.size.toString())
        if (declined > 0) Line(R.string.history_declined, declined.toString())
        if (EditRules.canEditAttemptStart(a, now)) {
            TextButton(onEditStart) {
                Text(stringResource(R.string.history_edit_start, editableLeft(a.createdAt + EditRules.EDIT_WINDOW_MS - now)))
            }
        }
        if (relapses.isNotEmpty()) {
            TextButton(onToggle) { Text(stringResource(if (expanded) R.string.history_hide else R.string.history_show)) }
        }
        if (expanded) {
            relapses.sortedByDescending { it.occurredAt }.forEach { r ->
                HorizontalDivider(Modifier.padding(vertical = 6.dp))
                RelapseRow(r, a, now, onEdit, onDelete)
            }
        }
    }
}

@Composable
private fun RelapseRow(r: SoftRelapse, a: Attempt, now: Long, onEdit: (SoftRelapse) -> Unit, onDelete: (SoftRelapse) -> Unit) {
    val locale = appLocale()
    Column {
        Text(formatDateTime(r.occurredAt, locale), style = MaterialTheme.typography.labelLarge)
        val parts = buildList {
            add(pluralStringResource(R.plurals.sticks_count, r.sticks, r.sticks))
            add(stringResource(r.source.label))
            if (r.source == RelapseSource.PACK) add(pluralStringResource(R.plurals.packs_count, r.packs, r.packs))
            r.reason?.let { add(stringResource(it.label)) }
        }
        Text(parts.joinToString(" · "), style = MaterialTheme.typography.bodyMedium)
        r.note?.let { Text("“$it”", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        val left = EditRules.relapseEditableFor(r, now)
        if (left > 0) {
            Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                Text(editableLeft(left), style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                // The time can only be moved inside the running attempt.
                if (a.endAt == null) TextButton({ onEdit(r) }) { Text(stringResource(R.string.edit)) }
                TextButton({ onDelete(r) }) { Text(stringResource(R.string.delete), color = MaterialTheme.colorScheme.error) }
            }
        }
    }
}

@Composable
private fun Line(label: Int, value: String) = Line(stringResource(label), value)

@Composable
private fun Line(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
        Text(value, style = MaterialTheme.typography.bodyMedium)
    }
}

/** Date, then time. [valid] decides whether the result can be saved. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun StartPicker(initial: Long, valid: (Long) -> Boolean, onDismiss: () -> Unit, onPick: (Long) -> Unit) {
    val zone = ZoneId.systemDefault()
    val start = Instant.ofEpochMilli(initial).atZone(zone)
    val date = rememberDatePickerState(start.toLocalDate().atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli())
    val time = rememberTimePickerState(start.hour, start.minute, android.text.format.DateFormat.is24HourFormat(LocalContext.current))
    var step by remember { mutableStateOf(0) }
    if (step == 0) {
        DatePickerDialog(
            onDismissRequest = onDismiss,
            confirmButton = { TextButton({ step = 1 }, enabled = date.selectedDateMillis != null) { Text(stringResource(R.string.onb_next)) } },
            dismissButton = { TextButton(onDismiss) { Text(stringResource(R.string.cancel)) } },
        ) { DatePicker(date) }
    } else {
        val day = Instant.ofEpochMilli(date.selectedDateMillis!!).atZone(ZoneOffset.UTC).toLocalDate()
        val t = day.atTime(LocalTime.of(time.hour, time.minute)).atZone(zone).toInstant().toEpochMilli()
        AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text(stringResource(R.string.history_edit_start_title)) },
            text = {
                Column {
                    TimePicker(time)
                    if (!valid(t)) Text(stringResource(R.string.history_start_invalid), color = MaterialTheme.colorScheme.error)
                }
            },
            confirmButton = { TextButton({ onPick(t) }, enabled = valid(t)) { Text(stringResource(R.string.save)) } },
            dismissButton = { TextButton({ step = 0 }) { Text(stringResource(R.string.back)) } },
        )
    }
}
