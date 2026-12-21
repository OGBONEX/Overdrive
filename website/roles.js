(() => {
const panel=document.querySelector('#role-panel'),form=document.querySelector('#role-form'),status=document.querySelector('#role-status'),members=document.querySelector('#role-members');
async function refresh(){
const me=await fetch('/api/staff/me');if(!me.ok)return;const user=await me.json();document.querySelector('#my-role').textContent='Signed in as '+user.email+' · '+user.role;
if(user.role!=='owner')return;panel.hidden=false;
const res=await fetch('/api/staff/roles');if(!res.ok)throw Error('Could not load roles.');const data=await res.json();members.replaceChildren();
for(const m of data.members){const p=document.createElement('p');p.textContent=m.email+' · '+m.role;members.append(p);}
}
form.onsubmit=async e=>{e.preventDefault();const b=form.querySelector('button');b.disabled=true;try{
const data=Object.fromEntries(new FormData(form));const res=await fetch('/api/staff/roles',{method:'POST',headers:{'Content-Type':'application/json'},body:JSON.stringify(data)});const result=await res.json();if(!res.ok)throw Error(result.error||'Update failed.');status.textContent='Role updated.';form.reset();await refresh();
}catch(err){status.textContent=err.message;}finally{b.disabled=false;}};
refresh().catch(err=>{status.textContent=err.message;});
})();