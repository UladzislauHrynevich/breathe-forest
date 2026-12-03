package com.uladzislau.breatheforest.ui.equivalents

import org.junit.Assert.assertEquals
import org.junit.Test
import java.text.DecimalFormat
import java.text.NumberFormat
import java.util.Locale

class DecimalsTest {
    @Test fun `amounts use the money's decimal separator`() {
        for (tag in listOf("en-US", "en-GB", "en-DE", "de-DE", "ru-RU", "fr-FR")) {
            val locale = Locale.forLanguageTag(tag)
            val sep = (NumberFormat.getCurrencyInstance(locale) as DecimalFormat).decimalFormatSymbols.monetaryDecimalSeparator
            assertEquals(tag, "0${sep}01", decimals(0.01, locale))
            assertEquals(tag, "1${sep}5", decimals(1.5, locale))
        }
    }
}
