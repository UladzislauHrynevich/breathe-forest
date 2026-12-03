package com.uladzislau.breatheforest.widget

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalSize
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.color.ColorProvider
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import com.uladzislau.breatheforest.BreatheForestApp
import com.uladzislau.breatheforest.MainActivity
import com.uladzislau.breatheforest.R
import com.uladzislau.breatheforest.domain.ForestEngine
import com.uladzislau.breatheforest.domain.MS_PER_DAY
import com.uladzislau.breatheforest.domain.Savings
import com.uladzislau.breatheforest.ui.forest.TreeSprites
import com.uladzislau.breatheforest.ui.formatMoney
import com.uladzislau.breatheforest.ui.pixel.Sprite
import kotlinx.coroutines.flow.first

/** Home-screen widget: money of the current attempt, smoke-free days and the growing tree. */
class BreatheWidget : GlanceAppWidget() {
    // 2×2 (square) and 4×1 (wide strip) layouts.
    override val sizeMode = SizeMode.Responsive(setOf(SMALL, WIDE))

    private class Data(val money: String, val days: String, val tree: Bitmap?)

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val container = (context.applicationContext as BreatheForestApp).container
        val h = container.history.history.first()
        val s = container.settings.settings.first()
        val attempt = h.current
        val prices = h.prices
        val data = if (!s.onboarded || attempt == null || prices == null) null else {
            val now = container.now()
            val locale = context.resources.configuration.locales[0]
            val forest = ForestEngine.compute(h.attempts, h.relapses, prices, s.sticksPerTree, now)
            val species = ForestEngine.species(forest.trees.size + 1)
            val sprite = TreeSprites.growing(species, forest.progress)
            val days = ((now - attempt.startAt).coerceAtLeast(0) / MS_PER_DAY).toInt()
            Data(
                formatMoney(Savings.toCents(Savings.attemptMoney(attempt, h.relapses, prices, now)), s.currency, locale),
                context.resources.getQuantityString(R.plurals.widget_days, days, days),
                sprite.toBitmap(),
            )
        }
        provideContent { Content(data) }
    }

    @Composable
    private fun Content(data: Data?) {
        val wide = LocalSize.current.width >= WIDE.width
        val base = GlanceModifier.fillMaxSize().background(BG).cornerRadius(20.dp)
            .clickable(actionStartActivity<MainActivity>()).padding(12.dp)
        if (data == null) {
            Column(base, verticalAlignment = Alignment.CenterVertically, horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Breathe Forest", style = TextStyle(color = TEXT, fontWeight = FontWeight.Bold))
            }
            return
        }
        val tree: @Composable (Int) -> Unit = { size ->
            data.tree?.let { Image(ImageProvider(it), contentDescription = null, modifier = GlanceModifier.size(size.dp)) }
        }
        if (wide) {
            Row(base, verticalAlignment = Alignment.CenterVertically) {
                tree(40)
                Spacer(GlanceModifier.width(10.dp))
                Text(data.money, style = TextStyle(color = ACCENT, fontSize = 22.sp, fontWeight = FontWeight.Bold))
                Spacer(GlanceModifier.defaultWeight())
                Text(data.days, style = TextStyle(color = TEXT, fontSize = 14.sp))
            }
        } else {
            Column(base, verticalAlignment = Alignment.CenterVertically, horizontalAlignment = Alignment.CenterHorizontally) {
                tree(56)
                Text(data.money, style = TextStyle(color = ACCENT, fontSize = 20.sp, fontWeight = FontWeight.Bold))
                Text(data.days, style = TextStyle(color = TEXT, fontSize = 13.sp))
            }
        }
    }

    companion object {
        val SMALL = DpSize(110.dp, 110.dp)
        val WIDE = DpSize(250.dp, 50.dp)
        private val BG = ColorProvider(day = Color(0xF2FFF6E3), night = Color(0xF2131A2C))
        private val TEXT = ColorProvider(day = Color(0xFF2E3B26), night = Color(0xFFE8E4D4))
        private val ACCENT = ColorProvider(day = Color(0xFF3F6B2E), night = Color(0xFF9CCB6E))
    }
}

/** Pixel sprite to a bitmap, enlarged by a whole number so the launcher's scaling keeps edges crisp. */
/** Bottom-centred on a fixed 32×32 canvas, so a small tree looks small instead of being stretched. */
private fun Sprite.toBitmap(scale: Int = 6): Bitmap {
    val bmp = Bitmap.createBitmap(32 * scale, 32 * scale, Bitmap.Config.ARGB_8888)
    val ox = (32 - width) / 2
    val oy = 32 - height
    rows.forEachIndexed { y, row ->
        row.forEachIndexed { x, ch ->
            val c = palette[ch]?.toArgb() ?: return@forEachIndexed
            for (dy in 0 until scale) for (dx in 0 until scale) bmp.setPixel((ox + x) * scale + dx, (oy + y) * scale + dy, c)
        }
    }
    return bmp
}

class BreatheWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = BreatheWidget()
}
