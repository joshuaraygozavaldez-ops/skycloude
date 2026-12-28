// Tu flecha con tu imagen: se elige, se acomoda y se recorta en forma de cursor. Lo comparten Windows, Mac y iPhone.
// La imagen nunca sale del aparato. Creado por JOSHUARAY432 (@djjshf46)
const Recorta = (() => {
  // la punta está arriba a la izquierda, igual que en comun.js
  const CURSOR = [[0, 0], [0, .86], [.2, .68], [.34, 1], [.5, .93], [.36, .62], [.63, .62]];
  const FORMAS = { cursor: ['Cursor', CURSOR], avion: ['Avión', AVION], flecha: ['Flecha', FLECHA], entera: ['Sin recortar', null] };
  const BORDES = { blanco: ['Blanco', '#FFFFFF'], oscuro: ['Oscuro', '#17102A'], color: ['Tu color', null], nada: ['Sin borde', ''] }, LADO = 192;
  const el = (n, c, t) => { const e = document.createElement(n); if (c) e.className = c; if (t) e.textContent = t; return e; };
  const camino = (c, p, N) => { const m = N * MARGEN, L = N - 2 * m; c.beginPath(); p.forEach(([x, y], i) => c[i ? 'lineTo' : 'moveTo'](m + x * L, m + y * L)); c.closePath(); };

  // e es cómo quedó acomodada: x, y (del centro, en lienzos), z (tamaño), g (giro en grados)
  const imagen = (c, img, e, N) => { const w = img.width, h = img.height, L = N * (1 - 2 * MARGEN), k = (e.forma === 'entera' ? Math.min(L / w, L / h) : Math.max(L / w, L / h)) * e.z; c.save(); c.translate(N / 2 + e.x * N, N / 2 + e.y * N); c.rotate(e.g * Math.PI / 180); c.imageSmoothingQuality = 'high'; c.drawImage(img, -w * k / 2, -h * k / 2, w * k, h * k); c.restore(); };
  const recorta = (c, img, e, N, color) => {
    const p = FORMAS[e.forma][1]; if (!p) return imagen(c, img, e, N); c.save(); c.lineJoin = 'round'; camino(c, p, N); c.clip(); imagen(c, img, e, N); c.restore();
    const b = e.borde === 'color' ? color : BORDES[e.borde][1]; if (b) { c.save(); c.lineJoin = 'round'; camino(c, p, N); c.strokeStyle = b; c.lineWidth = N * .042; c.stroke(); c.restore(); }
  };
  const abre = async f => {
    if (!f || !/^image\//.test(f.type || 'image/')) throw 0; let b; try { b = await createImageBitmap(f, { imageOrientation: 'from-image' }); } catch { const u = URL.createObjectURL(f); try { b = new Image(); b.src = u; await b.decode(); } finally { setTimeout(() => URL.revokeObjectURL(u), 4000); } }
    const w = b.width || b.naturalWidth, h = b.height || b.naturalHeight; if (!w || !h) throw 0; const k = Math.min(1, 1024 / Math.max(w, h)), c = el('canvas'); c.width = Math.max(1, Math.round(w * k)); c.height = Math.max(1, Math.round(h * k)); c.getContext('2d').drawImage(b, 0, 0, c.width, c.height); return c;
  };

  // pone una flecha ya recortada en todos los aviones de la app, o la quita con null
  const usa = async u => { if (!u) { MIA = null; return; } const i = new Image(); i.src = u; try { await i.decode(); MIA = i; } catch { MIA = null; } };

  // casa: { color(), guarda(dataURL) → { ok, t }, alUsar(), pista }
  const monta = (raiz, casa) => {
    let img = null; const e = { forma: 'cursor', borde: 'blanco', x: 0, y: 0, z: 1, g: 0 };
    const archivo = el('input'); archivo.type = 'file'; archivo.accept = 'image/*'; archivo.hidden = true;
    const elegir = el('button', 'b2', tr('Elegir una imagen')); elegir.type = 'button'; const mesa = el('div', 'mesa'), cv = el('canvas'); mesa.hidden = true; cv.width = cv.height = 640; cv.tabIndex = 0; cv.setAttribute('role', 'img'); cv.setAttribute('aria-label', tr('Tu imagen. Arrástrala para acomodarla; con las flechas del teclado también se mueve.'));
    const c = cv.getContext('2d'), pinta = () => { if (!img) return; const N = cv.width; c.clearRect(0, 0, N, N); c.globalAlpha = .26; imagen(c, img, e, N); c.globalAlpha = 1; recorta(c, img, e, N, casa.color()); const p = N * MARGEN; c.beginPath(); c.arc(p, p, 9, 0, 7); c.fillStyle = '#FF6B7A'; c.fill(); c.lineWidth = 3; c.strokeStyle = '#fff'; c.stroke(); };
    const grupo = (n, op, k) => { const g = el('div', 'fichas'); g.setAttribute('role', 'radiogroup'); g.ariaLabel = tr(n); for (const [v, [t]] of Object.entries(op)) { const b = el('button', '', tr(t)); b.type = 'button'; b.setAttribute('role', 'radio'); b.ariaChecked = String(e[k] === v); b.onclick = () => { son('toc'); e[k] = v; for (const q of g.children) q.ariaChecked = String(q === b); if (k === 'forma') bordes.hidden = v === 'entera'; pinta(); }; g.append(b); } return g; };
    const barra = (n, k, a, b, s) => { const l = el('label', 'barra'), i = el('input'); i.type = 'range'; i.min = a; i.max = b; i.step = s; i.value = e[k]; i.oninput = () => { e[k] = +i.value; pinta(); }; l.append(el('span', '', tr(n)), i); l.pon = () => { i.value = e[k]; }; return l; };
    const formas = grupo('Forma', FORMAS, 'forma'), bordes = grupo('Borde', BORDES, 'borde'), tam = barra('Tamaño', 'z', .4, 5, .01), giro = barra('Giro', 'g', -180, 180, 1);
    const res = el('p', 'res'), usar = el('button', 'b1', tr('Usar esta flecha')); usar.type = 'button'; res.hidden = true; mesa.append(cv, formas, bordes, tam, giro, usar); raiz.append(archivo, elegir, mesa, res);
    const di = (t, bien) => { res.hidden = !t; res.textContent = tr(t || ''); res.className = 'res ' + (bien ? 'ok' : 'mal'); };
    const llega = async f => { di(''); try { img = await abre(f); } catch { son('mal'); return di('No pude abrir esa imagen. Prueba con una JPG o PNG.'); } Object.assign(e, { x: 0, y: 0, z: 1, g: 0 }); tam.pon(); giro.pon(); mesa.hidden = false; elegir.textContent = tr('Elegir otra'); pinta(); son('foto'); };
    elegir.onclick = () => archivo.click(); archivo.onchange = () => { const f = archivo.files[0]; archivo.value = ''; if (f) llega(f); };
    raiz.ondragover = v => { v.preventDefault(); raiz.classList.add('suelta'); }; raiz.ondragleave = () => raiz.classList.remove('suelta'); raiz.ondrop = v => { v.preventDefault(); raiz.classList.remove('suelta'); const f = v.dataTransfer.files[0]; if (f) llega(f); };
    // un dedo o el mouse la mueve; dos dedos o la rueda la agrandan
    const dedos = new Map(), mide = () => { const [a, b] = [...dedos.values()]; return Math.hypot(a.x - b.x, a.y - b.y); }, zoom = k => { e.z = cl(e.z * k, .4, 5); tam.pon(); pinta(); };
    cv.onpointerdown = v => { cv.setPointerCapture(v.pointerId); dedos.set(v.pointerId, { x: v.clientX, y: v.clientY }); };
    cv.onpointermove = v => { const d = dedos.get(v.pointerId); if (!d) return; const w = cv.clientWidth, antes = dedos.size > 1 ? mide() : 0, n = dedos.size; e.x = cl(e.x + (v.clientX - d.x) / w / n, -1.5, 1.5); e.y = cl(e.y + (v.clientY - d.y) / w / n, -1.5, 1.5); d.x = v.clientX; d.y = v.clientY; if (antes > 8) zoom(mide() / antes); pinta(); };
    cv.onpointerup = cv.onpointercancel = v => dedos.delete(v.pointerId); cv.addEventListener('wheel', v => { v.preventDefault(); zoom(Math.exp(-v.deltaY * .0015)); }, { passive: false });
    cv.onkeydown = v => { const d = { ArrowLeft: [-1, 0], ArrowRight: [1, 0], ArrowUp: [0, -1], ArrowDown: [0, 1] }[v.key]; if (d) { v.preventDefault(); v.stopPropagation(); e.x += d[0] * .02; e.y += d[1] * .02; pinta(); } };
    usar.onclick = async () => { const s = el('canvas'); s.width = s.height = LADO; recorta(s.getContext('2d'), img, e, LADO, casa.color()); usar.disabled = true; const u = s.toDataURL('image/png'), r = await casa.guarda(u); usar.disabled = false; di(r.t, r.ok); if (!r.ok) return son('mal'); await usa(u); son('listo'); Tema.chispas(usar, 40); casa.alUsar?.(); };
    return { pinta };
  };
  return { monta, usa, recorta, FORMAS };
})();
