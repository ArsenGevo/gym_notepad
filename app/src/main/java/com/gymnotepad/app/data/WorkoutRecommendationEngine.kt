package com.gymnotepad.app.data

import com.gymnotepad.app.domain.ExercisePerformance
import com.gymnotepad.app.domain.LoadMode
import com.gymnotepad.app.domain.ProgressionEngine
import com.gymnotepad.app.domain.LoadPlanner
import com.gymnotepad.app.domain.Recommendation
import com.gymnotepad.app.domain.WorkSetPerformance

data class ExerciseRecommendation(
    val exerciseKey: String,
    val exerciseName: String,
    val loadMode: LoadMode,
    val recommendation: Recommendation,
    val platesPerSideGrams: List<Long>,
)

private data class WorkingSets(
    val sets: List<WorkSetPerformance>,
    val plannedWorkSets: Int,
    val confirmed: Boolean,
)

class WorkoutRecommendationEngine(
    private val progressionEngine: ProgressionEngine = ProgressionEngine(),
    private val loadPlanner: LoadPlanner = LoadPlanner(),
) {
    fun calculate(
        historyNewestFirst: List<CompletedWorkout>,
        exerciseDefinitions: List<ExerciseDefinition>,
    ): List<ExerciseRecommendation> {
        val latestWorkout = historyNewestFirst.firstOrNull() ?: return emptyList()
        // Одно упражнение в тренировке = одно выполнение, даже если оно записано в двух блоках.
        return latestWorkout.exercises.groupBy { it.key() }.map { (key, latestBlocks) ->
            val latestExercise = latestBlocks.first()
            val exerciseHistory = historyNewestFirst.mapNotNull { workout ->
                workout.exercises.filter { it.key() == key }.takeIf { it.isNotEmpty() }
            }
            val performances = exerciseHistory.mapIndexed { index, blocks ->
                val sets = blocks.mergedSets()
                val load = blocks.representativeLoad()
                val working = sets.workingSets(latestExercise.loadMode, load)
                // Цель повторений берём из первого блока, где уже работают на рабочей нагрузке.
                val target = blocks.firstOrNull { block ->
                    block.sets.any { it.completed && it.loadGrams == load }
                } ?: blocks.first()
                // Сравниваем только с более старыми тренировками.
                val olderReps = exerciseHistory.drop(index + 1)
                    .firstOrNull { it.representativeLoad() == load }
                    ?.mergedSets()
                    ?.completedRepsAt(load, latestExercise.loadMode)
                val currentReps = sets.completedRepsAt(load, latestExercise.loadMode)
                ExercisePerformance(
                    loadGrams = load,
                    plannedWorkSets = working.plannedWorkSets,
                    repMin = target.repMin,
                    repMax = target.repMax,
                    sets = working.sets,
                    improvedAtSameLoad = olderReps != null && currentReps > olderReps,
                    workingLoadConfirmed = working.confirmed,
                )
            }

            val definition = exerciseDefinitions.firstOrNull { it.id == latestExercise.definitionId }
            val currentLoad = performances.first().loadGrams
            val loadPlan = definition?.let {
                loadPlanner.nextLoad(
                    progressionType = it.progressionType,
                    loadMode = it.loadMode,
                    currentLoadGrams = currentLoad,
                    availableLoadsGrams = it.availableLoadsGrams,
                    barWeightGrams = it.barWeightGrams,
                )
            }
            ExerciseRecommendation(
                exerciseKey = key,
                exerciseName = latestExercise.name,
                loadMode = latestExercise.loadMode,
                recommendation = progressionEngine.recommend(
                    historyNewestFirst = performances,
                    loadMode = latestExercise.loadMode,
                    incrementGrams = loadPlan?.let { plan ->
                        currentLoad?.let { load -> kotlin.math.abs(plan.nextLoadGrams - load) }
                    },
                ),
                platesPerSideGrams = loadPlan?.platesPerSideGrams.orEmpty(),
            )
        }
    }
}

private fun WorkoutExercise.key(): String = definitionId ?: "$name|$loadMode"

private fun List<WorkoutExercise>.mergedSets(): List<WorkoutSet> =
    flatMap { exercise -> exercise.sets.sortedBy(WorkoutSet::order) }

private fun List<WorkoutExercise>.representativeLoad(): Long? =
    mergedSets().representativeLoad(first().loadMode)

private fun List<WorkoutSet>.representativeLoad(loadMode: LoadMode): Long? {
    val loads = filter(WorkoutSet::completed).mapNotNull(WorkoutSet::loadGrams)
    return when (loadMode) {
        LoadMode.BODYWEIGHT -> null
        LoadMode.ASSISTANCE -> loads.minOrNull()
        else -> loads.maxOrNull()
    }
}

private fun List<WorkoutSet>.completedRepsAt(load: Long?, loadMode: LoadMode): Int =
    filter { it.completed && (loadMode == LoadMode.BODYWEIGHT || it.loadGrams == load) }
        .sumOf { it.reps ?: 0 }

// Тип подхода не хранится, поэтому разминка выводится по весу: легче рабочей нагрузки и до первого такого подхода.
private fun List<WorkoutSet>.workingSets(loadMode: LoadMode, workingLoad: Long?): WorkingSets {
    val completed = filter(WorkoutSet::completed)
    // Собственный вес игнорирует записанный вес подходов полностью.
    if (loadMode == LoadMode.BODYWEIGHT) {
        return WorkingSets(completed.map { WorkSetPerformance(it.reps, it.effort) }, size, confirmed = true)
    }

    val firstAtWork = completed.indexOfFirst { it.loadGrams == workingLoad }
    val warmUps = if (firstAtWork < 0) emptySet<Int>() else completed.indices
        .filter { index -> index < firstAtWork && isEasier(workingLoad, completed[index].loadGrams, loadMode) }
        .toSet()
    val kept = completed.filterIndexed { index, _ -> index !in warmUps }
    val atWorkLoad = kept.count { it.loadGrams == workingLoad }

    return WorkingSets(
        sets = kept.map { WorkSetPerformance(it.reps, it.effort) },
        plannedWorkSets = size - warmUps.size,
        confirmed = atWorkLoad == kept.size && (warmUps.isEmpty() || atWorkLoad >= 2),
    )
}

private fun isEasier(workingLoad: Long?, setLoad: Long?, loadMode: LoadMode): Boolean {
    if (workingLoad == null || setLoad == null) return false
    // Больше помощи — легче.
    return if (loadMode == LoadMode.ASSISTANCE) setLoad > workingLoad else setLoad < workingLoad
}
