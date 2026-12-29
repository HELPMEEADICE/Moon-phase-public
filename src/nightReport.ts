import * as A from 'astronomy-engine';
import {type Data,type Hour,type Place,fmt,moon,observer,score} from './data';

// One date-stamped snapshot feeds both local and custom AI reports.
export function nightReport(data:Data,place:Place,model:'ec'|'icon',night:number,bortle:number,now:Date):string {
 const start=new Date(now);start.setHours(18,0,0,0);start.setDate(start.getDate()+night);
 const end=new Date(start.getTime()+13*3600000);
 const hours=(rows:Hour[])=>[...new Map(rows.filter(h=>h.time>=start&&h.time<end).map(h=>[h.time.getTime(),h])).values()].sort((a,b)=>a.time.getTime()-b.time.getTime());
 const ec=hours(data.ec),icon=hours(data.icon),selected=model==='ec'?ec:icon;
 const value=(h:Hour)=>score(h,place,bortle);
 const avg=(hs:Hour[])=>hs.length?Math.round(hs.reduce((sum,h)=>sum+value(h),0)/hs.length):null;
 const scoreLabel=(hs:Hour[])=>hs.length?`${avg(hs)}（${hs.length} 小时）`:'暂无数据';
 const iconByTime=new Map(icon.map(h=>[h.time.getTime(),h]));
 const pairedEc=ec.filter(h=>iconByTime.has(h.time.getTime()));
 const pairedIcon=pairedEc.map(h=>iconByTime.get(h.time.getTime())!);
 const gap=pairedEc.length?Math.abs(avg(pairedEc)!-avg(pairedIcon)!):null;
 const comparison=gap===null?'无重叠预报小时，无法比较两模型评分。':
  `按 ${pairedEc.length} 个重叠小时比较：${gap>15?'两模型分歧较大，出发前建议再次确认云图。':'两模型评分较为接近。'}`;
 const runs:Hour[][]=[];
 for(const h of selected.filter(h=>value(h)>=65)){
  const last=runs[runs.length-1];
  if(last&&h.time.getTime()-last[last.length-1].time.getTime()===3600000)last.push(h);
  else runs.push([h]);
 }
 const best=runs.sort((a,b)=>b.length-a.length)[0];
 const recommend=best?`${fmt(best[0].time)}–${fmt(new Date(best[best.length-1].time.getTime()+3600000))} 较适合观星`:selected.length?'无建议时段':'所选模型该夜暂无预报，无法推荐';
 const moment=best?.[0]?.time??selected[0]?.time??start;
 const m=moon(moment,place),ob=observer(place);
 const rise=A.SearchRiseSet(A.Body.Moon,ob,1,start,1.5)?.date,set=A.SearchRiseSet(A.Body.Moon,ob,-1,start,1.5)?.date;
 const h=best?.[0]??selected[0];
 const date=`${start.getMonth()+1}月${start.getDate()}日`;
 const weather=h?`${fmt(h.time)} 预报：温度 ${h.temp.toFixed(1)}℃，露点 ${h.dew.toFixed(1)}℃，温差 ${(h.temp-h.dew).toFixed(1)}℃。${h.temp-h.dew<3?'温露差较小，镜头容易结露，请准备防露带。':'温露差尚可，仍建议携带防露设备。'}`:'所选模型该夜暂无气象数据，不能判断结露风险。';
 const source=data.demo?'\n注意：部分天气为离线演示数据，不能作为实际观测决策依据。':'';
 return `${['今晚','明晚','后晚'][night]??date+'夜间'}观星决策（${place.name} · ${date} · ${model.toUpperCase()}）\n${recommend}。EC 主模型评分 ${scoreLabel(ec)}，ICON 参考模型评分 ${scoreLabel(icon)}；${comparison}${source}\n\n月光与天空\n${fmt(moment)} 月相：${m.name}，月面照明 ${(m.illum*100).toFixed(1)}%。自18:00起下次月出 ${fmt(rise)}，月落 ${fmt(set)}；建议优先选择月球位于地平线以下的时段。当前光污染按波特尔 ${bortle} 级估算。\n\n设备与目标\n${weather}${bortle>=6?'城市天空适合观测月球与明亮行星。':'可尝试星团、银河与其他深空目标。'}\n\n拍摄建议\n广角银河可从 f/2.8、ISO 1600、10–15 秒起试拍；行星建议使用长焦与短视频叠加。具体参数请按天空亮度调整。\n\n本报告为本地规则估算，天气、视宁度和目标可见性请以现场情况为准。`;
}
