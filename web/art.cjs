// Render the release artwork from the exact Android screenshots and vector paths.
const path = require('node:path');
const fs = require('node:fs');
const {pathToFileURL} = require('node:url');
const {chromium} = require('playwright-core');
const QR = require('qrcode');
const docs = path.resolve(__dirname,'../docs');
const write = (name, data) => fs.writeFileSync(path.join(docs, name),data);
// Reuse the Android launcher's exact path geometry, paint and viewport on the web.
const icon = fs.readFileSync(path.resolve(__dirname,'../source/res/drawable/ic_app.xml'),'utf8');
const attr = (xml, name) => xml.match(new RegExp('android:'+name+'="([^"]+)"'))?.[1];
const layers = Array.from(icon.matchAll(/<path\s[^>]+>/g), ([xml]) => {
  const fill = attr(xml,'fillColor');
  const stroke = attr(xml,'strokeColor');
  const paint = stroke ? ' stroke="'+stroke+'" stroke-width="'+attr(xml,'strokeWidth')+'" stroke-linecap="'+attr(xml,'strokeLineCap')+'"' : '';
  return '  <path fill="'+(fill === '#00000000' ? 'none' : fill)+'"'+paint+' d="'+attr(xml,'pathData')+'"/>';
});
const viewBox = '0 0 '+attr(icon,'viewportWidth')+' '+attr(icon,'viewportHeight');
write('assets/mic.svg', ['<svg xmlns="http://www.w3.org/2000/svg" viewBox="'+viewBox+'">', ...layers, '</svg>', ''].join('\n'));

const actions = ['mic','mic_block','lock','touch','hide','exit'];
for(const key of actions) {
  const xml = fs.readFileSync(path.resolve(__dirname,'../source/res/drawable/menu_'+key+'.xml'),'utf8');
  const d = xml.match(/android:pathData="([^"]+)"/)[1];
  write('assets/'+key+'-key.svg', '<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 24 24"><path fill="'+(key==='exit'?'#ffb7b3':'#f3f4f6')+'" fill-rule="evenodd" d="'+d+'"/></svg>\n');
}
// A stack of offset oscillations forms the two lobes of the signal around the handset.
const lines = [];
for(let i=0;i<72;i++) {
  const t=i/71;
  const y=n=>Math.round(n);
  const d=[
    'M 0 395',
    'C 166 '+y(395+t*20)+' 202 '+y(361-275*t)+' 345 '+y(362-186*t),
    'S 476 '+y(533+t*229)+' 660 '+y(433+184*t),
    'S 833 '+y(-65+255*t)+' 957 '+y(112+228*t),
    'S 1090 '+y(507-181*t)+' 1200 '+y(388-54*t)
  ].join(' ');
  lines.push('<path opacity="'+(.19+.65*t).toFixed(2)+'" d="'+d+'"/>');
}
write('assets/wave.svg','<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 1200 760" fill="none" stroke="#98bfff" stroke-width="1.15">'+lines.join('\n')+'</svg>');
const device = (key,style) => '<div class="device" style="'+style+'"><img src="screenshots/'+key+'.png"></div>';
const mark = '<div class="brand"><img width="44" src="assets/mic.svg">Mic Control</div>';
const wave = '<img class="wave" src="assets/wave.svg">';
const intro = mark+'<h1>Mute without<br>leaving the call.</h1><div class="caption">Floating mic controls for Android 12+</div>';
const launch = wave+'<div class="copy">'+intro+'</div>'+device('home','right:124px;top:43px;width:264px;transform:perspective(1400px) rotate(-0.1deg) rotateY(-17deg) rotateZ(9deg)');
const feature = (title,body,key) => '<article><h2>'+title+'</h2><p>'+body+'</p>'+device(key,'width:323px;top:192px;left:38.5px')+'</article>';
const trio = feature('Floating button','Tap to mute or hold to talk.','custom')+feature('Touch Lock','Choose how to unlock.','settings')+feature('Ten themes','Pair type with color.','themes');
const dial = actions.map((key,i) => {
  const angle = (100+(i-1)*40)*Math.PI/180;
  const x = i===0 ? 990 : 990+210*Math.cos(angle);
  const y = i===0 ? 275 : 275-210*Math.sin(angle);
  const labels=['Quick mute','Mic access','Hard Lock','Lock touches','Hide floating','Quit app'];
  return '<div class="shortcut key'+i+'" style="left:'+x+'px;top:'+y+'px"><img src="assets/'+key+'-key.svg"><span>'+labels[i]+'</span></div>';
}).join('');
const shortcuts = '<div class="copy"><h2>One hold.<br>Five shortcuts.</h2><p>Keep the controls you use most<br>over the app you’re already in.</p></div>'+dial;
async function render() {
  await QR.toFile(path.join(docs,'assets/download-qr.png'),'https://github.com/w-rakeeb/mic-control-android/releases/tag/v1.7.2',{width:512,margin:4,errorCorrectionLevel:'M',color:{dark:'#0a0d13'}});
  const browser = await chromium.launch({executablePath:process.env.CHROME_PATH || 'C:/Program Files/Google/Chrome/Application/chrome.exe'});
  try {
    const page = await browser.newPage({viewport:{width:1200,height:900},deviceScaleFactor:2,reducedMotion:'reduce'});
    await page.goto(pathToFileURL(path.join(docs,'index.html')).href);
    await page.addStyleTag({content:`
      body{margin:0;width:1200px;position:relative;overflow:hidden}
      .copy{position:absolute;left:74px;top:120px}
      .wave{position:absolute;width:780px;top:56px;left:602px}
      .brand{font-size:32px;gap:15px}
      h1{font-size:86px;margin:58px 0 38px;letter-spacing:-.065em}
      .caption{font-size:29px;color:#b0c8f7;letter-spacing:-.025em}
      .device{position:absolute;filter:drop-shadow(8px 21px 25px #03040755)}
      .cover .device{top:36px!important}
      .options-art{display:flex}
      article{position:relative;width:400px;text-align:center;padding-top:55px;background:#b0c8f7;color:#111c30;height:900px}
      article:nth-of-type(2){background:#1c2635;color:white}
      article:nth-of-type(3){background:#e6e3e2;color:#202123}
      article h2{font-size:43px;letter-spacing:-.045em}
      article p{font-size:23px;letter-spacing:-.02em;margin:14px 0}
      .shortcuts{background:#b0c8f7;color:#111c30}
      .shortcuts .copy{top:130px}
      .shortcuts h2{font-size:73px;line-height:1.03}
      .shortcuts p{font-size:27px;margin-top:35px;letter-spacing:-.02em}
      .shortcut{display:flex;align-items:center;gap:18px;position:absolute;transform:translate(-100%,-50%) translateX(48px);flex-direction:row-reverse;white-space:nowrap;font-size:24px;font-weight:550}
      .shortcut img{width:96px;height:96px;background:#192436;padding:25px;border-radius:50%}
      .key0{transform:translate(-50%,-34%);flex-direction:column;gap:10px}
      .key0 img{width:115px;height:115px;background:#0a0d13;border-radius:32px;padding:27px}
    `});
    for (const [name,html,height] of [['cover',launch,630],['options-art',trio,900],['shortcuts',shortcuts,550]]) {
      await page.evaluate(async ({html,name})=>{
        document.body.className=name;
        document.body.innerHTML=html;
        await document.fonts.ready;
        await Promise.all([...document.images].map(i=>i.decode()));
      },{html,name});
      const clip={x:0,y:0,width:1200,height};
      await page.screenshot({path:path.join(docs,'images',name+'.png'),clip});
      if(name==='cover') await page.screenshot({path:path.join(docs,'images/share.png'),scale:'css',clip});
    }
  } finally {await browser.close()}
}
render().catch(e=>{console.error(e);process.exitCode=1});
