// Pregunta por canciones de verdad a Wikipedia y MusicBrainz. No es parte de las pruebas normales porque necesita internet.
// Uso: node codigo/pruebas/en-vivo.js
globalThis.tr = s => s; globalThis.Idioma = { zona: 'es-MX' }; const { Cancion } = require('../pc/panel/cancion.js');
const red = globalThis.fetch; globalThis.fetch = (u, o) => red(u, { signal: o.signal, headers: { ...o.headers, 'User-Agent': 'Skycloude/3.5 ( https://joshuaraygozavaldez-ops.github.io/skycloude/ )' } });
(async () => {
  let mal = 0;
  for (const [t, a, quiere] of [['Bohemian Rhapsody', '', /Queen/], ['Blinding Lights (Official Video)', 'The Weeknd', /Weeknd/], ['Hasta la Raíz', 'Natalia Lafourcade', /Lafourcade/], ['Bésame mucho', '', /./], ['Cielito Lindo', '', /./], ['Titi Me Preguntó', 'Bad Bunny', /Bad Bunny/], ['asdkjhqwe zxcmnb', '', null]]) {
    let h = null, e = ''; try { h = await Cancion.historia({ titulo: t, artista: a }); } catch (x) { e = String(x); }
    const bien = quiere ? !!h && quiere.test(h.artista) && !!h.fecha : !h && !e; mal += !bien;
    console.log(`::${bien ? 'notice' : 'error'} title=${t}::${h ? [h.titulo, h.artista, h.fecha, h.disco, h.pais, h.disquera, h.lengua, h.duda ? 'duda' : '', h.id || '', h.enlace, (h.texto || '').slice(0, 60)].join(' | ') : 'nada ' + e}`);
  }
  process.exit(mal ? 1 : 0);
})();
