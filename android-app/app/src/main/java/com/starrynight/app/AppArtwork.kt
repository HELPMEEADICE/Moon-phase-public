package com.starrynight.app

import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.clip
import kotlinx.coroutines.launch
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.*
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import android.animation.ValueAnimator
import java.time.LocalTime
import kotlin.math.PI
import kotlin.math.sin

@Composable internal fun AppIcon(name:String,modifier:Modifier=Modifier,tint:Color=Color(0xffe9e9f5)){
    Canvas(modifier){
        val scale=size.minDimension/24f
        fun line(x1:Float,y1:Float,x2:Float,y2:Float){drawLine(tint,Offset(x1*scale,y1*scale),Offset(x2*scale,y2*scale),1.6f*scale,cap=StrokeCap.Round)}
        fun path(vararg v:Float){val p=Path();p.moveTo(v[0]*scale,v[1]*scale);var i=2;while(i<v.size){p.lineTo(v[i]*scale,v[i+1]*scale);i+=2};drawPath(p,tint,style=Stroke(1.6f*scale,cap=StrokeCap.Round,join=StrokeJoin.Round))}
        when(name){
            "pin"->{val p=Path().apply{moveTo(12*scale,22*scale);cubicTo(9*scale,18*scale,5*scale,14*scale,5*scale,9*scale);cubicTo(5*scale,0f,19*scale,0f,19*scale,9*scale);cubicTo(19*scale,14*scale,15*scale,18*scale,12*scale,22*scale)};drawPath(p,tint,style=Stroke(1.6f*scale));drawCircle(tint,2.5f*scale,Offset(12*scale,9*scale),style=Stroke(1.6f*scale))}
            "search"->{drawCircle(tint,6*scale,Offset(10*scale,10*scale),style=Stroke(1.6f*scale));line(14.5f,14.5f,21f,21f)}
            "camera"->{path(3f,7f,7f,7f,9f,4f,15f,4f,17f,7f,21f,7f,21f,20f,3f,20f,3f,7f);drawCircle(tint,4*scale,Offset(12*scale,13*scale),style=Stroke(1.6f*scale));drawCircle(Color(0xfffa6053),2.3f*scale,Offset(21*scale,4*scale))}
            "sparkle"->{path(12f,2f,14f,8f,20f,10f,14f,12f,12f,18f,10f,12f,4f,10f,10f,8f,12f,2f);line(19f,16f,19f,22f);line(16f,19f,22f,19f);line(4f,16f,4f,20f);line(2f,18f,6f,18f)}
            "layers"->{path(12f,3f,2f,8f,12f,13f,22f,8f,12f,3f);path(3f,12f,12f,17f,21f,12f);path(3f,16f,12f,21f,21f,16f)}
            "wind"->{path(2f,8f,16f,8f,18f,6f,17f,4f,15f,4f);path(2f,12f,20f,12f,22f,14f,21f,16f,19f,16f);path(2f,16f,11f,16f,13f,18f,12f,20f,10f,20f)}
            "chevron"->path(9f,5f,16f,12f,9f,19f)
            "arrow"->{line(5f,19f,19f,5f);path(9f,5f,19f,5f,19f,15f)}
            "sun"->{drawCircle(tint,4*scale,Offset(12*scale,12*scale),style=Stroke(1.6f*scale));for(i in 0..7){val a=i*PI/4;line((12+6.5*kotlin.math.cos(a)).toFloat(),(12+6.5*kotlin.math.sin(a)).toFloat(),(12+9*kotlin.math.cos(a)).toFloat(),(12+9*kotlin.math.sin(a)).toFloat())}}
            "moon"->{val p=Path().apply{moveTo(19*scale,15*scale);cubicTo(17*scale,20*scale,10*scale,22*scale,6*scale,18*scale);cubicTo(1*scale,13*scale,4*scale,5*scale,10*scale,4*scale);cubicTo(8*scale,10*scale,13*scale,16*scale,19*scale,15*scale)};drawPath(p,tint,style=Stroke(1.6f*scale,cap=StrokeCap.Round,join=StrokeJoin.Round))}
            "rain"->{val p=Path().apply{moveTo(6*scale,15*scale);cubicTo(1*scale,15*scale,1*scale,9*scale,6*scale,9*scale);cubicTo(7*scale,3*scale,17*scale,3*scale,18*scale,9*scale);cubicTo(23*scale,9*scale,23*scale,15*scale,18*scale,15*scale)};drawPath(p,tint,style=Stroke(1.6f*scale));line(8f,18f,7f,21f);line(13f,18f,12f,21f);line(18f,18f,17f,21f)}
            "cloud"->{val p=Path().apply{moveTo(6*scale,19*scale);cubicTo(1*scale,19*scale,1*scale,12*scale,6*scale,12*scale);cubicTo(7*scale,5*scale,17*scale,5*scale,18*scale,12*scale);cubicTo(23*scale,12*scale,23*scale,19*scale,18*scale,19*scale);close()};drawPath(p,tint,style=Stroke(1.6f*scale))}
        }
    }
}
@Composable internal fun PollutionBadge(bortle:Int,onClick:()->Unit){
    Row(Modifier.height(50.dp).background(Brush.linearGradient(listOf(Color(0xff52214f),Color(0xff4d2049))),RoundedCornerShape(14.dp)).pressable(onClick).padding(horizontal=9.dp,vertical=6.dp),verticalAlignment=Alignment.CenterVertically){
        Box(Modifier.size(35.dp).background(Brush.verticalGradient(listOf(Color(0xff131b2c),Color(0xff393d45))),RoundedCornerShape(9.dp)),contentAlignment=Alignment.Center){Txt("✧\n⋆ · ✦",9,Color(0xffc8d4f3),align=androidx.compose.ui.text.style.TextAlign.Center)}
        Spacer(Modifier.width(9.dp));Column{Txt("光污染",10,Color(0xffd3b5d2));Row(verticalAlignment=Alignment.CenterVertically){Txt("$bortle.0",17,Color.White);Spacer(Modifier.width(4.dp));Txt(if(bortle<=3)"优" else if(bortle<=6)"中等" else "严重",9,Color.White,Modifier.background(Color(0xff916382),RoundedCornerShape(10.dp)).padding(horizontal=6.dp,vertical=1.dp),bold=true)}}
        Spacer(Modifier.width(8.dp));Box(Modifier.width(1.dp).height(32.dp).background(Color(0x35ffffff)));Spacer(Modifier.width(8.dp));Column{Txt("国标",10,Color(0xffd3b5d2));Txt("${bortle}级",12,Color.White,bold=true)}
    }
}
@Composable internal fun HeroShortcuts(onPanel:(String)->Unit){
    Row(Modifier.fillMaxWidth().height(47.dp).background(Color(0x05ffffff)).border(BorderStroke(.5.dp,Color(0x0cffffff))),verticalAlignment=Alignment.CenterVertically){
        listOf(Triple("pin","观星指数地图","map"),Triple("camera","星空识别","sky"),Triple("sparkle","AI最佳观星时机","ai")).forEachIndexed{i,item->
            val tint=if(i==2)Color(0xfff2d77a) else Color(0xfff1f1fa)
            Row(Modifier.weight(1f).fillMaxHeight().pressable{onPanel(item.third)},horizontalArrangement=Arrangement.Center,verticalAlignment=Alignment.CenterVertically){AppIcon(item.first,Modifier.size(19.dp),tint);Spacer(Modifier.width(5.dp));Txt(item.second,11,tint)}
            if(i<2)Spacer(Modifier.width(.5.dp).fillMaxHeight().background(Color(0x0effffff)))
        }
    }
}
@Composable internal fun SunTrack(times:List<java.time.LocalDateTime?>,page:Int,active:Boolean,onPage:(Int)->Unit){
    var drag by remember{mutableFloatStateOf(0f)}
    val lifecycle by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val running=active&&ValueAnimator.areAnimatorsEnabled()&&lifecycle.isAtLeast(Lifecycle.State.RESUMED)
    var tick by remember{mutableLongStateOf(0)}
    LaunchedEffect(running){if(running)while(true)withFrameNanos{tick=it/1_000_000}}
    Column(Modifier.fillMaxWidth().pointerInput(page){detectHorizontalDragGestures(onHorizontalDrag={_,dx->drag+=dx},onDragEnd={if(kotlin.math.abs(drag)>35)onPage((page+if(drag<0)1 else 2)%3);drag=0f})}){
        Canvas(Modifier.fillMaxWidth().height(13.dp)){
            val pulse=if(running)(.18+.08*sin(tick/3800.0*2*PI)).toFloat() else .18f
            val y=size.height/2;drawLine(Color(0xff50556e),Offset(0f,y),Offset(size.width,y),3.dp.toPx(),cap=StrokeCap.Round)
            val colors=listOf(Color(0xff7974a8),Color(0xff5683a3),Color(0xffa6895a),Color(0xffa6895a),Color(0xff5683a3),Color(0xff7974a8))
            colors.forEachIndexed{i,color->val p=Offset(size.width*(i+.5f)/6,y);val a=if(running)(.18+.08*sin((tick-i*800)/3800.0*2*PI)).toFloat() else pulse;drawCircle(color.copy(alpha=a),7.dp.toPx(),p);drawCircle(color,3.dp.toPx(),p)}
            val now=LocalTime.now();val x=size.width*(now.hour*60+now.minute)/1440f;drawLine(Color.White,Offset(x,y-5.dp.toPx()),Offset(x,y+5.dp.toPx()),2.dp.toPx(),cap=StrokeCap.Round)
        }
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){listOf("天文晨","蓝调始","日出","日落","蓝调尽","天文暮").forEachIndexed{i,n->Column(Modifier.weight(1f),horizontalAlignment=Alignment.CenterHorizontally){Txt(n,10,when(i){1,4->Color(0xff5683a3);2,3->Color(0xffa6895a);else->Color(0xff7974a8)});Txt(fmt(times[i]),12,Color(0xff7f819a),bold=true)}}}
    }
}

@Composable internal fun SunMapButton(onClick:()->Unit){
    val source=remember{MutableInteractionSource()};val pressed by source.collectIsPressedAsState();val haptic=LocalHapticFeedback.current
    val sweep=remember{Animatable(-.5f)};val scope=rememberCoroutineScope()
    val scale by animateFloatAsState(if(pressed).97f else 1f,tween(200,easing=CubicBezierEasing(.2f,.8f,.2f,1f)),label="sun-map-press")
    LaunchedEffect(pressed){if(pressed&&ValueAnimator.areAnimatorsEnabled())scope.launch{sweep.snapTo(-.5f);sweep.animateTo(1.5f,tween(700,easing=LinearOutSlowInEasing))}}
    Row(Modifier.graphicsLayer{scaleX=scale;scaleY=scale;alpha=if(pressed).9f else 1f}.clip(RoundedCornerShape(20.dp)).background(Color(0xff141526),RoundedCornerShape(20.dp)).border(1.dp,Color(0x20ffffff),RoundedCornerShape(20.dp)).drawWithContent{drawContent();val x=sweep.value*size.width;drawRect(Brush.linearGradient(listOf(Color.Transparent,Color(0x5cffd7a0),Color.Transparent),Offset(x-size.width*.13f,0f),Offset(x+size.width*.13f,size.height)))}.clickable(interactionSource=source,indication=null){haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove);onClick()}.padding(horizontal=9.dp,vertical=7.dp),verticalAlignment=Alignment.CenterVertically){Txt("🌄",16);Spacer(Modifier.width(4.dp));Txt("火烧云地图",11);AppIcon("arrow",Modifier.size(16.dp))}
}
