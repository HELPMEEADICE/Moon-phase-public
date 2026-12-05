import * as A from 'astronomy-engine';
export type Place={name:string;lat:number;lon:number};
export type Hour={time:Date;cloud:number;high:number;mid:number;low:number;temp:number;dew:number;humidity:number;wind:number;visibility:number;code:number;aqi:number;pm:number};
export type Data={ec:Hour[];icon:Hour[];demo:boolean;airDemo:boolean};
export const defaultPlace={name:'上海',lat:31.2304,lon:121.4737};
const fields='cloud_cover,cloud_cover_high,cloud_cover_mid,cloud_cover_low,temperature_2m,dew_point_2m,relative_humidity_2m,wind_speed_10m,visibility,weather_code';
const val=(x:unknown,f:number)=>typeof x==='number'&&Number.isFinite(x)?x:f;
function demoHours(offset=0):Hour[]{const start=new Date();start.setHours(0,0,0,0);return Array.from({length:384},(_,i)=>{const t=new Date(start.getTime()+i*3600000), wave=Math.sin(i*.19+offset);return {time:t,cloud:Math.max(8,Math.min(95,54+wave*26+Math.sin(i*.05)*12)),high:44+wave*18,mid:36+wave*20,low:30+wave*16,temp:17+Math.sin((i-8)*Math.PI/12)*4,dew:12+Math.sin(i*.1),humidity:72+wave*14,wind:5+Math.abs(wave)*7,visibility:17000,code:3,aqi:63,pm:28}})}
export async function loadData(p:Place):Promise<Data>{
 const qs=`latitude=${p.lat}&longitude=${p.lon}&hourly=${fields}&timezone=auto&forecast_days=15`;
 const fetchJson=async(url:string)=>{const res=await fetch(url,{signal:AbortSignal.timeout(12000)});if(!res.ok)throw Error(String(res.status));return res.json()};
 const [ec,icon,air]=await Promise.allSettled([fetchJson(`https://api.open-meteo.com/v1/forecast?${qs}&models=ecmwf_ifs025`),fetchJson(`https://api.open-meteo.com/v1/forecast?${qs}&models=icon_global`),fetchJson(`https://air-quality-api.open-meteo.com/v1/air-quality?latitude=${p.lat}&longitude=${p.lon}&hourly=us_aqi,pm2_5&timezone=auto&forecast_days=7`)]);
 const ah=air.status==='fulfilled'?air.value.hourly:null;
 const parse=(r:PromiseSettledResult<any>,offset:number)=>{if(r.status!=='fulfilled'||!r.value.hourly?.time)return demoHours(offset);const h=r.value.hourly;return h.time.map((s:string,i:number)=>{const ai=ah?.time?.indexOf(s)??-1;return {time:new Date(s),cloud:val(h.cloud_cover?.[i],50),high:val(h.cloud_cover_high?.[i],50),mid:val(h.cloud_cover_mid?.[i],50),low:val(h.cloud_cover_low?.[i],50),temp:val(h.temperature_2m?.[i],15),dew:val(h.dew_point_2m?.[i],10),humidity:val(h.relative_humidity_2m?.[i],70),wind:val(h.wind_speed_10m?.[i],5),visibility:val(h.visibility?.[i],20000),code:val(h.weather_code?.[i],3),aqi:val(ah?.us_aqi?.[ai],63),pm:val(ah?.pm2_5?.[ai],28)}})};
 return {ec:parse(ec,0),icon:parse(icon,1),demo:ec.status==='rejected'||icon.status==='rejected',airDemo:air.status==='rejected'||!ah?.us_aqi?.some((v:unknown)=>typeof v==='number')};
}
export const observer=(p:Place)=>new A.Observer(p.lat,p.lon,0);
export function moon(date:Date,p:Place){const phase=A.MoonPhase(date),illum=A.Illumination(A.Body.Moon,date).phase_fraction;const eq=A.Equator(A.Body.Moon,date,observer(p),true,true);const alt=A.Horizon(date,observer(p),eq.ra,eq.dec,'normal').altitude;const name=phase<22.5||phase>=337.5?'新月':phase<67.5?'娥眉月':phase<112.5?'上弦月':phase<157.5?'盈凸月':phase<202.5?'满月':phase<247.5?'亏凸月':phase<292.5?'下弦月':'残月';return {phase,illum,alt,name}}
export function sunTimes(d:Date,p:Place){const start=new Date(d);start.setHours(0,0,0,0);const ob=observer(p);const find=(direction:number,alt:number)=>A.SearchAltitude(A.Body.Sun,ob,direction,start,1,alt)?.date;return [find(1,-18),find(1,-6),A.SearchRiseSet(A.Body.Sun,ob,1,start,1)?.date,A.SearchRiseSet(A.Body.Sun,ob,-1,start,1)?.date,find(-1,-6),find(-1,-18)]}
export const fmt=(d?:Date|null)=>d?`${String(d.getHours()).padStart(2,'0')}:${String(d.getMinutes()).padStart(2,'0')}`:'--:--';
export function score(h:Hour,p:Place,bortle:number){const m=moon(h.time,p);return Math.round(Math.max(0,Math.min(100,100-h.cloud*.53-(m.alt>0?m.illum*16*Math.min(1,m.alt/30):0)-(bortle-1)*2.2-Math.max(0,h.humidity-50)*.12-Math.min(h.aqi,150)*.045-Math.max(0,h.wind-15)*.3)))}
export const grade=(n:number)=>n>=80?'极佳':n>=65?'良好':n>=55?'一般':n>=40?'较差':'糟糕';
export const color=(n:number)=>n>=80?'#61dca8':n>=65?'#a7d579':n>=55?'#ead172':n>=40?'#ec895a':'#ee5b69';
export const weather=(code:number)=>code===0?'晴朗':code<=3?'多云':code<=49?'雾':code<=67?'小雨':code<=77?'降雪':code<=82?'阵雨':'雷雨';
export const dayLabel=(d:Date)=>`${d.getMonth()+1}月${d.getDate()}日周${'日一二三四五六'[d.getDay()]}`;
export const lunar=(d:Date)=>{const parts=new Intl.DateTimeFormat('zh-CN-u-ca-chinese',{month:'long',day:'numeric'}).formatToParts(d);const day=Number(parts.find(p=>p.type==='day')?.value);const names=['初一','初二','初三','初四','初五','初六','初七','初八','初九','初十','十一','十二','十三','十四','十五','十六','十七','十八','十九','二十','廿一','廿二','廿三','廿四','廿五','廿六','廿七','廿八','廿九','三十'];return (parts.find(p=>p.type==='month')?.value||'')+(names[day-1]||'')};
export function nightHours(arr:Hour[],day:number){const start=new Date();start.setHours(18,0,0,0);start.setDate(start.getDate()+day);const end=new Date(start.getTime()+13*3600000);return arr.filter(h=>h.time>=start&&h.time<end)}
