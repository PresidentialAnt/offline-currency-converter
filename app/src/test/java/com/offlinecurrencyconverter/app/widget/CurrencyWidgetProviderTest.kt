package com.offlinecurrencyconverter.app.widget

import com.offlinecurrencyconverter.app.ui.components.NumberFormatter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class CurrencyWidgetProviderTest {

    @Test
    fun `widget provider class exists`() {
        val provider = CurrencyWidgetProvider()
        assertNotNull(provider)
    }

    @Test
    fun `small widget rates keep nonzero significant digits`() {
        val text = NumberFormatter.formatRowAmount(0.003)
        assertEquals(0.003, NumberFormatter.parseInput(text)!!, 0.0)
    }

    @Test
    fun `widget provider can be instantiated`() {
        val provider = CurrencyWidgetProvider()
        assertNotNull(provider)
    }
}
