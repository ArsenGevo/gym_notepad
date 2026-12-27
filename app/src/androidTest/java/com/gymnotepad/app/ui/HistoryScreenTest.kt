package com.gymnotepad.app.ui

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createComposeRule
import com.gymnotepad.app.data.*
import com.gymnotepad.app.domain.EffortMark
import com.gymnotepad.app.domain.LoadMode
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class HistoryScreenTest {
    @get:Rule val compose = createComposeRule()

    private val history = listOf(32000L, 30000L, 32000L).mapIndexed { i, load ->
        val set = WorkoutSet("s$i", 0, load, 10 - i, EffortMark.RIR_1, true)
        val exercise = WorkoutExercise("e$i", "press", "Жим", LoadMode.EXTERNAL_TOTAL, 8, 12,
            workoutNote = "Угол 30°", sets = listOf(set, set.copy(id = "other", order = 1, completed = false)))
        CompletedWorkout("w$i", "Верх", 0, (3L - i) * 60000, listOf(exercise))
    }

    @Test
    fun historyAndChartAgreeOnLoadAndReps() {
        val progress = WorkoutAnalytics().calculate(history)
        compose.setContent { HistoryScreen(history, progress, emptyList(), WeightUnit.KILOGRAMS) }
        compose.onAllNodesWithText("Подходы · 1 из 2").onFirst().assertExists()
        compose.onAllNodesWithText("Угол 30°").onFirst().assertExists()
        compose.onNodeWithContentDescription("Графики прогресса").performClick()
        compose.onNodeWithText("Повторения при той же нагрузке · 8 → 10 (+2)").assertExists()
        compose.onNodeWithContentDescription("Показать повторения").performClick()
        compose.onNodeWithText("Сумма повторений · 32 кг").assertExists()
        compose.onNodeWithText("8 повт.").assertExists()
        compose.onNodeWithText("10 повт.").assertExists()
    }

    @Test
    fun weightEntryAndCancelDeletion() {
        var saved: Long? = null
        compose.setContent {
            WeightScreen(listOf(BodyWeightMeasurement("m", 1, 75000)), { saved = it },
                { error("Unexpected deletion") }, WeightUnit.KILOGRAMS)
        }
        compose.onNodeWithContentDescription("Удалить последнее…").performScrollTo().performClick()
        compose.onNodeWithContentDescription("Отмена").performClick()
        compose.onNodeWithContentDescription("Новое измерение").performScrollTo().performClick()
        val field = compose.onNodeWithContentDescription("Вес, кг")
        field.performTextReplacement("10")
        compose.onNodeWithContentDescription("Сохранить").assertIsNotEnabled()
        field.performTextReplacement("75,5")
        compose.onNodeWithContentDescription("Сохранить").performClick()
        compose.runOnIdle { assertEquals(75500L, saved) }
    }

    @Test
    fun summaryKeepsTotalsAndNotes() {
        val recommendations = WorkoutRecommendationEngine().calculate(history, emptyList())
        compose.setContent {
            WorkoutSummaryScreen(history.first(), recommendations, WeightUnit.KILOGRAMS) {}
        }
        compose.onNodeWithText("3 мин · Упражнений 1").assertExists()
        compose.onNodeWithText("Подходы · 1 из 2").assertExists()
        compose.onNodeWithText("Жим · Угол 30°").assertExists()
        compose.onNodeWithText("На следующую тренировку").assertExists()
    }
}
