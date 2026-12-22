(()=>{
const $=s=>document.querySelector(s), root=document.documentElement;
const defaults={theme:'light',accent:'purple',motion:false,contrast:false,language:'en'};
let prefs={...defaults};try{prefs={...prefs,theme:localStorage.getItem('overdrive-theme')||'light',language:localStorage.getItem('overdrive-language')||'en',...JSON.parse(localStorage.getItem('overdrive-web-prefs')||'{}')};}catch{}
const media=matchMedia('(prefers-color-scheme: dark)');
function apply(){
 const theme=prefs.theme==='system'?(media.matches?'dark':'light'):prefs.theme;
 root.dataset.theme=theme;root.dataset.accent=prefs.accent;root.classList.toggle('reduce-motion',prefs.motion);root.classList.toggle('high-contrast',prefs.contrast);
 try{localStorage.setItem('overdrive-web-prefs',JSON.stringify(prefs));localStorage.setItem('overdrive-theme',theme);localStorage.setItem('overdrive-language',prefs.language);}catch{}
}
function sync(){for(const k of ['theme','accent','language'])$('#pref-'+k).value=prefs[k];for(const k of ['motion','contrast'])$('#pref-'+k).checked=!!prefs[k];}
for(const k of ['theme','accent','language','motion','contrast'])$('#pref-'+k).addEventListener('change',e=>{prefs[k]=e.target.type==='checkbox'?e.target.checked:e.target.value;apply();});
$('#pref-reset').onclick=()=>{prefs={...defaults};sync();apply();$('#pref-status').textContent='Website preferences reset.';};
media.addEventListener('change',()=>{if(prefs.theme==='system')apply();});
const panels=['account','security','minecraft','appearance','accessibility','general','preview','storage'];
function show(name){for(const p of panels)$('#'+p+'-panel').hidden=p!==name;document.querySelectorAll('.settings-layout aside button').forEach(b=>{const active=(b.dataset.settings||b.id.replace('settings-',''))===name;if(active)b.setAttribute('aria-current','page');else b.removeAttribute('aria-current');});}
document.querySelectorAll('[data-settings]').forEach(b=>b.addEventListener('click',()=>show(b.dataset.settings)));
$('#settings-account').addEventListener('click',()=>show('account'));$('#settings-minecraft').addEventListener('click',()=>show('minecraft'));
sync();apply();
let studio={stage:'midnight',grid:true};
try{studio={...studio,...JSON.parse(localStorage.getItem('overdrive-studio')||'{}')};}catch{}
function applyStudio(){
 root.dataset.stage=studio.stage;root.classList.toggle('stage-no-grid',!studio.grid);
 $('#pref-stage').value=studio.stage;$('#pref-grid').checked=studio.grid;
 try{localStorage.setItem('overdrive-studio',JSON.stringify(studio));}catch{}
}
$('#pref-stage').addEventListener('change',e=>{studio.stage=e.target.value;applyStudio();});
$('#pref-grid').addEventListener('change',e=>{studio.grid=e.target.checked;applyStudio();});
$('#pref-clear-profile').onclick=()=>{
 if(!confirm('Clear the saved Minecraft skin, cape and local profile from this browser?'))return;
 try{localStorage.removeItem('overdrive-local-minecraft-v1');location.reload();}catch{$('#pref-storage-status').textContent='Could not clear local data.';}
};
applyStudio();
const requested=new URLSearchParams(location.search).get('panel');
if(panels.includes(requested)){
 if(requested==='minecraft')$('#settings-minecraft').click();
 else if(requested==='account')$('#settings-account').click();
 else show(requested);
}
})();