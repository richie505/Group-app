// node excal/export.mjs <in.json> <out.json> : [{key, dark, skeleton}] -> [{key, steps:[{step, svg}]}] via real Excalidraw
import {createRequire} from 'node:module';
const {chromium} = createRequire(import.meta.url)('playwright'); // the pre-installed Playwright
import http from 'node:http';
import fs from 'node:fs';
import path from 'node:path';

const dir = path.dirname(new URL(import.meta.url).pathname);
const types = {'.js': 'text/javascript', '.html': 'text/html', '.woff2': 'font/woff2', '.ttf': 'font/ttf'};
const server = http.createServer((q, r) => {
  const f = path.join(dir, decodeURIComponent(q.url.split('?')[0]) === '/' ? 'page.html' : decodeURIComponent(q.url.split('?')[0]));
  if (!fs.existsSync(f)) { r.writeHead(404); return r.end(); }
  r.writeHead(200, {'content-type': types[path.extname(f)] || 'application/octet-stream'}); fs.createReadStream(f).pipe(r);
}).listen(0);
const port = server.address().port;
const browser = await chromium.launch();
const page = await browser.newPage();
page.on('pageerror', (e) => console.error('page error', e.message));
await page.goto(`http://127.0.0.1:${port}/`);
await page.waitForFunction(() => window.ready === true, null, {timeout: 60000});
const jobs = JSON.parse(fs.readFileSync(process.argv[2], 'utf8'));
const out = [];
for (const j of jobs) out.push({key: j.key, steps: await page.evaluate(([s, d, f]) => window.renderSteps(s, d, f), [j.skeleton, j.dark ?? true, j.files || null])});
fs.writeFileSync(process.argv[3], JSON.stringify(out));
await browser.close(); server.close();
console.log('exported', out.length, 'scenes');
