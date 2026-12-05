package com.starrynight.app

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.view.LifecycleCameraController
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.draw.alpha
import android.content.Context
import android.graphics.Paint
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.*
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import io.github.cosinekitty.astronomy.Body
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import kotlin.math.*

private data class Star(val name:String,val ra:Double,val dec:Double,val mag:Double)
private val brightStars=listOf(Star("天狼星",6.752,-16.72,-1.46),Star("参宿四",5.919,7.407,.42),Star("参宿七",5.242,-8.20,.13),Star("参宿五",5.603,-1.20,1.69),Star("参宿六",5.679,-1.94,1.74),Star("参宿一",5.533,-.30,2.23),Star("北极星",2.53,89.26,1.98),Star("织女星",18.615,38.78,.03),Star("牛郎星",19.846,8.87,.77),Star("天津四",20.69,45.28,1.25),Star("五车二",5.278,46.0,.08),Star("毕宿五",4.599,16.51,.85),Star("北河三",7.755,28.03,1.14),Star("轩辕十四",10.139,11.97,1.35),Star("大角星",14.261,19.18,-.05),Star("角宿一",13.42,-11.16,.98),Star("心宿二",16.49,-26.43,1.06),Star("天枢",11.06,61.75,1.79),Star("天璇",11.03,56.38,2.37),Star("天玑",11.90,53.69,2.44),Star("天权",12.26,57.03,3.31),Star("玉衡",12.90,55.96,1.77),Star("开阳",13.4,54.93,2.27),Star("摇光",13.79,49.31,1.86),Star("王良一",.15,59.15,2.27),Star("王良二",.945,60.72,2.24),Star("策",1.43,60.23,2.47),Star("阁道三",1.91,63.67,2.68),Star("王良四",2.29,59.15,3.35))

@Composable internal fun SkyChart(s:Ui){
    val context=LocalContext.current
    val lifecycle by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val resumed=lifecycle.isAtLeast(Lifecycle.State.RESUMED)
    var pointing by remember{mutableStateOf(false)};var azimuth by remember{mutableFloatStateOf(0f)};var elevation by remember{mutableFloatStateOf(0f)}
    var hours by remember{mutableFloatStateOf(0f)};var zoom by remember{mutableFloatStateOf(1f)}
    var message by remember{mutableStateOf("拖动旋转星图，点击亮星了解更多")}
    var camera by remember{mutableStateOf(false)}
    val cameraPermission=rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()){granted->if(granted)camera=true else message="未获得相机权限，已保留手势星图"}
    val manager=remember{context.getSystemService(Context.SENSOR_SERVICE) as SensorManager}
    val sensor=remember{manager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)}
    DisposableEffect(pointing,resumed){
        val listener=object:SensorEventListener{
            override fun onAccuracyChanged(sensor:Sensor?,accuracy:Int){}
            override fun onSensorChanged(event:SensorEvent){val matrix=FloatArray(9);SensorManager.getRotationMatrixFromVector(matrix,event.values);val east=-matrix[2];val north=-matrix[5];val up=-matrix[8];azimuth=Math.toDegrees(atan2(east.toDouble(),north.toDouble())).toFloat();elevation=Math.toDegrees(asin(up.coerceIn(-1f,1f).toDouble())).toFloat()}
        }
        if(pointing&&resumed&&sensor!=null)manager.registerListener(listener,sensor,SensorManager.SENSOR_DELAY_GAME)
        onDispose{manager.unregisterListener(listener)}
    }
    val allStars=remember{brightStars+listOf(Star("木星",0.0,0.0,0.0),Star("火星",0.0,0.0,0.0),Star("金星",0.0,0.0,0.0),Star("土星",0.0,0.0,0.0))}
    val date=remember(hours){LocalDateTime.now().plusHours(hours.roundToInt().toLong())}
    val positions=remember(date,s.place){brightStars.map{starHorizon(date,s.place,it.ra,it.dec)}+listOf(Body.Jupiter,Body.Mars,Body.Venus,Body.Saturn).map{planetHorizon(date,s.place,it)}}
    val hitPoints=remember{mutableListOf<Pair<Offset,Int>>()}
    Box(Modifier.fillMaxSize().drawBehind{drawRect(Brush.radialGradient(listOf(Color(0xff1e2d4d),Color(0xff0a0d1a)),center=Offset(size.width*.5f,size.height*.45f),radius=size.maxDimension*.7f))}){
        if(camera)SkyCameraPreview(onError={camera=false;message="相机不可用，已保留手势星图"})
        Canvas(Modifier.fillMaxWidth().fillMaxHeight(.75f)
            .pointerInput(Unit){detectTapGestures{tap->val hit=hitPoints.minByOrNull{(it.first-tap).getDistance()};if(hit!=null&&(hit.first-tap).getDistance()<18.dp.toPx()){val star=allStars[hit.second];message=if(hit.second<brightStars.size)"${star.name} · 赤经 ${star.ra}h · 赤纬 ${star.dec}°" else star.name}}}
            .pointerInput(pointing){detectTransformGestures{_,pan,z,_->if(!pointing)azimuth+=pan.x*.5f;zoom=(zoom*z).coerceIn(.7f,1.5f)}}){
            val center=Offset(size.width/2,size.height*.48f);val radius=min(size.width,size.height)*.43f*zoom
            listOf(30,60,90).forEach{angle->drawCircle(Color(0x556c7890),radius*(90-angle)/90,center,style=Stroke(1.dp.toPx()))}
            for(i in 0 until 12){val a=i*PI/6;drawLine(Color(0x556c7890),center,Offset(center.x+sin(a).toFloat()*radius,center.y-cos(a).toFloat()*radius),1.dp.toPx())}
            val paint=Paint().apply{isAntiAlias=true;color=android.graphics.Color.rgb(154,166,197);textSize=11.sp.toPx()}
            listOf("北","东","南","西").forEachIndexed{i,v->val a=i*PI/2;drawContext.canvas.nativeCanvas.drawText(v,center.x+sin(a).toFloat()*radius*1.06f-5.dp.toPx(),center.y-cos(a).toFloat()*radius*1.06f+4.dp.toPx(),paint)}
            val visible=mutableListOf<Boolean>()
            val points=positions.map{(bearing,alt)->if(pointing){
                val a=bearing*PI/180;val h=alt*PI/180;val head=azimuth*PI/180;val pitch=elevation*PI/180
                val east=cos(h)*sin(a);val north=cos(h)*cos(a);val up=sin(h)
                val forward=east*sin(head)*cos(pitch)+north*cos(head)*cos(pitch)+up*sin(pitch)
                val right=east*cos(head)-north*sin(head);val vertical=-east*sin(head)*sin(pitch)-north*cos(head)*sin(pitch)+up*cos(pitch)
                visible.add(alt>0&&forward>.15);Offset(center.x+(radius*right/max(.15,forward)).toFloat(),center.y-(radius*vertical/max(.15,forward)).toFloat())
            }else{visible.add(alt>0);val r=radius*((90-alt)/90).toFloat();val a=(bearing+azimuth)*PI/180;Offset(center.x+sin(a).toFloat()*r,center.y-cos(a).toFloat()*r)}}
            listOf(listOf(1,5,3,4,2),listOf(17,18,19,20,21,22,23),listOf(24,25,26,27,28),listOf(7,9,8)).forEach{line->line.zipWithNext().forEach{(a,b)->if(visible[a]&&visible[b])drawLine(Color(0x668f99d7),points[a],points[b],1.dp.toPx())}}
            hitPoints.clear();paint.color=android.graphics.Color.rgb(199,208,237);paint.textSize=10.sp.toPx()
            points.forEachIndexed{i,p->if(visible[i]){hitPoints.add(p to i);drawCircle(if(i<brightStars.size)Color(0xffeef2ff) else Color(0xfff1c891),(3-allStars[i].mag*.5).toFloat().coerceAtLeast(1.2f).dp.toPx(),p);drawContext.canvas.nativeCanvas.drawText(allStars[i].name,p.x+5.dp.toPx(),p.y-5.dp.toPx(),paint)}}
        }
        Column(Modifier.align(Alignment.TopStart).padding(start=20.dp,top=20.dp)){Txt("✦ ${s.place.name}的天空",14,Color.White);Txt(date.format(DateTimeFormatter.ofPattern("M月d日 HH:mm")),10,Color(0xffa0aac3),Modifier.padding(top=5.dp))}
        Txt("✧ $message",11,Color(0xffd5d9e8),Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(start=15.dp,end=15.dp,bottom=110.dp).background(Color(0xab1c213a),RoundedCornerShape(10.dp)).padding(10.dp))
        Row(Modifier.align(Alignment.BottomStart).padding(start=15.dp,bottom=65.dp),horizontalArrangement=Arrangement.spacedBy(6.dp)){
            SkyButton("−"){zoom=(zoom-.15f).coerceAtLeast(.7f)}
            SkyButton("＋"){zoom=(zoom+.15f).coerceAtMost(1.5f)}
            SkyButton("↻"){azimuth=0f;zoom=1f;hours=0f}
            SkyButton("▣ AR",camera){if(camera)camera=false else if(!context.packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_ANY))message="设备没有可用相机，已保留手势星图" else if(ContextCompat.checkSelfPermission(context,Manifest.permission.CAMERA)==PackageManager.PERMISSION_GRANTED)camera=true else cameraPermission.launch(Manifest.permission.CAMERA)}
            SkyButton(if(pointing)"⌖ 指向 ✓" else "⌖ 指向",pointing){if(sensor==null)message="设备没有旋转矢量传感器，使用手势旋转" else pointing=!pointing}
        }
        Row(Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(start=18.dp,end=18.dp,bottom=20.dp),verticalAlignment=Alignment.CenterVertically){
            Txt("时间旅行",10,Color(0xffc7c9da));Spacer(Modifier.width(9.dp));SkyTimeSlider(hours,{hours=it},Modifier.weight(1f));Spacer(Modifier.width(9.dp));Txt("${if(hours>0)"+" else ""}${hours.roundToInt()}h",10,Color(0xffc7c9da))
        }
    }
}
@Composable private fun SkyButton(label:String,active:Boolean=false,onClick:()->Unit){Txt(label,11,Color.White,Modifier.background(if(active)Color(0xff756bc0) else Color(0xff292d49),RoundedCornerShape(8.dp)).pressable(onClick).padding(horizontal=9.dp,vertical=7.dp))}
@Composable private fun SkyTimeSlider(value:Float,onValue:(Float)->Unit,modifier:Modifier=Modifier){
    var width by remember{mutableFloatStateOf(1f)}
    fun set(x:Float){onValue((-24+48*(x/width).coerceIn(0f,1f)).roundToInt().toFloat())}
    Canvas(modifier.height(32.dp).semantics{progressBarRangeInfo=ProgressBarRangeInfo(value,-24f..24f,47);setProgress{onValue(it.roundToInt().toFloat().coerceIn(-24f,24f));true}}
        .pointerInput(Unit){detectTapGestures{set(it.x)}}.pointerInput(Unit){detectDragGestures{event,_->set(event.position.x);event.consume()}}){width=size.width;val y=size.height/2;val x=size.width*(value+24)/48;drawLine(Color(0xff55566d),Offset(0f,y),Offset(size.width,y),3.dp.toPx());drawLine(Color(0xffb0a2ff),Offset(0f,y),Offset(x,y),3.dp.toPx());drawCircle(Color(0xffb0a2ff),6.dp.toPx(),Offset(x,y))}
}

@Composable private fun SkyCameraPreview(onError:()->Unit){
    val context=LocalContext.current;val owner=LocalLifecycleOwner.current
    val controller=remember{LifecycleCameraController(context).apply{cameraSelector=CameraSelector.DEFAULT_BACK_CAMERA;setEnabledUseCases(0)}}
    val error by rememberUpdatedState(onError)
    DisposableEffect(controller,owner){
        try{controller.bindToLifecycle(owner)}catch(_:Exception){error()}
        onDispose{controller.unbind()}
    }
    AndroidView(factory={PreviewView(it).apply{implementationMode=PreviewView.ImplementationMode.COMPATIBLE;scaleType=PreviewView.ScaleType.FILL_CENTER;this.controller=controller}},modifier=Modifier.fillMaxSize().alpha(.4f))
}
