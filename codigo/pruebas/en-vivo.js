// Pregunta por canciones de verdad a Wikipedia y MusicBrainz. No es parte de las pruebas normales porque necesita internet.
// Uso: node codigo/pruebas/en-vivo.js
globalThis.tr = s => s; globalThis.Idioma = { zona: 'es-MX' }; const { Cancion } = require('../pc/panel/cancion.js');
const red = globalThis.fetch, cuentas = {}; globalThis.fetch = async (u, o) => { const r = await red(u, { signal: o.signal, headers: { ...o.headers, 'User-Agent': 'Skycloude/3.5 ( https://joshuaraygozavaldez-ops.github.io/skycloude/ )' } }); const k = new URL(u).hostname + ' ' + r.status; cuentas[k] = (cuentas[k] || 0) + 1; return r; };
(async () => {
  let mal = 0;
  for (const [t, a, quiere, tradicional] of [['Bohemian Rhapsody', '', /Queen/], ['Blinding Lights (Official Video)', 'The Weeknd', /Weeknd/], ['Hasta la Raíz', 'Natalia Lafourcade', /Lafourcade/], ['Thriller', '', /Michael Jackson/], ['Bésame mucho', '', /^/, true], ['Cielito Lindo', '', /^/, true], ['Titi Me Preguntó', 'Bad Bunny', /Bad Bunny/], ['asdkjhqwe zxcmnb', '', null]]) {
    let h = null, e = '', bien = false, lleno = false;
    for (let i = 0; i < 4 && !bien; i++) { if (i) await new Promise(r => setTimeout(r, 8000)); e = ''; const antes = cuentas['musicbrainz.org 503'] || 0; try { h = await Cancion.historia({ titulo: t, artista: a }); } catch (x) { e = String(x); } bien = quiere ? !!h && quiere.test(h.artista) && (!!h.fecha || !!tradicional) : !h && !e; lleno = (cuentas['musicbrainz.org 503'] || 0) - antes >= 3; } mal += !bien && !lleno; // 503: MusicBrainz no atendió a la compu de GitHub, que comparte con miles; no es falla de la app
    console.log(`::${bien ? 'notice' : lleno ? 'warning' : 'error'} title=${t}::${h ? [h.titulo, h.artista, h.fecha, h.disco, h.pais, h.disquera, h.lengua, h.duda ? 'duda' : '', h.id || '', h.enlace, (h.texto || '').slice(0, 60)].join(' | ') : 'nada ' + e}`);
  }
  console.log(`::notice title=Respuestas::${JSON.stringify(cuentas)}`); process.exit(mal ? 1 : 0);
})();
