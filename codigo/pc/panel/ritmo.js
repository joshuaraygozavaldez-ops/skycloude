// Al ritmo y ambiente: la tarjeta de ajustes y el movimiento dentro de Skycloude. Creado por JOSHUARAY432 (@djjshf46)
// En Android la app escucha los golpes y mueve todo el teléfono; donde no se puede escuchar, se marca el ritmo con toques.
const Ritmo = (() => {
  const el = (n, c, t) => { const e = document.createElement(n); if (c) e.className = c; if (t != null) e.textContent = tr(t); return e; };
  let casa = null, z = null, st = {}, toques = [], bpm = 0, reloj = 0, lado = 1, firma = '';
  // un golpe: la portada salta, el renglón que va empuja y las tarjetas se mecen. f: fuerza; g: qué tanto bajo hay
  const golpe = ({ f = .7, g = 0 } = {}) => {
    if (QUIETO || document.hidden || !casa) return; const c = casa.cfg(), k = [1, .55, 1.7][c.ritmof || 0] * (f + g * .5), o = { duration: 300, easing: 'cubic-bezier(.2,.9,.3,1)' }; lado = -lado;
    const D = document.getElementById('escena'); if (D) { D.querySelector('.tapa')?.animate([{ filter: `brightness(${1 + .12 * k})` }, { filter: 'none' }], o); D.querySelector('.esp')?.animate([{ transform: `scale(${1 + .022 * k})` }, { transform: 'none' }], o); D.querySelector('.esl')?.animate([{ transform: `translateX(${5 * k * lado}px)` }, { transform: 'none' }], o); Escena.golpe?.(k); return; }
    if (st.apps && !c.ritmosolo && (!st.copia || c.ritmolupa)) return; // ya se mueve la pantalla completa
    [...document.querySelectorAll('.on>.caja,.on .hoja>.caja,.on>header')].slice(0, 7).forEach((e, i) => e.animate([{ transform: `translate(${(i % 2 ? -4 : 4) * k * lado}px,${-2.5 * k}px) rotate(${.25 * k * lado}deg)` }, { transform: 'none' }], o));
  };
  // ---------- marcar el ritmo a mano
  const para = () => { clearInterval(reloj); reloj = 0; bpm = 0; toques = []; };
  const toque = () => { const t = performance.now(); if (toques.length && t - toques[toques.length - 1] > 1800) toques = []; toques.push(t); golpe({ f: .8 }); if (toques.length < 4) return; const h = toques.slice(-8), d = h.slice(1).map((x, i) => x - h[i]).sort((a, b) => a - b), m = d[d.length >> 1]; bpm = Math.round(6e4 / m); clearInterval(reloj); if (st.apps) { casa.pide('ritmofijo', bpm); return; } reloj = setInterval(() => { if (!casa.cfg().ritmo) return para(); golpe({ f: .75 }); }, m); };
  // ---------- la tarjeta
  const sw = (t, s, k, inv) => { const l = el('label', 'int'), a = el('span', '', t), i = el('input'); if (s) a.append(el('small', '', s)); i.type = 'checkbox'; i.setAttribute('role', 'switch'); i.checked = inv ? !casa.cfg()[k] : !!casa.cfg()[k]; i.onchange = () => { son('boton'); casa.pon(k, inv ? !i.checked : i.checked); if (k === 'ritmo' && !i.checked) para(); setTimeout(mira, 150); }; l.append(a, i); return l; };
  const fila = (t, ops, va, f) => { const d = el('div', 'elige'), r = el('div', 'dosde'); r.setAttribute('role', 'radiogroup'); r.ariaLabel = tr(t); ops.forEach(([v, n]) => { const b = el('button', '', n); b.type = 'button'; b.setAttribute('role', 'radio'); b.ariaChecked = String(v === va); b.onclick = () => { son('toc'); f(v); setTimeout(mira, 150); }; r.append(b); }); d.append(el('span', '', t), r); return d; };
  const bot = (t, f, c = 'b2') => { const b = el('button', c, t); b.type = 'button'; b.onclick = f; return b; };
  const pinta = () => {
    if (!z) return; const c = casa.cfg(), n = JSON.stringify([c.ritmo, c.ritmosolo, c.ritmof, c.ritmov, c.sinambiente, c.orillas, c.siniconos, c.ritmolupa, st.permiso, st.servicio, st.como, st.apps, st.papel, st.lupano, st.detalle, bpm || st.bpm, Idioma.en]); if (n === firma) return; firma = n; const h = [el('h3', '', 'Al ritmo de la canción'), sw(st.apps ? 'Mover las apps al ritmo' : 'Mover al ritmo', st.apps ? 'Todo el teléfono da un empujón en cada golpe y tiembla con los graves.' : 'La portada y las tarjetas siguen el ritmo que marques.', 'ritmo')];
    if (c.ritmo) {
      if (st.apps) h.push(fila('Qué se mueve', [[false, 'Todas las apps'], [true, 'Solo Skycloude']], !!c.ritmosolo, v => casa.pon('ritmosolo', v)));
      h.push(fila('Fuerza', [[1, 'Suave'], [0, 'Normal'], [2, 'Fuerte']], c.ritmof || 0, v => casa.pon('ritmof', v))); if (st.apps && st.copia && !c.ritmosolo) h.push(fila('Cómo se mueve', [[false, 'Sin línea'], [true, 'Con zoom']], !!c.ritmolupa, v => casa.pon('ritmolupa', v)), el('p', 'chico', c.ritmolupa ? 'También mueve los videos, pero Android le pone una línea naranja y su icono de zoom.' : 'Sin línea naranja ni icono de zoom. En los videos la pantalla se queda quieta.')); if (st.apps && st.copia && !c.ritmosolo) h.push(sw('Que salten los iconos de inicio', 'Cada icono brinca con el golpe.', 'siniconos', true)); if (st.vibra) h.push(sw('Vibrar con los golpes', null, 'ritmov'));
      const p = el('p', 'chico');
      if (st.oye && !st.servicio) p.textContent = tr('Primero activa el permiso, en Volar.'); else if (st.oye && !st.permiso) { p.textContent = tr('Para medir los golpes, Android pide el permiso del micrófono. Mido lo que sale por la bocina, aquí mismo: no se graba ni se manda.'); h.push(p, bot('Dar permiso', () => { son('boton'); casa.pide('ritmopermiso'); })); }
      else if (st.lupano) p.textContent = tr('Android no me dejó mover la pantalla. Apaga y prende el permiso de accesibilidad de Skycloude, y abre la app otra vez.'); else if (!st.oye || /^(?:no|mudo|fijo)$/.test(st.como)) { p.textContent = bpm ? tr('Voy a') + ` ${bpm} BPM.` : tr(st.oye ? 'Este teléfono no me deja escuchar los golpes. Márcalos tú: toca cuatro veces al ritmo.' : 'Toca el botón cuatro veces, al ritmo de tu canción.'); h.push(p, bot('Marcar el ritmo', toque)); if (st.como === 'fijo') h.push(bot('Volver a escuchar', () => { son('boton'); bpm = 0; toques = []; casa.pide('ritmofijo', 0); })); }
      else p.textContent = st.como === 'oye' ? st.bpm ? tr('Voy a') + ` ${st.bpm} BPM.` : tr('Escuchando los golpes…') : tr('Pon una canción y empiezo.');
      if (!p.parentNode && !h.includes(p)) h.push(p); if (st.apps && st.permiso && st.detalle) h.push(el('p', 'chico', 'Detalle: ' + st.detalle), ...(st.como === 'oye' ? [bot('Marcar el ritmo a mano', toque)] : [])); h.push(el('p', 'chico', 'Si te marea, bájalo a Suave o apágalo.'));
    }
    h.push(sw('Ambiente de la canción', 'Los colores de la portada se mueven en el fondo.', 'sinambiente', true));
    if (st.apps && !c.sinambiente) h.push(sw('También en las orillas', 'Una luz suave, encima de todas las apps.', 'orillas'), bot(st.papel ? 'Ya es tu fondo de pantalla' : 'Ponerlo de fondo de pantalla', () => { son('vuela'); casa.pide('papel'); }), el('p', 'chico', 'Reemplaza tu fondo de ahora. Para quitarlo, elige otro en los ajustes de tu teléfono.'));
    if (st.apps) { const d = el('div', 'par'), r = el('p', 'res'); r.hidden = true; for (const [k, t] of [['cancion', 'La canción'], ['pregunta', 'Preguntar']]) d.append(bot(t, async () => { son('vuela'); const q = await casa.pide('ponwidget', k); r.hidden = !!q.ok; r.textContent = q.t || ''; })); h.push(el('h3', '', 'Widgets'), el('p', '', 'Ponlos en tu pantalla de inicio: la portada con sus botones, o pedirme algo.'), d, r); }
    z.replaceChildren(...h);
  };
  const mira = async () => { if (!casa || !z || document.hidden || !z.offsetParent && firma) return; try { st = await casa.estado() || {}; } catch { st = {}; } pinta(); };
  return { monta: (e, c) => { z = e; casa = c; mira(); setInterval(mira, 1500); addEventListener('focus', mira); }, golpe, mira, get ambiente() { return !casa || !casa.cfg().sinambiente; } };
})();
