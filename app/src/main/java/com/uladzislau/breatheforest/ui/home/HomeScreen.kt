package com.uladzislau.breatheforest.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.clickable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.Role
import com.uladzislau.breatheforest.domain.RestartRule
import com.uladzislau.breatheforest.domain.ClockGuard
import com.uladzislau.breatheforest.data.TrustedClock
import kotlinx.coroutines.launch
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.uladzislau.breatheforest.AppContainer
import com.uladzislau.breatheforest.R
import com.uladzislau.breatheforest.data.Settings
import com.uladzislau.breatheforest.domain.ForestEngine
import com.uladzislau.breatheforest.domain.MS_PER_DAY
import com.uladzislau.breatheforest.domain.MS_PER_HOUR
import com.uladzislau.breatheforest.domain.MS_PER_MINUTE
import com.uladzislau.breatheforest.domain.Savings
import com.uladzislau.breatheforest.ui.appLocale
import com.uladzislau.breatheforest.ui.components.PixelProgressBar
import com.uladzislau.breatheforest.ui.components.pixelFrame
import com.uladzislau.breatheforest.ui.formatDuration
import com.uladzislau.breatheforest.ui.formatMoney
import com.uladzislau.breatheforest.ui.label
import com.uladzislau.breatheforest.ui.pixel.RollingText
import com.uladzislau.breatheforest.ui.rememberNow
import com.uladzislau.breatheforest.ui.scene.DebugSceneControls
import com.uladzislau.breatheforest.ui.scene.ForestScene
import com.uladzislau.breatheforest.ui.scene.SceneDebug
import com.uladzislau.breatheforest.ui.scene.SceneChrome
import com.uladzislau.breatheforest.ui.scene.ScenePalette
import com.uladzislau.breatheforest.ui.scene.chromeFor
import com.uladzislau.breatheforest.ui.scene.SceneTree
import com.uladzislau.breatheforest.ui.theme.BigNumber
import com.uladzislau.breatheforest.ui.theme.PixelFont
import kotlin.math.floor

@Composable
fun HomeScreen(
    container: AppContainer,
    settings: Settings,
    contentPadding: PaddingValues,
    palette: ScenePalette,
    debug: SceneDebug,
) {
    val history by container.history.history.collectAsStateWithLifecycle(initialValue = null)
    val now by rememberNow()
    val h = history ?: return
    val prices = h.prices ?: return
    val attempt = h.current ?: return
    val locale = appLocale()

    val moneyCents = Savings.toCents(Savings.attemptMoney(attempt, h.relapses, prices, now))
    val totalCents = Savings.toCents(Savings.totalMoney(h.attempts, h.relapses, prices, now))
    val sticks = floor(Savings.attemptSticks(attempt, h.relapses, prices, now)).toLong()
    val forest = ForestEngine.compute(h.attempts, h.relapses, prices, settings.sticksPerTree, now)
    val elapsed = (now - attempt.startAt).coerceAtLeast(0)

    val progress = debug.progress ?: forest.progress
    val trees = remember(forest.trees) { forest.trees.map { SceneTree(it.number, it.species, it.state) } }
    val colors = chromeFor(palette)
    val scope = rememberCoroutineScope()
    var showSoft by remember { mutableStateOf(false) }
    var showFull by remember { mutableStateOf(false) }
    var proposal by remember { mutableStateOf<RestartRule.WindowStats?>(null) }
    val clockWarning by TrustedClock.warning.collectAsStateWithLifecycle()
    val softCount = h.relapses.count { it.attemptId == attempt.id }

    Box(Modifier.fillMaxSize()) {
        ForestScene(
            palette = palette,
            trees = trees,
            totalTrees = forest.trees.size,
            growing = ForestEngine.species(forest.trees.size + 1) to progress,
            modifier = Modifier.fillMaxSize(),
        )

        Column(
            Modifier
                .padding(contentPadding)
                .padding(16.dp)
                .fillMaxWidth()
                .pixelFrame(colors.fill, colors.border, 3.dp)
                .padding(horizontal = 20.dp, vertical = 16.dp),
        ) {
            clockWarning?.let { w ->
                Text(
                    stringResource(if (w == ClockGuard.Warning.MOVED_BACK) R.string.clock_back else R.string.clock_forward),
                    style = MaterialTheme.typography.bodySmall, color = colors.text,
                )
                if (w == ClockGuard.Warning.MOVED_FORWARD) {
                    Text(
                        stringResource(R.string.ok),
                        Modifier.clickable(role = Role.Button) { TrustedClock.dismissWarning() }.padding(vertical = 6.dp),
                        style = MaterialTheme.typography.labelLarge, color = colors.accent,
                    )
                }
                Spacer(Modifier.height(8.dp))
            }
            Text(stringResource(R.string.home_greeting, settings.name), style = MaterialTheme.typography.titleLarge, color = colors.text)
            Spacer(Modifier.height(6.dp))
            Text(stringResource(R.string.home_saved), style = MaterialTheme.typography.labelMedium, color = colors.muted)
            RollingText(
                formatMoney(moneyCents, settings.currency, locale),
                style = BigNumber.copy(fontFamily = PixelFont, fontWeight = FontWeight.Normal, fontSize = 44.sp),
                // Negative is shown honestly but calmly: no alarm red.
                color = if (moneyCents < 0) colors.muted else colors.accent,
            )
            Text(
                stringResource(R.string.home_total, formatMoney(totalCents, settings.currency, locale)),
                style = MaterialTheme.typography.bodySmall,
                color = colors.muted,
            )
            Spacer(Modifier.height(10.dp))
            Text(stringResource(R.string.home_smoke_free), style = MaterialTheme.typography.labelMedium, color = colors.muted)
            Text(
                stringResource(
                    R.string.home_timer,
                    elapsed / MS_PER_DAY,
                    elapsed % MS_PER_DAY / MS_PER_HOUR,
                    elapsed % MS_PER_HOUR / MS_PER_MINUTE,
                    elapsed % MS_PER_MINUTE / 1000,
                ),
                style = BigNumber.copy(fontSize = 20.sp),
                color = colors.text,
            )
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Stat(stringResource(R.string.home_sticks_avoided), sticks.toString(), colors, Modifier.weight(1f))
                Stat(stringResource(R.string.home_attempt), stringResource(R.string.home_attempt_number, attempt.number), colors, Modifier.weight(1f))
                Column(Modifier.weight(1.3f)) {
                    Stat(stringResource(R.string.home_to_tree), pluralStringResource(R.plurals.sticks_count, forest.sticksToNext, forest.sticksToNext), colors)
                    PixelProgressBar(progress.toFloat(), colors.accent, colors.track, colors.border, Modifier.fillMaxWidth().padding(top = 4.dp))
                }
            }
            forest.trees.firstOrNull { it.recoversAt != null }?.let { sick ->
                Spacer(Modifier.height(8.dp))
                Text(
                    stringResource(R.string.home_sick, stringResource(sick.species.label), formatDuration(sick.recoversAt!! - now)),
                    style = MaterialTheme.typography.bodySmall, color = colors.text,
                )
            }
            if (softCount > 0) {
                Spacer(Modifier.height(8.dp))
                Text(stringResource(R.string.home_soft_count, softCount), style = MaterialTheme.typography.bodySmall, color = colors.muted)
            }
        }

        Row(
            Modifier.align(Alignment.BottomCenter).padding(contentPadding).padding(12.dp).fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            PixelButton(stringResource(R.string.btn_soft), colors, Modifier.weight(1f)) { showSoft = true }
            PixelButton(stringResource(R.string.btn_full), colors, Modifier.weight(1f)) { showFull = true }
        }

        DebugSceneControls(container, debug, Modifier.align(Alignment.CenterEnd).padding(contentPadding).padding(12.dp))
    }

    if (showSoft) SoftRelapseDialog(attempt, container.now(), { showSoft = false }) { r ->
        showSoft = false
        scope.launch {
            val id = container.history.addSoftRelapse(r)
            val all = container.history.relapsesOf(attempt.id)
            proposal = RestartRule.check(all, r.copy(id = id), prices)
        }
    }
    if (showFull) FullRelapseDialog({ showFull = false }) {
        showFull = false
        scope.launch { container.history.fullRelapse(container.now()) }
    }
    proposal?.let { stats ->
        RestartProposalDialog(
            stats,
            onKeepGoing = {
                proposal = null
                scope.launch { container.history.declineRestart(attempt.id, container.now(), stats.packs, stats.sticks) }
            },
            onRestart = {
                proposal = null
                scope.launch { container.history.fullRelapse(container.now()) }
            },
        )
    }
}

/** Small translucent pixel-framed button that sits on the scene. */
@Composable
private fun PixelButton(text: String, colors: SceneChrome, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier
            .pixelFrame(colors.fill, colors.border, 2.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, style = MaterialTheme.typography.labelLarge, color = colors.text, maxLines = 1)
    }
}

@Composable
private fun Stat(label: String, value: String, colors: SceneChrome, modifier: Modifier = Modifier) {
    Column(modifier) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = colors.muted, maxLines = 1)
        Text(value, style = BigNumber.copy(fontSize = 18.sp), color = colors.text, maxLines = 1)
    }
}
