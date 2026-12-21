(() => {
const d=document.querySelector('#report-dialog'), f=document.querySelector('#report-form');if(!d||!f)return;
const files=f.querySelector('#report-files'), list=f.querySelector('#attachment-list'), status=f.querySelector('#form-status'), send=f.querySelector('[type=submit]');
document.querySelector('#open-report').onclick=()=>d.showModal();
document.querySelector('#close-report').onclick=()=>d.close();
files.onchange=()=>{list.replaceChildren();for(const file of files.files){const p=document.createElement('p');p.textContent=file.name+' ('+Math.ceil(file.size/1024)+' KB)';list.append(p);}};
f.onsubmit=async e=>{e.preventDefault();const allowed=['image/png','image/jpeg','image/webp','video/mp4','video/webm'];if(files.files.length>3||[...files.files].some(x=>x.size>10485760||!allowed.includes(x.type))){status.textContent='Choose up to 3 supported files, maximum 10 MB each.';return;}
send.disabled=true;status.textContent='Sending report…';
try{const res=await fetch('/api/tickets',{method:'POST',body:new FormData(f)});const data=await res.json();if(!res.ok)throw Error(data.error||'Unable to send report.');f.reset();list.replaceChildren();d.close();document.querySelector('#report-notice').textContent='Report sent. Ticket ID: '+data.id;status.textContent='';}catch(err){status.textContent=err.message||'Unable to send report. Please try again.';}finally{send.disabled=false;}};
})();