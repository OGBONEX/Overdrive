(()=>{
const $=s=>document.querySelector(s),dialog=$('#settings-dialog');
$('#settings-open').onclick=()=>dialog.showModal();
$('#settings-close').onclick=()=>dialog.close();
$('#open-cosmetics').onclick=()=>{dialog.showModal();$('#settings-minecraft').click();};
$('#edit-account-name').onclick=()=>{dialog.showModal();$('#settings-minecraft').click();$('#mc-name').focus();};
$('#security-session').textContent='No sign-in required.';
$('#security-login').hidden=true;$('#security-logout').hidden=true;
$('#settings-login').hidden=true;$('#username-form').hidden=true;
$('#account-panel>p').textContent='Customize your local Minecraft profile without an account.';
$('#settings-account').onclick=()=>{$('#account-panel').hidden=false;$('#minecraft-panel').hidden=true;};
if(document.body.hasAttribute('data-open-settings')||new URLSearchParams(location.search).has('settings'))dialog.showModal();
})();