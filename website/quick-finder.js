/* Homepage quick finder: all destinations work without JavaScript. */
(() => {
 const root=document.querySelector('#quick-finder'); if(!root)return;
 const input=root.querySelector('input'), links=[...root.querySelectorAll('a')], status=root.querySelector('[role=status]'), clear=root.querySelector('button');
 function filter(){
  const words=input.value.toLowerCase().trim().split(/\s+/).filter(Boolean);
  let count=0;
  for(const link of links){const match=words.every(w=>link.textContent.toLowerCase().includes(w));link.hidden=!match;if(match)count++;}
  status.textContent=words.length?(count?count+' matching links':'No matches. Try another search.'):'';
  clear.hidden=!words.length;
 }
 input.addEventListener('input',filter);
 clear.addEventListener('click',()=>{input.value='';filter();input.focus();});
 input.addEventListener('keydown',e=>{if(e.key==='Escape'){input.value='';filter();}});
 filter();
})();
