package com.gymnotepad.app.ui

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createComposeRule
import com.gymnotepad.app.data.*
import com.gymnotepad.app.domain.EffortMark
import com.gymnotepad.app.domain.LoadMode
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class SettingsScreenTest {
    @get:Rule val compose = createComposeRule()

    private fun button(label: String) = compose.onNodeWithContentDescription(label)

    @Test
    fun changesUnitsTimerAndAutoStart() {
        val settings = mutableStateOf(UserSettings(restSeconds = 30))
        compose.setContent {
            SettingsScreen(settings.value,
                { settings.value = settings.value.copy(weightUnit = it) }, {},
                { settings.value = settings.value.copy(restSeconds = it) },
                { settings.value = settings.value.copy(autoStartRestTimer = it) },
                null, {}, {}, {})
        }
        compose.onNodeWithText("Фунты (lb)").performClick().assertIsSelected()
        button("−30 с").assertIsNotEnabled()
        button("+30 с").performClick()
        compose.onNodeWithText("По умолчанию · 1:00").assertExists()
        compose.onNodeWithText("Автостарт после подхода").performScrollTo().performClick().assertIsOn()
        compose.runOnIdle {
            assertEquals(UserSettings(WeightUnit.POUNDS, 60, true), settings.value)
        }
    }

    @Test
    fun cancellingRestoreKeepsExistingData() {
        val open = mutableStateOf(true)
        compose.setContent {
            if (open.value) RestoreDialog("backup.json", { error("Unexpected restore") }, { open.value = false })
        }
        compose.onNodeWithText("backup.json", substring = true).assertExists()
        button("Отмена").performClick()
        button("Заменить данные").assertDoesNotExist()
    }

    @Test
    fun cancellingStaleWorkoutDeletionAllowsResuming() {
        var resumed = false
        compose.setContent {
            StaleWorkoutDialog("session", {}, { resumed = true }, { error("Unexpected finish") },
                { error("Unexpected deletion") })
        }
        button("Отменить тренировку…").performScrollTo().performClick()
        button("Назад").performClick()
        button("Продолжить тренировку").performClick()
        compose.runOnIdle { assertEquals(true, resumed) }
    }

    @Test
    fun cancellingSetExerciseAndFinishKeepsWorkout() {
        val set = WorkoutSet("s", 0, 10000, 10, EffortMark.RIR_1, true)
        val exercise = WorkoutExercise("e", "x", "Жим", LoadMode.EXTERNAL_TOTAL, 8, 12,
            sets = listOf(set, set.copy(id = "s2", order = 1, completed = false)))
        val workout = ActiveWorkout("w", "Верх", 0L, exercises = listOf(exercise))
        compose.setContent {
            ActiveWorkoutScreen(workout, emptyList(), WeightUnit.KILOGRAMS, 90, false,
                { _, _, _, _ -> }, { _, _ -> }, { _, _ -> }, { error("Unexpected removal") },
                { _, _ -> }, {}, { error("Unexpected deletion") }, { _, _ -> }, { error("Unexpected finish") })
        }
        button("Управление упражнением").performClick()
        button("− Последний").performScrollTo().performClick()
        button("Отмена").performClick()
        button("Удалить").performScrollTo().performClick()
        button("Отмена").performClick()
        button("Завершить").performClick()
        button("Продолжить тренировку").performClick()
        button("Завершить").assertExists()
    }
}
