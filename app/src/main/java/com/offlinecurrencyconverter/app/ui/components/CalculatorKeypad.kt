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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.Icon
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.offlinecurrencyconverter.app.R
import java.text.DecimalFormatSymbols
import kotlinx.coroutines.awaitCancellation

internal val CalculatorKeyboardOptions = KeyboardOptions(showKeyboardOnFocus = false)
private const val MinimizeKey = "minimize"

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
                val number = NumberFormatter.formatCalculatedAmount(result)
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
internal fun CalculatorKeypad(
    onKey: (String) -> Unit,
    onMinimize: () -> Unit,
    modifier: Modifier = Modifier
) {
    val decimal = DecimalFormatSymbols.getInstance().decimalSeparator.toString()
    val landscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    val rows = if (landscape) {
        listOf(
            listOf("7", "8", "9", "÷", "×", "⌫"),
            listOf("4", "5", "6", "−", "+", "AC"),
            listOf(MinimizeKey, "1", "2", "3", "0", decimal, "=")
        )
    } else {
        listOf(
            listOf("7", "8", "9", "÷"),
            listOf("4", "5", "6", "×"),
            listOf("1", "2", "3", "−"),
            listOf("AC", "0", decimal, "+"),
            listOf(MinimizeKey, "⌫", "=")
        )
    }
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Column(
            modifier = modifier.testTag("calculator_keypad"),
            verticalArrangement = Arrangement.spacedBy(4.4.dp)
        ) {
            rows.forEach { keys ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    keys.forEach { key ->
                        val colors = MaterialTheme.colorScheme
                        val operator = key.length == 1 && key.single() in NumberFormatter.AMOUNT_OPERATORS
                        val weight = if (!landscape && key == "=") 2f else 1f
                        val isMinimize = key == MinimizeKey
                        Surface(
                            onClick = { if (isMinimize) onMinimize() else onKey(key) },
                            modifier = Modifier.weight(weight)
                                .padding(horizontal = 3.dp)
                                .focusProperties { canFocus = false }
                                .testTag(if (isMinimize) "calculator_minimize" else "calculator_key_$key"),
                            color = when {
                                key == "=" -> colors.primary
                                operator -> colors.secondaryContainer
                                isMinimize -> colors.surface
                                else -> colors.surfaceContainerHigh
                            },
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Box(
                                modifier = Modifier.heightIn(min = 65.dp).padding(horizontal = 4.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                if (isMinimize) {
                                    Icon(
                                        imageVector = Icons.Default.KeyboardArrowDown,
                                        contentDescription = stringResource(R.string.hide_calculator_keypad)
                                    )
                                } else {
                                    Text(key, style = MaterialTheme.typography.titleLarge)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
