#!/usr/bin/env bash
# Sets up the video tools on a fresh machine (run from anywhere): npm packages, the Excalidraw bundle and fonts,
# the Python voice package, the GeoNames gazetteer (India, Pakistan, admin names).
set -e
cd "$(dirname "$0")"
npm ci --silent
npx esbuild excal/entry.jsx --bundle --format=iife --outfile=excal/bundle.js --loader:.woff2=file --loader:.ttf=file \
  --define:process.env.NODE_ENV='"production"' --minify --log-level=warning
rm -rf excal/fonts && cp -r node_modules/@excalidraw/excalidraw/dist/prod/fonts excal/
pip install -q edge-tts 2>/dev/null || pip install -q --break-system-packages edge-tts
mkdir -p geo out2/props public/audio2
for c in IN PK; do [ -f geo/$c.txt ] || { curl -s -o geo/$c.zip https://download.geonames.org/export/dump/$c.zip && unzip -o -q geo/$c.zip $c.txt -d geo && rm geo/$c.zip; }; done
[ -f geo/admin1CodesASCII.txt ] || curl -s -o geo/admin1CodesASCII.txt https://download.geonames.org/export/dump/admin1CodesASCII.txt
echo "video tools ready"
