// El oído y el ojo de los edits: encuentra los golpes de una canción, en qué parte va un video y cómo está hecho un edit.
// Todo pasa en este aparato, sin mandar nada. Creado por JOSHUARAY432 (@djjshf46)
const Oido = (() => {
  const SR = 11000, H = 110, FPS = SR / H; // cien mediciones por segundo
  // lee el sonido de una canción o de un video, en una sola pista chiquita para no llenar la memoria
  const abre = async f => { const b = await f.arrayBuffer(), c = new OfflineAudioContext(1, 1, SR), a = await c.decodeAudioData(b), n = a.numberOfChannels, x = new Float32Array(a.length); for (let k = 0; k < n; k++) { const d = a.getChannelData(k); for (let i = 0; i < x.length; i++) x[i] += d[i] / n; } return x; };
  const orden = (l, q) => { const o = Float32Array.from(l).sort(); return o[Math.min(o.length - 1, Math.floor(o.length * q))] || 0; };
  // qué tan fuerte pega cada instante, en graves, medios y agudos
  const siente = x => {
    const n = Math.floor(x.length / H), B = [0, 1, 2].map(() => new Float32Array(n)), a1 = 1 - Math.exp(-2 * Math.PI * 140 / SR), a2 = 1 - Math.exp(-2 * Math.PI * 2600 / SR); let l1 = 0, l2 = 0, m1 = 0, m2 = 0;
    for (let i = 0; i < n; i++) { let g = 0, m = 0, t = 0; for (let j = i * H; j < i * H + H; j++) { const v = x[j]; l1 += a1 * (v - l1); l2 += a1 * (l1 - l2); m1 += a2 * (v - m1); m2 += a2 * (m1 - m2); const h = v - m2, q = m2 - l2; g += l2 * l2; m += q * q; t += h * h; } B[0][i] = Math.sqrt(g / H); B[1][i] = Math.sqrt(m / H); B[2][i] = Math.sqrt(t / H); }
    const env = new Float32Array(n), peso = [1.25, .6, .8], gra = new Float32Array(n), fue = new Float32Array(n);
    B.forEach((e, k) => { const top = orden(e, .95) || 1e-6, z = new Float32Array(n); for (let i = 3; i < n; i++) { const v = Math.log1p(9 * e[i] / top), w = Math.log1p(9 * Math.max(e[i - 2], e[i - 3]) / top); z[i] = Math.max(0, v - w); fue[i] += e[i] / top * peso[k]; } const t = orden(z, .985) || 1; for (let i = 0; i < n; i++) { const v = Math.min(1.4, z[i] / t); env[i] += v * peso[k]; if (!k) gra[i] = v; } });
    const lim = new Float32Array(n); let s = 0; const W = 20; for (let i = 0; i < n + W; i++) { if (i < n) s += env[i]; if (i > 2 * W) s -= env[i - 2 * W - 1]; if (i >= W) lim[i - W] = Math.max(0, env[i - W] - s / (2 * W + 1)); }
    return { env: lim, gra, fue, n };
  };
  // los golpes por minuto: el salto que más se repite, y de esos el que más parece un pulso
  const tempo = env => {
    const n = env.length, ac = new Float32Array(1300); let en = 1e-9; for (let i = 0; i < n; i++) en += env[i] * env[i]; const s = new Float32Array(n); for (let i = 1; i < n - 1; i++) s[i] = (env[i - 1] + 2 * env[i] + env[i + 1]) / 4; const N = Math.min(n, 9000), o = (n - N) >> 1; for (let l = 20; l < Math.min(1300, N - 200); l++) { let a = 0; for (let i = o; i < o + N - l; i++) a += s[i] * s[i + l]; ac[l] = a / (N - l); }
    const en2 = l => { const j = Math.floor(l), f = l - j; return ac[j] * (1 - f) + (ac[j + 1] || 0) * f; }; let mejor = [0, 0]; for (let b = 68; b <= 182; b += .25) { const p = 60 * FPS / b; let q = 0, w = 0; for (const [k, v] of [[1, 1], [2, 1], [4, 1.2], [8, .8]]) if (p * k < 1290) { q += en2(p * k) * v; w += v; } q = q / w * Math.exp(-.5 * (Math.log2(b / 124) / .75) ** 2); if (q > mejor[0]) mejor = [q, b]; }
    let bpm = mejor[1]; { let m = [0, bpm]; for (let b = bpm - 1; b <= bpm + 1; b += .02) { const p = 60 * FPS / b; let q = 0; for (const k of [4, 8, 16]) if (p * k < 1290) q += en2(p * k); if (q > m[0]) m = [q, b]; } bpm = m[1]; } return bpm;
  };
  // dónde cae cada golpe, siguiendo el pulso aunque se mueva tantito
  const pulsos = (env, bpm) => {
    const n = env.length, p = 60 * FPS / bpm, C = new Float32Array(n), D = new Int32Array(n).fill(-1), a = Math.round(p * .6), b = Math.round(p * 1.5), T = new Float32Array(b + 1); for (let d = a; d <= b; d++) T[d] = -5 * Math.log(d / p) ** 2 * 6;
    for (let i = 0; i < n; i++) { let m = 0, k = -1; for (let d = a; d <= b && d <= i; d++) { const v = C[i - d] + T[d]; if (v > m) { m = v; k = i - d; } } C[i] = env[i] + m; D[i] = k; } let i = n - 1; for (let j = Math.max(0, n - Math.round(p)); j < n; j++) if (C[j] > C[i]) i = j; const r = []; for (; i >= 0; i = D[i]) r.push(i); return r.reverse();
  };
  const escucha = x => {
    const S = siente(x), bpm = tempo(S.env), g = pulsos(S.env, bpm), T = g.map(i => i / FPS); let uno = 0, m = -1; // el primer tiempo de cada compás es donde más pega el bajo
    for (let k = 0; k < 4; k++) { let q = 0, c = 0; for (let i = k; i < g.length; i += 4) { q += S.gra[g[i]] + S.env[g[i]] * .4; c++; } if (q / c > m) { m = q / c; uno = k; } }
    const f = g.map(i => { let q = 0; for (let j = Math.max(0, i - 2); j < Math.min(S.n, i + 6); j++) q = Math.max(q, S.env[j]); return Math.min(1, q / 1.6); }), suma = new Float64Array(S.n + 1); for (let i = 0; i < S.n; i++) suma[i + 1] = suma[i] + S.fue[i]; const med = (a, b) => { a = Math.max(0, Math.round(a)); b = Math.min(S.n, Math.round(b)); return b > a ? (suma[b] - suma[a]) / (b - a) : 0; };
    let drop = 0; { let q = -9; const D = S.n / FPS; for (let i = uno; i < g.length; i += 4) { const t = g[i]; if (T[i] > D - Math.min(12, D * .4)) break; const v = med(t, t + 900) - .55 * med(t - 500, t) * (t > 200 ? 1 : 1.3); if (v > q) { q = v; drop = T[i]; } } }
    return { bpm, golpes: T, fuerza: f, uno, drop, dur: S.n / FPS, env: S.env, fue: S.fue, FPS };
  };
  // ¿en qué parte de la canción va el video, y qué tan rápido la pusieron? Muchos edits la llevan acelerada o lenta
  const encaja = (v, c) => {
    const baja = e => { const n = e.length >> 1, r = new Float32Array(n); for (let i = 0; i < n; i++) r[i] = e[2 * i] + e[2 * i + 1]; return r; }, nor = e => { let m = 0; for (const x of e) m += x; m /= e.length; let s = 0; const r = e.map(x => x - m); for (const x of r) s += x * x; s = Math.sqrt(s) || 1; return r.map(x => x / s); };
    const A = baja(v), B = baja(c), estira = (e, k) => { const n = Math.floor(e.length * k), r = new Float32Array(n); for (let i = 0; i < n; i++) { const p = i / k, j = Math.floor(p), f = p - j; r[i] = e[j] * (1 - f) + (e[j + 1] || 0) * f; } return r; };
    let M = { q: -1, ini: 0, vel: 1 }; const prueba = (vel, d0, d1) => { const a = nor(estira(A, vel)), n = a.length; if (n < 100) return; let s2 = 0, s1 = 0; const cabe = Math.min(n, B.length), hasta = Math.max(0, B.length - cabe); for (let i = 0; i < cabe; i++) { s1 += B[i]; s2 += B[i] * B[i]; } for (let d = 0; d <= hasta; d++) { if (d) { const y = B[d - 1], z = B[d + cabe - 1]; s1 += z - y; s2 += z * z - y * y; } if (d < d0 || d > d1) continue; let q = 0; for (let i = 0; i < cabe; i++) q += a[i] * B[d + i]; q /= Math.sqrt(Math.max(1e-9, s2 - s1 * s1 / cabe)); if (q > M.q) M = { q, ini: d / 50, vel }; } };
    for (const k of [1, .75, .8, .85, .9, .95, 1.05, 1.1, 1.15, 1.2, 1.25, 1.3, 1.4]) prueba(k, 0, 1e9); if (M.q < .6) { const b = M.vel, d = M.ini * 50; for (let k = b - .03; k <= b + .031; k += .01) prueba(k, d - 60, d + 60); } return M;
  };
  // ---------- el ojo: cómo está hecho un edit
  const W = 36, A = 64;
  const cuadros = (video, avisa) => new Promise((bien, mal) => {
    const c = document.createElement('canvas'), g = c.getContext('2d', { willReadFrequently: true }), l = [], fin = Math.min(video.duration || 60, 60); c.width = W; c.height = A; let ya = -1, listo = false, quieto = performance.now();
    const toma = t => { if (listo) return; if (t > ya + .008) { ya = t; quieto = performance.now(); g.drawImage(video, 0, 0, W, A); const d = g.getImageData(0, 0, W, A).data, y = new Uint8Array(W * A); const h = new Float32Array(28); let r = 0, s = 0; for (let i = 0; i < y.length; i++) { const a = d[4 * i], b = d[4 * i + 1], e = d[4 * i + 2]; y[i] = (a * 77 + b * 150 + e * 29) >> 8; r += y[i]; s += Math.max(a, b, e) - Math.min(a, b, e); h[y[i] >> 4]++; h[16 + Math.min(5, (a - b + 256) * 6 >> 9)]++; h[22 + Math.min(5, (e - b + 256) * 6 >> 9)]++; } l.push({ t, y, luz: r / y.length / 255, color: s / y.length / 255, h }); avisa && avisa(t / fin); } if (video.ended || t >= fin - .02) acaba(); };
    const acaba = () => { if (listo) return; listo = true; clearInterval(perro); video.pause(); l.length > 5 ? bien(l) : mal(new Error('vacio')); }, perro = setInterval(() => { if (performance.now() - quieto > 6000) acaba(); }, 500);
    video.onended = acaba; video.muted = true; video.playbackRate = 1; video.currentTime = 0; const sigue = video.requestVideoFrameCallback ? () => video.requestVideoFrameCallback((_, m) => { toma(m.mediaTime); if (!listo) sigue(); }) : () => requestAnimationFrame(() => { toma(video.currentTime); if (!listo) sigue(); }); sigue(); video.play().catch(mal);
  });
  // de un cuadro al siguiente: cuánto se acercó y cuánto se movió la imagen
  const salto = (a, b) => {
    const mide = (z, dx, dy, paso) => { let s = 0, n = 0; for (let y = 5; y < A - 5; y += paso) for (let x = 4; x < W - 4; x += paso) { const u = Math.round((x - W / 2) / z + W / 2 + dx), v = Math.round((y - A / 2) / z + A / 2 + dy); if (u < 0 || v < 0 || u >= W || v >= A) continue; s += Math.abs(a[v * W + u] - b[y * W + x]); n++; } return s / Math.max(1, n); };
    let m = [mide(1, 0, 0, 2), 1, 0, 0]; const q0 = m[0]; for (const z of [.9, .95, 1, 1.05, 1.1, 1.18]) for (let dx = -3; dx <= 3; dx += 1) for (let dy = -3; dy <= 3; dy += 1) { if (z === 1 && !dx && !dy) continue; const q = mide(z, dx, dy, 2) * (1 + .012 * (Math.abs(dx) + Math.abs(dy)) + .25 * Math.abs(z - 1)); if (q < m[0] * .97) m = [q, z, dx, dy]; } return { z: m[1], dx: m[2] / W, dy: m[3] / A, gana: q0 > 1 ? 1 - m[0] / q0 : 0, q: m[0] / 255 };
  };
  const plantilla = l => {
    const n = l.length, d = new Float32Array(n), dh = new Float32Array(n), med = v => { const o = [...v].sort((a, b) => a - b); return o[o.length >> 1] || 0; };
    for (let i = 1; i < n; i++) { const a = l[i - 1], b = l[i]; let s = 0; const k = (b.luz - a.luz) * 255; for (let j = 0; j < b.y.length; j++) s += Math.abs(b.y[j] - a.y[j] - k); d[i] = s / b.y.length / 255; let u = 0; for (let j = 0; j < 28; j++) u += Math.abs(b.h[j] - a.h[j]); dh[i] = u / b.y.length / 3; }
    const luz0 = med(l.map(q => q.luz)), brillo = i => l[i] && l[i].luz > Math.max(.8, luz0 + .3), oscuro = i => l[i] && l[i].luz < .025 && !(l[i + 9] && l[i + 9].luz < .025 && l[Math.max(0, i - 9)].luz < .025); let cortes = [0]; const fl = new Set(), ne = new Set();
    for (let i = 1; i < n; i++) { const v = [...d.slice(Math.max(1, i - 9), i), ...d.slice(i + 1, i + 10)], m = med(v), w = [...dh.slice(Math.max(1, i - 9), i), ...dh.slice(i + 1, i + 10)], mh = med(w), pico = d[i] >= (d[i - 1] || 0) && d[i] >= (d[i + 1] || 0), picoh = dh[i] >= (dh[i - 1] || 0) && dh[i] >= (dh[i + 1] || 0); /* el temblor mueve la imagen pero no le cambia los colores; un corte sí */ if (pico && d[i] > Math.max(.055, m * 2.6 + .012) || picoh && d[i] > .05 && dh[i] > Math.max(.13, mh * 3 + .03) || brillo(i) && !brillo(i - 1) || oscuro(i) && !oscuro(i - 1)) { const j = cortes[cortes.length - 1]; if (l[i].t - l[j].t < .085) { if (brillo(i)) fl.add(j); continue; } if (brillo(j) && !brillo(i) && l[i].t - l[j].t < .3 || oscuro(j) && !oscuro(i) && l[i].t - l[j].t < .3) continue; /* sale del destello: sigue siendo el mismo corte */ cortes.push(i); } if (brillo(i)) fl.add(cortes[cortes.length - 1]); if (oscuro(i)) ne.add(cortes[cortes.length - 1]); }
    // un salto que en realidad es un acercamiento fuerte no es un corte
    cortes = cortes.filter((i, k) => { if (!k || fl.has(i) || ne.has(i)) return true; const a = l[Math.max(0, i - 1)], b = l[Math.min(n - 1, i)], s = salto(a.y, b.y); return !(s.gana > .55 && s.q < .04); });
    const fin = l[n - 1].t + 1 / 30, r = cortes.map((i, k) => {
      const j = k + 1 < cortes.length ? cortes[k + 1] : n, t = l[i].t, D = (k + 1 < cortes.length ? l[j].t : fin) - t; let z = 0, z1 = 0, mx = 0, tie = 0, c = 0, ax = 0, ay = 0, bw = 0;
      for (let q = i; q < j; q++) { bw += l[q].color; if (q === i || brillo(q) || brillo(q - 1)) continue; const s = salto(l[q - 1].y, l[q].y); const mvx = s.gana > .12 ? s.dx : 0, mvy = s.gana > .12 ? s.dy : 0; if (c && mvx * ax < 0 || c && mvy * ay < 0) tie++; ax = mvx || ax; ay = mvy || ay; mx = Math.max(mx, Math.abs(mvx), Math.abs(mvy)); c++; }
      // el acercamiento se mide de cuatro en cuatro cuadros: de uno en uno es tan poquito que no se nota
      for (let q = i, P = Math.max(3, Math.min(6, (j - i) >> 2)); q + P < j; q += P) { if (brillo(q) || brillo(q + P)) continue; const s = salto(l[q].y, l[q + P].y); if (s.gana > .1) z += Math.log(s.z); if ((l[q + P].t - t) < Math.max(.2, D * .4)) z1 = z; }
      z = Math.max(-.5, Math.min(.5, z)); z1 = Math.max(-.5, Math.min(.5, z1)); return { t: +t.toFixed(3), d: +D.toFixed(3), flash: fl.has(i) ? 1 : 0, negro: ne.has(i) ? 1 : 0, zoom: +z.toFixed(3), punch: +(Math.abs(z1) > .05 && Math.abs(z1) > Math.abs(z) * .7 ? z1 : 0).toFixed(3), tiembla: c > 3 && tie / c > .25 ? +Math.min(1, .3 + tie / c).toFixed(2) : 0, bw: bw / (j - i) < .035 ? 1 : 0 };
    }).filter(q => q.d > .03);
    return { dur: +fin.toFixed(3), cortes: r };
  };
  return { SR, abre, escucha, encaja, cuadros, plantilla, siente };
})();
