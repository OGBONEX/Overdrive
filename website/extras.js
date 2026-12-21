(() => {
const root=document.documentElement;
try { root.dataset.theme=localStorage.getItem('overdrive-theme') || 'light'; } catch {}
const toggle=document.getElementById('theme-toggle');
function label(){if(toggle){toggle.textContent=root.dataset.theme==='dark'?'Light theme':'Dark theme';toggle.setAttribute('aria-pressed',String(root.dataset.theme==='dark'));}}
label();
toggle?.addEventListener('click',()=>{root.dataset.theme=root.dataset.theme==='dark'?'light':'dark';try{localStorage.setItem('overdrive-theme',root.dataset.theme)}catch{}label()});
const screens={discover:['Discover','Browse Modrinth projects from the launcher.'],instances:['Instances','Create and organize separate Minecraft setups.'],settings:['Settings','Customize your launcher preferences.']};
document.querySelectorAll('[data-screen]').forEach(b=>b.addEventListener('click',()=>{const v=screens[b.dataset.screen];if(!v)return;document.getElementById('demo-title').textContent=v[0];document.getElementById('demo-text').textContent=v[1];document.querySelectorAll('[data-screen]').forEach(x=>x.setAttribute('aria-pressed',String(x===b)));}));
const status=document.getElementById('release-status');
if(status){fetch('https://api.github.com/repos/OGBONEX/Overdrive/releases/latest',{headers:{Accept:'application/vnd.github+json'}}).then(r=>{if(!r.ok)throw Error();return r.json()}).then(r=>{status.textContent='Latest published release: '+r.tag_name;const n=(r.assets||[]).reduce((a,x)=>a+(x.download_count||0),0);document.getElementById('release-stats').textContent=n.toLocaleString()+' asset downloads across this release.';}).catch(()=>{status.textContent='Release information unavailable. Visit the release page for updates.';});}
})();
(() => {
const dialog=document.getElementById('gallery-dialog');
document.querySelector('.gallery-open')?.addEventListener('click',()=>{if(dialog?.showModal)dialog.showModal();else if(dialog)dialog.setAttribute('open','');});
document.getElementById('gallery-close')?.addEventListener('click',()=>{if(dialog?.close)dialog.close();else dialog?.removeAttribute('open');});
dialog?.addEventListener('click',e=>{if(e.target===dialog)dialog.close?.();});
const status=document.getElementById('health-status'), refresh=document.getElementById('refresh-status');
async function check(){if(!status)return;status.textContent='Checking release API...';if(refresh)refresh.disabled=true;try{const r=await fetch('https://api.github.com/repos/OGBONEX/Overdrive/releases/latest',{headers:{Accept:'application/vnd.github+json'},signal:AbortSignal.timeout(10000)});if(!r.ok)throw Error('HTTP '+r.status);const data=await r.json();status.textContent='Release API reachable. Latest: '+data.tag_name;status.dataset.state='ok';}catch(e){status.textContent='Release API unavailable or rate limited. Try again later.';status.dataset.state='error';}finally{if(refresh)refresh.disabled=false;}}
refresh?.addEventListener('click',check);if(status)check();
})();

(() => {
if(document.readyState==='complete')return;
document.body.classList.add('page-loading');
const finish=()=>document.body.classList.remove('page-loading');
window.addEventListener('load',finish,{once:true});setTimeout(finish,1500);
})();
