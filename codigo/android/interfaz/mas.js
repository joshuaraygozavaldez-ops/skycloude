// Skycloude 3.5: ajustes de estilo, presentación, personalidad e IA propia.
// Creado por JOSHUARAY432 (@djjshf46)
{ const c = JSON.parse(J.estado()).cfg; Idioma.pon(c.lengua || c.idioma || Idioma.sugiere()); } // antes que nada, el idioma
const hayE = () => typeof E === 'undefined' ? null : E; // E vive en app.js
// la app sale a internet por su propio camino: la pantalla pide por nombre y la respuesta llega después, por oye('red')
const RedApp = (() => { let n = 0; const e = {}, red = (op, x = {}) => new Promise(r => { const k = ++n, t = setTimeout(() => { delete e[k]; r({ e: 0 }); }, 45000); e[k] = v => { clearTimeout(t); delete e[k]; r(v); }; const ya = J.servidor(JSON.stringify({ ...x, op, n: k })); if (ya) e[k](JSON.parse(ya)); }); red.llega = d => e[d.n]?.(d); return red; })();
// el mismo nombre que usa el panel de la compu, para compartir las rutinas y la música
const pide = (op, k = '', v = '') => RedApp(op, { k: String(k), v: String(v) }).then(r => r.t ? { ...r, t: tr(r.t) } : r); Object.defineProperty(window, 'pestana', { get: () => vista });
const Mas = (() => {
  let U = { tema: 'noche', estela: 'puntos', intro: true, leidos: 0 }, crudo = null, prov = null, provGuardada = null, vistaE = null; const M = { chispas: Tema.chispas };
  const tema = k => { Tema.pon(k); document.querySelectorAll('#temas button').forEach(b => b.ariaChecked = String(b.dataset.t === Tema.cual)); };
  const guarda = () => J.cfg('ui', crudo = JSON.stringify(U));
  const lee = s => { if (s === crudo) return; crudo = s; let v = {}; try { v = JSON.parse(s || '{}') || {}; } catch { } U = { tema: TEMAS[v.tema] && Vivo.puede(v.tema) ? v.tema : 'noche', estela: ESTELAS[v.estela] && Vivo.puede(v.estela) ? v.estela : 'puntos', intro: v.intro !== false, leidos: v.leidos | 0, vio: v.vio }; Tema.estela = U.estela; tema(U.tema); $('verintro').checked = U.intro; document.querySelectorAll('#estelas button').forEach(b => b.ariaChecked = String(b.dataset.e === U.estela)); };

  // ---------- temas y estelas
  for (const k in TEMAS) { const b = Vivo.marca(Tema.boton(k), k); Idioma.pagina(b); b.onclick = () => { if (!Vivo.puede(k)) return Vivo.pronto(b, k); son('boton'); pulso(); U.tema = k; tema(k); guarda(); M.chispas(b, 16); }; $('temas').append(b); }
  const mues = []; for (const [k, n] of Object.entries(ESTELAS)) { const b = document.createElement('button'), c = document.createElement('canvas'), t = document.createElement('span'); c.width = 180; c.height = 68; t.textContent = tr(n); b.dataset.e = k; b.setAttribute('role', 'radio'); Vivo.marca(b, k).append(c, t); b.onclick = () => { if (!Vivo.puede(k)) return Vivo.pronto(b, k); son('toc'); pulso(); U.estela = Tema.estela = k; guarda(); document.querySelectorAll('#estelas button').forEach(q => q.ariaChecked = String(q === b)); }; $('estelas').append(b); mues.push([k, c.getContext('2d'), Extra.rastro()]); }
  let um = 0, uq = 0; const muestras = t => { requestAnimationFrame(muestras); if (document.hidden || !hayE() || !$('cursor').classList.contains('on') || t - um < 30) return; const q = t / 1000 % 1800, dt = Math.min(.05, (t - um) / 1000), X = q * 88, y = 28 + Math.sin(q * 2.6) * 9, a = Math.atan2(Math.cos(q * 2.6) * 23.4, 88); um = t; if (q < uq) mues.forEach(m => m[2] = Extra.rastro()); uq = q; for (const [k, c, r] of mues) { c.clearRect(0, 0, 180, 68); c.save(); c.scale(1.25, 1.25); c.translate(100 - X, 0); const px = X + Math.cos(a) * 15, py = y + Math.sin(a) * 15; r.paso(c, k, px, py, a, 30, .74, dt, q, E.cfg.color); c.translate(px, py); c.rotate(a + Math.PI * .75); dibuja(c, 30, E.cfg.color, E.cfg.avion, { vivo: .5 }); c.restore(); } }; if (!QUIETO) requestAnimationFrame(muestras);

  // ---------- ideas para tocar
  const IDEAS = ['Abre YouTube y busca música', 'Prende la linterna', 'Pon Bad Bunny en Spotify', 'Temporizador de 10 minutos', 'Sube el volumen', 'Alarma a las 7 de la mañana', 'Llévame a la playa']; let ideasDe = null;
  // las rutinas van primero, para correrlas con un toque
  M.ideas = l => { const n = (l || []).map(r => r.nombre), k = JSON.stringify(n); if (k === ideasDe) return; ideasDe = k; $('ideas').replaceChildren(); const pon = (t, mia, f) => { const b = document.createElement('button'); b.textContent = t; b.classList.toggle('mia', mia); b.style.setProperty('--i', $('ideas').children.length); b.onclick = () => { son('vuela'); pulso(); M.chispas(b, 14); f(); }; $('ideas').append(b); }; for (const t of n) pon(t, true, () => pide('rutinava', t)); for (const t of IDEAS) pon(tr(t), false, () => J.orden(tr(t))); };

  // ---------- tu propia IA
  const IA = { claude: ['Claude', 'platform.claude.com', 'sk-ant-…'], openai: ['OpenAI', 'platform.openai.com/api-keys', 'sk-…'], gemini: ['Gemini', 'aistudio.google.com/apikey', 'AIza…'] }, deModelo = m => m.startsWith('claude') ? 'claude' : m.startsWith('gemini') ? 'gemini' : 'openai';
  const pideIA = () => { const e = vistaE; if (!e) return; const hay = e.cfg.api, g = e.cfg.prov || 'claude', p = prov, [n, web, ej] = IA[p]; document.querySelectorAll('#provs button').forEach(b => { b.ariaChecked = String(b.dataset.p === p); b.classList.toggle('puesta', hay && b.dataset.p === g); }); $('dedonde').innerHTML = hay && p === g ? `<b>${n} ${tr('está lista.')}</b> ${tr('Tu clave está guardada y cifrada en este teléfono.')}` : `${tr('Crea tu clave en')} <b>${web}</b> ${tr('y pégala aquí.')}${hay ? ` ${tr('Va a reemplazar la de')} ${IA[g][0]}.` : ''}`; $('key').placeholder = hay && p === g ? tr('Pega otra para cambiarla') : ej; $('keyg').textContent = hay && p === g ? tr('Cambiar o borrar clave') : tr('Guardar clave');
    const s = $('modelo'), llave = p + e.cfg.modelo + e.modelos.length; if (s.dataset.k !== llave) { s.dataset.k = llave; s.replaceChildren(); for (const [v, t] of e.modelos) if (deModelo(v) === p) s.add(new Option(tr(t), v)); s.add(new Option(tr('Otro modelo…'), '')); const esta = [...s.options].some(o => o.value && o.value === e.cfg.modelo), otro = !esta && deModelo(e.cfg.modelo) === p; s.value = esta ? e.cfg.modelo : otro ? '' : s.options[0].value; $('otro').hidden = !otro; if (otro) $('otro').value = e.cfg.modelo; } };
  document.querySelectorAll('#provs button').forEach(b => b.onclick = () => { son('boton'); pulso(); prov = b.dataset.p; $('keyr').hidden = true; pideIA(); });
  $('modelo').onchange = e => { $('otro').hidden = !!e.target.value; if (e.target.value) J.cfg('modelo', e.target.value); else { $('otro').value = ''; $('otro').focus(); } };
  $('otro').onchange = e => { const v = e.target.value.trim(); if (/^[\w.:\/-]{3,80}$/.test(v)) J.cfg('modelo', v); };

  // ---------- personalidad
  const PERS = { Normal: '', Divertido: 'Contesta con bromas cortas y mucha energía, como un amigo gracioso', Pirata: 'Habla como un pirata del aire, con «¡arr!» y «capitán»', Serio: 'Contesta formal, breve y sin bromas', Cariñoso: 'Sé muy amable y anima al usuario', 'In English': 'Always reply in simple English' };
  const ponPers = v => { J.cfg('estilo', v.trim().slice(0, 300)); listo($('estg'), tr('Guardada')); };
  for (const [n, w] of Object.entries(PERS)) { const v = tr(w), b = document.createElement('button'); b.textContent = tr(n); b.dataset.v = v; b.onclick = () => { pulso(); $('estilo').value = v; ponPers(v); }; $('pers').append(b); } $('estg').onclick = () => { pulso(); ponPers($('estilo').value); };

  // ---------- en vivo: gente, adelantos, cosas secretas y panel de admin
  // si algo secreto se guarda otra vez o el admin sale del panel, se regresa a lo de siempre
  const revisa = () => { let c = false; if (!Vivo.puede(U.estela)) { U.estela = 'puntos'; c = true; } if (!Vivo.puede(U.tema)) { U.tema = 'noche'; c = true; } if (c) guarda(); };
  M.vive = () => { const u = JSON.parse(J.servidor('{"op":"ultimo"}')); let cuenta = u.contar !== false; Vivo.arranca({ red: RedApp, so: 'android', chip: $('aire'), ultimo: u.t, firme: u.f, esAdmin: u.hay, leidos: U.leidos, solo: !!window.DEMO, visto: n => { U.leidos = n; guarda(); }, contar: window.DEMO ? null : v => { if (v !== undefined) { cuenta = v; J.servidor(JSON.stringify({ op: 'contar', v })); } return cuenta; }, admin: window.DEMO ? null : () => Admin.abre(), alSoltar: revisa }); };
  $('veren').onclick = () => { pulso(); Vivo.abre(); };

  $('verintro').onchange = e => { son('boton'); pulso(); U.intro = e.target.checked; guarda(); };
  $('tiktok').onclick = e => { e.stopPropagation(); son('vuela'); pulso(); M.chispas($('tiktok'), 24); J.ir('tiktok'); };
  $('cred').onclick = () => { son('listo'); pulso(); M.chispas($('cred'), 46); $('cred').classList.remove('baila'); void $('cred').offsetWidth; $('cred').classList.add('baila'); };

  M.pinta = (e, antes) => {
    vistaE = e; $('quieta').hidden = !e.cfg.quieto; lee(e.cfg.ui || ''); Tema.acento(e.cfg.color);
    const g = e.cfg.api ? e.cfg.prov || 'claude' : 'claude'; if (!prov || e.cfg.api && g !== provGuardada) prov = g; provGuardada = e.cfg.api ? g : null; pideIA();
    if (document.activeElement !== $('estilo')) $('estilo').value = e.cfg.estilo || ''; document.querySelectorAll('#pers button').forEach(b => b.classList.toggle('puesta', b.dataset.v === (e.cfg.estilo || '')));
    $('ruta').dataset.e = !(e.cfg.tunel || e.tunel.estado !== 'apagado') ? 'no' : e.tunel.estado === 'listo' ? 'si' : 'casi'; if (antes && !antes.activo && e.activo) M.chispas($('ya'), 30);
  };

  // ---------- presentación
  M.otra = () => { const I = document.createElement('button'); I.id = 'intro'; I.innerHTML = copiaIntro; document.body.append(I); M.larga = true; M.empieza(1); M.larga = false; }; const copiaIntro = $('intro').innerHTML;
  M.empieza = va => {
    const I = $('intro'), fuera = () => { if (I.classList.contains('fuera')) return; I.classList.add('fuera'); document.body.classList.add('llega'); setTimeout(() => I.remove(), 750); setTimeout(() => document.body.classList.remove('llega'), 1700); }; if (QUIETO || !U.intro && !va) { I.remove(); return; }
    $('intron').append(...[...'Skycloude'].map((l, i) => { const s = document.createElement('span'); s.textContent = l; s.style.setProperty('--i', i); return s; })); if (typeof Avion === 'object' && Avion.puede && !E.cfg.sinreal) { let fin = fuera; const larga = U.vio !== '3620' || M.larga, a = Avion.entrada(I, E.cfg.color, () => fin(), son, larga ? 0 : 3.62); if (a) { I.classList.add('real'); I.style.setProperty('--ya', larga ? '3.95s' : '.35s'); let ya = false; fin = () => { if (ya) return; ya = true; if (U.vio !== '3620') { U.vio = '3620'; guarda(); } a.acaba(); fuera(); }; I.onclick = fin; return; } } const c = $('introav').getContext('2d'), t0 = performance.now(); let q = [], n = 0;
    const F = t => { if (!I.isConnected) return; requestAnimationFrame(F); const u = (t - t0) / 1000, sale = Math.max(0, u - 2.15); c.clearRect(0, 0, 300, 300); const a = u * 2.1 - 1.2, x = 150 + Math.cos(a) * 58 * Math.max(0, 1 - sale), y = 150 + Math.sin(a * 2) * 26 * Math.max(0, 1 - sale) - sale * sale * 520; if (n % 2 === 0) q.push({ x, y, v: 0, n }); n++; q = q.filter(p => (p.v += .022) < 1); for (const p of q) { p.y += 1; c.globalAlpha = (1 - p.v) * .85; Extra.estela(c, p, 1 - p.v, COLORES[E.cfg.color], u); } c.globalAlpha = 1; c.save(); c.translate(x, y); c.rotate(sale ? Math.PI * .28 : Math.atan2(Math.cos(a * 2) * 52, -Math.sin(a) * 58) + Math.PI * .75); c.translate(-38, -42); dibuja(c, 84, E.cfg.color, E.cfg.avion, { vivo: .5 }); c.restore(); }; requestAnimationFrame(F);
    setTimeout(() => son('vuela'), 250); setTimeout(() => son('listo'), 900); setTimeout(fuera, 2650); I.onclick = fuera;
  };
  return M;
})();
