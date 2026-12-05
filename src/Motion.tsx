import React, { useEffect, useRef } from 'react';
import { animate, useReducedMotion } from 'framer-motion';

type AtmosphereProps = { cloud: number; score: number; paused: boolean };
type Star = { x:number; y:number; radius:number; opacity:number; speed:number; phase:number; warm:boolean };

// A stable constellation avoids visibly reshuffling whenever data or the viewport changes.
function createStars(): Star[] {
  let seed = 37921;
  const random = () => { seed = (seed * 16807) % 2147483647; return (seed - 1) / 2147483646; };
  return Array.from({length: 52}, () => ({x:random(), y:random(), radius:.35+random()*.8, opacity:.3+random()*.7, speed:.00055+random()*.0012, phase:random()*Math.PI*2, warm:random()>.72}));
}
const stars = createStars();

export function HeroAtmosphere({ cloud, score, paused }: AtmosphereProps) {
  const canvas = useRef<HTMLCanvasElement>(null);
  const state = useRef({cloud, score});
  state.current = {cloud, score};
  const reduce = useReducedMotion();
  useEffect(() => {
    const element = canvas.current;
    const hero = element?.parentElement;
    if (!element || !hero) return;
    const ctx = element.getContext('2d');
    if (!ctx) return;
    let width=1, height=1, frame=0, nextMeteor=0, meteorStart=-1;
    let bounds = hero.getBoundingClientRect();
    let isVisible = true;
    const resize = () => {
      bounds = hero.getBoundingClientRect();
      width = Math.max(1, bounds.width); height = Math.max(1, bounds.height);
      const ratio = Math.min(window.devicePixelRatio || 1, 2);
      element.width = Math.round(width * ratio); element.height = Math.round(height * ratio);
      ctx.setTransform(ratio,0,0,ratio,0,0);
      if (reduce) draw(0);
    };
    const draw = (time:number) => {
      ctx.clearRect(0,0,width,height);
      const clarity = Math.max(.15, Math.min(1, (1-state.current.cloud/125)*.72 + state.current.score/300));
      for (const star of stars) {
        const pulse = reduce ? .75 : .65 + .35 * Math.sin(time * star.speed + star.phase);
        ctx.globalAlpha = star.opacity * pulse * clarity * .66;
        ctx.fillStyle = star.warm ? '#f6dbb6' : '#d7e5ff';
        ctx.beginPath(); ctx.arc(star.x*width, star.y*height, star.radius, 0, Math.PI*2); ctx.fill();
      }
      ctx.globalAlpha = 1;
      if (!reduce && time >= nextMeteor && meteorStart < 0) meteorStart=time;
      if (meteorStart >= 0) {
        const progress=(time-meteorStart)/1050;
        if (progress >= 1) { meteorStart=-1; nextMeteor=time+6000+Math.random()*6000; }
        else {
          const x=width*(.87-progress*.52), y=height*(.08+progress*.43);
          const alpha=Math.sin(progress*Math.PI)*clarity*.42;
          const tail=ctx.createLinearGradient(x,y,x+width*.13,y-height*.11);
          tail.addColorStop(0,`rgba(224,239,255,${alpha})`); tail.addColorStop(1,'rgba(159,191,255,0)');
          ctx.strokeStyle=tail; ctx.lineWidth=.8; ctx.beginPath(); ctx.moveTo(x,y); ctx.lineTo(x+width*.13,y-height*.11); ctx.stroke();
        }
      }
    };
    const tick=(time:number)=>{draw(time);frame=requestAnimationFrame(tick)};
    const start=()=>{cancelAnimationFrame(frame);frame=0;if(document.hidden || paused || !isVisible)return;if(reduce){draw(0);return}nextMeteor=performance.now()+6000+Math.random()*6000;frame=requestAnimationFrame(tick)};
    const visibility=()=>start();
    const move=(event:PointerEvent)=>{
      if (reduce || paused) return;
      // Cached bounds are refreshed by ResizeObserver, not measured in the pointer loop.
      const x=Math.max(-1,Math.min(1,((event.clientX-bounds.left)/bounds.width-.5)*2));
      const y=Math.max(-1,Math.min(1,((event.clientY-bounds.top)/bounds.height-.5)*2));
      hero.style.setProperty('--parallax-x',`${x.toFixed(3)}`);hero.style.setProperty('--parallax-y',`${y.toFixed(3)}`);
    };
    const reset=()=>{hero.style.setProperty('--parallax-x','0');hero.style.setProperty('--parallax-y','0')};
    const ro = new ResizeObserver(resize); ro.observe(hero);
    const io = new IntersectionObserver(entries=>{isVisible=entries[0]?.isIntersecting ?? true;start()});io.observe(hero);
    document.addEventListener('visibilitychange',visibility);
    hero.addEventListener('pointermove',move,{passive:true});hero.addEventListener('pointerleave',reset);hero.addEventListener('pointerup',reset);
    resize();start();
    return()=>{cancelAnimationFrame(frame);ro.disconnect();io.disconnect();document.removeEventListener('visibilitychange',visibility);hero.removeEventListener('pointermove',move);hero.removeEventListener('pointerleave',reset);hero.removeEventListener('pointerup',reset);reset()};
  }, [paused, reduce]);
  // A single redraw for static reduced-motion mode when the weather changes.
  useEffect(()=>{if(!reduce || paused)return;const c=canvas.current;if(!c)return;const ctx=c.getContext('2d');if(!ctx)return;const ratio=Math.min(window.devicePixelRatio||1,2),w=c.width/ratio,h=c.height/ratio;ctx.clearRect(0,0,w,h);const clarity=Math.max(.15,Math.min(1,(1-cloud/125)*.72+score/300));stars.forEach(s=>{ctx.globalAlpha=s.opacity*.75*clarity*.66;ctx.fillStyle=s.warm?'#f6dbb6':'#d7e5ff';ctx.beginPath();ctx.arc(s.x*w,s.y*h,s.radius,0,Math.PI*2);ctx.fill()});ctx.globalAlpha=1},[cloud,score,paused,reduce]);
  return <><canvas ref={canvas} className="hero-stars" aria-hidden="true"/><div className="hero-mist" aria-hidden="true" style={{opacity:Math.max(0,(cloud-35)/65)*.32}}/></>;
}

export function RollingNumber({ value, decimals=0, className }: {value:number; decimals?:number; className?:string}) {
  const ref=useRef<HTMLSpanElement>(null);
  const last=useRef(0);
  const reduce=useReducedMotion();
  useEffect(()=>{
    const target=Number.isFinite(value)?value:0;
    if(reduce){if(ref.current)ref.current.textContent=target.toFixed(decimals);last.current=target;return}
    const controls=animate(last.current,target,{duration:.7,ease:[.22,1,.36,1],onUpdate:latest=>{last.current=latest;if(ref.current)ref.current.textContent=latest.toFixed(decimals)}});
    return ()=>controls.stop();
  },[value,decimals,reduce]);
  return <span ref={ref} className={['rolling-number',className].filter(Boolean).join(' ')} aria-label={value.toFixed(decimals)}>{(reduce?value:0).toFixed(decimals)}</span>;
}
