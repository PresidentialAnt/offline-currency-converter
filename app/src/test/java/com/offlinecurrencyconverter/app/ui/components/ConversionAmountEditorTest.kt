package com.offlinecurrencyconverter.app.ui.components

import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ConversionAmountEditorTest {
    @Test
    fun keypadReplacesSelectionAndDeletesAtCursor() {
        val editor = ConversionAmountEditor()
        var amount = "12345"
        val changeAmount: (String) -> Unit = { amount = it }
        editor.update(TextFieldValue(amount, TextRange(1, 3)), changeAmount)

        editor.press("9", amount, changeAmount)
        assertEquals("1945", amount)
        assertEquals(TextRange(2), editor.value(amount).selection)

        editor.press("⌫", amount, changeAmount)
        assertEquals("145", amount)
        assertEquals(TextRange(1), editor.value(amount).selection)
    }

    @Test
    fun equalsFinishesValidExpressionsAndClearResetsInvalidOnes() {
        val editor = ConversionAmountEditor()
        var amount = "100+20÷2"
        val changeAmount: (String) -> Unit = { amount = it }

        assertTrue(editor.press("=", amount, changeAmount))
        assertEquals("110", amount)

        amount = "110÷0"
        assertFalse(editor.press("=", amount, changeAmount))
        assertEquals("110÷0", amount)

        editor.press("AC", amount, changeAmount)
        assertEquals("", amount)
    }
}
