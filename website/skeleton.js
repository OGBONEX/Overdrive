(() => {
 const statusIds=['download-status','changelog-status','release-status','health-status'];
 for(const id of statusIds){
  const el=document.getElementById(id);
  if(!el || !/checking|loading/i.test(el.textContent)) continue;
  const line=document.createElement('span');
  line.className='skeleton-line medium';line.setAttribute('aria-hidden','true');
  el.after(line);
  const observer=new MutationObserver(()=>{line.remove();observer.disconnect();});
  observer.observe(el,{childList:true,characterData:true,subtree:true});
 }
 const list=document.getElementById('changelog-list');
 const status=document.getElementById('changelog-status');
 if(list && status && /loading/i.test(status.textContent)){
  const group=document.createElement('div');group.setAttribute('aria-hidden','true');
  for(let i=0;i<3;i++){
   const card=document.createElement('div');card.className='skeleton-card';
   for(const kind of ['title','short','medium','','medium']){
    const line=document.createElement('span');line.className='skeleton-line '+kind;card.append(line);
   }
   group.append(card);
  }
  list.before(group);
  const observer=new MutationObserver(()=>{group.remove();observer.disconnect();});
  observer.observe(status,{childList:true,characterData:true,subtree:true});
 }
})();