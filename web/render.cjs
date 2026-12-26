// Draw at 6× before the final downsample. This gives the angled screens and
// curved edges subpixel coverage without enlarging any previous PNG exports.
const sharp = require('sharp');
const path = require('node:path');

const density = 6;
const docs = path.resolve(__dirname, '../docs');
const showcase = path.resolve(__dirname, '../showcase');

async function exportArtwork(page, name, {width, height}, folder = docs + '/images') {
  const source = await page.screenshot({clip:{x:0,y:0,width,height}, scale:'device'});
  const master = sharp(source);
  const metadata = await master.metadata();
  if (metadata.width !== width * density || metadata.height !== height * density) {
    throw new Error('Unexpected render resolution for '+name);
  }
  const save = (factor, target) => master.clone()
    .resize({width:width * factor, kernel:sharp.kernel.lanczos3})
    .png({compressionLevel:8})
    .toFile(path.join(folder, target+'.png'));
  await save(4, name);
  if (name === 'cover') await save(2, 'share');
}

async function exportIcon() {
  // Retain the SVG for the site. Generate transparent raster variants at
  // integer multiples of the 48-unit viewport for the README and home screen.
  const svg = sharp(path.join(docs,'assets/mic.svg'), {density:72 * 64});
  for (const size of [1536, 192, 48]) {
    const name = size === 1536 ? path.join(showcase,'mic.png') :
      path.join(docs,'assets','mic-'+size+'.png');
    await svg.clone().resize(size, size, {kernel:sharp.kernel.lanczos3}).png().toFile(name);
  }
}
module.exports = {density, exportArtwork, exportIcon, showcase};
