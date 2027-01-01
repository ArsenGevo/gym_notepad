package com.gymnotepad.app.data

import org.junit.Assert.assertTrue
import org.junit.Test

class BackupValidatorTest {
    private val session = mapOf<String, Any?>(
        "id" to "s1",
        "name" to "Тренировка A",
        "status" to "ACTIVE",
        "startedAt" to 1_700_000_000_000L,
        "lastActivityAt" to 1_700_000_000_001L,
        "completedAt" to null,
    )
    private val exercise = mapOf<String, Any?>(
        "id" to "e1",
        "name" to "Приседания",
        "loadMode" to "EXTERNAL_TOTAL",
        "progressionType" to "BARBELL_PLATES",
        "barWeightGrams" to 20_000L,
        "notes" to "",
        "referenceUrl" to "",
        "createdAt" to 1_700_000_000_000L,
        "archived" to 0L,
    )
    private val sessionExercise = mapOf<String, Any?>(
        "id" to "se1",
        "sessionId" to "s1",
        "exerciseDefinitionId" to "e1",
        "name" to "Приседания",
        "sortOrder" to 0L,
        "loadMode" to "EXTERNAL_TOTAL",
        "repMin" to 8L,
        "repMax" to 12L,
        "instructions" to "",
        "referenceUrl" to "",
        "workoutNote" to "",
    )

    private fun workoutSet(
        effort: Any? = "RIR_1",
        reps: Any? = 0L,
        loadGrams: Any? = -1_000L,
    ) = mapOf<String, Any?>(
        "id" to "set1",
        "sessionExerciseId" to "se1",
        "sortOrder" to 0L,
        "loadGrams" to loadGrams,
        "reps" to reps,
        "effort" to effort,
        "completed" to 1L,
        "completedAt" to null,
        "previousLoadGrams" to null,
        "previousReps" to null,
    )

    private fun rejection(tables: Map<String, List<Map<String, Any?>>>): IllegalArgumentException {
        val error = runCatching { validateBackupRows(tables) }.exceptionOrNull()
        check(error is IllegalArgumentException) { "Ожидался IllegalArgumentException, получено: $error" }
        return error
    }

    private fun assertRejected(tables: Map<String, List<Map<String, Any?>>>, vararg expected: String) {
        val message = rejection(tables).message.orEmpty()
        expected.forEach { assertTrue("В сообщении нет «$it»: $message", message.contains(it)) }
    }

    @Test fun validBackupRowsPassValidation() {
        validateBackupRows(
            mapOf(
                "workout_sessions" to listOf(
                    session,
                    session + mapOf("status" to "COMPLETED", "completedAt" to 1_700_000_000_002L),
                    session + mapOf("status" to "COMPLETED", "completedAt" to 42),
                ),
                "exercises" to listOf(exercise),
                "session_exercises" to listOf(sessionExercise),
                "workout_sets" to listOf(
                    workoutSet(),
                    workoutSet(effort = "UNKNOWN", reps = null, loadGrams = null),
                ),
            ),
        )
    }

    @Test fun legacyRowsOutOfRangeAreStillAccepted() {
        validateBackupRows(
            mapOf(
                "workout_sessions" to listOf(session + mapOf("startedAt" to -5L, "lastActivityAt" to 0L)),
                "exercises" to listOf(exercise + mapOf("barWeightGrams" to -1L)),
                "session_exercises" to listOf(sessionExercise + mapOf("repMin" to 0L, "repMax" to -3L)),
                "workout_sets" to listOf(workoutSet(reps = 9_999_999_999L, loadGrams = 9_999_999_999_999L)),
            ),
        )
    }

    @Test fun dangerousColumnNameIsRejected() {
        assertRejected(
            mapOf("workout_sessions" to listOf(session + mapOf("name) VALUES(1);--" to "x"))),
            "workout_sessions",
            "name) VALUES(1);--",
        )
    }

    @Test fun unknownLoadModeIsRejectedInExercises() {
        assertRejected(
            mapOf("exercises" to listOf(exercise + mapOf("loadMode" to "SUPERSET"))),
            "exercises",
            "loadMode",
        )
    }

    @Test fun missingLoadModeIsRejectedInExercises() {
        assertRejected(mapOf("exercises" to listOf(exercise - "loadMode")), "exercises", "loadMode")
    }

    @Test fun nullLoadModeIsRejectedInExercises() {
        assertRejected(
            mapOf("exercises" to listOf(exercise + mapOf("loadMode" to null))),
            "exercises",
            "loadMode",
        )
    }

    @Test fun unknownLoadModeIsRejectedInSessionExercises() {
        assertRejected(
            mapOf("session_exercises" to listOf(sessionExercise + mapOf("loadMode" to "SUPERSET"))),
            "session_exercises",
            "loadMode",
        )
    }

    @Test fun missingLoadModeIsRejectedInSessionExercises() {
        assertRejected(
            mapOf("session_exercises" to listOf(sessionExercise - "loadMode")),
            "session_exercises",
            "loadMode",
        )
    }

    @Test fun nullLoadModeIsRejectedInSessionExercises() {
        assertRejected(
            mapOf("session_exercises" to listOf(sessionExercise + mapOf("loadMode" to null))),
            "session_exercises",
            "loadMode",
        )
    }

    @Test fun unknownProgressionTypeIsRejected() {
        assertRejected(
            mapOf("exercises" to listOf(exercise + mapOf("progressionType" to "SUPERSET"))),
            "exercises",
            "progressionType",
        )
    }

    @Test fun unknownEffortIsRejected() {
        assertRejected(
            mapOf("workout_sets" to listOf(workoutSet(effort = "RIR_3"))),
            "workout_sets",
            "effort",
        )
    }

    @Test fun nonStringEffortIsRejected() {
        assertRejected(mapOf("workout_sets" to listOf(workoutSet(effort = 7L))), "workout_sets", "effort")
    }

    @Test fun missingEffortIsRejected() {
        assertRejected(
            mapOf("workout_sets" to listOf(workoutSet().filterKeys { it != "effort" })),
            "workout_sets",
            "effort",
        )
    }

    @Test fun unknownStatusIsRejected() {
        assertRejected(
            mapOf("workout_sessions" to listOf(session + mapOf("status" to "ARCHIVED"))),
            "workout_sessions",
            "status",
        )
    }

    @Test fun completedSessionWithNullCompletedAtIsRejected() {
        assertRejected(
            mapOf("workout_sessions" to listOf(session + mapOf("status" to "COMPLETED"))),
            "workout_sessions",
            "completedAt",
        )
    }

    @Test fun completedSessionWithoutCompletedAtIsRejected() {
        assertRejected(
            mapOf("workout_sessions" to listOf((session - "completedAt") + mapOf("status" to "COMPLETED"))),
            "workout_sessions",
            "completedAt",
        )
    }

    @Test fun completedSessionWithStringCompletedAtIsRejected() {
        assertRejected(
            mapOf("workout_sessions" to listOf(session + mapOf("status" to "COMPLETED", "completedAt" to "вчера"))),
            "workout_sessions",
            "completedAt",
        )
    }
}
