// node revnotes_render.js build.json out.pdf : the revision-notes page (html) with its Excalidraw diagrams -> A4 PDF
// Runs in the renderer folder (tools/revnotes.py pdf), served on 127.0.0.1:8765 with page.html and the Excalidraw lib.
const { chromium } = require('playwright');
const fs = require('fs');
(async () => {
  const [, , inFile, outFile] = process.argv;
  const job = JSON.parse(fs.readFileSync(inFile, 'utf8'));
  const browser = await chromium.launch();
  const lib = await browser.newPage();
  await lib.goto('http://127.0.0.1:8765/page.html');
  await lib.waitForFunction(() => window.ExcalidrawLib);
  await lib.evaluate(async () => { for (const f of ['20px Virgil', '20px Cascadia', '20px Assistant']) await document.fonts.load(f); });
  let doc = job.html;
  for (const [id, els] of Object.entries(job.diagrams)) {
    const svg = await lib.evaluate(async (els) => {
      const L = window.ExcalidrawLib;
      const elements = L.convertToExcalidrawElements(els, { regenerateIds: false });
      const s = await L.exportToSvg({ elements, appState: { exportBackground: true, viewBackgroundColor: '#ffffff', exportPadding: 16 }, files: null });
      const w = +s.getAttribute('width'), h = +s.getAttribute('height');
      s.setAttribute('viewBox', `0 0 ${w} ${h}`);
      // shown at 62 % of its drawn size, never wider than the page
      s.setAttribute('width', Math.min(w * 0.62, 680)); s.removeAttribute('height');
      return s.outerHTML;
    }, els);
    doc = doc.replace(`<!--${id}-->`, svg);
  }
  const page = await browser.newPage();
  await page.setContent(doc, { waitUntil: 'networkidle' });
  await page.evaluate(async () => { await document.fonts.ready; });
  await page.pdf({
    path: outFile, format: 'A4', printBackground: true, outline: true, tagged: true,
    displayHeaderFooter: true, headerTemplate: '<span></span>',
    footerTemplate: `<div style="font-size:8px;color:#777;width:100%;padding:0 14mm;display:flex;justify-content:space-between"><span>${job.footer}</span><span><span class="pageNumber"></span> / <span class="totalPages"></span></span></div>`,
    margin: { top: '14mm', bottom: '16mm', left: '14mm', right: '14mm' },
  });
  await browser.close();
  console.log('ok', Object.keys(job.diagrams).length, 'diagrams');
})();
