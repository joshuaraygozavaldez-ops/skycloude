// La sección Música del panel: qué suena en esta computadora y su historia. Creado por JOSHUARAY432 (@djjshf46)
const Musica = (() => {
  let ahora = null, vez = 0, auto = false, ultima = '';
  const mismo = (a, b) => !!a && !!b && a.artista === b.artista && a.titulo === b.titulo;
  const di = (t, mal = true) => { const p = document.createElement('p'); p.className = 'res ' + (mal ? 'mal' : ''); p.textContent = tr(t); $('rolas').replaceChildren(p); };

  // le pregunta al programa qué suena; el nombre no sale de esta computadora hasta que se pide la historia
  const mira = async () => {
    const r = await pide('sonando'); let q = null; if ($('sonper')) $('sonper').hidden = r.permiso !== false;
    if (r.rola) { const p = Cancion.parte(r.rola.titulo); q = p.artista && !/spotify/i.test(r.rola.de) ? p : { artista: Cancion.quien0(r.rola.artista), titulo: Cancion.limpia(r.rola.titulo) }; q.de = r.rola.de; } // en YouTube el título suele traer también a quien canta
    if (!q?.titulo) { ahora = null; $('suena').hidden = true; return null; }
    if (!mismo(q, ahora)) { ahora = q; $('suena').querySelector('b').textContent = q.titulo; $('suena').querySelector('i').textContent = [q.artista, q.de].filter(Boolean).join(' · '); }
    $('suena').hidden = false; return q;
  };
  const cuenta = async c => {
    const yo = ++vez, z = $('rolas'); z.innerHTML = '<div class="caja rola buscando" aria-busy="true"><i></i><i></i><i></i></div>';
    let h; try { h = await Cancion.historia(c, Idioma.en ? 'en' : 'es'); } catch { if (yo === vez) di('No pude buscarla. Revisa tu internet e inténtalo otra vez.'); return; }
    if (yo !== vez) return; if (!h) return di('No encontré esa canción. Escribe su nombre y quién la canta.'); z.replaceChildren(Cancion.tarjeta(h)); son('listo');
  };
  // lo que se pide con palabras: «¿qué canción es?», «cuéntame la historia de la canción…»
  const orden = async o => {
    ir('musica'); if (o.q) { const c = Cancion.parte(o.q); $('rolaq').value = o.q; return cuenta(c); }
    const q = await mira(); if (!q) { son('mal'); return di('No veo ninguna canción en Spotify ni en YouTube. Ponla y pregúntame otra vez, o escribe su nombre.'); } cuenta(q);
  };
  const vigila = async () => { if (!E || pestana !== 'musica' && !auto) return; const q = await mira(), k = q ? q.artista + '|' + q.titulo : ''; if (!auto || !q || k === ultima) return; ultima = k; cuenta(q); if (pestana !== 'musica') apunta({ t: `Suena «${q.titulo}». Su historia está en Música.`, tipo: 'paso', h: Date.now() }); };
  const barras = t => { requestAnimationFrame(barras); const s = $('suena'); if (s.hidden || pestana !== 'musica' || document.hidden) return; const c = s.querySelector('canvas').getContext('2d'); c.clearRect(0, 0, 72, 72); for (let i = 0; i < 5; i++) { const h = 14 + 40 * Math.abs(Math.sin(t / 1000 * (2.1 + i * .47) + i * 1.7)); c.fillStyle = COLORES[(E.cfg.color + i) % COLORES.length]; c.beginPath(); c.roundRect(7 + i * 12.500, 36 - h / 2, 8, h, 4); c.fill(); } };
  const monta = () => {
    $('rolaf').onsubmit = e => { e.preventDefault(); const t = $('rolaq').value.trim(); if (!t) return $('rolaq').focus(); son('vuela'); cuenta(Cancion.parte(t)); };
    $('suenava').onclick = () => { if (ahora) { son('vuela'); cuenta(ahora); } }; setInterval(vigila, 5000); if (!QUIETO) requestAnimationFrame(barras);
  };
  return { monta, orden, mira, pinta: e => { const antes = auto; auto = !!e.cfg.musica; if (auto && !antes) { ultima = ''; vigila(); } } };
})();
