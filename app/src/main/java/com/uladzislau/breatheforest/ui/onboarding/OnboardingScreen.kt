package com.uladzislau.breatheforest.ui.onboarding

import android.Manifest
import com.uladzislau.breatheforest.data.TrustedClock
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.uladzislau.breatheforest.AppContainer
import com.uladzislau.breatheforest.R
import com.uladzislau.breatheforest.domain.ForestEngine
import com.uladzislau.breatheforest.domain.Input
import com.uladzislau.breatheforest.ui.components.ForestButton
import com.uladzislau.breatheforest.ui.components.ForestCard
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.Currency
import java.util.Date

private val CURRENCIES = listOf(
    "EUR", "USD", "GBP", "PLN", "CZK", "CHF", "SEK", "NOK", "DKK", "HUF", "RON", "BGN",
    "UAH", "BYN", "RUB", "KZT", "GEL", "TRY", "CAD", "AUD", "JPY",
)
internal val STICKS_PER_DAY = 1..200
internal val STICKS_PER_PACK = 1..100

@Composable
fun OnboardingScreen(container: AppContainer) {
    var page by rememberSaveable { mutableIntStateOf(0) }
    var name by rememberSaveable { mutableStateOf("") }
    var perDay by rememberSaveable { mutableStateOf("") }
    var packPrice by rememberSaveable { mutableStateOf("") }
    var perPack by rememberSaveable { mutableStateOf("20") }
    var currency by rememberSaveable { mutableStateOf("EUR") }
    var perTree by rememberSaveable { mutableIntStateOf(ForestEngine.MIN_STICKS_PER_TREE) }
    var quitAt by rememberSaveable { mutableLongStateOf(TrustedClock.now()) }
    var saving by rememberSaveable { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    fun finish() {
        if (saving) return
        saving = true
        val now = TrustedClock.now()
        scope.launch {
            container.history.startFirstAttempt(
                quitAt = quitAt.coerceAtMost(now),
                now = now,
                packPriceCents = Input.priceCents(packPrice)!!,
                sticksPerPack = Input.intIn(perPack, STICKS_PER_PACK)!!,
                sticksPerDay = Input.intIn(perDay, STICKS_PER_DAY)!!,
            )
            // Written last: until it is set, the app shows onboarding again.
            container.settings.completeOnboarding(name.trim(), currency, perTree)
        }
    }

    // The answer does not matter: the app works without notifications.
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { finish() }

    BackHandler(enabled = page > 0) { page-- }

    Column(
        Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        PageDots(page, 3)
        when (page) {
            0 -> NamePage(name) { name = it }
            1 -> HabitPage(
                perDay, { perDay = it },
                packPrice, { packPrice = it },
                perPack, { perPack = it },
                currency, { currency = it },
            )
            else -> ForestPage(perTree, { perTree = it }, quitAt, { quitAt = it })
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            if (page > 0) ForestButton(stringResource(R.string.onb_back), { page-- }, Modifier.weight(1f), primary = false)
            when (page) {
                0 -> ForestButton(stringResource(R.string.onb_next), { page++ }, Modifier.weight(1f), enabled = name.isNotBlank())
                1 -> ForestButton(
                    stringResource(R.string.onb_next), { page++ }, Modifier.weight(1f),
                    enabled = Input.intIn(perDay, STICKS_PER_DAY) != null && Input.priceCents(packPrice) != null &&
                        Input.intIn(perPack, STICKS_PER_PACK) != null,
                )
                else -> ForestButton(
                    stringResource(R.string.onb_start),
                    {
                        if (Build.VERSION.SDK_INT >= 33) permission.launch(Manifest.permission.POST_NOTIFICATIONS) else finish()
                    },
                    Modifier.weight(1f),
                    enabled = !saving && quitAt <= TrustedClock.now(),
                )
            }
        }
    }
}

@Composable
private fun PageDots(page: Int, count: Int) {
    val c = MaterialTheme.colorScheme
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        repeat(count) {
            Box(Modifier.size(width = 28.dp, height = 8.dp).background(if (it <= page) c.primary else c.surfaceVariant, CircleShape))
        }
    }
}

@Composable
private fun NamePage(name: String, onName: (String) -> Unit) {
    Text(stringResource(R.string.onb_welcome_title), style = MaterialTheme.typography.headlineMedium)
    Text(stringResource(R.string.onb_welcome_text), style = MaterialTheme.typography.bodyLarge)
    OutlinedTextField(
        value = name,
        onValueChange = { onName(it.take(40)) },
        label = { Text(stringResource(R.string.onb_name_label)) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Done),
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun HabitPage(
    perDay: String, onPerDay: (String) -> Unit,
    packPrice: String, onPackPrice: (String) -> Unit,
    perPack: String, onPerPack: (String) -> Unit,
    currency: String, onCurrency: (String) -> Unit,
) {
    Text(stringResource(R.string.onb_habit_title), style = MaterialTheme.typography.headlineMedium)
    Text(stringResource(R.string.onb_habit_text), style = MaterialTheme.typography.bodyMedium)
    NumberField(perDay, onPerDay, stringResource(R.string.onb_sticks_per_day),
        stringResource(R.string.err_int_range, STICKS_PER_DAY.first, STICKS_PER_DAY.last).takeIf { perDay.isNotEmpty() && Input.intIn(perDay, STICKS_PER_DAY) == null })
    NumberField(packPrice, onPackPrice, stringResource(R.string.onb_pack_price),
        stringResource(R.string.err_price).takeIf { packPrice.isNotEmpty() && Input.priceCents(packPrice) == null }, decimal = true)
    NumberField(perPack, onPerPack, stringResource(R.string.onb_sticks_per_pack),
        stringResource(R.string.err_int_range, STICKS_PER_PACK.first, STICKS_PER_PACK.last).takeIf { perPack.isNotEmpty() && Input.intIn(perPack, STICKS_PER_PACK) == null })
    CurrencyPicker(currency, onCurrency)
    Text(stringResource(R.string.onb_currency_note), style = MaterialTheme.typography.bodySmall)
}

@Composable
internal fun NumberField(value: String, onChange: (String) -> Unit, label: String, error: String?, decimal: Boolean = false) {
    OutlinedTextField(
        value = value,
        onValueChange = { onChange(it.take(10)) },
        label = { Text(label) },
        singleLine = true,
        isError = error != null,
        supportingText = error?.let { { Text(it) } },
        keyboardOptions = KeyboardOptions(keyboardType = if (decimal) KeyboardType.Decimal else KeyboardType.Number, imeAction = ImeAction.Next),
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun CurrencyPicker(currency: String, onCurrency: (String) -> Unit) {
    var open by rememberSaveable { mutableStateOf(false) }
    Column {
        Text(stringResource(R.string.onb_currency), style = MaterialTheme.typography.labelLarge)
        Box {
            ForestButton("$currency  ${Currency.getInstance(currency).symbol}", { open = true }, primary = false)
            DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                CURRENCIES.forEach { code ->
                    DropdownMenuItem(
                        text = { Text("$code  ${Currency.getInstance(code).symbol}") },
                        onClick = { onCurrency(code); open = false },
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ForestPage(perTree: Int, onPerTree: (Int) -> Unit, quitAt: Long, onQuitAt: (Long) -> Unit) {
    Text(stringResource(R.string.onb_forest_title), style = MaterialTheme.typography.headlineMedium)

    ForestCard(Modifier.fillMaxWidth()) {
        Text(stringResource(R.string.onb_sticks_per_tree, perTree), style = MaterialTheme.typography.bodyLarge)
        Slider(
            value = perTree.toFloat(),
            onValueChange = { onPerTree(it.toInt()) },
            valueRange = ForestEngine.MIN_STICKS_PER_TREE.toFloat()..ForestEngine.MAX_STICKS_PER_TREE.toFloat(),
            steps = ForestEngine.MAX_STICKS_PER_TREE - ForestEngine.MIN_STICKS_PER_TREE - 1,
        )
        Text(stringResource(R.string.onb_sticks_per_tree_note), style = MaterialTheme.typography.bodySmall)
    }

    var pickDate by rememberSaveable { mutableStateOf(false) }
    var pickTime by rememberSaveable { mutableStateOf(false) }
    val zone = ZoneId.systemDefault()
    val local = Instant.ofEpochMilli(quitAt).atZone(zone)
    val context = LocalContext.current
    val shown = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(quitAt))

    ForestCard(Modifier.fillMaxWidth()) {
        Text(stringResource(R.string.onb_quit_time), style = MaterialTheme.typography.titleMedium)
        Text(shown, style = MaterialTheme.typography.headlineSmall)
        if (quitAt > TrustedClock.now()) {
            Text(stringResource(R.string.onb_quit_future), color = MaterialTheme.colorScheme.error)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton({ pickDate = true }) { Text(stringResource(R.string.onb_pick_date)) }
            TextButton({ pickTime = true }) { Text(stringResource(R.string.onb_pick_time)) }
        }
    }

    Text(stringResource(R.string.onb_notifications_text), style = MaterialTheme.typography.bodyMedium)

    if (pickDate) {
        // DatePicker works with UTC midnights; today in UTC terms is the last selectable day.
        val todayUtc = LocalDate.now(zone).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        val state = rememberDatePickerState(
            initialSelectedDateMillis = local.toLocalDate().atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
            selectableDates = object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long) = utcTimeMillis <= todayUtc
            },
        )
        DatePickerDialog(
            onDismissRequest = { pickDate = false },
            confirmButton = {
                TextButton({
                    state.selectedDateMillis?.let {
                        val date = Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()
                        onQuitAt(date.atTime(local.toLocalTime()).atZone(zone).toInstant().toEpochMilli())
                    }
                    pickDate = false
                }) { Text(stringResource(android.R.string.ok)) }
            },
            dismissButton = { TextButton({ pickDate = false }) { Text(stringResource(android.R.string.cancel)) } },
        ) { DatePicker(state) }
    }

    if (pickTime) {
        val state = rememberTimePickerState(local.hour, local.minute, android.text.format.DateFormat.is24HourFormat(context))
        AlertDialog(
            onDismissRequest = { pickTime = false },
            text = { TimePicker(state) },
            confirmButton = {
                TextButton({
                    onQuitAt(local.toLocalDate().atTime(LocalTime.of(state.hour, state.minute)).atZone(zone).toInstant().toEpochMilli())
                    pickTime = false
                }) { Text(stringResource(android.R.string.ok)) }
            },
            dismissButton = { TextButton({ pickTime = false }) { Text(stringResource(android.R.string.cancel)) } },
        )
    }
}
