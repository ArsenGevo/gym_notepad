package com.gymnotepad.app.ui

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.junit4.StateRestorationTester
import com.gymnotepad.app.data.*
import com.gymnotepad.app.domain.EffortMark
import com.gymnotepad.app.domain.LoadMode
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class WorkoutJournalTest {
    @get:Rule val ui = createComposeRule()

    @Test
    fun journalKeepsDraftAndScrollPositionAcrossExercises() {
        val first = WorkoutSet("a", 0, 24000L, 10, EffortMark.RIR_1, true)
        val second = WorkoutSet("b", 1, null, null, EffortMark.UNKNOWN, false, 22000L, 9)
        val press = WorkoutExercise("press", "p", "Жим", LoadMode.EXTERNAL_TOTAL, 8, 12,
            sets = listOf(first, second))
        val pull = WorkoutExercise("pull", "u", "Подтягивания", LoadMode.BODYWEIGHT, 8, 12,
            sets = List(5) { second.copy(id = "u$it", order = it, previousLoadGrams = null) })
        val session = mutableStateOf(ActiveWorkout("w", "A", 0, exercises = listOf(press, pull)))
        val restoration = StateRestorationTester(ui)
        restoration.setContent {
            ActiveWorkoutScreen(session.value, emptyList(), WeightUnit.KILOGRAMS, 90, false,
                { id, load, reps, effort ->
                    assertEquals("b", id)
                    assertEquals(24500L, load)
                    assertEquals(8, reps)
                    val result = second.copy(loadGrams = load, reps = reps, effort = effort, completed = true)
                    session.value = session.value.copy(exercises = listOf(press.copy(sets = listOf(first, result)), pull))
                }, { _, _ -> }, { _, _ -> }, {}, { _, _ -> }, {}, {}, { _, _ -> }, {})
        }
        fun click(label: String) = ui.onNodeWithContentDescription(label).performScrollTo().performClick()
        val fields = ui.onAllNodes(hasSetTextAction())
        fields.assertCountEquals(0)
        ui.onAllNodesWithText("Ранее").assertCountEquals(2)
        ui.onNodeWithText("24").assertExists()
        ui.onNodeWithText("22 × 9").assertExists()
        click("Жим, подход №2")
        fields[0].performTextReplacement("24,5")
        fields[1].performTextReplacement("8")
        restoration.emulateSavedInstanceStateRestore()
        click("Свернуть")
        val last = ui.onNodeWithContentDescription("Подтягивания, подход №5")
        last.performScrollTo()
        val before = last.fetchSemanticsNode().boundsInRoot
        last.performClick()
        fields.assertCountEquals(1)
        click("Отмена")
        ui.runOnIdle { }
        assertEquals(before, last.fetchSemanticsNode().boundsInRoot)
        click("Жим, подход №2, черновик")
        fields[0].assertTextContains("24,5")
        fields[1].assertTextContains("8")
        click("Сохранить подход №2")
        fields.assertCountEquals(0)
        ui.onNodeWithText("2 из 7 подходов").assertExists()
        ui.onNodeWithText("24.5").assertExists()
        click("Жим, подход №1")
        fields[0].assertTextContains("24")
        click("Отмена")
        fields.assertCountEquals(0)
    }
}
