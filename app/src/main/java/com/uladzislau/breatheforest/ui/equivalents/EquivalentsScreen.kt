package com.uladzislau.breatheforest.ui.equivalents

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import android.content.res.Resources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.uladzislau.breatheforest.AppContainer
import com.uladzislau.breatheforest.R
import com.uladzislau.breatheforest.data.History
import com.uladzislau.breatheforest.domain.EquivalentItem
import com.uladzislau.breatheforest.domain.EquivalentUnit
import com.uladzislau.breatheforest.domain.Equivalents
import com.uladzislau.breatheforest.ui.appLocale
import com.uladzislau.breatheforest.ui.components.ForestButton
import com.uladzislau.breatheforest.ui.components.ForestCard
import com.uladzislau.breatheforest.ui.rememberNow
import com.uladzislau.breatheforest.ui.theme.BigNumber
import java.text.DecimalFormat
import java.text.NumberFormat
import java.util.Locale

/** Price history of [item] from the snapshot, or null if it has none yet. */
fun History.pricesOf(item: EquivalentItem): Equivalents.ItemPrices? =
    itemPrices.filter { it.itemId == item.id }.takeIf { it.isNotEmpty() }?.let(Equivalents::ItemPrices)

/** "3 pcs" for piece items (whole), "4.25 kg" for weight and volume. Also used outside Compose (notifications). */
fun amountText(res: Resources, value: Double, unit: EquivalentUnit, locale: Locale): String = when (unit) {
    EquivalentUnit.PIECE -> Equivalents.pieces(value).first.let { res.getQuantityString(R.plurals.pieces_count, it.coerceAtMost(Int.MAX_VALUE.toLong()).toInt(), it) }
    EquivalentUnit.KG -> res.getString(R.string.amount_kg, decimals(value, locale))
    EquivalentUnit.LITER -> res.getString(R.string.amount_l, decimals(value, locale))
}

@Composable
fun formatAmount(value: Double, unit: EquivalentUnit, locale: Locale): String {
    LocalConfiguration.current // re-read on language change
    return amountText(LocalContext.current.resources, value, unit, locale)
}

/** Uses the money's separators, so "€0.08" and "0.01 kg" on one screen never disagree. */
internal fun decimals(value: Double, locale: Locale): String {
    val money = (NumberFormat.getCurrencyInstance(locale) as? DecimalFormat)?.decimalFormatSymbols
    return NumberFormat.getNumberInstance(locale).apply {
        minimumFractionDigits = 1
        maximumFractionDigits = 2
        if (this is DecimalFormat && money != null) decimalFormatSymbols = decimalFormatSymbols.apply {
            decimalSeparator = money.monetaryDecimalSeparator
            groupingSeparator = money.monetaryGroupingSeparator
        }
    }.format(value)
}

/** The "Comparisons" tab: savings of this attempt and of all time, in the user's own items. */
@Composable
fun EquivalentsScreen(container: AppContainer, contentPadding: PaddingValues, onManage: () -> Unit) {
    val history by container.history.history.collectAsStateWithLifecycle(initialValue = null)
    val now by rememberNow()
    val h = history ?: return
    val prices = h.prices ?: return
    val locale = appLocale()
    val shown = h.items.filter { it.showOnHome }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(contentPadding).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(stringResource(R.string.eq_title), style = MaterialTheme.typography.headlineSmall)
        Text(stringResource(R.string.eq_subtitle), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (shown.isEmpty()) {
            ForestCard(Modifier.fillMaxWidth()) {
                Text(stringResource(if (h.items.isEmpty()) R.string.eq_empty else R.string.eq_all_hidden))
            }
        }
        for (item in shown) {
            val itemPrices = h.pricesOf(item) ?: continue
            val current = h.current?.let { Equivalents.forAttempt(it, h.relapses, prices, itemPrices, now) } ?: 0.0
            val total = Equivalents.total(h.attempts, h.relapses, prices, itemPrices, now)
            ForestCard(Modifier.fillMaxWidth()) {
                Text(item.name, style = MaterialTheme.typography.titleMedium)
                Text(formatAmount(current, item.unit, locale), style = BigNumber.copy(fontSize = 32.sp), color = MaterialTheme.colorScheme.primary)
                if (item.unit == EquivalentUnit.PIECE) {
                    LinearProgressIndicator(
                        progress = { Equivalents.pieces(current).second.toFloat() },
                        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                    )
                }
                Text(
                    stringResource(R.string.eq_all_time, formatAmount(total, item.unit, locale)),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        ForestButton(stringResource(R.string.eq_manage), onManage, Modifier.fillMaxWidth(), primary = h.items.isEmpty())
    }
}
