(()=>{
const $=s=>document.querySelector(s), panel=$('#minecraft-panel'), account=$('#account-panel'), a=$('#settings-account'), m=$('#settings-minecraft');
function show(mc){account.hidden=mc;panel.hidden=!mc;a.toggleAttribute('aria-current',!mc);m.toggleAttribute('aria-current',mc);if(!mc){a.setAttribute('aria-current','page');m.removeAttribute('aria-current');}else{m.setAttribute('aria-current','page');a.removeAttribute('aria-current');}}
a.onclick=()=>show(false);m.onclick=()=>show(true);
const key='overdrive-local-minecraft-v1', status=$('#mc-status'), canvas=$('#mc-preview'),ctx=canvas.getContext('2d');
let profile={name:'',skin:'',cape:''},skin=null,cape=null;
try{profile={...profile,...JSON.parse(localStorage.getItem(key)||'{}')};}catch{}
$('#mc-name').value=profile.name;
function img(src){return new Promise((resolve,reject)=>{if(!src)return resolve(null);const i=new Image();i.onload=()=>resolve(i);i.onerror=reject;i.src=src;});}
async function refresh(){skin=await img(profile.skin);cape=await img(profile.cape);}
refresh().catch(()=>{});
async function upload(file,w,h){if(!file)return null;if(file.type!=='image/png'||file.size>1048576)throw Error('Choose a PNG under 1 MB.');const url=await new Promise((res,rej)=>{const r=new FileReader();r.onload=()=>res(r.result);r.onerror=rej;r.readAsDataURL(file);});const i=await img(url);if(i.width!==w||i.height!==h)throw Error('Expected '+w+'×'+h+' PNG.');return url;}
$('#mc-form').onsubmit=async e=>{e.preventDefault();status.textContent='Saving…';try{const next={...profile,name:$('#mc-name').value.trim()};if($('#mc-remove-skin').checked)next.skin='';if($('#mc-remove-cape').checked)next.cape='';const s=await upload($('#mc-skin').files[0],64,64),c=await upload($('#mc-cape').files[0],64,32);if(s)next.skin=s;if(c)next.cape=c;localStorage.setItem(key,JSON.stringify(next));profile=next;await refresh();$('#mc-skin').value='';$('#mc-cape').value='';$('#mc-remove-skin').checked=false;$('#mc-remove-cape').checked=false;status.textContent='Local profile saved.';}catch(err){status.textContent=err.message||'Could not save profile.';}};
function part(im,x,y,w,h,dx,dy,dw,dh,fallback){if(im)ctx.drawImage(im,x,y,w,h,dx,dy,dw,dh);else{ctx.fillStyle=fallback;ctx.fillRect(dx,dy,dw,dh);}}
function frame(t){requestAnimationFrame(frame);if(panel.hidden||!$('#settings-dialog').open)return;
ctx.clearRect(0,0,240,260);ctx.imageSmoothingEnabled=false;const back=$('#mc-back').checked,elytra=$('#mc-elytra').checked,run=$('#mc-running').checked,move=run||$('#mc-moving').checked;const swing=move?Math.sin(t*(run?.015:.008))*9:0;
ctx.save();ctx.translate(120,28);const z=5;ctx.scale(z,z);
if(elytra){ctx.fillStyle='#8490a6';ctx.fillRect(-14,13,6,19);ctx.fillRect(8,13,6,19);}
else if(cape){part(cape,1,1,10,16,-5,12,10,16,'#a33');}
part(skin,back?24:8,8,8,8,-4,0,8,8,'#c69b79');
part(skin,back?32:0,8,8,8,-4,0,8,8,'transparent');
part(skin,back?32:20,20,8,12,-4,8,8,12,'#35a6a6');
for(let i=0;i<2;i++){ctx.save();ctx.translate(i?4:-8,8);ctx.rotate((i?1:-1)*swing*Math.PI/180);part(skin,back?(i?40:32):(i?44:36),20,4,12,0,0,4,12,'#35a6a6');ctx.restore();}
for(let i=0;i<2;i++){ctx.save();ctx.translate(i?0:-4,20);ctx.rotate((i?1:-1)*swing*Math.PI/180);part(skin,back?(i?20:4):(i?20:4),52,4,12,0,0,4,12,'#465ba1');ctx.restore();}
ctx.restore();}
requestAnimationFrame(frame);
})();