const json=(data,status=200)=>Response.json(data,{status,headers:{'Cache-Control':'no-store'}});
const types=['image/png','image/jpeg','image/webp','video/mp4','video/webm'];
const fields=['title','os','launcher','minecraft','loader','frequency','description','steps','expected','error'];
function ready(e){return e.TICKETS_DB&&e.TICKET_FILES;}
async function staff(request,e,aud=e.ACCESS_AUD){
 const token=request.headers.get('Cf-Access-Jwt-Assertion');
 if(!token||!e.ACCESS_TEAM_DOMAIN||!aud)return null;
 try{
 const [h,p,s]=token.split('.');const decode=x=>Uint8Array.from(atob(x.replace(/-/g,'+').replace(/_/g,'/')),c=>c.charCodeAt(0));
 const parse=x=>JSON.parse(new TextDecoder().decode(decode(x)));
 const header=parse(h),claims=parse(p),issuer='https://'+e.ACCESS_TEAM_DOMAIN;
 if(header.alg!=='RS256'||claims.iss!==issuer||!([claims.aud].flat().includes(aud))||!claims.exp||claims.exp*1000<=Date.now()||(claims.nbf&&claims.nbf*1000>Date.now()))return false;
 const keys=await fetch(issuer+'/cdn-cgi/access/certs');if(!keys.ok)return false;
 const jwk=(await keys.json()).keys.find(k=>k.kid===header.kid);if(!jwk)return false;
 const key=await crypto.subtle.importKey('jwk',jwk,{name:'RSASSA-PKCS1-v1_5',hash:'SHA-256'},false,['verify']);
 if(!await crypto.subtle.verify('RSASSA-PKCS1-v1_5',key,decode(s),new TextEncoder().encode(h+'.'+p)))return false;
 return typeof claims.email==='string' ? claims.email.trim().toLowerCase() : null;
 }catch{return false;}
}
export async function onRequest({request,env:e}){
 const url=new URL(request.url),path=url.pathname;
 // Shared cosmetic profiles. Names are OverDrive aliases, not verified Minecraft identities.
 if(path==='/api/account/cosmetics'&&['GET','POST'].includes(request.method)){
  if(!e.TICKETS_DB||!e.ACCOUNT_ACCESS_AUD)return json({error:'Account service not configured.'},503);
  const email=await staff(request,e,e.ACCOUNT_ACCESS_AUD);
  if(!email)return json({error:'Sign in required.'},401);
  try{
   if(request.method==='GET'){
    const row=await e.TICKETS_DB.prepare('SELECT minecraft_name,skin,cape,model FROM minecraft_cosmetics WHERE email=?').bind(email).first();
    return json(row?{name:row.minecraft_name,skin:row.skin||'',cape:row.cape||'',model:row.model}:{name:'',skin:'',cape:'',model:'wide'});
   }
   if(request.headers.get('Origin')!==url.origin)return json({error:'Invalid origin.'},403);
   if(Number(request.headers.get('Content-Length')||0)>3000000)return json({error:'Profile too large.'},413);
   const body=await request.json(),name=String(body.name||'').trim(),model=body.model==='slim'?'slim':'wide';
   if(!/^[A-Za-z0-9_]{3,16}$/.test(name))return json({error:'Use a Minecraft name of 3 to 16 letters, numbers or underscores.'},400);
   function valid(data,kind){
    if(data==='')return true;
    if(typeof data!=='string'||data.length>1400000||!data.startsWith('data:image/png;base64,'))return false;
    try{const raw=atob(data.slice(22));if(raw.length<33||raw.length>1048576||raw.slice(0,8)!=='\x89PNG\r\n\x1a\n'||raw.slice(12,16)!=='IHDR')return false;
     const u32=i=>((raw.charCodeAt(i)<<24)>>>0)+(raw.charCodeAt(i+1)<<16)+(raw.charCodeAt(i+2)<<8)+raw.charCodeAt(i+3);
     return u32(16)===64&&u32(20)===(kind==='skin'?64:32);
    }catch{return false;}
   }
   if(!valid(body.skin,'skin')||!valid(body.cape,'cape'))return json({error:'Invalid skin or cape PNG.'},400);
   await e.TICKETS_DB.prepare('INSERT INTO minecraft_cosmetics(email,minecraft_name,skin,cape,model) VALUES(?,?,?,?,?) ON CONFLICT(email) DO UPDATE SET minecraft_name=excluded.minecraft_name,skin=excluded.skin,cape=excluded.cape,model=excluded.model').bind(email,name,body.skin,body.cape,model).run();
   return json({ok:true,name});
  }catch(err){if(String(err).includes('UNIQUE constraint failed'))return json({error:'That Minecraft name is already claimed on OverDrive.'},409);return json({error:'Could not access shared cosmetics. Check database setup.'},503);}
 }
 if(path.startsWith('/api/cosmetics/')&&request.method==='GET'){
  const name=path.slice('/api/cosmetics/'.length);
  if(!/^[A-Za-z0-9_]{3,16}$/.test(name))return json({error:'Invalid name.'},400);
  if(!e.TICKETS_DB)return json({error:'Cosmetics service unavailable.'},503);
  try{
   const row=await e.TICKETS_DB.prepare('SELECT minecraft_name,skin,cape,model FROM minecraft_cosmetics WHERE minecraft_name=? COLLATE NOCASE').bind(name).first();
   if(!row)return json({error:'Profile not found.'},404);
   return json({name:row.minecraft_name,skin:row.skin||'',cape:row.cape||'',model:row.model});
  }catch{return json({error:'Cosmetics service unavailable.'},503);}
 }
 if(path==='/api/account'&&request.method==='GET'){
 if(!e.TICKETS_DB||!e.ACCOUNT_ACCESS_AUD)return json({error:'Account service not configured.'},503);
 const email=await staff(request,e,e.ACCOUNT_ACCESS_AUD);
 if(!email)return json({error:'Sign in required.'},401);
 try{
 await e.TICKETS_DB.prepare('INSERT INTO website_accounts(email,created) VALUES(?,?) ON CONFLICT(email) DO NOTHING').bind(email,new Date().toISOString()).run();
 const owners=(e.OWNER_EMAILS||'').split(',').map(x=>x.trim().toLowerCase());
 const member=await e.TICKETS_DB.prepare('SELECT role FROM staff_roles WHERE email=?').bind(email).first();
 const profile=await e.TICKETS_DB.prepare('SELECT username FROM account_usernames WHERE email=?').bind(email).first();
 return json({email,username:profile?.username||'',role:owners.includes(email)?'owner':member?.role||'member'});
 }catch{return json({error:'Account service unavailable.'},503);}
 }
 if(path==='/api/account/username'&&request.method==='POST'){
 if(request.headers.get('Origin')!==url.origin)return json({error:'Invalid origin.'},403);
 if(!e.TICKETS_DB||!e.ACCOUNT_ACCESS_AUD)return json({error:'Account service not configured.'},503);
 const email=await staff(request,e,e.ACCOUNT_ACCESS_AUD);
 if(!email)return json({error:'Sign in required.'},401);
 let body;try{body=await request.json();}catch{return json({error:'Invalid request.'},400);}
 const username=typeof body.username==='string'?body.username.trim():'';
 if(!/^[A-Za-z0-9_]{3,20}$/.test(username))return json({error:'Use 3 to 20 letters, numbers or underscores.'},400);
 try{
 await e.TICKETS_DB.prepare('INSERT INTO website_accounts(email,created) VALUES(?,?) ON CONFLICT(email) DO NOTHING').bind(email,new Date().toISOString()).run();
 await e.TICKETS_DB.prepare('INSERT INTO account_usernames(email,username) VALUES(?,?) ON CONFLICT(email) DO UPDATE SET username=excluded.username').bind(email,username).run();
 return json({username});
 }catch(err){if(String(err).includes('UNIQUE constraint failed'))return json({error:'That username is already taken.'},409);return json({error:'Could not save username.'},503);}
 }
 if(!ready(e))return json({error:'Ticket service is not configured yet.'},503);
 try{
 if(path==='/api/tickets'&&request.method==='POST'){
 if(request.headers.get('Origin')!==url.origin)return json({error:'Invalid origin.'},403);
 if(Number(request.headers.get('Content-Length')||0)>32*1024*1024)return json({error:'Report too large.'},413);
 const form=await request.formData(),data={};
 for(const k of fields){const v=form.get(k);data[k]=typeof v==='string'?v.trim():'';if(data[k].length>4000)return json({error:'Field too long.'},400);}
 if(['title','os','launcher','minecraft','frequency','description'].some(k=>!data[k]))return json({error:'Complete the required fields.'},400);
 const files=form.getAll('attachments').filter(f=>f instanceof File&&f.size);
 if(files.length>3||files.some(f=>f.size>10485760||!types.includes(f.type)))return json({error:'Invalid attachments.'},400);
 const id=crypto.randomUUID(),attachments=[];
 try{
 for(const f of files){const key=id+'/'+crypto.randomUUID();await e.TICKET_FILES.put(key,f.stream(),{httpMetadata:{contentType:f.type}});attachments.push({key,name:f.name.slice(0,200),type:f.type,size:f.size});}
 await e.TICKETS_DB.prepare('INSERT INTO tickets (id,created,status,report,attachments) VALUES (?,?,?,?,?)').bind(id,new Date().toISOString(),'open',JSON.stringify(data),JSON.stringify(attachments)).run();
 }catch(err){for(const a of attachments)await e.TICKET_FILES.delete(a.key);throw err;}
 return json({id},201);
 }
 if(path.startsWith('/api/staff/')){
 const email=await staff(request,e);
 const owners=(e.OWNER_EMAILS||'').split(',').map(x=>x.trim().toLowerCase()).filter(Boolean);
 const owner=!!email&&owners.includes(email);
 const member=email?await e.TICKETS_DB.prepare('SELECT role FROM staff_roles WHERE email=?').bind(email).first():null;
 const role=owner?'owner':member?.role;
 if(!role)return json({error:'Staff access required.'},403);
 if(path==='/api/staff/me'&&request.method==='GET')return json({email,role});
 if(path==='/api/staff/roles'&&request.method==='GET'){
 if(!owner)return json({error:'Owner access required.'},403);
 const rows=await e.TICKETS_DB.prepare('SELECT email,role FROM staff_roles ORDER BY email').all();
 return json({members:rows.results,owners});
 }
 if(path==='/api/staff/roles'&&request.method==='POST'){
 if(!owner||request.headers.get('Origin')!==url.origin)return json({error:'Owner access required.'},403);
 const body=await request.json();const target=String(body.email||'').trim().toLowerCase(),role=body.role;
 if(target.length>254||!/^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$/.test(target)||owners.includes(target)||!['admin','moderator','developer','remove'].includes(role))return json({error:'Invalid email or role. Owners are managed in settings.'},400);
 if(role==='remove')await e.TICKETS_DB.prepare('DELETE FROM staff_roles WHERE email=?').bind(target).run();
 else await e.TICKETS_DB.prepare('INSERT INTO staff_roles(email,role) VALUES(?,?) ON CONFLICT(email) DO UPDATE SET role=excluded.role').bind(target,role).run();
 return json({ok:true});
 }
 if(path==='/api/staff/tickets'&&request.method==='GET'){
 const rows=await e.TICKETS_DB.prepare('SELECT * FROM tickets ORDER BY created DESC LIMIT 200').all();
 return json({tickets:rows.results.map(r=>({...r,report:JSON.parse(r.report),attachments:JSON.parse(r.attachments)}))});
 }
 if(path==='/api/staff/status'&&request.method==='POST'){
 if(request.headers.get('Origin')!==url.origin)return json({error:'Invalid origin.'},403);
 const {id,status}=await request.json();if(!['open','in progress','closed'].includes(status))return json({error:'Invalid status.'},400);
 await e.TICKETS_DB.prepare('UPDATE tickets SET status=? WHERE id=?').bind(status,id).run();return json({ok:true});
 }
 if(path==='/api/staff/attachment'&&request.method==='GET'){
 const id=url.searchParams.get('id'),key=url.searchParams.get('key');
 const row=await e.TICKETS_DB.prepare('SELECT attachments FROM tickets WHERE id=?').bind(id).first();
 if(!row)return json({error:'Not found.'},404);
 const a=JSON.parse(row.attachments).find(x=>x.key===key);if(!a)return json({error:'Not found.'},404);
 const obj=await e.TICKET_FILES.get(a.key);if(!obj)return json({error:'Not found.'},404);
 return new Response(obj.body,{headers:{'Content-Type':a.type,'Cache-Control':'no-store','X-Content-Type-Options':'nosniff','Content-Disposition':'attachment'}});
 }
 }
 return json({error:'Not found.'},404);
 }catch{return json({error:'Ticket service unavailable. Please try again later.'},500);}
}