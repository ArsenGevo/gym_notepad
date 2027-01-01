package com.gymnotepad.app.domain

import com.gymnotepad.app.data.WeightUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WeightUnitsTest {
    @Test fun `formats and parses kilograms`() {
        assertEquals("82.4", 82_400L.toWeightText(WeightUnit.KILOGRAMS))
        assertEquals(82_400L, "82,4".toWeightGrams(WeightUnit.KILOGRAMS))
    }

    @Test fun `formats and parses pounds`() {
        assertEquals("181.66", 82_400L.toWeightText(WeightUnit.POUNDS))
        assertEquals(82_400L, "181.66".toWeightGrams(WeightUnit.POUNDS))
    }

    @Test fun `parses zero comma and dot in both units`() {
        assertEquals(0L, "0".toWeightGrams(WeightUnit.KILOGRAMS))
        assertEquals(0L, "0,0".toWeightGrams(WeightUnit.POUNDS))
        assertEquals(2_500L, "2.5".toWeightGrams(WeightUnit.KILOGRAMS))
        assertEquals(454L, "1".toWeightGrams(WeightUnit.POUNDS))
        assertEquals(1L, "0,0005".toWeightGrams(WeightUnit.KILOGRAMS))
    }

    @Test fun `rejects non numbers in both units`() {
        listOf("", "abc", "1,2.3", "82 кг", "--5").forEach { text ->
            assertNull(text.toWeightGrams(WeightUnit.KILOGRAMS))
            assertNull(text.toWeightGrams(WeightUnit.POUNDS))
        }
    }

    @Test fun `rejects exponent notation in both units`() {
        listOf("1e3", "1E3", "1.5e-2").forEach { text ->
            assertNull(text.toWeightGrams(WeightUnit.KILOGRAMS))
            assertNull(text.toWeightGrams(WeightUnit.POUNDS))
        }
    }

    @Test fun `rejects input longer than 32 characters in both units`() {
        val longest = "0." + "0".repeat(29) + "1"
        val tooLong = "0." + "0".repeat(30) + "1"
        assertEquals(32, longest.length)
        assertEquals(33, tooLong.length)
        assertEquals(0L, longest.toWeightGrams(WeightUnit.KILOGRAMS))
        assertEquals(0L, longest.toWeightGrams(WeightUnit.POUNDS))
        assertNull(tooLong.toWeightGrams(WeightUnit.KILOGRAMS))
        assertNull(tooLong.toWeightGrams(WeightUnit.POUNDS))
    }

    @Test fun `rejects negative values in both units`() {
        assertNull("-82,4".toWeightGrams(WeightUnit.KILOGRAMS))
        assertNull("-181.66".toWeightGrams(WeightUnit.POUNDS))
        assertNull("-0.0001".toWeightGrams(WeightUnit.KILOGRAMS))
    }

    @Test fun `rejects values that do not fit in long in both units`() {
        assertNull("9223372036854775808".toWeightGrams(WeightUnit.KILOGRAMS))
        assertNull("99999999999999999".toWeightGrams(WeightUnit.POUNDS))
    }
}
