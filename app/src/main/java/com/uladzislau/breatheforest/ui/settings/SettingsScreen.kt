package com.uladzislau.breatheforest.ui.settings

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.core.os.LocaleListCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.uladzislau.breatheforest.AppContainer
import com.uladzislau.breatheforest.R
import com.uladzislau.breatheforest.data.Settings
import com.uladzislau.breatheforest.data.ThemeMode
import com.uladzislau.breatheforest.domain.Input
import com.uladzislau.breatheforest.ui.appLocale
import com.uladzislau.breatheforest.ui.components.ForestCard
import com.uladzislau.breatheforest.ui.formatMoney
import com.uladzislau.breatheforest.ui.onboarding.NumberField
import com.uladzislau.breatheforest.ui.onboarding.STICKS_PER_DAY
import com.uladzislau.breatheforest.ui.onboarding.STICKS_PER_PACK
import kotlinx.coroutines.launch

private enum class Dialog { NAME, HABIT, THEME, LANGUAGE, RESET1, RESET2 }

/** Language tags offered in settings; "" follows the system. */
private val LANGUAGES = listOf("" to R.string.lang_system, "en" to R.string.lang_en, "ru" to R.string.lang_ru)

@Composable
fun SettingsScreen(
    container: AppContainer,
    settings: Settings,
    contentPadding: PaddingValues,
    onManageItems: () -> Unit,
) {
    val history by container.history.history.collectAsStateWithLifecycle(initialValue = null)
    val price = history?.prices?.changes?.last() ?: return
    val scope = rememberCoroutineScope()
    val locale = appLocale()
    var dialog by rememberSaveable { mutableStateOf<Dialog?>(null) }
    val notifyPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        scope.launch { container.settings.setNotifications(granted) }
    }
    val language = AppCompatDelegate.getApplicationLocales().toLanguageTags().substringBefore('-')

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(contentPadding).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(stringResource(R.string.tab_settings), style = MaterialTheme.typography.headlineSmall)
        ForestCard(Modifier.fillMaxWidth()) {
            SettingRow(R.string.set_name, settings.name) { dialog = Dialog.NAME }
        }
        ForestCard(Modifier.fillMaxWidth()) {
            SettingRow(R.string.onb_pack_price, formatMoney(price.packPriceCents, settings.currency, locale)) { dialog = Dialog.HABIT }
            SettingRow(R.string.onb_sticks_per_pack, price.sticksPerPack.toString()) { dialog = Dialog.HABIT }
            SettingRow(R.string.onb_sticks_per_day, price.sticksPerDay.toString()) { dialog = Dialog.HABIT }
            SettingRow(R.string.onb_currency, settings.currency, onClick = null)
            Text(stringResource(R.string.set_habit_note), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        ForestCard(Modifier.fillMaxWidth()) {
            SettingRow(R.string.eq_manage, "›", onClick = onManageItems)
        }
        ForestCard(Modifier.fillMaxWidth()) {
            SettingRow(R.string.set_theme, stringResource(settings.theme.label)) { dialog = Dialog.THEME }
            SettingRow(R.string.set_language, stringResource(LANGUAGES.firstOrNull { it.first == language }?.second ?: R.string.lang_system)) { dialog = Dialog.LANGUAGE }
            Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.set_notifications), Modifier.weight(1f))
                Switch(settings.notifications, { on ->
                    if (on && Build.VERSION.SDK_INT >= 33) notifyPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                    else scope.launch { container.settings.setNotifications(on) }
                })
            }
        }
        DataSection(container, settings)
        ForestCard(Modifier.fillMaxWidth()) {
            SettingRow(R.string.set_reset, "", danger = true) { dialog = Dialog.RESET1 }
        }
    }

    when (dialog) {
        Dialog.NAME -> TextDialog(R.string.set_name, settings.name, { dialog = null }) { name ->
            dialog = null
            scope.launch { container.settings.setName(name) }
        }
        Dialog.HABIT -> HabitDialog(price.packPriceCents, price.sticksPerPack, price.sticksPerDay, { dialog = null }) { cents, perPack, perDay ->
            dialog = null
            scope.launch { container.history.changePrice(cents, perPack, perDay, container.now()) }
        }
        Dialog.THEME -> ChoiceDialog(R.string.set_theme, ThemeMode.entries.map { it to it.label }, settings.theme, { dialog = null }) {
            dialog = null
            scope.launch { container.settings.setTheme(it) }
        }
        Dialog.LANGUAGE -> ChoiceDialog(R.string.set_language, LANGUAGES, language.takeIf { l -> LANGUAGES.any { it.first == l } } ?: "", { dialog = null }) {
            dialog = null
            AppCompatDelegate.setApplicationLocales(if (it.isEmpty()) LocaleListCompat.getEmptyLocaleList() else LocaleListCompat.forLanguageTags(it))
        }
        Dialog.RESET1 -> AlertDialog(
            onDismissRequest = { dialog = null },
            title = { Text(stringResource(R.string.set_reset)) },
            text = { Text(stringResource(R.string.reset_text)) },
            confirmButton = { TextButton({ dialog = Dialog.RESET2 }) { Text(stringResource(R.string.onb_next), color = MaterialTheme.colorScheme.error) } },
            dismissButton = { TextButton({ dialog = null }) { Text(stringResource(R.string.cancel)) } },
        )
        Dialog.RESET2 -> ResetConfirmDialog({ dialog = null }) {
            dialog = null
            scope.launch {
                container.resetAll()
            }
        }
        null -> Unit
    }
}

private val ThemeMode.label: Int
    get() = when (this) {
        ThemeMode.SYSTEM -> R.string.theme_system
        ThemeMode.LIGHT -> R.string.theme_light
        ThemeMode.DARK -> R.string.theme_dark
    }

@Composable
private fun SettingRow(label: Int, value: String, danger: Boolean = false, onClick: (() -> Unit)?) {
    Row(
        Modifier.fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            stringResource(label), Modifier.weight(1f),
            color = if (danger) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
        )
        Text(value, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun TextDialog(title: Int, initial: String, onDismiss: () -> Unit, onSave: (String) -> Unit) {
    var text by rememberSaveable { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(title)) },
        text = { OutlinedTextField(text, { text = it.take(40) }, singleLine = true, modifier = Modifier.fillMaxWidth()) },
        confirmButton = { TextButton({ onSave(text.trim()) }, enabled = text.isNotBlank()) { Text(stringResource(R.string.save)) } },
        dismissButton = { TextButton(onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

@Composable
private fun HabitDialog(priceCents: Long, perPack: Int, perDay: Int, onDismiss: () -> Unit, onSave: (Long, Int, Int) -> Unit) {
    var price by rememberSaveable { mutableStateOf("%d.%02d".format(priceCents / 100, priceCents % 100)) }
    var pack by rememberSaveable { mutableStateOf(perPack.toString()) }
    var day by rememberSaveable { mutableStateOf(perDay.toString()) }
    val cents = Input.priceCents(price)
    val p = Input.intIn(pack, STICKS_PER_PACK)
    val d = Input.intIn(day, STICKS_PER_DAY)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.set_habit)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(stringResource(R.string.set_habit_note), style = MaterialTheme.typography.bodySmall)
                NumberField(price, { price = it }, stringResource(R.string.onb_pack_price), stringResource(R.string.err_price).takeIf { cents == null }, decimal = true)
                NumberField(pack, { pack = it }, stringResource(R.string.onb_sticks_per_pack),
                    stringResource(R.string.err_int_range, STICKS_PER_PACK.first, STICKS_PER_PACK.last).takeIf { p == null })
                NumberField(day, { day = it }, stringResource(R.string.onb_sticks_per_day),
                    stringResource(R.string.err_int_range, STICKS_PER_DAY.first, STICKS_PER_DAY.last).takeIf { d == null })
            }
        },
        confirmButton = {
            val changed = cents != priceCents || p != perPack || d != perDay
            TextButton({ onSave(cents!!, p!!, d!!) }, enabled = cents != null && p != null && d != null && changed) { Text(stringResource(R.string.save)) }
        },
        dismissButton = { TextButton(onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

@Composable
private fun <T> ChoiceDialog(title: Int, options: List<Pair<T, Int>>, selected: T, onDismiss: () -> Unit, onPick: (T) -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(title)) },
        text = {
            Column {
                options.forEach { (value, label) ->
                    Row(
                        Modifier.fillMaxWidth().selectable(value == selected, role = Role.RadioButton) { onPick(value) }.padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(value == selected, onClick = null)
                        Text(stringResource(label), Modifier.padding(start = 12.dp))
                    }
                }
            }
        },
        confirmButton = { TextButton(onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

/** Second step of the reset: the user types RESET or СБРОС. */
@Composable
private fun ResetConfirmDialog(onDismiss: () -> Unit, onConfirm: () -> Unit) {
    var word by rememberSaveable { mutableStateOf("") }
    val ok = word.trim().uppercase() in setOf("RESET", "СБРОС")
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.set_reset)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.reset_type_word))
                OutlinedTextField(word, { word = it.take(10) }, singleLine = true, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = { TextButton(onConfirm, enabled = ok) { Text(stringResource(R.string.reset_confirm), color = MaterialTheme.colorScheme.error) } },
        dismissButton = { TextButton(onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}
