package com.starrynight.app

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.LocationManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.graphics.Paint
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.*
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectDragGestures
import io.github.cosinekitty.astronomy.Body
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.*
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import java.time.*
import kotlin.math.*
import kotlin.random.Random

internal val appFont=FontFamily(Font(R.font.dm_sans))
private val bg=Color(0xff0b0c14);private val card=Color(0xff191a2f);private val ink=Color(0xfff1f1fa);private val muted=Color(0xffa4a6ba);private val purple=Color(0xffa394ff)
internal fun scoreColor(v:Int)=Color(when {v>=80->0xff61dca8;v>=65->0xffa7d579;v>=55->0xffead172;v>=40->0xffec895a;else->0xffee5b69})
private val tabs=listOf("小时预报","晴天钟","15日预报","观星气候")
data class Ui(val place:Place=Shanghai,val forecast:Forecast=Forecast(demoHours(),demoHours(1),true,true),val loading:Boolean=true,val model:Int=0,val night:Int=0,val tab:Int=0,val panel:String="",val bortle:Int=5,val selected:Hour?=null,val clouds:Boolean=false,val sunPage:Int=0,val climate:ClimateYear?=null,val climateFailed:Boolean=false,val cities:List<Place> = emptyList())
class SkyViewModel:ViewModel(){private val _state=MutableStateFlow(Ui());val state=_state.asStateFlow();private var loadJob:Job?=null
 init{load(Shanghai)}
 fun update(f:(Ui)->Ui){_state.update(f)}
 fun load(p:Place){loadJob?.cancel();update{it.copy(place=p,loading=true,selected=null,climate=null)};loadJob=viewModelScope.launch{val f=loadForecast(p);update{it.copy(forecast=f,loading=false)}}}
 fun selectTab(i:Int){update{it.copy(tab=i)};if(i==3){val p=state.value.place;viewModelScope.launch{val result=runCatching{climate(p)};if(state.value.place==p)update{it.copy(climate=result.getOrNull(),climateFailed=result.isFailure)}}}}
 fun search(q:String){viewModelScope.launch{val c=runCatching{searchCities(q)}.getOrDefault(emptyList());update{it.copy(cities=c)}}}
}
class MainActivity:ComponentActivity(){override fun onCreate(savedInstanceState:Bundle?){super.onCreate(savedInstanceState);enableEdgeToEdge();setContent{MaterialTheme(colorScheme=darkColorScheme(background=bg,surface=card,primary=purple)){App()}}}}
@Composable internal fun Txt(text:String,size:Int=12,color:Color=ink,modifier:Modifier=Modifier,bold:Boolean=false,align:TextAlign?=null){Text(text,modifier,color=color,fontSize=size.sp,fontWeight=if(bold)FontWeight.Bold else FontWeight.Normal,fontFamily=appFont,textAlign=align,lineHeight=(size*1.4).sp)}
@Composable private fun Shell(modifier:Modifier=Modifier,delayMs:Int=0,content:@Composable ColumnScope.()->Unit){Column(modifier.cardEntrance(delayMs).fillMaxWidth().padding(bottom=16.dp).clip(RoundedCornerShape(22.dp)).background(card).border(1.dp,Color(0x26bebeE6),RoundedCornerShape(22.dp)),content=content)}
@Composable private fun App(vm:SkyViewModel=viewModel()) {val s by vm.state.collectAsStateWithLifecycle();val ctx=LocalContext.current;val location=rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()){permissions->if(permissions.values.any{it}){val manager=ctx.getSystemService(Context.LOCATION_SERVICE) as LocationManager;try{val loc=listOf(LocationManager.GPS_PROVIDER,LocationManager.NETWORK_PROVIDER).mapNotNull{runCatching{manager.getLastKnownLocation(it)}.getOrNull()}.maxByOrNull{it.time};if(loc!=null&&System.currentTimeMillis()-loc.time<120000){vm.load(Place("当前位置",loc.latitude,loc.longitude));vm.update{it.copy(panel="")}}else{val provider=listOf(LocationManager.NETWORK_PROVIDER,LocationManager.GPS_PROVIDER).firstOrNull{runCatching{manager.isProviderEnabled(it)}.getOrDefault(false)};if(provider==null)android.widget.Toast.makeText(ctx,"请开启系统定位或选择城市",android.widget.Toast.LENGTH_LONG).show() else {android.widget.Toast.makeText(ctx,"正在获取当前位置…",android.widget.Toast.LENGTH_SHORT).show();val listener=object:android.location.LocationListener{override fun onLocationChanged(location:android.location.Location){vm.load(Place("当前位置",location.latitude,location.longitude));vm.update{it.copy(panel="")}}};manager.requestSingleUpdate(provider,listener,android.os.Looper.getMainLooper());android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({manager.removeUpdates(listener)},20000)}}}catch(_:SecurityException){}}};val arr=if(s.model==0)s.forecast.ec else s.forecast.icon;val current=arr.minByOrNull{abs(Duration.between(it.time,LocalDateTime.now()).seconds)}?:demoHours()[0];val night=nightHours(arr,s.night);val hour=s.selected?:if(s.night>0)night.firstOrNull()?:current else current;val value=if(s.selected!=null)score(hour,s.place,s.bortle) else if(s.night>0&&night.isNotEmpty())avg(night,s.place,s.bortle) else score(current,s.place,s.bortle);val m=moon(hour.time,s.place);val heroTouch=remember{mutableStateOf(Offset.Zero)}
 Box(Modifier.fillMaxSize().background(bg).windowInsetsPadding(WindowInsets.safeDrawing)){Column(Modifier.widthIn(max=430.dp).fillMaxWidth().fillMaxHeight().verticalScroll(rememberScrollState()).align(Alignment.TopCenter).padding(horizontal=5.dp)) {
 Row(Modifier.fillMaxWidth().padding(horizontal=10.dp,vertical=10.dp),horizontalArrangement=Arrangement.SpaceBetween){Txt("✦  STARRY NIGHT",9,muted);Txt("⌖ ${s.place.name}",11,muted,Modifier.pressable{vm.update{it.copy(panel="city")}})}
 Shell { Box { StarField(current.cloud,value,s.panel.isEmpty(),heroTouch,Modifier.matchParentSize());Column {Row(Modifier.fillMaxWidth().height(79.dp).padding(horizontal=16.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.SpaceBetween){Column(Modifier.pressable{vm.update{it.copy(panel="city")}}){Txt("观星条件",19,bold=true);Txt("${LocalDate.now().monthValue}月${LocalDate.now().dayOfMonth}日周${"日一二三四五六"[LocalDate.now().dayOfWeek.value%7]} · UTC${ZonedDateTime.now().offset.id.replace(":00","")}  ›",12,muted)};PollutionBadge(s.bortle){vm.update{it.copy(panel="pollution")}}}
 HorizontalDivider(color=Color(0x0cffffff));Row(Modifier.fillMaxWidth().height(179.dp).padding(start=17.dp,end=17.dp,top=14.dp),horizontalArrangement=Arrangement.SpaceBetween){Column(Modifier.weight(1f)){Row(verticalAlignment=Alignment.Bottom){if(s.loading)Txt("--",58) else RollingValue(value.toDouble(),size=59,color=ink,light=true);Txt("%",23,muted,Modifier.padding(bottom=10.dp))};Row(verticalAlignment=Alignment.CenterVertically){Txt(grade(value),15,scoreColor(value),bold=true);Txt(if(value>=65)"  适宜观星  │ " else "  不宜观星  │ ",11,muted);Txt("空气 ${current.aqi.roundToInt()} ›",11,muted,Modifier.pressable{vm.update{it.copy(panel="air")}})};Spacer(Modifier.height(24.dp));Txt(recommend(night,s),11,muted)};Column(horizontalAlignment=Alignment.CenterHorizontally,modifier=Modifier.width(148.dp)){Txt("${m.name}  ${"%.1f".format(m.illumination*100)}%",14,bold=true);MoonCanvas(m,s.panel.isEmpty(),heroTouch);val mt=remember(hour.time,s.place){moonTimes(hour.time,s.place)};Txt("↓ ${fmt(mt[0])}　↑ ${fmt(mt[1])}",11)}}
 key(s.model,s.night){Row(Modifier.fillMaxWidth().padding(horizontal=17.dp),verticalAlignment=Alignment.CenterVertically){Txt("18:00",8,muted);night.take(11).forEach{h->Spacer(Modifier.weight(1f).padding(horizontal=1.dp).height(2.dp).stripEntrance(night.indexOf(h)).background(scoreColor(score(h,s.place,s.bortle))).pressable{vm.update{it.copy(selected=h,panel="hour")}})};Txt("05:00",8,muted)}}
 HeroShortcuts{panel->vm.update{it.copy(panel=panel)}} } } }
 Sunset(s,current,vm)
 ForecastPanel(s,arr,vm)
 Txt("STARRY NIGHT　·　仰望，发现更多\n天气：Open-Meteo · 天文：Astronomy Engine"+(if(s.forecast.demo)"\n当前部分天气为离线演示数据" else "")+(if(s.forecast.airDemo)"\n空气质量为离线演示数据" else ""),9,muted,Modifier.fillMaxWidth().padding(bottom=22.dp),align=TextAlign.Center)
 }
 if(s.panel in listOf("map","sunmap","sky")){val title=when(s.panel){"map"->"观星指数地图";"sunmap"->"火烧云地图";else->"实时星空识别"};FullScreen(s,current,vm,title){vm.update{it.copy(panel="")}}}
 }
 if(s.panel.isNotEmpty() && s.panel !in listOf("map","sunmap","sky")) Panels(s,current,vm,onLocate={location.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION,Manifest.permission.ACCESS_COARSE_LOCATION))})
}
private fun recommend(hours:List<Hour>,s:Ui):String{val good=hours.filter{score(it,s.place,s.bortle)>=65};val runs= mutableListOf<MutableList<Hour>>();good.forEach{h->if(runs.lastOrNull()?.lastOrNull()?.time?.plusHours(1)==h.time)runs.last().add(h) else runs.add(mutableListOf(h))};val best=runs.maxByOrNull{it.size};return if(best==null)"无建议时段" else "${fmt(best.first().time)}–${fmt(best.last().time.plusHours(1))} 较适合观星"}
@Composable private fun Sunset(s:Ui,h:Hour,vm:SkyViewModel){val date=LocalDate.now().plusDays(if(s.sunPage==1)1 else 0);val times=remember(date,s.place){sunTimes(date,s.place)};val arr=if(s.model==0)s.forecast.ec else s.forecast.icon;fun glow(t:LocalDateTime?):Int{val x=arr.minByOrNull{abs(Duration.between(it.time,t?:h.time).seconds)}?:h;return (100-abs(x.high-50)*1.2-x.low*.55-max(0.0,x.humidity-75)*.3).coerceIn(0.0,100.0).roundToInt()};val morning=glow(times[2]);val evening=glow(times[3]);Shell(delayMs=80){Column(Modifier.padding(start=16.dp,end=16.dp,top=15.dp)){Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){Column{Txt("朝晚霞预报",11,Color(0xffe3c971),bold=true);Spacer(Modifier.height(8.dp));Txt(if(max(morning,evening)>65)"近期有机会遇见绚丽霞光" else if(max(morning,evening)>45)"近两场霞光或有惊喜" else "近两场朝晚霞都不明显",15,bold=true)};SunMapButton{vm.update{it.copy(panel="sunmap")}}};Spacer(Modifier.height(18.dp));SunTrack(times,s.sunPage,s.panel.isEmpty()){page->vm.update{it.copy(sunPage=page)}};if(s.sunPage==2)Txt("日出霞光 $morning% · 日落霞光 $evening%",10,muted);Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.End){(0..2).forEach{i->Txt(if(i==s.sunPage)"●" else "•",12,muted,Modifier.pressable{vm.update{it.copy(sunPage=i)}}.padding(3.dp))}};HorizontalDivider(color=Color(0x0dffffff));Row(Modifier.fillMaxWidth().pressable{vm.update{it.copy(panel="weather")}}.padding(vertical=10.dp),verticalAlignment=Alignment.CenterVertically){Box(Modifier.size(27.dp).border(1.dp,Color(0x19ffffff),RoundedCornerShape(8.dp)).background(Color(0xff111626),RoundedCornerShape(8.dp)),contentAlignment=Alignment.Center){AppIcon("cloud",Modifier.size(20.dp),Color(0xffeecb70))};Column(Modifier.weight(1f).padding(start=10.dp)){Txt("此刻 · ${weather(h.code)}",12,bold=true);Txt("云量 ${h.cloud.roundToInt()}% · 湿度 ${h.humidity.roundToInt()}%",10,muted)};Column(horizontalAlignment=Alignment.End){Row(verticalAlignment=Alignment.CenterVertically){RollingValue(h.temp,1,13,ink,bold=true);Txt(" ℃",10,ink)};Row(verticalAlignment=Alignment.CenterVertically){AppIcon("wind",Modifier.size(14.dp),muted);Txt(" ${"%.1f".format(h.wind)} km/h  ›",10,muted)}}}}}}

@Composable private fun ForecastPanel(s:Ui,arr:List<Hour>,vm:SkyViewModel){Shell(delayMs=160) {ForecastTabs(s.tab,{vm.selectTab(it)},{vm.update{it.copy(panel="info")}});when(s.tab){0->{ForecastMatrix(s,vm);val hs=nightHours(arr,s.night).ifEmpty{arr.take(13)};Row(Modifier.fillMaxWidth().background(Color(0xff141626)).padding(horizontal=12.dp,vertical=8.dp),horizontalArrangement=Arrangement.SpaceBetween){Txt(hs.firstOrNull()?.time?.let{"${it.monthValue}月${it.dayOfMonth}日  ${lunar(it.toLocalDate())}"}?:"日期",11);Txt("云层·云海 ${if(s.clouds)"✓" else ""}",11,Color(0xffcbe8dc),Modifier.pressable{vm.update{it.copy(clouds=!it.clouds)}})};Row(Modifier.fillMaxWidth()){val labels=listOf("时间","天气","观星指数","总云量")+(if(s.clouds)listOf("高云","中云","低云","估算云底") else emptyList())+listOf("温度 / 露点","湿度","风速","视宁 / 透明");Column(Modifier.width(65.dp)){labels.forEach{Txt(it,10,muted,Modifier.height(33.dp).fillMaxWidth().wrapContentHeight(),align=TextAlign.Center)}};key(s.model,s.night){Row(Modifier.horizontalScroll(rememberScrollState())){hs.forEach{h->val v=score(h,s.place,s.bortle);val values=listOf("%02d".format(h.time.hour),if(h.cloud>30)"☁" else "☾","$v","${h.cloud.roundToInt()}%")+(if(s.clouds)listOf("${h.high.roundToInt()}%","${h.mid.roundToInt()}%","${h.low.roundToInt()}%","${max(0.0,(h.temp-h.dew)*125).roundToInt()}m") else emptyList())+listOf("${h.temp.roundToInt()}°/${h.dew.roundToInt()}°","${h.humidity.roundToInt()}%","${h.wind.roundToInt()}","${if(h.wind<10)"良" else "中"}/${if(h.visibility>15000)"良" else "中"}");Column(Modifier.width(38.dp).columnEntrance(hs.indexOf(h)).pressable{vm.update{it.copy(selected=h,panel="hour")}},horizontalAlignment=Alignment.CenterHorizontally){values.forEachIndexed{i,vv->Box(Modifier.height(33.dp).fillMaxWidth(),contentAlignment=Alignment.Center){when(i){0->Txt(vv,11,Color(0xff151521),Modifier.background(scoreColor(v),RoundedCornerShape(4.dp)).padding(horizontal=5.dp,vertical=5.dp),bold=true);1->AppIcon(if(h.code>=51)"rain" else if(h.cloud>30)"cloud" else if(h.time.hour in 6..17)"sun" else "moon",Modifier.size(19.dp),Color(0xffaab2bd));else->Txt(vv,10,if(i==2)scoreColor(v) else ink)}}}}}}}};Txt("视宁度、透明度及云底高度为经验估算 · 点击小时查看详情",9,muted,Modifier.padding(12.dp))}
 1->{Column(Modifier.padding(16.dp)){Txt("未来 72 小时晴天钟",15,bold=true);Txt("颜色越明亮，条件越适合观测",10,muted);Spacer(Modifier.height(12.dp));Row {Column{listOf("时间","云量","视宁度","透明度","湿度","风速","温度").forEach{Txt(it,10,muted,Modifier.height(19.dp))}};Column(Modifier.horizontalScroll(rememberScrollState())){(0..6).forEach{row->Row {arr.take(72).forEachIndexed{i,h->val vals=listOf(0.0,100-h.cloud,100-min(100.0,h.wind*4),min(100.0,h.visibility/250),100-h.humidity,100-min(100.0,h.wind*4),max(0.0,100-abs(h.temp-12)*3));Box(Modifier.padding(1.dp).size(13.dp).background(if(row==0)Color.Transparent else scoreColor(vals[row].roundToInt())).pressable{vm.update{it.copy(selected=h,panel="hour")}},contentAlignment=Alignment.Center){if(row==0&&i%6==0)Txt("${h.time.hour}",8,muted)}}}}}};Txt("条件较差  🟥 🟧 🟨 🟩  条件较好",10,muted,Modifier.padding(top=10.dp))}}
 2->{Column(Modifier.padding(16.dp)){Txt("未来 15 天  夜间综合条件",14,bold=true);(0..14).forEach{i->val hs=nightHours(s.forecast.ec,i);val v=avg(hs,s.place,s.bortle);Row(Modifier.fillMaxWidth().pressable{if(i<3)vm.update{it.copy(tab=0,night=i,selected=null)}else hs.firstOrNull()?.let{h->vm.update{it.copy(selected=h,panel="hour")}}}.padding(vertical=10.dp),horizontalArrangement=Arrangement.SpaceBetween){Txt(if(i==0)"今天" else "${LocalDate.now().plusDays(i.toLong()).monthValue}/${LocalDate.now().plusDays(i.toLong()).dayOfMonth}",11);Txt("☾",11);Txt(if(hs.isEmpty())"--" else "$v ${grade(v)}",11,scoreColor(v));Txt(if(hs.isEmpty())"云 --" else "云 ${hs.map{it.cloud}.average().roundToInt()}%",11,muted);Txt(if(hs.isEmpty())"--" else "${hs.minOf{it.temp}.roundToInt()}° / ${hs.maxOf{it.temp}.roundToInt()}°",11)}}}}
 else->{ClimatePanel(s)}
 }} }


@Composable private fun ClimatePanel(s:Ui){
    val climate=s.climate
    Column(Modifier.padding(17.dp)){
        Txt("${s.place.name} · 全年观星气候",15,bold=true)
        Txt((climate?.let{"统计区间：${it.year}年1月1日–12月31日。"}?:"基于上一自然年。")+" 晴朗比例为日平均云量的估算值。",10,muted)
        if(climate==null){
            Txt(if(s.climateFailed)"历史气象数据暂不可用，请检查网络后重新打开。" else "正在读取历史气象数据…",12,muted,Modifier.padding(vertical=20.dp))
        }else{
            Row(Modifier.fillMaxWidth().height(150.dp),verticalAlignment=Alignment.Bottom){
                climate.months.forEach{m->
                    val clear=m.meanCloud?.let{100-it}
                    Column(Modifier.weight(1f),horizontalAlignment=Alignment.CenterHorizontally){
                        Txt(clear?.let{"${it.roundToInt()}%"}?:"—",8,muted)
                        if(clear!=null){
                            val alpha=if(m.validDays<m.expectedDays).55f else 1f
                            Spacer(Modifier.width(14.dp).height(clear.coerceIn(5.0,100.0).dp)
                                .background(Brush.verticalGradient(listOf(purple.copy(alpha=alpha),Color(0xff6c6ab8).copy(alpha=alpha))),RoundedCornerShape(topStart=4.dp,topEnd=4.dp)))
                        }
                        Txt("${m.month}月",8,muted)
                    }
                }
            }
            val missing=climate.months.filter{it.meanCloud==null}
            val partial=climate.months.filter{it.validDays>0&&it.validDays<it.expectedDays}
            if(missing.isNotEmpty())Txt("暂无数据："+missing.joinToString("、"){"${it.month}月"},10,muted,Modifier.padding(top=4.dp))
            if(partial.isNotEmpty())Txt("部分覆盖："+partial.joinToString("、"){"${it.month}月（${it.validDays}/${it.expectedDays}天）"},10,muted,Modifier.padding(top=4.dp))
            val best=climate.recommendedMonths().joinToString("、"){"${it}月"}.ifEmpty{"完整月份不足，暂无推荐"}
            Txt("✦ 推荐季节：$best\n仅完整月份参与推荐。柱高为 100% − 平均云量，并非实测晴夜率。",11,muted,Modifier.padding(top=16.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable private fun Panels(s:Ui,current:Hour,vm:SkyViewModel,onLocate:()->Unit){val close={vm.update{it.copy(panel="")}};val title=when(s.panel){"city"->"选择观测地点";"pollution"->"光污染与波特尔等级";"air"->"空气质量";"weather"->"此刻气象详情";"hour"->s.selected?.time?.let{"${it.monthValue}月${it.dayOfMonth}日周${"日一二三四五六"[it.dayOfWeek.value%7]} ${fmt(it)}"}?:"逐小时详情";"info"->"观星指数说明";"ai"->"AI 最佳观星时机";"ai-settings"->"AI 服务设置";"map"->"观星指数地图";"sunmap"->"火烧云地图";"sky"->"实时星空识别";else->"详情"};if(s.panel=="map"||s.panel=="sunmap"||s.panel=="sky"){FullScreen(s,current,vm,title,close);return};ModalBottomSheet(onDismissRequest=close,containerColor=Color(0xff1b1d32),contentColor=ink){Column(Modifier.fillMaxWidth().heightIn(max=680.dp).verticalScroll(rememberScrollState()).padding(horizontal=18.dp).padding(bottom=36.dp)){Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){Txt(title,16,bold=true);Txt("✕",20,muted,Modifier.pressable{close()})};Spacer(Modifier.height(18.dp));when(s.panel){"city"->{CityContent(s,vm,onLocate,close)}
 "pollution"->{BortleContent(s,vm)}
 "air"->{AirContent(s,current)}
 "weather","hour"->{WeatherContent(s,if(s.panel=="hour")s.selected?:current else current,s.panel=="hour")}
 "info"->{InfoContent()}
 "ai"->{val hours=nightHours(if(s.model==0)s.forecast.ec else s.forecast.icon,s.night);val reportMoment=remember(s.place){LocalDateTime.now()};val reportMoon=remember(reportMoment,s.place){moon(reportMoment,s.place)};val reportTimes=remember(reportMoment,s.place){moonTimes(reportMoment,s.place)};val ec=avg(nightHours(s.forecast.ec,0),s.place,s.bortle);val icon=avg(nightHours(s.forecast.icon,0),s.place,s.bortle);val report="今晚观星决策\n${recommend(hours,s)}。EC 主模型评分 $ec，ICON 参考模型评分 $icon；${if(abs(ec-icon)>15)"两模型分歧较大，出发前建议再次确认云图。" else "两模型趋势较为接近。"}\n\n月光与天空\n${reportMoon.name}，月面照明 ${"%.1f".format(reportMoon.illumination*100)}%。月出 ${fmt(reportTimes[1])}，月落 ${fmt(reportTimes[0])}；建议优先选择月球位于地平线以下的时段。当前光污染按波特尔 ${s.bortle} 级估算。\n\n设备与目标\n温度 ${"%.1f".format(current.temp)}℃，露点 ${"%.1f".format(current.dew)}℃，温差 ${"%.1f".format(current.temp-current.dew)}℃。${if(current.temp-current.dew<3)"温露差较小，镜头容易结露，请准备防露带。" else "温露差尚可，仍建议携带防露设备。"}${if(s.bortle>=6)"城市天空适合观测月球与明亮行星。" else "可尝试星团、银河与其他深空目标。"}\n\n拍摄建议\n广角银河可从 f/2.8、ISO 1600、10–15 秒起试拍；行星建议使用长焦与短视频叠加。具体参数请按天空亮度调整。\n\n本报告为本地规则估算，天气、视宁度和目标可见性请以现场情况为准。";val ctx=LocalContext.current;var text by remember{mutableStateOf("")};var source by remember{mutableStateOf("本地规则分析")};LaunchedEffect(report){val prefs=ctx.getSharedPreferences("ai",Context.MODE_PRIVATE);val key=prefs.getString("key","").orEmpty();text="";if(key.isBlank()){source="本地规则分析";var i=0;while(i<report.length){i=(i+4).coerceAtMost(report.length);text=report.take(i);delay(14)}}else{source="正在连接 AI 服务…";try{streamCustomAi(prefs.getString("url","https://api.openai.com/v1/chat/completions").orEmpty(),key,prefs.getString("model","gpt-4o-mini").orEmpty(),report).collect{part->source="AI 流式响应";text+=part}}catch(e:CancellationException){throw e}catch(e:Exception){if(text.isBlank()){source="本地规则分析";text=report+"\n\n自定义 AI 服务不可用，已使用本地分析。"}else{source="AI 连接中断";text+="\n\n连接中断，以上为已接收内容。"}}}};Txt("✦ $source · ${s.place.name}",10,Color(0xffe9cf83),Modifier.background(Color(0xff3c3540),RoundedCornerShape(20.dp)).padding(horizontal=10.dp,vertical=3.dp));Txt(text,13,ink,Modifier.padding(vertical=15.dp));Action("配置 OpenAI 兼容接口"){vm.update{it.copy(panel="ai-settings")}}}
 "ai-settings"->{val ctx=LocalContext.current;val prefs=remember{ctx.getSharedPreferences("ai",Context.MODE_PRIVATE)};var url by remember{mutableStateOf(prefs.getString("url","https://api.openai.com/v1/chat/completions").orEmpty())};var model by remember{mutableStateOf(prefs.getString("model","gpt-4o-mini").orEmpty())};var key by remember{mutableStateOf(prefs.getString("key","").orEmpty())};Txt("OpenAI 兼容接口（可选）",12,muted);TextField(url,{url=it},label={Txt("接口地址")},modifier=Modifier.fillMaxWidth());TextField(model,{model=it},label={Txt("模型")},modifier=Modifier.fillMaxWidth());TextField(key,{key=it},label={Txt("API Key")},visualTransformation=androidx.compose.ui.text.input.PasswordVisualTransformation(),modifier=Modifier.fillMaxWidth());Action("保存并返回"){prefs.edit().putString("url",url).putString("model",model).putString("key",key).apply();vm.update{it.copy(panel="ai")}}}
 }} }}
@Composable private fun Action(label:String,onClick:()->Unit){Box(Modifier.fillMaxWidth().padding(vertical=12.dp).clip(RoundedCornerShape(11.dp)).background(Color(0xff514b86)).pressable{onClick()}.padding(12.dp),contentAlignment=Alignment.Center){Txt(label,13,bold=true)}}

@Composable private fun FullScreen(s:Ui,current:Hour,vm:SkyViewModel,title:String,close:()->Unit){BackHandler(onBack=close);Column(Modifier.fillMaxSize().background(bg)){Row(Modifier.fillMaxWidth().padding(16.dp),horizontalArrangement=Arrangement.SpaceBetween){Txt(title,16,bold=true);Txt("✕",20,muted,Modifier.pressable{close()})};Box(Modifier.weight(1f).fillMaxWidth()){if(s.panel=="sky")SkyChart(s) else NativeMap(s,current,vm,close)}}}
