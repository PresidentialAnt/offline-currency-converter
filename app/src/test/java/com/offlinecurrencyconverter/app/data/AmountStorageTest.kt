package com.offlinecurrencyconverter.app.data

import com.offlinecurrencyconverter.app.ui.components.NumberFormatter
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Test

class AmountStorageTest {
    @Test
    fun decimalsAndExpressionsSurviveLocaleChanges() {
        for (entry in listOf("1.234", "1,234.5 + 0.06", "0.", "00.10 + ")) {
            val stored = AmountStorage.encode(entry, Locale.US)
            val restored = AmountStorage.decode(stored, Locale.GERMANY)
            assertEquals(stored, AmountStorage.encode(restored, Locale.GERMANY))
            assertEquals(NumberFormatter.parseConversionAmount(entry, Locale.US),
                NumberFormatter.parseConversionAmount(restored, Locale.GERMANY))
        }
        assertEquals("1234.56", AmountStorage.encode("١٬٢٣٤٫٥٦", Locale.forLanguageTag("ar-EG")))
    }
}
