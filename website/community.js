(() => {
const nav=document.querySelector('nav');
if(nav){
 const menu=document.createElement('button');menu.type='button';menu.className='mobile-menu';menu.textContent='Menu';menu.setAttribute('aria-expanded','false');
 nav.insertBefore(menu,nav.children[1]);menu.addEventListener('click',()=>{const open=nav.classList.toggle('menu-open');menu.setAttribute('aria-expanded',String(open));});
 nav.querySelectorAll('a').forEach(a=>a.addEventListener('click',()=>{nav.classList.remove('menu-open');menu.setAttribute('aria-expanded','false');}));
}
const rec=document.getElementById('platform-recommendation');
if(rec){const ua=navigator.userAgent;const platform=/Windows/i.test(ua)?'Windows':/Mac/i.test(ua)&&!/iPhone|iPad/i.test(ua)?'macOS':/Linux/i.test(ua)&&!/Android/i.test(ua)?'Linux':null;
 rec.textContent=platform?'Detected '+platform+'. Choose the matching installer below; architecture must be selected manually.':'Choose your operating system below.';}
const search=document.getElementById('faq-search');
if(search){const items=[...document.querySelectorAll('#faq details')];const count=document.getElementById('faq-count');search.addEventListener('input',()=>{const q=search.value.trim().toLowerCase();let n=0;items.forEach(d=>{const show=d.textContent.toLowerCase().includes(q);d.hidden=!show;if(show)n++;});if(count)count.textContent=q?n+' matching questions':'';});}
const lang=document.getElementById('site-language');
if(lang){const words={en:{features:'Features',docs:'Docs',showcase:'Showcase',gallery:'Gallery',faq:'FAQ',download:'Download'},es:{features:'Funciones',docs:'Guías',showcase:'Vista previa',gallery:'Galería',faq:'Preguntas',download:'Descargar'},pt:{features:'Recursos',docs:'Guias',showcase:'Prévia',gallery:'Galeria',faq:'Perguntas',download:'Baixar'}};
 function apply(){const v=words[lang.value]||words.en;document.querySelectorAll('[data-i18n]').forEach(e=>{if(v[e.dataset.i18n])e.textContent=v[e.dataset.i18n];});try{localStorage.setItem('overdrive-language',lang.value);const p=JSON.parse(localStorage.getItem('overdrive-web-prefs')||'{}');p.language=lang.value;localStorage.setItem('overdrive-web-prefs',JSON.stringify(p))}catch{}}
 try{const saved=localStorage.getItem('overdrive-language');lang.value=Object.prototype.hasOwnProperty.call(words,saved)?saved:'en'}catch{lang.value='en'}lang.addEventListener('change',apply);apply();}
})();
// Quick navigation back to the top of long pages.
(() => {
 const b=document.createElement('button');b.type='button';b.className='back-top';b.textContent='↑ Top';b.setAttribute('aria-label','Back to top');b.hidden=true;document.body.append(b);
 const update=()=>{b.hidden=window.scrollY<600};window.addEventListener('scroll',update,{passive:true});update();
 b.addEventListener('click',()=>window.scrollTo({top:0,behavior:matchMedia('(prefers-reduced-motion: reduce)').matches?'instant':'smooth'}));
})();

(() => {
 const footer=document.querySelector('footer');if(!footer)return;
 const button=document.createElement('button');button.type='button';button.textContent='Copy page link';button.style.marginLeft='12px';footer.append(button);
 button.addEventListener('click',async()=>{try{await navigator.clipboard.writeText(location.href);button.textContent='Link copied';}catch{button.textContent='Could not copy link';}setTimeout(()=>button.textContent='Copy page link',2500);});
})();
