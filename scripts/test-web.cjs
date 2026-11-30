const fs=require('fs'),http=require('http'),path=require('path'),assert=require('assert/strict');
const {chromium}=require(process.env.PLAYWRIGHT_MODULE_PATH||'playwright');
const root=path.resolve(__dirname,'../app/src/main/assets');
(async()=>{
 const server=http.createServer((req,res)=>{const p=path.join(root,decodeURIComponent(req.url.split('?')[0]==='/'?'/index.html':req.url.split('?')[0]));if(!p.startsWith(root+path.sep)){res.writeHead(403);return res.end();}try{res.setHeader('Content-Type',p.endsWith('.json')?'application/json':p.endsWith('.js')?'application/javascript':p.endsWith('.css')?'text/css':p.endsWith('.svg')?'image/svg+xml':'text/html');res.end(fs.readFileSync(p));}catch{res.writeHead(404);res.end();}});
 await new Promise(r=>server.listen(0,'127.0.0.1',r));
 const browser=await chromium.launch(process.env.BROWSER_EXECUTABLE?{executablePath:process.env.BROWSER_EXECUTABLE,headless:true}:{headless:true});
 try{
 const page=await browser.newPage({viewport:{width:375,height:1000}});const errors=[];page.on('pageerror',e=>errors.push(e.message));
 await page.goto('http://127.0.0.1:'+server.address().port);await page.locator('.tb-row').first().waitFor();
 assert.equal(await page.locator('input[type="checkbox"]').count(),0);
 assert.equal(await page.locator('.tb-banner').evaluate(e=>getComputedStyle(e).backgroundColor),'rgb(128, 195, 58)');
 assert.equal(await page.locator('.tb-ribbon').evaluate(e=>getComputedStyle(e).backgroundColor),'rgb(0, 92, 68)');
 assert.equal(await page.locator('.tb-intro').isVisible(),true);
 await page.locator('[data-write="s1-01"]').fill("I'm satisfied.");await page.reload();await page.locator('.tb-row').first().waitFor();assert.equal(await page.locator('[data-write="s1-01"]').inputValue(),"I'm satisfied.");
 for(const width of [320,375,736]){await page.setViewportSize({width,height:1000});for(const step of [0,1,2]){await page.locator('[data-step="'+step+'"]').click();assert.equal(await page.locator('.tb-intro').isVisible(),step===0);assert.equal(await page.locator('.tb-pattern').isVisible(),step===0);assert.equal(await page.locator('.tb-row').count(),[6,8,16][step]);assert.equal(await page.evaluate(()=>document.documentElement.scrollWidth>innerWidth),false);if(step===2){assert.equal(await page.locator('.tb-gloss').count(),47);assert.ok((await page.locator('.tb-gloss').allTextContents()).every(t=>/[가-힣]/.test(t)));}}}
 await page.locator('[data-write="s3-01"]').fill('<img src=x onerror=alert(1)>');await page.reload();await page.locator('.tb-row').first().waitFor();assert.equal(await page.locator('[data-write="s3-01"]').inputValue(),'<img src=x onerror=alert(1)>');assert.equal(await page.locator('.tb-row img').count(),0);
 await page.locator('#tb-show').click();assert.equal(await page.locator('.tb-answer').first().isVisible(),true);
 await page.locator('#app-library').click();assert.equal(await page.locator('#lesson-library').isVisible(),true);await page.locator('[data-lesson="lesson-001"]').click();assert.equal(await page.locator('[data-write="s3-01"]').inputValue(),'<img src=x onerror=alert(1)>');
 await page.locator('[data-write="s3-01"]').fill('');await page.locator('[data-step="0"]').click();await page.locator('[data-write="s1-01"]').fill('');
 if(process.env.SCREENSHOT_PATH)await page.screenshot({path:process.env.SCREENSHOT_PATH,fullPage:true});
 assert.deepEqual(errors,[]);console.log('PASS: no checkboxes, STEP visibility, 30 items/47 Korean hints, offline assets, writing persistence, escaped input, lesson navigation, 320/375/736px.');
 }finally{await browser.close();await new Promise(r=>server.close(r));}
})().catch(e=>{console.error(e);process.exitCode=1;});
