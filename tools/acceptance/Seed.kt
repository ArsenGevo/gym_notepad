package com.gymnotepad.app
import androidx.test.core.app.ApplicationProvider
import com.gymnotepad.app.data.SetInput
import com.gymnotepad.app.domain.EffortMark
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Test

class Seed {
    @Test fun seed() = runBlocking<Unit> {
        val app = ApplicationProvider.getApplicationContext<GymNotepadApplication>()
        check(app.packageName == "com.gymnotepad.app.qa95")
        with(app.workoutRepository) {
            ensureStarterData()
            check(observeHistory().first().isEmpty())
            saveBodyWeight(81400L)
            val id = startWorkoutFromTemplate(observeTemplates().first().single().id)
            val ex = observeActiveWorkout().first()!!.exercises.single()
            updateWorkoutNote(ex.id, "QA v5")
            ex.sets.forEach { saveSet(SetInput(it.id, 18000L, 7, EffortMark.RIR_1)) }
            completeWorkout(id)
        }
    }
}
