package com.starrynight.app

import android.animation.ValueAnimator
import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import kotlin.math.*
import kotlin.random.Random

private data class AtmosphereStar(val x:Float,val y:Float,val radius:Float,val opacity:Float,val speed:Float,val phase:Float,val warm:Boolean)
private fun webStars():List<AtmosphereStar> {
    var seed=37921L
    fun random():Float { seed=(seed*16807)%2147483647; return ((seed-1).toDouble()/2147483646).toFloat() }
    return List(52){AtmosphereStar(random(),random(),.35f+random()*.8f,.3f+random()*.7f,.00055f+random()*.0012f,random()*(2*PI).toFloat(),random()>.72f)}
}
private fun motionEnabled() = ValueAnimator.areAnimatorsEnabled()

@Composable private fun rememberTilt(active:Boolean):Pair<Float,Float> {
    val context=LocalContext.current
    val lifecycle by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val manager=remember{context.getSystemService(Context.SENSOR_SERVICE) as SensorManager}
    val sensor=remember{manager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)}
    var x by remember{mutableFloatStateOf(0f)}
    var y by remember{mutableFloatStateOf(0f)}
    DisposableEffect(active,lifecycle,sensor){
        val listener=object:SensorEventListener{
            override fun onAccuracyChanged(sensor:Sensor?,accuracy:Int){}
            override fun onSensorChanged(event:SensorEvent){val matrix=FloatArray(9);val orientation=FloatArray(3);SensorManager.getRotationMatrixFromVector(matrix,event.values);SensorManager.getOrientation(matrix,orientation);x=(orientation[2]*1.2f).coerceIn(-1f,1f);y=(orientation[1]*.7f).coerceIn(-1f,1f)}
        }
        if(active&&motionEnabled()&&lifecycle.isAtLeast(Lifecycle.State.RESUMED)&&sensor!=null)manager.registerListener(listener,sensor,SensorManager.SENSOR_DELAY_UI)
        onDispose{manager.unregisterListener(listener)}
    }
    return x to y
}

@Composable internal fun StarField(cloud:Double,value:Int,active:Boolean,touch:MutableState<Offset>,modifier:Modifier=Modifier){
    val lifecycle by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val running=active&&motionEnabled()&&lifecycle.isAtLeast(Lifecycle.State.RESUMED)
    val stars=remember{webStars()}
    val tilt=rememberTilt(running)
    var timeMs by remember{mutableLongStateOf(0)}
    var meteorStart by remember{mutableLongStateOf(-1)}
    var nextMeteor by remember{mutableLongStateOf(0)}
    val rng=remember{Random(81319)}
    LaunchedEffect(running){
        if(running){
            var first=true
            while(true){withFrameNanos{frame->
                timeMs=frame/1_000_000
                if(first){nextMeteor=timeMs+6000+rng.nextInt(6001);first=false}
                if(meteorStart<0&&timeMs>=nextMeteor)meteorStart=timeMs
                if(meteorStart>=0&&timeMs-meteorStart>=1050){meteorStart=-1;nextMeteor=timeMs+6000+rng.nextInt(6001)}
            }}
        }
    }
    Canvas(modifier){
      translate(left=-(tilt.first+touch.value.x)*4.dp.toPx(),top=-(tilt.second+touch.value.y)*3.dp.toPx()) {
        val clarity=((1-cloud/125)*.72+value/300.0).coerceIn(.15,1.0).toFloat()
        stars.forEach{s->val pulse=if(running).65f+.35f*sin(timeMs*s.speed+s.phase) else .75f;drawCircle((if(s.warm)Color(0xfff6dbb6) else Color(0xffd7e5ff)).copy(alpha=(s.opacity*pulse*clarity*.66f).coerceIn(0f,1f)),s.radius.dp.toPx(),Offset(size.width*s.x,size.height*s.y))}
        if(running&&meteorStart>=0){val p=(timeMs-meteorStart)/1050f;val alpha=sin(p*PI).toFloat()*clarity*.42f;val head=Offset(size.width*(.87f-p*.52f),size.height*(.08f+p*.43f));val tail=Offset(head.x+size.width*.13f,head.y-size.height*.11f);drawLine(Brush.linearGradient(listOf(Color(0xffe0efff).copy(alpha=alpha.coerceIn(0f,1f)),Color.Transparent),head,tail),head,tail,.8.dp.toPx())}
        val mist=((cloud-35)/65).coerceIn(0.0,1.0).toFloat()*.32f
        val drift=if(running)sin(timeMs/18000.0*PI).toFloat()*.03f else 0f
        drawRect(Brush.radialGradient(listOf(Color(0x22b8c9ed).copy(alpha=mist*.13f),Color.Transparent),Offset(size.width*(.32f+drift),size.height*.35f),size.width*.52f))
        drawRect(Brush.radialGradient(listOf(Color(0x327c90c6).copy(alpha=mist*.20f),Color.Transparent),Offset(size.width*(.8f-drift),size.height*.75f),size.width*.48f))
      }
    }
}

@Composable internal fun MoonCanvas(m:Moon,active:Boolean,touch:MutableState<Offset>){
    val lifecycle by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val running=active&&motionEnabled()&&lifecycle.isAtLeast(Lifecycle.State.RESUMED)
    val context=LocalContext.current
    val sensor=remember{(context.getSystemService(Context.SENSOR_SERVICE) as SensorManager).getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)}
    val tilt=rememberTilt(running)
    var tick by remember{mutableLongStateOf(0)}
    val perspective=remember{android.graphics.Camera()};val perspectiveMatrix=remember{android.graphics.Matrix()}
    val phase=remember{Animatable(m.phase.toFloat())}
    LaunchedEffect(m.phase){val raw=m.phase.toFloat();val current=((phase.value%360)+360)%360;val delta=((raw-current+540)%360)-180;if(motionEnabled())phase.animateTo(phase.value+delta,spring(dampingRatio=1.0f,stiffness=90f)) else phase.snapTo(raw)}
    LaunchedEffect(running){if(running)while(true)withFrameNanos{tick=it/1_000_000}}
    val px=if(sensor==null)touch.value.x else tilt.first;val py=if(sensor==null)touch.value.y else tilt.second
    Box(Modifier.padding(vertical=7.dp).size(112.dp)
        .pointerInput(sensor){if(sensor==null)detectDragGestures(onDragEnd={touch.value=Offset.Zero}){_,drag->touch.value=Offset((touch.value.x+drag.x/100).coerceIn(-1f,1f),(touch.value.y+drag.y/100).coerceIn(-1f,1f))}},contentAlignment=Alignment.Center){
        Canvas(Modifier.requiredSize(160.dp)){
          translate(left=px*5.dp.toPx(),top=py*4.dp.toPx()){
            val c=Offset(size.width/2,size.height/2);val r=size.width/2
            val halo=if(running)(.62+.18*sin(tick/5000.0*2*PI)).toFloat() else .62f
            drawCircle(Brush.radialGradient(0f to Color(0xff93b4ff).copy(alpha=halo*.44f),.68f to Color(0xff6b85e9).copy(alpha=halo*.15f),1f to Color.Transparent,center=c,radius=r),r,c)
          }
        }
        Canvas(Modifier.fillMaxSize()){
          val native=drawContext.canvas.nativeCanvas
          native.save()
          perspective.save();perspective.rotateX(-py*2f);perspective.rotateY(px*2f);perspective.getMatrix(perspectiveMatrix);perspective.restore()
          perspectiveMatrix.preTranslate(-size.width/2,-size.height/2);perspectiveMatrix.postTranslate(size.width/2,size.height/2);native.concat(perspectiveMatrix)
          translate(left=px*5.dp.toPx(),top=py*4.dp.toPx()+(if(running)(-1f+cos(tick/6000.0*2*PI).toFloat()) else 0f)*1.dp.toPx()) {
        val r=size.width/2;val c=Offset(r,r);val normalized=((phase.value%360)+360)%360;val illum=(1-cos(normalized*PI/180)).toFloat()/2
        val disk=Path().apply{addOval(androidx.compose.ui.geometry.Rect(0f,0f,size.width,size.height))}
        clipPath(disk){
            drawCircle(Brush.radialGradient(0f to Color(0xffe2e7f3),.43f to Color(0xff8591a9),.75f to Color(0xff37435d),1f to Color(0xff121725),center=Offset(size.width*.35f,size.height*.25f),radius=size.width*.9f),r,c)
            fun crater(x:Float,y:Float,rad:Float,color:Color){drawCircle(Brush.radialGradient(listOf(color,color.copy(alpha=color.alpha*.55f),Color.Transparent),Offset(size.width*x,size.height*y),size.width*rad),size.width*rad,Offset(size.width*x,size.height*y))}
            crater(.31f,.65f,.14f,Color(0xff35415e));crater(.56f,.42f,.17f,Color(0xff3a4869));crater(.72f,.72f,.17f,Color(0xff62708a));crater(.70f,.26f,.09f,Color(0x8028334d));crater(.46f,.61f,.07f,Color(0x7028334d));crater(.26f,.32f,.02f,Color(0x75edf1f6))
            for(i in 1..14)drawCircle(Color(0x08eaf1ff),size.width*i*.015f,Offset(size.width*.30f,size.height*.70f),style=androidx.compose.ui.graphics.drawscope.Stroke(.5.dp.toPx()))
            val shadow=(1-illum).coerceIn(0f,1f);val left=if(normalized<180)0f else size.width*(1-shadow)
            if(shadow>.001f){drawOval(brush=Brush.horizontalGradient(listOf(Color(0xff111627),Color(0xff080b18)),startX=left,endX=left+size.width*shadow),topLeft=Offset(left,0f),size=Size(size.width*shadow,size.height))}
        }
          }
          native.restore()
        }
    }
}
