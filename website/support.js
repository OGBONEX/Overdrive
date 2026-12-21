(() => {
const form=document.getElementById('report-form');if(!form)return;
const preview=document.getElementById('report-preview'),link=document.getElementById('report-link');
form.addEventListener('input',()=>{preview.hidden=true;link.hidden=true;link.removeAttribute('href');});
form.addEventListener('submit',e=>{
 e.preventDefault();
 const val=id=>document.getElementById(id).value.trim();
 const body='## Environment\n- OS: '+val('report-os')+'\n- Launcher: '+(val('report-version')||'Not specified')+'\n- Minecraft: '+(val('report-mc')||'Not specified')+'\n\n## Steps and error\n'+(val('report-steps')||'Please add details')+'\n\n## Logs\nAttach relevant redacted logs if available.';
 preview.textContent=body;preview.hidden=false;
 link.href='https://github.com/OGBONEX/Overdrive/issues/new?title='+encodeURIComponent('Bug: ')+ '&body='+encodeURIComponent(body);
 link.hidden=false;
});
})();