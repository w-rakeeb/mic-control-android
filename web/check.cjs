const { chromium } = require('playwright-core');
const { PNG } = require('pngjs');
const jsQR = require('jsqr');
const fs = require('node:fs');
const assert = require('node:assert/strict');
const path = require('node:path');
const {pathToFileURL} = require('node:url');

const root = path.resolve(__dirname, '../docs');
// A web-only recolor or reshaped logo should fail the showcase checks.
const launcher = fs.readFileSync(path.resolve(root,'../source/res/drawable/ic_app.xml'),'utf8');
const logo = fs.readFileSync(path.join(root,'assets/mic.svg'),'utf8');
for (const [android, svg] of [['pathData','d'], ['fillColor','fill'], ['strokeColor','stroke'], ['strokeWidth','stroke-width'], ['strokeLineCap','stroke-linecap']]) {
  const values = (text, key) => Array.from(text.matchAll(new RegExp('\\s'+key+'="([^"]+)"','g')), m=>m[1]);
  const expected = values(launcher,'android:'+android).map(value => value === '#00000000' ? 'none' : value);
  assert.deepEqual(values(logo,svg),expected,'Web icon differs from launcher '+android);
}
const release = 'https://github.com/w-rakeeb/mic-control-android/releases/';
const qr = PNG.sync.read(fs.readFileSync(path.join(root,'assets/download-qr.png')));
assert.equal(jsQR(qr.data,qr.width,qr.height).data, release+'tag/v1.7.2');
const output = path.resolve(__dirname,'../work/launch/verification');
fs.mkdirSync(output,{recursive:true});
const target = process.env.SITE_URL || pathToFileURL(path.join(root,'index.html')).href;
async function check() {
  const browser = await chromium.launch({executablePath:process.env.CHROME_PATH || 'C:/Program Files/Google/Chrome/Application/chrome.exe'});
  const errors = [];
  try {
    for (const width of [1440,768,390,320,1024,1920]) {
      const page = await browser.newPage({viewport:{width,height:width>800?900:840},reducedMotion:'reduce'});
      page.setDefaultTimeout(6000);
      page.on('pageerror', e=>errors.push(String(e)));
      page.on('response', r=>{if(r.status()>=400) errors.push(r.url())});
      await page.goto(target,{waitUntil:'load',timeout:35000});
      await page.evaluate(async()=>{await document.fonts.ready});
      assert.equal(await page.evaluate(()=>document.documentElement.scrollWidth),width);
      assert.equal(await page.locator('a.action').count(), 2);
      assert.equal(await page.locator('a.action').first().getAttribute('href'),release+'download/v1.7.2/Mic-Control-1.7.2.apk');
      if(width<741) {
        await page.locator('#nav-trigger').click();
        await page.locator('nav a[href="#controls"]').click();
        assert.equal(await page.locator('nav').isVisible(),false);
      } else {
        await page.locator('.scan').click();
        assert.ok(await page.locator('#qr-panel').isVisible());
        await page.keyboard.press('Escape');
        assert.equal(await page.locator('#qr-panel').isVisible(),false);
      }
      for(const key of await page.locator('.dial button').all()) {
        await key.locator('img').click();
        assert.equal(await key.getAttribute('aria-pressed'),'true');
        assert.equal(await page.locator('.readout h3').innerText(),await key.innerText());
      }
      for (const option of await page.locator('.options a').all()) {
        await option.click();
        const active = page.locator('.gallery a img:visible');
        assert.equal(await active.getAttribute('src'),await option.getAttribute('href'));
        await active.evaluate(i=>i.decode());
      }
      const gallery = await page.locator('.gallery').boundingBox();
      await page.locator('.gallery').click({position:{x:gallery.width*.895,y:gallery.height*.46}});
      await page.locator('.gallery a').click();
      assert.ok(await page.locator('#viewer').isVisible());
      await page.keyboard.press('ArrowRight');
      assert.equal(await page.locator('#viewer span').textContent(),'Floating button');
      await page.locator('[data-move="-1"]').click();
      assert.equal(await page.locator('#viewer span').textContent(),'Microphone');
      await page.locator('#viewer form button').click();
      for(const question of await page.locator('summary').all()){
        await question.click();
        await question.click();
      }
      await page.locator('details').first().evaluate(e=>e.open=true);
      await page.locator('[data-preview="custom"]').click();
      await page.locator('.dial [data-key="mic"]').click();
      await page.evaluate(()=>window.scrollTo(0,0));
      await page.screenshot({path:path.join(output,width+'.jpg'),quality:85,fullPage:true});
      console.log('PASS',width);
      await page.close();
    }
    assert.deepEqual(errors,[]);
    console.log('PASS QR, downloads, navigation, controls, gallery, dialogs, FAQ and overflow');
  } finally { await browser.close() }
}
check().catch(e=>{console.error(e);process.exitCode=1});
