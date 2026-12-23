package com.gymnotepad.app.domain

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WorkoutFreshnessTest {
    @Test
    fun workoutBecomesStaleAtSixHoursWithoutActivity() {
        val startedAt = 1_000L

        assertFalse(isWorkoutStale(startedAt, startedAt + STALE_WORKOUT_MILLIS - 1))
        assertTrue(isWorkoutStale(startedAt, startedAt + STALE_WORKOUT_MILLIS))
    }
}
