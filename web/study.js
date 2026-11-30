'use strict';
(() => {
const root=document.getElementById('textbook-android');
let lesson, catalog, storageAvailable=true;
let state={step:0,show:false,writing:{}};
const esc=s=>String(s??'').replace(/[&<>"']/g,c=>({'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;',"'":'&#39;'}[c]));
const status=message=>root.querySelector('#tb-status').textContent=message;
function save(){try{localStorage.setItem('english-study:'+lesson.id,JSON.stringify(state));}catch(e){storageAvailable=false;status('기기 저장 공간이 부족해요. 작성 내용이 저장되지 않을 수 있어요.');}}
function restore(){state={step:0,show:false,writing:{}};try{const p=JSON.parse(localStorage.getItem('english-study:'+lesson.id)||'null');if(p){if(Number.isInteger(p.step)&&p.step>=0&&p.step<lesson.stages.length)state.step=p.step;state.show=!!p.show;if(p.writing&&typeof p.writing==='object')state.writing=p.writing;}}catch(e){status('이전 학습 기록을 읽지 못했어요. 새 학습으로 시작해요.');}}
function hints(item){return item.hints.map(h=>`<div class="tb-hint-pair"><span class="tb-word">${esc(h.en)}</span><small class="tb-gloss">${esc(h.ko)}</small></div>`).join('');}
function render(){
  const group=lesson.stages[state.step];
  root.querySelector('.tb-intro').hidden=state.step!==0;
  root.querySelector('.tb-pattern').hidden=state.step!==0;
  root.querySelector('.tb-ribbon b').textContent=lesson.unit||lesson.id.replace('lesson-','UNIT ');
  root.querySelector('.tb-ribbon span').textContent=lesson.pattern;
  root.querySelector('.tb-intro-copy h1').textContent=lesson.title;
  root.querySelector('.tb-intro-copy p').textContent=lesson.introduction||'';
  root.querySelector('#tb-pattern-copy').textContent=lesson.patternExample||lesson.pattern;
  document.getElementById('app-title').textContent=(lesson.unit||'강의')+' · '+lesson.title;
  root.querySelector('.tb-tabs').innerHTML=lesson.stages.map((stage,i)=>`<button type="button" data-step="${i}" aria-pressed="${i===state.step}">STEP ${i+1}</button>`).join('');
  root.querySelector('#tb-step-title').textContent='STEP '+(state.step+1);
  root.querySelector('#tb-source').textContent=group.sourceLabel||group.title;
  root.querySelector('#tb-instruction').textContent=group.instruction||'힌트 표현을 보며 영어 문장을 만들어 보세요.';
  root.querySelector('#tb-count').textContent=group.items.length+'문장';
  root.querySelector('#tb-show').textContent=state.show?'예시 문장 가리기':'예시 문장 보기';
  root.querySelector('#tb-next').textContent=state.step===lesson.stages.length-1?'STEP 1로 돌아가기':'STEP '+(state.step+2)+'로 이동';
  root.querySelector('.tb-footer span').textContent=(lesson.unit||'')+' · '+lesson.pattern;
  root.querySelector('#tb-rows').innerHTML=group.items.map((item,i)=>{
    const prompt=item.promptParts?.length===2?esc(item.promptParts[0])+' + <em>'+esc(item.promptParts[1])+'</em>':esc(item.ko);
    return (item.plus&&!group.items[i-1]?.plus?'<div class="tb-plus"><strong>plus</strong><span>주어진 어구를 활용해 문장을 만들어 보세요.</span></div>':'')+
      `<article class="tb-row"><div class="tb-row-head"><span class="tb-num">${i+1}</span><p class="tb-ko">${prompt}</p><div class="tb-hint">${hints(item)}</div></div><label class="tb-writing"><input type="text" autocomplete="off" spellcheck="false" autocapitalize="sentences" data-write="${esc(item.id)}" aria-label="${esc(item.ko)} 영어 문장 쓰기" placeholder="영어로 써보세요." value="${esc(state.writing[item.id]||'')}"></label><p class="tb-answer" ${state.show?'':'hidden'}>예시 · ${esc(item.en)}</p></article>`;
  }).join('');
}
function showLibrary(){document.getElementById('lesson-library').hidden=false;root.hidden=true;window.scrollTo(0,0);}
async function openLesson(id){
 try{
  if(!catalog.lessons.some(l=>l.id===id))throw Error('Unknown lesson');
  const response=await fetch('content/'+encodeURIComponent(id)+'.json');if(!response.ok)throw Error('Missing lesson');
  lesson=await response.json();restore();render();document.getElementById('lesson-library').hidden=true;root.hidden=false;
  try{localStorage.setItem('english-study:last-lesson',id);}catch(e){}
  window.scrollTo(0,0);
 }catch(e){console.error('Lesson load failed:',e);document.getElementById('library-status').textContent='강의를 불러오지 못했어요. 앱 업데이트 후 다시 시도해주세요.';showLibrary();}
}
root.addEventListener('click',e=>{
 const b=e.target.closest('button');if(!b)return;
 if(b.hasAttribute('data-step')){state.step=Number(b.dataset.step);state.show=false;}
 else if(b.id==='tb-show')state.show=!state.show;
 else if(b.id==='tb-next'){state.step=(state.step+1)%lesson.stages.length;state.show=false;}
 else return;
 render();save();if(b.id!=='tb-show')window.scrollTo(0,0);
});
root.addEventListener('input',e=>{if(e.target.dataset.write){state.writing[e.target.dataset.write]=e.target.value.slice(0,500);save();if(storageAvailable)status('작성한 문장이 기기에 저장됐어요.');}});
document.getElementById('app-library').addEventListener('click',showLibrary);
document.getElementById('app-update').addEventListener('click',()=>{
 if(window.NativeApp?.checkUpdate)window.NativeApp.checkUpdate();
 else document.getElementById('library-status').textContent='APK 앱에서 업데이트를 확인할 수 있어요.';
});
document.getElementById('lesson-list').addEventListener('click',e=>{const button=e.target.closest('[data-lesson]');if(button)openLesson(button.dataset.lesson);});
window.studyBack=()=>{if(!root.hidden){showLibrary();return true;}return false;};
async function init(){try{
 const response=await fetch('content/index.json');if(!response.ok)throw Error('Missing catalog');catalog=await response.json();
 document.getElementById('lesson-list').innerHTML=catalog.lessons.map(l=>`<button type="button" class="lesson-link" data-lesson="${esc(l.id)}"><strong>${esc(l.title)}</strong><span>${esc(l.pattern)}</span><small>${l.stages}단계 · ${l.items}문장</small></button>`).join('');
 document.getElementById('app-version').textContent='v'+(window.NativeApp?.appVersion?window.NativeApp.appVersion():'1.0.0');
 let last;try{last=localStorage.getItem('english-study:last-lesson');}catch(e){}
 await openLesson(catalog.lessons.some(l=>l.id===last)?last:catalog.lessons[0].id);
 }catch(e){document.getElementById('library-status').textContent='강의 목록을 불러오지 못했어요. 앱을 다시 시작해주세요.';showLibrary();}}
init();
})();
