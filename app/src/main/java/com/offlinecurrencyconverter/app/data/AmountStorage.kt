package com.offlinecurrencyconverter.app.data

import java.text.DecimalFormatSymbols
import java.util.Locale

internal object AmountStorage {
    fun encode(text: String, locale: Locale = Locale.getDefault()): String {
        val symbols = DecimalFormatSymbols.getInstance(locale)
        return buildString {
            for (character in text) {
                when {
                    character == symbols.groupingSeparator -> Unit
                    character == symbols.decimalSeparator -> append('.')
                    character.isDigit() -> append(character.digitToInt())
                    else -> append(character)
                }
            }
        }
    }

    fun decode(text: String, locale: Locale = Locale.getDefault()): String =
        text.replace('.', DecimalFormatSymbols.getInstance(locale).decimalSeparator)
}
