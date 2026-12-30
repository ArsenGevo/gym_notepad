package com.gymnotepad.app.ui

import android.content.pm.ActivityInfo
import android.content.res.Configuration
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import com.gymnotepad.app.GymNotepadApplication
import com.gymnotepad.app.MainActivity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test

class AcceptanceWorkoutTest {
    @get:Rule val ui = createEmptyComposeRule()

    private fun awaitNode(matcher: SemanticsMatcher): SemanticsNodeInteraction {
        ui.waitUntil(45_000) { ui.onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty() }
        return ui.onNode(matcher)
    }

    private fun click(label: String) {
        awaitNode(hasContentDescription(label)).performScrollTo().performClick()
    }

    @Test
    fun completeWorkoutAcrossRotationAndRecreation() {
        val app = ApplicationProvider.getApplicationContext<GymNotepadApplication>()
        // This scenario writes to the real application database of the QA build.
        assumeTrue(app.packageName == "com.gymnotepad.app.qa95")
        val repository = app.workoutRepository
        assumeTrue(runBlocking { repository.observeActiveWorkout().first() == null })
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            click("Начать тренировку")
            click("Тренировка A · 1 упр.")
            for (index in 1..3) {
                click("Жим гантелей на наклонной, подход №$index")
                val save = "Сохранить подход №$index"
                awaitNode(hasContentDescription(save))
                val fields = ui.onAllNodes(hasSetTextAction())
                fields[0].performTextReplacement("22")
                fields[1].performTextReplacement((11 - index).toString())
                if (index == 2) {
                    scenario.onActivity { it.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE }
                    ui.waitUntil(45_000) {
                        app.resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
                    }
                    scenario.recreate()
                    awaitNode(hasContentDescription(save))
                    fields[0].assertTextContains("22")
                    fields[1].assertTextContains("9")
                    scenario.onActivity { it.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT }
                    ui.waitUntil(45_000) {
                        app.resources.configuration.orientation == Configuration.ORIENTATION_PORTRAIT
                    }
                }
                click(save)
            }
            awaitNode(hasText("3 из 3 подходов"))
            awaitNode(hasContentDescription("Завершить")).performClick()
            awaitNode(hasText("Итоги тренировки"))
            val workout = runBlocking { repository.observeHistory().first().first() }
            val sets = workout.exercises.single().sets
            assertEquals(listOf(10, 9, 8), sets.map { it.reps })
            assertEquals(List(3) { 22000L }, sets.map { it.loadGrams })
        }
    }
}
