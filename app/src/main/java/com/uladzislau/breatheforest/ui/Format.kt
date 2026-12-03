package com.uladzislau.breatheforest.ui

import androidx.compose.runtime.Composable
import com.uladzislau.breatheforest.data.TrustedClock
import androidx.compose.runtime.State
import androidx.compose.runtime.produceState
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import com.uladzislau.breatheforest.R
import com.uladzislau.breatheforest.domain.Species
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.delay
import java.math.BigDecimal
import java.text.NumberFormat
import java.util.Currency
import java.util.Locale

/** Locale of the app UI (follows the in-app language, not only the system one). */
@Composable
fun appLocale(): Locale = LocalConfiguration.current.locales[0]

fun formatMoney(cents: Long, currency: String, locale: Locale): String =
    NumberFormat.getCurrencyInstance(locale).apply { this.currency = Currency.getInstance(currency) }
        .format(BigDecimal.valueOf(cents, 2))

/**
 * Wall-clock time that ticks on every whole second while the screen is visible.
 * Values are always read from the clock, never accumulated, so they stay right after sleep or restart.
 */
@Composable
fun rememberNow(): State<Long> {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    return produceState(TrustedClock.now(), lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                value = TrustedClock.now()
                delay(1000 - value % 1000)
            }
        }
    }
}

/** "2 d 5 h" or "3 h 10 min": a calm, rounded-up countdown. */
@Composable
fun formatDuration(ms: Long): String {
    val minutes = (ms.coerceAtLeast(0) + 59_999) / 60_000
    return if (minutes >= 24 * 60) stringResource(R.string.dur_days_hours, minutes / (24 * 60), minutes / 60 % 24)
    else stringResource(R.string.dur_hours_minutes, minutes / 60, minutes % 60)
}

fun formatDate(at: Long, locale: Locale): String =
    DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale)
        .format(Instant.ofEpochMilli(at).atZone(ZoneId.systemDefault()))

fun formatDateTime(at: Long, locale: Locale): String =
    DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT).withLocale(locale)
        .format(Instant.ofEpochMilli(at).atZone(ZoneId.systemDefault()))

val Species.label: Int
    get() = when (this) {
        Species.SPRUCE -> R.string.species_spruce
        Species.OAK -> R.string.species_oak
        Species.BIRCH -> R.string.species_birch
        Species.PINE -> R.string.species_pine
        Species.MAPLE -> R.string.species_maple
    }
