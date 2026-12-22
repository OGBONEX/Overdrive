/* Accessible navigation and FAQ search/sorting. */
(()=> {
 const menus=[...document.querySelectorAll('.upgraded-nav details')];
 const current=location.pathname.replace(/\\/$/,'')||'/';
 document.querySelectorAll('.upgraded-nav a[href]').forEach(a=>{try{const u=new URL(a.href,location.href);const path=u.pathname.replace(/\\/$/,'')||'/';if(path===current&&u.origin===location.origin){a.setAttribute('aria-current','page');}}catch{}});
 document.addEventListener('click',e=>{menus.forEach(m=>{if(!m.contains(e.target))m.open=false;});});
 document.addEventListener('keydown',e=>{if(e.key==='Escape')menus.forEach(m=>m.open=false);});
 const section=document.querySelector('#faq'); if(!section)return;
 const search=section.querySelector('#faq-search'),sort=section.querySelector('#faq-sort'),count=section.querySelector('#faq-count');
 const entries=[...section.querySelectorAll('details')],order=new Map(entries.map((el,i)=>[el,i]));
 function render(){
  const query=(search?.value||'').trim().toLocaleLowerCase();let visible=0;
  const filtered=entries.filter(el=>{const match=el.textContent.toLocaleLowerCase().includes(query);el.hidden=!match;if(match)visible++;return match;});
  const mode=sort?.value||'default';
  filtered.sort((a,b)=>mode==='default'?order.get(a)-order.get(b):a.querySelector('summary').textContent.localeCompare(b.querySelector('summary').textContent,undefined,{sensitivity:'base'})*(mode==='za'?-1:1));
  filtered.forEach(el=>section.appendChild(el));
  count.textContent=query?(visible?visible+' matching question'+(visible===1?'':'s'):'No matching questions. Try another search.'):'';
 }
 search?.addEventListener('input',render);sort?.addEventListener('change',render);render();
 const gallery=document.querySelector('#gallery-dialog'),open=document.querySelector('.gallery-open'),close=document.querySelector('#gallery-close');
 if(gallery&&open&&close){open.addEventListener('click',()=>gallery.showModal());close.addEventListener('click',()=>gallery.close());gallery.addEventListener('click',e=>{if(e.target===gallery)gallery.close();});}
})();