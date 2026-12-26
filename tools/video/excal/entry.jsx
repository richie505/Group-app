// Real Excalidraw in a headless page: skeleton elements -> one SVG per reveal step (all on the same 1920x1080 canvas)
import {convertToExcalidrawElements, exportToSvg} from '@excalidraw/excalidraw';

window.renderSteps = async (skeleton, dark, files) => {
  const els = convertToExcalidrawElements(skeleton, {regenerateIds: false});
  // a frame-sized invisible box keeps every step's SVG on the same canvas
  const frame = convertToExcalidrawElements([{type: 'rectangle', id: '__frame', x: 0, y: 0, width: 1920, height: 1080, strokeColor: 'transparent', backgroundColor: 'transparent'}])[0];
  const steps = [...new Set(skeleton.map((s) => s.step ?? 0))].sort((a, b) => a - b);
  const stepOf = {};
  for (const s of skeleton) stepOf[s.id] = s.step ?? 0;
  // labels and arrow bindings created by the converter follow their container's step
  for (const e of els) if (stepOf[e.id] === undefined) stepOf[e.id] = stepOf[e.containerId] ?? 0;
  const out = [];
  for (const st of steps) {
    const mine = els.filter((e) => stepOf[e.id] === st);
    const svg = await exportToSvg({elements: [frame, ...mine], appState: {exportBackground: false, exportWithDarkMode: dark, exportPadding: 0, viewBackgroundColor: 'transparent'}, files: files || null, exportPadding: 0});
    out.push({step: st, svg: svg.outerHTML});
  }
  return out;
};
window.ready = true;
