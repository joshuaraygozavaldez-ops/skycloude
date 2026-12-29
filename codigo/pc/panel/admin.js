// Panel de admin de Skycloude: solo sirve con la llave de GitHub del dueño. Creado por JOSHUARAY432 (@djjshf46)
//
// Aquí no hay ninguna contraseña escondida. Quien decide si puedes soltar algo es GitHub: sin una llave con permiso
// sobre el repositorio, este panel no cambia nada. La llave la guarda cada aparato cifrada y nunca llega a esta parte del código.
const Admin = (() => {
  const { el, svg, CORONA, EQUIS } = Vivo, VIVO = 'contents/servidor/vivo.json', VERS = 'contents/servidor/versiones.json', QUIEN = { name: 'JOSHUARAY432', email: '346246627+joshuaraygozavaldez-ops@users.noreply.github.com' }, CARAS = ['🚀', '🔥', '🌌', '⚡', '❄️', '👑', '🎨', '🎮', '🤖', '🎁', '👀', '💥'], REINTENTO = 'No pude hablar con GitHub. Revisa tu internet e inténtalo otra vez.';
  let base = null, borr = null, sha = null, lista = null, fotos = {}, pones = false, cara = CARAS[0], foto = null, h = null, z = null, B = null, ocupado = false, tseg = 0, dias = null;
  const red = (...a) => Vivo.red(...a), boton = (t, c, f) => { const b = el('button', c, t); b.type = 'button'; b.onclick = f; return b; }, copia = o => JSON.parse(JSON.stringify(o));
  // GitHub contesta en base64: hay que pasar por bytes para que los acentos y las caritas salgan bien
  const aTexto = b => new TextDecoder().decode(Uint8Array.from(atob(b.replace(/\s/g, '')), c => c.charCodeAt(0))), aBase = t => { const u = new TextEncoder().encode(t); let s = ''; for (let i = 0; i < u.length; i += 8192) s += String.fromCharCode(...u.subarray(i, i + 8192)); return btoa(s); };
  const gh = async (m, r, b) => { const q = await red('gh', { m, r, b }); let j = null; try { j = JSON.parse(q?.t || 'null'); } catch { } return { e: q?.e || 0, j }; };
  const porque = e => e === 0 ? REINTENTO : e === 401 ? 'Tu llave ya no sirve o venció. Haz una nueva.' : e === 403 || e === 404 ? 'A tu llave le falta permiso. Hazla otra vez: marca skycloude y deja «Contents» en «Read and write».' : e === 409 || e === 422 ? 'Algo cambió al mismo tiempo. Inténtalo otra vez.' : 'GitHub contestó con un error (' + e + '). Inténtalo otra vez.';

  // ---------- entrar
  const entrada = aviso => {
    h?.classList.remove('dentroya'); h.querySelector('.lanza')?.remove(); z.innerHTML = '<div class="caja"><h3>Solo entra el dueño</h3><p>GitHub comprueba que eres tú. Se hace una sola vez en cada aparato.</p><ol class="pasitos"><li><span>Crea tu llave. En GitHub elige <b>Only select repositories</b> y marca <b>skycloude</b>. Lo demás ya va puesto: baja, toca <b>Generate token</b> y cópiala.</span></li><li><span>Pégala aquí y entra.</span></li></ol></div><p class="chica2"></p>';
    const li = z.querySelectorAll('.pasitos li'); li[0].append(boton('Crear mi llave', 'b2', () => { sonar('vuela'); red('crear'); })); const f = el('form'), i = el('input', 'campo'), r = el('p', 'res'), b = el('button', 'b1', 'Entrar'); f.className = 'pasitos'; i.type = 'password'; i.autocomplete = 'current-password'; i.placeholder = 'github_pat_…'; i.ariaLabel = 'Tu llave de GitHub'; r.hidden = !aviso; r.textContent = aviso || ''; r.className = 'res mal'; f.style.gap = '10px'; f.append(i, b, r);
    f.onsubmit = async e => { e.preventDefault(); const v = i.value.trim(); if (!v) return i.focus(); b.disabled = true; b.textContent = 'Comprobando…'; r.hidden = true; const m = await entra(v); b.disabled = false; b.textContent = 'Entrar'; if (m === true) { i.value = ''; return; } r.textContent = m; r.hidden = false; sonar('mal'); }; li[1].append(f);
    const p = z.querySelector('.chica2'); p.className = 'vacio'; p.textContent = 'No le pases tu llave a nadie ni la pegues en un chat: con ella se puede cambiar tu servidor.';
  };
  const sonar = k => { if (typeof son === 'function') son(k); };
  const entra = async v => {
    if (!/^(github_pat_[A-Za-z0-9_]{40,300}|ghp_[A-Za-z0-9]{30,300})$/.test(v)) return 'Eso no parece una llave de GitHub. Empieza con github_pat_';
    const g = await red('llave', { v }); if (!g?.ok) return g?.t || 'Este aparato no pudo guardarla cifrada.'; const m = await comprueba(); if (m !== true) { await red('llave', { v: '' }); return m; }
    Vivo.haceAdmin(true); if (typeof Cielo !== 'undefined') Cielo.fiesta(); sonar('despega'); Vivo.dice('¡Bienvenido, admin! Ya tienes las cosas secretas.'); await carga(); return true;
  };
  // que sea del dueño y que de verdad pueda escribir: guardar un pedacito suelto no cambia nada en el repositorio
  const comprueba = async () => { const r = await gh('GET', ''); if (r.e !== 200) return porque(r.e); if (!r.j?.permissions?.push) return 'Esa llave no es del dueño de Skycloude.'; const w = await gh('POST', 'git/blobs', { content: 'ok', encoding: 'utf-8' }); return w.e === 201 ? true : porque(w.e || 0); };

  // ---------- cargar lo que está en vivo y lo que espera
  const carga = async () => {
    z.innerHTML = '<div class="caja"><p>Leyendo tu servidor…</p></div>'; const [a, b] = await Promise.all([gh('GET', VIVO + '?ref=main'), gh('GET', 'contents/servidor/lista.json?ref=main')]);
    if (a.e === 401) { await red('llave', { v: '' }); Vivo.haceAdmin(false); return entrada(porque(401)); } if (a.e !== 200 && a.e !== 404) { z.replaceChildren(caja('No cargó', porque(a.e)), boton('Intentar otra vez', 'b1', carga)); return; }
    let o = {}; try { o = a.e === 200 ? JSON.parse(aTexto(a.j.content)) : {}; } catch { } sha = a.j?.sha || null; base = Vivo.limpia(o) || Vivo.limpia({}); base.version = o.version || null; base.contador = o.contador; borr = copia(base); lista = null; if (b.e === 200) try { const l = JSON.parse(aTexto(b.j.content)); if (l?.c > (base.version?.c || 0)) lista = l; } catch { } fotos = {}; pones = !!lista; panel();
  };
  const caja = (t, p) => { const c = el('div', 'caja'); if (t) c.append(el('h3', '', t)); if (p) c.append(el('p', '', p)); return c; };

  // ---------- el panel
  const panel = () => {
    h.classList.add('dentroya'); z.replaceChildren(gente(), secretas(), adelantos(), version(), salir()); h.querySelector('.lanza')?.remove(); const l = el('div', 'lanza'); B = boton('', 'soltar', lanza); B.innerHTML = '<span><b></b><small></small></span>'; l.append(B); h.append(l); pintaBoton(); Vivo.pintaNum(); graba();
  };
  const cambios = () => { let n = 0; for (const k in SECRETAS) if (borr.funciones[k] !== base.funciones[k]) n++; const a = new Set(base.adelantos.map(q => q.id)), b = new Set(borr.adelantos.map(q => q.id)); for (const i of a) if (!b.has(i)) n++; for (const i of b) if (!a.has(i)) n++; if (lista && pones) n++; return n; };
  const pintaBoton = () => { if (ocupado || !B) return; clearTimeout(tseg); const n = cambios(); B.className = 'soltar' + (n ? '' : ' nada'); B.querySelector('b').textContent = 'Actualizar servidor para todos'; B.querySelector('small').textContent = n ? n === 1 ? '1 cambio sin soltar' : n + ' cambios sin soltar' : 'No hay cambios todavía'; };

  // cuánta gente
  const gente = () => { const c = el('div', 'caja'); c.innerHTML = '<h3>Tu gente</h3><div class="nums" hidden><canvas class="gentio" aria-hidden="true"></canvas><p class="ahora"><strong data-num="ahora">0</strong><span data-gente></span></p></div><div class="dias" hidden></div><p class="ejes" hidden><span></span><span>hoy</span></p><div class="tipos"></div>'; Vivo.cielito(c.querySelector('.gentio')); return c; };
  const graba = async () => {
    const c = z.querySelector('.dias'), e = z.querySelector('.ejes'), t = z.querySelector('.tipos'); if (!c) return; if (!dias) { const q = []; for (let i = 13; i >= 0; i--) { q.push(await Vivo.lee('d-' + Vivo.dia(i))); if (i === 7) await new Promise(r => setTimeout(r, 400)); } if (q.every(v => v === null)) return; dias = q.map(v => v || 0); setTimeout(() => { dias = null; }, 3e5); }
    const M = Math.max(1, ...dias); c.replaceChildren(...dias.map((v, i) => { const b = el('i'); b.style.setProperty('--h', v / M); b.style.animationDelay = i * 35 + 'ms'; b.title = Vivo.fecha(Vivo.dia(13 - i)) + ': ' + v; return b; })); c.setAttribute('role', 'img'); c.setAttribute('aria-label', 'Personas por día en las últimas dos semanas: ' + dias.join(', ')); e.firstChild.textContent = 'hace 13 días'; c.hidden = e.hidden = false;
    const tt = await Promise.all([['total', 'aparatos en total'], ['total-android', 'Android'], ['total-windows', 'Windows'], ['total-macos', 'Mac'], ['total-iphone', 'iPhone']].map(async ([k, n]) => [await Vivo.lee(k), n])); t.replaceChildren(...tt.filter(([v]) => v).map(([v, n]) => { const s = el('span'); s.append(el('b', '', Vivo.n(v)), ' ' + n); return s; }));
  };

  // cosas secretas: tuyas primero
  const secretas = () => {
    const c = caja('Cosas secretas', 'Tú ya las tienes en Estilo. Elige cuándo las ven los demás.');
    for (const k in SECRETAS) { const f = el('div', 'secreta'), n = el('strong', '', SECRETAS[k][1]), s = el('small'), g = el('div', 'tres'); n.append(s); g.setAttribute('role', 'radiogroup'); g.ariaLabel = SECRETAS[k][1]; const pinta = () => { const v = borr.funciones[k]; s.textContent = ['Nadie más la ve.', 'La ven con candado, pero no la pueden usar.', 'Todos la pueden usar.'][v]; [...g.children].forEach((b, i) => { b.ariaChecked = String(i === v); }); }; ['Solo yo', 'Adelanto', 'Para todos'].forEach((t, i) => { const b = boton(t, '', () => { borr.funciones[k] = i; sonar('toc'); pinta(); pintaBoton(); if (i === 2) Tema.chispas(b, 16); }); b.setAttribute('role', 'radio'); b.dataset.n = i; g.append(b); }); pinta(); f.append(Vivo.muestra(k), n, g); c.append(f); } return c;
  };

  // adelantos
  const adelantos = () => {
    const c = caja('Dar un adelanto', 'Todos lo leen en «En vivo» cuando actualices el servidor.'), t = el('textarea', 'campo'), en = el('textarea', 'campo'), car = el('div', 'caritas'), fo = el('div', 'foto'), l = el('label', '', 'Agregar una foto'), i = el('input'), d = el('details', 'desliza'), r = el('p', 'res mal'), L = el('div', 'adels'); r.hidden = true; t.rows = 3; en.rows = 2; t.maxLength = en.maxLength = 400; t.placeholder = 'Ejemplo: en la 3.4 vas a poder ponerle música al avión'; t.ariaLabel = 'Qué viene'; en.placeholder = 'Lo mismo, en inglés'; en.ariaLabel = 'El adelanto en inglés'; en.lang = 'en'; d.append(el('summary', '', 'Ponerlo también en inglés'), en); car.setAttribute('role', 'radiogroup'); car.ariaLabel = 'Dibujito'; cara = CARAS[0]; foto = null;
    for (const q of CARAS) { const b = boton(q, '', () => { cara = q; sonar('toc'); [...car.children].forEach(x => { x.ariaChecked = String(x === b); }); }); b.setAttribute('role', 'radio'); b.ariaChecked = String(q === cara); car.append(b); }
    i.type = 'file'; i.accept = 'image/*'; const quita = () => { foto = null; i.value = ''; fo.querySelector('img')?.remove(); fo.querySelector('button')?.remove(); l.firstChild.textContent = 'Agregar una foto'; }; i.onchange = async () => { const a = i.files?.[0]; if (!a) return; r.hidden = true; try { const f = await achica(a); quita(); foto = f; const m = new Image(); m.alt = 'Tu foto'; m.src = f; fo.prepend(m); l.firstChild.textContent = 'Cambiar la foto'; fo.append(boton('Quitar', 'b3', quita)); } catch { r.textContent = 'No pude abrir esa foto. Prueba con otra.'; r.hidden = false; sonar('mal'); } }; l.append(i); fo.append(l);
    const pinta = () => { L.replaceChildren(...borr.adelantos.map(a => { const q = Vivo.tarjeta(a, fotos[a.id] && 'data:image/jpeg;base64,' + fotos[a.id]); q.classList.add('mio'); q.classList.toggle('nuevo', !base.adelantos.some(b => b.id === a.id)); const x = boton('', 'cerrar', () => { borr.adelantos = borr.adelantos.filter(b => b.id !== a.id); delete fotos[a.id]; sonar('boton'); pinta(); pintaBoton(); }); x.innerHTML = svg(EQUIS); x.ariaLabel = 'Quitar este adelanto'; q.append(x); return q; })); };
    const pon = boton('Agregar adelanto', 'b1', () => { const es = Vivo.texto(t.value, 400); if (!es) { t.focus(); return sonar('mal'); } const id = Date.now().toString(36) + Math.random().toString(36).slice(2, 5), a = { id, f: Vivo.dia(), i: cara, es, en: Vivo.texto(en.value, 400), foto: '' }; if (foto) { a.foto = `servidor/fotos/${id}.jpg`; fotos[id] = foto.slice(foto.indexOf(',') + 1); } borr.adelantos = [a, ...borr.adelantos].slice(0, 24); t.value = en.value = ''; quita(); d.open = false; sonar('listo'); Tema.chispas(pon, 26); pinta(); pintaBoton(); });
    c.append(car, t, d, fo, r, pon, L); pinta(); return c;
  };
  // la foto se guarda chica y sin los datos que trae la cámara, como el lugar donde se tomó
  const achica = async a => { const u = URL.createObjectURL(a); try { const g = new Image(); g.src = u; await g.decode(); const k = Math.min(1, 1200 / Math.max(g.naturalWidth, g.naturalHeight)), c = el('canvas'); c.width = Math.max(1, Math.round(g.naturalWidth * k)); c.height = Math.max(1, Math.round(g.naturalHeight * k)); const x = c.getContext('2d'); x.fillStyle = '#15111F'; x.fillRect(0, 0, c.width, c.height); x.drawImage(g, 0, 0, c.width, c.height); let q = .84, s = c.toDataURL('image/jpeg', q); while (s.length > 6e5 && q > .4) s = c.toDataURL('image/jpeg', q -= .12); return s; } finally { URL.revokeObjectURL(u); } };

  // versiones
  const version = () => {
    const c = caja('Versión'), v = Vivo.nom(base.version) || Vivo.VERSION; if (!lista) { c.append(el('p', '', `Todos tienen disponible la ${v}. Cuando le pidas una versión nueva a Claude y la suba, aparecerá aquí para que tú la sueltes.`)); return c; }
    const l = el('label', 'int'), s = el('span', '', `Soltar la ${Vivo.nom(lista)} para todos`), i = el('input'), n = lista.es; s.append(el('small', '', `Ahora todos tienen la ${v}.`)); i.type = 'checkbox'; i.setAttribute('role', 'switch'); i.checked = pones; i.onchange = () => { pones = i.checked; sonar('boton'); pintaBoton(); }; l.append(s, i); if (n) c.append(el('p', 'salto', n)); c.append(l);
    if (Vivo.so === 'android' || Vivo.so === 'windows' || Vivo.so === 'macos') if (lista.c > Vivo.CODIGO) c.append(boton(`Probar la ${Vivo.nom(lista)} antes que nadie`, 'b2', async e => { sonar('vuela'); const b = e.currentTarget; b.disabled = true; const r = await red('baja', { de: 'lista' }); b.disabled = false; Vivo.dice(r?.ok ? 'Se está bajando. Ábrela cuando termine.' : 'No la pude bajar. Revisa tu internet.'); })); return c;
  };
  const salir = () => boton('Salir del panel en este aparato', 'b3', async () => { await red('llave', { v: '' }); Vivo.haceAdmin(false); sonar('aterriza'); entrada(); });

  // la que se suelta y la que había quedan en la lista de versiones que la gente puede elegir
  const archiva = async (...vs) => {
    const v = await gh('GET', VERS + '?ref=main'); if (v.e !== 200 && v.e !== 404) return; let l = []; if (v.e === 200) try { l = JSON.parse(aTexto(v.j.content)); } catch { return; } if (!Array.isArray(l)) return;
    const n = l.length; for (const x of vs) if (x?.c && x.firma && !l.some(q => q.c === x.c)) l.push(x); if (l.length === n) return;
    l.sort((a, b) => b.c - a.c); const b = { message: 'Lista de versiones', content: aBase(JSON.stringify(l, null, 1) + '\n'), branch: 'main', author: QUIEN, committer: QUIEN }; if (v.e === 200) b.sha = v.j.sha; await gh('PUT', VERS, b);
  };

  // ---------- el botón grande
  const espera = ms => new Promise(r => setTimeout(r, ms)), paso = (p, t, s) => { B.style.setProperty('--p', p); B.querySelector('b').textContent = t; B.querySelector('small').textContent = s; };
  const lanza = async () => {
    if (ocupado) return; if (!cambios()) { sonar('mal'); return Vivo.dice('Primero cambia algo: suelta una cosa secreta o escribe un adelanto.'); } if (!B.classList.contains('seguro')) { B.classList.add('seguro'); B.querySelector('b').textContent = '¿Seguro? Toca otra vez'; B.querySelector('small').textContent = 'Lo va a ver todo el mundo'; sonar('pide'); tseg = setTimeout(pintaBoton, 5000); return; }
    clearTimeout(tseg); ocupado = true; B.className = 'soltar sube'; B.disabled = true; sonar('despega'); z.inert = true; const fin = m => { ocupado = false; B.disabled = false; z.inert = false; if (m) { Vivo.dice(m, 7000); sonar('mal'); } };
    try {
      paso(.12, 'Guardando…', 'Paso 1 de 2'); const nuevo = { n: 0, sello: new Date().toISOString(), version: pones && lista ? lista : base.version, funciones: borr.funciones, adelantos: borr.adelantos }; if (base.contador) nuevo.contador = base.contador;
      for (const a of borr.adelantos) if (fotos[a.id]) { const r = await gh('PUT', 'contents/' + a.foto, { message: 'Foto de un adelanto', content: fotos[a.id], branch: 'main', author: QUIEN, committer: QUIEN }); if (r.e !== 201 && r.e !== 200 && r.e !== 422) return fin(porque(r.e)); delete fotos[a.id]; }
      paso(.3, 'Guardando…', 'Paso 1 de 2'); let r; for (let i = 0; i < 2; i++) { const v = await gh('GET', VIVO + '?ref=main'); if (v.e !== 200 && v.e !== 404) return fin(porque(v.e)); let n = base.n; try { n = Math.max(n, JSON.parse(aTexto(v.j.content)).n | 0); } catch { } nuevo.n = n + 1; const b = { message: 'Servidor actualizado para todos', content: aBase(JSON.stringify(nuevo, null, 1) + '\n'), branch: 'main', author: QUIEN, committer: QUIEN }; if (v.e === 200) b.sha = v.j.sha; r = await gh('PUT', VIVO, b); if (r.e !== 409) break; } if (r.e !== 200 && r.e !== 201) return fin(porque(r.e));
      if (pones && lista) await archiva(base.version, lista); // si falla no importa: la nueva ya salió
      for (const a of base.adelantos) if (a.foto && !borr.adelantos.some(b => b.id === a.id)) { const f = await gh('GET', 'contents/' + a.foto + '?ref=main'); if (f.j?.sha) await gh('DELETE', 'contents/' + a.foto, { message: 'Quitar la foto de un adelanto', sha: f.j.sha, branch: 'main', author: QUIEN, committer: QUIEN }); }
      // ya está en GitHub: falta que lo publique. Se comprueba leyendo lo mismo que leen todos
      const t0 = Date.now(); let ya = false; while (Date.now() - t0 < 3e5) { const s = Math.round((Date.now() - t0) / 1000); paso(Math.min(.95, .4 + s / 130), 'Mandándolo a todos…', `Paso 2 de 2 · ${s} s`); const v = await red('vivo', { fresco: true }); try { const o = JSON.parse(v.t); if (o.n >= nuevo.n) { Vivo.recibe(o, v.f); ya = true; break; } } catch { } for (let i = 0; i < 4 && Date.now() - t0 < 3e5; i++) { await espera(1000); const q = Math.round((Date.now() - t0) / 1000); paso(Math.min(.95, .4 + q / 130), 'Mandándolo a todos…', `Paso 2 de 2 · ${q} s`); } }
      base = Vivo.limpia(nuevo); base.version = nuevo.version; base.contador = nuevo.contador; borr = copia(base); if (pones) { lista = null; pones = false; } paso(1, '¡Listo! Ya es de todos', ya ? 'A quien la tenga abierta le llega en unos 3 minutos' : 'GitHub va lento: llegará solo en unos minutos'); if (typeof Cielo !== 'undefined') Cielo.fiesta(); Tema.chispas(B, 60); sonar('listo'); await espera(4200); fin(); if (h.isConnected) panel();
    } catch { fin(REINTENTO); } finally { if (ocupado) fin(); if (!cambios() || !B.classList.contains('nada')) pintaBoton(); }
  };

  return { async abre() {
    if (ocupado) return Vivo.dice('Espera un momento: se está mandando a todos.'); Vivo.cierra(); h = Vivo.hoja('admin', 'Panel de admin', svg(CORONA)); h.lang = 'es'; z = h.querySelector('.dentro'); const cerrar = h.cierra; h.querySelector('.cerrar').onclick = () => { if (ocupado) return Vivo.dice('Espera un momento: se está mandando a todos.'); cerrar(); }; z.innerHTML = '<div class="caja"><p>Un momento…</p></div>';
    const q = await red('hay'); if (!q?.hay) return entrada(); Vivo.haceAdmin(true); await carga();
  } };
})();
