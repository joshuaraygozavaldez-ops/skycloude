// La historia de una canción y dónde se publicó. Lo comparten Windows, Mac y iPhone. Creado por JOSHUARAY432 (@djjshf46)
//
// La historia viene de Wikipedia y los datos del disco, de MusicBrainz. A los dos solo se les pregunta por el nombre
// de la canción y de quien la canta: nada más sale del aparato.
const Cancion = (() => {
  const plano = s => (s || '').normalize('NFD').replace(/\p{M}/gu, '').toLowerCase().replace(/[’‘`´]/g, "'").replace(/[^\p{L}\p{N}' ]+/gu, ' ').replace(/\s+/g, ' ').trim();
  const espera = ms => new Promise(r => setTimeout(r, ms));

  // ---------- limpiar nombres: «Artista - Canción (Official Video) [4K]» → { artista, titulo }
  const BASURA = /\s*[([][^)\]]*(?:official|oficial|video|audio|lyric|letra|visuali[sz]er|remaster|\bhd\b|\bhq\b|\b4k\b|explicit|videoclip|en vivo|live|karaoke|subtitulad|traducid|sped up|slowed)[^)\]]*[)\]]/gi, INVITA = /\s*[([](?:ft|feat|featuring|con|with)\b\.? [^)\]]*[)\]]|\s+(?:ft|feat|featuring)\b\.? .*$/gi;
  const quien0 = a => limpia(a).replace(/\s*-\s*(?:topic|tema)$/i, '').replace(/\s*(?:vevo|official|oficial)$/i, '').trim(); // el canal de YouTube no siempre se llama igual que quien canta
  const limpia = t => { let s = (t || '').replace(BASURA, '').replace(/\s*\|.*$/, '').replace(/\s+(?:official (?:music )?video|video oficial|lyrics?|letra)\s*$/i, '').trim(); const q = s.replace(INVITA, '').trim(); if (q) s = q; return s.replace(/^["“«]+|["”»]+$/g, '').trim(); };
  const parte = t => { const m = /^(.{1,80}?)\s+[-–—]\s+(.{1,120})$/.exec((t || '').trim()); return m ? { artista: limpia(m[1]), titulo: limpia(m[2]) } : { artista: '', titulo: limpia(t) }; };

  // ---------- órdenes: «cuéntame la historia de la canción Thriller», «¿qué canción es?»
  const deOrden = t => {
    const o = (t || '').trim().replace(/^[¿¡\s]+|[?!.\s]+$/g, '').replace(/^(?:(?:oye|hey|ok|hola),?\s+)?(?:sky ?cloude?|sky ?claude)[,:]?\s+/i, ''), n = o.normalize('NFD').replace(/\p{M}/gu, '').toLowerCase(); let m;
    if (/^(?:que cancion (?:es|suena|esta sonando)(?: esta)?|que (?:suena|esta sonando)|como se llama (?:esta|la) cancion|what(?:'s| is) (?:this song|playing|the name of this song)|what song is (?:this|playing))$/.test(n)) return { ahora: true };
    if (/^(?:(?:cuentame|dime|dame|muestrame|tell me|show me) )?(?:la |the )?(?:historia|story|history) (?:de|of|behind) (?:esta cancion|lo que (?:suena|esta sonando|escucho)|la cancion que (?:suena|esta sonando)|this song|what's playing)$/.test(n)) return { ahora: true };
    if (m = /^(?:(?:cuentame|dime|dame|busca|muestrame|tell me|show me) )?(?:la |the )?(?:historia|story|history) (?:de|of|behind) (?:la |the )?(?:cancion|rola|song)(?: (?:de|llamada|called))? (.+)$/.exec(n)) return { q: n.length === o.length ? o.slice(o.length - m[1].length) : m[1] };
    return null;
  };

  // ---------- salir a preguntar
  // en Android la pantalla no sale a internet: la app pregunta por ella
  let sale = null; const pide = async u => { if (sale) { const r = await sale(u); if (r?.e !== 200) throw new Error(r?.e || 0); return JSON.parse(r.t); } const c = new AbortController(), t = setTimeout(() => c.abort(), 12000); try { const r = await fetch(u, { signal: c.signal, credentials: 'omit', referrerPolicy: 'no-referrer', headers: { Accept: 'application/json' } }); if (!r.ok) throw new Error(r.status); return await r.json(); } finally { clearTimeout(t); } };
  const ES_CANCION = /canci[oó]n|sencillo|composici[oó]n|corrido|balada|himno|bolero|cumbia|instrumental|\bsong\b|\bsingle\b|\btrack\b|\bcomposition\b|\banthem\b|\bballad\b/i;
  const recorta = (t, n = 900) => { const s = t.replace(/\s*\n+\s*/g, '\n').trim(); if (s.length <= n) return s; const c = s.slice(0, n), i = Math.max(c.lastIndexOf('. '), c.lastIndexOf('.\n')); return i > n * .45 ? c.slice(0, i + 1) : c.slice(0, c.lastIndexOf(' ')) + '…'; };
  // de las páginas que encuentra Wikipedia, la primera que de verdad habla de esa canción y de ese artista
  const elige = (pags, { titulo, artista }) => {
    const t = plano(titulo), a = plano(artista).split(/ (?:y|and|x|feat|ft|con) /)[0];
    return (pags || []).filter(p => p.extract && p.pageprops?.disambiguation === undefined).sort((p, q) => p.index - q.index).find(p => {
      const x = plano(p.extract), n = plano(p.title.replace(/\s*\([^)]*\)$/, ''));
      return (n === t || n.length > 3 && x.slice(0, 260).includes(t) && n.includes(t)) && ES_CANCION.test(x.slice(0, 420).split(t).join(' ') + (/\([^)]*\)$/.exec(p.title)?.[0] || '')) && (!a || x.includes(a));
    });
  };
  const wiki = async (c, l) => {
    const q = `${c.titulo} ${c.artista} ${l === 'es' ? 'canción' : 'song'}`.replace(/\s+/g, ' ');
    const r = await pide(`https://${l}.wikipedia.org/w/api.php?` + new URLSearchParams({ action: 'query', format: 'json', formatversion: '2', origin: '*', generator: 'search', gsrsearch: q, gsrlimit: '6', prop: 'extracts|info|pageprops', exintro: '1', explaintext: '1', exlimit: 'max', inprop: 'url', ppprop: 'disambiguation' }));
    return r.query?.pages || [];
  };
  // MusicBrainz pide no hacer más de una pregunta por segundo
  let ultima = 0; const mb = async (ruta, q) => { const falta = ultima + 1100 - Date.now(); ultima = Date.now() + Math.max(0, falta); if (falta > 0) await espera(falta); const u = `https://musicbrainz.org/ws/2/${ruta}?` + new URLSearchParams({ ...q, fmt: 'json' }); for (let i = 0; ; i++) try { return await pide(u); } catch (e) { if (i > 1 || !/50[0-9]|429/.test(e.message)) throw e; await espera(1500 * (i + 1)); ultima = Date.now(); } }; // si está lleno contesta 503: se espera y se insiste
  const comillas = s => '"' + s.replace(/[\\"]/g, ' ').trim() + '"', quien = r => (r['artist-credit'] || []).map(x => (x.name || x.artist?.name || '') + (x.joinphrase || '')).join('').trim();
  // varias grabaciones se llaman igual: gana quien más discos tiene con ella y, de esas, la que salió primero
  const dia = f => (f + '-99-99').slice(0, 10); // «1982» a secas cuenta después de «1982-11-30»: la fecha completa dice más
  const mejor = (l, { titulo, artista }, pista = '') => { // pista: lo que cuenta Wikipedia, por si nombra a quien la canta
    const t = plano(titulo), a = plano(artista), hay = (l || []).filter(r => (r.score ?? 100) >= 80 && plano(limpia(r.title)) === t && (!a || plano(quien(r)).includes(a) || a.includes(plano(quien(r))))), por = new Map();
    for (const r of hay) { const k = plano(r['artist-credit']?.[0]?.name || ''); por.set(k, (por.get(k) || (k.length > 2 && ` ${pista} `.includes(` ${k} `) ? 1000 : 0)) + (r.releases?.length || 0)); }
    const gana = [...por].sort((x, y) => y[1] - x[1])[0]?.[0]; let m = null;
    for (const r of hay) if (plano(r['artist-credit']?.[0]?.name || '') === gana) for (const d of r.releases || []) {
      if (d.status && d.status !== 'Official' || (d['release-group']?.['secondary-types'] || []).some(q => /Compilation|Live|Remix|DJ-mix|Mixtape/.test(q)) || !/^\d{4}/.test(d.date || '')) continue;
      if (!m || dia(d.date) < dia(m.d.date) || d.date === m.d.date && d['release-group']?.['primary-type'] === 'Single' && m.d['release-group']?.['primary-type'] !== 'Single') m = { r, d };
    }
    if (m) return { titulo: m.r.title, artista: quien(m.r), principal: m.r['artist-credit']?.[0]?.name, fecha: m.d.date, disco: m.d.title, tipo: m.d['release-group']?.['primary-type'] || '', pais: m.d.country || '', id: m.d.id, enlaceMB: 'https://musicbrainz.org/release/' + m.d.id };
    const f = q => dia(q['first-release-date'] || '9999'), r = hay.filter(q => plano(q['artist-credit']?.[0]?.name || '') === gana).sort((x, y) => f(x) < f(y) ? -1 : f(x) > f(y) ? 1 : 0)[0]; return r ? { titulo: r.title, artista: quien(r), principal: r['artist-credit']?.[0]?.name, fecha: r['first-release-date'] || '', enlaceMB: 'https://musicbrainz.org/recording/' + r.id } : null;
  };
  // los nombres propios del principio de una página: entre ellos suele estar quien la canta
  const nombres = (t, titulo) => { const v = new Set(), l = []; for (const m of (t || '').slice(0, 420).matchAll(/\p{Lu}[\p{L}\d'’-]*(?:(?: (?:de|del|la|los|y|of|the|and|&))? \p{Lu}[\p{L}\d'’-]*)*/gu)) { const n = m[0].replace(/[.'’-]+$/, ''), k = plano(n); if (k.length < 3 || k === plano(titulo) || /^(?:es|fue|la|el|los|las|una?|su|en|de|se|it|is|the|this|and|was|its|in|on|enero|julio|canci[oó]n|song)$/.test(k) || v.has(k)) continue; v.add(k); l.push(n); } return l.slice(0, 7); };
  // si lo que se encontró es de muchos años después de lo que cuenta Wikipedia, es otra versión o una reedición: mejor no decir fecha que decir una falsa
  const conAnio = (m, anio, pista) => !anio || !(+(m.fecha || '').slice(0, 4) > anio + 2) ? m : ` ${pista} `.includes(` ${plano(m.principal)} `) ? { titulo: m.titulo, artista: m.artista, principal: m.principal } : null;
  const grupo = (l, m) => {
    const g = (l || []).filter(q => (q.score ?? 100) >= 80 && plano(limpia(q.title)) === plano(limpia(m.titulo)) && plano(quien(q)).includes(plano(m.principal || m.artista)) && !(q['secondary-types'] || []).length && /^\d{4}/.test(q['first-release-date'] || '')).sort((x, y) => dia(x['first-release-date']) < dia(y['first-release-date']) ? -1 : 1)[0];
    return g ? { fecha: g['first-release-date'], disco: g.title, tipo: g['primary-type'] || '', grupo: g.id, enlaceMB: 'https://musicbrainz.org/release-group/' + g.id } : null;
  };
  const disco = async (c, previa) => {
    const pista = previa ? plano(previa.extract) : '', anio = +(/\b(?:1[89]|20)\d\d\b/.exec(previa?.extract || '') || [])[0], de = a => ` AND artist:${comillas(a)}`;
    const busca = async (x, mas) => mejor((await mb('recording', { query: `recording:${comillas(x.titulo)}` + mas, limit: '100' })).recordings, x, pista);
    let m = null; if (c.artista) m = await busca(c, de(c.artista)); else {
      const n = nombres(previa?.extract, c.titulo); if (n.length) m = await busca(c, ` AND (${n.map(a => 'artist:' + comillas(a)).join(' OR ')})`); m = m || await busca(c, ' AND status:official');
      // ya se sabe de quién es: ahora, su primer disco, cerca del año que dice Wikipedia
      if (m) { const r = await busca({ titulo: m.titulo, artista: m.principal }, de(m.principal) + (anio ? ` AND firstreleasedate:[${anio - 1} TO ${anio + 1}-12-31]` : '')).catch(() => null); m = r || conAnio(m, anio, pista); }
      const p = !m && /^(.+) (?:de|by|del) (.+?)$/i.exec(c.titulo); if (p) m = await busca({ titulo: p[1], artista: p[2] }, de(p[2]));
    }
    // entre las grabaciones no salió su disco original (las más famosas tienen cientos): se busca entre los discos que se llaman igual
    if (m && !m.id) { const g = await mb('release-group', { query: `releasegroup:${comillas(m.titulo)}${de(m.principal || m.artista)} AND primarytype:(single OR album OR ep)`, limit: '50' }).then(r => grupo(r['release-groups'], m)).catch(() => { incompleta = true; return null; }); if (g) m = { ...m, ...g }; else m.fecha = ''; } // sin disco no hay cómo saber si la fecha es la buena
    if (m?.id) try { const d = await mb('release/' + m.id, { inc: 'labels' }); m.disquera = [...new Set((d['label-info'] || []).map(x => x.label?.name).filter(x => x && x !== '[no label]'))].join(', '); } catch { }
    return m;
  };

  const memoria = new Map(); let incompleta = false; // si un servidor no contestó, la próxima vez se vuelve a preguntar
  // busca todo de una canción. Devuelve null si nadie la conoce, y lanza un error si no hay internet
  const historia = async (c, lengua = 'es') => {
    c = { titulo: limpia(c.titulo).slice(0, 120), artista: limpia(c.artista).slice(0, 80) }; if (!plano(c.titulo)) return null;
    const k = [lengua, plano(c.artista), plano(c.titulo)].join('|'); if (memoria.has(k)) return memoria.get(k);
    incompleta = false; let fallas = 0; const orden = lengua === 'en' ? ['en', 'es'] : ['es', 'en'], pags = {}; let w = null;
    // sin saber quién la canta, primero se lee Wikipedia: suele decirlo, y así no gana una versión cualquiera
    let previa = null; if (!c.artista) for (const l of orden) { pags[l] = await wiki(c, l).catch(() => { fallas++; return []; }); if (previa = elige(pags[l], c)) break; }
    const m = await disco(c, previa).catch(() => { fallas++; return null; }), x = m ? { titulo: limpia(m.titulo), artista: m.principal || c.artista } : c;
    // primero, la página que nombra a quien la canta, en cualquiera de los dos idiomas. Si no hay, la de una canción que se llama igual: muchas tienen cien versiones
    const mira = (l, q, duda) => { const p = elige(pags[l], q); if (p) w = { texto: recorta(p.extract), enlace: p.fullurl, lengua: l, duda }; return !!p; };
    for (const l of orden) { pags[l] = pags[l] || await wiki(x, l).catch(() => { fallas++; return []; }); if (mira(l, x, false)) break; }
    if (!w && x.artista) orden.some(l => mira(l, { titulo: x.titulo, artista: '' }, !!c.artista));
    if (!m && !w) { if (fallas) throw new Error('red'); memoria.set(k, null); return null; }
    const r = { titulo: m?.titulo || c.titulo, artista: m?.artista || c.artista, ...m, ...w }; if (!fallas && !incompleta) { if (memoria.size > 60) memoria.delete(memoria.keys().next().value); memoria.set(k, r); } return r;
  };

  // ---------- escribirlo
  const fecha = (f, z) => { const [y, m, d] = (f || '').split('-').map(Number); if (!y) return ''; const o = { year: 'numeric' }; if (m) o.month = 'long'; if (m && d) o.day = 'numeric'; return new Intl.DateTimeFormat(z, o).format(new Date(y, (m || 1) - 1, d || 1)); };
  const pais = (p, z) => { if (p === 'XW') return tr('Todo el mundo'); if (p === 'XE') return tr('Europa'); if (!/^[A-Z]{2}$/.test(p || '')) return ''; try { const n = new Intl.DisplayNames([z], { type: 'region' }).of(p); return n === p ? '' : n; } catch { return ''; } };
  const TIPO = { Single: 'Sencillo', Album: 'Álbum', EP: 'EP' };
  // o: { arte: promesa con la portada, grande: lo que hace el botón «Ver en grande» }
  const tarjeta = (h, o = {}) => {
    const z = Idioma.zona, el = (n, c, t) => { const e = document.createElement(n); if (c) e.className = c; if (t) e.textContent = t; return e; }, liga = (t, u) => { const a = el('a', '', t); a.href = u; a.target = '_blank'; a.rel = 'noopener noreferrer'; return a; };
    const c = el('article', 'caja rola'), dl = el('dl'), dato = (t, v) => { if (v) { const d = el('div'); d.append(el('dt', '', tr(t)), el('dd', '', v)); dl.append(d); } };
    const enc = el('div', 'encabezado'), nom = el('div'); nom.append(el('h3', '', h.titulo)); if (h.artista) nom.append(el('p', 'de', h.artista)); if (o.arte) o.arte.then(u => { if (!u) return; const g = new Image(); g.className = 'mini'; g.alt = ''; g.referrerPolicy = 'no-referrer'; g.onload = () => enc.prepend(g); g.src = u; }).catch(() => { }); enc.append(nom); c.append(enc); if (o.grande) { const b = el('button', 'b1 verla', tr('Ver en grande')); b.type = 'button'; b.onclick = o.grande; c.append(b); }
    dato('Salió', fecha(h.fecha, z)); dato(TIPO[h.tipo] || 'Disco', h.disco); dato('Dónde se publicó', pais(h.pais, z)); dato('Disquera', h.disquera); if (dl.children.length) c.append(dl);
    if (h.texto && h.duda) c.append(el('p', 'duda', tr('Wikipedia habla de una canción con este nombre. Puede ser otra versión.')));
    if (h.texto) { const t = el('div', 'cuento'); t.lang = h.lengua; for (const p of h.texto.split('\n')) t.append(el('p', '', p)); c.append(t); } else c.append(el('p', '', tr('Wikipedia todavía no cuenta su historia.')));
    const f = el('p', 'fuente'); if (h.enlace) f.append(tr('Historia de') + ' ', liga('Wikipedia', h.enlace), ' (', liga('CC BY-SA', 'https://creativecommons.org/licenses/by-sa/4.0/deed.' + (h.lengua || 'es')), ')'); if (h.enlaceMB) f.append(h.enlace ? '. ' : '', tr('Datos del disco de') + ' ', liga('MusicBrainz', h.enlaceMB)); if (tapa(h)) f.append(' · ', liga(tr('Portada'), 'https://coverartarchive.org/' + tapa(h))); if (f.childNodes.length) c.append(f); return c;
  };
  // las portadas las guarda Cover Art Archive, por el número del disco en MusicBrainz
  const tapa = h => { const [q, i] = h?.id ? ['release', h.id] : ['release-group', h?.grupo || '']; return /^[0-9a-f-]{36}$/.test(i) ? q + '/' + i : ''; }, portada = h => tapa(h) ? `https://coverartarchive.org/${tapa(h)}/front-500` : null;
  return { nombres, conAnio, grupo, tapa, portada, plano, limpia, parte, quien0, deOrden, elige, mejor, historia, fecha, pais, tarjeta, recorta, usa: f => { sale = f; } };
})();
if (typeof module !== 'undefined') module.exports = { Cancion };
