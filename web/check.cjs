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
for (const [file, width, height] of [
  ['../showcase/mic-control.png',5120,2680], ['../showcase/mic.png',1536,1536],
  ['images/cover.png',4800,2520], ['images/share.png',2400,1260],
  ['images/options-art.png',4800,3600], ['images/shortcuts.png',4800,2200],
  ['assets/mic-192.png',192,192], ['assets/mic-48.png',48,48]
]) {
  const png = fs.readFileSync(path.join(root,file));
  assert.deepEqual([png.readUInt32BE(16),png.readUInt32BE(20)], [width,height], file);
  if (width === height) {
    const {data} = PNG.sync.read(png);
    const pixel = (x,y) => data.readUInt32BE(4 * (width * y + x));
    assert.equal(pixel(0,0) & 255,0,'Transparent corners');
    assert.equal(pixel(width/8,height/2),0x212429ff,'Graphite tile');
    assert.equal(pixel(width/2,height/3),0xeeeff2ff,'Launcher microphone');
  }
}
const release = 'https://github.com/w-rakeeb/mic-control-android/releases/';
const qr = PNG.sync.read(fs.readFileSync(path.join(root,'assets/download-qr.png')));
assert.equal(jsQR(qr.data,qr.width,qr.height).data, release+'tag/v1.8.0');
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
      assert.equal(await page.locator('a.action').first().getAttribute('href'),release+'download/v1.8.0/Mic-Control-1.8.0.apk');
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
      const button = page.locator('.demo-panel button');
      const state = page.locator('.demo-panel strong');
      await button.click();
      assert.equal(await state.innerText(), 'Muted');
      await button.click();
      assert.equal(await state.innerText(), 'Muted');
      if(width===1440) {
        await page.waitForFunction(()=>document.querySelector('.demo-panel button').textContent==='Double tap to unmute');
        await button.click();
        assert.equal(await state.innerText(), 'Muted');
      }
      await page.waitForTimeout(150);
      await button.click();
      assert.equal(await state.innerText(), 'Unmuted');
      await page.locator('.protection a').click();
      assert.equal(await page.locator('.gallery a').getAttribute('href').then(url=>url.endsWith('/screenshots/protection.png')),true);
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
        assert.deepEqual(await active.evaluate(i=>[i.naturalWidth,i.naturalHeight]), [1272,2772]);
        const source = await active.evaluate(i=>i.src);
        assert.deepEqual(await page.locator('#viewer a').evaluateAll(links=>links.map(a=>a.href)),[source,source]);
      }
      const gallery = await page.locator('.gallery').boundingBox();
      await page.locator('.gallery').click({position:{x:gallery.width*.895,y:gallery.height*.46}});
      await page.locator('.gallery a').click();
      assert.ok(await page.locator('#viewer').isVisible());
      const full = page.locator('#viewer .full-size');
      assert.ok(await full.isVisible());
      if (width === 1440) {
        const [original] = await Promise.all([page.waitForEvent('popup'), full.click()]);
        await original.waitForLoadState('load');
        assert.ok(original.url().endsWith('/screenshots/home.png'));
        await original.close();
        await page.bringToFront();
      }
      await page.keyboard.press('ArrowRight');
      assert.equal(await page.locator('#viewer span').textContent(),'Mute protection');
      await page.locator('[data-move="-1"]').click();
      assert.equal(await page.locator('#viewer span').textContent(),'Microphone');
      await page.locator('#viewer form button').click();
      for(const question of await page.locator('summary').all()){
        await question.click();
        await question.click();
      }
      await page.locator('details').first().evaluate(e=>e.open=true);
      await page.locator('[data-preview="protection"]').click();
      await page.locator('.dial [data-key="mic"]').click();
      await page.evaluate(()=>window.scrollTo(0,0));
      await page.screenshot({path:path.join(output,width+'.jpg'),quality:85,fullPage:true});
      console.log('PASS',width);
      await page.close();
    }
    assert.deepEqual(errors,[]);
    console.log('PASS high-resolution artwork, launcher colors, full-size previews, QR, downloads, navigation, controls, gallery, dialogs, FAQ and overflow');
  } finally { await browser.close() }
}
check().catch(e=>{console.error(e);process.exitCode=1});
