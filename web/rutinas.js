// Rutinas y temporizadores del panel de Skycloude. Creado por JOSHUARAY432 (@djjshf46)
const Trazo = d => `<svg viewBox="0 0 24 24" aria-hidden="true"><path d="${d}"/></svg>`;
const Boton = (clase, dibujo, nombre, toca) => {
  const b = document.createElement('button');
  b.type = 'button'; b.className = clase; b.innerHTML = Trazo(dibujo); b.ariaLabel = b.title = tr(nombre); b.onclick = toca;
  return b;
};
const D_VUELA = 'M7 4.500v15l12-7.500z', D_EDITA = 'M4 20h4L19 9l-4-4L4 16zM13 7l4 4', D_QUITA = 'M6 6l12 12M18 6 6 18', D_SUBE = 'M12 19V5M6 11l6-6 6 6', D_OTRA = 'M19 12a7 7 0 1 1-2.200-5.100M19 4v4.500h-4.500';

const Rutinas = (() => {
  // ideas para empezar: solo llenan el editor, no se guardan hasta que la persona quiera
  const IDEAS = {
    'Modo estudio': ['Pon música lofi en YouTube', 'Pon el volumen al 25', 'Temporizador de 25 minutos para descansar'],
    'Hora de jugar': ['Abre Discord', 'Abre Roblox', 'Pon el volumen al 60'],
    'Buenos días': ['Qué día es hoy', 'Abre Gmail', 'Busca el clima de hoy'],
  };
  const español = t => Idioma.en ? Idioma.cadena(t) : '';
  const orden = p => p.e || p.t;
  const sabe = new Map(); // qué órdenes son gratis, para no preguntar dos veces
  const gratis = async l => {
    const faltan = [...new Set(l)].filter(t => t && !sabe.has(t));
    for (let i = 0; i < faltan.length; i += 40) {
      const q = faltan.slice(i, i + 40), r = await pide('gratis', '', JSON.stringify(q));
      r.l?.forEach((v, k) => sabe.set(q[k], v));
    }
  };

  // ---------- la lista
  let ultimas = null, lista = [];
  const resumen = r => {
    const n = r.pasos.length, ia = r.pasos.filter(p => sabe.get(orden(p)) === false).length;
    return tr(n === 1 ? '1 orden' : `${n} órdenes`) + ' · ' + tr(!ia ? 'gratis' : ia === 1 ? '1 con IA' : `${ia} con IA`);
  };
  const pintaLista = async () => {
    await gratis(lista.flatMap(r => r.pasos.map(orden)));
    $('rutlista').replaceChildren(...lista.map(r => {
      const li = document.createElement('li'), t = document.createElement('span'), s = document.createElement('small');
      t.textContent = r.nombre; s.textContent = resumen(r); t.append(s);
      const va = Boton('rutva', D_VUELA, 'Empezar', () => { Tema.chispas(va, 18); son('vuela'); pide('rutinava', r.nombre).then(q => q.ok || apunta({ t: q.t, tipo: 'error', h: Date.now() })); });
      va.ariaLabel = tr('Empezar') + ' ' + r.nombre;
      const ed = Boton('rutmini', D_EDITA, 'Cambiar', () => abre(r)); ed.ariaLabel = tr('Cambiar') + ' ' + r.nombre;
      li.append(va, t, ed); return li;
    }));
    $('rutlista').hidden = !lista.length; $('rutnada').hidden = !!lista.length;
  };
  const pinta = e => {
    const k = JSON.stringify(e.rutinas || []); if (k === ultimas) return;
    ultimas = k; lista = e.rutinas || []; pintaLista();
  };

  // ---------- el editor: un renglón por orden, y al lado si es gratis o necesita IA
  let viejo = '', reviso = 0, seguro = 0;
  const renglones = () => [...$('edpasos').children];
  const pasos = () => renglones().map(l => l.querySelector('input').value.trim()).filter(Boolean).map(t => ({ t, e: español(t) }));
  const marca = async () => {
    const vez = ++reviso, l = renglones().map(li => [li, li.querySelector('input').value.trim()]);
    await gratis(l.map(([, t]) => t && (español(t) || t)));
    if (vez !== reviso) return;
    for (const [li, t] of l) {
      const g = t ? sabe.get(español(t) || t) : null, m = li.querySelector('em');
      li.dataset.g = g === true ? 'si' : g === false ? 'ia' : ''; m.textContent = g == null ? '' : tr(g ? 'gratis' : 'con IA');
    }
    $('edmas').disabled = renglones().length >= 12;
  };
  let espera = 0; const prontoMarca = () => { clearTimeout(espera); espera = setTimeout(marca, 260); };
  const renglon = (t = '', tras = null) => {
    const li = document.createElement('li'), i = document.createElement('input'), m = document.createElement('em');
    i.className = 'campo'; i.maxLength = 300; i.autocomplete = 'off'; i.value = t; i.ariaLabel = tr('Orden'); i.placeholder = tr('Una orden, como «abre Spotify»');
    i.oninput = prontoMarca;
    i.onkeydown = e => {
      const l = renglones(), n = l.indexOf(li);
      if (e.key === 'Enter') { e.preventDefault(); if (i.value.trim() && l.length < 12) renglon('', li).focus(); }
      else if (e.key === 'Backspace' && !i.value && l.length > 1) { e.preventDefault(); li.remove(); l[Math.max(0, n - 1)].querySelector('input').focus(); marca(); }
    };
    i.onpaste = e => { // pegar varias líneas hace varios renglones
      const l = (e.clipboardData?.getData('text') || '').split(/\r?\n/).map(q => q.trim()).filter(Boolean); if (l.length < 2) return;
      e.preventDefault(); if (!i.value.trim()) i.value = l.shift().slice(0, 300); let u = li;
      for (const q of l) { if (renglones().length >= 12) break; u = renglon(q.slice(0, 300), u).closest('li'); } marca();
    };
    li.append(i, m, Boton('rutmini', D_SUBE, 'Subir', () => { const a = li.previousElementSibling; if (a) { a.before(li); son('toc'); } }), Boton('rutmini', D_QUITA, 'Quitar', () => { li.remove(); if (!renglones().length) renglon(); marca(); }));
    tras ? tras.after(li) : $('edpasos').append(li); $('edmas').disabled = renglones().length >= 12; return i;
  };
  const muestra = editando => { $('rutver').hidden = editando; $('rutedita').hidden = !editando; $('rutinas').scrollTop = 0; };
  const abre = (r, esNueva = false) => {
    viejo = esNueva ? '' : r?.nombre || ''; $('edtit').textContent = tr(viejo ? 'Cambiar rutina' : 'Rutina nueva'); $('ednombre').value = r?.nombre || ''; $('edpasos').replaceChildren();
    for (const p of r?.pasos?.length ? r.pasos : [{ t: '' }]) renglon(p.t);
    $('edborra').hidden = !viejo; $('edborra').textContent = tr('Borrar rutina'); seguro = 0; res('edres', null); muestra(true); marca(); son('boton'); if (!viejo) $('ednombre').focus();
  };
  const monta = () => {
    for (const [n, p] of Object.entries(IDEAS)) { const b = document.createElement('button'); b.type = 'button'; b.textContent = tr(n); b.onclick = () => abre({ nombre: tr(n), pasos: p.map(t => ({ t: tr(t) })) }, true); $('rutideas').append(b); }
    $('rutnueva').onclick = () => abre(null); $('edmas').onclick = () => renglon().focus(); $('edno').onclick = () => { muestra(false); son('boton'); };
    $('ednombre').onkeydown = e => { if (e.key === 'Enter') { e.preventDefault(); $('edpasos').querySelector('input').focus(); } };
    $('edguarda').onclick = async () => { const r = await pide('rutina', '', JSON.stringify({ viejo, nombre: $('ednombre').value, pasos: pasos() })); if (!r.ok) return res('edres', r); muestra(false); son('listo'); Tema.chispas($('rutnueva'), 30); };
    $('edborra').onclick = async () => { if (!seguro) { seguro = 1; $('edborra').textContent = tr('¿Seguro? Borrar'); son('pide'); return; } const r = await pide('rutinaborra', viejo); if (!r.ok) return res('edres', r); muestra(false); son('boton'); };
  };
  return { pinta, monta, abre };
})();

const Tiempos = (() => {
  let l = [], mapa = new Map(), rel = 0;
  const reloj = ms => { const s = Math.max(0, Math.ceil(ms / 1000)), h = s / 3600 | 0, m = (s / 60 | 0) % 60, d = n => String(n).padStart(2, '0'); return h ? `${h}:${d(m)}:${d(s % 60)}` : `${m}:${d(s % 60)}`; };
  const anda = () => { for (const a of l) { const f = mapa.get(a.id); if (!f) continue; const q = a.fin - Date.now(); f.n.textContent = reloj(q); f.li.style.setProperty('--v', cl(q / a.total, 0, 1)); f.li.classList.toggle('ya', q < 10500); } };
  const pinta = e => {
    l = (e.tiempos || []).slice().sort((a, b) => a.fin - b.fin);
    for (const [id, f] of mapa) if (!l.some(a => a.id === id)) { f.li.remove(); mapa.delete(id); }
    l.forEach((a, i) => {
      let f = mapa.get(a.id);
      if (!f) {
        const li = document.createElement('li'), n = document.createElement('b'), q = document.createElement('span');
        q.textContent = a.que || tr('Temporizador'); li.append(n, q, Boton('rutmini', D_QUITA, 'Quitar', () => { son('boton'); pide('tiempo', a.id); })); mapa.set(a.id, f = { li, n });
      }
      if ($('tiempos').children[i] !== f.li) $('tiempos').insertBefore(f.li, $('tiempos').children[i] || null);
    });
    $('tiempos').hidden = !l.length; anda(); clearInterval(rel); if (l.length) rel = setInterval(anda, 250);
  };
  const suena = () => { let n = 0; const toca = () => { son('listo'); if (++n < 5) setTimeout(toca, 700); }; toca(); Cielo.fiesta(); };
  return { pinta, suena };
})();
