// Reseñas y estrellas de Skycloude. Creado por JOSHUARAY432 (@djjshf46)
// Son reales: cada reseña es un «issue» público del repositorio, escrito por alguien con su cuenta de GitHub.
// Aquí solo se leen y se suman. Para quitar una, cierra o borra ese issue.
{
  const { ES, cambio } = window.Pagina, di = (es, en) => ES() ? es : en, crea = (t, c, x) => { const e = document.createElement(t); if (c) e.className = c; if (x != null) e.textContent = x; return e; };
  const RE = /^\s*([★⭐]{1,5})[☆\s]*/u, estrellas = t => { const m = RE.exec(t || ''); return m ? Math.min(5, [...m[1]].length) : 0; };
  // de qué repositorio es esta página: se sabe por la dirección de GitHub Pages, o por <meta name="repositorio">
  const repo = (() => { const m = document.querySelector('meta[name=repositorio]')?.content.trim(); if (/^[\w.-]+\/[\w.-]+$/.test(m || '')) return m; const h = /^([\w-]+)\.github\.io$/i.exec(location.hostname); return h ? h[1] + '/' + (location.pathname.split('/').filter(Boolean)[0] || h[1] + '.github.io') : ''; })(), web = 'https://github.com/' + repo;
  const DIBU = 'M12 2.6l2.9 6 6.600.9-4.800 4.600 1.200 6.500L12 17.400l-5.900 3.200 1.200-6.500L2.500 9.500l6.600-.9z', CINCO = [0, 1, 2, 3, 4].map(i => `<path transform="translate(${i * 24})" d="${DIBU}"/>`).join(''); let ids = 0;
  const fila = (n, tam) => { const s = document.createElementNS('http://www.w3.org/2000/svg', 'svg'), id = 'est' + ids++; s.setAttribute('viewBox', '0 0 120 24'); s.setAttribute('aria-hidden', 'true'); s.style.width = tam * 5 + 'px'; s.innerHTML = `<clipPath id="${id}"><rect width="${(+n || 0) * 24}" height="24"/></clipPath><g fill="#ffffff2e">${CINCO}</g><g fill="#FFC94A" clip-path="url(#${id})">${CINCO}</g>`; return s; };

  // ---------- poner tu reseña
  const PAL = [['Toca las estrellas', 'Tap the stars'], ['No me gustó', "I didn't like it"], ['Le falta', 'It needs work'], ['Está bien', "It's fine"], ['Me gustó', 'I liked it'], ['¡Me encantó!', 'I love it!']]; let mias = 0, mira = 0;
  const botones = [1, 2, 3, 4, 5].map(n => { const b = crea('button'); b.type = 'button'; b.setAttribute('role', 'radio'); b.tabIndex = n === 1 ? 0 : -1; b.innerHTML = `<svg viewBox="0 0 24 24" aria-hidden="true"><path d="${DIBU}"/></svg>`; b.onclick = () => { mias = n; mira = 0; ve(); Tema.chispas(b, 8 + n * 7); if (n === 5) Cielo.fiesta?.(); }; b.onpointerenter = e => { if (e.pointerType === 'mouse') { mira = n; ve(); } }; b.onpointerleave = () => { mira = 0; ve(); }; b.onkeydown = e => { const d = { ArrowRight: 1, ArrowUp: 1, ArrowLeft: -1, ArrowDown: -1 }[e.key]; if (d) { e.preventDefault(); mias = Math.max(1, Math.min(5, (mias || n) + d)); ve(); botones[mias - 1].focus(); } }; $('elige').append(b); return b; });
  const ve = () => { const n = mira || mias; botones.forEach((b, i) => { b.classList.toggle('si', i < n); b.setAttribute('aria-checked', String(i + 1 === mias)); b.tabIndex = i + 1 === (mias || 1) ? 0 : -1; b.setAttribute('aria-label', di(i ? i + 1 + ' estrellas' : '1 estrella', i ? i + 1 + ' stars' : '1 star')); }); $('palabra').textContent = di(...PAL[n]); };
  $('opina').onsubmit = e => {
    e.preventDefault(); if (!mias) { $('palabra').textContent = di('Primero elige tus estrellas.', 'Pick your stars first.'); $('elige').classList.remove('no'); void $('elige').offsetWidth; $('elige').classList.add('no'); return botones[0].focus(); }
    if (!repo) { $('comofunciona').textContent = di('Esto es una vista previa. Tu reseña se podrá publicar cuando la página esté en GitHub.', "This is a preview. You'll be able to post your review once the page is on GitHub."); return; }
    const t = $('texto').value.trim(); window.open(web + '/issues/new?title=' + encodeURIComponent('★'.repeat(mias) + '☆'.repeat(5 - mias) + ' ' + di('Reseña', 'Review')) + '&body=' + encodeURIComponent(t || di('Escribe aquí tu reseña.', 'Write your review here.')), '_blank', 'noopener'); Tema.chispas($('publica'), 40);
  };

  // ---------- leerlas
  let L = null, falla = false, est = null; const caja = 'skycloude-resenas';
  const pinta = () => {
    ve(); const n = L ? L.length : 0, p = n ? L.reduce((a, r) => a + r.n, 0) / n : 0; $('prom').hidden = !n; $('prom').textContent = n ? p.toLocaleString(ES() ? 'es-MX' : 'en-US', { minimumFractionDigits: 1, maximumFractionDigits: 1 }) : '–'; const pe = $('promestr'); pe.replaceChildren(fila(p, 26)); pe.setAttribute('aria-label', n ? di(`${p.toFixed(1)} de 5 estrellas`, `${p.toFixed(1)} out of 5 stars`) : di('Sin estrellas todavía', 'No stars yet'));
    $('cuantas').textContent = !repo ? di('Se activan cuando la página esté en GitHub', 'They turn on once the page is on GitHub') : falla ? di('No pude cargarlas ahora', "I couldn't load them right now") : !L ? di('Cargando…', 'Loading…') : n ? di(n === 1 ? '1 reseña' : n + ' reseñas', n === 1 ? '1 review' : n + ' reviews') : di('Todavía no hay reseñas', 'No reviews yet');
    $('barras').replaceChildren(...[5, 4, 3, 2, 1].map(k => { const c = L ? L.filter(r => r.n === k).length : 0, f = crea('div'), b = crea('i'); b.style.setProperty('--v', n ? c / n : 0); f.append(crea('span', '', k), b, crea('span', '', c)); return f; }));
    $('comofunciona').textContent = repo ? di('Se publica en GitHub con tu cuenta, a la vista de todos.', 'It gets posted on GitHub with your account, for everyone to see.') : di('Esto es una vista previa: aún no se puede publicar.', "This is a preview: posting isn't on yet."); $('todas').hidden = !repo || !n;
    const C = $('cartas'); if (repo && L && !n) { const v = crea('li', 'vacia'); v.append(crea('b', '', di('Sé la primera persona en dejar una.', 'Be the first to leave one.'))); C.replaceChildren(v); return; }
    C.replaceChildren(...(L || []).slice(0, 12).map(r => { const l = crea('li'), a = crea('div', 'quien'), y = crea('a', '', r.u); y.href = r.l; y.target = '_blank'; y.rel = 'noopener'; const f = crea('time', '', new Date(r.f).toLocaleDateString(ES() ? 'es-MX' : 'en-US', { day: 'numeric', month: 'short', year: 'numeric' })); f.dateTime = r.f; const s = fila(r.n, 20), q = crea('span', 'estr'); q.setAttribute('role', 'img'); q.setAttribute('aria-label', di(r.n + ' de 5 estrellas', r.n + ' out of 5 stars')); q.append(s); a.append(y, f); l.append(q); if (r.t) l.append(crea('p', '', r.t)); l.append(a); return l; }));
  };
  const limpia = t => (t || '').replace(/<!--[\s\S]*?-->/g, '').replace(/^\s*(?:Escribe aquí tu reseña\.|Write your review here\.)\s*$/u, '').replace(/\n{3,}/g, '\n\n').trim().slice(0, 600);
  const carga = async () => {
    if (!repo) return pinta();
    try { const g = JSON.parse(sessionStorage.getItem(caja) || 'null'); if (g && g.r === repo && Date.now() - g.h < 6e5) { L = g.L; est = g.e; } } catch { }
    pinta(); marca(); if (L) return;
    try {
      const pide = u => fetch('https://api.github.com/repos/' + repo + u, { headers: { Accept: 'application/vnd.github+json' } }).then(r => { if (!r.ok) throw 0; return r.json(); });
      const [i, r] = await Promise.all([pide('/issues?state=open&per_page=100&sort=created&direction=desc'), pide('')]);
      L = i.filter(x => !x.pull_request && estrellas(x.title)).map(x => ({ n: estrellas(x.title), t: limpia(x.body), u: x.user?.login || 'GitHub', l: x.html_url, f: x.created_at })); est = r.stargazers_count ?? null; try { sessionStorage.setItem(caja, JSON.stringify({ r: repo, h: Date.now(), L, e: est })); } catch { }
    } catch { falla = true; }
    pinta(); marca();
  };
  const marca = () => { const e = $('estrella'); e.hidden = !repo; e.href = web; e.target = '_blank'; e.rel = 'noopener'; $('todas').firstElementChild.href = web + '/issues'; $('stars').hidden = est == null; $('stars').textContent = est ?? ''; };
  cambio(pinta); carga();
}
