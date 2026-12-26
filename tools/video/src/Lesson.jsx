import React from 'react';
import {AbsoluteFill, Audio, Sequence, continueRender, delayRender, interpolate, spring, staticFile, useCurrentFrame, useVideoConfig} from 'remotion';
import rough from 'roughjs/bundled/rough.esm.js';

export const FPS = 30;
// Excalidraw's look: rough.js (the drawing library Excalidraw uses) and its Virgil hand-written font
const font = new FontFace('Virgil', `url(${staticFile('Virgil.woff2')})`);
if (typeof document !== 'undefined') { const h = delayRender('Virgil font'); font.load().then((f) => { document.fonts.add(f); continueRender(h); }); }
const INK = '#1e1e1e', BLUE = '#1971c2', RED = '#e03131', GREEN = '#2f9e44', ORANGE = '#f08c00', VIOLET = '#6741d9';
const FILLS = ['#a5d8ff', '#ffec99', '#b2f2bb', '#ffc9c9', '#d0bfff'];
const gen = rough.generator();
const VIRGIL = 'Virgil, "Comic Sans MS", cursive';

// a rough.js shape as SVG paths, drawn on over `t` (0..1)
const Rough = ({d, t = 1, seed = 1}) => {
  const paths = gen.toPaths(d);
  return paths.map((p, i) => (
    <path key={i} d={p.d} stroke={p.stroke} strokeWidth={p.strokeWidth} fill={p.fill || 'none'}
      pathLength={1} strokeDasharray={p.fill && p.fill !== 'none' ? undefined : 1}
      strokeDashoffset={p.fill && p.fill !== 'none' ? undefined : 1 - t}
      opacity={p.fill && p.fill !== 'none' ? t : 1} />
  ));
};
const box = (x, y, w, h, i, seed) => gen.rectangle(x, y, w, h, {seed, stroke: INK, strokeWidth: 2.2, roughness: 1.4, fill: FILLS[i % FILLS.length], fillStyle: 'hachure', hachureGap: 8});
const arrow = (x1, y1, x2, y2, seed) => [gen.line(x1, y1, x2, y2, {seed, stroke: INK, strokeWidth: 2.2}),
  gen.line(x2, y2, x2 - 16, y2 - 9, {seed: seed + 1, stroke: INK, strokeWidth: 2.2}), gen.line(x2, y2, x2 - 16, y2 + 9, {seed: seed + 2, stroke: INK, strokeWidth: 2.2})];

const Txt = ({x, y, size = 34, color = INK, anchor = 'start', children, op = 1, w}) => (
  <text x={x} y={y} fontFamily={VIRGIL} fontSize={size} fill={color} textAnchor={anchor} opacity={op}
    {...(w ? {textLength: undefined} : {})}>{children}</text>
);
// the n-th of `count` items appears at its share of the scene
const showAt = (frame, frames, i, count) => interpolate(frame, [frames * (0.08 + 0.8 * i / Math.max(count, 1)), frames * (0.08 + 0.8 * i / Math.max(count, 1)) + 18], [0, 1], {extrapolateLeft: 'clamp', extrapolateRight: 'clamp'});
const wrap = (s, n) => { const w = String(s).split(' '); const out = ['']; for (const x of w) { if ((out[out.length - 1] + ' ' + x).trim().length > n) out.push(x); else out[out.length - 1] = (out[out.length - 1] + ' ' + x).trim(); } return out; };

const Heading = ({text, frame}) => {
  const t = interpolate(frame, [0, 20], [0, 1], {extrapolateRight: 'clamp'});
  return (<g>
    <Txt x={70} y={95} size={50} op={t}>{text}</Txt>
    <Rough d={gen.line(70, 118, 70 + Math.min(1100, text.length * 24), 122, {seed: 9, stroke: BLUE, strokeWidth: 3})} t={t} />
  </g>);
};

const TitleScene = ({topic, title, frame}) => {
  const {fps} = useVideoConfig();
  const s = spring({frame, fps, config: {damping: 14}});
  const lines = wrap(title, 34);
  return (<g>
    <Rough d={gen.rectangle(110, 170, 1060, 330, {seed: 3, stroke: INK, strokeWidth: 3, roughness: 1.6, fill: '#fff3bf', fillStyle: 'hachure', hachureGap: 10})} t={s} />
    <Txt x={640} y={250} size={30} color={VIOLET} anchor="middle" op={s}>{wrap(topic, 60)[0]}</Txt>
    {lines.slice(0, 3).map((l, i) => <Txt key={i} x={640} y={340 + i * 62} size={54} anchor="middle" op={s}>{l}</Txt>)}
    <Txt x={640} y={600} size={28} color={BLUE} anchor="middle" op={s}>APPSC Group 2</Txt>
  </g>);
};

const BulletsScene = ({sc, frame}) => {
  const n = sc.items.length;
  return (<g><Heading text={sc.heading} frame={frame} />
    {sc.items.map((it, i) => {
      const t = showAt(frame, sc.frames, i, n), y = 190 + i * 125;
      return (<g key={i}>
        <Rough d={gen.circle(110, y + 22, 34, {seed: 20 + i, stroke: [BLUE, RED, GREEN, ORANGE][i % 4], strokeWidth: 3, fill: FILLS[i % 5], fillStyle: 'solid'})} t={t} />
        {wrap(it, 46).slice(0, 2).map((l, k) => <Txt key={k} x={160} y={y + 34 + k * 44} size={40} op={t}>{l}</Txt>)}
      </g>);
    })}
  </g>);
};

const TimelineScene = ({sc, frame}) => {
  const n = sc.items.length, x0 = 110, x1 = 1170, step = (x1 - x0) / Math.max(n - 1, 1);
  const lt = interpolate(frame, [0, 30], [0, 1], {extrapolateRight: 'clamp'});
  return (<g><Heading text={sc.heading} frame={frame} />
    <Rough d={gen.line(x0 - 30, 400, x1 + 30, 400, {seed: 5, stroke: INK, strokeWidth: 3})} t={lt} />
    {sc.items.map((it, i) => {
      const t = showAt(frame, sc.frames, i, n), x = x0 + i * step, up = i % 2 === 0;
      return (<g key={i}>
        <Rough d={gen.circle(x, 400, 26, {seed: 30 + i, stroke: RED, strokeWidth: 3, fill: '#ffc9c9', fillStyle: 'solid'})} t={t} />
        <Txt x={x} y={up ? 330 : 480} size={40} color={RED} anchor="middle" op={t}>{it.when}</Txt>
        {wrap(it.what, 16).slice(0, 2).map((l, k) => <Txt key={k} x={x} y={(up ? 230 : 530) + k * 36} size={28} anchor="middle" op={t}>{l}</Txt>)}
      </g>);
    })}
  </g>);
};

const FlowScene = ({sc, frame}) => {
  const n = sc.items.length, w = Math.min(230, (1140 - (n - 1) * 50) / n), gap = 50, total = n * w + (n - 1) * gap, x0 = (1280 - total) / 2;
  return (<g><Heading text={sc.heading} frame={frame} />
    {sc.items.map((it, i) => {
      const t = showAt(frame, sc.frames, i, n), x = x0 + i * (w + gap);
      return (<g key={i}>
        <Rough d={box(x, 300, w, 170, i, 40 + i)} t={t} />
        {wrap(it, Math.max(8, Math.floor(w / 17))).slice(0, 3).map((l, k) => <Txt key={k} x={x + w / 2} y={370 + k * 36} size={30} anchor="middle" op={t}>{l}</Txt>)}
        {i < n - 1 ? arrow(x + w + 6, 385, x + w + gap - 6, 385, 60 + i).map((d, k) => <Rough key={k} d={d} t={showAt(frame, sc.frames, i + 0.6, n)} />) : null}
      </g>);
    })}
  </g>);
};

const TableScene = ({sc, frame}) => {
  const n = sc.items.length, rowH = Math.min(95, 470 / Math.max(n, 1));
  return (<g><Heading text={sc.heading} frame={frame} />
    {sc.items.map((it, i) => {
      const t = showAt(frame, sc.frames, i, n), y = 175 + i * rowH;
      return (<g key={i}>
        <Rough d={gen.rectangle(110, y, 430, rowH - 14, {seed: 70 + i, stroke: INK, strokeWidth: 2, fill: FILLS[i % 5], fillStyle: 'hachure', hachureGap: 9})} t={t} />
        <Txt x={325} y={y + rowH / 2 + 4} size={34} anchor="middle" op={t}>{it[0]}</Txt>
        {arrow(560, y + rowH / 2 - 7, 640, y + rowH / 2 - 7, 80 + i).map((d, k) => <Rough key={k} d={d} t={t} />)}
        <Txt x={665} y={y + rowH / 2 + 4} size={34} color={BLUE} op={t}>{it[1]}</Txt>
      </g>);
    })}
  </g>);
};

const Scene = ({sc, topic, title}) => {
  const frame = useCurrentFrame();
  const body = sc.kind === 'title' ? <TitleScene topic={topic} title={title} frame={frame} />
    : sc.kind === 'timeline' ? <TimelineScene sc={sc} frame={frame} />
    : sc.kind === 'flow' ? <FlowScene sc={sc} frame={frame} />
    : sc.kind === 'table' ? <TableScene sc={sc} frame={frame} />
    : <BulletsScene sc={sc} frame={frame} />;
  return (<AbsoluteFill style={{backgroundColor: '#ffffff'}}>
    <svg width={1280} height={720}>{body}</svg>
    {sc.audio ? <Audio src={staticFile(sc.audio)} /> : null}
  </AbsoluteFill>);
};

export const Lesson = ({topic, title, scenes}) => {
  let at = 0;
  return (<AbsoluteFill style={{backgroundColor: '#fff'}}>
    {scenes.map((sc, i) => { const from = at; at += sc.frames; return (
      <Sequence key={i} from={from} durationInFrames={sc.frames}><Scene sc={sc} topic={topic} title={title} /></Sequence>); })}
  </AbsoluteFill>);
};
