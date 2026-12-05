package com.starrynight.app

import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Color as AndroidColor
import android.graphics.Paint
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.*
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import org.maplibre.android.MapLibre
import org.maplibre.android.annotations.IconFactory
import org.maplibre.android.annotations.Marker
import org.maplibre.android.annotations.MarkerOptions
import org.maplibre.android.annotations.Polygon
import org.maplibre.android.annotations.PolygonOptions
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapLibreMapOptions
import org.maplibre.android.maps.MapView
import kotlin.math.abs
import kotlin.math.roundToInt

@Suppress("DEPRECATION")
@Composable internal fun NativeMap(s:Ui,current:Hour,vm:SkyViewModel,close:()->Unit){
    val context=LocalContext.current
    val owner=LocalLifecycleOwner.current
    val mapView=remember{MapLibre.getInstance(context);MapView(context,MapLibreMapOptions().textureMode(true)).apply{onCreate(null)}}
    var map by remember{mutableStateOf<MapLibreMap?>(null)}
    var styleReady by remember{mutableStateOf(false)}
    var point by remember{mutableStateOf(s.place)}
    var sample by remember{mutableStateOf(current)}
    var fallback by remember{mutableStateOf(false)}
    var loading by remember{mutableStateOf(true)}
    var cells by remember{mutableStateOf<List<Pair<Place,Hour>>>(emptyList())}
    val polygons=remember{mutableListOf<Polygon>()}
    var marker by remember{mutableStateOf<Marker?>(null)}
    val icon=remember{val bitmap=Bitmap.createBitmap(28,28,Bitmap.Config.ARGB_8888);val c=AndroidCanvas(bitmap);val p=Paint(Paint.ANTI_ALIAS_FLAG);p.color=AndroidColor.WHITE;c.drawCircle(14f,14f,12f,p);p.color=AndroidColor.rgb(173,153,255);c.drawCircle(14f,14f,9f,p);IconFactory.getInstance(context).fromBitmap(bitmap)}
    DisposableEffect(mapView,owner){
        mapView.getMapAsync{m->
            map=m;m.uiSettings.isAttributionEnabled=false;m.uiSettings.isLogoEnabled=false
            m.moveCamera(CameraUpdateFactory.newLatLngZoom(LatLng(s.place.lat,s.place.lon),8.0))
            m.addOnMapClickListener{location->point=Place("自选观测点",location.latitude,location.longitude);true}
            m.setStyle("https://tiles.openfreemap.org/styles/dark"){styleReady=true}
        }
        if(owner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED))mapView.onStart()
        if(owner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))mapView.onResume()
        val observer=LifecycleEventObserver{_,event->when(event){Lifecycle.Event.ON_START->mapView.onStart();Lifecycle.Event.ON_RESUME->mapView.onResume();Lifecycle.Event.ON_PAUSE->mapView.onPause();Lifecycle.Event.ON_STOP->mapView.onStop();else->Unit}}
        owner.lifecycle.addObserver(observer)
        onDispose{owner.lifecycle.removeObserver(observer);if(owner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))mapView.onPause();if(owner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED))mapView.onStop();mapView.onDestroy()}
    }
    LaunchedEffect(point){
        loading=true;cells=emptyList()
        coroutineScope{
            val selected=async{runCatching{sampleWeather(point,current)}}
            val grid=async{runCatching{sampleGrid(point,current)}}
            val result=selected.await();sample=result.getOrDefault(current);fallback=result.isFailure;loading=false
            cells=grid.await().getOrDefault(emptyList())
        }
    }
    LaunchedEffect(map,styleReady,point,cells,s.bortle,s.panel){
        val m=map
        if(m!=null&&styleReady){
            if(marker==null)marker=m.addMarker(MarkerOptions().position(LatLng(point.lat,point.lon)).icon(icon)) else marker?.position=LatLng(point.lat,point.lon)
            polygons.forEach{m.removePolygon(it)};polygons.clear()
            cells.forEach{(p,h)->
                val v=if(s.panel=="map")score(h,p,s.bortle) else (100-abs(h.high-55)*1.2-h.low*.5).coerceIn(0.0,100.0).roundToInt()
                val color=scoreColor(v);val fill=AndroidColor.rgb((color.red*255).roundToInt(),(color.green*255).roundToInt(),(color.blue*255).roundToInt())
                val corners=listOf(LatLng(p.lat-.09,p.lon-.09),LatLng(p.lat-.09,p.lon+.09),LatLng(p.lat+.09,p.lon+.09),LatLng(p.lat+.09,p.lon-.09))
                polygons.add(m.addPolygon(PolygonOptions().addAll(corners).fillColor(fill).alpha(.28f).strokeColor(AndroidColor.TRANSPARENT)))
            }
        }
    }
    val value=if(s.panel=="map")score(sample,point,s.bortle) else (100-abs(sample.high-55)*1.2-sample.low*.5).coerceIn(0.0,100.0).roundToInt()
    Box(Modifier.fillMaxSize().background(Color(0xff121522))){
        AndroidView(factory={mapView},modifier=Modifier.fillMaxSize())
        Txt("网格为实时天气估算 · 点击地图查询实况",10,Color(0xffc6c7d8),Modifier.align(Alignment.TopStart).padding(12.dp).background(Color(0xe81a1c30),RoundedCornerShape(8.dp)).padding(8.dp))
        Txt("© OpenStreetMap contributors  © OpenMapTiles  OpenFreeMap",9,Color.White,Modifier.align(Alignment.BottomEnd).padding(bottom=107.dp,end=8.dp).background(Color(0xa9111321)).padding(4.dp))
        Row(Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(start=12.dp,end=12.dp,bottom=20.dp).background(Color(0xef1b1d32),RoundedCornerShape(14.dp)).border(1.dp,Color(0x20ffffff),RoundedCornerShape(14.dp)).padding(13.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.SpaceBetween){
            Column(Modifier.weight(1f)){Txt("${"%.3f".format(point.lat)}°, ${"%.3f".format(point.lon)}°",10,Color(0xffa6a8ba));Txt(if(loading)"查询中…" else "$value 分 · ${weather(sample.code)}",16,Color.White,Modifier.padding(vertical=3.dp),bold=true);Txt((if(fallback)"查询失败，沿用原观测点数据 · " else "")+"云量 ${sample.cloud.roundToInt()}% · ${"%.1f".format(sample.temp)}℃",10,Color(0xffa6a8ba))}
            Txt("设为观测点",11,Color.White,Modifier.background(Color(0xff514b86),RoundedCornerShape(11.dp)).pressable{vm.load(point);close()}.padding(horizontal=15.dp,vertical=11.dp),bold=true)
        }
    }
}
