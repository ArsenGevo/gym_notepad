package com.gymnotepad.app.data

import com.gymnotepad.app.domain.EffortMark
import com.gymnotepad.app.domain.LoadMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WorkoutAnalyticsTest {
    private val analytics = WorkoutAnalytics()

    @Test
    fun `counts rep growth at the same working load`() {
        val result = analytics.calculate(
            listOf(
                workout(exercise(LoadMode.DUMBBELL_PER_HAND, 32_000, listOf(10, 10, 9))),
                workout(exercise(LoadMode.DUMBBELL_PER_HAND, 32_000, listOf(9, 9, 8))),
            ),
        ).single()

        assertEquals(32_000L, result.currentLoadGrams)
        assertEquals(29, result.currentRepsAtLoad)
        assertEquals(26, result.previousRepsAtSameLoad)
        assertEquals(3, result.repsChangeAtSameLoad)
        assertEquals(0L, result.difficultyChangeGrams)
    }

    @Test
    fun `reports load increase separately from same-load reps`() {
        val result = analytics.calculate(
            listOf(
                workout(exercise(LoadMode.EXTERNAL_TOTAL, 34_000, listOf(8, 8, 8))),
                workout(exercise(LoadMode.EXTERNAL_TOTAL, 32_000, listOf(12, 12, 12))),
            ),
        ).single()

        assertEquals(2_000L, result.difficultyChangeGrams)
        assertNull(result.previousRepsAtSameLoad)
        assertNull(result.repsChangeAtSameLoad)
    }

    @Test
    fun `less assistance is positive difficulty progress`() {
        val result = analytics.calculate(
            listOf(
                workout(exercise(LoadMode.ASSISTANCE, 15_000, listOf(8, 8, 8))),
                workout(exercise(LoadMode.ASSISTANCE, 20_000, listOf(8, 8, 8))),
            ),
        ).single()

        assertEquals(5_000L, result.difficultyChangeGrams)
    }

    @Test
    fun `builds chronological load and repetition trend`() {
        val result = analytics.calculate(
            listOf(
                workout(exercise(LoadMode.EXTERNAL_TOTAL, 34_000, listOf(8, 8, 8)), completedAt = 3),
                workout(exercise(LoadMode.EXTERNAL_TOTAL, 32_000, listOf(10, 10, 9)), completedAt = 2),
                workout(exercise(LoadMode.EXTERNAL_TOTAL, 30_000, listOf(12, 12, 12)), completedAt = 1),
            ),
        ).single()

        assertEquals(listOf(1L, 2L, 3L), result.trend.map { it.completedAt })
        assertEquals(listOf(30_000L, 32_000L, 34_000L), result.trend.map { it.loadGrams })
        assertEquals(listOf(36, 29, 24), result.trend.map { it.repsAtLoad })
    }

    @Test
    fun `same-load chart skips intervening weights before applying limit`() {
        val history = (11L downTo 1L).map { day ->
            val weight = if (day == 1L || day == 11L) 32_000L else 30_000L
            workout(exercise(LoadMode.EXTERNAL_TOTAL, weight, listOf(day.toInt(), 8)), day)
        }
        val result = analytics.calculate(history).single()
        assertEquals(2_000L, result.difficultyChangeGrams)
        assertEquals(19, result.currentRepsAtLoad)
        assertEquals(9, result.previousRepsAtSameLoad)
        assertEquals(10, result.repsChangeAtSameLoad)
        assertEquals(listOf(1L, 11L), result.repetitionsAtCurrentLoad().map { it.completedAt })
        assertEquals(listOf(9, 19), result.repetitionsAtCurrentLoad().map { it.repsAtLoad })
        assertEquals(11, result.trend.size)
    }

    @Test
    fun `bodyweight chart retains last eight sessions across rename`() {
        val history = (10L downTo 1L).map { day ->
            val original = exercise(LoadMode.BODYWEIGHT, 0, listOf(8, 10))
            workout(original.copy(
                name = if (day == 10L) "Новое" else "Старое",
                sets = original.sets.map { it.copy(loadGrams = null) },
            ), day)
        }
        val result = analytics.calculate(history).single()
        assertEquals("Новое", result.exerciseName)
        assertNull(result.currentLoadGrams)
        assertEquals((3L..10L).toList(), result.repetitionsAtCurrentLoad().map { it.completedAt })
        assertEquals(List(8) { 18 }, result.repetitionsAtCurrentLoad().map { it.repsAtLoad })
    }

    private fun workout(exercise: WorkoutExercise, completedAt: Long = 1) = CompletedWorkout(
        id = "workout-${exercise.sets.first().loadGrams}",
        name = "Тренировка",
        startedAt = 0,
        completedAt = completedAt,
        exercises = listOf(exercise),
    )

    private fun exercise(mode: LoadMode, load: Long, reps: List<Int>) = WorkoutExercise(
        id = "session-exercise-$load",
        definitionId = "exercise-1",
        name = "Упражнение",
        loadMode = mode,
        repMin = 8,
        repMax = 12,
        sets = reps.mapIndexed { index, value ->
            WorkoutSet(
                id = "set-$load-$index",
                order = index,
                loadGrams = load,
                reps = value,
                effort = EffortMark.RIR_1,
                completed = true,
            )
        },
    )
}
