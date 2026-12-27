package com.starrynight.app

import io.github.cosinekitty.astronomy.*
import kotlinx.coroutines.*
import kotlinx.serialization.json.*
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import java.time.*
import kotlin.math.*

data class Place(val name:String,val lat:Double,val lon:Double,val region:String="")
val Shanghai = Place("上海",31.2304,121.4737)
data class Hour(val time:LocalDateTime,val cloud:Double,val high:Double,val mid:Double,val low:Double,val temp:Double,val dew:Double,val humidity:Double,val wind:Double,val visibility:Double,val code:Int,val aqi:Double,val pm:Double)
data class Forecast(val ec:List<Hour>,val icon:List<Hour>,val demo:Boolean,val airDemo:Boolean)
data class Moon(val phase:Double,val illumination:Double,val altitude:Double,val name:String)
private val http=OkHttpClient.Builder().callTimeout(12,java.util.concurrent.TimeUnit.SECONDS).build()
private val json=Json { ignoreUnknownKeys=true; isLenient=true }
private fun get(url:String):JsonObject { http.newCall(Request.Builder().url(url).build()).execute().use { if(!it.isSuccessful) error("HTTP ${it.code}"); return json.parseToJsonElement(it.body!!.string()).jsonObject } }
private fun JsonObject.arr(key:String)=this[key] as? JsonArray
private fun JsonArray?.number(i:Int, fallback:Double):Double = this?.getOrNull(i)?.jsonPrimitive?.doubleOrNull ?: fallback
private fun time(d:LocalDateTime)=Time(d.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()/86400000.0-10957.5)
private fun local(t:Time?)=t?.let { Instant.ofEpochMilli(it.toMillisecondsSince1970()).atZone(ZoneId.systemDefault()).toLocalDateTime() }
private fun observer(p:Place)=Observer(p.lat,p.lon,0.0)
private val moonCache = object:LinkedHashMap<Triple<LocalDateTime,Place,ZoneId>,Moon>(1024,.75f,true){override fun removeEldestEntry(eldest:MutableMap.MutableEntry<Triple<LocalDateTime,Place,ZoneId>,Moon>?)=size>2048}
fun moon(d:LocalDateTime,p:Place):Moon = synchronized(moonCache){moonCache.getOrPut(Triple(d,p,ZoneId.systemDefault())){computeMoon(d,p)}}
private fun computeMoon(d:LocalDateTime,p:Place):Moon { val t=time(d); val phase=moonPhase(t); val eq=equator(Body.Moon,t,observer(p),EquatorEpoch.OfDate,Aberration.Corrected); val alt=horizon(t,observer(p),eq.ra,eq.dec,Refraction.Normal).altitude; val name=when { phase<22.5||phase>=337.5->"新月";phase<67.5->"娥眉月";phase<112.5->"上弦月";phase<157.5->"盈凸月";phase<202.5->"满月";phase<247.5->"亏凸月";phase<292.5->"下弦月";else->"残月" }; return Moon(phase,illumination(Body.Moon,t).phaseFraction,alt,name) }
fun sunTimes(date:LocalDate,p:Place):List<LocalDateTime?> { val t=time(date.atStartOfDay());val o=observer(p);return listOf(local(searchAltitude(Body.Sun,o,Direction.Rise,t,1.0,-18.0)),local(searchAltitude(Body.Sun,o,Direction.Rise,t,1.0,-6.0)),local(searchRiseSet(Body.Sun,o,Direction.Rise,t,1.0)),local(searchRiseSet(Body.Sun,o,Direction.Set,t,1.0)),local(searchAltitude(Body.Sun,o,Direction.Set,t,1.0,-6.0)),local(searchAltitude(Body.Sun,o,Direction.Set,t,1.0,-18.0))) }
fun moonTimes(date:LocalDateTime,p:Place):List<LocalDateTime?> {val t=time(date);val o=observer(p);return listOf(local(searchRiseSet(Body.Moon,o,Direction.Set,t,1.5)),local(searchRiseSet(Body.Moon,o,Direction.Rise,t,1.5)))}
private data class ScoreKey(val hour:Hour,val place:Place,val bortle:Int,val zone:ZoneId)
private val scoreCache = object:LinkedHashMap<ScoreKey,Int>(1024,.75f,true){override fun removeEldestEntry(eldest:MutableMap.MutableEntry<ScoreKey,Int>?)=size>4096}
fun score(h:Hour,p:Place,bortle:Int):Int = synchronized(scoreCache){scoreCache.getOrPut(ScoreKey(h,p,bortle,ZoneId.systemDefault())){computeScore(h,p,bortle)}}
private fun computeScore(h:Hour,p:Place,bortle:Int):Int {val m=moon(h.time,p);return (100-h.cloud*.53-(if(m.altitude>0)m.illumination*16*min(1.0,m.altitude/30) else 0.0)-(bortle-1)*2.2-max(0.0,h.humidity-50)*.12-min(h.aqi,150.0)*.045-max(0.0,h.wind-15)*.3).coerceIn(0.0,100.0).roundToInt()}
fun grade(n:Int)=when {n>=80->"极佳";n>=65->"良好";n>=55->"一般";n>=40->"较差";else->"糟糕"}
fun weather(code:Int)=when {code==0->"晴朗";code<=3->"多云";code<=49->"雾";code<=67->"小雨";code<=77->"降雪";code<=82->"阵雨";else->"雷雨"}
fun fmt(d:LocalDateTime?)=d?.format(java.time.format.DateTimeFormatter.ofPattern("HH:mm"))?:"--:--"
fun nightHours(a:List<Hour>,day:Int):List<Hour>{val start=LocalDate.now().plusDays(day.toLong()).atTime(18,0);return a.filter{!it.time.isBefore(start)&&it.time.isBefore(start.plusHours(13))}}
fun avg(a:List<Hour>,p:Place,b:Int)=if(a.isEmpty())0 else a.map{score(it,p,b)}.average().roundToInt()
fun demoHours(offset:Int=0):List<Hour>{val start=LocalDate.now().atStartOfDay();return (0 until 384).map {i->val w=sin(i*.19+offset);Hour(start.plusHours(i.toLong()),(54+w*26+sin(i*.05)*12).coerceIn(8.0,95.0),44+w*18,36+w*20,30+w*16,17+sin((i-8)*Math.PI/12)*4,12+sin(i*.1),72+w*14,5+abs(w)*7,17000.0,3,63.0,28.0)}}
private const val fields="cloud_cover,cloud_cover_high,cloud_cover_mid,cloud_cover_low,temperature_2m,dew_point_2m,relative_humidity_2m,wind_speed_10m,visibility,weather_code"
internal fun firstTimeIndices(times:List<String>):Map<String,Int> = buildMap { times.forEachIndexed { i, time -> putIfAbsent(time,i) } }
suspend fun loadForecast(p:Place):Forecast=withContext(Dispatchers.Default) { coroutineScope { suspend fun request(url:String)=withContext(Dispatchers.IO){runCatching{get(url)}}
val q="latitude=${p.lat}&longitude=${p.lon}&hourly=$fields&timezone=auto&forecast_days=15";val ec=async{request("https://api.open-meteo.com/v1/forecast?$q&models=ecmwf_ifs025")};val icon=async{request("https://api.open-meteo.com/v1/forecast?$q&models=icon_global")};val air=async{request("https://air-quality-api.open-meteo.com/v1/air-quality?latitude=${p.lat}&longitude=${p.lon}&hourly=us_aqi,pm2_5&timezone=auto&forecast_days=7")};val a=air.await().getOrNull()?.get("hourly") as? JsonObject;val airTimes=firstTimeIndices(a?.arr("time")?.map{it.jsonPrimitive.content}?:emptyList());fun parse(r:Result<JsonObject>,offset:Int):List<Hour>{val h=r.getOrNull()?.get("hourly") as? JsonObject?:return demoHours(offset);val times=h.arr("time")?:return demoHours(offset);return times.mapIndexed {i,e->val s=e.jsonPrimitive.content;val ai=airTimes[s]?:-1;Hour(LocalDateTime.parse(s),h.arr("cloud_cover").number(i,50.0),h.arr("cloud_cover_high").number(i,50.0),h.arr("cloud_cover_mid").number(i,50.0),h.arr("cloud_cover_low").number(i,50.0),h.arr("temperature_2m").number(i,15.0),h.arr("dew_point_2m").number(i,10.0),h.arr("relative_humidity_2m").number(i,70.0),h.arr("wind_speed_10m").number(i,5.0),h.arr("visibility").number(i,20000.0),h.arr("weather_code").number(i,3.0).toInt(),a?.arr("us_aqi").number(ai,63.0),a?.arr("pm2_5").number(ai,28.0))}};val e=ec.await();val ic=icon.await();Forecast(parse(e,0),parse(ic,1),e.isFailure||ic.isFailure,a?.arr("us_aqi")?.any{it.jsonPrimitive.doubleOrNull!=null}!=true) } }
suspend fun climate(p:Place):ClimateYear = withContext(Dispatchers.IO){
    val y=LocalDate.now().year-1
    val d=get("https://archive-api.open-meteo.com/v1/archive?latitude=${p.lat}&longitude=${p.lon}&start_date=$y-01-01&end_date=$y-12-31&daily=cloud_cover_mean&timezone=auto")["daily"]!!.jsonObject
    val dates=d.arr("time")?:error("Missing archive dates")
    val values=d.arr("cloud_cover_mean")?:error("Missing archive cloud values")
    aggregateClimate(y,dates.map{(it as? JsonPrimitive)?.contentOrNull},
        values.map{(it as? JsonPrimitive)?.takeUnless{v->v.isString}?.doubleOrNull})
}
suspend fun searchCities(q:String):List<Place> = withContext(Dispatchers.IO){val url="https://geocoding-api.open-meteo.com/v1/search?name=${java.net.URLEncoder.encode(q,"UTF-8")}&count=8&language=zh&format=json";get(url).arr("results")?.map{val j=it.jsonObject;Place(j["name"]!!.jsonPrimitive.content,j["latitude"]!!.jsonPrimitive.double,j["longitude"]!!.jsonPrimitive.double,listOfNotNull(j["admin1"]?.jsonPrimitive?.contentOrNull,j["country"]?.jsonPrimitive?.contentOrNull).joinToString(" "))}?:emptyList()}

suspend fun sampleWeather(p:Place,h:Hour):Hour = withContext(Dispatchers.IO){val c=get("https://api.open-meteo.com/v1/forecast?latitude=${p.lat}&longitude=${p.lon}&current=cloud_cover,cloud_cover_high,cloud_cover_low,relative_humidity_2m,temperature_2m,wind_speed_10m,weather_code&timezone=auto")["current"]!!.jsonObject;fun num(k:String,v:Double)=c[k]?.jsonPrimitive?.doubleOrNull?:v
h.copy(cloud=num("cloud_cover",h.cloud),high=num("cloud_cover_high",h.high),low=num("cloud_cover_low",h.low),humidity=num("relative_humidity_2m",h.humidity),temp=num("temperature_2m",h.temp),wind=num("wind_speed_10m",h.wind),code=num("weather_code",h.code.toDouble()).toInt())}
fun starHorizon(d:LocalDateTime,p:Place,ra:Double,dec:Double):Pair<Double,Double>{val hz=horizon(time(d),observer(p),ra,dec,Refraction.Normal);return hz.azimuth to hz.altitude}

fun lunar(date:LocalDate):String {val c=android.icu.util.ChineseCalendar();c.timeInMillis=date.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli();val months=listOf("正月","二月","三月","四月","五月","六月","七月","八月","九月","十月","十一月","十二月");val days=listOf("初一","初二","初三","初四","初五","初六","初七","初八","初九","初十","十一","十二","十三","十四","十五","十六","十七","十八","十九","二十","廿一","廿二","廿三","廿四","廿五","廿六","廿七","廿八","廿九","三十");return (if(c.get(android.icu.util.Calendar.IS_LEAP_MONTH)==1)"闰" else "")+months[c.get(android.icu.util.Calendar.MONTH)]+days[c.get(android.icu.util.Calendar.DAY_OF_MONTH)-1]}


fun planetHorizon(d:LocalDateTime,p:Place,body:Body):Pair<Double,Double>{val t=time(d);val e=equator(body,t,observer(p),EquatorEpoch.OfDate,Aberration.Corrected);val hz=horizon(t,observer(p),e.ra,e.dec,Refraction.Normal);return hz.azimuth to hz.altitude}

suspend fun sampleGrid(center:Place,h:Hour):List<Pair<Place,Hour>> = withContext(Dispatchers.IO){
    val locations=(0 until 9).map{i->Place("",(center.lat+(i/3-1)*.18).coerceIn(-90.0,90.0),(center.lon+(i%3-1)*.18).coerceIn(-180.0,180.0))}
    val lat=locations.joinToString(","){it.lat.toString()};val lon=locations.joinToString(","){it.lon.toString()}
    val url="https://api.open-meteo.com/v1/forecast?latitude=$lat&longitude=$lon&current=cloud_cover,cloud_cover_high,cloud_cover_low,relative_humidity_2m,temperature_2m,dew_point_2m,wind_speed_10m&timezone=auto"
    val root=http.newCall(Request.Builder().url(url).build()).execute().use{if(!it.isSuccessful)error("HTTP ${it.code}");json.parseToJsonElement(it.body!!.string())}
    val items=if(root is JsonArray)root else JsonArray(listOf(root))
    items.mapIndexedNotNull{i,item->val c=(item as? JsonObject)?.get("current") as? JsonObject ?: return@mapIndexedNotNull null;val p=locations.getOrNull(i)?:return@mapIndexedNotNull null
        fun num(k:String,fallback:Double)=c[k]?.jsonPrimitive?.doubleOrNull?:fallback
        p to h.copy(cloud=num("cloud_cover",h.cloud),high=num("cloud_cover_high",h.high),low=num("cloud_cover_low",h.low),humidity=num("relative_humidity_2m",h.humidity),temp=num("temperature_2m",h.temp),dew=num("dew_point_2m",h.dew),wind=num("wind_speed_10m",h.wind))
    }
}
