package com.starrynight.app

import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class ClimateTest {
    @Test fun missingAndPartialMonthsDoNotRank() {
        val dates = (1..12).flatMap { month ->
            (1..YearMonth.of(2024, month).lengthOfMonth()).map { LocalDate.of(2024, month, it) }
        }
        val values = dates.map { d ->
            when {
                d.monthValue == 12 -> null
                d.monthValue == 2 -> if (d.dayOfMonth == 1) 0.0 else null
                d.monthValue == 3 -> 0.0
                d.monthValue == 1 -> 20.0
                else -> 60.0
            }
        }
        val result = aggregateClimate(2024, dates.map { it.toString() }, values)
        assertEquals(ClimateMonth(12, null, 0, 31), result.months[11])
        assertEquals(ClimateMonth(2, 0.0, 1, 29), result.months[1])
        assertEquals(ClimateMonth(3, 0.0, 31, 31), result.months[2])
        assertEquals(listOf(3, 1, 4), result.recommendedMonths())
    }

    @Test fun invalidAndDuplicateSamplesDoNotCreateCoverage() {
        val result = aggregateClimate(2026,
            listOf("2026-02-01", "2026-02-01", "2026-02-28", "2026-02-29",
                "2025-02-01", "2026-03-01", "2026-04-01", "2026-05-01"),
            listOf(20.0, 30.0, 0.0, 90.0, 10.0, Double.NaN, -1.0, 101.0))
        assertEquals(ClimateMonth(2, 15.0, 2, 28), result.months[1])
        assertTrue(result.months.filter { it.month != 2 }.all { it.meanCloud == null })
        assertTrue(result.recommendedMonths().isEmpty())
    }

    @Test fun emptyArchiveNeverProducesPerfectWeather() {
        val result = aggregateClimate(2026, emptyList(), emptyList())
        assertEquals(12, result.months.size)
        assertTrue(result.months.all { it.meanCloud == null && it.validDays == 0 })
        assertTrue(result.recommendedMonths().isEmpty())
    }
}
