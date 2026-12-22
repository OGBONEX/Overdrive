/* Minecraft Java 1.20.4 Steve texture, embedded for offline use.
 Source: InventivetalentDev/minecraft-assets, 1.20.4, player/wide/steve.png */
window.OverdriveSkinViewer=class {
 constructor(canvas){
  this.canvas=canvas;this.ctx=canvas.getContext('2d');this.yaw=-.35;this.pitch=.12;this.zoom=1;this.model='wide';this.mode='idle';this.back=false;this.cape=null;this.elytra=false;this.skin=null;this.drag=null;
  this.elytraImage=new Image();this.elytraImage.src='data:image/png;base64,iVBORw0KGgoAAAANSUhEUgAAAEAAAAAgBAMAAABQs2O3AAAAIVBMVEUAAAB/j593iJptf5JneIpfb4BYZnVPXGpKVmNGUV1CTFgLTatUAAAAAXRSTlMAQObYZgAAAKFJREFUeNrtzbENwjAQBVArigTpuExAvEG4BQL2ABSYmiaMYG+AU1Jy3sBMCRLQIOunoeQ3V9zT/+orjRCRQhE1F8mSMLiLXBFoniDNAYEgZwkYpBj2ACzzbfIQTCFcTgAsYvRuKL7Wr+PPzm0RGN146Itg9QFH26MGZ5h3qMFYZjhRszWEJmrDG40aqpaIEFCkuzIY3rejVkNQdUTqn1/nAThNI5j05ZvKAAAAAElFTkSuQmCC';
  this.defaultImage=new Image();this.defaultImage.onload=()=>{if(!this.skin)this.skin=this.defaultImage;};this.defaultImage.src='data:image/png;base64,iVBORw0KGgoAAAANSUhEUgAAAEAAAABACAMAAACdt4HsAAAAdVBMVEUAAAD///+3g2sAzMyzeV4KvLyqclkAr68ApKSbY0mUYD4ElZWPXj6QWT8FiIiBUzkAf38Denp2SzNVVVV3QjVSPYlqQDBKSkpGOqUAaGhBNZs/Pz86MYk3Nzc/KhVJJRAoKCg0JRIzJBFCHQorHg0mGgokGAjoejraAAAAAXRSTlMAQObYZgAAAtFJREFUeNrtlm132jAMhelKFWuOHdr1hYYkZcbz//+Ju5LjsXRwEujHcSNsOefc50gmEK+KYgyIEJtRq0sVw4AQwBN0DQBmudyTyl0OgDvgcz0g5iZcbuFyQAggxGFoXAO5+nKA7AFUN/m6GAB3BCM29QfU1MuN4kwyDhAIWASZgmZxye7HlEJAwC9XEhxikPvDot6jDLz+tib+qeshBC0D1FmAVpxiZFqviYjVldvQRuYB+vhxorsX4pc7Suz0VkgKCku+/5AYInp9JWIoaf0pCSTOAlJMjuvmu6s/np8PSJqaHW4KIC4BNA5+FuPh44Dv32HBTh7HX9DCX2UH9f1+X9b3xMDSfTeq3K+qyjARnQTs933/B8AO4pMAAvxsBbOABwDmKzjfgpEWPlfQtl273W47TG2L2UKVIWYyVc4NRlgrZJg2kCyOgO4I2ELWe1tVlgij5pDa1Q/A+/sG6REwGtsC8I+P3sAiA3IlWAm1G6sALE4DEI9QMUluxIXPZtQ7JPMEIG0IoYPE5I0C/AiwAmFmJ5cKi2kFCLgVJGV7YxQwtqAFERETY4CboCkAKrOHrJSNbSi5LJkyQgGII6CdAiw8Xso2xkquACMAlTYyqaBTo2CQQdZbhNEiNEMCv2diBUBTwNtbN+pNBZcyYLQiccPvCYBCmAD6HVw/xLqTdJe/DNTjYZMEHSHZZgBnAP8N6PudGHc9hBEA7Wnbep/3BSyMTPDmLVDE6qb/Ug9ZlYEqJKubbvqk2ZetvJOIiCW/5sChAMdEX6jgoSLoKxUYx4taKOeFti0v3Q1UXu2ieUBxdgBB+jpXgo7LAJ0A2iPAZjNiaQUFgKycB4rG/4OiI/DcecGJWC6Vm68AZkgrkJxhzUeDrMtagASgdqUwLd9ESABOASqdFjxE5UlABmnvap8BnDsvFL/YZwCnzwsK4ALgGcCJ8wLnTUCQTP/8Hn4DsAh5tPm8HxQAAAAASUVORK5CYII=';
  canvas.style.touchAction='none';
  canvas.addEventListener('pointerdown',e=>{this.drag=[e.clientX,e.clientY];canvas.setPointerCapture(e.pointerId);});
  canvas.addEventListener('pointermove',e=>{if(!this.drag)return;this.yaw+=(e.clientX-this.drag[0])*.012;this.pitch=Math.max(-.8,Math.min(.8,this.pitch+(e.clientY-this.drag[1])*.008));this.drag=[e.clientX,e.clientY];});
  for(const ev of ['pointerup','pointercancel','lostpointercapture'])canvas.addEventListener(ev,()=>this.drag=null);
  canvas.addEventListener('wheel',e=>{e.preventDefault();this.zoom=Math.max(.65,Math.min(1.5,this.zoom-e.deltaY*.001));},{passive:false});
  this.pose={lean:0,legL:0,legR:0,armL:0,armR:0,lift:0,wingSpread:.10,wingSweep:.08};this.lastTime=0;
  this.frame=requestAnimationFrame(t=>this.draw(t));
 }
 capeWings(cape){
  if(this.wingSource===cape&&this.wingTexture)return this.wingTexture;
  const atlas=document.createElement('canvas');atlas.width=64;atlas.height=32;
  const ctx=atlas.getContext('2d');ctx.imageSmoothingEnabled=false;
  const copy=(sx,sy,sw,sh,dx,dy,dw,dh)=>ctx.drawImage(cape,sx,sy,sw,sh,dx,dy,dw,dh);
  copy(1,0,10,1,24,0,10,2);copy(11,0,10,1,34,0,10,2);
  copy(0,1,1,16,22,2,2,20);copy(1,1,10,16,24,2,10,20);
  copy(11,1,1,16,34,2,2,20);copy(12,1,10,16,36,2,10,20);
  this.wingSource=cape;this.wingTexture=atlas;return atlas;
 }
 sampleCape(){
  if(this.sample)return this.sample;
  const a=document.createElement('canvas');a.width=64;a.height=32;
  const g=a.getContext('2d');g.imageSmoothingEnabled=false;
  // OverDrive sample design, not an official Minecraft cape.
  g.fillStyle='#aa1230';g.fillRect(0,0,23,17);
  for(const x of [1,12]){g.fillStyle='#e83150';g.fillRect(x+1,2,8,2);g.fillStyle='#741026';g.fillRect(x,14,10,2);g.fillStyle='#fff1f3';g.fillRect(x+5,5,2,3);g.fillRect(x+3,8,3,2);g.fillRect(x+4,10,2,2);}
  a.naturalWidth=64;this.sample=a;return a;
 }
 defaultSkin(){return this.defaultImage;}
 reset(){this.yaw=-.35;this.pitch=.12;this.zoom=1;this.back=false;}
 draw(t){
  const c=this.ctx,W=this.canvas.width,H=this.canvas.height;c.clearRect(0,0,W,H);c.imageSmoothingEnabled=false;
  const yaw=this.yaw+(this.back?Math.PI:0),p=this.pitch,cy=Math.cos(yaw),sy=Math.sin(yaw),cp=Math.cos(p),sp=Math.sin(p),s=Math.min(W/24,H/36)*this.zoom;
  const project=([x,y,z])=>{const X=x*cy+z*sy,Z=-x*sy+z*cy;return [W/2+X*s,H/2-(y*cp-Z*sp)*s,y*sp+Z*cp];};
  const faces=[];
  const rot=(pt,pivot,angle)=>{const [x,y,z]=pt,dy=y-pivot[1],dz=z-pivot[2],a=Math.cos(angle),b=Math.sin(angle);return [x,pivot[1]+dy*a-dz*b,pivot[2]+dy*b+dz*a];};
  const cube=(x,y,z,w,h,d,u,v,tex,pivot,angle=0,inflate=0,parent=null,mirror=false)=>{
   if(!tex||('complete' in tex&&(!tex.complete||!tex.naturalWidth)))return;
   const X=x-w/2-inflate,A=x+w/2+inflate,Y=y-h/2-inflate,B=y+h/2+inflate,Z=z-d/2-inflate,C=z+d/2+inflate;
   const face=(verts,uv,vertical=false)=>{
    const q=verts.map(v=>{let a=pivot?rot(v,pivot,angle):v;return project(parent?parent(a):a);});
    const cross=(q[1][0]-q[0][0])*(q[3][1]-q[0][1])-(q[1][1]-q[0][1])*(q[3][0]-q[0][0]);
    if(cross<=0)return;
    faces.push({q,uv,tex,mirror,flipY:vertical&&tex===this.elytraImage,z:q.reduce((a,b)=>a+b[2],0)/4});
   };
   face([[X,B,C],[A,B,C],[A,Y,C],[X,Y,C]],[u+d,v+d,w,h],true);
   face([[A,B,Z],[X,B,Z],[X,Y,Z],[A,Y,Z]],[u+2*d+w,v+d,w,h],true);
   face([[X,B,Z],[X,B,C],[X,Y,C],[X,Y,Z]],[mirror?u+d+w:u,v+d,d,h],true);
   face([[A,B,C],[A,B,Z],[A,Y,Z],[A,Y,C]],[mirror?u:u+d+w,v+d,d,h],true);
   face([[X,B,Z],[A,B,Z],[A,B,C],[X,B,C]],[u+d,v,w,d]);
   face([[X,Y,C],[A,Y,C],[A,Y,Z],[X,Y,Z]],[u+d+w,v,w,d]);
  };
  const skin=this.skin,arm=this.model==='slim'?3:4;
  const walk=this.mode==='walk',run=this.mode==='run',crouch=this.mode==='crouch',jump=this.mode==='jump',hit=this.mode==='swing';
  const phase=t*(run?.012:.006),stride=(walk||run)?Math.sin(phase)*(run?1.05:.65):0;
  const jumpPhase=(t%1100)/1100,air=jump?Math.max(0,Math.sin(Math.PI*Math.min(1,Math.max(0,(jumpPhase-.12)/.65)))):0;
  const idle=Math.sin(t*.002)*.025,attack=hit?Math.max(0,Math.sin(t*.006))*1.3:0;
  const targetLean=crouch?-.32:run?-.12:0;
  const dt=Math.min(50,Math.max(0,t-(this.lastTime||t)));this.lastTime=t;
  const blend=1-Math.exp(-dt/90),ease=(k,v)=>this.pose[k]=(Number.isFinite(this.pose[k])?this.pose[k]:v)+(v-(Number.isFinite(this.pose[k])?this.pose[k]:v))*blend;
  const lean=ease('lean',targetLean);
  const hip=[0,-4,0],upper=pt=>rot(pt,hip,lean);
  const part=(x,y,z,w,h,d,u,v,ou,ov,pivot,angle,outer,parent=null)=>{
   cube(x,y,z,w,h,d,u,v,skin,pivot,angle,0,parent);
   cube(x,y,z,w,h,d,ou,ov,skin,pivot,angle,outer,parent);
  };
  // Upper body is a hierarchy: the head and arms follow the torso at the hips.
  part(0,12,0,8,8,8,0,0,32,0,[0,8,0],-lean*.65,.5,upper);
  part(0,2,0,8,12,4,16,16,16,32,hip,0,.25,upper);
  const legL=ease('legL',crouch?-.45:jump?-.45*air:stride),legR=ease('legR',crouch?-.45:jump?.25*air:-stride);
  part(-2,-10,0,4,12,4,0,16,0,32,[-2,-4,0],legL,.25);
  part(2,-10,0,4,12,4,16,48,0,48,[2,-4,0],legR,.25);
  const armL=ease('armL',crouch?-.25:jump?-.65*air:hit?-attack:walk||run?-stride:idle);
  const armR=ease('armR',crouch?-.25:jump?-.65*air:walk||run?stride:-idle);
  part(-4-arm/2,2,0,arm,12,4,40,16,40,32,[-4,8,0],armL,.25,upper);
  part(4+arm/2,2,0,arm,12,4,32,48,48,48,[4,8,0],armR,.25,upper);
  if(this.elytra){
   // The folded Elytra hangs from the upper back; crouching spreads both wings.
   const wing=this.cape&&this.cape.naturalWidth?this.capeWings(this.cape):this.elytraImage;
   const spread=ease('wingSpread',crouch?.62:.10);
   const sweep=ease('wingSweep',crouch?.28:.08);
   for(const side of [-1,1]){
    const hinge=[side*1.5,8,-2.6];
    const wingParent=pt=>{
     const [x,y,z]=pt,dx=x-hinge[0],dy=y-hinge[1],a=side*spread;
     return upper([hinge[0]+dx*Math.cos(a)-dy*Math.sin(a),hinge[1]+dx*Math.sin(a)+dy*Math.cos(a),z]);
    };
    cube(side*4.5,-2,-3.7,10,20,2,22,0,wing,hinge,sweep,0,wingParent,side<0);
   }
  }else if(this.cape&&this.cape.naturalWidth){
   // The cape uses the standard 64x32 cape atlas and hinges at the shoulders.
   cube(0,0,-3,10,16,1,0,0,this.cape,[0,8,-2.5],.12+((walk||run)?Math.abs(stride)*.22:0),0,upper);
  }
  faces.sort((a,b)=>a.z-b.z);
  for(const {q,uv,tex,mirror,flipY} of faces){const [u,v,w,h]=uv;c.save();c.transform((q[1][0]-q[0][0])/w,(q[1][1]-q[0][1])/w,(q[3][0]-q[0][0])/h,(q[3][1]-q[0][1])/h,q[0][0],q[0][1]);if(mirror){c.translate(w,0);c.scale(-1,1);}if(flipY){c.translate(0,h);c.scale(1,-1);}c.drawImage(tex,u,v,w,h,0,0,w,h);c.restore();}
  this.frame=requestAnimationFrame(n=>this.draw(n));
 }
};