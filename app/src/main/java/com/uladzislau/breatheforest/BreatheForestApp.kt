package com.uladzislau.breatheforest

import android.app.Application
import com.uladzislau.breatheforest.data.History
import com.uladzislau.breatheforest.data.HistoryRepository
import com.uladzislau.breatheforest.data.Settings
import com.uladzislau.breatheforest.data.ThemeMode
import com.uladzislau.breatheforest.domain.Backup
import com.uladzislau.breatheforest.domain.BackupData
import com.uladzislau.breatheforest.domain.BackupSettings
import com.uladzislau.breatheforest.data.SettingsStore
import com.uladzislau.breatheforest.data.TrustedClock
import com.uladzislau.breatheforest.data.db.AppDatabase
import androidx.glance.appwidget.updateAll
import com.uladzislau.breatheforest.notify.MilestoneScheduler
import com.uladzislau.breatheforest.widget.BreatheWidget
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

/** Manual dependency container: one instance of each store for the whole app. */
class AppContainer(private val app: Application) {
    val settings = SettingsStore(app)
    val history = HistoryRepository(AppDatabase.create(app))
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    /** Keeps the milestone plan in step with every change of history or settings. */
    fun start() {
        scope.launch {
            combine(history.history, settings.settings) { h, s -> h to s }.collectLatest { (h, s) ->
                MilestoneScheduler.schedule(app, h, s, now())
                BreatheWidget().updateAll(app)
            }
        }
    }

    /** The one source of "now" for anything that is saved. */
    fun now(): Long = TrustedClock.now()

    /** Signs export files; set per build (see app/build.gradle.kts), so it is not in the sources. */
    val backupKey: ByteArray = BuildConfig.BACKUP_HMAC_KEY.toByteArray()

    fun export(h: History, s: Settings): String = Backup.encode(
        BackupData(
            exportedAt = now(),
            settings = BackupSettings(s.name, s.currency, s.sticksPerTree, s.theme.name, s.notifications),
            attempts = h.attempts, prices = h.prices?.changes.orEmpty(), relapses = h.relapses, declined = h.declined,
            items = h.items, itemPrices = h.itemPrices, sentMilestones = h.sentMilestones,
        ),
        backupKey,
    )

    /** Replaces everything with a checked backup. */
    suspend fun import(d: BackupData) {
        history.replaceAll(d)
        val s = d.settings
        settings.restore(s.name, s.currency, s.sticksPerTree, runCatching { ThemeMode.valueOf(s.theme) }.getOrDefault(ThemeMode.SYSTEM), s.notifications)
    }

    /** "Reset everything": all history, items and settings; the app returns to onboarding. */
    suspend fun resetAll() {
        history.clearAll()
        settings.clear()
    }
}

class BreatheForestApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        TrustedClock.init(this)
        MilestoneScheduler.createChannel(this)
        container = AppContainer(this)
        container.start()
    }
}
