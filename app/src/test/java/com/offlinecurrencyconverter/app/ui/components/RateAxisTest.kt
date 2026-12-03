package com.offlinecurrencyconverter.app.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

class RateAxisTest {
    @Test
    fun roundsTheScaleOutwardAndLabelsFromTopToBottom() {
        val axis = rateAxis(151.3, 158.6, Locale.US)

        assertEquals(150.0, axis.minimum, 0.001)
        assertEquals(160.0, axis.maximum, 0.001)
        assertEquals(listOf("160", "158", "156", "154", "152", "150"), axis.labels)
    }

    @Test
    fun smallLocalizedRatesHaveDistinctLabels() {
        val axis = rateAxis(0.0000123, 0.0000127, Locale.GERMANY)

        assertTrue(axis.labels.all { ',' in it })
        assertEquals(axis.labels.size, axis.labels.toSet().size)
    }

    @Test
    fun flatRatesHaveRoomAboveAndBelowTheLine() {
        val axis = rateAxis(0.006, 0.006, Locale.US)

        assertTrue(axis.minimum < 0.006)
        assertTrue(axis.maximum > 0.006)
    }

    @Test
    fun tinyRatesUseCompactScientificLabels() {
        val axis = rateAxis(1.13e-10, 1.19e-10, Locale.US)

        assertTrue(axis.labels.all { it.endsWith("E-10") && it.length <= 10 })
        assertEquals(axis.labels.size, axis.labels.toSet().size)
    }
}
