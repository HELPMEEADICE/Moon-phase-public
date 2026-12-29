package com.starrynight.app

import java.time.LocalDateTime
import org.junit.Assert.*
import org.junit.Test

class NightReportTest {
    private val now = LocalDateTime.of(2026, 12, 29, 12, 0)
    private fun hour(day: Int, hour: Int, temp: Double, cloud: Double = 0.0) =
        Hour(now.toLocalDate().plusDays(day.toLong()).atTime(hour, 0), cloud, 0.0, 0.0, 0.0,
            temp, temp-1, 50.0, 1.0, 20000.0, 0, 20.0, 0.0)
    private fun report(ec: List<Hour>, icon: List<Hour>, model: Int = 0) =
        nightReport(Forecast(ec,icon,false,false), Shanghai,model,1,5,now)

    @Test fun selectedNightUsesTomorrowNotToday() {
        val result = report(listOf(hour(0,18,15.0),hour(1,18,-5.0),hour(1,19,-6.0)),
            listOf(hour(0,18,15.0,100.0),hour(1,18,-5.0),hour(1,19,-6.0)))
        assertTrue(result.contains("明晚观星决策"))
        assertTrue(result.contains("12月30日"))
        assertTrue(result.contains("温度 -5.0℃"))
        assertTrue(result.contains("2 个重叠小时"))
        assertTrue(result.contains("两模型评分较为接近"))
    }

    @Test fun comparisonRequiresSameHours() {
        val result = report(listOf(hour(1,18,-5.0)),listOf(hour(1,19,-6.0)))
        assertTrue(result.contains("无法比较"))
        assertFalse(result.contains("两模型评分较为接近"))
    }

    @Test fun missingIsNotZeroAndNoWeatherIsInvented() {
        val result = report(emptyList(),listOf(hour(1,18,-5.0)))
        assertTrue(result.contains("EC 主模型评分 暂无数据"))
        assertTrue(result.contains("所选模型该夜暂无气象数据"))
        assertTrue(result.contains("无法比较"))
        val both = report(emptyList(),emptyList())
        assertTrue(both.contains("ICON 参考模型评分 暂无数据"))
        assertTrue(both.contains("无法比较"))
    }
}
