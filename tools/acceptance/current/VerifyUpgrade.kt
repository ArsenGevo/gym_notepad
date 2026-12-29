package com.gymnotepad.app
import androidx.test.core.app.ApplicationProvider
import com.gymnotepad.app.data.SetInput
import com.gymnotepad.app.domain.EffortMark
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Test

class VerifyUpgrade {
    private val app = ApplicationProvider.getApplicationContext<GymNotepadApplication>()
    private val repo get() = app.workoutRepository
    @Test fun migrated() = runBlocking<Unit> {
        check(app.packageName == "com.gymnotepad.app.qa95")
        check(repo.observeBodyWeight().first().single().weightGrams == 81400L)
        val ex = repo.observeHistory().first().single().exercises.single()
        check(ex.workoutNote == "QA v5")
        check(ex.sets.size == 3 && ex.sets.all { it.reps == 7 && it.loadGrams == 18000L })
        check(repo.observeExercises().first().none { it.archived })
    }
    @Test fun repeat() = runBlocking<Unit> {
        check(app.packageName == "com.gymnotepad.app.qa95")
        check(repo.observeActiveWorkout().first() == null)
        repo.startWorkoutFromPrevious(repo.observeHistory().first().first().id)
        val set = repo.observeActiveWorkout().first()!!.exercises.single().sets.first()
        check(set.previousReps == 10 && set.previousLoadGrams == 22000L)
        repo.saveSet(SetInput(set.id,24000L,6,EffortMark.RIR_1))
    }
    @Test fun resume() = runBlocking<Unit> {
        check(app.packageName == "com.gymnotepad.app.qa95")
        val workout = repo.observeActiveWorkout().first()!!
        val set = workout.exercises.single().sets.first()
        check(set.reps == 6 && set.loadGrams == 24000L && set.completed)
        check(repo.observeHistory().first().size == 2)
    }
}
