import React, {useEffect, useState} from 'react';
import {AbsoluteFill, Audio, Easing, Sequence, continueRender, delayRender, interpolate, spring, staticFile, useCurrentFrame, useVideoConfig} from 'remotion';
import * as Lucide from 'lucide-react';

const W = 1920, H = 1080;
const C = {bg0: '#0d2747', bg1: '#06152a', land: '#2a5a8c', landHi: '#3a74ad', edge: '#8cc4f2', dim: '#16365a', dimEdge: '#24507c',
  ink: '#ffffff', mute: '#9fb6cf', accent: '#f59f2a', blue: '#4dabf7', green: '#51cf66', card: 'rgba(10,30,55,0.88)', cardEdge: 'rgba(130,180,235,0.35)'};
const FONT = 'Inter, system-ui, sans-serif';

// fonts and the map outlines, loaded once before the first frame
const fonts = [400, 600, 700, 800].map((w) => new FontFace('Inter', `url(${staticFile(`inter-latin-${w}-normal.woff2`)})`, {weight: String(w)}));
let GEO = null;
if (typeof document !== 'undefined') {
  const h = delayRender('fonts and map');
  Promise.all([...fonts.map((f) => f.load().then((x) => document.fonts.add(x))), fetch(staticFile('geo.json')).then((r) => r.json()).then((g) => { GEO = g; })])
    .then(() => continueRender(h));
}

const clamp = {extrapolateLeft: 'clamp', extrapolateRight: 'clamp'};
const ease = Easing.bezier(0.25, 0.1, 0.25, 1);
const fadeIn = (f, at, len = 15) => interpolate(f, [at, at + len], [0, 1], {...clamp, easing: ease});
const Icon = ({name, size = 44, color = C.ink, stroke = 1.8}) => { const I = Lucide[name] || Lucide.Circle; return <I size={size} color={color} strokeWidth={stroke} />; };
// when item i shows: the start of its sentence ("at")
const startOf = (sc, at) => (sc.lines[Math.min(at ?? 0, sc.lines.length - 1)] || {from: 0}).from;
// every item is on screen from the start, dimmed; it lights up when its sentence is spoken (the layout is never empty)
const lit = (f, s) => 0.28 + 0.72 * interpolate(f, [s, s + 12], [0, 1], {extrapolateLeft: 'clamp', extrapolateRight: 'clamp'});
const enter = (f, i) => interpolate(f, [4 + i * 3, 20 + i * 3], [0, 1], {extrapolateLeft: 'clamp', extrapolateRight: 'clamp'});
const Faint = ({f}) => (<div style={{position: 'absolute', inset: 0, opacity: 0.18 * enter(f, 0)}}><GeoMap bb={VIEWS.india} box={{x: 1150, y: 80, w: 900, h: 1000}} glow={0.5} /></div>);

// ---------- maps ----------
const VIEWS = {india: [66, 5.5, 99, 37.5], ap: [76.3, 12.4, 85.2, 19.6], south: [72, 7.5, 86, 20], world: [-170, -58, 190, 82]};
const projector = (bb, box) => {
  const [x0, y0, x1, y1] = bb, k = Math.cos(((y0 + y1) / 2) * Math.PI / 180), bw = (x1 - x0) * k, bh = y1 - y0;
  const s = Math.min(box.w / bw, box.h / bh), ox = box.x + (box.w - bw * s) / 2, oy = box.y + (box.h - bh * s) / 2;
  return ([lon, lat]) => [ox + (lon - x0) * k * s, oy + (y1 - lat) * s];
};
const pathOf = (rings, P) => rings.map((r) => 'M' + r.map((p) => P(p).map((v) => v.toFixed(1)).join(',')).join('L') + 'Z').join('');
const lerpBox = (a, b, t) => a.map((v, i) => v + (b[i] - v) * t);

const GeoMap = ({bb, box = {x: 0, y: 0, w: W, h: H}, highlight = [], glow = 0, showDistricts = false, children}) => {
  if (!GEO) return null;
  const P = projector(bb, box);
  return (<svg width={W} height={H} style={{position: 'absolute', left: 0, top: 0}}>
    <defs><filter id="glow" x="-20%" y="-20%" width="140%" height="140%"><feGaussianBlur stdDeviation="6" result="b" /><feMerge><feMergeNode in="b" /><feMergeNode in="SourceGraphic" /></feMerge></filter></defs>
    {GEO.countries.filter((c) => c.n !== 'India').map((c, i) => <path key={'c' + i} d={pathOf(c.p, P)} fill={C.dim} stroke={C.dimEdge} strokeWidth={1} />)}
    <g filter={glow > 0 ? 'url(#glow)' : undefined}>
      {GEO.states.map((s, i) => <path key={'s' + i} d={pathOf(s.p, P)} fill={highlight.includes(s.n) ? C.landHi : C.land}
        stroke={highlight.includes(s.n) ? C.accent : C.edge} strokeWidth={highlight.includes(s.n) ? 2.5 : 0.8} strokeOpacity={0.55 + 0.45 * glow} />)}
    </g>
    {showDistricts ? GEO.districts.map((d, i) => <path key={'d' + i} d={pathOf(d.p, P)} fill="none" stroke={C.edge} strokeWidth={1} strokeOpacity={0.6} />) : null}
    {children ? children(P) : null}
  </svg>);
};

// ---------- pieces ----------
const Background = ({children}) => (<AbsoluteFill style={{background: `radial-gradient(ellipse at 50% 40%, ${C.bg0} 0%, ${C.bg1} 75%)`, fontFamily: FONT}}>{children}</AbsoluteFill>);
const Chapter = ({text, f}) => !text ? null : (
  <div style={{position: 'absolute', left: 60, top: 48, display: 'flex', alignItems: 'center', gap: 14, opacity: fadeIn(f, 0)}}>
    <span style={{background: C.accent, color: '#1a1200', fontWeight: 800, fontSize: 22, padding: '3px 9px', borderRadius: 5}}>{text.slice(0, 2)}</span>
    <span style={{color: C.ink, fontWeight: 700, fontSize: 24, letterSpacing: 3}}>{text.slice(3).toUpperCase()}</span>
  </div>);
const Card = ({children, style, accent = C.accent, op = 1, dy = 0}) => (
  <div style={{position: 'absolute', background: C.card, border: `1.5px solid ${C.cardEdge}`, borderLeft: `6px solid ${accent}`, borderRadius: 16,
    padding: '26px 34px', boxShadow: '0 20px 60px rgba(0,0,0,0.45)', opacity: op, transform: `translateY(${dy}px)`, ...style}}>{children}</div>);
const Heading = ({text, sub, f, top = 110}) => (<div style={{position: 'absolute', left: 80, top, opacity: fadeIn(f, 5)}}>
  <div style={{color: C.ink, fontWeight: 800, fontSize: 72, lineHeight: 1.1}}>{text}</div>
  {sub ? <div style={{color: C.mute, fontSize: 34, marginTop: 12}}>{sub}</div> : null}
</div>);
const countUp = (value, t) => {
  if (/^\d{4}$/.test(String(value)) || /[a-z]{2}$/i.test(String(value))) return value; // a year or "101st": shown as it is
  const m = String(value).match(/^([^\d]*)([\d,]*\.?\d+)(.*)$/);
  if (!m) return value;
  const num = parseFloat(m[2].replace(/,/g, '')), dec = (m[2].split('.')[1] || '').length, v = num * t;
  const s = dec ? v.toFixed(dec) : Math.round(v).toLocaleString('en-IN');
  return m[1] + (m[2].includes(',') || num >= 10000 ? (dec ? Number(s).toLocaleString('en-IN', {minimumFractionDigits: dec}) : s) : s) + m[3];
};

// ---------- scenes ----------
const Hook = ({sc, f}) => {
  const items = sc.items || [], qAt = startOf(sc, sc.questionAt ?? sc.lines.length - 1);
  return (<>
    <GeoMap bb={lerpBox(VIEWS.world, [20, -15, 140, 55], fadeIn(f, 0, sc.frames))} />
    <AbsoluteFill style={{background: 'rgba(6,21,42,0.55)'}} />
    <div style={{position: 'absolute', top: 300, width: W, display: 'flex', justifyContent: 'center', gap: 28}}>
      {items.map((it, i) => { const t = fadeIn(f, startOf(sc, it.at)); return (
        <div key={i} style={{opacity: t, transform: `translateY(${(1 - t) * 30}px)`, textAlign: 'center', width: 170}}>
          <div style={{width: 110, height: 110, margin: '0 auto', borderRadius: 22, border: `2px solid ${C.cardEdge}`, background: C.card, display: 'flex', alignItems: 'center', justifyContent: 'center'}}><Icon name={it.icon} size={54} /></div>
          <div style={{color: C.ink, fontWeight: 600, fontSize: 24, marginTop: 14}}>{it.label}</div></div>); })}
    </div>
    <div style={{position: 'absolute', top: 620, width: W, textAlign: 'center', color: C.ink, fontWeight: 800, fontSize: 68, padding: '0 160px', boxSizing: 'border-box',
      opacity: fadeIn(f, qAt, 20), transform: `scale(${0.96 + 0.04 * fadeIn(f, qAt, 20)})`}}>{sc.question}</div>
  </>);
};

const Title = ({sc, f, fps}) => {
  const z = spring({frame: f, fps, config: {damping: 200}, durationInFrames: 60});
  return (<>
    <GeoMap bb={lerpBox(VIEWS.world, VIEWS.india, z)} glow={z} highlight={sc.highlight || []} />
    <AbsoluteFill style={{background: 'linear-gradient(180deg, rgba(6,21,42,0) 45%, rgba(6,21,42,0.9) 100%)'}} />
    <div style={{position: 'absolute', bottom: 150, width: W, textAlign: 'center', opacity: fadeIn(f, 25, 20)}}>
      <div style={{color: C.accent, fontWeight: 700, fontSize: 30, letterSpacing: 4}}>{(sc.kicker || '').toUpperCase()}</div>
      <div style={{color: C.ink, fontWeight: 800, fontSize: 84, letterSpacing: 2, marginTop: 10}}>{sc.title}</div>
      {sc.subtitle ? <div style={{color: C.mute, fontSize: 34, marginTop: 14}}>{sc.subtitle}</div> : null}
    </div>
  </>);
};

const Stat = ({sc, f}) => {
  const t = interpolate(f, [8, 50], [0, 1], {...clamp, easing: Easing.out(Easing.cubic)});
  return (<>
    <GeoMap bb={VIEWS[sc.view || 'india']} box={{x: 40, y: 120, w: 960, h: 920}} glow={fadeIn(f, 0, 30)} highlight={sc.highlight || []} showDistricts={sc.view === 'ap'} />
    <Card style={{left: 1050, top: 330, width: 720}} op={fadeIn(f, 6)} dy={(1 - fadeIn(f, 6)) * 30}>
      <div style={{display: 'flex', alignItems: 'baseline', gap: 14}}>
        <span style={{color: C.ink, fontWeight: 800, fontSize: 110, lineHeight: 1}}>{countUp(sc.value, t)}</span>
        <span style={{color: C.blue, fontWeight: 800, fontSize: 52}}>{sc.unit}</span></div>
      <div style={{color: C.ink, fontWeight: 700, fontSize: 40, marginTop: 14}}>{sc.label}</div>
      {sc.note ? <div style={{color: C.mute, fontSize: 28, marginTop: 10, lineHeight: 1.35}}>{sc.note}</div> : null}
    </Card>
  </>);
};

const Icons = ({sc, f}) => {
  const items = sc.items, cols = items.length > 4 ? 4 : items.length, rows = Math.ceil(items.length / cols), tw = 380, th = rows > 1 ? 250 : 300, gap = 36;
  const x0 = (W - (cols * tw + (cols - 1) * gap)) / 2, y0 = 340 + (rows > 1 ? 0 : 60);
  return (<><Heading text={sc.heading} sub={sc.sub} f={f} />
    {items.map((it, i) => { const e = enter(f, i), t = e * lit(f, startOf(sc, it.at)), r = Math.floor(i / cols), c = i % cols; return (
      <div key={i} style={{position: 'absolute', left: x0 + c * (tw + gap), top: y0 + r * (th + gap), width: tw, height: th, borderRadius: 22,
        border: `2px solid ${C.cardEdge}`, background: C.card, display: 'flex', flexDirection: 'column', alignItems: 'center', justifyContent: 'center',
        opacity: t, transform: `translateY(${(1 - e) * 24}px) scale(${1 + 0.04 * (lit(f, startOf(sc, it.at)) - 0.28) / 0.72})`, borderColor: f >= startOf(sc, it.at) ? C.accent : C.cardEdge}}>
        <Icon name={it.icon} size={80} /><div style={{color: C.ink, fontWeight: 700, fontSize: 38, marginTop: 18, textAlign: 'center', padding: '0 16px', lineHeight: 1.15}}>{it.label}</div>
        {it.detail ? <div style={{color: C.mute, fontSize: 28, marginTop: 8, textAlign: 'center', padding: '0 16px'}}>{it.detail}</div> : null}
      </div>); })}
  </>);
};

const Bars = ({sc, f}) => {
  const max = Math.max(...sc.items.map((x) => x.value)), cols = [C.accent, C.blue, C.green, '#cc5de8', '#ff6b6b'];
  return (<><Heading text={sc.heading} sub={sc.sub} f={f} />
    {sc.items.map((it, i) => { const s = startOf(sc, it.at), t = enter(f, i) * lit(f, s), g = interpolate(f, [s, s + 35], [0, 1], {...clamp, easing: Easing.out(Easing.cubic)}); return (
      <div key={i} style={{position: 'absolute', left: 80, top: 330 + i * 140, opacity: t}}>
        <div style={{color: C.ink, fontWeight: 600, fontSize: 32, marginBottom: 12}}>{it.label}</div>
        <div style={{display: 'flex', alignItems: 'center', gap: 22}}>
          <div style={{width: 1000 * it.value / max * g, height: 40, borderRadius: 8, background: `linear-gradient(90deg, ${cols[i % 5]}cc, ${cols[i % 5]})`}} />
          <span style={{color: C.ink, fontWeight: 800, fontSize: 40}}>{it.display}</span>
          {it.note ? <span style={{background: cols[i % 5], color: '#08131f', fontWeight: 700, fontSize: 22, padding: '4px 12px', borderRadius: 20}}>{it.note}</span> : null}
        </div></div>); })}
  </>);
};

const MapPins = ({sc, f}) => {
  const pins = sc.pins.filter((p) => p.ll), base = VIEWS[sc.view || 'india'];
  let bb = base;
  if (pins.length) {
    const xs = pins.map((p) => p.ll[0]), ys = pins.map((p) => p.ll[1]);
    let [x0, x1, y0, y1] = [Math.min(...xs), Math.max(...xs), Math.min(...ys), Math.max(...ys)];
    const w = Math.max(x1 - x0, 7), h = Math.max(y1 - y0, 6), cx = (x0 + x1) / 2, cy = (y0 + y1) / 2;
    bb = [cx - w * 0.85, cy - h * 0.75, cx + w * 0.85, cy + h * 0.75];
  }
  const z = interpolate(f, [0, 45], [0, 1], {...clamp, easing: ease});
  const cur = pins.reduce((a, p, i) => (f >= startOf(sc, p.at) ? i : a), -1);
  return (<>
    <GeoMap bb={lerpBox(base, bb, z)} glow={0.6} highlight={sc.highlight || []} showDistricts={sc.view === 'ap'}>
      {(P) => pins.map((p, i) => { const t = fadeIn(f, startOf(sc, p.at)); const [x, y] = P(p.ll); const pulse = 1 + 0.25 * Math.sin((f - startOf(sc, p.at)) / 6); return (
        <g key={i} opacity={t}>
          <circle cx={x} cy={y} r={18 * pulse} fill={C.accent} opacity={0.25} /><circle cx={x} cy={y} r={9} fill={C.accent} stroke="#fff" strokeWidth={2.5} />
          <rect x={x + 18} y={y - 22} rx={6} width={p.label.length * 15 + 26} height={40} fill="rgba(6,21,42,0.85)" stroke={i === cur ? C.accent : C.cardEdge} />
          <text x={x + 31} y={y + 6} fill={C.ink} fontFamily={FONT} fontWeight={700} fontSize={24}>{p.label}</text>
        </g>); })}
    </GeoMap>
    <Chapter text={sc.chapter} f={f} />
    {cur >= 0 ? (<Card key={cur} style={{left: 60, bottom: 70, width: 640}} op={fadeIn(f, startOf(sc, pins[cur].at), 12)}>
      {pins[cur].sub ? <div style={{color: C.accent, fontWeight: 700, fontSize: 22, letterSpacing: 3}}>{pins[cur].sub.toUpperCase()}</div> : null}
      <div style={{color: C.ink, fontWeight: 800, fontSize: 46, marginTop: 6}}>{pins[cur].label}</div>
      {pins[cur].detail ? <div style={{color: C.mute, fontSize: 28, marginTop: 8, lineHeight: 1.35}}>{pins[cur].detail}</div> : null}
    </Card>) : null}
    {sc.heading ? <div style={{position: 'absolute', right: 70, top: 48, color: C.ink, fontWeight: 800, fontSize: 40, opacity: fadeIn(f, 5)}}>{sc.heading}</div> : null}
  </>);
};

const Steps = ({sc, f}) => {
  const n = sc.items.length, cur = sc.items.reduce((a, it, i) => (f >= startOf(sc, it.at) ? i : a), 0), it = sc.items[cur];
  const span = 1600, x0 = 160, step = span / Math.max(n - 1, 1);
  return (<><Heading text={sc.heading} f={f} top={110} />
    <Card key={cur} style={{left: 460, top: 300, width: 1000, textAlign: 'center'}} op={fadeIn(f, startOf(sc, it.at), 12)} accent={C.accent}>
      <div style={{display: 'flex', justifyContent: 'center'}}><div style={{width: 150, height: 150, borderRadius: 30, background: 'rgba(245,159,42,0.15)', border: `2px solid ${C.accent}`, display: 'flex', alignItems: 'center', justifyContent: 'center'}}><Icon name={it.icon} size={84} color={C.accent} /></div></div>
      <div style={{color: C.ink, fontWeight: 800, fontSize: 52, marginTop: 24}}>{it.label}</div>
      {it.detail ? <div style={{color: C.mute, fontSize: 32, marginTop: 12, lineHeight: 1.35}}>{it.detail}</div> : null}
    </Card>
    <svg width={W} height={H} style={{position: 'absolute', left: 0, top: 0}}>
      <line x1={x0} y1={900} x2={x0 + span} y2={900} stroke={C.dimEdge} strokeWidth={4} />
      <line x1={x0} y1={900} x2={x0 + step * cur} y2={900} stroke={C.accent} strokeWidth={4} />
    </svg>
    {sc.items.map((s, i) => (<div key={i} style={{position: 'absolute', left: x0 + i * step - 90, top: 862, width: 180, textAlign: 'center'}}>
      <div style={{width: 76, height: 76, margin: '0 auto', borderRadius: 38, background: i <= cur ? (i === cur ? C.accent : '#1f4a75') : C.card, border: `2px solid ${i <= cur ? C.accent : C.cardEdge}`, display: 'flex', alignItems: 'center', justifyContent: 'center'}}>
        <Icon name={s.icon} size={36} color={i === cur ? '#1a1200' : C.ink} /></div>
      <div style={{color: i === cur ? C.ink : C.mute, fontWeight: i === cur ? 700 : 500, fontSize: 22, marginTop: 10}}>{i + 1}. {s.label}</div></div>))}
  </>);
};

const Timeline = ({sc, f}) => {
  const n = sc.items.length, x0 = 180, span = 1560, step = span / Math.max(n - 1, 1);
  return (<><Heading text={sc.heading} sub={sc.sub} f={f} />
    <svg width={W} height={H} style={{position: 'absolute', left: 0, top: 0}}><line x1={x0 - 60} y1={560} x2={x0 + span + 60} y2={560} stroke={C.dimEdge} strokeWidth={4} />
      <line x1={x0 - 60} y1={560} x2={x0 - 60 + (span + 120) * fadeIn(f, 0, Math.max(30, sc.frames * 0.8))} y2={560} stroke={C.blue} strokeWidth={4} /></svg>
    {sc.items.map((it, i) => { const t = enter(f, i) * lit(f, startOf(sc, it.at)), x = x0 + i * step, up = i % 2 === 0; return (
      <div key={i} style={{opacity: t}}>
        <div style={{position: 'absolute', left: x - 14, top: 546, width: 28, height: 28, borderRadius: 14, background: C.accent, border: '3px solid #fff'}} />
        <div style={{position: 'absolute', left: x - 150, top: up ? 330 : 620, width: 300, textAlign: 'center'}}>
          <div style={{color: C.accent, fontWeight: 800, fontSize: 58}}>{it.when}</div>
          <div style={{color: C.ink, fontWeight: 600, fontSize: 34, marginTop: 10, lineHeight: 1.3}}>{it.what}</div></div>
      </div>); })}
  </>);
};

const Cards = ({sc, f}) => {
  const n = sc.items.length, cols = n > 6 ? 3 : n > 1 ? 2 : 1, rows = Math.ceil(n / cols), cw = cols === 3 ? 560 : cols === 2 ? 840 : 1100;
  const ch = Math.min(220, (1000 - 340 - (rows - 1) * 28) / rows), x0 = (W - (cols * cw + (cols - 1) * 30)) / 2, y0 = 330 + Math.max(0, (640 - rows * (ch + 28)) / 2);
  return (<><Faint f={f} /><Heading text={sc.heading} sub={sc.sub} f={f} />
    {sc.items.map((it, i) => { const e = enter(f, i), on = f >= startOf(sc, it.at), r = Math.floor(i / cols), c = i % cols; return (
      <Card key={i} style={{left: x0 + c * (cw + 30), top: y0 + r * (ch + 28), width: cw - 74, height: ch - 52, padding: '24px 34px', borderColor: on ? C.accent : C.cardEdge}} op={e * lit(f, startOf(sc, it.at))} dy={(1 - e) * 20} accent={[C.accent, C.blue, C.green][i % 3]}>
        <div style={{display: 'flex', gap: 20, alignItems: 'center'}}>{it.icon ? <Icon name={it.icon} size={52} color={on ? C.accent : C.ink} /> : null}
          <div style={{color: C.ink, fontWeight: 800, fontSize: ch > 180 ? 44 : 38}}>{it.title}</div></div>
        {it.detail ? <div style={{color: C.mute, fontSize: ch > 180 ? 32 : 28, marginTop: 12, lineHeight: 1.3}}>{it.detail}</div> : null}
      </Card>); })}
  </>);
};

const Closing = ({sc, f}) => (<>
  <GeoMap bb={VIEWS.india} box={{x: 560, y: 90, w: 800, h: 900}} glow={1} />
  <AbsoluteFill style={{background: 'rgba(6,21,42,0.72)'}} />
  <div style={{position: 'absolute', top: 400, width: W, textAlign: 'center'}}>
    <div style={{color: C.ink, fontWeight: 800, fontSize: 96, letterSpacing: 6, opacity: fadeIn(f, 5, 25)}}>{sc.title}</div>
    <div style={{width: 520 * fadeIn(f, 20, 25), height: 4, margin: '18px auto', background: `linear-gradient(90deg, ${C.accent}, #ffffff, ${C.green})`}} />
    <div style={{color: C.ink, fontWeight: 600, fontSize: 38, letterSpacing: 5, opacity: fadeIn(f, 30, 25)}}>{(sc.subtitle || '').toUpperCase()}</div>
  </div></>);

// a scene drawn in Excalidraw (prep3.py: one SVG layer per sentence). Each layer draws itself on when its sentence
// starts (strokes traced, fills and text fading in); the camera glides towards what is being drawn.
const Draw = ({sc, f}) => {
  const layers = sc.layers || [];
  const all = sc.box || [0, 0, W, H];
  const fit = (b) => { const pad = 1.12, w = Math.max(b[2] * pad, 1000), h = Math.max(b[3] * pad, 560); const s = Math.min(W / w, (H - (sc.heading ? 260 : 120)) / h, 1.3);
    return {s, cx: b[0] + b[2] / 2, cy: b[1] + b[3] / 2}; };
  const base = fit(all);
  // the camera keeps the whole drawing in view: a slow push-in, drifting a little towards what is being drawn
  let cx = base.cx, cy = base.cy;
  layers.forEach((l, i) => { if (i === 0 || !l.box) return; const t = interpolate(f, [l.from - 6, l.from + 30], [0, 1], {...clamp, easing: ease});
    cx += ((base.cx * 0.92 + (l.box[0] + l.box[2] / 2) * 0.08) - cx) * t; cy += ((base.cy * 0.92 + (l.box[1] + l.box[3] / 2) * 0.08) - cy) * t; });
  const cam = {s: base.s * interpolate(f, [0, sc.frames], [0.97, 1.03]), cx, cy};
  const tr = `translate(${W / 2}px, ${sc.heading ? H / 2 + 100 : H / 2}px) scale(${cam.s}) translate(${-cam.cx}px, ${-cam.cy}px)`;
  return (<>{sc.heading ? <Heading text={sc.heading} sub={sc.sub} f={f} top={110} /> : null}
    <div style={{position: 'absolute', left: 0, top: 0, width: W, height: H, transformOrigin: '0 0', transform: tr}}>
      {layers.map((l, i) => { const d = interpolate(f, [l.from, l.from + 28], [1, 0], {...clamp, easing: Easing.inOut(Easing.cubic)}); const o = interpolate(f, [l.from + 8, l.from + 30], [0, 1], clamp);
        return <div key={i} style={{position: 'absolute', inset: 0, '--d': d, '--o': o, opacity: f >= l.from - 1 ? 1 : 0}} dangerouslySetInnerHTML={{__html: l.svg}} />; })}
    </div></>);
};

const KINDS = {draw: Draw, hook: Hook, title: Title, stat: Stat, icons: Icons, bars: Bars, map: MapPins, steps: Steps, timeline: Timeline, cards: Cards, closing: Closing};

const Scene = ({sc}) => {
  const f = useCurrentFrame(), {fps} = useVideoConfig(), K = KINDS[sc.kind] || Cards;
  const op = interpolate(f, [0, 12, sc.frames - 10, sc.frames], [0, 1, 1, 0], clamp);
  return (<Background><AbsoluteFill style={{opacity: op}}><K sc={sc} f={f} fps={fps} />{sc.kind !== 'map' ? <Chapter text={sc.chapter} f={f} /> : null}</AbsoluteFill>
    {sc.lines.map((l, i) => <Sequence key={i} from={l.from} durationInFrames={l.frames}><Audio src={staticFile(l.audio)} /></Sequence>)}
  </Background>);
};

export const Explainer = ({scenes}) => {
  const [, set] = useState(0); useEffect(() => { const t = setTimeout(() => set(1), 0); return () => clearTimeout(t); }, []);
  let at = 0;
  return (<AbsoluteFill style={{backgroundColor: C.bg1}}>{scenes.map((sc, i) => { const from = at; at += sc.frames; return (
    <Sequence key={i} from={from} durationInFrames={sc.frames}><Scene sc={sc} /></Sequence>); })}</AbsoluteFill>);
};
