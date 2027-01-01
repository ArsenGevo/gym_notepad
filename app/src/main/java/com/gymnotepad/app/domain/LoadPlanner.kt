package com.gymnotepad.app.domain

data class LoadPlan(
    val nextLoadGrams: Long,
    val platesPerSideGrams: List<Long> = emptyList(),
)

class LoadPlanner {
    // Buttons change the displayed load. For assistance, "+" therefore means more help.
    fun adjacentLoad(
        type: LoadProgressionType,
        current: Long?,
        increase: Boolean,
        available: List<Long> = emptyList(),
        bar: Long? = null,
    ): Long? {
        if (type == LoadProgressionType.NONE) return null
        if (type == LoadProgressionType.CUSTOM_VALUES) {
            return if (increase) available.filter { current == null || it > current }.minOrNull()
            else current?.let { value -> available.filter { it < value }.maxOrNull() }
        }
        val dumbbell = type == LoadProgressionType.DUMBBELL_2_KG
        val step = if (dumbbell) 2_000L else 2 * STANDARD_PLATES_GRAMS.min()
        val minimum = when (type) {
            LoadProgressionType.BARBELL_PLATES -> bar ?: 20_000L
            LoadProgressionType.PLATE_LOADED -> bar ?: 0L
            else -> step
        }
        if (current == null || current < minimum) {
            if (!increase) return null
            return if (minimum == 0L) step else minimum
        }
        val delta = if (dumbbell) 0L else (current - minimum) % step
        val next = if (increase) current + step - delta else current - (if (delta == 0L) step else delta)
        return next.takeIf { it >= minimum }
    }

    fun nextLoad(
        progressionType: LoadProgressionType,
        loadMode: LoadMode,
        currentLoadGrams: Long?,
        availableLoadsGrams: List<Long>,
        barWeightGrams: Long?,
    ): LoadPlan? {
        val current = currentLoadGrams ?: return null
        val step = when (progressionType) {
            LoadProgressionType.DUMBBELL_2_KG -> 2_000L
            LoadProgressionType.BARBELL_PLATES,
            LoadProgressionType.PLATE_LOADED,
            -> 2 * STANDARD_PLATES_GRAMS.min()
            else -> 0L
        }
        val next = when (progressionType) {
            LoadProgressionType.CUSTOM_VALUES -> if (loadMode == LoadMode.ASSISTANCE) {
                availableLoadsGrams.filter { it < current }.maxOrNull()
            } else {
                availableLoadsGrams.filter { it > current }.minOrNull()
            }
            LoadProgressionType.NONE -> null
            // Помощь уменьшается на шаг, поэтому вычитаем; блины считаем уже для новой нагрузки.
            else -> if (loadMode == LoadMode.ASSISTANCE) current - step else current + step
        } ?: return null
        if (next < 0) return null

        val plates = when (progressionType) {
            LoadProgressionType.BARBELL_PLATES -> platesPerSide(next, barWeightGrams ?: 20_000)
            LoadProgressionType.PLATE_LOADED -> platesPerSide(next, barWeightGrams ?: 0)
            else -> emptyList()
        }
        return LoadPlan(next, plates)
    }

    fun platesPerSide(totalLoadGrams: Long, barWeightGrams: Long): List<Long> {
        val platesTotal = totalLoadGrams - barWeightGrams
        if (platesTotal < 0 || platesTotal % 2 != 0L) return emptyList()
        var remaining = platesTotal / 2
        val result = mutableListOf<Long>()
        STANDARD_PLATES_GRAMS.sortedDescending().forEach { plate ->
            while (remaining >= plate) {
                result += plate
                remaining -= plate
            }
        }
        return if (remaining == 0L) result else emptyList()
    }

    companion object {
        val STANDARD_PLATES_GRAMS = listOf(1_250L, 2_500L, 5_000L, 10_000L, 15_000L, 20_000L, 25_000L)
    }
}
