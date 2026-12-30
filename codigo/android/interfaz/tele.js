// La pantalla de Skycloude en la tele. Creado por JOSHUARAY432 (@djjshf46)
const IDEAS = ['Pon música para relajarme', 'Abre YouTube', 'Pon trailers de películas', 'Sube el volumen', 'Pausa', 'Pon videos de gatitos'], IDEN = ['Play relaxing music', 'Open YouTube', 'Play movie trailers', 'Turn up the volume', 'Pause', 'Play cat videos'];
let E = {}, oyendo = false, sinacc = false, luego = 0, donde = null;
const texto = (g, s = '') => { $('gran').textContent = g; $('sub').textContent = s; };
const reposo = () => { clearTimeout(luego); $('orbe').className = ''; const k = E.bn ? `${tr('Presiona')} ${E.bn} ${tr('en tu control y habla.')}` : tr('Presiona OK aquí y habla por el micrófono de tu control.'); texto(E.llama?.va ? `${tr('Di')} «${E.llama.nombre}»` : tr('¿Qué ponemos?'), `${k} ${tr('O dilo en tu teléfono: «pon música en la tele».')}`); };
const boton = (t, f, c) => { const b = document.createElement('button'); if (c) b.className = c; b.textContent = t; b.onclick = f; return b; };
// ---------- lo que avisa la app
window.oye = d => {
  const era = E; E = d; Idioma.pon(d.en ? 'en' : 'es'); $('quien').textContent = d.n; Hacker.pon(d.hacker, era.n); $('codigo').hidden = !d.codigo; $('cod').textContent = String(d.codigo || '').replace(/(\d{3})(?=\d)/, '$1 ');
  const f = $('falta'); f.replaceChildren(); f.hidden = true; if (!d.abre || !d.acc) { const p = document.createElement('p'); p.textContent = tr(d.abre ? 'Para apagar la tele, moverme en los menús o hablar con un botón del control, prende Skycloude en Accesibilidad.' : 'Para abrir apps cuando estés viendo otra cosa, la tele pide un permiso.'); if (!d.abre) { f.append(p, boton(tr('Dar permiso'), () => T.permiso('abre'))); f.hidden = false; } else if (!sinacc) { f.append(p, boton(tr('Prenderlo'), () => T.permiso('acc')), boton(tr('Ahora no'), () => { sinacc = true; f.hidden = true; $('orbe').focus(); })); f.hidden = false; } }
  if (!oyendo && !d.dijo || era.en !== d.en) reposo(); if (era.en !== d.en) { ideas(); fijos(); } if (!$('ajustes').hidden) ajustes(); if (era.codigo && !d.codigo && d.amigos.length > (era.amigos || []).length) { texto(tr('¡Juntos!'), tr('Di en tu teléfono: «pon música en la tele».')); }
};
window.escucha = (si, t) => { oyendo = !!si; clearTimeout(luego); $('orbe').className = si ? 'oye' : ''; if (si) texto(t || tr('Te escucho…'), t ? '' : tr('Habla cerca del control.')); else if (!t) luego = setTimeout(reposo, 6000); };
window.nivel = v => $('orbe').style.setProperty('--n', v);
window.va = t => { clearTimeout(luego); $('orbe').className = 'piensa'; texto(`«${t}»`, tr('Voy…')); };
window.dice = (ok, t) => { $('orbe').className = ''; if (t) $('sub').textContent = t; if (!ok && !$('gran').textContent.startsWith('«')) $('gran').textContent = tr('No se pudo'); clearTimeout(luego); luego = setTimeout(reposo, 9000); };
window.atras = () => { if (!$('ajustes').hidden) { cierra(); return true; } return false; };
// ---------- mover con las flechas: el que esté más cerca en esa dirección
const enfocables = () => [...($('ajustes').hidden ? document : $('ajustes')).querySelectorAll('button')].filter(b => b.offsetParent && !b.closest('[hidden]') && ($('ajustes').hidden ? !b.closest('#ajustes') : true));
const DIR = { ArrowUp: [0, -1], ArrowDown: [0, 1], ArrowLeft: [-1, 0], ArrowRight: [1, 0], arriba: [0, -1], abajo: [0, 1], izquierda: [-1, 0], derecha: [1, 0] };
addEventListener('keydown', e => { if (DIR[e.key]) { e.preventDefault(); mueve(DIR[e.key]); } });
window.boton_ = k => k === 'ok' ? (document.activeElement?.click ? document.activeElement.click() : 0) : DIR[k] && mueve(DIR[k]);
const mueve = d => {
  const a = document.activeElement, l = enfocables(); if (!l.includes(a)) return l[0]?.focus();
  const r = a.getBoundingClientRect(), cx = r.left + r.width / 2, cy = r.top + r.height / 2; let m = null, mv = 1e9; for (const b of l) { if (b === a) continue; const q = b.getBoundingClientRect(), x = q.left + q.width / 2 - cx, y = q.top + q.height / 2 - cy, va = d[0] ? x * d[0] : y * d[1], lado = Math.abs(d[0] ? y : x); if (va < 6 || d[0] && lado > r.height * .8) continue; const v = d[0] ? va + lado * 3 : Math.round(va / 36) * 1500 + lado; // primero la fila de junto, luego el más cercano
    if (v < mv) { mv = v; m = b; } } m?.focus();
};
addEventListener('focusin', e => { const b = e.target; b.scrollIntoView({ block: 'nearest', inline: 'nearest' }); if (!$('ajustes').contains(b)) { donde = b; const m = document.querySelector('main'), r = b.getBoundingClientRect(), q = m.getBoundingClientRect(); if (b.closest('#centro') || b.closest('header')) m.scrollTop = 0; else if (r.bottom > q.bottom - 30) m.scrollTop += r.bottom - q.bottom + 40; } });
// ---------- filas
const ideas = () => $('ideas').replaceChildren(...(E.en ? IDEN : IDEAS).map(t => boton(t, () => T.orden(t))));
const apps = () => { const l = JSON.parse(T.apps()); $('apps').replaceChildren(...l.map(a => { const b = boton('', () => T.orden((E.en ? 'open ' : 'abre ') + a.n), 'app'); b.setAttribute('aria-label', a.n); const s = document.createElement('span'); s.textContent = a.n; b.append(s); b.dataset.p = a.p; return b; })); let i = 0; const B = [...$('apps').children], sig = () => { const b = B[i++]; if (!b) return; const u = T.cara(b.dataset.p); if (u) { const g = new Image(); g.alt = ''; g.onload = () => { if (g.naturalWidth < g.naturalHeight * 1.3) { g.className = 'chica'; b.prepend(g); } else b.replaceChildren(g); }; g.src = u; } setTimeout(sig, 30); }; sig(); };
const FIJOS = new Map(), fijos = () => { document.querySelectorAll('h2,#ajb,#movb,#codigo p').forEach(e => { if (!FIJOS.has(e)) FIJOS.set(e, e.textContent); e.textContent = tr(FIJOS.get(e)); }); };
// ---------- ajustes
const cierra = () => { T.aprende(false); $('ajustes').hidden = true; (donde && donde.isConnected ? donde : $('orbe')).focus(); };
const ajustes = () => {
  const L = $('lista'), k = [...L.querySelectorAll('button')].indexOf(document.activeElement), h = document.createElement('h1'), op = (t, s, v, f) => { const b = boton('', f), d = document.createElement('span'), m = document.createElement('small'), e = document.createElement('em'); d.textContent = tr(t); m.textContent = s; d.append(m); e.textContent = v; b.append(d, e); return b; }, sn = v => tr(v ? 'Sí' : 'No'), l = []; h.textContent = tr('Ajustes');
  l.push(op('Botón del control para hablar', E.aprende ? tr('Presiona ahora el botón que quieras. Regresar cancela.') : E.acc ? tr('Desde cualquier app. Elige uno que no uses.') : tr('Primero prende Skycloude en Accesibilidad.'), E.aprende ? '…' : E.bn || tr('Ninguno'), () => E.acc ? E.bn && !E.aprende ? T.sinboton() : T.aprende(true) : T.permiso('acc')));
  l.push(op('Permiso de accesibilidad', tr('Para apagar la tele, moverme en los menús y usar un botón del control.'), sn(E.acc), () => T.permiso('acc'))); l.push(op('Abrir apps desde el teléfono', tr('Aunque estés viendo otra cosa.'), sn(E.abre), () => T.permiso('abre'))); if (E.micro || E.llama?.va) l.push(op('Oír «Skycloude» sin tocar nada', tr('Solo si la tele tiene su propio micrófono. El del control se abre cuando presionas un botón.'), sn(E.llama?.va), async () => { if (!E.mic) return T.permiso('mic'); T.llama('prende', String(!E.llama?.va)); oye(JSON.parse(T.estado())); }));
  l.push(op('Contestar en voz alta', '', sn(E.habla), () => T.voz(!E.habla)), op('Modo hacker', tr('Letras verdes, lluvia de código y pantalla de terminal. Es solo un estilo.'), sn(E.hacker), () => T.hacker(!E.hacker)), op('Idioma', '', E.en ? 'English' : 'Español', () => T.idioma(E.en ? 'es' : 'en'))); (E.amigos || []).forEach(a => { let seguro = 0; const b = op('Teléfono junto', a.n, tr('Quitar'), () => { if (Date.now() - seguro < 4000) return T.olvida(a.id); seguro = Date.now(); b.lastChild.textContent = tr('Presiona otra vez para quitarlo'); }); l.push(b); });
  l.push(op('Cerrar', '', '', cierra)); L.replaceChildren(h, ...l); l[k < 0 ? 0 : Math.min(k, l.length - 1)].focus();
};
// ---------- cielo de noche, tranquilo para no gastar
{ const c = $('cielo'), g = c.getContext('2d'); let W = 0, H = 0, ult = 0, fon = null, nub = []; const S = Array.from({ length: 80 }, () => [Math.random(), Math.random() * .8, Math.random() * 1.2 + .3, Math.random() * 6]);
  const lienzo = (w, h, f) => { const k = document.createElement('canvas'); k.width = w; k.height = h; f(k.getContext('2d')); return k; };
  const nube = (w, h) => lienzo(w, h, q => { for (let i = 0; i < 46; i++) { const u = Math.random(), x = w * (.16 + .68 * u), r = h * (.1 + .24 * Math.sin(u * Math.PI) * (.5 + Math.random() * .5)), y = h * .66 - r * Math.random() * 1.1, f = q.createRadialGradient(x, y - r * .3, 0, x, y, r); f.addColorStop(0, 'rgba(214,200,255,.2)'); f.addColorStop(1, 'rgba(120,96,190,0)'); q.fillStyle = f; q.fillRect(x - r, y - r, r * 2, r * 2); } });
  const arma = () => { W = c.width = innerWidth; H = c.height = innerHeight; fon = lienzo(W, H, q => { const f = q.createLinearGradient(0, 0, 0, H); f.addColorStop(0, '#120A24'); f.addColorStop(.65, '#23174a'); f.addColorStop(1, '#43296f'); q.fillStyle = f; q.fillRect(0, 0, W, H); }); nub = Array.from({ length: 6 }, (_, i) => [nube(W * (.42 + Math.random() * .3) | 0, H * .42 | 0), Math.random() * 1.5, .1 + i * .13, .003 + Math.random() * .004]); };
  const pinta = t => { requestAnimationFrame(pinta); if (t - ult < 66 || document.hidden) return; ult = t; if (W !== innerWidth) arma(); g.drawImage(fon, 0, 0); g.fillStyle = '#fff'; for (const [x, y, r, p] of S) { g.globalAlpha = .35 + .3 * Math.sin(t / 1400 + p); g.beginPath(); g.arc(x * W, y * H, r, 0, 7); g.fill(); } g.globalAlpha = .8; for (const [k, x, y, v] of nub) g.drawImage(k, ((x + t / 1000 * v) % 1.7 - .6) * W, y * H); g.globalAlpha = 1; };
  requestAnimationFrame(pinta); }
$('orbe').onclick = () => T.habla(); $('movb').onclick = () => T.movil(); $('ajb').onclick = () => { $('ajustes').hidden = false; ajustes(); };
oye(JSON.parse(T.estado())); ideas(); fijos(); reposo(); apps(); if (typeof dibuja === 'function') dibuja($('logo').getContext('2d'), 96, 0, true); $('orbe').focus();
addEventListener('focus', () => oye(JSON.parse(T.estado())));
