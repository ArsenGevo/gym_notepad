package com.gymnotepad.app.data

import com.gymnotepad.app.domain.EffortMark
import com.gymnotepad.app.domain.LoadMode
import com.gymnotepad.app.domain.LoadProgressionType
import kotlinx.coroutines.flow.Flow

data class ExerciseDefinition(
    val id: String,
    val name: String,
    val loadMode: LoadMode,
    val progressionType: LoadProgressionType,
    val availableLoadsGrams: List<Long>,
    val barWeightGrams: Long?,
    val notes: String = "",
    val referenceUrl: String = "",
    val archived: Boolean = false,
    val used: Boolean = false,
)

data class WorkoutTemplate(
    val id: String,
    val name: String,
    val exercises: List<TemplateExercise>,
)

data class TemplateExercise(
    val id: String,
    val exerciseId: String,
    val exerciseName: String,
    val loadMode: LoadMode,
    val workSetCount: Int,
    val repMin: Int,
    val repMax: Int,
    val archived: Boolean = false,
)

data class ActiveWorkout(
    val id: String,
    val name: String,
    val startedAt: Long,
    val lastActivityAt: Long = startedAt,
    val exercises: List<WorkoutExercise>,
)

data class CompletedWorkout(
    val id: String,
    val name: String,
    val startedAt: Long,
    val completedAt: Long,
    val exercises: List<WorkoutExercise>,
)

data class WorkoutExercise(
    val id: String,
    val definitionId: String?,
    val name: String,
    val loadMode: LoadMode,
    val repMin: Int,
    val repMax: Int,
    val instructions: String = "",
    val referenceUrl: String = "",
    val workoutNote: String = "",
    val sets: List<WorkoutSet>,
)

data class WorkoutSet(
    val id: String,
    val order: Int,
    val loadGrams: Long?,
    val reps: Int?,
    val effort: EffortMark,
    val completed: Boolean,
    val previousLoadGrams: Long? = null,
    val previousReps: Int? = null,
)

data class SetInput(
    val setId: String,
    val loadGrams: Long?,
    val reps: Int?,
    val effort: EffortMark,
    val completed: Boolean = true,
)

data class BodyWeightMeasurement(
    val id: String,
    val measuredAt: Long,
    val weightGrams: Long,
)

interface WorkoutRepository {
    fun observeActiveWorkout(): Flow<ActiveWorkout?>
    fun observeHistory(): Flow<List<CompletedWorkout>>
    fun observeExercises(): Flow<List<ExerciseDefinition>>
    fun observeTemplates(): Flow<List<WorkoutTemplate>>
    fun observeBodyWeight(): Flow<List<BodyWeightMeasurement>>
    suspend fun ensureStarterData()
    suspend fun editExercise(item: ExerciseDefinition)
    suspend fun setArchived(id: String, archived: Boolean)
    suspend fun replaceTemplateExercise(rowId: String, exerciseId: String)
    suspend fun createExercise(
        name: String,
        loadMode: LoadMode,
        progressionType: LoadProgressionType,
        availableLoadsGrams: List<Long>,
        barWeightGrams: Long?,
        notes: String = "",
        referenceUrl: String = "",
    )
    suspend fun updateExerciseNotes(exerciseId: String, notes: String, referenceUrl: String)
    suspend fun updateExerciseLoadConfiguration(
        exerciseId: String,
        progressionType: LoadProgressionType,
        availableLoadsGrams: List<Long>,
        barWeightGrams: Long?,
    )
    suspend fun createTemplate(name: String)
    suspend fun addExerciseToTemplate(templateId: String, exerciseId: String)
    suspend fun updateTemplateExercise(
        templateExerciseId: String,
        workSetCount: Int,
        repMin: Int,
        repMax: Int,
    )
    suspend fun startWorkoutFromTemplate(templateId: String): String
    suspend fun startWorkoutFromPrevious(sessionId: String): String
    suspend fun startEmptyWorkout(name: String): String
    suspend fun addExerciseToActiveWorkout(sessionId: String, exerciseId: String)
    suspend fun replaceActiveExercise(sessionExerciseId: String, exerciseId: String)
    suspend fun removeExerciseFromActiveWorkout(sessionExerciseId: String)
    suspend fun moveActiveExercise(sessionExerciseId: String, direction: Int)
    suspend fun addSetToActiveExercise(sessionExerciseId: String)
    suspend fun removeLastSetFromActiveExercise(sessionExerciseId: String)
    suspend fun saveSet(input: SetInput)
    suspend fun updateWorkoutNote(sessionExerciseId: String, note: String)
    suspend fun completeWorkout(sessionId: String, atLastCompletedSet: Boolean = false)
    suspend fun cancelWorkout(sessionId: String)
    suspend fun saveBodyWeight(weightGrams: Long)
    suspend fun deleteBodyWeight(measurementId: String)
}

