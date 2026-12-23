/* Shared AstraX navigation language preferences. */
(()=> {
 const translations={
  en:{features:'Features',docs:'Docs',account:'Skin Studio',download:'Download',showcase:'Showcase',gallery:'Gallery',faq:'FAQ & help',changelog:'Changelog',support:'Support',github:'GitHub',settings:'Settings',explore:'Explore',menu:'☰ Menu',skip:'Skip to content',language:'Language'},
  es:{features:'Funciones',docs:'Documentación',account:'Estudio de skins',download:'Descargar',showcase:'Vitrina',gallery:'Galería',faq:'Preguntas frecuentes',changelog:'Novedades',support:'Ayuda',github:'GitHub',settings:'Ajustes',explore:'Explorar',menu:'☰ Menú',skip:'Saltar al contenido',language:'Idioma'},
  pt:{features:'Recursos',docs:'Documentação',account:'Estúdio de skins',download:'Baixar',showcase:'Destaques',gallery:'Galeria',faq:'Perguntas frequentes',changelog:'Novidades',support:'Suporte',github:'GitHub',settings:'Configurações',explore:'Explorar',menu:'☰ Menu',skip:'Ir para o conteúdo',language:'Idioma'}
 };
 const keyFor=a=>{const href=a.getAttribute('href')||'';if(href.startsWith('https://github.com/'))return'github';const path=href.split('?')[0].replace(/\/$/,'');return({'/features':'features','/docs':'docs','/account':'account','/download':'download','/showcase':'showcase','/gallery':'gallery','/faq':'faq','/changelog':'changelog','/support':'support'})[path]||(href.includes('settings=1')?'settings':null)};
 let prefs={};try{prefs=JSON.parse(localStorage.getItem('overdrive-web-prefs')||'{}')}catch{}
 const controls=[...document.querySelectorAll('#site-language,#pref-language')];
 const initial=controls.find(x=>x.value)?.value||prefs.language||'en';
 function apply(lang){
  lang=translations[lang]?lang:'en';prefs.language=lang;
  try{localStorage.setItem('overdrive-web-prefs',JSON.stringify(prefs));localStorage.setItem('overdrive-language',lang)}catch{}
  document.documentElement.lang=lang;
  controls.forEach(x=>{x.value=lang});
  const t=translations[lang];
  document.querySelectorAll('.upgraded-nav a[href],.site-footer a[href]').forEach(a=>{const key=keyFor(a);if(key)a.textContent=t[key]});
  document.querySelectorAll('.upgraded-nav .nav-more>summary').forEach(x=>x.textContent=t.explore);
  document.querySelectorAll('.upgraded-nav .nav-mobile>summary').forEach(x=>x.textContent=t.menu);
  document.querySelectorAll('.skip-link').forEach(x=>x.textContent=t.skip);
  document.querySelectorAll('.site-tools label[for="site-language"]').forEach(x=>x.textContent=t.language);
  document.querySelectorAll('.language-control label,.nav-language span,.site-tools label[for="site-language"]').forEach(x=>x.textContent=t.language);
 }
 controls.forEach(x=>x.addEventListener('change',()=>apply(x.value)));
 apply(prefs.language||(()=>{try{return localStorage.getItem('overdrive-language')}catch{return null}})()||initial);
})();