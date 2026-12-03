package com.uladzislau.breatheforest.notify

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.uladzislau.breatheforest.BreatheForestApp
import com.uladzislau.breatheforest.MainActivity
import com.uladzislau.breatheforest.R
import com.uladzislau.breatheforest.data.History
import com.uladzislau.breatheforest.data.Settings
import com.uladzislau.breatheforest.domain.Equivalents
import com.uladzislau.breatheforest.domain.Milestones
import com.uladzislau.breatheforest.domain.Savings
import com.uladzislau.breatheforest.ui.equivalents.amountText
import com.uladzislau.breatheforest.ui.equivalents.pricesOf
import com.uladzislau.breatheforest.ui.formatMoney
import kotlinx.coroutines.flow.first
import java.util.concurrent.TimeUnit
import kotlin.math.max

/** Plans one WorkManager job for the moment the next money milestone of the current attempt is reached. */
object MilestoneScheduler {
    private const val WORK = "milestone"
    const val CHANNEL = "milestones"

    fun createChannel(context: Context) {
        if (Build.VERSION.SDK_INT < 26) return
        val channel = NotificationChannel(CHANNEL, context.getString(R.string.notif_channel), NotificationManager.IMPORTANCE_DEFAULT)
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    /** Called whenever history or settings change; replaces the previous plan. */
    fun schedule(context: Context, h: History, s: Settings, now: Long) {
        val wm = WorkManager.getInstance(context)
        val attempt = h.current
        val prices = h.prices
        if (!s.onboarded || !s.notifications || attempt == null || prices == null) return run { wm.cancelUniqueWork(WORK) }
        val saved = Savings.attemptMoney(attempt, h.relapses, prices, now)
        val cents = Savings.toCents(saved)
        val sent = h.sentMilestones.filter { it.attemptId == attempt.id }.map { it.amountCents }.toSet()
        val at = if (Milestones.due(cents, sent).isNotEmpty()) now
        else Milestones.reachTime(Milestones.next(cents, sent), saved, prices.at(now).moneyPerMs, now) ?: return run { wm.cancelUniqueWork(WORK) }
        val request = OneTimeWorkRequestBuilder<MilestoneWorker>().setInitialDelay(max(0, at - now), TimeUnit.MILLISECONDS).build()
        wm.enqueueUniqueWork(WORK, ExistingWorkPolicy.REPLACE, request)
    }
}

/** Sends the largest reached milestone once and marks every reached one as sent for this attempt. */
class MilestoneWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val container = (applicationContext as BreatheForestApp).container
        val h = container.history.history.first()
        val s = container.settings.settings.first()
        val attempt = h.current ?: return Result.success()
        val prices = h.prices ?: return Result.success()
        if (!s.notifications) return Result.success()
        val now = container.now()
        val cents = Savings.toCents(Savings.attemptMoney(attempt, h.relapses, prices, now))
        val due = Milestones.due(cents, h.sentMilestones.filter { it.attemptId == attempt.id }.map { it.amountCents }.toSet())
        if (due.isEmpty()) {
            // Woke up a bit early (rounding): plan again.
            MilestoneScheduler.schedule(applicationContext, h, s, now)
            return Result.success()
        }
        notify(h, s, due.last(), now)
        // Saving triggers the history flow, which plans the next milestone.
        container.history.markMilestonesSent(attempt.id, due, now)
        return Result.success()
    }

    private fun notify(h: History, s: Settings, amountCents: Long, now: Long) {
        val ctx = applicationContext
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return
        val res = ctx.resources
        val locale = res.configuration.locales[0]
        val title = res.getString(R.string.notif_title, s.name, formatMoney(amountCents, s.currency, locale))
        // One equivalent, if the user has any shown items: "That's 5 pcs — Nutella".
        val text = h.items.firstOrNull { it.showOnHome }?.let { item ->
            val p = h.pricesOf(item) ?: return@let null
            val value = Equivalents.forAttempt(h.current!!, h.relapses, h.prices!!, p, now)
            res.getString(R.string.notif_equivalent, amountText(res, value, item.unit, locale), item.name)
        }
        val open = PendingIntent.getActivity(
            ctx, 0, Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val n = NotificationCompat.Builder(ctx, MilestoneScheduler.CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_tree)
            .setContentTitle(title)
            .apply { if (text != null) setContentText(text) }
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        NotificationManagerCompat.from(ctx).notify(amountCents.toInt(), n)
    }
}
