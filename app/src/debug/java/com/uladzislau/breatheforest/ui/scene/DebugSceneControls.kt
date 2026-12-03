package com.uladzislau.breatheforest.ui.scene

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.uladzislau.breatheforest.AppContainer
import com.uladzislau.breatheforest.domain.Backup
import com.uladzislau.breatheforest.domain.BackupData
import com.uladzislau.breatheforest.domain.MS_PER_DAY
import com.uladzislau.breatheforest.domain.MS_PER_HOUR
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Debug build only: force the day phase and the next tree's picture, and move time on for real.
 * Release has an empty stub.
 */
@Composable
fun DebugSceneControls(container: AppContainer, debug: SceneDebug, modifier: Modifier = Modifier) {
    var open by rememberSaveable { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    // "Time passes": the whole history moves back, so trees really grow and relapses really hit them.
    fun travel(ms: Long) = scope.launch {
        debug.progress = null
        val d = Backup.decode(container.export(container.history.history.first(), container.settings.settings.first()), container.backupKey) ?: return@launch
        container.history.replaceAll(d.shiftedBack(ms))
    }
    Column(modifier, horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (open) {
            Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surface.copy(alpha = 0.95f)) {
                Column(Modifier.padding(12.dp).width(300.dp)) {
                    Text("Scene debug", style = MaterialTheme.typography.titleSmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        FilterChip(debug.phase == null, { debug.phase = null }, { Text("Auto") })
                        DayPhase.entries.forEach { ph ->
                            FilterChip(debug.phase == ph, { debug.phase = ph }, { Text(ph.name.take(3)) })
                        }
                    }
                    Text("Time passes (real data):")
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        TextButton({ travel(MS_PER_HOUR * 6) }) { Text("+6 h") }
                        TextButton({ travel(MS_PER_DAY) }) { Text("+1 day") }
                        TextButton({ travel(MS_PER_DAY * 7) }) { Text("+7 days") }
                    }
                    Text("Next tree picture only: ${debug.progress?.let { "${(it * 100).toInt()}%" } ?: "real"}")
                    Slider((debug.progress ?: 0.0).toFloat(), { debug.progress = it.toDouble() })
                    TextButton({ debug.progress = null }) { Text("Real progress") }
                }
            }
        }
        SmallFloatingActionButton({ open = !open }) { Text("DBG") }
    }
}

private fun BackupData.shiftedBack(ms: Long) = copy(
    attempts = attempts.map { it.copy(startAt = it.startAt - ms, endAt = it.endAt?.minus(ms), createdAt = it.createdAt - ms) },
    prices = prices.map { it.copy(effectiveAt = it.effectiveAt - ms) },
    relapses = relapses.map { it.copy(occurredAt = it.occurredAt - ms, createdAt = it.createdAt - ms) },
    declined = declined.map { it.copy(at = it.at - ms) },
    items = items.map { it.copy(createdAt = it.createdAt - ms) },
    itemPrices = itemPrices.map { it.copy(effectiveAt = it.effectiveAt - ms) },
    sentMilestones = sentMilestones.map { it.copy(sentAt = it.sentAt - ms) },
)
