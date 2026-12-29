package com.starrynight.app

import java.time.LocalDateTime
import kotlin.math.abs
import kotlin.math.roundToInt

/** Local and custom AI use the same selected-night snapshot. */
internal fun nightReport(forecast: Forecast, place: Place, model: Int, night: Int, bortle: Int, now: LocalDateTime): String {
    val start = now.toLocalDate().plusDays(night.toLong()).atTime(18, 0)
    val end = start.plusHours(13)
    fun hours(rows: List<Hour>) = rows.filter { !it.time.isBefore(start) && it.time.isBefore(end) }
        .distinctBy { it.time }.sortedBy { it.time }
    val ec = hours(forecast.ec)
    val icon = hours(forecast.icon)
    val selected = if (model == 0) ec else icon
    fun value(h: Hour) = score(h, place, bortle)
    fun mean(rows: List<Hour>) = rows.takeIf { it.isNotEmpty() }?.map(::value)?.average()?.roundToInt()
    fun label(rows: List<Hour>) = mean(rows)?.let { "$it（${rows.size} 小时）" } ?: "暂无数据"
    val iconByTime = icon.associateBy { it.time }
    val pairedEc = ec.filter { it.time in iconByTime }
    val pairedIcon = pairedEc.map { iconByTime.getValue(it.time) }
    val comparison = if (pairedEc.isEmpty()) "无重叠预报小时，无法比较两模型评分。" else
        "按 ${pairedEc.size} 个重叠小时比较：" +
            if (abs(mean(pairedEc)!! - mean(pairedIcon)!!) > 15) "两模型分歧较大，出发前建议再次确认云图。" else "两模型评分较为接近。"
    val runs = mutableListOf<MutableList<Hour>>()
    selected.filter { value(it) >= 65 }.forEach { h ->
        if (runs.lastOrNull()?.lastOrNull()?.time?.plusHours(1) == h.time) runs.last().add(h)
        else runs.add(mutableListOf(h))
    }
    val best = runs.maxByOrNull { it.size }
    val recommend = if (best != null) "${fmt(best.first().time)}–${fmt(best.last().time.plusHours(1))} 较适合观星"
        else if (selected.isEmpty()) "所选模型该夜暂无预报，无法推荐" else "无建议时段"
    val h = best?.firstOrNull() ?: selected.firstOrNull()
    val moment = h?.time ?: start
    val m = moon(moment, place)
    val times = moonTimes(start, place)
    val date = "${start.monthValue}月${start.dayOfMonth}日"
    val weather = if (h == null) "所选模型该夜暂无气象数据，不能判断结露风险。" else
        "${fmt(h.time)} 预报：温度 ${"%.1f".format(h.temp)}℃，露点 ${"%.1f".format(h.dew)}℃，温差 ${"%.1f".format(h.temp-h.dew)}℃。" +
            if (h.temp-h.dew < 3) "温露差较小，镜头容易结露，请准备防露带。" else "温露差尚可，仍建议携带防露设备。"
    val source = if (forecast.demo) "\n注意：部分天气为离线演示数据，不能作为实际观测决策依据。" else ""
    return "${listOf("今晚", "明晚", "后晚").getOrNull(night) ?: date+"夜间"}观星决策（${place.name} · $date · ${if (model == 0) "EC" else "ICON"}）\n" +
        "$recommend。EC 主模型评分 ${label(ec)}，ICON 参考模型评分 ${label(icon)}；$comparison$source\n\n" +
        "月光与天空\n${fmt(moment)} 月相：${m.name}，月面照明 ${"%.1f".format(m.illumination*100)}%。自18:00起下次月出 ${fmt(times[1])}，月落 ${fmt(times[0])}；建议优先选择月球位于地平线以下的时段。当前光污染按波特尔 $bortle 级估算。\n\n" +
        "设备与目标\n$weather${if (bortle >= 6) "城市天空适合观测月球与明亮行星。" else "可尝试星团、银河与其他深空目标。"}\n\n" +
        "拍摄建议\n广角银河可从 f/2.8、ISO 1600、10–15 秒起试拍；行星建议使用长焦与短视频叠加。具体参数请按天空亮度调整。\n\n" +
        "本报告为本地规则估算，天气、视宁度和目标可见性请以现场情况为准。"
}
