// La sección «En vivo» de la página: cuánta gente, lo que viene y la versión que el admin ya soltó.
// Creado por JOSHUARAY432 (@djjshf46)
{
  const R = document.documentElement, ES = () => R.dataset.l !== 'en', L = (es, en) => ES() ? es : en, N = v => v.toLocaleString(ES() ? 'es-MX' : 'en-US'), S = $('envivo'); let d = null, q = null, ult = 0;
  Vivo.cielito(S.querySelector('.gentio'));
  // ---------- números: aquí la página solo mira, no se cuenta a sí misma
  const lee = async k => { const r = await RedWeb('cuenta', { k }); return r.e === 200 ? r.v : r.e === 404 ? 0 : null; };
  const cuenta = async () => { const t = Vivo.turno(), [a, b, h, s] = await Promise.all(['a-' + t, 'a-' + (t - 1), 'd-' + Vivo.dia(), 'total'].map(lee)); if (h === null && s === null) return; const ahora = Math.max(a || 0, b || 0), hoy = Math.max(h || 0, ahora); q = Vivo.num = { ahora, hoy, total: Math.max(s || 0, hoy) }; pintaNum(); };
  const gente = (n, es, en) => N(n) + ' ' + (n === 1 ? L('persona ' + es, 'person ' + en) : L('personas ' + es, 'people ' + en));
  const pintaNum = () => {
    const c = $('chipvivo'), hay = q && q.total > 0; c.hidden = !hay; S.querySelector('.gente').hidden = !hay; if (!hay) return; const t = q.ahora ? gente(q.ahora, 'volando ahora', 'flying now') : q.hoy ? gente(q.hoy, 'la usaron hoy', 'used it today') : L(`Ya está en ${N(q.total)} ${q.total === 1 ? 'aparato' : 'aparatos'}`, `Already on ${N(q.total)} ${q.total === 1 ? 'device' : 'devices'}`); c.lastElementChild.textContent = q.ahora === 0 && q.hoy === 1 ? L('1 persona la usó hoy', '1 person used it today') : t; c.classList.toggle('sin', !q.ahora);
    $('nahora').textContent = N(q.ahora); $('lahora').textContent = q.ahora === 1 ? L('persona ahora mismo', 'person right now') : L('personas ahora mismo', 'people right now'); $('nmas').textContent = L(`${N(q.hoy)} hoy · ${N(q.total)} desde que salió`, `${N(q.hoy)} today · ${N(q.total)} since launch`);
  };
  // ---------- lo que viene
  const NOM = { galaxia: 'Galaxy trail', rayos: 'Lightning trail', hielo: 'Ice trail', oro: 'Gold theme' }, fecha = f => { const [y, m, x] = f.split('-').map(Number); return new Intl.DateTimeFormat(ES() ? 'es-MX' : 'en-US', { day: 'numeric', month: 'long' }).format(new Date(y, m - 1, x)); };
  const pintaAd = () => {
    const c = $('adels'); if (!d) return; const { el } = Vivo, s = Object.keys(SECRETAS).filter(k => d.funciones[k] === 1).map(k => { const a = el('article', 'adel teaser'), t = el('div'), p = el('span', 'candado'); a.append(Vivo.muestra(k)); t.append(el('p', '', L(SECRETAS[k][1], NOM[k])), el('time', '', L('Muy pronto', 'Coming soon'))); p.innerHTML = Vivo.svg('M7 11V8a5 5 0 0 1 10 0v3M5.500 11h13v9h-13z'); a.append(t, p); return a; });
    const a = d.adelantos.map(o => { const e = Vivo.tarjeta({ ...o, es: L(o.es || o.en, o.en || o.es), en: '' }), t = e.querySelector('time'); if (t && o.f) t.textContent = fecha(o.f); return e; }); c.replaceChildren(...s, ...a); if (!c.childNodes.length) c.append(el('p', 'vacio', L('Todavía no hay adelantos. Aquí va a avisar JOSHUARAY432 lo que viene.', "No sneak peeks yet. JOSHUARAY432 will post what's coming here.")));
  };
  // ---------- las descargas: las que trae la página o, si el admin ya soltó una igual o más nueva, esas
  let vers = [], elegida = null; const SOS = ['android', 'windows', 'mac'], chico = k => document.querySelector(`.tarjetas a[data-so=${k}]`)?.parentNode.querySelector('small'), baja = k => document.querySelector(`.tarjetas a[data-so=${k}]`), PAG = { c: Vivo.CODIGO, v: Vivo.VERSION, t: document.title, sha: document.querySelector('.huellas pre')?.textContent, a: SOS.map(k => baja(k)?.getAttribute('href')), s: SOS.map(k => chico(k)?.innerHTML) }; let puesta = PAG;
  const suelta = () => d?.version?.c >= PAG.c ? d.version : null;
  const pintaLista = () => {
    const l = vers.filter(x => d?.version && x.c <= d.version.c), c = $('otraver'); if (l.length && !suelta()) l.unshift(PAG); if (!c || !l.length) return; c.hidden = false; const { el } = Vivo, y = elegida || l[0];
    c.querySelector('.versiones').replaceChildren(...l.map((x, i) => { const b = el('button'); b.type = 'button'; b.setAttribute('role', 'radio'); b.ariaChecked = String(x.c === y.c); b.append(el('b', '', Vivo.nom(x)), el('span', '', i ? L('anterior', 'older') : L('la más nueva', 'the newest'))); b.onclick = () => { elegida = x === PAG ? null : x; pintaVer(); pintaLista(); }; return b; }));
  };
  const pintaVer = () => {
    const v = elegida || suelta() || PAG, pon = (h, s, sha) => { SOS.forEach((k, i) => { document.querySelectorAll(`a[data-so=${k}]`).forEach(a => { a.href = h[i]; }); const e = chico(k); if (e) e.innerHTML = s[i]; }); document.title = 'Skycloude ' + Vivo.nom(v); document.querySelector('.marca b').textContent = Vivo.nom(v); const p = document.querySelector('.huellas pre'); if (p) p.textContent = sha; puesta = v; }; if (v === puesta) return; if (v === PAG) return pon(PAG.a, PAG.s, PAG.sha); if (!v.archivos) return; const T = { android: 'Android 7+', windows: 'Windows 10/11, 64 bits', mac: 'macOS 13+' }; if (!Object.keys(T).every(k => /^Skycloude-[\d.]+-(Android\.apk|Windows\.zip|Mac\.zip)$/.test(v.archivos[k]?.[0]))) return;
    pon(SOS.map(k => 'descargas/' + v.archivos[k][0]), SOS.map(k => `${Vivo.nom(v)} · ${T[k]} · ${Math.round((+v.archivos[k][2] || 0) / 1048576)} MB`), SOS.map(k => v.archivos[k][1] + '  ' + v.archivos[k][0]).join('\n'));
  };
  const todo = () => { pintaNum(); pintaAd(); pintaVer(); pintaLista(); }, ciclo = async () => { ult = Date.now(); const r = await RedWeb('vivo'); if (r.e === 200) try { d = Vivo.limpia(JSON.parse(r.t)) || d; } catch { } const w = await RedWeb('versiones'); if (Array.isArray(w.l) && w.l.length) vers = w.l.filter(x => Number.isInteger(x?.c) && /^[\d.]{1,12}$/.test(x.v) && x.archivos).sort((a, b) => b.c - a.c); todo(); cuenta(); };
  new MutationObserver(todo).observe(R, { attributes: true, attributeFilter: ['data-l'] }); setTimeout(ciclo, 500); setInterval(() => { if (!document.hidden && Date.now() - ult > 15e4) ciclo(); }, 5000); document.addEventListener('visibilitychange', () => { if (!document.hidden && Date.now() - ult > 6e4) ciclo(); });
}
