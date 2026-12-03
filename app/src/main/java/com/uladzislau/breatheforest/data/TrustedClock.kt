package com.uladzislau.breatheforest.data

import android.content.Context
import android.content.SharedPreferences
import android.os.SystemClock
import androidx.core.content.edit
import com.uladzislau.breatheforest.domain.ClockGuard
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * The app's only "now". If the phone clock is moved back, time continues from the last trusted
 * moment (measured with elapsedRealtime) instead of jumping; big jumps either way raise a warning.
 */
object TrustedClock {
    private var prefs: SharedPreferences? = null
    private var anchor: ClockGuard.Anchor? = null
    private var savedAt = 0L
    private val _warning = MutableStateFlow<ClockGuard.Warning?>(null)
    val warning: StateFlow<ClockGuard.Warning?> = _warning

    fun init(context: Context) {
        val p = context.getSharedPreferences("clock", Context.MODE_PRIVATE)
        prefs = p
        if (p.contains("wall")) anchor = ClockGuard.Anchor(p.getLong("wall", 0), p.getLong("elapsed", 0))
        now()
    }

    @Synchronized
    fun now(): Long {
        val r = ClockGuard.check(anchor, System.currentTimeMillis(), SystemClock.elapsedRealtime())
        anchor = r.anchor
        when (r.warning) {
            ClockGuard.Warning.MOVED_BACK, ClockGuard.Warning.MOVED_FORWARD -> _warning.value = r.warning
            // A backward warning lasts while the clock is still behind; a forward one until dismissed.
            null -> if (_warning.value == ClockGuard.Warning.MOVED_BACK) _warning.value = null
        }
        // Saving once a minute is enough: the anchor only needs to survive restarts.
        if (r.trustedNow - savedAt > 60_000 || r.warning != null) {
            savedAt = r.trustedNow
            prefs?.edit { putLong("wall", r.anchor.wall); putLong("elapsed", r.anchor.elapsed) }
        }
        return r.trustedNow
    }

    fun dismissWarning() {
        _warning.value = null
    }
}
