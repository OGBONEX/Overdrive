(()=>{
const $=s=>document.querySelector(s), panel=$('#minecraft-panel'), account=$('#account-panel'), a=$('#settings-account'), m=$('#settings-minecraft');
function show(mc){document.querySelectorAll('#security-panel,#appearance-panel,#accessibility-panel,#general-panel').forEach(p=>p.hidden=true);account.hidden=mc;panel.hidden=!mc;a.toggleAttribute('aria-current',!mc);m.toggleAttribute('aria-current',mc);if(!mc){a.setAttribute('aria-current','page');m.removeAttribute('aria-current');}else{m.setAttribute('aria-current','page');a.removeAttribute('aria-current');}}
a.onclick=()=>show(false);m.onclick=()=>show(true);
const key='overdrive-local-minecraft-v1', status=$('#mc-status'), canvas=$('#mc-preview'),ctx=canvas.getContext('2d');
let profile={name:'',skin:'',cape:'',model:'wide'},skin=null,cape=null;
try{profile={...profile,...JSON.parse(localStorage.getItem(key)||'{}')};}catch{}
$('#mc-name').value=profile.name;$('#mc-model').value=profile.model||'wide';
function img(src){return new Promise((resolve,reject)=>{if(!src)return resolve(null);const i=new Image();i.onload=()=>resolve(i);i.onerror=reject;i.src=src;});}
async function refresh(){skin=await img(profile.skin);cape=await img(profile.cape);}
refresh().catch(()=>{});
async function upload(file,w,h){if(!file)return null;if(file.type!=='image/png'||file.size>1048576)throw Error('Choose a PNG under 1 MB.');const url=await new Promise((res,rej)=>{const r=new FileReader();r.onload=()=>res(r.result);r.onerror=rej;r.readAsDataURL(file);});const i=await img(url);if(i.width!==w||i.height!==h)throw Error('Expected '+w+'×'+h+' PNG.');return url;}
$('#mc-form').onsubmit=async e=>{e.preventDefault();status.textContent='Saving…';try{const next={...profile,name:$('#mc-name').value.trim(),model:$('#mc-model').value};if($('#mc-remove-skin').checked)next.skin='';if($('#mc-remove-cape').checked)next.cape='';const s=await upload($('#mc-skin').files[0],64,64),c=await upload($('#mc-cape').files[0],64,32);if(s)next.skin=s;if(c)next.cape=c;localStorage.setItem(key,JSON.stringify(next));profile=next;await refresh();$('#mc-skin').value='';$('#mc-cape').value='';$('#mc-remove-skin').checked=false;$('#mc-remove-cape').checked=false;status.textContent='Local profile saved.';}catch(err){status.textContent=err.message||'Could not save profile.';}};

let viewer, generation=0, draftSkin=null, draftCape=null;
const previewStatus=document.createElement('p');previewStatus.setAttribute('role','status');canvas.after(previewStatus);
function initViewer(){if(!viewer)viewer=new window.OverdriveSkinViewer(canvas);return viewer;}
async function render(){
 const n=++generation;
 try{
  const v=initViewer();
  const s=draftSkin||profile.skin||null, c=draftCape||profile.cape||null;
  // Load into temporary images first, so stale uploads cannot overwrite a newer preview.
  const [si,ci]=await Promise.all([s?img(s):Promise.resolve(null),c?img(c):Promise.resolve(null)]);
  if(n!==generation)return;
  v.skin=si||v.defaultSkin();v.cape=ci;v.model=$('#mc-model').value;
  v.mode=$('#mc-running').checked?'run':$('#mc-moving').checked?'walk':'idle';
  v.back=$('#mc-back').checked;
  previewStatus.textContent='Drag to rotate the player. Scroll to zoom.';
 }catch(e){previewStatus.textContent='Could not load the preview. Try uploading the PNG again.';}
}
for(const id of ['mc-moving','mc-running','mc-elytra','mc-back'])$('#'+id).addEventListener('change',render);
for(const [id,w,h] of [['mc-skin',64,64],['mc-cape',64,32]]){
 $('#'+id).addEventListener('change',async()=>{
  try{const data=await upload($('#'+id).files[0],w,h);if(!data)return;
   initViewer();
   if(id==='mc-skin')draftSkin=data; else draftCape=data;
   await render();
   
  }catch(e){status.textContent=e.message||'Preview failed.';}
 });
}
const oldSubmit=$('#mc-form').onsubmit;
$('#mc-form').onsubmit=async e=>{await oldSubmit(e);if(status.textContent==='Local profile saved.'){draftSkin=null;draftCape=null;render();}};
$('#mc-model').addEventListener('change',render);
$('#mc-reset-view').onclick=()=>{if(viewer)viewer.reset();for(const id of ['mc-moving','mc-running','mc-elytra','mc-back'])$('#'+id).checked=false;render();};
m.addEventListener('click',render);
$('#mc-elytra').addEventListener('change',()=>{if($('#mc-elytra').checked)previewStatus.textContent='Elytra preview is not available in the local viewer yet.';});
})();
