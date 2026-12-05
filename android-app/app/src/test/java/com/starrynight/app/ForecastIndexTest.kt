package com.starrynight.app

import org.junit.Assert.assertEquals
import org.junit.Test

class ForecastIndexTest {
    @Test fun preservesFirstMatchAndMissingTimeBehavior() {
        val times = listOf("2026-12-01T00:00", "2026-12-01T01:00", "2026-12-01T00:00")
        val index = firstTimeIndices(times)
        for (time in times + "missing") {
            assertEquals(times.indexOf(time), index[time] ?: -1)
        }
        assertEquals(-1, firstTimeIndices(emptyList())["missing"] ?: -1)
    }
}
