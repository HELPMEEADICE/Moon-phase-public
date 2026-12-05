package com.starrynight.app

import android.animation.ValueAnimator
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.*
import kotlinx.coroutines.delay
import java.time.LocalDateTime
import kotlin.math.roundToInt

internal fun Modifier.pressable(onClick:()->Unit):Modifier = composed {
    val interaction=remember{MutableInteractionSource()}
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if(pressed).97f else 1f,tween(200,easing=CubicBezierEasing(.2f,.8f,.2f,1f)),label="press")
    val haptic=LocalHapticFeedback.current
    graphicsLayer{scaleX=scale;scaleY=scale;alpha=if(pressed).9f else 1f}.clickable(interactionSource=interaction,indication=null){haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove);onClick()}
}
@Composable internal fun Modifier.cardEntrance(delayMs:Int):Modifier {
    val progress=remember{Animatable(if(ValueAnimator.areAnimatorsEnabled())0f else 1f)}
    LaunchedEffect(Unit){if(ValueAnimator.areAnimatorsEnabled()){delay(delayMs.toLong());progress.animateTo(1f,tween(650,easing=CubicBezierEasing(.16f,1f,.3f,1f)))}}
    return graphicsLayer{alpha=progress.value;translationY=(1-progress.value)*12.dp.toPx()}
}
@Composable internal fun Modifier.columnEntrance(index:Int):Modifier {
    val progress=remember{Animatable(if(ValueAnimator.areAnimatorsEnabled())0f else 1f)}
    LaunchedEffect(Unit){if(ValueAnimator.areAnimatorsEnabled()){delay(index.coerceAtMost(12)*35L);progress.animateTo(1f,tween(420,easing=CubicBezierEasing(.2f,.8f,.2f,1f)))}}
    return graphicsLayer{alpha=progress.value;translationY=(1-progress.value)*6.dp.toPx()}
}
@Composable internal fun Modifier.stripEntrance(index:Int):Modifier {
    val progress=remember{Animatable(if(ValueAnimator.areAnimatorsEnabled())0f else 1f)}
    LaunchedEffect(Unit){if(ValueAnimator.areAnimatorsEnabled()){delay(index*35L);progress.animateTo(1f,tween(600,easing=CubicBezierEasing(.16f,1f,.3f,1f)))}}
    return graphicsLayer{alpha=.15f+.5f*progress.value;scaleX=.2f+.8f*progress.value;transformOrigin=androidx.compose.ui.graphics.TransformOrigin(0f,.5f)}
}
@Composable internal fun RollingValue(value:Double,decimals:Int=0,size:Int,color:Color,modifier:Modifier=Modifier,bold:Boolean=false,light:Boolean=false){
    val n by animateFloatAsState(value.toFloat(),tween(700,easing=CubicBezierEasing(.22f,1f,.36f,1f)),label="rolling-number")
    val valueText=if(decimals==0)n.roundToInt().toString() else "% .${decimals}f".format(n).trim()
    if(light)Text(valueText,modifier=modifier,color=color,fontSize=size.sp,fontWeight=FontWeight.Light,fontFamily=appFont,letterSpacing=(-3).sp,lineHeight=(size*1.1f).sp) else Txt(valueText,size,color,modifier,bold)
}
private val tabNames=listOf("小时预报","晴天钟","15日预报","观星气候")
@Composable internal fun ForecastTabs(selected:Int,onSelect:(Int)->Unit,onInfo:()->Unit){
    val density=LocalDensity.current
    val positions=remember{mutableStateMapOf<Int,Pair<Dp,Dp>>()}
    val target=positions[selected]?: (0.dp to 0.dp)
    val x by animateDpAsState(target.first,spring(dampingRatio=.85f,stiffness=420f),label="tab-position")
    val w by animateDpAsState(target.second,spring(dampingRatio=.85f,stiffness=420f),label="tab-width")
    Row(Modifier.fillMaxWidth().padding(start=12.dp,end=12.dp,top=10.dp,bottom=10.dp),verticalAlignment=Alignment.CenterVertically){
        Box(Modifier.weight(1f).horizontalScroll(rememberScrollState())){
            Box(Modifier.offset(x=x).width(w).height(35.dp).background(Color(0xff393b60),RoundedCornerShape(10.dp)))
            Row {tabNames.forEachIndexed{i,label->
                Txt(label+(if(i==3)" ↗" else ""),12,if(i==selected)Color(0xfff4f3ff) else Color(0xff9294aa),
                    Modifier.onGloballyPositioned{coordinates->with(density){positions[i]=coordinates.positionInParent().x.toDp() to coordinates.size.width.toDp()}}
                        .pressable{onSelect(i)}.padding(horizontal=10.dp,vertical=9.dp),bold=i==selected)
            }}
        }
        Box(Modifier.padding(start=8.dp).size(35.dp).border(1.dp,Color(0x1cffffff),RoundedCornerShape(10.dp)).pressable(onInfo),contentAlignment=Alignment.Center){Txt("ⓘ",19,Color(0xffa4a7c0))}
    }
    HorizontalDivider(color=Color(0x12ffffff))
}
@Composable internal fun ForecastMatrix(s:Ui,vm:SkyViewModel){
    BoxWithConstraints(Modifier.fillMaxWidth().padding(6.dp).height(112.dp)){
        val cell=(maxWidth-60.dp)/3
        val x by animateDpAsState(60.dp+cell*s.night,spring(dampingRatio=.88f,stiffness=370f),label="matrix-x")
        val y by animateDpAsState(25.dp+43.dp*s.model,spring(dampingRatio=.88f,stiffness=370f),label="matrix-y")
        Box(Modifier.offset(y=25.dp+43.dp*s.model).fillMaxWidth().height(41.dp).background(Color(0xff303153),RoundedCornerShape(10.dp)))
        Box(Modifier.offset(x=x,y=y).width(cell).height(41.dp).background(Color(0xff494274),RoundedCornerShape(10.dp)).border(2.dp,Color(0xffa394ff),RoundedCornerShape(10.dp)))
        Column {
            Row(Modifier.fillMaxWidth().height(25.dp),verticalAlignment=Alignment.CenterVertically){
                Spacer(Modifier.width(60.dp));listOf("今日夜晚","明日夜晚","2日夜晚").forEachIndexed{i,label->
                    Row(Modifier.weight(1f).fillMaxHeight().pressable{vm.update{it.copy(night=i,selected=null)}},horizontalArrangement=Arrangement.Center,verticalAlignment=Alignment.CenterVertically){
                        val m=remember(i,s.place){moon(LocalDateTime.now().plusDays(i.toLong()),s.place)}
                        MiniMoon(m);Txt(" $label",10,if(i==s.night)Color.White else Color(0xff9294ab),bold=i==s.night)
                    }
                }
            }
            (0..1).forEach{model->
                val hours=if(model==0)s.forecast.ec else s.forecast.icon
                Row(Modifier.fillMaxWidth().height(43.dp),verticalAlignment=Alignment.CenterVertically){
                    Row(Modifier.width(60.dp).fillMaxHeight().pressable{vm.update{it.copy(model=model,selected=null)}}.padding(start=6.dp),verticalAlignment=Alignment.CenterVertically){
                        Txt(if(model==s.model)"⦿" else "◯",15,if(model==s.model)Color(0xffa095ff) else Color(0xff777c94));Spacer(Modifier.width(4.dp));Column{Txt(if(model==0)"EC" else "ICON",12,if(model==s.model)Color.White else Color(0xff9b9db3),bold=true);Txt(if(model==0)"主模型" else "参考",8,Color(0xff9b9db3))}
                    }
                    (0..2).forEach{i->val v=avg(nightHours(hours,i),s.place,s.bortle);Column(Modifier.weight(1f).fillMaxHeight().pressable{vm.update{it.copy(model=model,night=i,selected=null)}},horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.Center){
                        Row(verticalAlignment=Alignment.Bottom){if(v==0)Txt("--",19,scoreColor(v),bold=true) else RollingValue(v.toDouble(),size=19,color=scoreColor(v),bold=true);Txt(if(v==0)" 暂无" else " ${grade(v)}",9,scoreColor(v),Modifier.padding(bottom=2.dp))}
                        Box(Modifier.padding(top=3.dp).width(48.dp).height(3.dp).background(Color(0x1bffffff),RoundedCornerShape(4.dp))){val fill by animateFloatAsState(v/100f,spring(dampingRatio=.95f,stiffness=100f),label="score-bar");Box(Modifier.fillMaxHeight().fillMaxWidth(fill.coerceIn(0f,1f)).background(scoreColor(v),RoundedCornerShape(4.dp)))}
                    }}
                }
            }
        }
    }
}
@Composable private fun MiniMoon(m:Moon){Canvas(Modifier.size(10.dp)){val r=size.width/2;drawCircle(Color(0xffb7c4db));val w=(1-m.illumination).toFloat()*size.width;if(w>0)drawOval(Color(0xff111627),topLeft=Offset(if(m.phase<180)0f else size.width-w,0f),size=androidx.compose.ui.geometry.Size(w,size.height))}}
