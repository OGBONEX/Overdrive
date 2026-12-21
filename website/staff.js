(() => {
const root=document.querySelector('#tickets'),state=document.querySelector('#state');
async function load(){state.textContent='Loading…';root.replaceChildren();try{
const r=await fetch('/api/staff/tickets');const data=await r.json();if(!r.ok)throw Error(data.error||'Access denied');
state.textContent=data.tickets.length+' tickets (latest 200)';
for(const t of data.tickets){const card=document.createElement('article');card.className='card';const h=document.createElement('h2');h.textContent=t.report.title;card.append(h);
for(const [k,v] of Object.entries(t.report)){if(k==='title')continue;const p=document.createElement('p');p.textContent=k+': '+v;card.append(p);}
const meta=document.createElement('p');meta.textContent=t.id+' · '+t.created;card.append(meta);
const select=document.createElement('select');select.setAttribute('aria-label','Ticket status');for(const s of ['open','in progress','closed']){const o=document.createElement('option');o.textContent=s;o.value=s;select.append(o);}select.value=t.status;
select.onchange=async()=>{select.disabled=true;try{const res=await fetch('/api/staff/status',{method:'POST',headers:{'Content-Type':'application/json'},body:JSON.stringify({id:t.id,status:select.value})});if(!res.ok)throw Error();state.textContent='Status updated.';}catch{state.textContent='Update failed. Refresh to retry.';}finally{select.disabled=false;}};card.append(select);
for(const a of t.attachments){const link=document.createElement('a');link.textContent='Download '+a.name;link.href='/api/staff/attachment?id='+encodeURIComponent(t.id)+'&key='+encodeURIComponent(a.key);card.append(document.createElement('br'),link);}
root.append(card);}
}catch(err){state.textContent=err.message||'Unable to load tickets.';}}
document.querySelector('#refresh').onclick=load;load();
})();