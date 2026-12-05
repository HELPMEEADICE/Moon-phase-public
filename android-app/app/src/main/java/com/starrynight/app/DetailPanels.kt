package com.starrynight.app

import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.*
import kotlin.math.roundToInt

private val panelMuted=Color(0xffa4a6ba)
private val tile=Color(0xff292b42)
@Composable internal fun BortleContent(s:Ui,vm:SkyViewModel){
    Txt("当前使用手动校准的波特尔等级。数值用于估算天空亮度，并非当前位置的实测光污染。",12,panelMuted)
    Row(Modifier.fillMaxWidth().padding(top=14.dp),horizontalArrangement=Arrangement.Center,verticalAlignment=Alignment.Bottom){Txt("${s.bortle}",48,Color.White);Txt(" / 9 级",14,panelMuted,Modifier.padding(bottom=12.dp))}
    var trackWidth by remember{mutableFloatStateOf(1f)}
    fun setLevel(x:Float){vm.update{it.copy(bortle=(1+8*(x/trackWidth).coerceIn(0f,1f)).roundToInt())}}
    Canvas(Modifier.fillMaxWidth().height(32.dp).semantics{progressBarRangeInfo=ProgressBarRangeInfo(s.bortle.toFloat(),1f..9f,7);setProgress{setLevel((it-1)/8*trackWidth);true}}
        .pointerInput(Unit){detectTapGestures{setLevel(it.x)}}.pointerInput(Unit){detectDragGestures{event,_->setLevel(event.position.x);event.consume()}}){
        trackWidth=size.width;val y=size.height/2;val x=size.width*(s.bortle-1)/8f
        drawLine(Color(0xff4a485d),Offset(0f,y),Offset(size.width,y),4.dp.toPx(),cap=StrokeCap.Round)
        drawLine(Color(0xffaa9bff),Offset(0f,y),Offset(x,y),4.dp.toPx(),cap=StrokeCap.Round)
        drawCircle(Color(0xffaa9bff),7.dp.toPx(),Offset(x,y))
    }
    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){Txt("1 · 极暗天空",10,panelMuted);Txt("9 · 市中心",10,panelMuted)}
    Txt("1–3 级：适合深空观测\n4–6 级：郊区与过渡天空\n7–9 级：城市天空，适合月球及行星",12,Color(0xffc3c4d4),Modifier.padding(top=20.dp).fillMaxWidth().background(Color(0xff272940),RoundedCornerShape(12.dp)).padding(15.dp))
}
@Composable private fun Metric(label:String,value:String,modifier:Modifier=Modifier){Column(modifier.background(tile,RoundedCornerShape(10.dp)).padding(10.dp)){Txt(label,10,Color(0xff9396ac));Txt(value,13,Color(0xfff1f1fa),bold=true)}}
@Composable internal fun AirContent(s:Ui,h:Hour){
    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){
        listOf("美国 AQI" to "${h.aqi.roundToInt()}","PM2.5" to "${"%.1f".format(h.pm)} μg/m³","能见度" to "${"%.1f".format(h.visibility/1000)} km").forEach{(a,b)->Metric(a,b,Modifier.weight(1f))}
    }
    Txt("空气质量来自 Open-Meteo；能见度随天气模型变化。"+(if(s.forecast.airDemo)" 当前空气数据为演示值。" else ""),12,panelMuted,Modifier.padding(top=16.dp))
}
@Composable internal fun WeatherContent(s:Ui,h:Hour,isHour:Boolean){
    val score=score(h,s.place,s.bortle)
    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically){Txt(weather(h.code),16,Color(0xffc3c4d4));Txt(if(isHour)"$score 分" else "${"%.1f".format(h.temp)}°",30,if(isHour)scoreColor(score) else Color.White,bold=true)}
    val metrics=if(isHour)listOf("观星条件" to grade(score),"总云量" to "${h.cloud.roundToInt()}%","高 / 中 / 低云" to "${h.high.roundToInt()} / ${h.mid.roundToInt()} / ${h.low.roundToInt()}%","温度 / 露点" to "${"%.1f".format(h.temp)}° / ${"%.1f".format(h.dew)}°","湿度" to "${h.humidity.roundToInt()}%","风速" to "${"%.1f".format(h.wind)} km/h","月球高度" to "${"%.1f".format(moon(h.time,s.place).altitude)}°") else listOf("总云量" to "${h.cloud.roundToInt()}%","高 / 中 / 低云" to "${h.high.roundToInt()} / ${h.mid.roundToInt()} / ${h.low.roundToInt()}%","相对湿度" to "${h.humidity.roundToInt()}%","露点" to "${"%.1f".format(h.dew)}°","风速" to "${"%.1f".format(h.wind)} km/h","能见度" to "${"%.1f".format(h.visibility/1000)} km")
    Column(Modifier.padding(top=16.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){metrics.chunked(2).forEach{items->Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){items.forEach{(a,b)->Metric(a,b,Modifier.weight(1f))};if(items.size==1)Spacer(Modifier.weight(1f))}}}
}
@Composable internal fun InfoContent(){
    Txt("指数是用于比较时段的经验估算，并非专业天文台预报。总云量权重最高，同时考虑月球高度与照明、手动光污染等级、空气质量、湿度和强风。",12,panelMuted)
    listOf(90 to "80–100",70 to "65–79",60 to "55–64",45 to "40–54",25 to "0–39").forEach{(n,range)->Row(Modifier.fillMaxWidth().border(BorderStroke(.5.dp,Color(0x0bffffff))).padding(vertical=7.dp),verticalAlignment=Alignment.CenterVertically){Canvas(Modifier.size(10.dp)){drawCircle(scoreColor(n))};Txt("  ${grade(n)}",12,Color(0xffc3c4d4),Modifier.weight(1f));Txt(range,12,Color(0xff9396ac))}}
    Txt("霞光指数、视宁度、透明度及云底高度均为经验估算，不能替代专业预报。",12,panelMuted,Modifier.padding(top=14.dp))
}

@Composable internal fun CityContent(s:Ui,vm:SkyViewModel,onLocate:()->Unit,close:()->Unit){
    var query by remember{mutableStateOf("")}
    Txt("当前位置：${s.place.name}　${"%.2f".format(s.place.lat)}°, ${"%.2f".format(s.place.lon)}°",12,panelMuted)
    Box(Modifier.fillMaxWidth().padding(vertical=14.dp).background(Color(0xff514b86),RoundedCornerShape(11.dp)).pressable(onLocate).padding(11.dp),contentAlignment=Alignment.Center){Txt("⌖  使用系统定位",13,Color.White,bold=true)}
    Row(Modifier.fillMaxWidth().background(Color(0xff111423),RoundedCornerShape(10.dp)).border(1.dp,Color(0x18ffffff),RoundedCornerShape(10.dp)).padding(horizontal=10.dp),verticalAlignment=Alignment.CenterVertically){
        AppIcon("search",Modifier.size(18.dp),panelMuted);Spacer(Modifier.width(7.dp))
        BasicTextField(query,{query=it},Modifier.weight(1f).padding(vertical=11.dp),singleLine=true,textStyle=androidx.compose.ui.text.TextStyle(color=Color.White,fontSize=13.sp,fontFamily=appFont),cursorBrush=SolidColor(Color(0xffb5aaff)),keyboardOptions=KeyboardOptions(imeAction=ImeAction.Search),keyboardActions=KeyboardActions(onSearch={vm.search(query)}),decorationBox={inner->Box{if(query.isEmpty())Txt("搜索城市（支持拼音或英文）",12,panelMuted);inner()}})
        Txt("搜索",12,Color(0xffb5aaff),Modifier.pressable{vm.search(query)}.padding(8.dp))
    }
    s.cities.forEach{p->Row(Modifier.fillMaxWidth().pressable{vm.load(p);close()}.padding(vertical=10.dp),verticalAlignment=Alignment.CenterVertically){Txt(p.name,13,Color.White);Txt("  ${p.region}",11,Color(0xff9396a8),Modifier.weight(1f));AppIcon("chevron",Modifier.size(16.dp),panelMuted)}}
    val cities=listOf(Place("北京",39.9042,116.4074),Shanghai,Place("广州",23.1291,113.2644),Place("成都",30.5728,104.0668))
    Row(Modifier.fillMaxWidth().padding(top=15.dp),horizontalArrangement=Arrangement.spacedBy(8.dp)){cities.forEach{p->Txt(p.name,12,Color.White,Modifier.background(Color(0xff30334b),RoundedCornerShape(8.dp)).pressable{vm.load(p);close()}.padding(horizontal=15.dp,vertical=7.dp))}}
}
