package com.gymnotepad.app.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.unit.dp
import com.gymnotepad.app.data.WorkoutTemplate
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class StartWorkoutScreenTest {
    @get:Rule val ui = createComposeRule()

    @Test
    fun closeStaysInTitleBarWhileScrollingOnNarrowScreen() {
        var closed = false
        ui.setContent {
            Box(Modifier.width(320.dp)) {
                StartWorkoutScreen(
                    List(12) { WorkoutTemplate("$it", "День ${it + 1}", emptyList()) },
                    { closed = true }, { error("Unexpected start") },
                    { error("Unexpected repeat") }, { error("Unexpected empty workout") },
                )
            }
        }
        ui.onNodeWithContentDescription("Назад").assertDoesNotExist()
        ui.onNodeWithContentDescription("День 1 · 0 упр.").assertIsDisplayed()
        ui.onNodeWithContentDescription("Пустая тренировка").performScrollTo().assertIsDisplayed()
        ui.onNodeWithContentDescription("Закрыть окно «Начать тренировку»").assertIsDisplayed().performClick()
        ui.runOnIdle { assertTrue(closed) }
    }
}
