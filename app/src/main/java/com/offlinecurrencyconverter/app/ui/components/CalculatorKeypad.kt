package com.offlinecurrencyconverter.app.ui.components

import android.content.res.Configuration
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.platform.InterceptPlatformTextInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import java.math.BigDecimal
import java.text.DecimalFormatSymbols
import kotlinx.coroutines.awaitCancellation

internal val CalculatorKeyboardOptions = KeyboardOptions(showKeyboardOnFocus = false)

@OptIn(ExperimentalComposeUiApi::class)
@Composable
internal fun CalculatorTextInput(content: @Composable () -> Unit) {
    InterceptPlatformTextInput(interceptor = { _, _ -> awaitCancellation() }, content = content)
}

internal class ConversionAmountEditor {
    var isFocused by mutableStateOf(false)
    private var fieldValue by mutableStateOf(TextFieldValue())

    fun value(amount: String): TextFieldValue =
        if (fieldValue.text == amount) fieldValue else TextFieldValue(amount, TextRange(amount.length))

    fun selectAll(amount: String) {
        fieldValue = TextFieldValue(amount, TextRange(0, amount.length))
    }

    fun update(value: TextFieldValue, onAmountChange: (String) -> Unit) {
        fieldValue = value
        onAmountChange(value.text)
    }

    fun press(key: String, amount: String, onAmountChange: (String) -> Unit): Boolean {
        val value = value(amount)
        when (key) {
            "AC" -> update(TextFieldValue(), onAmountChange)
            "=" -> {
                val result = NumberFormatter.parseConversionAmount(amount) ?: return amount.isBlank()
                val decimal = DecimalFormatSymbols.getInstance().decimalSeparator
                val number = BigDecimal.valueOf(result).stripTrailingZeros().toPlainString().replace('.', decimal)
                update(TextFieldValue(number, TextRange(number.length)), onAmountChange)
                return true
            }
            else -> {
                val selection = value.selection
                val delete = key == "⌫"
                val start = if (delete && selection.collapsed) {
                    (selection.min - 1).coerceAtLeast(0)
                } else {
                    selection.min
                }
                val replacement = if (delete) "" else key
                val text = value.text.replaceRange(start, selection.max, replacement)
                update(TextFieldValue(text, TextRange(start + replacement.length)), onAmountChange)
            }
        }
        return false
    }
}

@Composable
internal fun CalculatorKeypad(onKey: (String) -> Unit, modifier: Modifier = Modifier) {
    val decimal = DecimalFormatSymbols.getInstance().decimalSeparator.toString()
    val landscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    val rows = if (landscape) {
        listOf(
            listOf("7", "8", "9", "÷", "×", "⌫"),
            listOf("4", "5", "6", "−", "+", "AC"),
            listOf("1", "2", "3", "0", decimal, "=")
        )
    } else {
        listOf(
            listOf("7", "8", "9", "÷"),
            listOf("4", "5", "6", "×"),
            listOf("1", "2", "3", "−"),
            listOf("0", decimal, "⌫", "+"),
            listOf("AC", "=")
        )
    }
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Column(
            modifier = modifier.testTag("calculator_keypad"),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            rows.forEach { keys ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    keys.forEach { key ->
                        val colors = MaterialTheme.colorScheme
                        val operator = key.length == 1 && key.single() in NumberFormatter.AMOUNT_OPERATORS
                        val weight = if (!landscape && key == "=") 3f else 1f
                        Surface(
                            onClick = { onKey(key) },
                            modifier = Modifier.weight(weight)
                                .focusProperties { canFocus = false }
                                .testTag("calculator_key_$key"),
                            color = when {
                                key == "=" -> colors.primary
                                operator -> colors.secondaryContainer
                                else -> colors.surfaceContainerHigh
                            },
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Box(
                                modifier = Modifier.heightIn(min = 48.dp).padding(horizontal = 4.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(key, style = MaterialTheme.typography.titleLarge)
                            }
                        }
                    }
                }
            }
        }
    }
}
