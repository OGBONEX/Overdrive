/* Local, dependency-free Minecraft skin renderer. */
window.OverdriveSkinViewer=class {
 constructor(canvas){
  this.canvas=canvas;this.ctx=canvas.getContext('2d');this.yaw=-0.35;this.pitch=0.12;this.zoom=1;this.model='wide';this.mode='idle';this.skin=null;this.cape=null;this.back=false;this.drag=null;
  canvas.style.touchAction='none';
  canvas.addEventListener('pointerdown',e=>{this.drag=[e.clientX,e.clientY];canvas.setPointerCapture(e.pointerId);});
  canvas.addEventListener('pointermove',e=>{if(!this.drag)return;this.yaw+=(e.clientX-this.drag[0])*.012;this.pitch=Math.max(-.7,Math.min(.7,this.pitch+(e.clientY-this.drag[1])*.008));this.drag=[e.clientX,e.clientY];});
  for(const ev of ['pointerup','pointercancel','lostpointercapture'])canvas.addEventListener(ev,()=>this.drag=null);
  canvas.addEventListener('wheel',e=>{e.preventDefault();this.zoom=Math.max(.65,Math.min(1.5,this.zoom-e.deltaY*.001));},{passive:false});
  this.skin=this.defaultSkin();this.frame=requestAnimationFrame(t=>this.draw(t));
 }
 defaultSkin(){
  const c=document.createElement('canvas');c.width=c.height=64;const g=c.getContext('2d');
  const rect=(x,y,w,h,col)=>{g.fillStyle=col;g.fillRect(x,y,w,h);};
  const box=(u,v,w,h,d,base,front)=>{rect(u+d,v,w,d,base);rect(u+d+w,v,w,d,base);rect(u,v+d,2*(w+d),h,base);if(front)front(u+d,v+d);};
  const skin='#ad795e',hair='#35261f',shirt='#20a9a7',pants='#45419a',boot='#53545a';
  box(0,0,8,8,8,skin,(x,y)=>{rect(x,y,8,2,hair);rect(x,y+2,1,2,hair);rect(x+7,y+2,1,2,hair);rect(x+1,y+4,2,1,'#e4e4d9');rect(x+5,y+4,2,1,'#e4e4d9');rect(x+2,y+4,1,1,'#41427a');rect(x+5,y+4,1,1,'#41427a');rect(x+3,y+6,2,1,'#714536');});
  rect(8,0,8,8,hair);rect(16,0,8,8,hair);rect(0,8,8,8,hair);rect(16,8,8,8,hair);rect(24,8,8,8,hair);
  box(16,16,8,12,4,shirt,(x,y)=>{rect(x+2,y,4,1,skin);rect(x+3,y+1,2,1,skin);rect(x+1,y+8,6,1,'#159494');});
  box(40,16,4,12,4,skin,(x,y)=>rect(x,y,4,5,shirt));rect(40,16,16,9,shirt);
  box(32,48,4,12,4,skin,(x,y)=>rect(x,y,4,5,shirt));rect(32,48,16,9,shirt);
  box(0,16,4,12,4,pants,(x,y)=>rect(x,y+10,4,2,boot));rect(0,26,16,2,boot);
  box(16,48,4,12,4,pants,(x,y)=>rect(x,y+10,4,2,boot));rect(16,58,16,2,boot);
  return c;
 }
 async loadSkin(src){if(!src){this.skin=this.defaultSkin();return;}this.skin=await this.load(src);}
 async loadCape(src){this.cape=src?await this.load(src):null;}
 load(src){return new Promise((resolve,reject)=>{const i=new Image();i.onload=()=>resolve(i);i.onerror=reject;i.src=src;});}
 reset(){this.yaw=-.35;this.pitch=.12;this.zoom=1;this.back=false;}
 draw(t){
  const c=this.ctx,w=this.canvas.width,h=this.canvas.height;c.clearRect(0,0,w,h);c.imageSmoothingEnabled=false;
  const yaw=this.yaw+(this.back?Math.PI:0),p=this.pitch,cy=Math.cos(yaw),sy=Math.sin(yaw),cp=Math.cos(p),sp=Math.sin(p),s=Math.min(w/23,h/37)*this.zoom;
  const project=([x,y,z])=>{let X=x*cy+z*sy,Z=-x*sy+z*cy;return [w/2+X*s,h/2-(y*cp-Z*sp)*s,y*sp+Z*cp];};
  const faces=[];const add=(verts,uv,tex)=>{const q=verts.map(project);const cross=(q[1][0]-q[0][0])*(q[3][1]-q[0][1])-(q[1][1]-q[0][1])*(q[3][0]-q[0][0]);if(cross>=0)return;faces.push({q,uv,tex,z:q.reduce((a,b)=>a+b[2],0)/4});};
  const cube=(x,y,z,w,h,d,u,v,tex)=>{
   const X=x-w/2,Y=y-h/2,Z=z-d/2,A=x+w/2,B=y+h/2,C=z+d/2;
   // Vertices run top-left, top-right, bottom-right, bottom-left as seen from outside.
   add([[X,B,C],[A,B,C],[A,Y,C],[X,Y,C]],[u+d,v+d,w,h],tex);
   add([[A,B,Z],[X,B,Z],[X,Y,Z],[A,Y,Z]],[u+2*d+w,v+d,w,h],tex);
   add([[X,B,Z],[X,B,C],[X,Y,C],[X,Y,Z]],[u,v+d,d,h],tex);
   add([[A,B,C],[A,B,Z],[A,Y,Z],[A,Y,C]],[u+d+w,v+d,d,h],tex);
   add([[X,B,Z],[A,B,Z],[A,B,C],[X,B,C]],[u+d,v,w,d],tex);
   add([[X,Y,C],[A,Y,C],[A,Y,Z],[X,Y,Z]],[u+d+w,v,w,d],tex);
  };
  const skin=this.skin,arm=this.model==='slim'?3:4,walk=this.mode==='walk'||this.mode==='run',swing=walk?Math.sin(t*(this.mode==='run'?.012:.006))*1.2:0;
  // Small vertical shifts preserve the skin's pixel layout while animating limbs.
  const part=(x,y,z,w,h,d,u,v,ou,ov)=>{cube(x,y,z,w,h,d,u,v,skin);cube(x,y,z,w+.5,h+.5,d+.5,ou,ov,skin);};
  part(0,12,0,8,8,8,0,0,32,0);part(0,2,0,8,12,4,16,16,16,32);
  part(-2,-10,swing,4,12,4,0,16,0,32);part(2,-10,-swing,4,12,4,16,48,0,48);
  part(-4-arm/2,2,-swing,arm,12,4,40,16,40,32);part(4+arm/2,2,swing,arm,12,4,32,48,48,48);
  if(this.cape)cube(0,1,-3,10,16,1,0,0,this.cape);
  faces.sort((a,b)=>a.z-b.z);
  for(const {q,uv,tex} of faces){if(!tex)continue;const [u,v,tw,th]=uv;if(tw<=0||th<=0)continue;
   c.save();c.transform((q[1][0]-q[0][0])/tw,(q[1][1]-q[0][1])/tw,(q[3][0]-q[0][0])/th,(q[3][1]-q[0][1])/th,q[0][0],q[0][1]);c.drawImage(tex,u,v,tw,th,0,0,tw,th);c.restore();
  }
  this.frame=requestAnimationFrame(t=>this.draw(t));
 }
};
