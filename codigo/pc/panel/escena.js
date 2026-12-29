// Música en grande: la portada, un fondo que se mueve con sus colores y las líneas que avanzan solas.
// Lo comparten Windows, Mac, Android y iPhone. Creado por JOSHUARAY432 (@djjshf46)
//
// Las letras tienen dueño, así que la app no las baja de ningún lado: aquí se ve la que la persona pega, y se queda en
// su aparato. Mientras tanto avanza la historia de la canción.
const Escena = (() => {
  const el = (n, c, t) => { const e = document.createElement(n); if (c) e.className = c; if (t != null) e.textContent = t; return e; };
  const PLAY = 'M8 5v14l11-7z', PAUSA = 'M8 5h3v14H8zM14 5h3v14h-3z', SIG = 'M5 5v14l9-7zM16 5h3v14h-3z', ANT = 'M19 5v14l-9-7zM5 5h3v14H5z', CIERRA = 'M6 9l6 6 6-6';
  const svg = d => `<svg viewBox="0 0 24 24" aria-hidden="true"><path d="${d}"/></svg>`;
  const reloj = ms => { const s = Math.max(0, Math.round(ms / 1000)); return `${s / 60 | 0}:${String(s % 60).padStart(2, '0')}`; };

  // ---------- líneas con su tiempo
  // «[01:23.45] texto» dice cuándo va cada línea. Devuelve [{ t, x }] en milisegundos, o null si no trae tiempos
  const deLRC = s => { const l = []; for (const r of s.split(/\r?\n/)) { const m = [...r.matchAll(/\[(\d{1,3}):(\d{1,2})(?:[.:](\d{1,3}))?\]/g)]; if (!m.length) continue; const x = r.replace(/\[[^\]]*\]/g, '').trim(); for (const q of m) l.push({ t: q[1] * 6e4 + q[2] * 1e3 + (q[3] ? +q[3].padEnd(3, '0') : 0), x }); } return l.length > 1 ? l.sort((a, b) => a.t - b.t) : null; };
  const aLRC = l => l.map(q => `[${String(q.t / 6e4 | 0).padStart(2, '0')}:${String(Math.floor(q.t / 1e3) % 60).padStart(2, '0')}.${String(Math.floor(q.t % 1e3 / 10)).padStart(2, '0')}] ${q.x}`).join('\n');
  const peso = x => 1.2 + x.length / 26;
  // sin tiempos, se reparten a lo largo de la canción según lo largo de cada línea
  const reparte = (xs, dur) => { const p = xs.map(peso), suma = p.reduce((a, b) => a + b, 0), ini = dur ? dur * .07 : 600, uno = dur ? dur * .88 / suma : 1650; let t = ini; return xs.map((x, i) => { const q = { t, x }; t += p[i] * uno; return q; }); };
  const deLetra = (s, dur) => { const c = deLRC(s || ''); if (c) return { l: c, tiempo: true }; const xs = (s || '').split(/\r?\n/).map(x => x.trim()).filter(x => x && !/^\[.*\]$/.test(x)); return { l: reparte(xs, dur), tiempo: false }; };
  // la historia, en frases que quepan de un vistazo
  const frases = t => { const o = []; for (const f of (t || '').replace(/[\s\u200b\u2060\ufeff]+/g, ' ').match(/[^.!?…]+(?:[.!?…]+["»”)]*|$)(?=\s|$)|\S[^.!?…]*[.!?…]?/g) || []) { let r = f.trim(); while (r.length > 92) { const c = r.slice(0, 92), i = Math.max(c.lastIndexOf(', '), c.lastIndexOf('; '), c.lastIndexOf(': ')), k = i > 34 ? i + 1 : c.lastIndexOf(' '); if (k < 20) break; o.push(r.slice(0, k).trim()); r = r.slice(k).trim(); } if (r) { if (o.length && r.length < 12) o[o.length - 1] += ' ' + r; else o.push(r); } } return o; };
  const deHistoria = h => { if (h.espera) return [{ t: 0, x: '' }]; if (h.falla) return reparte([tr(h.falla)], 0); const z = Idioma.zona, x = [], f = Cancion.fecha(h.fecha, z), p = Cancion.pais(h.pais, z); if (f) x.push(tr('Salió') + ': ' + f); if (h.disco) x.push(tr('Disco') + ': ' + h.disco); if (p) x.push(tr('Dónde se publicó') + ': ' + p); x.push(...frases(h.texto)); return reparte(x.length ? x : [tr('Wikipedia todavía no cuenta su historia.')], 0); };

  // ---------- una portada de repuesto, dibujada aquí, para cuando no hay otra
  const numero = s => { let n = 7; for (const c of s) n = (Math.imul(n, 31) + c.codePointAt(0)) >>> 1; return n; }; // siempre positivo: con uno negativo no hay color que tomar
  const dibujada = (t, a) => {
    const n = numero(t + a), c = el('canvas'), N = c.width = c.height = 480, x = c.getContext('2d'), col = [0, 1, 2].map(i => COLORES[(n >> i * 5) % COLORES.length]), g = x.createLinearGradient(0, 0, N, N); g.addColorStop(0, col[0]); g.addColorStop(.55, col[1]); g.addColorStop(1, col[2]); x.fillStyle = g; x.fillRect(0, 0, N, N);
    for (let i = 0; i < 6; i++) { x.globalAlpha = .16; x.fillStyle = i % 2 ? '#fff' : '#17102A'; x.beginPath(); x.arc((n >> i) % N, (n >> i + 7) % N, 60 + (n >> i * 3) % 130, 0, 7); x.fill(); } x.globalAlpha = 1; x.fillStyle = '#fff'; x.font = '800 210px L, system-ui'; x.textAlign = 'center'; x.textBaseline = 'middle'; x.fillText([...(t.trim() || '♪')][0].toUpperCase(), N / 2, N / 2 + 14); return c.toDataURL('image/jpeg', .86);
  };

  // ---------- el fondo: la portada hecha manchas de color que giran. Se pinta en chiquito y se estira, para que no gaste pila
  const Fondo = (() => {
    const cuadro = n => { const c = el('canvas'); c.width = c.height = n; return c; }; let lienzo = null, x = null, nueva = null, vieja = null, cambio = 0, t = 0, antes = 0;
    const mancha = (o, r, X, Y, l, a) => { x.save(); x.globalAlpha = a; x.translate(X, Y); x.rotate(r); x.drawImage(o, -l / 2, -l / 2, l, l); x.restore(); };
    // de la portada se quedan 12 por 12 puntos: lisa para el fondo y redonda, con orilla suave, para las manchas
    const usa = img => { const m = cuadro(48), y = m.getContext('2d'), lisa = cuadro(12), z = lisa.getContext('2d'), bola = cuadro(48), b = bola.getContext('2d'); y.imageSmoothingQuality = z.imageSmoothingQuality = 'high'; y.drawImage(img, 0, 0, 48, 48); z.drawImage(m, 0, 0, 12, 12); b.drawImage(lisa, 0, 0, 48, 48); const g = b.createRadialGradient(24, 24, 5, 24, 24, 24); g.addColorStop(0, '#000'); g.addColorStop(1, 'transparent'); b.globalCompositeOperation = 'destination-in'; b.fillStyle = g; b.fillRect(0, 0, 48, 48); vieja = nueva; nueva = { lisa, bola }; cambio = performance.now(); if (QUIETO && x) { vieja = null; pinta(); } };
    let salto = 0; const pinta = () => { if (typeof Ritmo !== 'undefined' && !Ritmo.ambiente) { x.fillStyle = '#17102A'; return x.fillRect(0, 0, lienzo.width, lienzo.height); } const e = 1 + salto * .12, W = lienzo.width, H = lienzo.height, L = Math.max(W, H) * e, de = (o, a) => { mancha(o.lisa, t * .11, W / 2, H / 2, L * 1.7, a); mancha(o.bola, -t * .19, W * (.78 + .1 * Math.sin(t * .23)), H * (.2 + .06 * Math.cos(t * .31)), L * 1.05, a * .9); mancha(o.bola, t * .15 + 2, W * (.2 + .1 * Math.cos(t * .19)), H * (.82 + .06 * Math.sin(t * .27)), L * 1.1, a * .85); }; x.globalAlpha = 1; x.fillStyle = '#100B1C'; x.fillRect(0, 0, W, H); const p = Math.min(1, (performance.now() - cambio) / 900); if (vieja && p < 1) de(vieja, 1); else vieja = null; if (nueva) de(nueva, vieja || !QUIETO && p < 1 ? p : 1); };
    const cuadros = ya => { if (!lienzo) return; salto *= .86; requestAnimationFrame(cuadros); if (ya - antes < 40) return; const d = Math.min(.1, (ya - antes) / 1000); antes = ya; if (!D?.classList.contains('pausa')) t += d; else if (ya - cambio > 1500) return; pinta(); };
    const mide = () => { if (!lienzo) return; const k = 72 / Math.max(innerWidth, innerHeight); lienzo.width = Math.max(24, Math.round(innerWidth * k)); lienzo.height = Math.max(24, Math.round(innerHeight * k)); pinta(); };
    return { salta: k => { salto = Math.min(1.6, k); }, usa, mide, abre: c => { lienzo = c; x = c.getContext('2d'); nueva = vieja = null; mide(); if (!QUIETO) requestAnimationFrame(cuadros); }, cierra: () => { lienzo = x = null; } };
  })();

  // casa: { arte(h, r) → url o null, letra(k) → texto, ponLetra(k, texto) → { ok, t }, control(que) o null, busca(texto), mira() → lo que suena }
  let casa = null, D = null, h = null, rola = null, modo = 'historia', lineas = [], conTiempo = false, act = -1, letra = '', clave = '', marcas = null, foco = null, tic = 0, sondeo = 0, libre = 0, corre = 0;
  // el tiempo: el de la canción si se sabe, y si no, un reloj propio
  const R = { base: 0, desde: 0, anda: true, propio: true };
  const ahora = () => R.base + (R.anda ? performance.now() - R.desde : 0), pon = (ms, anda = R.anda) => { R.base = Math.max(0, ms); R.desde = performance.now(); R.anda = anda; };
  const hayPos = () => modo === 'letra' && rola && rola.pos >= 0;
  const $q = s => D.querySelector(s);

  // ---------- mover las líneas
  const coloca = () => {
    const z = $q('.esl'), L = [...z.firstChild.children]; if (!L.length) return; const i = Math.max(0, act), a = L[i], alto = z.clientHeight, meta = alto * (D.classList.contains('ancha') ? .36 : .17) - a.offsetTop + corre;
    L.forEach((e, k) => { const d = k - i, q = Math.abs(d); e.style.transitionDelay = QUIETO || libre ? '0s' : `${Math.max(0, Math.min(7, d + 1)) * 38}ms`; e.style.transform = `translate3d(0,${meta}px,0) scale(${k === act ? 1 : .955})`; e.style.filter = libre || k === act || QUIETO ? 'none' : `blur(${Math.min(3.4, .5 + q * .55)}px)`; e.classList.toggle('va', k === act); e.classList.toggle('fue', k < act); });
  };
  const pasa = () => {
    if (!D) return; const t = ahora(); let i = -1; for (let k = 0; k < lineas.length && lineas[k].t <= t + 120; k++) i = k;
    if (i !== act) { act = i; const e = $q('.esl').firstChild.children[i]; if (e && !QUIETO) { const fin = lineas[i + 1]?.t ?? lineas[i].t + 4200, d = Math.max(500, Math.min(6500, fin - lineas[i].t) * .86), w = [...e.querySelectorAll('span')], largo = w.reduce((a, q) => a + q.textContent.length + 1, 0) || 1; let v = 0; for (const q of w) { q.style.transitionDelay = `${v / largo * d}ms`; v += q.textContent.length + 1; } } if (!libre) corre = 0; coloca(); }
    if (rola?.dur > 0 && rola.pos >= 0) { const q = Math.min(rola.dur, rola.pos + (rola.suena ? performance.now() - rola.visto : 0)); $q('.barra2 i').style.transform = `scaleX(${q / rola.dur})`; $q('.t0').textContent = reloj(q); $q('.t1').textContent = '-' + reloj(rola.dur - q); }
  };
  const pintaLineas = l => { lineas = l; act = -2; corre = 0; const c = el('div'); c.append(...l.map((q, i) => { const p = el('p'); if (!q.x) { p.className = 'puntos'; p.append(el('b'), el('b'), el('b')); p.ariaHidden = 'true'; } else p.append(...q.x.split(' ').flatMap((w, k) => k ? [' ', el('span', '', w)] : [el('span', '', w)])); p.onclick = () => { if (marcas) return; son('toc'); if (hayPos()) return; pon(q.t, true); libre = 0; corre = 0; pasa(); }; return p; })); $q('.esl').replaceChildren(c); requestAnimationFrame(() => requestAnimationFrame(pasa)); };

  // ---------- letra o historia
  const pintaModo = async m => {
    modo = m; marcas = null; for (const b of D.querySelectorAll('.esm button')) b.ariaChecked = String(b.dataset.m === m); const z = $q('.esp2'); z.hidden = true; $q('.esl').hidden = false; $q('.marcar').hidden = true;
    if (m === 'historia') { conTiempo = false; pon(0, true); pintaLineas(deHistoria(h || {})); return; }
    if (casa.letraApp && casa.auto() && rola) { $q('.esl').hidden = true; editor(); return deSpotify(); }
    if (!letra) { $q('.esl').hidden = true; editor(); return; } const r = deLetra(letra, rola?.dur); conTiempo = r.tiempo; if (rola?.pos >= 0) sigue(); else pon(0, true); pintaLineas(r.l); $q('.marcar').hidden = conTiempo || !(rola?.pos >= 0);
  };
  const deSpotify = async () => { const r = await casa.letraApp(); if (r && !r.ok && D) { const p = $q('.esp2 .res'); if (p) { p.hidden = false; p.className = 'res mal'; p.textContent = tr(r.t); } } };
  const editor = () => {
    const z = $q('.esp2'), t = el('textarea', 'campo'), g = el('button', 'b1', tr('Guardar letra')), b = el('button', 'b2', tr('Buscar la letra')), r = el('p', 'res'), f = el('div', 'par'); $q('.esl').hidden = true; $q('.marcar').hidden = true; z.hidden = false; t.value = letra; t.rows = 7; t.maxLength = 12000; t.placeholder = tr('Pega aquí la letra, una línea por renglón'); t.ariaLabel = tr('Letra'); r.hidden = true; g.type = b.type = 'button'; f.append(b, g);
    b.onclick = () => { son('vuela'); casa.busca(`${tr('letra')} ${h?.titulo || ''} ${h?.artista || ''}`.trim()); }; g.onclick = async () => { const q = await casa.ponLetra(clave, t.value.trim()); if (!q.ok) { r.hidden = false; r.className = 'res mal'; r.textContent = tr(q.t); son('mal'); return; } letra = t.value.trim(); son('listo'); pintaModo(letra ? 'letra' : 'historia'); };
    if (casa.letraApp && casa.auto()) { const q = el('button', 'b1', tr('Abrir la letra en Spotify')), m = el('button', 'b2', tr('Poner la mía')), e = el('p', 'res'); e.hidden = true; q.type = m.type = 'button'; q.onclick = () => { son('vuela'); deSpotify(); }; m.onclick = () => { son('boton'); casa.auto(false); setTimeout(() => D && pintaModo('letra'), 120); }; return z.replaceChildren(el('p', '', tr('La letra se abre en Spotify, sincronizada. Allá también se mueve al ritmo si lo tienes prendido.')), q, m, e); }
    if (casa.letraApp) { const q = el('button', 'b2', tr('Mejor usar la de Spotify')); q.type = 'button'; q.onclick = () => { son('boton'); casa.auto(true); setTimeout(() => D && pintaModo('letra'), 120); }; b.replaceWith(q); f.prepend(q); }
    z.replaceChildren(el('p', '', tr('Las letras tienen dueño, así que yo no las bajo. Pega la que tengas o la de tu propia canción: se queda solo en este aparato.')), t, f, r);
  };
  // poner la letra a tiempo: un toque por línea mientras suena
  const marca = async () => {
    const b = $q('.marcar'); if (!marcas) { marcas = []; act = -1; coloca(); b.textContent = tr('Toca cuando empiece cada línea'); b.classList.add('late'); son('pide'); return; }
    marcas.push({ t: Math.max(0, rola.pos + (rola.suena ? performance.now() - rola.visto : 0) - 80), x: lineas[marcas.length].x }); act = marcas.length - 1; son('tecla'); coloca(); if (marcas.length < lineas.length) return;
    const s = aLRC(marcas); marcas = null; b.classList.remove('late'); b.textContent = tr('Ponerla a tiempo'); const q = await casa.ponLetra(clave, s); if (q.ok) { letra = s; Cielo.fiesta(); son('listo'); } pintaModo('letra');
  };

  // ---------- lo que suena
  const sigue = () => pon(rola.pos + (rola.suena ? performance.now() - rola.visto : 0), !!rola.suena);
  // r es lo que suena en el aparato. Si se buscó otra canción escribiendo su nombre, los botones y el tiempo no son de ella
  let sigo = false; const esta = r => { const a = Cancion.plano(r.titulo), b = Cancion.plano(h.titulo); return a === b || a.length > 3 && (b.includes(a) || a.includes(b)); };
  const oye = r => {
    if (!D) return false; const otra = !!r && sigo && !esta(r); if (r && !esta(r)) r = null; if (r) sigo = true; if (r) r = { ...r, pos: r.pos ?? -1, dur: r.dur || 0, visto: performance.now() }; rola = r; D.classList.toggle('pausa', !!r && r.suena === false); $q('.barra2').hidden = !(r?.pos >= 0 && r.dur > 0); $q('.esc').hidden = !casa.control || !r; const p = $q('.esc .pp'); p.innerHTML = svg(r?.suena === false ? PLAY : PAUSA); p.ariaLabel = tr(r?.suena === false ? 'Reproducir' : 'Pausa');
    if (modo === 'letra' && !marcas && letra) { if (r?.pos >= 0) sigue(); $q('.marcar').hidden = conTiempo || !(r?.pos >= 0); } return otra;
  };

  // ---------- la portada
  let vezArte = 0; const ponArte = async () => {
    if (!D) return; const yo = ++vezArte, pone = u => new Promise((si, no) => { const g = new Image(); g.referrerPolicy = 'no-referrer'; g.decoding = 'async'; g.alt = ''; g.onload = () => si(g); g.onerror = no; g.src = u; }); let u = null, g = null; const rep = dibujada(h.titulo, h.artista || '');
    if (!$q('.tapa img')) { g = await pone(rep); if (yo !== vezArte || !D) return; $q('.tapa').append(g); Fondo.usa(g); }
    try { u = await casa.arte(h, rola); if (u) g = await pone(u); } catch { u = null; } if (!u || yo !== vezArte || !D) return; const v = [...$q('.tapa').children]; g.className = 'llega'; $q('.tapa').append(g); Fondo.usa(g); setTimeout(() => v.forEach(q => q.remove()), 700);
  };

  const medida = () => D?.classList.toggle('ancha', innerWidth > 760 && innerWidth > innerHeight * .95);
  const cierra = () => { if (!D) return false; const d = D; D = null; clearInterval(tic); clearInterval(sondeo); removeEventListener('resize', alMedir); document.removeEventListener('keydown', tecla, true); d.classList.add('fuera'); setTimeout(() => d.remove(), 420); Fondo.cierra(); foco?.focus?.({ preventScroll: true }); vezArte++; marcas = null; return true; };
  const alMedir = () => { medida(); Fondo.mide(); coloca(); }, tecla = e => { if (e.key === 'Escape') { e.preventDefault(); e.stopPropagation(); cierra(); } };
  // cambia de canción sin cerrar la pantalla
  const carga = async (hist, r) => {
    h = hist; rola = null; sigo = !!r; marcas = null; clave = [Cancion.plano(h.principal || h.artista), Cancion.plano(h.titulo)].join('|').slice(0, 200); D.classList.toggle('sola', !r); D.setAttribute('aria-label', h.titulo); $q('h2').textContent = h.titulo; $q('.esn p').textContent = h.artista || '';
    oye(r); ponArte(); const k = clave; letra = ''; let v = ''; try { v = await casa.letra(k) || ''; } catch { } if (!D || k !== clave) return; letra = v; pintaModo(letra ? 'letra' : 'historia');
  };
  // la pantalla abre de una vez con lo que ya se sabe; la historia llega después y se acomoda sin mover lo demás
  const llega = hist => {
    if (!D || !h?.espera) return; const antes = h; h = { ...antes, ...hist, espera: false }; $q('h2').textContent = h.titulo; $q('.esn p').textContent = h.artista || ''; if (Cancion.tapa(h) && !rola?.arte) ponArte(); if (modo === 'historia') pintaModo('historia');
  };
  const abre = async (hist, r = null) => {
    if (D) return carga(hist, r); h = hist; foco = document.activeElement; D = el('div'); D.id = 'escena'; D.setAttribute('role', 'dialog'); D.setAttribute('aria-modal', 'true');
    D.innerHTML = `<canvas class="esf" aria-hidden="true"></canvas><button type="button" class="esx">${svg(CIERRA)}</button><div class="esp"><button type="button" class="tapa"></button><div class="esn"><h2></h2><p></p></div><div class="barra2" aria-hidden="true" hidden><i></i><span class="t0"></span><span class="t1"></span></div><div class="esc" hidden><button type="button" class="an">${svg(ANT)}</button><button type="button" class="pp"></button><button type="button" class="si">${svg(SIG)}</button></div></div><div class="esd"><div class="esl"></div><div class="esp2" hidden></div><button type="button" class="b2 marcar" hidden></button><div class="esm" role="radiogroup"><button type="button" role="radio" data-m="historia"></button><button type="button" role="radio" data-m="letra"></button><button type="button" class="lapiz"></button></div></div>`;
    $q('.esx').ariaLabel = tr('Cerrar'); $q('.tapa').ariaLabel = tr('Portada'); $q('.an').ariaLabel = tr('Anterior'); $q('.si').ariaLabel = tr('Siguiente'); $q('.marcar').textContent = tr('Ponerla a tiempo'); const [mh, ml] = D.querySelectorAll('.esm [data-m]'); mh.textContent = tr('Historia'); ml.textContent = tr('Letra'); $q('.lapiz').textContent = tr('Cambiar letra'); $q('.lapiz').onclick = () => { son('boton'); modo = 'letra'; for (const b of D.querySelectorAll('.esm button')) b.ariaChecked = String(b.dataset.m === 'letra'); editor(); };
    $q('.esx').onclick = () => { son('boton'); cierra(); }; $q('.tapa').onclick = () => { son('toc'); D.classList.toggle('grande'); setTimeout(coloca, 30); }; mh.onclick = () => { son('boton'); D?.classList.remove('grande'); pintaModo('historia'); }; ml.onclick = () => { son('boton'); D?.classList.remove('grande'); pintaModo('letra'); }; $q('.marcar').onclick = marca;
    for (const [c, k] of [['.an', 'prev'], ['.pp', 'play'], ['.si', 'next']]) $q(c).onclick = async () => { son('toc'); if (k === 'play' && rola) oye({ ...rola, pos: rola.pos >= 0 ? rola.pos + (rola.suena ? performance.now() - rola.visto : 0) : undefined, suena: rola.suena === false }); await casa.control(k); setTimeout(ve, 700); };
    // con el dedo o la rueda se mira hacia adelante; a los tres segundos regresa sola
    const z = $q('.esl'), mueve = d => { corre += d; clearTimeout(libre); libre = setTimeout(() => { libre = 0; corre = 0; coloca(); }, 3000); D && D.classList.add('mano'); coloca(); setTimeout(() => D?.classList.remove('mano'), 60); }; z.addEventListener('wheel', e => { e.preventDefault(); mueve(-e.deltaY); }, { passive: false }); let y0 = null; z.addEventListener('touchstart', e => { y0 = e.touches[0].clientY; }, { passive: true }); z.addEventListener('touchmove', e => { const y = e.touches[0].clientY; if (y0 !== null) mueve(y - y0); y0 = y; }, { passive: true });
    document.body.append(D); Fondo.abre($q('.esf')); medida(); addEventListener('resize', alMedir); document.addEventListener('keydown', tecla, true); D.tabIndex = -1; D.focus({ preventScroll: true }); tic = setInterval(pasa, 80); sondeo = setInterval(ve, 2500); return carga(hist, r);
  };
  let cambia = null; const ve = async () => { if (!D || !casa.mira || document.hidden) return; const r = await casa.mira(); if (r && oye(r) && cambia) { const c = cambia; await c(r); } };
  return { golpe: k => Fondo.salta(k), numero, monta: c => { casa = c; }, abre, llega, cierra, oye, alCambiar: f => { cambia = f; }, deLRC, aLRC, deLetra, frases, get abierta() { return !!D; } };
})();
if (typeof module !== 'undefined') module.exports = { Escena };
