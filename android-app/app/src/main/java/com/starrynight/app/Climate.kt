package com.starrynight.app

import java.time.LocalDate
import java.time.YearMonth

data class ClimateMonth(val month: Int, val meanCloud: Double?, val validDays: Int, val expectedDays: Int)
data class ClimateYear(val year: Int, val months: List<ClimateMonth>) {
    fun recommendedMonths(): List<Int> = months
        .filter { it.meanCloud != null && it.validDays == it.expectedDays }
        .sortedBy { it.meanCloud }
        .take(3)
        .map { it.month }
}

internal fun aggregateClimate(year: Int, dates: List<String?>, values: List<Double?>): ClimateYear {
    val samples = List(12) { mutableMapOf<Int, Double>() }
    dates.forEachIndexed { i, text ->
        val date = text?.let { runCatching { LocalDate.parse(it) }.getOrNull() } ?: return@forEachIndexed
        val cloud = values.getOrNull(i) ?: return@forEachIndexed
        if (date.year == year && cloud.isFinite() && cloud in 0.0..100.0) {
            samples[date.monthValue - 1][date.dayOfMonth] = cloud
        }
    }
    return ClimateYear(year, samples.mapIndexed { i, days ->
        ClimateMonth(i + 1, days.values.takeIf { it.isNotEmpty() }?.average(),
            days.size, YearMonth.of(year, i + 1).lengthOfMonth())
    })
}
