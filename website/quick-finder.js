/* Homepage quick finder: links remain usable without JavaScript. */
(() => {
 const root=document.querySelector('#quick-finder'); if(!root)return;
 const input=root.querySelector('input'),links=[...root.querySelectorAll('a')],status=root.querySelector('[role=status]'),clear=root.querySelector('button');
 function filter(){
  const words=input.value.toLocaleLowerCase().trim().split(/\s+/).filter(Boolean);
  let count=0;
  for(const link of links){
   const haystack=(link.textContent+' '+link.getAttribute('href')).toLocaleLowerCase();
   const match=words.every(word=>haystack.includes(word));
   link.hidden=!match;if(match)count++;
  }
  status.textContent=words.length?(count?count+' matching destination'+(count===1?'':'s'):'No matches. Try a different word.'):'';
  clear.hidden=!words.length;
 }
 input.addEventListener('input',filter);
 clear.addEventListener('click',()=>{input.value='';filter();input.focus();});
 input.addEventListener('keydown',e=>{if(e.key==='Escape'){input.value='';filter();}});
 document.addEventListener('keydown',e=>{if(e.key==='/'&&!e.ctrlKey&&!e.metaKey&&!e.altKey&&!/input|textarea|select/i.test(document.activeElement?.tagName||'')){e.preventDefault();input.focus();}});
 filter();
})();