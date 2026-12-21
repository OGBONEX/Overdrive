(() => {
const count=document.getElementById('total-downloads'), list=document.getElementById('changelog-list'), status=document.getElementById('changelog-status'), more=document.getElementById('more-releases');
if(!count&&!list)return;
const api='https://api.github.com/repos/OGBONEX/Overdrive/releases';
let page=1,total=0,busy=false;
function add(r){
 const card=document.createElement('article');card.className='release-entry';
 const title=document.createElement('h2');title.textContent=r.name||r.tag_name;
 const meta=document.createElement('p');meta.className='release-meta';meta.textContent=r.tag_name+' · '+new Date(r.published_at).toLocaleDateString()+(r.prerelease?' · Prerelease':'');
 const body=document.createElement('p');body.className='release-body';body.textContent=r.body||'No release notes provided.';
 const link=document.createElement('a');link.className='button';link.href='https://github.com/OGBONEX/Overdrive/releases/tag/'+encodeURIComponent(r.tag_name);link.textContent='View release';
 card.append(title,meta,body,link);list.append(card);
}
async function load(){
 if(busy)return;busy=true;if(more)more.disabled=true;
 try{
  do{
   const res=await fetch(api+'?per_page=100&page='+page,{signal:AbortSignal.timeout(12000)});
   if(!res.ok)throw Error('API unavailable');
   const batch=await res.json();if(!Array.isArray(batch))throw Error('Invalid response');
   const published=batch.filter(r=>!r.draft&&r.published_at);
   for(const r of published){total+=(r.assets||[]).reduce((n,a)=>n+(a.download_count||0),0);if(list)add(r);}
   page++;if(batch.length<100){if(more)more.hidden=true;break;}
   if(more)more.hidden=false;
  }while(!list);
  if(count)count.textContent=total.toLocaleString()+(list&&more&&!more.hidden?'+':'');
  if(status)status.textContent=list.children.length?'Published releases':'No published releases yet.';
 }catch{
  if(count)count.textContent=total?total.toLocaleString()+'+':'Unavailable';
  if(status)status.textContent='Could not load all releases. Retry or view GitHub.';
  if(more)more.hidden=false;
 }finally{busy=false;if(more)more.disabled=false;}
}
more?.addEventListener('click',load);load();
})();