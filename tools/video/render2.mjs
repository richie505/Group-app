// Renders every out/props/<id>.json to out/<id>.mp4 (Remotion, the pre-installed Chromium)
import {bundle} from '@remotion/bundler';
import {renderMedia, selectComposition} from '@remotion/renderer';
import fs from 'node:fs';
import path from 'node:path';

const dir = path.dirname(new URL(import.meta.url).pathname);
const browserExecutable = '/opt/pw-browsers/chromium_headless_shell-1243/chrome-headless-shell-linux64/chrome-headless-shell';
const serveUrl = await bundle({entryPoint: path.join(dir, 'src2/index.jsx'), publicDir: path.join(dir, 'public')});
const only = process.argv.slice(2);
for (const f of fs.readdirSync(path.join(dir, 'out2/props')).sort()) {
  const id = f.replace(/\.json$/, '');
  if (only.length && !only.includes(id)) continue;
  const out = path.join(dir, 'out2', `${id}.mp4`);
  if (fs.existsSync(out)) continue;
  const inputProps = JSON.parse(fs.readFileSync(path.join(dir, 'out2/props', f), 'utf8'));
  const composition = await selectComposition({serveUrl, id: 'Explainer', inputProps, browserExecutable});
  await renderMedia({composition, serveUrl, codec: 'h264', crf: 26, outputLocation: out, inputProps, browserExecutable,
    concurrency: 4, audioBitrate: '64k', scale: Number(process.env.VSCALE || 1)});
  console.log(id, (fs.statSync(out).size / 1e6).toFixed(1), 'MB');
}
