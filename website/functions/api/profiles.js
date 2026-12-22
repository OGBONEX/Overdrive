// Public, unverified cosmetic profiles. Requires a PROFILES KV binding.
export async function onRequest({request,env}) {
 const reply=(data,status=200)=>new Response(JSON.stringify(data),{status,headers:{'Content-Type':'application/json','Cache-Control':'no-store'}});
 if(!env.PROFILES)return reply({error:'Shared profile storage is not configured.'},503);
 const url=new URL(request.url);
 const validName=n=>typeof n==='string'&&/^[A-Za-z0-9_]{3,16}$/.test(n);
 if(request.method==='GET'){
  const name=url.searchParams.get('name');
  if(!validName(name))return reply({error:'Enter a valid Minecraft name.'},400);
  const data=await env.PROFILES.get('profile:'+name.toLowerCase(),'json');
  return data?reply(data):reply({error:'Profile not found.'},404);
 }
 if(request.method==='POST'){
  let data;try{data=await request.json();}catch{return reply({error:'Invalid profile.'},400);}
  if(!validName(data.name))return reply({error:'Use 3–16 letters, numbers or underscores.'},400);
  const png=s=>typeof s==='string'&&(s===''||(s.length<1500000&&s.startsWith('data:image/png;base64,')));
  if(!png(data.skin)||!png(data.cape))return reply({error:'Invalid skin or cape.'},400);
  const profile={name:data.name,skin:data.skin,cape:data.cape,model:data.model==='slim'?'slim':'wide',wearCape:data.wearCape!==false};
  await env.PROFILES.put('profile:'+data.name.toLowerCase(),JSON.stringify(profile));
  return reply(profile);
 }
 return reply({error:'Method not allowed.'},405);
}