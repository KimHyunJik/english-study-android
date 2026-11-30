import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';
const root=path.resolve(path.dirname(fileURLToPath(import.meta.url)),'..');
const output=path.join(root,'app/src/main/assets');
const files=fs.readdirSync(path.join(root,'content')).filter(f=>/^lesson-[a-z0-9-]+\.json$/.test(f)).sort();
const ids=new Set();
const lessons=files.map(file=>{
  const lesson=JSON.parse(fs.readFileSync(path.join(root,'content',file),'utf8'));
  if(!/^lesson-[a-z0-9-]+$/.test(lesson.id)||ids.has(lesson.id)||file!==lesson.id+'.json')throw Error('Invalid lesson ID: '+file);
  ids.add(lesson.id);
  if(!lesson.title||!lesson.pattern||!Array.isArray(lesson.stages)||!lesson.stages.length)throw Error('Invalid lesson: '+file);
  const itemIds=new Set();
  for(const stage of lesson.stages){
    if(!stage.id||!stage.title||!stage.items?.length)throw Error('Empty lesson stage');
    for(const item of stage.items){
      if(!item.id||itemIds.has(item.id)||!item.ko||!item.en||!item.hints?.length||item.hints.some(h=>!h.en||!h.ko))throw Error('Invalid item '+item.id);
      itemIds.add(item.id);
    }
  }
  return {id:lesson.id,title:lesson.title,pattern:lesson.pattern,stages:lesson.stages.length,items:itemIds.size};
});
if(!lessons.length)throw Error('No lessons');
fs.mkdirSync(output,{recursive:true});
fs.cpSync(path.join(root,'web'),output,{recursive:true});
fs.mkdirSync(path.join(output,'content'),{recursive:true});
for(const file of files)fs.copyFileSync(path.join(root,'content',file),path.join(output,'content',file));
fs.writeFileSync(path.join(output,'content/index.json'),JSON.stringify({version:1,lessons},null,2)+'\n');
console.log(`Prepared ${lessons.length} lesson(s), ${lessons.reduce((n,l)=>n+l.items,0)} items.`);
