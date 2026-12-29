// Skycloude 3.4: temas, estelas, chispas y todo lo nuevo del cielo. Lo comparten el teléfono, la compu y la página.
// Creado por JOSHUARAY432 (@djjshf46)
const QUIETO = matchMedia('(prefers-reduced-motion:reduce)').matches;
const rgba = (h, a) => `rgba(${parseInt(h.slice(1, 3), 16)},${parseInt(h.slice(3, 5), 16)},${parseInt(h.slice(5, 7), 16)},${a})`;

// ---------- temas: giran el tono de todos los colores de base
const TEMAS = { noche: ['Noche', 0, 1, 0], aurora: ['Aurora', -98, .95, 0], oceano: ['Océano', -44, 1.15, 0], dulce: ['Dulce', 50, 1.1, .01], atardecer: ['Atardecer', 92, 1.05, 0], espacio: ['Espacio', 0, .14, -.025], oro: ['Oro', 138, 1.12, .012, ['#FFE08A', '#FFB454', '#FF8A65']] };
const girar = (h, dh, ks, dl) => {
  const [r, g, b] = [1, 3, 5].map(i => parseInt(h.slice(i, i + 2), 16) / 255), M = Math.max(r, g, b), m = Math.min(r, g, b), d = M - m, l = (M + m) / 2;
  const H = (((!d ? 0 : M === r ? ((g - b) / d + 6) % 6 : M === g ? (b - r) / d + 2 : (r - g) / d + 4) * 60 + dh) % 360 + 360) % 360, s = cl((d ? d / (1 - Math.abs(2 * l - 1)) : 0) * ks, 0, 1), L = cl(l + dl, 0, 1);
  const C = (1 - Math.abs(2 * L - 1)) * s, X = C * (1 - Math.abs(H / 60 % 2 - 1)), k = L - C / 2, q = H < 60 ? [C, X, 0] : H < 120 ? [X, C, 0] : H < 180 ? [0, C, X] : H < 240 ? [0, X, C] : H < 300 ? [X, 0, C] : [C, 0, X];
  return '#' + q.map(v => Math.round((v + k) * 255).toString(16).padStart(2, '0')).join('');
};

// ---------- estelas del avión (las que se ven en esta app)
const ESTELAS = { puntos: 'Puntos', arcoiris: 'Arcoíris', estrellas: 'Estrellas', corazones: 'Corazones', burbujas: 'Burbujas', fuego: 'Fuego', galaxia: 'Galaxia', rayos: 'Rayos', hielo: 'Hielo' };
// lo secreto: primero lo tiene solo el admin, luego se anuncia y al final se suelta para todos desde el panel
const SECRETAS = { galaxia: ['estela', 'Estela Galaxia'], rayos: ['estela', 'Estela Rayos'], hielo: ['estela', 'Estela Hielo'], oro: ['tema', 'Tema Oro'] };
const forma = (c, x, y, r, a, p) => { c.save(); c.translate(x, y); c.rotate(a); c.scale(r, r); c.beginPath(); p(c); c.fill(); c.restore(); };
const P_ESTRELLA = c => { for (let i = 0; i < 10; i++) { const a = i * Math.PI / 5 - Math.PI / 2, q = i % 2 ? .45 : 1; c.lineTo(Math.cos(a) * q, Math.sin(a) * q); } c.closePath(); };
const P_CHISPA = c => { for (let i = 0; i < 8; i++) { const a = i * Math.PI / 4, q = i % 2 ? .24 : 1; c.lineTo(Math.cos(a) * q, Math.sin(a) * q); } c.closePath(); }, P_CRISTAL = c => { c.moveTo(0, -1); c.lineTo(.42, -.1); c.lineTo(0, 1); c.lineTo(-.42, -.1); c.closePath(); };
const BRAZO = [[.14, -.09], [.46, -.08], [.64, -.3], [.76, -.22], [.66, -.08], [1, -.07], [1, .07], [.66, .08], [.76, .22], [.64, .3], [.46, .08], [.14, .09]], P_COPO = c => { for (let i = 0; i < 6; i++) { const s = Math.sin(i * Math.PI / 3), k = Math.cos(i * Math.PI / 3); for (const [x, y] of BRAZO) c.lineTo(x * k - y * s, x * s + y * k); } c.closePath(); };
const NEBULA = ['#7A5CFF', '#C86BFF', '#4F9DFF', '#FF6BD6'], ASTRO = ['#FFFFFF', '#BFE3FF', '#FFD0F2', '#FFF3B8'], NIEVE = ['#FFFFFF', '#CDEBFF', '#8FD6FF', '#E6F7FF'];
// siempre da lo mismo para el mismo tramo y el mismo instante: así el rayo tiembla sin parpadear
const tiembla = (n, t, s) => { const v = Math.sin(n * 127.1 + t * 311.7 + s * 74.7) * 43758.5453; return (v - Math.floor(v)) * 2 - 1; };
const P_CORAZON = c => { c.moveTo(0, .9); c.bezierCurveTo(-1.5, -.1, -.8, -1.1, 0, -.35); c.bezierCurveTo(.8, -1.1, 1.5, -.1, 0, .9); };

// ---------- lo nuevo del cielo: auroras, estrellas fugaces, pueblo, faro, globos, aros y cohetes
const Extra = (() => {
  const az = Math.random; let fug = [], tf = 1.6, fue = [], chi = [], globos = null, casas = null, ult = null, vez = 0, lim = 268;
  // nubecita de galaxia: brilla al centro y se pierde en la orilla
  const vaho = (c, x, y, r, col, a) => { if (r <= 0 || a <= .01) return; const g = c.createRadialGradient(x, y, 0, x, y, r); g.addColorStop(0, rgba(col, .62 * a)); g.addColorStop(.45, rgba(col, .3 * a)); g.addColorStop(1, rgba(col, 0)); c.globalAlpha = 1; c.fillStyle = g; c.fillRect(x - r, y - r, r * 2, r * 2); };
  // nieve con orilla azul, para que se vea también sobre fondos claros
  const nieve = (c, x, y, r, a, p, col) => { const al = c.globalAlpha; c.save(); c.translate(x, y); c.rotate(a); c.scale(r, r); c.beginPath(); p(c); c.strokeStyle = '#3F9AE0'; c.lineWidth = .26; c.lineJoin = 'round'; c.globalAlpha = al * .65; c.stroke(); c.globalAlpha = al; c.fillStyle = col; c.fill(); c.restore(); };
  const punto = (c, x, y, r) => { c.beginPath(); c.arc(x, y, Math.max(0, r), 0, TAU); c.fill(); };
  const atras = (c, W, H, T, dt, alt, trab, top, px, py) => {
    // cintas de aurora: orilla de abajo nítida, se desvanecen hacia arriba
    const tono = Tema.tonos, n = 14;
    if (!Extra.real) for (let i = 0; i < 3; i++) {
      const y0 = 118 + top + i * 30 + Math.sin(T * .27 + i * 2) * 12 - py * 12, h = 96 + i * 14, f = (.13 + alt * .16) * (1 + Math.sin(T * .8 + i * 1.9) * .25), g = c.createLinearGradient(0, y0 - h, 0, y0 + 22);
      g.addColorStop(0, rgba(tono[i], 0)); g.addColorStop(.72, rgba(tono[i], f)); g.addColorStop(1, rgba(tono[i], f * 1.7)); c.fillStyle = g; c.beginPath(); c.moveTo(-30, y0 - h);
      for (let j = 0; j <= n; j++) { const x = j / n * (W + 60) - 30; c.lineTo(x - px * 14 * (i + 1), y0 + Math.sin(j * .62 + T * (.42 + i * .13) + i * 2.1) * 15 + Math.sin(j * 1.5 - T * .7) * 5); }
      c.lineTo(W + 30, y0 - h); c.fill();
    }
    // estrellas fugaces
    if (!QUIETO && (tf -= dt) < 0) { tf = 1.8 + az() * 4; fug.push({ x: W * (.25 + az() * .95), y: top + 14 + az() * 90, v: 0, m: .7 + az() * .5, s: 330 + az() * 260 }); }
    fug = fug.filter(q => (q.v += dt) < q.m); c.lineCap = 'round';
    for (const q of fug) { const x = q.x - q.s * q.v, y = q.y + q.s * q.v * .36, a = Math.sin(q.v / q.m * Math.PI), g = c.createLinearGradient(x, y, x + 78, y - 28); g.addColorStop(0, `rgba(255,255,255,${a})`); g.addColorStop(1, 'rgba(255,255,255,0)'); c.strokeStyle = g; c.lineWidth = 2.2; c.beginPath(); c.moveTo(x, y); c.lineTo(x + 78, y - 28); c.stroke(); }
    // cohetes de fiesta
    for (const q of fue) { if ((q.d -= dt) > 0) continue; q.v = Math.min(1, q.v + dt * 1.7); const y = lerp(q.y, q.y1, 1 - (1 - q.v) ** 3); c.fillStyle = q.c; for (let i = 0; i < 4; i++) { c.globalAlpha = 1 - i * .24; punto(c, q.x, y + i * 7 * (1 - q.v), 2.4 - i * .4); } if (q.v >= 1) for (let i = 0; i < 30; i++) { const a = i / 30 * TAU, v = 70 + (i % 3) * 38 + az() * 24; chi.push({ x: q.x, y, vx: Math.cos(a) * v, vy: Math.sin(a) * v, v: 0, m: .8 + az() * .6, c: i % 4 ? q.c : '#FFFFFF' }); } }
    fue = fue.filter(q => q.v < 1); chi = chi.filter(q => (q.v += dt) < q.m);
    for (const q of chi) { q.x += q.vx * dt; q.y += q.vy * dt; q.vx *= 1 - 1.5 * dt; q.vy = q.vy * (1 - 1.5 * dt) + 70 * dt; const k = 1 - q.v / q.m; c.globalAlpha = k * (.7 + .3 * Math.sin(q.v * 40)); c.fillStyle = q.c; punto(c, q.x, q.y, .8 + 1.9 * k); } c.globalAlpha = 1;
  };
  const medio = (c, W, H, T, dt, alt, trab, top, px, py, sy, ax, ay, vx) => {
    if (alt < .98 && !Extra.real) {
      // pueblito junto a la pista, con ventanas que se prenden y se apagan
      casas = casas || Array.from({ length: 17 }, (_, i) => ({ x: i / 17 + az() * .02, w: 10 + az() * 10, h: 9 + az() * 21, v: Array.from({ length: 6 }, az) })); const b = sy + 11 - py * 8; c.globalAlpha = 1 - alt * .7;
      for (const e of casas) { const x = e.x * (W + 30) - 15 - px * 22; if (x + e.w > vx - 26 && x < vx + 26) continue; c.fillStyle = Tema.color('#191330'); c.fillRect(x, b - e.h, e.w, e.h); let k = 0; for (let yy = b - e.h + 4; yy < b - 5 && k < 6; yy += 6) for (let xx = x + 3; xx < x + e.w - 3 && k < 6; xx += 5) { const on = Math.sin(T * .35 + e.v[k++] * 50); if (on > -.35) { c.fillStyle = on > .85 ? '#FFFFFF' : '#FFD98A'; c.fillRect(xx, yy, 2.2, 2.6); } } }
      // torre con faro que da vueltas
      const tx = W * .115 - px * 22, ty = b - 48, g = Math.cos(T * 1.1); c.globalAlpha = (1 - alt) * .42 * Math.abs(g); { const l = c.createLinearGradient(tx, 0, tx + g * 170 + .01, 0); l.addColorStop(0, '#FFF6D8'); l.addColorStop(1, 'rgba(255,246,216,0)'); c.fillStyle = l; } c.beginPath(); c.moveTo(tx, ty); c.lineTo(tx + g * 170, ty - 20); c.lineTo(tx + g * 170, ty + 16); c.fill();
      c.globalAlpha = 1 - alt * .7; c.fillStyle = Tema.color('#191330'); c.fillRect(tx - 3, b - 42, 6, 42); c.beginPath(); c.moveTo(tx - 11, b - 52); c.lineTo(tx + 11, b - 52); c.lineTo(tx + 7, b - 40); c.lineTo(tx - 7, b - 40); c.fill(); c.fillStyle = '#FFD98A'; c.fillRect(tx - 7, b - 50, 14, 5); if (Math.sin(T * 4) > 0) { c.fillStyle = '#FF6B7A'; punto(c, tx, b - 55, 2.4); } c.globalAlpha = 1;
    }
    // globos aerostáticos: salen a pasear cuando estás en el aire
    if (!(vez++ % 50)) { if (window.CIELO) lim = CIELO.lim ? CIELO.lim(W, H) : 268; else { const t = $('est').getBoundingClientRect(); if (t.width) lim = Math.max(130, t.top - top - 44); } } // no pasan detrás del texto
    if (alt > .03 && !Extra.real) {
      globos = globos || [{ x: .13, y: .16, s: 1, c: 1 }, { x: .93, y: .58, s: .72, c: 3 }, { x: .42, y: .95, s: .52, c: 4 }];
      for (const g of globos) {
        g.x -= dt * .007 * g.s * (1 + trab * 9); if (g.x < -.2) { g.x = 1.2; g.y = az(); g.c = az() * COLORES.length | 0; }
        const lb = window.CIELO?.libre?.(W) || 0, x = W * (lb + (1 - lb) * g.x) - px * 30 * g.s, y = lerp(84, lim, g.y) + top + Math.sin(T * .8 + g.x * 8) * 7 - py * 22 * g.s + (1 - alt) * 260, r = 23 * g.s; c.globalAlpha = alt * (lb ? cl((g.x + .18) * 5, 0, 1) : 1); c.save(); c.translate(x, y); c.rotate(Math.sin(T * .9 + g.y * 5) * .05);
        c.strokeStyle = BRILLO[g.c]; c.lineWidth = 1; c.beginPath(); c.moveTo(-r * .5, r * .8); c.lineTo(-r * .2, r * 1.6); c.moveTo(r * .5, r * .8); c.lineTo(r * .2, r * 1.6); c.stroke();
        const globo = () => { c.beginPath(); c.arc(0, 0, r, Math.PI * .82, Math.PI * .18); c.quadraticCurveTo(r * .62, r * .98, r * .26, r * 1.16); c.lineTo(-r * .26, r * 1.16); c.quadraticCurveTo(-r * .62, r * .98, -r * .81, r * .54); }; globo(); c.fillStyle = COLORES[g.c]; c.fill();
        c.save(); globo(); c.clip(); c.fillStyle = BRILLO[g.c]; for (const k of [-1, 1]) { c.beginPath(); c.ellipse(k * r * .62, 0, r * .2, r * 1.25, 0, 0, TAU); c.fill(); } c.beginPath(); c.ellipse(0, 0, r * .2, r * 1.25, 0, 0, TAU); c.fill(); c.restore();
        c.fillStyle = SOMBRA[4]; c.beginPath(); c.roundRect ? c.roundRect(-r * .27, r * 1.56, r * .54, r * .36, 2) : c.rect(-r * .27, r * 1.56, r * .54, r * .36); c.fill(); const fl = .6 + .4 * Math.abs(Math.sin(T * 9 + g.x * 30)); c.fillStyle = '#FFE08A'; punto(c, 0, r * 1.36, r * .11 * fl + .8); c.restore();
      } c.globalAlpha = 1;
    }
    aros(c, W, T, trab, ax, ay, 1);
  };
  // aros que el avión atraviesa mientras trabaja: media vuelta va detrás de él y media adelante
  const aros = (c, W, T, trab, x, y, atr) => { if (trab < .02 || x == null) return; c.lineCap = 'round'; for (let i = 0; i < 3; i++) { const p = (T * .62 + i / 3) % 1, X = x + (1 - 2 * p) * W * .85, k = Math.sin(p * Math.PI); c.globalAlpha = trab * k; c.strokeStyle = i % 2 ? '#FFFFFF' : COLORES[(i * 3 + 4) % COLORES.length]; c.lineWidth = 5; c.beginPath(); atr ? c.ellipse(X, y, 17, 58, 0, -Math.PI / 2, Math.PI / 2) : c.ellipse(X, y, 17, 58, 0, Math.PI / 2, Math.PI * 1.5); c.stroke(); } c.globalAlpha = 1; };
  const llama = (c, n) => { c.beginPath(); c.moveTo(n * 2.5, 0); c.bezierCurveTo(n * 1.35, n * .28, n * .8, n, 0, n); c.arc(0, 0, n, Math.PI / 2, Math.PI * 1.5); c.bezierCurveTo(n * .8, -n, n * 1.35, -n * .28, n * 2.5, 0); c.fill(); };
  // k va de 1 (recién salida) a 0
  const estela = (c, q, k, acc, T) => {
    const e = Tema.estela, r = 1.4 + 3.4 * k, n = q.n || 0;
    if (e === 'arcoiris') { const a = ult; ult = { c, x: q.x, y: q.y, n, k }; if (!a || a.c !== c || Math.abs(a.n - n) > 2 || a.n === n) return; const g1 = 3.4 * (.45 + a.k * .55), g2 = 3.4 * (.45 + k * .55); for (let i = 0; i < 5; i++) { c.fillStyle = ['#FF6B7A', '#FFB454', '#FFDD4A', '#9BE35A', '#5AB0FF'][i]; c.beginPath(); c.moveTo(a.x, a.y + (i - 2.5) * g1); c.lineTo(q.x, q.y + (i - 2.5) * g2); c.lineTo(q.x, q.y + (i - 1.5) * g2); c.lineTo(a.x, a.y + (i - 1.5) * g1); c.fill(); } }
    else if (e === 'estrellas') { c.fillStyle = n % 3 ? acc : '#FFF3B8'; forma(c, q.x, q.y + Math.sin(n * 1.7) * 6 * (1 - k), 2 + 5.5 * k, n + T * 2, P_ESTRELLA); }
    else if (e === 'corazones') { if (n % 2) return; c.fillStyle = n % 4 ? '#FF7EB6' : '#FF6B7A'; forma(c, q.x, q.y - (1 - k) * 22 + Math.sin(n + T * 3) * 3, 3 + 4 * k, Math.sin(n + T * 2) * .3, P_CORAZON); }
    else if (e === 'burbujas') { if (n % 2) return; c.strokeStyle = n % 4 ? '#CDE6FF' : acc; c.lineWidth = 1.5; c.beginPath(); c.arc(q.x, q.y - (1 - k) * 30 + Math.sin(n * 2.3) * 7, 2 + (1 - k) * 8, 0, TAU); c.stroke(); }
    else if (e === 'fuego') { const a = ult, al = c.globalAlpha, g = a && a.c === c && n - a.n === 1 ? Math.atan2(a.y - q.y, a.x - q.x) : Math.PI - .25, s = (7.6 + n * 7 % 4 * 1.4) * (.3 + .75 * Math.sin(Math.min(1, k * 1.1) * 2.3 + .3)); ult = { c, x: q.x, y: q.y, n, k }; c.save(); c.translate(q.x, q.y + Math.sin(n * 2.1 + T * 9) * (2 + 7 * (1 - k))); c.rotate(g + Math.sin(n * 1.3 + T * 8) * .4); c.fillStyle = k > .7 ? '#FFC23C' : k > .4 ? '#FF7A29' : '#E23B2E'; c.globalAlpha = Math.min(1, al * 1.15); llama(c, s); c.fillStyle = k > .58 ? '#FFF6C4' : '#FFD447'; c.globalAlpha = Math.min(1, al * 1.1) * Math.min(1, k * 2.2); llama(c, s * .54); c.restore(); }
    else if (e === 'galaxia') { const al = c.globalAlpha, v = 1 - k, g = T * 2.6 + n * .9; if (n % 2 === 0) vaho(c, q.x, q.y + Math.sin(n) * 5 * v, 10 + 13 * v, NEBULA[n / 2 % 4], al); if (n % 3) { c.globalAlpha = al * (.55 + .45 * Math.sin(T * 9 + n * 2)); c.fillStyle = ASTRO[n % 4]; forma(c, q.x + Math.cos(g) * (3 + 8 * v), q.y + Math.sin(g) * (3 + 8 * v), 2.4 + 4.4 * k, n + T, P_CHISPA); } c.globalAlpha = al; }
    else if (e === 'hielo') { if (n % 2) return; nieve(c, q.x + Math.sin(T * 2 + n) * 5 * (1 - k), q.y + (1 - k) * 18, 4 + 4.5 * k, n + T * 1.3, n % 8 === 6 ? P_CRISTAL : P_COPO, NIEVE[n / 2 % 4]); }
    else if (e === 'rayos') { const a = ult, t = Math.floor(T * 20), al = c.globalAlpha; ult = { c, x: q.x, y: q.y, n, k }; if (!a || a.c !== c || n - a.n !== 1) return; c.lineCap = 'round'; for (const h of [1, 0]) { const f = (p, m, z, s) => p + tiembla(m, t, h + s) * 11 * Math.min(1, (1 - z) * 3.4), x1 = f(a.x, a.n, a.k, 0), y1 = f(a.y, a.n, a.k, 5), x2 = f(q.x, n, k, 0), y2 = f(q.y, n, k, 5); c.beginPath(); c.moveTo(x1, y1); c.lineTo(x2, y2); c.strokeStyle = h ? '#5AB0FF' : acc; c.globalAlpha = al * .34; c.lineWidth = 2 + 6.5 * k; c.stroke(); c.strokeStyle = h ? '#D9F1FF' : '#FFFFFF'; c.globalAlpha = Math.min(1, al * 1.2); c.lineWidth = .8 + 1.7 * k; c.stroke(); } c.globalAlpha = al; }
    else { c.fillStyle = acc; punto(c, q.x, q.y, r); }
  };
  // arcoíris grande del cielo: una sola cinta que sale de la cola, ondea y se desvanece
  const cinta = (c, humo, cola, T) => {
    const p = humo.map(q => { const k = q.v / q.m; return { x: q.x, y: q.y + Math.sin(q.n * .3 + T * 4) * 7 * k, g: 3.9 - 1.5 * k }; }); if (cola) p.push({ x: cola[0], y: cola[1], g: 3.9 }); for (let i = p.length - 1; i > 0; i--) if (Math.hypot(p[i].x - p[i - 1].x, p[i].y - p[i - 1].y) > 46) { p.splice(0, i); break; } const n = p.length; if (n < 3) return; // si el avión brinca de lugar, la cinta empieza de nuevo
    p.forEach((q, i) => { const a = p[Math.max(0, i - 2)], b = p[Math.min(n - 1, i + 2)], dx = b.x - a.x, dy = b.y - a.y, d = Math.hypot(dx, dy) || 1; q.nx = -dy / d; q.ny = dx / d; });
    const x0 = p[0].x, x1 = Math.max(p[n - 1].x, x0 + 1), v = humo.length ? 1 - humo[humo.length - 1].v / humo[humo.length - 1].m : 1; c.globalAlpha = cola ? 1 : v;
    ['#FF6B7A', '#FFB454', '#FFDD4A', '#9BE35A', '#5AB0FF'].forEach((col, i) => {
      const g = c.createLinearGradient(x0, 0, x1, 0), A = i - 2.5, B = i - 1.45; g.addColorStop(0, rgba(col, 0)); g.addColorStop(.5, rgba(col, .8)); g.addColorStop(1, rgba(col, .96)); c.fillStyle = g; c.beginPath();
      for (let j = 0; j < n; j++) c.lineTo(p[j].x + p[j].nx * A * p[j].g, p[j].y + p[j].ny * A * p[j].g); for (let j = n - 1; j >= 0; j--) c.lineTo(p[j].x + p[j].nx * B * p[j].g, p[j].y + p[j].ny * B * p[j].g); c.fill();
    }); c.globalAlpha = 1;
  };
  // la misma estela que la flecha deja sobre el teléfono (Estela.java), para las pantallas de estilo. x,y es la punta y ang hacia dónde vuela
  const rastro = () => {
    let cin = [], par = [], px = null, py = 0, tx = 0, ty = 0, resto = 0, era = '', cu = 0; const AMOR = ['#FF7EB6', '#FF5C8A', '#FFB3D1', '#FF6B7A'];
    const nace = (e, x, y, ux, uy, d) => {
      const p = { x: x + (az() - .5) * 6 * d, y: y + (az() - .5) * 6 * d, t: 0, r: az() * TAU, k: az() * 4 | 0 }, v = (a, b, m, s, w) => { p.vx = a * d; p.vy = b * d; p.m = m; p.s = s * d; p.w = w; };
      if (e === 'fuego') { const f = 46 + az() * 74; v(ux * f + (az() - .5) * 40, uy * f + (az() - .5) * 40 - 14, .36 + az() * .36, 5.2 + az() * 5.6, 0); } else if (e === 'estrellas') v(ux * 26 + (az() - .5) * 56, uy * 26 + (az() - .5) * 56, .75 + az() * .5, 4.6 + az() * 5, (az() - .5) * 4.5); else if (e === 'corazones') v((az() - .5) * 34, -34 - az() * 40, .95 + az() * .5, 6.5 + az() * 5.5, az() * 6); else if (e === 'burbujas') v((az() - .5) * 30, -24 - az() * 42, .95 + az() * .55, 3.6 + az() * 6.4, az() * 6); else if (e === 'galaxia') (p.f = az() < .42) ? v(ux * 14 + (az() - .5) * 16, uy * 14 + (az() - .5) * 16, .8 + az() * .5, 7 + az() * 6, 0) : v(ux * 20 + (az() - .5) * 34, uy * 20 + (az() - .5) * 34, .7 + az() * .6, 4 + az() * 5, az() * 6); else if (e === 'hielo') v(ux * 10 + (az() - .5) * 30, 14 + az() * 34, .9 + az() * .55, 6 + az() * 5.4, (az() - .5) * 3.4); else v(0, 0, .5 + az() * .3, 2.8 + az() * 2.2, 0); par.push(p);
    };
    const arco = (c, dt, d, ux, uy, x, y, largo, T) => {
      cin = cin.filter(q => (q.t += dt) < .95); const f = 1 - Math.min(1, dt * 1.4); for (const q of cin) { q.x += q.vx * dt; q.y += q.vy * dt; q.vx *= f; q.vy *= f; }
      const tr = cl(Math.floor(largo / 9), 1, 6); for (let i = 1; i <= tr; i++) { const u = i / tr; cin.push({ x: lerp(tx, x, u), y: lerp(ty, y, u), vx: ux * 78 * d, vy: uy * 78 * d, t: (1 - u) * dt, n: cu++ }); } if (cin.length > 120) cin.splice(0, cin.length - 120); const n = cin.length; if (n < 3) return;
      const liso = cin.map((q, i) => { let a = 0, b = 0, h = 0; const m = Math.min(4, i, n - 1 - i); for (let g = -m; g <= m; g++) { const f = 5 - Math.abs(g); a += cin[i + g].x * f; b += cin[i + g].y * f; h += f; } return { x: a / h, y: b / h, t: q.t, n: q.n }; });
      const p = liso.map((q, i) => { const a = liso[Math.max(0, i - 2)], b = liso[Math.min(n - 1, i + 2)], dx = b.x - a.x, dy = b.y - a.y, h = Math.hypot(dx, dy) || 1, nx = -dy / h, ny = dx / h, k = q.t / .95, on = Math.sin(q.n * .16 - T * 10.5) * 3.4 * d * Math.min(1, k * 2.6); return { x: q.x + nx * on, y: q.y + ny * on, nx, ny, g: 3.5 * d * (1 - k) ** .72 }; });
      ['#FF6B7A', '#FFB454', '#FFDD4A', '#9BE35A', '#5AB0FF'].forEach((col, i) => { const A = i - 2.5, B = i - 1.42; c.fillStyle = col; c.beginPath(); for (let j = 0; j < n; j++) c.lineTo(p[j].x + p[j].nx * A * p[j].g, p[j].y + p[j].ny * A * p[j].g); for (let j = n - 1; j >= 0; j--) c.lineTo(p[j].x + p[j].nx * B * p[j].g, p[j].y + p[j].ny * B * p[j].g); c.fill(); });
    };
    // relámpago: dos hilos que tiemblan por donde pasó la flecha, con chispas que se abren
    const rayo = (c, dt, d, ux, uy, x, y, largo, T, col) => {
      cin = cin.filter(q => (q.t += dt) < .5); const f = 1 - Math.min(1, dt * 1.4); for (const q of cin) { q.x += q.vx * dt; q.y += q.vy * dt; q.vx *= f; q.vy *= f; }
      resto = Math.min(24, resto + (dt * 120 + largo) / 9); const cu0 = Math.floor(resto); for (let i = 1; i <= cu0; i++) { const u = i / cu0; cin.push({ x: lerp(tx, x, u), y: lerp(ty, y, u), vx: ux * 118 * d, vy: uy * 118 * d, t: (1 - u) * dt, n: cu++ }); } resto -= cu0; const n = cin.length; if (n < 2) return; const tk = Math.floor(T * 22);
      c.lineCap = 'round'; for (const h of [1, 0]) { const p = cin.map(q => { const k = q.t / .5, a = 9 * d * Math.min(1, k * 4.5); return [q.x + tiembla(q.n, tk, h) * a, q.y + tiembla(q.n, tk, h + 5) * a, 1 - k, q.n]; }); p.push([x, y, 1, cu]);
        for (const capa of [0, 1]) for (let j = 1; j < p.length; j++) { const [ax, ay, az1] = p[j - 1], [bx, by, z, m] = p[j]; c.beginPath(); c.moveTo(ax, ay); c.lineTo(bx, by); c.strokeStyle = capa ? h ? '#D9F1FF' : '#FFFFFF' : h ? '#5AB0FF' : COLORES[col]; c.globalAlpha = capa ? .96 * Math.min(1, z * 1.8) : .32 * Math.min(1, z * 1.6); c.lineWidth = capa ? (.7 + 1.5 * z) * d : (2 + 6 * z) * d; c.stroke(); if (capa && tiembla(m, tk, 9) > .62) { const g = tiembla(m, tk, 11) * Math.PI, l = (8 + 8 * z) * d, mx = ax + Math.cos(g) * l * .5 + tiembla(m, tk, 13) * 3 * d, my = ay + Math.sin(g) * l * .5; c.beginPath(); c.moveTo(ax, ay); c.lineTo(mx, my); c.lineTo(ax + Math.cos(g) * l, ay + Math.sin(g) * l); c.lineWidth = (.6 + .7 * z) * d; c.stroke(); } } }
    };
    return { paso(c, e, x, y, ang, lado, d, dt, T, col) {
      const ux = -Math.cos(ang), uy = -Math.sin(ang), qx = x + ux * lado * .6, qy = y + uy * lado * .6; if (px === null || e !== era || Math.hypot(x - px, y - py) > 300 * d) { cin = []; par = []; resto = 0; tx = qx; ty = qy; era = e; } px = x; py = y; const largo = Math.hypot(qx - tx, qy - ty) / d; c.save(); c.globalAlpha = .96;
      if (e === 'arcoiris') arco(c, dt, d, ux, uy, qx, qy, largo, T); else if (e === 'rayos') rayo(c, dt, d, ux, uy, qx, qy, largo, T, col); else {
        const arde = e === 'fuego', quieta = { fuego: 70, estrellas: 7, corazones: 4.5, burbujas: 5.5, galaxia: 18, hielo: 7 }[e] || 0, cada = { fuego: 3.2, estrellas: 13, corazones: 18, burbujas: 15, galaxia: 4.6, hielo: 12 }[e] || 15; resto = Math.min(16, resto + dt * quieta + largo / cada); while (resto >= 1) { resto--; const u = az(), at = arde ? (az() * .5 - .3) * lado : 0, la = arde ? (az() - .5) * lado * .34 : 0; nace(e, lerp(tx, qx, u) + ux * at - uy * la, lerp(ty, qy, u) + uy * at + ux * la, ux, uy, d); if (arde && largo > 2) { const p = par[par.length - 1]; p.t = az() * .4 * p.m; } }
        par = par.filter(p => (p.t += dt) < p.m); for (const p of par) { p.x += p.vx * dt; p.y += p.vy * dt; if (e === 'fuego') p.vy -= 95 * d * dt; }
        if (e === 'fuego') { for (let i = 3; i; i--) { c.globalAlpha = .08; c.fillStyle = '#FF8A2A'; punto(c, qx, qy, lado * .2 * i * (1 + .12 * Math.sin(T * 21))); } for (const capa of [0, 1]) for (const p of par) { const z = 1 - p.t / p.m, n = p.s * (.32 + .68 * z) * Math.min(1, .45 + p.t / .07); c.save(); c.translate(p.x, p.y); c.rotate(Math.atan2(p.vy, p.vx)); c.fillStyle = capa ? z > .52 ? '#FFF6C4' : '#FFD447' : z > .66 ? '#FFC23C' : z > .34 ? '#FF7A29' : '#E23B2E'; c.globalAlpha = capa ? .94 * Math.min(1, z * 1.5) : .88 * Math.min(1, z * 2.4); llama(c, capa ? n * .54 : n); c.restore(); } }
        else if (e === 'galaxia') { for (const p of par) if (p.f) { const z = 1 - p.t / p.m; vaho(c, p.x, p.y, p.s * (1 + 1.1 * (1 - z)), NEBULA[p.k], Math.min(1, z * 1.7) * Math.min(1, p.t / .1)); } for (const p of par) if (!p.f) { const z = 1 - p.t / p.m, g = p.t * 5 + p.w, l = 6 * d * (1 - z); c.globalAlpha = (.45 + .55 * Math.abs(Math.sin(p.t * 8 + p.w))) * Math.min(1, z * 2.2); c.fillStyle = ASTRO[p.k]; forma(c, p.x + Math.cos(g) * l, p.y + Math.sin(g) * l, p.s * Math.min(1, p.t / .12) * (.5 + .5 * z), p.r + p.t, P_CHISPA); } }
        else for (const p of par) { const z = 1 - p.t / p.m, sale = Math.min(1, p.t / .12); c.globalAlpha = .98 * Math.min(1, z * 2.1); if (e === 'estrellas') { c.fillStyle = ['#FFDD4A', '#FFF3B8', BRILLO[col], COLORES[col]][p.k]; forma(c, p.x, p.y, p.s * sale * (.45 + .55 * z), p.r + p.w * p.t, P_ESTRELLA); } else if (e === 'corazones') { c.fillStyle = AMOR[p.k]; forma(c, p.x + Math.sin(p.t * 5 + p.w) * 4 * d, p.y, p.s * sale * (.7 + .3 * z), Math.sin(p.t * 4 + p.w) * .24, P_CORAZON); } else if (e === 'hielo') { nieve(c, p.x + Math.sin(p.t * 3 + p.w) * 5 * d, p.y, p.s * sale * (.62 + .38 * z), p.r + p.w * p.t, p.k === 2 ? P_CRISTAL : P_COPO, NIEVE[p.k]); } else if (e === 'burbujas') { const n = p.s * sale * (z < .14 ? 1 + (.14 - z) * 3.4 : 1), al = z < .14 ? z / .14 : 1, bx = p.x + Math.sin(p.t * 4 + p.w) * 5 * d; c.fillStyle = BRILLO[col]; c.globalAlpha = .25 * al; punto(c, bx, p.y, n); c.globalAlpha = .92 * al; c.strokeStyle = p.k % 2 ? '#CDE6FF' : BRILLO[col]; c.lineWidth = 1.6 * d; c.beginPath(); c.arc(bx, p.y, n, 0, TAU); c.stroke(); c.fillStyle = '#FFFFFF'; punto(c, bx - n * .36, p.y - n * .38, n * .2); } else { c.fillStyle = COLORES[col]; punto(c, p.x, p.y, p.s * (.35 + .65 * z)); } } }
      c.restore(); tx = qx; ty = qy;
    } };
  };
  const cohetes = (W, H) => { if (!QUIETO) for (let i = 0; i < 6; i++) fue.push({ x: W * (.12 + az() * .76), y: H * .42, y1: 60 + az() * 130, d: i * .24, v: 0, c: COLORES[az() * COLORES.length | 0] }); };
  return { atras, medio, frente: (c, W, T, trab, x, y) => aros(c, W, T, trab, x, y, 0), estela, cinta, rastro, cohetes };
})();

// ---------- el tema puesto y las chispas al tocar
const Tema = (() => {
  let T = TEMAS.noche, cache = new Map(); const M = { cual: 'noche', estela: 'puntos', col: 0, tonos: [] };
  M.color = h => { let v = cache.get(h); if (!v) cache.set(h, v = T[1] || T[2] !== 1 || T[3] ? girar(h, T[1], T[2], T[3]) : h); return v; };
  M.pon = k => { M.cual = TEMAS[k] ? k : 'noche'; T = TEMAS[M.cual]; cache = new Map(); const r = document.documentElement.style, q = M.color; for (const [v, h] of [['--f', '#15111F'], ['--t', '#221B33'], ['--k', '#30274A'], ['--l', '#3D3260'], ['--s', '#C3B9DD'], ['--m', '#A79CC6']]) r.setProperty(v, q(h)); r.setProperty('--ca', rgba(q('#221B33'), .93)); r.setProperty('--cb', rgba(q('#221B33'), .8)); r.setProperty('--oa', rgba(q('#30274A'), .92)); M.tonos = T[4] || ['#4FD8B8', '#A48BFF', '#FF7EB6'].map(h => girar(h, T[1], Math.max(.35, T[2]), 0)); };
  M.acento = i => { M.col = i; const r = document.body.style; r.setProperty('--c', COLORES[i]); r.setProperty('--c2', COLORES[(i + 1) % COLORES.length]); r.setProperty('--cc', BRILLO[i]); };
  M.pon('noche');
  // botón con una muestra del tema
  M.boton = k => { const [n, h, s, l] = TEMAS[k], b = document.createElement('button'), q = c => girar(c, h, s, l), t = document.createElement('span'); b.dataset.t = k; b.type = 'button'; b.setAttribute('role', 'radio'); b.style.background = `radial-gradient(circle at 76% 26%,#fff 0 5px,transparent 6px),linear-gradient(${q('#1D1638')},${q('#3A2C6B')} 45%,${q('#6E55D6')} 82%,${q('#A48BFF')})`; t.textContent = n; b.append(t); return b; };
  const X = $('chis'), x = X.getContext('2d'); let ps = [], corre = false, ut = 0;
  const mide = () => { const D = Math.min(2, devicePixelRatio || 1); X.width = innerWidth * D; X.height = innerHeight * D; x.setTransform(D, 0, 0, D, 0, 0); }; addEventListener('resize', mide); mide();
  const cuadro = t => { const dt = cl((t - ut) / 1000, 0, .05); ut = t; x.clearRect(0, 0, innerWidth, innerHeight); ps = ps.filter(p => (p.v += dt) < p.m); for (const p of ps) { const k = 1 - p.v / p.m; x.globalAlpha = Math.min(1, k * 1.5); if (p.R) { x.strokeStyle = p.c; x.lineWidth = 5 * k; x.beginPath(); x.arc(p.x, p.y, p.R * (1 - k * k), 0, TAU); x.stroke(); continue; } p.x += p.vx * dt; p.y += p.vy * dt; p.vy += 520 * dt; x.fillStyle = p.c; forma(x, p.x, p.y, p.s * (.4 + k * .6), p.a + p.v * p.g, p.f); } x.globalAlpha = 1; if (ps.length) requestAnimationFrame(cuadro); else corre = false; };
  const P_GOTA = c => { c.moveTo(1, 0); c.lineTo(-.7, .75); c.lineTo(-.3, 0); c.lineTo(-.7, -.75); c.closePath(); };
  const brota = (px, py, n, f) => { if (QUIETO) return; const col = COLORES[M.col]; ps.push({ x: px, y: py, v: 0, m: .45, R: 20 + n * 2, c: col }); for (let i = 0; i < n; i++) { const a = Math.random() * TAU, v = (90 + Math.random() * 210) * (f || 1); ps.push({ x: px, y: py, vx: Math.cos(a) * v, vy: Math.sin(a) * v - 90, v: 0, m: .45 + Math.random() * .45, s: 4 + Math.random() * 5, a, g: (Math.random() - .5) * 14, c: i % 3 ? COLORES[Math.random() * COLORES.length | 0] : col, f: [P_GOTA, P_ESTRELLA, P_CORAZON][M.estela === 'corazones' ? 2 : i % 2] }); } if (!corre) { corre = true; ut = performance.now(); requestAnimationFrame(cuadro); } };
  addEventListener('pointerdown', e => { const b = e.target.closest?.('button,label,select,input,a'); brota(e.clientX, e.clientY, b ? 9 : 4); });
  M.chispas = (e, n = 26) => { const r = e.getBoundingClientRect(); brota(r.left + r.width / 2, r.top + r.height / 2, n, 1.5); };
  return M;
})();
