// The GitHub banner uses the same device frame, type and capture files as the website.
const { chromium } = require('playwright-core');
const { pathToFileURL } = require('node:url');
const path = require('node:path');

const root = path.resolve(__dirname, '..');
const {density, exportArtwork, showcase} = require('./render.cjs');
async function draw() {
  const browser = await chromium.launch({
    executablePath: process.env.CHROME_PATH || 'C:/Program Files/Google/Chrome/Application/chrome.exe'
  });
  try {
    const page = await browser.newPage({viewport: {width:1280, height:670}, deviceScaleFactor:density, reducedMotion:'reduce'});
    await page.goto(pathToFileURL(path.join(root,'docs/index.html')).href);
    await page.addStyleTag({content:`
      body{background:#f4f8ff;color:#101c33;position:relative;width:1280px;height:670px;overflow:hidden}
      .field{position:absolute;inset:0 0 0 34%;background:#a8c8ff;clip-path:ellipse(77% 104% at 90% 48%)}
      .trace{position:absolute;inset:0;width:100%;height:100%}
      .copy{position:absolute;left:74px;top:67px}
      .word{display:flex;align-items:center;gap:14px;font-size:36px;line-height:1;font-weight:690;letter-spacing:-.052em}
      .word img{width:50px}
      .heading{margin:94px 0 48px;font-size:83px;line-height:.99;font-weight:680;letter-spacing:-.058em}
      .sub{font-size:32px;letter-spacing:-.035em;line-height:1.24;font-weight:460}
      .handset{width:277px;position:absolute}
      .handset:before{content:"";position:absolute;inset:1% 2%;border-radius:15%/7%;z-index:-1;box-shadow:1px 4px 4px #081c4345,6px 22px 17px #132a5138}
      .back{top:60px;right:65px;width:263px;transform:rotate(6deg)}
      .front{top:43px;left:619px;transform:rotate(-6deg)}
    `});
    await page.evaluate(async()=>{
      document.body.innerHTML=`
        <div class="field"></div>
        <svg class="trace" viewBox="0 0 1280 670" fill="none" aria-hidden="true">
          <defs><clipPath id="arc"><ellipse cx="1195" cy="322" rx="649" ry="697"/></clipPath></defs>
          <g clip-path="url(#arc)" stroke="#dfedff" stroke-width="1.7"></g>
        </svg>
        <div class="copy">
          <div class="word"><img src="assets/mic.svg" alt="">Mic Control</div>
          <div class="heading">Tap to mute.<br>Hold to talk.</div>
          <div class="sub">Double tap to unmute.<br>New in 1.8.0 for Android 12+.</div>
        </div>
        <div class="device handset back"><img src="screenshots/protection.png" alt=""></div>
        <div class="device handset front"><img src="screenshots/home.png" alt=""></div>`;
      const group=document.querySelector('.trace g');
      for(let i=0;i<26;i++){
        const y=i*6;
        const line=document.createElementNS('http://www.w3.org/2000/svg','path');
        line.setAttribute('d',`M475 ${388+y} C610 ${404-y} 755 ${52+y} 964 ${322+y} S1130 ${515-y} 1310 ${209+y*.95}`);
        group.appendChild(line);
      }
      await document.fonts.ready;
      await Promise.all(Array.from(document.images, image=>image.decode()));
    });
    await exportArtwork(page, 'mic-control', page.viewportSize(), showcase);
    if (process.env.PREVIEW_PATH) {
      await page.screenshot({path:process.env.PREVIEW_PATH,scale:'css'});
    }
  } finally {await browser.close()}
}
draw().catch(error=>{console.error(error);process.exitCode=1});
