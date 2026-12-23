(()=>{
const $=s=>document.querySelector(s), dialog=$('#settings-dialog'), panel=$('#minecraft-panel'), account=$('#account-panel'), canvas=$('#mc-preview'), status=$('#mc-status');
const key='overdrive-local-minecraft-v1';

let profile={name:'',skin:'',cape:'',model:'wide',wearCape:true},draft={skin:null,cape:null},viewer=null,revision=0;
// Profile is stored locally in this browser.
$('#mc-wear-cape').checked=profile.wearCape!==false;
$('#mc-name').value=profile.name||'';$('#mc-model').value=profile.model==='slim'?'slim':'wide';
const previewStatus=document.createElement('p');previewStatus.setAttribute('role','status');canvas.after(previewStatus);
dialog.addEventListener('close',()=>{if(viewer)viewer.stop();});
function show(mc){
 document.querySelectorAll('#security-panel,#appearance-panel,#accessibility-panel,#general-panel,#preview-panel,#storage-panel').forEach(p=>p.hidden=true);
 account.hidden=mc;panel.hidden=!mc;
 for(const [b,on] of [[$('#settings-account'),!mc],[$('#settings-minecraft'),mc]]){if(on)b.setAttribute('aria-current','page');else b.removeAttribute('aria-current');}
 if(mc&&dialog.open)init().start();else if(viewer)viewer.stop();
}
$('#settings-account').onclick=()=>show(false);$('#settings-minecraft').onclick=()=>{show(true);render();};
function image(src){return new Promise((resolve,reject)=>{const i=new Image();i.onload=()=>resolve(i);i.onerror=()=>reject(Error('Could not decode the PNG.'));i.src=src;});}
async function upload(file,w,h){
 if(!file)return null;
 if(file.type!=='image/png'||file.size>1048576)throw Error('Choose a PNG under 1 MB.');
 const url=await new Promise((resolve,reject)=>{const f=new FileReader();f.onload=()=>resolve(f.result);f.onerror=()=>reject(Error('Could not read file.'));f.readAsDataURL(file);});
 const i=await image(url);if(i.width!==w||i.height!==h)throw Error('Expected '+w+'×'+h+' PNG.');return url;
}
function init(){if(!viewer)viewer=new window.OverdriveSkinViewer(canvas);return viewer;}
const zoomLevel=$('#mc-zoom-level');
function setZoom(value){const v=init();v.zoom=Math.max(.65,Math.min(1.5,value));zoomLevel.textContent=Math.round(v.zoom*100)+'%';}
$('#mc-zoom-in').onclick=()=>setZoom(init().zoom+.15);
$('#mc-zoom-out').onclick=()=>setZoom(init().zoom-.15);
canvas.addEventListener('wheel',()=>requestAnimationFrame(()=>{if(viewer)zoomLevel.textContent=Math.round(viewer.zoom*100)+'%';}),{passive:true});
async function render(){
 const n=++revision;
 try{
  const v=init();
  const skin=draft.skin!==null?draft.skin:($('#mc-remove-skin').checked?'':profile.skin);
  const cape=draft.cape!==null?draft.cape:($('#mc-remove-cape').checked?'':profile.cape);
  const [skinResult,capeResult]=await Promise.allSettled([skin?image(skin):Promise.resolve(null),cape?image(cape):Promise.resolve(null)]);
  if(n!==revision)return;
  const warnings=[];
  if(skinResult.status==='fulfilled')v.skin=skinResult.value||v.defaultSkin();
  else{v.skin=v.defaultSkin();warnings.push('Skin image could not be decoded.');}
  if(capeResult.status==='fulfilled')v.cape=$('#mc-wear-cape').checked?capeResult.value:null;
  else{v.cape=null;warnings.push('Cape image could not be decoded.');}
  syncGear();v.model=$('#mc-model').value;v.mode=$('#mc-animation').value;
  previewStatus.textContent=warnings.length?warnings.join(' '):'Drag to rotate. Scroll to zoom.';
  if(dialog.open&&!panel.hidden)v.start();else v.stop();
 }catch(e){if(n===revision)previewStatus.textContent=e.message||'Preview failed.';}
}
for(const [id,kind,w,h] of [['mc-skin','skin',64,64],['mc-cape','cape',64,32]]){
 let seq=0;
 $('#'+id).addEventListener('change',async()=>{
  const n=++seq,file=$('#'+id).files[0];if(!file){draft[kind]=null;render();return;}
  try{const data=await upload(file,w,h);if(n!==seq)return;draft[kind]=data;$('#mc-remove-'+kind).checked=false;status.textContent='Preview updated. Save to keep it.';await render();}
  catch(e){if(n!==seq)return;$('#'+id).value='';draft[kind]=null;status.textContent=e.message;render();}
 });
 $('#mc-remove-'+kind).addEventListener('change',()=>{++seq;draft[kind]=null;$('#'+id).value='';render();});
}
$('#mc-download-skin').onclick=()=>{
 const skin=draft.skin!==null?draft.skin:($('#mc-remove-skin').checked?'':profile.skin);
 const a=document.createElement('a');a.download='astrax-skin.png';
 if(skin){a.href=skin;}else{const img=init().defaultSkin();if(!img.complete||!img.naturalWidth){status.textContent='Default skin is still loading.';return;}a.href=img.src;}
 a.click();
};
$('#mc-wear-cape').addEventListener('change',()=>{syncGear();render();});
function syncGear(){
 const gear=$('#mc-wear-cape').checked?'cape':'none';
 document.querySelectorAll('[data-preview-preset]').forEach(b=>b.setAttribute('aria-pressed',String(b.dataset.previewPreset===gear)));
}
for(const b of document.querySelectorAll('[data-preview-preset]'))b.addEventListener('click',()=>{
 const p=b.dataset.previewPreset;
 $('#mc-wear-cape').checked=p==='cape';
 $('#mc-view').value=p==='none'?'front':'back';
 $('#mc-view').dispatchEvent(new Event('change'));syncGear();render();
});
$('#mc-model').addEventListener('change',render);
$('#mc-animation').addEventListener('change',render);
$('#mc-view').addEventListener('change',()=>{const v=init();v.back=false;v.yaw=({front:0,back:Math.PI,side:Math.PI/2})[$('#mc-view').value]||0;v.pitch=.12;});
$('#mc-reset-view').onclick=()=>{init().reset();setZoom(1);$('#mc-view').value='front';$('#mc-animation').value='idle';render();};
$('#mc-form').onsubmit=async e=>{
 e.preventDefault();
 const button=$('#mc-form button[type=submit]'), feedback=$('#mc-save-status');
 if(button.disabled)return;
 button.disabled=true;button.textContent='Saving…';feedback.textContent='Saving profile…';
 try{
  const name=$('#mc-name').value.trim();
  if(!/^[A-Za-z0-9_]{3,16}$/.test(name))throw Error('Enter a valid Minecraft name.');
  const next={...profile,name,model:$('#mc-model').value,wearCape:$('#mc-wear-cape').checked};
  for(const [kind,w,h] of [['skin',64,64],['cape',64,32]]){
   const file=$('#mc-'+kind).files[0];
   if($('#mc-remove-'+kind).checked)next[kind]='';
   else if(file)next[kind]=await upload(file,w,h);
   else if(draft[kind]!==null)next[kind]=draft[kind];
  }
  localStorage.setItem(key,JSON.stringify(next));
  profile=next;draft={skin:null,cape:null};
  for(const kind of ['skin','cape']){$('#mc-'+kind).value='';$('#mc-remove-'+kind).checked=false;}
  feedback.textContent='Saved on this browser.';status.textContent=feedback.textContent;
  render();
  try{
   const res=await fetch('/api/profiles',{method:'POST',headers:{'Content-Type':'application/json'},body:JSON.stringify(next)});
   if(!res.headers.get('content-type')?.includes('application/json'))throw Error('Profile API is not available on this deployment.');
   const result=await res.json();
   if(!res.ok)throw Error(result.error||('Profile API returned '+res.status));
   feedback.textContent='Saved locally and shared by name.';
  }catch(e){feedback.textContent='Saved on this browser only. '+(e.message||'Shared storage is unavailable.');}
  status.textContent=feedback.textContent;
 }catch(e){feedback.textContent='Could not save: '+(e.message||'Browser storage unavailable.');status.textContent=feedback.textContent;}
 finally{button.disabled=false;button.textContent='Save profile';}
};
function loadLocal(){
 try{
  const saved=JSON.parse(localStorage.getItem(key)||'null');
  if(saved&&typeof saved==='object'){
   profile={...profile,...saved};$('#mc-name').value=profile.name||'';$('#mc-model').value=profile.model==='slim'?'slim':'wide';$('#mc-wear-cape').checked=profile.wearCape!==false;
   status.textContent='Local profile loaded.';render();
  }
 }catch{status.textContent='Could not load local profile.';}
}
$('#mc-lookup').onclick=async()=>{
 const name=$('#mc-name').value.trim();
 if(!/^[A-Za-z0-9_]{3,16}$/.test(name)){status.textContent='Enter a valid Minecraft name first.';return;}
 status.textContent='Looking up profile…';
 try{
  const local=JSON.parse(localStorage.getItem(key)||'null');
  if(local&&local.name?.toLowerCase()===name.toLowerCase()){
   profile={...profile,...local};draft={skin:null,cape:null};
   $('#mc-model').value=profile.model==='slim'?'slim':'wide';$('#mc-wear-cape').checked=profile.wearCape!==false;
   for(const kind of ['skin','cape']){$('#mc-'+kind).value='';$('#mc-remove-'+kind).checked=false;}
   status.textContent='Your saved profile is loaded.';render();return;
  }
  const r=await fetch('/api/profiles?name='+encodeURIComponent(name),{cache:'no-store'});
  if(!r.headers.get('content-type')?.includes('application/json'))throw Error('Shared storage is unavailable.');
  const data=await r.json();if(!r.ok)throw Error(data.error||'Profile not found.');
  profile={...profile,...data};draft={skin:null,cape:null};
  $('#mc-name').value=profile.name;$('#mc-model').value=profile.model==='slim'?'slim':'wide';$('#mc-wear-cape').checked=profile.wearCape!==false;
  for(const kind of ['skin','cape']){$('#mc-'+kind).value='';$('#mc-remove-'+kind).checked=false;}
  status.textContent='Loaded saved profile.';render();
 }catch(e){status.textContent=e.message||'Could not load profile.';}
};
render();loadLocal();
})();