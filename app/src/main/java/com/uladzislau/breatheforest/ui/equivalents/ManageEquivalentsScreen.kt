package com.uladzislau.breatheforest.ui.equivalents

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.uladzislau.breatheforest.AppContainer
import com.uladzislau.breatheforest.R
import com.uladzislau.breatheforest.domain.EquivalentItem
import com.uladzislau.breatheforest.domain.EquivalentUnit
import com.uladzislau.breatheforest.domain.Input
import com.uladzislau.breatheforest.ui.appLocale
import com.uladzislau.breatheforest.ui.components.ForestButton
import com.uladzislau.breatheforest.ui.components.ForestCard
import com.uladzislau.breatheforest.ui.formatMoney
import kotlinx.coroutines.launch

private val EquivalentUnit.short: Int
    get() = when (this) {
        EquivalentUnit.PIECE -> R.string.unit_piece
        EquivalentUnit.KG -> R.string.unit_kg
        EquivalentUnit.LITER -> R.string.unit_l
    }

private val EquivalentUnit.typeLabel: Int
    get() = when (this) {
        EquivalentUnit.PIECE -> R.string.type_piece
        EquivalentUnit.KG -> R.string.type_kg
        EquivalentUnit.LITER -> R.string.type_l
    }

/** "My equivalents": add, rename, re-price, show/hide, reorder and delete items. */
@Composable
fun ManageEquivalentsScreen(container: AppContainer, currency: String, contentPadding: PaddingValues, onBack: () -> Unit) {
    val history by container.history.history.collectAsStateWithLifecycle(initialValue = null)
    val h = history ?: return
    val repo = container.history
    val scope = rememberCoroutineScope()
    val locale = appLocale()
    var adding by rememberSaveable { mutableStateOf(false) }
    var editing by rememberSaveable { mutableStateOf<Long?>(null) }
    var deleting by rememberSaveable { mutableStateOf<Long?>(null) }
    val items = h.items

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(contentPadding).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onBack) { Text(stringResource(R.string.back)) }
            Text(stringResource(R.string.eq_manage), style = MaterialTheme.typography.headlineSmall)
        }
        Text(stringResource(R.string.eq_price_note), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        items.forEachIndexed { i, item ->
            val price = h.pricesOf(item)?.prices?.last()?.priceCents
            ForestCard(Modifier.fillMaxWidth()) {
                Text(item.name, style = MaterialTheme.typography.titleMedium)
                if (price != null) {
                    Text(stringResource(R.string.per_unit, formatMoney(price, currency, locale), stringResource(item.unit.short)), style = MaterialTheme.typography.bodyMedium)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.eq_show), Modifier.weight(1f))
                    Switch(item.showOnHome, { scope.launch { repo.showItem(item.id, it) } })
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    FilledTonalIconButton({ scope.launch { repo.swapItems(item, items[i - 1]) } }, enabled = i > 0) { Text("↑") }
                    FilledTonalIconButton({ scope.launch { repo.swapItems(item, items[i + 1]) } }, enabled = i < items.lastIndex) { Text("↓") }
                    Row(Modifier.weight(1f), horizontalArrangement = Arrangement.End) {
                        TextButton({ editing = item.id }) { Text(stringResource(R.string.edit)) }
                        TextButton({ deleting = item.id }) { Text(stringResource(R.string.delete), color = MaterialTheme.colorScheme.error) }
                    }
                }
            }
        }
        ForestButton(stringResource(R.string.eq_add), { adding = true }, Modifier.fillMaxWidth())
    }

    if (adding) {
        ItemDialog(null, null, onDismiss = { adding = false }) { name, unit, cents ->
            adding = false
            scope.launch { repo.addItem(name, unit, cents, container.now()) }
        }
    }
    items.firstOrNull { it.id == editing }?.let { item ->
        val oldPrice = h.pricesOf(item)?.prices?.last()?.priceCents
        ItemDialog(item, oldPrice, onDismiss = { editing = null }) { name, _, cents ->
            editing = null
            scope.launch {
                if (name != item.name) repo.renameItem(item.id, name)
                if (cents != oldPrice) repo.setItemPrice(item.id, cents, container.now())
            }
        }
    }
    items.firstOrNull { it.id == deleting }?.let { item ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text(stringResource(R.string.eq_delete_title, item.name)) },
            text = { Text(stringResource(R.string.eq_delete_text)) },
            confirmButton = {
                TextButton({
                    deleting = null
                    scope.launch { repo.deleteItem(item.id) }
                }) { Text(stringResource(R.string.delete), color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton({ deleting = null }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

/** Add ([item] null) or edit. The type is fixed once the item exists: its history depends on it. */
@Composable
private fun ItemDialog(item: EquivalentItem?, priceCents: Long?, onDismiss: () -> Unit, onSave: (String, EquivalentUnit, Long) -> Unit) {
    var name by rememberSaveable { mutableStateOf(item?.name ?: "") }
    var unit by rememberSaveable { mutableStateOf(item?.unit ?: EquivalentUnit.PIECE) }
    var price by rememberSaveable { mutableStateOf(priceCents?.let { "%d.%02d".format(it / 100, it % 100) } ?: "") }
    val cents = Input.priceCents(price)
    val valid = name.isNotBlank() && cents != null

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(if (item == null) R.string.eq_add else R.string.edit)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    name, { name = it.take(60) },
                    label = { Text(stringResource(R.string.eq_name)) },
                    placeholder = { Text(stringResource(R.string.eq_name_hint)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (item == null) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        EquivalentUnit.entries.forEach { u ->
                            FilterChip(unit == u, { unit = u }, { Text(stringResource(u.typeLabel)) })
                        }
                    }
                }
                OutlinedTextField(
                    price, { price = it.take(12) },
                    label = { Text(stringResource(R.string.eq_price_for, stringResource(unit.short))) },
                    isError = price.isNotEmpty() && cents == null,
                    supportingText = if (item != null) {
                        { Text(stringResource(R.string.eq_price_note)) }
                    } else null,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = { TextButton({ onSave(name.trim(), unit, cents!!) }, enabled = valid) { Text(stringResource(R.string.save)) } },
        dismissButton = { TextButton(onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}
