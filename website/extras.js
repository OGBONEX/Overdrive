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
if(false && status){fetch('https://api.github.com/repos/OGBONEX/Overdrive/releases/latest',{headers:{Accept:'application/vnd.github+json'}}).then(r=>{if(!r.ok)throw Error();return r.json()}).then(r=>{status.textContent='Latest published release: '+r.tag_name;const n=(r.assets||[]).reduce((a,x)=>a+(x.download_count||0),0);document.getElementById('release-stats').textContent=n.toLocaleString()+' asset downloads across this release.';}).catch(()=>{status.textContent='Release information unavailable. Visit the release page for updates.';});}
})();
(() => {
const dialog=document.getElementById('gallery-dialog');
document.querySelector('.gallery-open')?.addEventListener('click',()=>{if(dialog?.showModal)dialog.showModal();else if(dialog)dialog.setAttribute('open','');});
document.getElementById('gallery-close')?.addEventListener('click',()=>{if(dialog?.close)dialog.close();else dialog?.removeAttribute('open');});
dialog?.addEventListener('click',e=>{if(e.target===dialog)dialog.close?.();});
const status=document.getElementById('health-status'), refresh=document.getElementById('refresh-status');
async function check(){if(!status)return;status.textContent='Checking release API...';if(refresh)refresh.disabled=true;try{const r=await fetch('https://api.github.com/repos/OGBONEX/Overdrive/releases/latest',{headers:{Accept:'application/vnd.github+json'},signal:AbortSignal.timeout(10000)});if(!r.ok)throw Error('HTTP '+r.status);const data=await r.json();status.textContent='Release API reachable. Latest: '+data.tag_name;status.dataset.state='ok';}catch(e){status.textContent='Release API unavailable or rate limited. Try again later.';status.dataset.state='error';}finally{if(refresh)refresh.disabled=false;}}
// Release health is handled by the published-release checker below.
})();

(() => {
if(document.readyState==='complete')return;
document.body.classList.add('page-loading');
const finish=()=>document.body.classList.remove('page-loading');
window.addEventListener('load',finish,{once:true});setTimeout(finish,1500);
})();


// GitHub's /latest excludes prereleases. Published prereleases can contain
// the current installers, so use the releases list and match actual assets.
(() => {
  const buttons = [...document.querySelectorAll('[data-installer]')];
  if (!buttons.length) return;
  const status = document.getElementById('download-status');
  const api = 'https://api.github.com/repos/OGBONEX/Overdrive/releases';
  const fallback = 'https://github.com/OGBONEX/Overdrive/releases';
  async function load() {
    if (status) status.textContent = 'Checking published releases…';
    try {
      const releases = [];
      for (let page = 1; page <= 10; page++) {
        const response = await fetch(api + '?per_page=100&page=' + page, {
          headers: {Accept: 'application/vnd.github+json'},
          signal: AbortSignal.timeout(12000)
        });
        if (!response.ok) throw Error('Release API: ' + response.status);
        const batch = await response.json();
        if (!Array.isArray(batch)) throw Error('Invalid release response');
        releases.push(...batch.filter(r => !r.draft && r.published_at));
        if (batch.length < 100) break;
        if (buttons.every(b => releases.some(r => match(r, b.dataset.installer)))) break;
      }
      releases.sort((a,b) => Date.parse(b.published_at) - Date.parse(a.published_at));
      let found = 0;
      const tags = new Set();
      for (const button of buttons) {
        const release = releases.find(r => match(r, button.dataset.installer));
        const asset = release && match(release, button.dataset.installer);
        if (asset) {
          button.href = asset.browser_download_url;
          button.title = 'Download ' + asset.name + ' from ' + release.tag_name;
          tags.add(release.tag_name);
          found++;
        } else {
          button.href = fallback;
          button.title = 'No matching installer found; view releases';
        }
      }
      if (status) status.textContent = found
        ? 'Published installers: ' + [...tags].join(', ') + (found < buttons.length ? ' (some platforms unavailable)' : '')
        : 'No matching published installers found. View releases for details.';
    } catch (error) {
      buttons.forEach(b => { b.href = fallback; b.title = 'View published releases'; });
      if (status) status.textContent = 'Could not load downloads. Open the releases page or refresh to retry.';
    }
  }
  function match(release, suffix) {
    return (release.assets || []).find(a =>
      a.state === 'uploaded' && a.name.toLowerCase().endsWith('-' + suffix.toLowerCase()) &&
      typeof a.browser_download_url === 'string' &&
      a.browser_download_url.startsWith('https://github.com/OGBONEX/Overdrive/releases/download/')
    );
  }
  load();
})();


// The releases list includes published prereleases, unlike /releases/latest.
(async () => {
  const status = document.getElementById('release-status');
  const health = document.getElementById('health-status');
  const refresh = document.getElementById('refresh-status');
  const api = 'https://api.github.com/repos/OGBONEX/Overdrive/releases';
  if (!status && !health) return;
  async function update() {
    try {
      const response = await fetch(api + '?per_page=100', {
        headers: {Accept:'application/vnd.github+json'},
        signal: AbortSignal.timeout(12000)
      });
      if (!response.ok) throw Error('HTTP ' + response.status);
      const data = await response.json();
      const release = data.filter(r => !r.draft && r.published_at)
        .sort((a,b) => Date.parse(b.published_at)-Date.parse(a.published_at))[0];
      if (status) {
        status.textContent = release ? 'Latest published release: ' + release.tag_name + (release.prerelease ? ' (prerelease)' : '') : 'No published releases yet.';
        const stats = document.getElementById('release-stats');
        if (stats) stats.textContent = release ? (release.assets || []).reduce((n,a) => n + (a.download_count || 0),0).toLocaleString() + ' asset downloads' : '';
        const notes = document.getElementById('release-notes');
        if (notes && release) {
          notes.replaceChildren();
          const heading = document.createElement('h3');
          heading.textContent = release.name || release.tag_name;
          const body = document.createElement('p');
          body.style.whiteSpace = 'pre-wrap';
          body.textContent = release.body || 'No release notes provided.';
          notes.append(heading,body);
        }
      }
      if (health) { health.textContent = 'Release API reachable.'; health.dataset.state = 'ok'; }
    } catch {
      if (status) status.textContent = 'Release information unavailable. Visit the releases page.';
      if (health) { health.textContent = 'Release API unavailable. Try again later.'; health.dataset.state = 'error'; }
    }
  }
  refresh?.addEventListener('click', update);
  update();
})();
