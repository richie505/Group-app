// node render.js scene.json out.pdf : skeleton elements -> Excalidraw SVG -> PDF (one page per scene in the list)
const { chromium } = require('playwright');
const fs = require('fs');
(async () => {
  const [, , inFile, outFile] = process.argv;
  const pages = JSON.parse(fs.readFileSync(inFile, 'utf8')); // [{elements:[...]}...]
  const browser = await chromium.launch();
  const page = await browser.newPage();
  await page.goto('http://127.0.0.1:8765/page.html  /* served from the renderer folder: page.html = tools/mindmap_page.html */');
  await page.waitForFunction(() => window.ExcalidrawLib);
  await page.evaluate(async () => { for (const f of ['20px Virgil', '20px Cascadia', '20px Assistant']) await document.fonts.load(f); });
  const svgs = [];
  for (const p of pages) {
    const svg = await page.evaluate(async (els) => {
      const L = window.ExcalidrawLib;
      const elements = L.convertToExcalidrawElements(els, { regenerateIds: false });
      const s = await L.exportToSvg({ elements, appState: { exportBackground: true, viewBackgroundColor: '#ffffff', exportPadding: 30 }, files: null });
      return { svg: s.outerHTML, w: +s.getAttribute('width'), h: +s.getAttribute('height') };
    }, p.elements);
    svgs.push(svg);
  }
  const css = require('fs').readFileSync('fonts.css', 'utf8') +
    '@page land{size:297mm 210mm;margin:0} @page port{size:210mm 297mm;margin:0} body{margin:0}' +
    '.pg{page-break-after:always;display:flex;align-items:center;justify-content:center;overflow:hidden}' +
    '.land{page:land;width:297mm;height:209mm} .port{page:port;width:210mm;height:296mm}' +
    '.pg svg{width:auto;height:auto} .land svg{max-width:289mm;max-height:201mm} .port svg{max-width:202mm;max-height:288mm}';
  const html = '<html><head><style>' + css + '</style></head><body>' +
    svgs.map(s => `<div class="pg ${s.w >= s.h * 1.15 ? 'land' : 'port'}">${s.svg.replace(/width="[\d.]+" height="[\d.]+"/, `width="${s.w}" height="${s.h}" viewBox="0 0 ${s.w} ${s.h}"`)}</div>`).join('') + '</body></html>';
  await page.setContent(html, { waitUntil: 'networkidle' });
  await page.waitForTimeout(500);
  await page.pdf({ path: outFile, preferCSSPageSize: true, printBackground: true });
  await browser.close();
  console.log('pages', svgs.length, svgs.map(s => `${s.w}x${s.h}`).join(' '));
})();
