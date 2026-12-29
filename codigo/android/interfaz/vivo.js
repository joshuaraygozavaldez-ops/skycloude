// En vivo: cuántas personas usan Skycloude, los adelantos, lo secreto y las actualizaciones.
// Lo comparten Android, Windows, Mac, iPhone y la página. Creado por JOSHUARAY432 (@djjshf46)
//
// Todo sale de un solo archivo público, servidor/vivo.json, que solo puede cambiar el dueño desde su panel.
// Son datos y nada más: textos, números y qué está suelto. De ahí nunca se ejecuta nada.
const Vivo = (() => {
  const CODIGO = 308, VERSION = '3.6.20.1', FOTO = /^servidor\/fotos\/[\w-]{3,40}\.(?:jpg|png|webp)$/, WEB = 'https://joshuaraygozavaldez-ops.github.io/skycloude/', RAW = 'https://raw.githubusercontent.com/joshuaraygozavaldez-ops/skycloude/main/';
  const T = s => typeof tr === 'function' ? tr(s) : s, zona = () => typeof Idioma !== 'undefined' ? Idioma.zona : 'es-MX', enIngles = () => typeof Idioma !== 'undefined' && Idioma.en, suena = k => { if (typeof son === 'function') son(k); };
  const el = (tag, clase, texto) => { const e = document.createElement(tag); if (clase) e.className = clase; if (texto != null) e.textContent = texto; return e; };
  const svg = (d, extra = '') => `<svg viewBox="0 0 24 24" aria-hidden="true"${extra}><path d="${d}"/></svg>`, EQUIS = 'M6 6l12 12M18 6 6 18', CORONA = 'M4 18.500h16M4.500 15.500 3 6.500l5 4 4-6.500 4 6.500 5-4-1.500 9z', CANDADO = 'M7 11V8a5 5 0 0 1 10 0v3M5.500 11h13v9h-13z';
  const texto = (v, n) => typeof v === 'string' ? v.replace(/[\u0000-\u0008\u000b-\u001f\u202a-\u202e\u2066-\u2069]/g, '').trim().slice(0, n) : '';
  // lo que llega se revisa pieza por pieza; lo que no se entiende, se ignora
  const limpia = o => {
    if (!o || typeof o !== 'object' || Array.isArray(o)) return null; const f = {}, v = o.version;
    for (const k in SECRETAS) { const n = o.funciones?.[k]; f[k] = n === 1 || n === 2 ? n : 0; }
    const a = (Array.isArray(o.adelantos) ? o.adelantos : []).slice(0, 24).map(q => ({ id: texto(q?.id, 14).replace(/[^\w-]/g, ''), f: /^\d{4}-\d\d-\d\d$/.test(q?.f) ? q.f : '', i: texto(q?.i, 12), es: texto(q?.es, 400), en: texto(q?.en, 400), foto: FOTO.test(q?.foto) ? q.foto : '' })).filter(q => q.id && (q.es || q.en));
    return { n: Number.isSafeInteger(o.n) && o.n > 0 ? o.n : 0, sello: texto(o.sello, 30), version: v && Number.isSafeInteger(v.c) && /^\d{1,3}(\.\d{1,3}){1,3}$/.test(v.v) ? { ...v, es: texto(v.es, 500), en: texto(v.en, 500) } : null, funciones: f, adelantos: a };
  };
  const M = { CODIGO, VERSION, WEB, RAW, limpia, el, svg, CORONA, EQUIS, texto, num: null, admin: false, so: 'web' };
  // las apps de antes solo entienden versiones de tres números: el nombre completo va en el archivo
  M.nom = v => (/^Skycloude-(\d+(?:\.\d+)*)-/.exec(v?.archivos?.android?.[0] || '') || [])[1] || v?.v || '';
  let d = null, firme = false, red = null, casa = {}, ult = 0, sale = 0, visto = 0, chip = null, tt = 0, desf = 0, corriendo = false, viejo = {};

  // ---------- lo secreto: 0 solo el admin, 1 se anuncia, 2 para todos
  M.estado = k => !SECRETAS[k] ? 2 : d ? d.funciones[k] : 0; M.puede = k => M.admin || !d && !M.fresco || M.estado(k) === 2;
  M.secretas = () => document.querySelectorAll('[data-secreta]').forEach(b => { const k = b.dataset.secreta, e = M.estado(k), c = e === 1 && !M.admin; b.hidden = !e && !M.admin; b.classList.toggle('cerrada', c); b.classList.toggle('solotu', M.admin && e < 2); b.setAttribute('aria-disabled', String(c)); let s = b.querySelector('.sello'); if (e === 2 || !e && !M.admin) return s?.remove(); if (!s) b.append(s = el('small', 'sello')); s.textContent = T(M.admin ? 'Solo tú' : 'Muy pronto'); });
  M.marca = (b, k) => { if (SECRETAS[k]) b.dataset.secreta = k; return b; };
  M.pronto = (b, k) => { suena('mal'); M.dice(T(SECRETAS[k][1]) + ': ' + T('muy pronto.')); b.classList.remove('niega'); void b.offsetWidth; b.classList.add('niega'); };

  // ---------- avisito que baja y se va solo
  M.dice = (t, ms = 4200) => { let a = document.getElementById('dicho'); if (!a) { a = el('div'); a.id = 'dicho'; a.setAttribute('role', 'status'); document.body.append(a); } a.textContent = t; a.classList.remove('ya'); void a.offsetWidth; a.classList.add('ya'); clearTimeout(tt); tt = setTimeout(() => a.classList.remove('ya'), ms); };

  // ---------- hojas que suben: En vivo y el panel usan la misma
  const abiertas = []; M.hoja = (id, titulo, icono = '') => {
    document.getElementById(id)?.remove(); const h = el('div', 'hojota'), t = el('div', 'telon'), antes = document.activeElement; h.id = id; h.setAttribute('role', 'dialog'); h.setAttribute('aria-modal', 'true'); h.setAttribute('aria-labelledby', id + 't'); h.innerHTML = `<header>${icono}<h2 id="${id}t"></h2><button class="cerrar" type="button">${svg(EQUIS)}</button></header><div class="dentro"></div>`; h.querySelector('h2').textContent = titulo; const x = h.querySelector('.cerrar'); x.ariaLabel = T('Cerrar');
    const cierra = () => { if (h.classList.contains('va')) return; const i = abiertas.indexOf(cierra); if (i >= 0) abiertas.splice(i, 1); h.classList.add('va'); t.classList.add('va'); setTimeout(() => { h.remove(); t.remove(); }, 240); suena('boton'); h.alCerrar?.(); antes?.focus?.({ preventScroll: true }); };
    x.onclick = t.onclick = cierra; h.addEventListener('keydown', e => { if (e.key === 'Escape') { e.stopPropagation(); cierra(); } }); document.body.append(t, h); abiertas.push(cierra); h.cierra = cierra; suena('vuela'); h.tabIndex = -1; h.focus({ preventScroll: true }); return h;
  };
  M.cierra = () => { const c = abiertas[abiertas.length - 1]; if (!c) return false; c(); return true; };

  // ---------- un cielito donde cada avión es una persona
  M.cielito = cv => {
    const c = cv.getContext('2d'), av = []; let W = 0, H = 0, t0 = 0;
    const F = t => {
      if (!cv.isConnected) return; requestAnimationFrame(F); if (document.hidden || t - t0 < 15) return; const r = cv.getBoundingClientRect(); if (r.bottom < 0 || r.top > innerHeight) return; t0 = t; const D = Math.min(2, devicePixelRatio || 1); if (Math.abs(W - r.width) > 1 || Math.abs(H - r.height) > 1) { W = r.width; H = r.height; cv.width = W * D; cv.height = H * D; }
      c.setTransform(D, 0, 0, D, 0, 0); const n = Math.min(70, M.num?.ahora || 0), q = QUIETO ? 3 : t / 1000, g = c.createLinearGradient(0, 0, 0, H), Q = Tema.color; while (av.length < n) { const i = av.length; av.push({ f: i * 2.399, v: .24 + i * 7 % 5 * .045, s: 1 - Math.min(.5, n / 90) - i * 3 % 4 * .06, k: (i * 3 + Tema.col) % COLORES.length, x: .16 + i * 5 % 7 * .042, y: .2 + i * 3 % 5 * .036, e: 0 }); } av.length = Math.min(av.length, n);
      g.addColorStop(0, Q('#1D1638')); g.addColorStop(.62, Q('#3A2C6B')); g.addColorStop(1, Q('#6E55D6')); c.fillStyle = g; c.fillRect(0, 0, W, H); c.fillStyle = '#F6F3FF'; for (let i = 0; i < 34; i++) { c.globalAlpha = .25 + .5 * Math.abs(Math.sin(q + i)); c.fillRect((i * 97 % 101) / 101 * W, (i * 53 % 89) / 89 * H * .8, 1.6, 1.6); } c.globalAlpha = 1;
      for (const a of av) { a.e += (1 - a.e) * .06; const P = u => [W * (.5 + a.x * 1.35 * Math.cos(u * a.v * 2 + a.f)), H * (.5 + a.y * 1.5 * Math.sin(u * a.v * 3.4 + a.f * 2))], [x, y] = P(q), [x2, y2] = P(q + .04), an = Math.atan2(y2 - y, x2 - x), s = Math.min(36, H * .22) * a.s * a.e; for (let i = 1; i < 9; i++) { const [px, py] = P(q - i * .075); c.globalAlpha = .55 * (1 - i / 9) * a.e; c.fillStyle = COLORES[a.k]; c.beginPath(); c.arc(px, py, 2.6 * (1 - i / 10) * a.s + .4, 0, TAU); c.fill(); } c.globalAlpha = 1; c.save(); c.translate(x, y); c.rotate(an + Math.PI * .75); c.translate(-s * .5, -s * .55); dibuja(c, s, a.k, true, { vivo: .4 }); c.restore(); }
    }; requestAnimationFrame(F);
  };

  // un vuelo grande con su estela, para dar las buenas noticias
  M.vuelo = (cv, estela) => { const c = cv.getContext('2d'); let r = Extra.rastro(), u = 0, W = 0, H = 0; const F = t => { if (!cv.isConnected && u) return; requestAnimationFrame(F); if (document.hidden) return; const b = cv.getBoundingClientRect(), D = Math.min(2, devicePixelRatio || 1); if (Math.abs(W - b.width) > 1) { W = b.width; H = b.height; cv.width = W * D; cv.height = H * D; r = Extra.rastro(); } const q = t / 1000 % 1800, dt = Math.min(.05, (t - u) / 1000 || .016), x = W * .5 + Math.cos(q * 1.2) * W * .33, y = H * .47 + Math.sin(q * 2.4) * H * .24, a = Math.atan2(Math.cos(q * 2.4) * H * .576, -Math.sin(q * 1.2) * W * .396); u = t; c.setTransform(D, 0, 0, D, 0, 0); c.clearRect(0, 0, W, H); r.paso(c, estela, x, y, a, 62, 1.7, dt, q, Tema.col); c.save(); c.translate(x, y); c.rotate(a + Math.PI * .75); dibuja(c, 62, Tema.col, true, { vivo: .5 }); c.restore(); }; requestAnimationFrame(F); return cv; };

  // ---------- números
  const slot = () => Math.floor((Date.now() + desf) / 6e5); M.dia = (atras = 0) => new Date(Date.now() + desf - 288e5 - atras * 864e5).toISOString().slice(0, 10); M.turno = slot;
  M.lee = async k => { const r = await red('cuenta', { h: 'get', k }); return r?.e === 200 && Number.isFinite(r.v) ? r.v : r?.e === 404 ? 0 : null; };
  M.cuenta = async () => {
    const s = slot(), [a, b, h, t] = await Promise.all(['a-' + s, 'a-' + (s - 1), 'd-' + M.dia(), 'total'].map(k => k in viejo ? viejo[k] : M.lee(k))); if (a === null && h === null && t === null) return; if (Number.isFinite(b)) viejo = { ['a-' + (s - 1)]: b };
    const ahora = Math.max(a || 0, b || 0), hoy = Math.max(h || 0, ahora); M.num = { ahora, hoy, total: Math.max(t || 0, hoy) }; M.pintaNum();
  };
  M.n = v => (v || 0).toLocaleString(zona()); M.gente = n => T(n === 1 ? 'persona' : 'personas');
  const sube = (e, v) => { if (!e) return; const de = +e.dataset.v || 0; e.dataset.v = v; if (QUIETO || de === v) { e.textContent = M.n(v); return; } const t0 = performance.now(), F = t => { const u = Math.min(1, (t - t0) / 900), k = 1 - (1 - u) ** 4; if (+e.dataset.v !== v) return; e.textContent = M.n(Math.round(de + (v - de) * k)); if (u < 1) requestAnimationFrame(F); }; requestAnimationFrame(F); };
  M.pintaNum = () => {
    const q = M.num; if (chip) { const nuevo = d && d.n > visto && (d.adelantos.length || hayNueva()); chip.hidden = !q && !d; chip.classList.toggle('sin', !q); if (q) { chip.querySelector('b').textContent = M.n(q.ahora || q.hoy); chip.querySelector('span').textContent = M.gente(q.ahora || q.hoy) + ' ' + T(q.ahora ? 'ahora' : 'hoy'); } else { chip.querySelector('b').textContent = ''; chip.querySelector('span').textContent = T('En vivo'); } const e = chip.querySelector('em'); e.hidden = !nuevo; e.textContent = T(hayNueva() ? 'Actualiza' : 'Nuevo'); chip.classList.toggle('rey', M.admin); }
    if (q) for (const h of document.querySelectorAll('[data-num]')) sube(h, q[h.dataset.num]); document.querySelectorAll('[data-gente]').forEach(h => { h.textContent = M.gente(q?.ahora) + ' ' + T('ahora mismo'); }); document.querySelectorAll('.nums').forEach(e => { e.hidden = !q; }); casa.alContar?.(q);
  };

  // ---------- versión nueva
  const hayNueva = () => !!(d?.version && d.version.c > CODIGO && (firme || M.so === 'iphone')); M.hayNueva = hayNueva;
  const nota = o => enIngles() ? o.en || o.es : o.es || o.en; M.nota = nota;
  M.actualiza = async b => {
    if (M.so === 'iphone') { location.reload(); return; } b.disabled = true; const v = b.textContent; b.textContent = T(M.so === 'windows' ? 'Bajando…' : 'Abriendo la descarga…'); const r = await red(M.so === 'windows' ? 'actualiza' : 'baja', { de: 'vivo' }); if (r?.ok && M.so === 'windows') M.cambiada = true; b.disabled = false; b.textContent = v;
    const p = b.parentNode.querySelector('.res') || b.parentNode.appendChild(el('p', 'res')); p.className = 'res ' + (r?.ok ? 'ok' : 'mal'); p.textContent = T(r?.t || (r?.ok ? M.so === 'android' ? 'Se está bajando en tu navegador. Cuando termine, ábrelo y toca Instalar o Actualizar.' : 'Se está bajando. Ábrelo y reemplaza la versión que ya tienes.' : 'No se pudo. Revisa tu internet.')); suena(r?.ok ? 'listo' : 'mal');
  };
  const cajaVersion = () => {
    const c = el('div', 'caja version'), h = el('h3'); if (hayNueva()) { c.classList.add('hay'); h.textContent = T('Ya salió Skycloude') + ' ' + M.nom(d.version); c.append(h); const t = nota(d.version); if (t) c.append(el('p', 'salto', t)); const b = el('button', 'b1', T(M.so === 'iphone' ? 'Actualizar ahora' : 'Actualizar')); b.type = 'button'; b.onclick = () => { suena('despega'); M.actualiza(b); }; c.append(b); }
    else { h.textContent = T('Tienes la más nueva'); c.append(h, el('p', '', 'Skycloude ' + VERSION)); } if (M.so === 'windows' || M.so === 'macos' || M.so === 'android') c.append(otras()); return c;
  };
  // ---------- elegir qué versión instalar
  const otras = () => {
    const d = el('details', 'otras'), s = el('summary', '', T('Elegir qué versión instalar')), z = el('div'); z.append(el('p', '', T('Un momento…'))); d.append(s, z); let ya = false;
    d.ontoggle = async () => {
      if (!d.open || ya) return; ya = true; suena('boton'); const r = await red('versiones'), l = r?.l || []; if (!l.length) { ya = false; z.replaceChildren(el('p', '', T('No se pudo. Revisa tu internet.'))); return; }
      const g = el('div', 'versiones'), b = el('button', 'b1'), res = el('p', 'res'), que = el('p', 'salto'); let sel = null; g.setAttribute('role', 'radiogroup'); g.setAttribute('aria-label', T('Versión')); b.type = 'button'; res.hidden = true;
      const elige = (v, q) => { sel = v; for (const o of g.children) o.ariaChecked = String(o === q); que.textContent = nota(v) || ''; const mia = v.c === CODIGO; b.disabled = mia; b.textContent = mia ? T('Es la que tienes') : `${T('Instalar la')} ${M.nom(v)}`; };
      for (const v of l) { const q = el('button'); q.type = 'button'; q.setAttribute('role', 'radio'); q.append(el('b', '', M.nom(v)), el('span', '', T(v.c === CODIGO ? 'la que tienes' : v === l[0] ? 'la más nueva' : 'anterior'))); q.onclick = () => { suena('toc'); elige(v, q); }; g.append(q); }
      b.onclick = async () => { suena('despega'); b.disabled = true; const t = b.textContent, win = M.so === 'windows'; b.textContent = T(win ? 'Bajando…' : 'Abriendo la descarga…'); const r = await red(win ? 'actualiza' : 'baja', { de: 'otra', k: String(sel.c) }); if (r?.ok && win) M.cambiada = true; b.disabled = false; b.textContent = t; res.hidden = false; res.className = 'res ' + (r?.ok ? 'ok' : 'mal'); res.textContent = T(r?.t || (r?.ok ? M.so === 'android' ? 'Se está bajando en tu navegador. Cuando termine, ábrelo y toca Instalar o Actualizar.' : 'Se está bajando. Ábrelo y reemplaza la versión que ya tienes.' : 'No se pudo. Revisa tu internet.')); suena(r?.ok ? 'listo' : 'mal'); };
      z.replaceChildren(g, que, el('p', 'ojo', T(M.so === 'android' ? 'Una versión anterior puede tener errores que ya se corrigieron. En Android, primero tienes que desinstalar la que tienes, y se borran tus ajustes.' : 'Una versión anterior puede tener errores que ya se corrigieron.')), b, res); elige(l[0], g.firstChild);
    }; return d;
  };

  // ---------- adelantos
  M.fecha = f => { if (!f) return ''; const [y, m, x] = f.split('-').map(Number); return new Intl.DateTimeFormat(zona(), { day: 'numeric', month: 'long' }).format(new Date(y, m - 1, x)); };
  M.tarjeta = (a, urlLocal) => {
    const c = el('article', 'adel'), i = el('span', 'adeli', a.i || '✨'), t = el('div'), p = el('p', '', nota(a)); i.setAttribute('aria-hidden', 'true'); t.append(p); if (a.f) t.append(el('time', '', M.fecha(a.f))); c.append(i, t);
    if (a.foto || urlLocal) { const g = new Image(); g.alt = ''; g.loading = 'lazy'; g.decoding = 'async'; g.referrerPolicy = 'no-referrer'; g.onerror = () => { if (g.dataset.b || urlLocal) return g.remove(); g.dataset.b = 1; g.src = RAW + a.foto; }; g.src = urlLocal || (casa.fotos || WEB) + a.foto; c.append(g); } return c;
  };
  M.lista = () => { const f = document.createDocumentFragment(), pronto = Object.keys(SECRETAS).filter(k => d?.funciones[k] === 1); for (const k of pronto) f.append(teaser(k)); for (const a of d?.adelantos || []) f.append(M.tarjeta(a)); if (!f.childNodes.length) { const v = el('p', 'vacio', T('Todavía no hay adelantos. Aquí va a avisar JOSHUARAY432 lo que viene.')); f.append(v); } return f; };
  const teaser = k => { const c = el('article', 'adel teaser'), t = el('div'); c.append(M.muestra(k)); t.append(el('p', '', T(SECRETAS[k][1])), el('time', '', T('Muy pronto'))); const s = el('span', 'candado'); s.innerHTML = svg(CANDADO); c.append(t, s); return c; };
  // muestrita viva de algo secreto
  M.muestra = k => {
    if (SECRETAS[k][0] === 'tema') { const b = Tema.boton(k), m = el('span', 'mues'); m.style.background = b.style.background; m.setAttribute('aria-hidden', 'true'); return m; }
    const cv = el('canvas', 'mues'); cv.width = 180; cv.height = 108; cv.setAttribute('aria-hidden', 'true'); const c = cv.getContext('2d'); let r = Extra.rastro(), u = 0, uq = 0;
    const F = t => { if (!cv.isConnected && u) return; requestAnimationFrame(F); if (document.hidden || t - u < 30) return; const q = t / 1000 % 1800, dt = Math.min(.05, (t - u) / 1000 || .03), X = q * 88, y = 43 + Math.sin(q * 2.6) * 14, a = Math.atan2(Math.cos(q * 2.6) * 36, 88); u = t; if (q < uq) r = Extra.rastro(); uq = q; c.clearRect(0, 0, 180, 108); c.save(); c.scale(1.25, 1.25); c.translate(100 - X, 0); const px = X + Math.cos(a) * 15, py = y + Math.sin(a) * 15; r.paso(c, k, px, py, a, 32, .82, dt, q, Tema.col); c.translate(px, py); c.rotate(a + Math.PI * .75); dibuja(c, 32, Tema.col, true, { vivo: .5 }); c.restore(); }; requestAnimationFrame(F); return cv;
  };

  // ---------- la hoja En vivo
  M.abre = () => {
    const h = M.hoja('envivo', T('En vivo')), z = h.querySelector('.dentro'); z.innerHTML = '<div class="nums" hidden><canvas class="gentio" aria-hidden="true"></canvas><p class="ahora"><strong data-num="ahora">0</strong><span data-gente></span></p><dl><div><dd data-num="hoy">0</dd><dt></dt></div><div><dd data-num="total">0</dd><dt></dt></div></dl></div><div class="hueco"></div><h3 class="sub"></h3><div class="adels"></div><div class="caja pie"></div>';
    const dt = z.querySelectorAll('dt'); dt[0].textContent = T('hoy'); dt[1].textContent = T('desde que salió'); z.querySelector('.sub').textContent = T('Lo que viene'); M.cielito(z.querySelector('.gentio'));
    const pie = z.querySelector('.pie'); if (casa.contar) { const l = el('label', 'int'), s = el('span', '', T('Contar este aparato')), i = el('input'); s.append(el('small', '', T('Solo suma uno al contador. No manda tu nombre ni nada de tu pantalla.'))); i.type = 'checkbox'; i.setAttribute('role', 'switch'); i.checked = casa.contar(); i.onchange = () => { suena('boton'); casa.contar(i.checked); }; l.append(s, i); pie.append(l); }
    if (casa.admin) { const b = el('button', M.admin ? 'b2 rey' : 'b3'); b.type = 'button'; b.innerHTML = M.admin ? svg(CORONA) : ''; b.append(T(M.admin ? 'Panel de admin' : 'Soy el admin')); b.onclick = () => casa.admin(); pie.append(b); } if (!pie.childNodes.length) pie.remove();
    h.pinta = () => { z.querySelector('.hueco').replaceChildren(...(M.so === 'web' ? [] : [cajaVersion()])); z.querySelector('.adels').replaceChildren(M.lista()); M.pintaNum(); }; h.pinta(); marcaVisto(); ciclo(true);
  };
  const marcaVisto = () => { if (d && d.n > visto) { visto = d.n; casa.visto?.(visto); } M.pintaNum(); };

  // ---------- llega algo nuevo
  const recibe = (o, f, enVivo) => {
    const n = limpia(o); if (!n || d && n.n < d.n) return false; const antes = d, cambio = !antes || n.n !== antes.n; d = n; firme = !!f; if (!cambio) return false; M.secretas(); casa.alSoltar?.(); document.getElementById('envivo')?.pinta?.(); M.pintaNum(); if (!antes || !enVivo) return true;
    const nuevas = Object.keys(SECRETAS).filter(k => n.funciones[k] === 2 && antes.funciones[k] !== 2).map(k => T(SECRETAS[k][1])), ids = new Set(antes.adelantos.map(a => a.id)), ad = n.adelantos.filter(a => !ids.has(a.id)).length + Object.keys(SECRETAS).filter(k => n.funciones[k] === 1 && !antes.funciones[k]).length;
    if (hayNueva() && antes.version?.c !== n.version.c) { ofrece(); return true; } if (typeof Cielo !== 'undefined') Cielo.fiesta(); suena('despega'); M.dice(nuevas.length ? T('¡El servidor se actualizó! Ya tienes:') + ' ' + nuevas.join(', ') + '.' : ad ? T('Hay un adelanto nuevo. Míralo en En vivo.') : T('¡El servidor se actualizó!'), 6500); return true;
  };
  M.recibe = (o, f) => recibe(o, f, true); M.datos = () => d;
  // la tarjeta que ofrece la versión nueva, una sola vez por versión
  const ofrece = () => { if (!hayNueva() || M.so === 'web' || document.querySelector('.hojota,#idiomas')) return; const h = M.hoja('hayotra', T('¡Llegó una actualización!')), z = h.querySelector('.dentro'), c = cajaVersion(), b = el('button', 'b3', T('Después')); b.type = 'button'; b.onclick = h.cierra; c.append(b); h.classList.add('corta'); z.append(M.vuelo(el('canvas', 'vuelito'), 'arcoiris'), c); if (typeof Cielo !== 'undefined') Cielo.fiesta(); marcaVisto(); };

  // ---------- el ciclo: leer, contarse y contar
  let conto = 0; const ciclo = async ya => { // ya: la persona abrió En vivo y quiere el número de este momento
    if (corriendo || !red) return; corriendo = true; ult = Date.now();
    try { const r = await red('vivo'); if (r?.d) desf = Math.abs(r.d - Date.now()) > 9e4 ? r.d - Date.now() : 0; let o = null; if (r?.e === 200) try { o = JSON.parse(r.t); } catch { } if (o) { const primera = !sale; recibe(o, r.f, !!sale); M.fresco = true; sale = 1; M.secretas(); casa.alSoltar?.(); if (primera && d && d.n > visto) ofrece(); } if (!casa.solo) await red('late'); if (ya || Date.now() - conto > 28e4) { conto = Date.now(); await M.cuenta(); } } catch { } finally { corriendo = false; }
  };
  M.ciclo = ciclo;
  M.arranca = o => {
    casa = o; red = o.red; M.red = red; M.so = o.so; M.admin = !!o.esAdmin; visto = o.leidos || 0; if (o.ultimo) try { recibe(JSON.parse(o.ultimo), o.firme, false); } catch { }
    if (o.chip) { chip = el('button', 'vivo'); chip.id = 'vivo'; chip.type = 'button'; chip.hidden = true; chip.innerHTML = `<i></i>${svg(CORONA, ' class="cor"')}<b></b><span></span><em hidden></em>`; chip.onclick = e => { e.stopPropagation(); M.abre(); }; o.chip.append(chip); }
    corona(); M.secretas(); M.pintaNum(); setTimeout(ciclo, o.espera ?? 1200); setInterval(() => { if (!document.hidden && Date.now() - ult > 14e4) ciclo(); }, 5000); document.addEventListener('visibilitychange', () => { if (!document.hidden && Date.now() - ult > 4e4) ciclo(); });
  };
  const corona = () => { if (typeof Cielo !== 'undefined') Cielo.corona?.(M.admin); };
  M.haceAdmin = v => { M.admin = v; corona(); M.secretas(); casa.alSoltar?.(); M.pintaNum(); };
  return M;
})();
