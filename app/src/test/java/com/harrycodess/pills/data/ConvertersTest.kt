package com.harrycodess.pills.data

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalTime
import java.util.Locale

class ConvertersTest {
    private val original = Locale.getDefault()
    private val converters = Converters()

    @After
    fun restoreLocale() = Locale.setDefault(original)

    @Test
    fun timesAreWrittenWithAsciiDigitsInAnyLanguage() {
        for (tag in listOf("ar-EG", "fa-IR", "bn-BD", "en-US")) {
            Locale.setDefault(Locale.forLanguageTag(tag))
            val stored = converters.timesToString(listOf(LocalTime.of(8, 0), LocalTime.of(20, 30)))
            assertEquals("08:00,20:30", stored)
            assertEquals(listOf(LocalTime.of(8, 0), LocalTime.of(20, 30)), converters.stringToTimes(stored))
        }
    }

    @Test
    fun readsTimesSavedWithNativeDigitsByOlderVersions() {
        assertEquals(listOf(LocalTime.of(8, 0), LocalTime.of(21, 45)), converters.stringToTimes("٠٨:٠٠,۲۱:۴۵"))
        assertEquals(emptyList<LocalTime>(), converters.stringToTimes(""))
    }

    @Test
    fun quantityInputAcceptsCommaAndNativeDigits() {
        assertEquals("2.5", cleanQtyInput("2,5"))
        assertEquals("12.5", cleanQtyInput("١٢٫٥"))
        assertEquals("1.25", cleanQtyInput("1.2.5"))
        assertEquals(2.5, parseQty("2,5")!!, 0.0)
    }
}
