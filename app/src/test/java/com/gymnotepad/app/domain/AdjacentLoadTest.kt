package com.gymnotepad.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AdjacentLoadTest {
    private val planner = LoadPlanner()

    @Test fun followsActualStack() {
        val loads = listOf(30_000L, 15_000L, 22_500L)
        val type = LoadProgressionType.CUSTOM_VALUES
        assertEquals(22_500L, planner.adjacentLoad(type, 20_000, true, loads))
        assertEquals(15_000L, planner.adjacentLoad(type, 22_500, false, loads))
        assertNull(planner.adjacentLoad(type, 30_000, true, loads))
        assertNull(planner.adjacentLoad(type, 15_000, false, loads))
        assertNull(planner.adjacentLoad(type, 15_000, true))
    }

    @Test fun respectsBarAndPairedPlates() {
        val type = LoadProgressionType.BARBELL_PLATES
        assertEquals(15_000L, planner.adjacentLoad(type, null, true, bar = 15_000))
        assertNull(planner.adjacentLoad(type, 15_000, false, bar = 15_000))
        assertEquals(22_500L, planner.adjacentLoad(type, 20_000, true))
        assertEquals(20_000L, planner.adjacentLoad(type, 21_000, false))
        assertEquals(2_500L, planner.adjacentLoad(LoadProgressionType.PLATE_LOADED, null, true))
    }

    @Test fun dumbbellsChangeByTwoKilos() {
        val type = LoadProgressionType.DUMBBELL_2_KG
        assertEquals(34_000L, planner.adjacentLoad(type, 32_000, true))
        assertEquals(30_000L, planner.adjacentLoad(type, 32_000, false))
        assertNull(planner.adjacentLoad(type, 2_000, false))
        assertNull(planner.adjacentLoad(LoadProgressionType.NONE, null, true))
    }
}
