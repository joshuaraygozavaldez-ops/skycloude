// Cómo salen a internet la página, la versión de iPhone y el panel de admin web. En Android, Windows y Mac lo hace la app.
// Creado por JOSHUARAY432 (@djjshf46)
const RedWeb = (() => {
  const RAIZ = new URL('../', document.currentScript.src).href, RAW = 'https://raw.githubusercontent.com/joshuaraygozavaldez-ops/skycloude/main/', API = 'https://api.github.com/repos/joshuaraygozavaldez-ops/skycloude', CUENTA = 'https://abacus.jasoncameron.dev/', ESPACIO = 'skycloude.djjshf46', MEMO = 'skycloude-uso';
  const CREAR = 'https://github.com/settings/personal-access-tokens/new?name=Skycloude+admin&description=Panel+de+admin+de+Skycloude&target_name=joshuaraygozavaldez-ops&expires_in=180&contents=write';
  const memo = v => { try { if (v) localStorage.setItem(MEMO, JSON.stringify(v)); else return JSON.parse(localStorage.getItem(MEMO) || '{}') || {}; } catch { } return {}; };
  let llave = null; try { llave = sessionStorage.getItem('skycloude-llave'); } catch { } // solo mientras esta pestaña siga abierta
  const cuenta = async (h, k) => { const r = await fetch(`${CUENTA}${h}/${ESPACIO}/${k}`, { cache: 'no-store', credentials: 'omit', referrerPolicy: 'no-referrer' }), j = await r.json().catch(() => ({})); return { e: r.status, v: j.value }; };
  const ops = {
    async vivo({ fresco } = {}) { const t = Math.floor(Date.now() / (fresco ? 4e3 : 6e4)); for (const b of [RAIZ, RAW]) try { const r = await fetch(`${b}servidor/vivo.json?t=${t}`, { cache: 'no-store' }); if (r.ok) return { e: 200, t: await r.text(), d: Date.parse(r.headers.get('date') || '') || 0 }; } catch { } return { e: 0 }; },
    async versiones() { for (const b of [RAIZ, RAW]) try { const r = await fetch(`${b}servidor/versiones.json?t=${Math.floor(Date.now() / 6e4)}`, { cache: 'no-store' }); if (r.ok) return { l: await r.json() }; } catch { } return { l: [] }; },
    async cuenta({ k }) { return cuenta('get', k); },
    // suma este aparato: una vez cada diez minutos, una vez al día y una sola vez en la vida
    async late({ so = 'iphone' } = {}) { const u = memo(); if (u.no) return { e: 0 }; const t = Vivo.turno(), d = Vivo.dia(), q = []; if (u.t !== t) q.push(['a-' + t, () => { u.t = t; }]); if (u.d !== d) q.push(['d-' + d, () => { u.d = d; }]); if (!u.p) q.push(['total', () => { u.p = 1; }], ['total-' + so, () => { }]); for (const [k, f] of q) if ((await cuenta('hit', k)).e === 200) { f(); memo(u); } return { e: 200 }; },
    async gh({ m, r, b }) { if (!llave) return { e: 401 }; const q = await fetch(API + (r ? '/' + r : ''), { method: m, cache: 'no-store', referrerPolicy: 'no-referrer', headers: { Authorization: 'Bearer ' + llave, Accept: 'application/vnd.github+json', 'X-GitHub-Api-Version': '2022-11-28' }, body: b ? JSON.stringify(b) : undefined }); return { e: q.status, t: await q.text() }; },
    async llave({ v }) { llave = v || null; try { v ? sessionStorage.setItem('skycloude-llave', v) : sessionStorage.removeItem('skycloude-llave'); } catch { } return { ok: true }; },
    async hay() { return { hay: !!llave }; }, async crear() { open(CREAR, '_blank', 'noopener'); return { ok: true }; }, async baja() { return { ok: false }; }
  };
  const red = (op, x) => ops[op] ? ops[op](x).catch(() => ({ e: 0 })) : Promise.resolve({ e: 0 });
  red.RAIZ = RAIZ; red.contar = v => { const u = memo(); if (v === undefined) return !u.no; u.no = v ? 0 : 1; memo(u); return v; };
  return red;
})();
