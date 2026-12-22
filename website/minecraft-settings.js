(()=>{
const $=s=>document.querySelector(s), panel=$('#minecraft-panel'), account=$('#account-panel'), a=$('#settings-account'), m=$('#settings-minecraft');
function show(mc){account.hidden=mc;panel.hidden=!mc;a.toggleAttribute('aria-current',!mc);m.toggleAttribute('aria-current',mc);if(!mc){a.setAttribute('aria-current','page');m.removeAttribute('aria-current');}else{m.setAttribute('aria-current','page');a.removeAttribute('aria-current');}}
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

let viewer, library, generation=0, draftSkin=null, draftCape=null;
const previewStatus=document.createElement('p');previewStatus.setAttribute('role','status');canvas.after(previewStatus);
const defaultSkin='https://raw.githubusercontent.com/InventivetalentDev/minecraft-assets/1.20.4/assets/minecraft/textures/entity/player/wide/steve.png';
async function initViewer(){
 if(viewer)return;
 if(!library)library=import('https://esm.sh/skinview3d@3.2.0?bundle');
 const mod=await library;
 if(viewer)return;
 viewer=new mod.SkinViewer({canvas,width:320,height:320});
 viewer.controls.enableRotate=true;
 viewer.controls.enableZoom=true;
}
async function render(){
 const n=++generation;
 try{
  await initViewer();if(n!==generation)return;
  const mod=await library;
  await viewer.loadSkin(draftSkin||profile.skin||defaultSkin,{model:$('#mc-model').value});
  if(n!==generation)return;
  await viewer.loadCape(draftCape||profile.cape||null);
  viewer.animation=null;
  if($('#mc-running').checked){viewer.animation=new mod.RunningAnimation();}
  else if($('#mc-moving').checked){viewer.animation=new mod.WalkingAnimation();}
  if(viewer.playerObject?.cape) viewer.playerObject.cape.visible=!$('#mc-elytra').checked&&!!(draftCape||profile.cape);
  if(viewer.playerObject?.elytra) viewer.playerObject.elytra.visible=$('#mc-elytra').checked;
  viewer.camera.position.set(0,0,$('#mc-back').checked?-60:60);
  viewer.controls.target.set(0,0,0);viewer.controls.update();
  previewStatus.textContent='Drag to rotate the player. Scroll to zoom.';
 }catch(e){previewStatus.textContent='Could not load the 3D preview. Check your connection and retry.';}
}
for(const id of ['mc-moving','mc-running','mc-elytra','mc-back'])$('#'+id).addEventListener('change',render);
for(const [id,w,h] of [['mc-skin',64,64],['mc-cape',64,32]]){
 $('#'+id).addEventListener('change',async()=>{
  try{const data=await upload($('#'+id).files[0],w,h);if(!data)return;
   await initViewer();
   if(id==='mc-skin')draftSkin=data; else draftCape=data;
   await render();
   previewStatus.textContent='Preview updated. Save local profile to keep changes.';
  }catch(e){status.textContent=e.message||'Preview failed.';}
 });
}
const oldSubmit=$('#mc-form').onsubmit;
$('#mc-form').onsubmit=async e=>{await oldSubmit(e);if(status.textContent==='Local profile saved.'){draftSkin=null;draftCape=null;render();}};
$('#mc-model').addEventListener('change',render);
$('#mc-reset-view').onclick=()=>{for(const id of ['mc-moving','mc-running','mc-elytra','mc-back'])$('#'+id).checked=false;render();};
m.addEventListener('click',render);
})();
