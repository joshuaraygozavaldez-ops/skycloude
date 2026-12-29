// Dibujo del avión, colores y sonidos: los comparten todas las ventanas
// modo ligero, para teléfonos de gama baja: dibuja la mitad de veces, con menos puntos, y nada se mueve sin parar
const Ligero = (() => {
  const raf = window.requestAnimationFrame.bind(window), lee = Object.getOwnPropertyDescriptor(window, 'devicePixelRatio')?.get; let si = false;
  window.requestAnimationFrame = f => si ? setTimeout(() => raf(f), 34) : raf(f);
  if (lee) Object.defineProperty(window, 'devicePixelRatio', { configurable: true, get: () => si ? 1 : lee.call(window) });
  const pon = v => { v = !!v; if (v === si) return; si = v; document.documentElement.classList.toggle('ligero', v); dispatchEvent(new Event('resize')); };
  pon(navigator.deviceMemory <= 2); return { pon, get si() { return si; } };
})();
const COLORES = ['#A48BFF', '#4FD8B8', '#FF8A65', '#FF7EB6', '#FFB454', '#FF6B7A', '#5AB0FF', '#9BE35A', '#FFDD4A', '#DC78FF'], NOMBRES = ['Morado', 'Turquesa', 'Coral', 'Rosa', 'Naranja', 'Rojo', 'Azul', 'Lima', 'Amarillo', 'Violeta'];
const SOMBRA = ['#6E55D6', '#23977C', '#D2553A', '#D04A88', '#DB7F1C', '#C93348', '#2873C4', '#5CA322', '#C99A0A', '#9C3AC2'], BRILLO = ['#D9CDFF', '#C2F6EA', '#FFD0C2', '#FFD0E5', '#FFE2B8', '#FFCDD2', '#CDE6FF', '#DDF8C2', '#FFF3B8', '#F3D2FF'];
// lo que les falta a los WebView de 2020 y 2021
if (typeof Element !== 'undefined' && !Element.prototype.replaceChildren) Element.prototype.replaceChildren = function (...n) { while (this.lastChild) this.lastChild.remove(); this.append(...n); };
if (typeof CanvasRenderingContext2D !== 'undefined' && !CanvasRenderingContext2D.prototype.roundRect) CanvasRenderingContext2D.prototype.roundRect = function (x, y, w, h, r) { r = Math.min(+[].concat(r)[0] || 0, Math.abs(w) / 2, Math.abs(h) / 2); this.moveTo(x + r, y); this.arcTo(x + w, y, x + w, y + h, r); this.arcTo(x + w, y + h, x, y + h, r); this.arcTo(x, y + h, x, y, r); this.arcTo(x, y, x + w, y, r); this.closePath(); };
const TAU = Math.PI * 2, lerp = (a, b, t) => a + (b - a) * t, cl = (v, a, b) => Math.max(a, Math.min(b, v)), $ = i => document.getElementById(i);
// las pestañas escondidas siguen en su lugar: un dibujo solo se mueve si su pestaña es la que se ve
const seVe = e => { if (!e || document.hidden || !e.offsetParent) return false; const s = e.closest('section'); return !s || s.classList.contains('on'); };
// la punta está en 0,0: es donde toca
const AVION = [[0, 0], [1, .5], [.62, .6], [.66, .92], [.5, .72], [.44, 1]], PLIEGUE = [[0, 0], [.62, .6], [.5, .72]], ALA = [[0, 0], [1, .5], [.62, .6]], FLECHA = [[0, 0], [1, .42], [.53, .56], [.36, 1]];
const traza = (c, p, s) => { c.beginPath(); p.forEach(([x, y], i) => i ? c.lineTo(x * s, y * s) : c.moveTo(0, 0)); c.closePath(); };
// la flecha con tu propia imagen, ya recortada, o null. Es un cuadro con la punta a MARGEN de la esquina
let MIA = null; const MARGEN = .06;
function dibuja(c, s, col, avion, { luz = 0, vivo = 1 } = {}) {
  if (MIA) { const q = s / (1 - 2 * MARGEN); c.drawImage(MIA, -q * MARGEN, -q * MARGEN, q, q); return; }
  c.lineJoin = 'round'; const g = c.createLinearGradient(0, 0, s, s); g.addColorStop(0, BRILLO[col]); g.addColorStop(.35, COLORES[col]); g.addColorStop(1, SOMBRA[col]);
  if (avion) { traza(c, AVION, s); c.fillStyle = SOMBRA[col]; c.fill(); traza(c, ALA, s); c.fillStyle = g; c.fill(); traza(c, [[0, 0], [.5, .72], [.44, 1]], s); c.fillStyle = COLORES[col]; c.fill(); traza(c, PLIEGUE, s); c.fillStyle = SOMBRA[col]; c.fill(); traza(c, AVION, s); c.strokeStyle = `rgba(21,17,31,${.55 * vivo})`; c.lineWidth = Math.max(1, s * .035); c.stroke(); }
  else { traza(c, FLECHA, s); c.fillStyle = g; c.fill(); c.strokeStyle = '#fff'; c.lineWidth = Math.max(1.4, s * .06); c.stroke(); }
  if (luz) { c.globalAlpha = luz; traza(c, avion ? AVION : FLECHA, s); c.fillStyle = '#fff'; c.fill(); c.globalAlpha = 1; }
}
// sonidos hechos al momento, sin archivos
let AC = null, SON = true, golpe = 0;
const son = k => {
  if (!SON) return; try { AC = AC || new AudioContext(); } catch { return; } const t = AC.currentTime + .005, o = (f, f2, d, v, ty = 'sine', r = 0) => { const a = AC.createOscillator(), g = AC.createGain(); a.type = ty; a.frequency.setValueAtTime(f, t + r); a.frequency.exponentialRampToValueAtTime(f2, t + r + d); g.gain.setValueAtTime(0, t + r); g.gain.linearRampToValueAtTime(v, t + r + .006); g.gain.exponentialRampToValueAtTime(.0005, t + r + d); a.connect(g).connect(AC.destination); a.start(t + r); a.stop(t + r + d + .03); };
  const aire = (f, f2, d, v) => { const n = AC.sampleRate * d | 0, b = AC.createBuffer(1, n, AC.sampleRate), q = b.getChannelData(0); for (let i = 0; i < n; i++) q[i] = Math.random() * 2 - 1; const s = AC.createBufferSource(), l = AC.createBiquadFilter(), g = AC.createGain(); s.buffer = b; l.type = 'bandpass'; l.Q.value = 1.1; l.frequency.setValueAtTime(f, t); l.frequency.exponentialRampToValueAtTime(f2, t + d); g.gain.setValueAtTime(.0005, t); g.gain.linearRampToValueAtTime(v, t + d * .45); g.gain.exponentialRampToValueAtTime(.0005, t + d); s.connect(l).connect(g).connect(AC.destination); s.start(t); };
  if (k === 'vuela') aire(500, 1900, .3, .05); else if (k === 'toc') { golpe = (golpe + 1) % 4; o([620, 700, 780, 700][golpe], 190, .11, .16); o(1900, 900, .04, .05, 'triangle'); } else if (k === 'tecla') o(1500 + Math.random() * 500, 700, .03, .035, 'square'); else if (k === 'papel') { aire(1500 + Math.random() * 900, 5200, .16, .09); aire(5200, 2100, .09, .05); } else if (k === 'foto') { aire(3200, 900, .09, .13); o(1200, 700, .05, .05, 'square', .07); } else if (k === 'pide') { o(660, 655, .22, .12); o(990, 985, .34, .12, 'sine', .13); } else if (k === 'despega') { aire(220, 2600, 1.05, .15); [392, 523, 659, 784].forEach((f, i) => o(f, f * 1.002, .32, .075, 'triangle', .1 + i * .11)); } else if (k === 'aterriza') { aire(1700, 220, .7, .1); [659, 523, 392].forEach((f, i) => o(f, f * .998, .28, .06, 'triangle', i * .11)); } else if (k === 'listo') [784, 1047].forEach((f, i) => o(f, f, .24, .08, 'triangle', i * .09)); else if (k === 'mal') { o(260, 170, .24, .1, 'triangle'); } else if (k === 'boton') o(520, 760, .07, .06, 'triangle');
};
