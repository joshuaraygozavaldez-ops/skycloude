// Página de Skycloude. Creado por JOSHUARAY432 (@djjshf46)
{
  const R = document.documentElement, ES = () => R.dataset.l !== 'en', lee = k => { try { return localStorage.getItem('skycloude-' + k); } catch { return null; } }, pon = (k, v) => { try { localStorage.setItem('skycloude-' + k, v); } catch { } };
  SON = false;
  // ---------- idioma
  const cambios = [], idioma = l => { R.dataset.l = R.lang = l; document.querySelectorAll('[data-idioma]').forEach(b => b.setAttribute('aria-pressed', b.dataset.idioma === l)); cambios.forEach(f => f()); };
  document.querySelectorAll('[data-idioma]').forEach(b => b.onclick = () => { pon('lang', b.dataset.idioma); idioma(b.dataset.idioma); Tema.chispas(b, 12); });

  // ---------- portada: letras que caen, despegue y cielos
  for (const s of document.querySelectorAll('h1>span')) { const t = s.textContent; s.setAttribute('aria-label', t); s.replaceChildren(...t.split(' ').flatMap((w, i) => { const e = document.createElement('i'); e.textContent = w; e.ariaHidden = 'true'; e.style.setProperty('--n', i); return i ? [' ', e] : [e]; })); }
  let color = +(lee('color') || 0) % COLORES.length, aire = false; const cielo = () => { Tema.acento(color); Cielo.pon({ activo: aire, ocupado: false, paso: false, cfg: { color, avion: true, planea: false } }); };
  Tema.estela = 'arcoiris'; Tema.pon(lee('tema') || 'noche'); cielo(); setTimeout(() => { aire = true; cielo(); }, QUIETO ? 0 : 900);
  let lista = false, cola = []; // lo que toques antes de que cargue la demo se guarda y se manda después
  const frame = document.querySelector('iframe'), manda = m => { if (lista) frame.contentWindow.postMessage(m, '*'); else cola.push(m); }, pinta = i => { color = i; pon('color', i); cielo(); document.querySelectorAll('#pinturas button').forEach((b, k) => { b.ariaPressed = String(k === i); }); manda({ color: i, tema: Tema.cual }); };
  const marca = () => document.querySelectorAll('#cielos button').forEach(b => b.ariaPressed = String(b.dataset.t === Tema.cual)); Object.keys(TEMAS).filter(k => !SECRETAS[k]).forEach((k, i) => { const b = Tema.boton(k); b.removeAttribute('role'); b.ariaLabel = TEMAS[k][0]; b.title = TEMAS[k][0]; b.onclick = () => { Tema.pon(k); pon('tema', k); pinta([0, 1, 6, 3, 2, 8][i]); marca(); Cielo.gira(); Tema.chispas(b, 20); }; $('cielos').append(b); }); marca();
  document.querySelector('.hero').addEventListener('click', e => { if (!e.target.closest('a,button') && Cielo.sobre(e.clientX, e.clientY)) Cielo.fiesta(); });

  // ---------- el botón principal se adapta a tu aparato
  const u = navigator.userAgent, so = /Android/i.test(u) ? 'android' : /iPhone|iPad|iPod/.test(u) || navigator.platform === 'MacIntel' && navigator.maxTouchPoints > 1 ? 'iphone' : /Win/.test(u) ? 'windows' : /Mac/.test(u) ? 'mac' : /Linux/.test(u) ? 'linux' : '', NOM = { android: 'Android', windows: 'Windows', mac: 'Mac', linux: 'Linux', iphone: 'iPhone' };
  const mio = document.querySelector(`[data-so="${so}"]`); if (mio) { const m = $('mio'); m.href = mio.getAttribute('href'); m.dataset.so = so; if (so !== 'iphone') m.download = ''; const f = () => { m.textContent = so === 'iphone' ? ES() ? 'Abrir en iPhone' : 'Open on iPhone' : ES() ? 'Descargar para ' + NOM[so] : 'Download for ' + NOM[so]; }; cambios.push(f); mio.closest('.baja').classList.add('tuya'); }
  let ta = 0; const avisa = s => { const a = $('aviso'); a.replaceChildren(ES() ? '¡Va en camino! Ahora sigue el ' : "It's on its way! Now follow the "); const l = document.createElement('a'); l.href = '#tutorial'; l.textContent = ES() ? 'tutorial de ' + NOM[s] : NOM[s] + ' tutorial'; l.onclick = () => { a.hidden = true; }; a.append(l, '.'); a.hidden = false; clearTimeout(ta); ta = setTimeout(() => { a.hidden = true; }, 9000); };
  document.querySelectorAll('a[data-so]').forEach(a => a.addEventListener('click', () => { const s = a.dataset.so; tab(s, false); if (s !== 'iphone') { avisa(s); Cielo.fiesta(); Tema.chispas(a, 44); } }));

  // ---------- demo
  const demoLista = () => { lista = true; const c = cola; cola = []; [{ idioma: ES() ? 'es' : 'en' }, { color, tema: Tema.cual, estela: 'arcoiris' }, ...c].forEach(manda); }; cambios.push(() => { if (lista) manda({ idioma: ES() ? 'es' : 'en' }); }); frame.addEventListener('load', demoLista); addEventListener('message', e => { if (e.source === frame.contentWindow && e.data?.demo === 'lista' && !lista) demoLista(); });
  const ORD = [['Abre YouTube y busca música', 'Open YouTube and search for music'], ['Prende la linterna', 'Turn on the flashlight'], ['Pon Bad Bunny en Spotify', 'Play Bad Bunny on Spotify'], ['Alarma a las 7 de la mañana', 'Set an alarm for 7 am'], ['Llévame a la playa', 'Take me to the beach']];
  ORD.forEach(([es, en], i) => { const b = document.createElement('button'); b.style.setProperty('--i', i); const f = () => { b.textContent = ES() ? es : en; }; f(); cambios.push(f); b.onclick = () => { manda({ orden: ES() ? es : en }); Tema.chispas(b, 16); salta(); }; $('ordenes').append(b); });
  COLORES.forEach((c, i) => { const b = document.createElement('button'); b.style.background = `linear-gradient(135deg,${BRILLO[i]},${c} 46%,${SOMBRA[i]})`; b.ariaLabel = b.title = NOMBRES[i]; b.ariaPressed = String(i === color); b.onclick = () => { pinta(i); Tema.chispas(b, 16); salta(); }; $('pinturas').append(b); });

  const salta = () => { const m = frame.parentElement; m.classList.remove('salta'); void m.offsetWidth; m.classList.add('salta'); };
  const cabe = () => { const w = frame.parentElement.clientWidth - 22; if (w > 0) frame.style.transform = `scale(${w / 390})`; }; addEventListener('resize', cabe); cabe();

  // ---------- música en grande: las líneas avanzan, y el botón la abre en el teléfono de muestra
  const lin = [...document.querySelectorAll('.lineas p')]; let va = 0; const canta = () => { lin.forEach((p, i) => { p.className = i === va ? 'va' : i < va ? 'fue' : ''; }); if (lin.length) lin[0].parentNode.style.setProperty('--y', -lin[va].offsetTop + 'px'); va = (va + 1) % lin.length; }; if (lin.length) { canta(); cambios.push(() => { va = 0; canta(); }); if (!QUIETO) setInterval(() => { if (!document.hidden) canta(); }, 2300); }
  $('vermusica').onclick = e => { Tema.chispas(e.currentTarget, 20); manda({ ver: 'musica' }); $('probar').scrollIntoView({ behavior: QUIETO ? 'auto' : 'smooth' }); salta(); };

  // ---------- personalidades
  const TON = [['Normal', 'Normal', 'Listo, abrí YouTube con tu búsqueda de gatos.', 'Done. YouTube is open with your cat search.'], ['Divertido', 'Funny', '¡Pum! Gatos en pantalla. Mi trabajo aquí está hecho, tú ponte cómodo.', 'Boom! Cats on screen. My work here is done, get comfy.'], ['Pirata', 'Pirate', '¡Arr, capitán! Hallé un tesoro de gatos en los mares de YouTube.', 'Arr, captain! I found a treasure of cats on the YouTube seas.'], ['Serio', 'Serious', 'Búsqueda completada.', 'Search completed.'], ['Cariñoso', 'Sweet', '¡Listo! Ojalá esos gatitos te alegren el día.', 'All done! I hope those kitties brighten your day.']]; let ton = 0, tw = 0;
  const dice = () => { const t = TON[ton][ES() ? 2 : 3], p = $('dice'); clearInterval(tw); if (QUIETO) { p.textContent = t; return; } let i = 0; p.textContent = ''; tw = setInterval(() => { p.textContent = t.slice(0, i += 2); if (i >= t.length) clearInterval(tw); }, 28); document.querySelectorAll('#tonos button').forEach((b, k) => b.ariaPressed = String(k === ton)); };
  TON.forEach(([es, en], i) => { const b = document.createElement('button'), f = () => { b.textContent = ES() ? es : en; }; b.style.setProperty('--i', i); f(); cambios.push(f); b.onclick = () => { ton = i; dice(); Tema.chispas(b, 12); }; $('tonos').append(b); }); cambios.push(dice);

  // ---------- tutorial
  const T = ['android', 'windows', 'mac', 'linux', 'iphone', 'tele'], tab = (k, foco) => T.forEach(q => { const on = q === k, b = $('t-' + q); b.ariaSelected = String(on); b.tabIndex = on ? 0 : -1; $('p-' + q).hidden = !on; if (on && foco) b.focus(); }); T.forEach((k, i) => { const b = $('t-' + k); b.onclick = () => { tab(k); Tema.chispas(b, 12); }; b.onkeydown = e => { const d = { ArrowRight: 1, ArrowLeft: -1 }[e.key]; if (d) tab(T[(i + d + T.length) % T.length], true); }; }); tab(location.hash === '#tele' ? 'tele' : so || 'android');

  // ---------- lo que se mueve al bajar
  const av = $('avance'); let pide = false; const sube = () => { pide = false; const m = R.scrollHeight - innerHeight, k = m > 0 ? scrollY / m : 0; av.style.setProperty('--k', k.toFixed(4)); $('barra').classList.toggle('fija', scrollY > 30); }; addEventListener('scroll', () => { if (!pide) { pide = true; requestAnimationFrame(sube); } }, { passive: true }); sube();
  const vis = document.querySelectorAll('.banda>h2,.baja,.cerebros article,.cancion,.pers,.tabs,.panel li,dl>div,details,.marco,.dos>div:first-child'); if ('IntersectionObserver' in window && !QUIETO) { const ojo = new IntersectionObserver(l => l.forEach(e => { if (e.isIntersecting) { e.target.classList.add('ve'); ojo.unobserve(e.target); } }), { rootMargin: '0px 0px -8% 0px' }); vis.forEach((e, i) => { e.classList.add('ap'); e.style.setProperty('--d', [...e.parentElement.children].indexOf(e) % 4 * .08 + 's'); ojo.observe(e); }); }
  if (matchMedia('(hover:hover)').matches && !QUIETO) document.querySelectorAll('.baja').forEach(c => { c.onpointermove = e => { const r = c.getBoundingClientRect(); c.style.setProperty('--rx', ((e.clientY - r.top) / r.height - .5) * -9 + 'deg'); c.style.setProperty('--ry', ((e.clientX - r.left) / r.width - .5) * 11 + 'deg'); }; c.onpointerleave = () => { c.style.removeProperty('--rx'); c.style.removeProperty('--ry'); }; });
  const au = $('autor'); au.replaceChildren(...[...au.textContent].map((l, i) => { const s = document.createElement('span'); s.textContent = l; s.ariaHidden = 'true'; s.style.setProperty('--i', i); return s; })); au.setAttribute('aria-label', 'JOSHUARAY432'); au.onclick = () => Tema.chispas(au, 60);
  window.Pagina = { ES, cambio: f => { cambios.push(f); f(); } };
  idioma(R.dataset.l === 'en' ? 'en' : 'es');
}
