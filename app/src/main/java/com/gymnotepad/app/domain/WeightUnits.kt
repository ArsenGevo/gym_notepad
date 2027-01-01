package com.gymnotepad.app.domain

import com.gymnotepad.app.data.WeightUnit
import java.math.BigDecimal
import java.math.RoundingMode

private val GRAMS_PER_POUND = BigDecimal("453.59237")
private const val MAX_WEIGHT_TEXT_LENGTH = 32

val WeightUnit.symbol: String get() = if (this == WeightUnit.KILOGRAMS) "кг" else "lb"

fun Long.toWeightText(unit: WeightUnit): String {
    val value = if (unit == WeightUnit.KILOGRAMS) BigDecimal.valueOf(this, 3) else BigDecimal.valueOf(this).divide(GRAMS_PER_POUND, 2, RoundingMode.HALF_UP)
    return value.stripTrailingZeros().toPlainString()
}

fun String.toWeightGrams(unit: WeightUnit): Long? {
    if (isEmpty() || length > MAX_WEIGHT_TEXT_LENGTH || any { it == 'e' || it == 'E' }) return null
    return runCatching {
        val value = replace(',', '.').toBigDecimalOrNull() ?: return null
        if (value.signum() < 0) return null
        val grams = if (unit == WeightUnit.KILOGRAMS) value.multiply(BigDecimal(1_000))
        else value.multiply(GRAMS_PER_POUND)
        grams.setScale(0, RoundingMode.HALF_UP).longValueExact()
    }.getOrNull()
}

fun Long.formatWeight(unit: WeightUnit): String = "${toWeightText(unit)} ${unit.symbol}"

fun Long.toWeightValue(unit: WeightUnit): Float =
    if (unit == WeightUnit.KILOGRAMS) this / 1_000f else BigDecimal.valueOf(this).divide(GRAMS_PER_POUND, 4, RoundingMode.HALF_UP).toFloat()
