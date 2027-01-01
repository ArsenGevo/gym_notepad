package com.gymnotepad.app.data

import com.gymnotepad.app.domain.EffortMark
import com.gymnotepad.app.domain.LoadMode
import com.gymnotepad.app.domain.LoadProgressionType
import com.gymnotepad.app.domain.RecommendationAction
import com.gymnotepad.app.domain.WorkoutOutcome
import org.junit.Assert.assertEquals
import org.junit.Test

class WorkoutRecommendationEngineTest {
    private val engine = WorkoutRecommendationEngine()

    @Test
    fun `rep improvement at same load recommends adding reps`() {
        val result = engine.calculate(
            listOf(
                workout(32_000, listOf(10, 10, 9)),
                workout(32_000, listOf(9, 9, 8)),
            ),
            definitions(),
        ).single().recommendation

        assertEquals(WorkoutOutcome.PROGRESSING, result.outcome)
        assertEquals(RecommendationAction.KEEP_LOAD_ADD_REPS, result.action)
    }

    @Test
    fun `two successful dumbbell sessions recommend two kilogram increase`() {
        val result = engine.calculate(
            listOf(
                workout(32_000, listOf(12, 12, 12)),
                workout(32_000, listOf(12, 12, 12)),
            ),
            definitions(),
        ).single().recommendation

        assertEquals(WorkoutOutcome.SUCCESS, result.outcome)
        assertEquals(2, result.successStreak)
        assertEquals(RecommendationAction.INCREASE_LOAD, result.action)
        assertEquals(34_000L, result.suggestedLoadGrams)
    }

    @Test
    fun `two missed sessions recommend considering reduction`() {
        val result = engine.calculate(
            listOf(
                workout(32_000, listOf(7, 7, 6)),
                workout(32_000, listOf(7, 7, 7)),
            ),
            definitions(),
        ).single().recommendation

        assertEquals(WorkoutOutcome.MISSED, result.outcome)
        assertEquals(RecommendationAction.CONSIDER_REDUCTION, result.action)
    }

    @Test
    fun `streak does not survive a load change between workouts`() {
        val result = engine.calculate(
            listOf(
                workout(34_000, listOf(12, 12, 12)),
                workout(32_000, listOf(12, 12, 12)),
            ),
            definitions(),
        ).single().recommendation

        assertEquals(1, result.successStreak)
        assertEquals(RecommendationAction.KEEP_LOAD_REPEAT, result.action)
    }

    @Test
    fun `two blocks in one workout are merged into one performance`() {
        val result = engine.calculate(
            listOf(
                workoutWith(
                    "new",
                    block(listOf(set(0, 32_000, 12), set(1, 32_000, 12)), id = "new-a"),
                    block(listOf(set(0, 32_000, 12), set(1, 32_000, 12)), id = "new-b"),
                ),
                workoutWith(
                    "old",
                    block(listOf(set(0, 32_000, 12), set(1, 32_000, 12)), id = "old-a"),
                ),
            ),
            definitions(),
        )

        assertEquals(1, result.size)
        assertEquals(WorkoutOutcome.SUCCESS, result.single().recommendation.outcome)
        // Блоки не удваивают серию: две тренировки подряд, а не три выполнения.
        assertEquals(2, result.single().recommendation.successStreak)
        assertEquals(RecommendationAction.INCREASE_LOAD, result.single().recommendation.action)
        assertEquals(34_000L, result.single().recommendation.suggestedLoadGrams)
    }

    @Test
    fun `two blocks in a single workout give one recommendation and one streak`() {
        val result = engine.calculate(
            listOf(
                workoutWith(
                    "only",
                    block(listOf(set(0, 32_000, 12), set(1, 32_000, 12)), id = "only-a"),
                    block(listOf(set(0, 32_000, 12), set(1, 32_000, 12)), id = "only-b"),
                ),
            ),
            definitions(),
        )

        assertEquals(1, result.size)
        assertEquals(WorkoutOutcome.SUCCESS, result.single().recommendation.outcome)
        assertEquals(1, result.single().recommendation.successStreak)
        assertEquals(RecommendationAction.KEEP_LOAD_REPEAT, result.single().recommendation.action)
    }

    @Test
    fun `targets come from the block working at the working load`() {
        val warm = block(listOf(set(0, 40_000, 5)), id = "warm").copy(repMin = 10, repMax = 15)
        val work = block(listOf(set(0, 100_000, 12), set(1, 100_000, 12)), id = "work")

        val result = engine.calculate(
            listOf(workoutWith("new", warm, work), workoutWith("old", work)),
            definitions(),
        ).single().recommendation

        assertEquals(WorkoutOutcome.SUCCESS, result.outcome)
        assertEquals(2, result.successStreak)
    }

    @Test
    fun `sets below the working load make success unconfirmed`() {
        val ramp = block(listOf(set(0, 100_000, 12), set(1, 60_000, 12), set(2, 60_000, 12)))

        val result = engine.calculate(
            listOf(workoutWith("new", ramp), workoutWith("old", ramp)),
            definitions(),
        ).single().recommendation

        assertEquals(WorkoutOutcome.BORDERLINE, result.outcome)
        assertEquals(RecommendationAction.KEEP_LOAD_REPEAT, result.action)
    }

    @Test
    fun `warm ups before the working load are excluded`() {
        val workout = block(
            listOf(set(0, 40_000, 5), set(1, 100_000, 12), set(2, 100_000, 12), set(3, 100_000, 12)),
        )

        val result = engine.calculate(
            listOf(workoutWith("new", workout), workoutWith("old", workout)),
            definitions(),
        ).single().recommendation

        assertEquals(WorkoutOutcome.SUCCESS, result.outcome)
        assertEquals(2, result.successStreak)
        assertEquals(RecommendationAction.INCREASE_LOAD, result.action)
        assertEquals(102_000L, result.suggestedLoadGrams)
    }

    @Test
    fun `one working set after warm ups stays borderline`() {
        val ramp = block(listOf(set(0, 80_000, 12), set(1, 90_000, 12), set(2, 100_000, 12)))

        val result = engine.calculate(
            listOf(workoutWith("new", ramp), workoutWith("old", ramp)),
            definitions(),
        ).single().recommendation

        assertEquals(WorkoutOutcome.BORDERLINE, result.outcome)
    }

    @Test
    fun `skipped set after warm up is missed`() {
        val result = engine.calculate(
            listOf(
                workoutWith(
                    "new",
                    block(
                        listOf(
                            set(0, 40_000, 5),
                            set(1, 100_000, 12),
                            set(2, 100_000, null, completed = false),
                        ),
                    ),
                ),
                workoutWith("old", block(listOf(set(0, 100_000, 12), set(1, 100_000, 12), set(2, 100_000, 12)))),
            ),
            definitions(),
        ).single().recommendation

        assertEquals(WorkoutOutcome.MISSED, result.outcome)
        assertEquals(RecommendationAction.KEEP_LOAD_REPEAT, result.action)
    }

    @Test
    fun `assistance warm up with more help is excluded`() {
        val workout = block(
            listOf(set(0, 20_000, 12), set(1, 20_000, 12), set(2, 5_000, 12), set(3, 5_000, 12)),
            loadMode = LoadMode.ASSISTANCE,
        )

        val result = engine.calculate(
            listOf(workoutWith("new", workout), workoutWith("old", workout)),
            assistanceDefinitions(),
        ).single().recommendation

        assertEquals(WorkoutOutcome.SUCCESS, result.outcome)
        assertEquals(2, result.successStreak)
        assertEquals(3_000L, result.suggestedLoadGrams)
    }

    @Test
    fun `bodyweight ignores leftover set loads`() {
        val workout = block(
            listOf(set(0, 10_000, 12), set(1, 5_000, 12), set(2, null, 12)),
            loadMode = LoadMode.BODYWEIGHT,
        )

        val result = engine.calculate(
            listOf(workoutWith("new", workout), workoutWith("old", workout)),
            bodyweightDefinitions(),
        ).single().recommendation

        assertEquals(WorkoutOutcome.SUCCESS, result.outcome)
        assertEquals(2, result.successStreak)
        assertEquals(RecommendationAction.MANUAL_REVIEW, result.action)
    }

    @Test
    fun `bodyweight progress counts reps of all completed sets`() {
        val heavier = block(
            listOf(set(0, 10_000, 11), set(1, 5_000, 12), set(2, null, 12)),
            loadMode = LoadMode.BODYWEIGHT,
        )
        val older = block(
            listOf(set(0, 10_000, 12), set(1, 5_000, 10), set(2, null, 10)),
            loadMode = LoadMode.BODYWEIGHT,
        )

        val result = engine.calculate(
            listOf(workoutWith("new", heavier), workoutWith("old", older)),
            bodyweightDefinitions(),
        ).single().recommendation

        assertEquals(WorkoutOutcome.PROGRESSING, result.outcome)
        assertEquals(RecommendationAction.KEEP_LOAD_ADD_REPS, result.action)
    }

    private fun workoutWith(id: String, vararg exercises: WorkoutExercise) = CompletedWorkout(
        id = id,
        name = "Тренировка",
        startedAt = 0,
        completedAt = 1,
        exercises = exercises.toList(),
    )

    private fun block(
        sets: List<WorkoutSet>,
        id: String = "block",
        loadMode: LoadMode = LoadMode.DUMBBELL_PER_HAND,
    ) = WorkoutExercise(
        id = id,
        definitionId = "exercise-1",
        name = "Жим",
        loadMode = loadMode,
        repMin = 8,
        repMax = 12,
        sets = sets,
    )

    private fun set(
        order: Int,
        loadGrams: Long?,
        reps: Int?,
        completed: Boolean = true,
        effort: EffortMark = EffortMark.RIR_1,
    ) = WorkoutSet(
        id = "set-$order-$loadGrams-$reps",
        order = order,
        loadGrams = loadGrams,
        reps = reps,
        effort = effort,
        completed = completed,
    )

    private fun assistanceDefinitions() = listOf(
        ExerciseDefinition(
            id = "exercise-1",
            name = "Тяга в гравитроне",
            loadMode = LoadMode.ASSISTANCE,
            progressionType = LoadProgressionType.DUMBBELL_2_KG,
            availableLoadsGrams = emptyList(),
            barWeightGrams = null,
        ),
    )

    private fun bodyweightDefinitions() = listOf(
        ExerciseDefinition(
            id = "exercise-1",
            name = "Отжимания",
            loadMode = LoadMode.BODYWEIGHT,
            progressionType = LoadProgressionType.NONE,
            availableLoadsGrams = emptyList(),
            barWeightGrams = null,
        ),
    )

    private fun workout(load: Long, reps: List<Int>) = CompletedWorkout(
        id = "workout-${reps.joinToString()}",
        name = "Тренировка",
        startedAt = 0,
        completedAt = 1,
        exercises = listOf(
            WorkoutExercise(
                id = "session-exercise",
                definitionId = "exercise-1",
                name = "Жим",
                loadMode = LoadMode.DUMBBELL_PER_HAND,
                repMin = 8,
                repMax = 12,
                sets = reps.mapIndexed { index, value ->
                    WorkoutSet(
                        id = "set-$index",
                        order = index,
                        loadGrams = load,
                        reps = value,
                        effort = EffortMark.RIR_1,
                        completed = true,
                    )
                },
            ),
        ),
    )

    private fun definitions() = listOf(
        ExerciseDefinition(
            id = "exercise-1",
            name = "Жим",
            loadMode = LoadMode.DUMBBELL_PER_HAND,
            progressionType = LoadProgressionType.DUMBBELL_2_KG,
            availableLoadsGrams = emptyList(),
            barWeightGrams = null,
        ),
    )
}
