(() => {
 const reduced=matchMedia('(prefers-reduced-motion: reduce)');
 if(!reduced.matches && 'IntersectionObserver' in window){
  const observer=new IntersectionObserver(entries=>entries.forEach(e=>{if(e.isIntersecting){e.target.classList.add('is-visible');observer.unobserve(e.target);}}),{threshold:0.08});
  document.querySelectorAll('main .extra-section, main .features .card, main .grid .card').forEach(el=>{el.classList.add('od-reveal');observer.observe(el);});
  reduced.addEventListener('change',()=>{if(reduced.matches){document.querySelectorAll('.od-reveal').forEach(el=>el.classList.add('is-visible'));observer.disconnect();}});
 }
 const bar=document.createElement('div');bar.className='od-progress';bar.setAttribute('aria-hidden','true');document.body.append(bar);
 let pending=false;
 function update(){const max=document.documentElement.scrollHeight-innerHeight;bar.style.transform='scaleX('+(max>0?Math.min(1,Math.max(0,scrollY/max)):0)+')';pending=false;}
 function schedule(){if(!pending){pending=true;requestAnimationFrame(update);}}
 addEventListener('scroll',schedule,{passive:true});addEventListener('resize',schedule);update();
 document.querySelectorAll('[data-screen]').forEach(b=>b.addEventListener('click',()=>{
  const demo=document.querySelector('.demo-window');if(!demo||reduced.matches)return;
  demo.classList.remove('od-demo-change');void demo.offsetWidth;demo.classList.add('od-demo-change');
 }));
})();