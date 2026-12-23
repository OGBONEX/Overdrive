(async () => {
  const repo = 'https://github.com/OGBONEX/Overdrive/releases';
  const main = document.querySelector('main');
  const download = main?.classList.contains('resource-download');
  const changelog = main?.classList.contains('resource-changelog');
  if (!download && !changelog) return;
  try {
    const res = await fetch('https://api.github.com/repos/OGBONEX/Overdrive/releases?per_page=100');
    if (!res.ok) throw new Error('GitHub releases unavailable');
    const releases = (await res.json()).filter(r => !r.draft && !r.prerelease && /^v\d+\.\d+\.\d+$/.test(r.tag_name) && r.assets.some(a => /\.(exe|dmg|deb)$/i.test(a.name)));
    const version = t => t.slice(1).split('.').map(Number);
    releases.sort((a,b) => { const x=version(a.tag_name), y=version(b.tag_name); return y[0]-x[0] || y[1]-x[1] || y[2]-x[2]; });
    if (!releases.length) return;
    const link = (url, label, cls) => { const a=document.createElement('a'); a.href=url; a.textContent=label; if(cls) a.className=cls; return a; };
    if (changelog) {
      const articles = releases.map(r => {
        const el=document.createElement('article'); el.className='extra-section';
        const date=document.createElement('div'); date.className='eyebrow'; date.textContent=new Date(r.published_at).toISOString().slice(0,10);
        const title=document.createElement('h2'); title.textContent=r.name || r.tag_name;
        const p=document.createElement('p'); p.append(link(r.html_url,'View release notes on GitHub'));
        const count=document.createElement('p'); count.textContent=r.assets.length+' downloadable assets';
        el.append(date,title,p,count); return el;
      });
      main.querySelectorAll('article.extra-section').forEach(el=>{ if (/\/releases\/tag\/v\d+\.\d+\.\d+$/.test(el.querySelector('a')?.href || '')) el.remove(); });
      main.append(...articles);
    }
    if (download) {
      const r=releases[0], section=main.querySelector('.resource-download .extra-section');
      if (!section) return;
      const platforms=section.querySelector('.platforms');
      const assets=r.assets.filter(a=>/\.(exe|dmg|deb)$/i.test(a.name));
      const labels = name => { const n=name.toLowerCase(); const arch=/arm64|aarch64/.test(n)?'ARM64':/x64|amd64|intel/.test(n)?'x64':''; const os=n.endsWith('.exe')?'Windows':n.endsWith('.dmg')?'macOS': 'Linux'; return os+(arch?' · '+arch:'')+' ('+name+')'; };
      platforms.replaceChildren(...assets.map(a=>link(a.browser_download_url,labels(a.name),'nav-download')));
      section.querySelector('.eyebrow').textContent='AstraX · '+r.tag_name;
      const details=section.querySelector('a[href*="/releases/tag/"]'); if(details) details.href=r.html_url;
    }
  } catch (e) { console.warn('Using cached release information',e); }
})();
