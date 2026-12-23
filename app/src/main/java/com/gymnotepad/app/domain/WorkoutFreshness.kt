package com.gymnotepad.app.domain

const val STALE_WORKOUT_MILLIS: Long = 6 * 60 * 60 * 1_000L

fun isWorkoutStale(lastActivityAt: Long, now: Long): Boolean =
    now - lastActivityAt >= STALE_WORKOUT_MILLIS
