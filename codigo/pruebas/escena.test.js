// Pruebas de la música en grande: los tiempos de la letra y las líneas de la historia
const test = require('node:test'), assert = require('node:assert'); globalThis.QUIETO = false;
const { Escena } = require('../pc/panel/escena.js');

test('una letra con tiempos', () => {
  const l = Escena.deLRC('[ti:Prueba]\n[00:12.50] uno\n[00:05]dos\n[01:02.345][02:00.1] coro\nsin tiempo');
  assert.deepStrictEqual(l, [{ t: 5000, x: 'dos' }, { t: 12500, x: 'uno' }, { t: 62345, x: 'coro' }, { t: 120100, x: 'coro' }]);
  assert.strictEqual(Escena.deLRC('hola\nadiós'), null); assert.deepStrictEqual(Escena.deLRC(Escena.aLRC([{ t: 61230, x: 'a' }, { t: 125990, x: 'b' }])), [{ t: 61230, x: 'a' }, { t: 125990, x: 'b' }]);
});

test('una letra sin tiempos se reparte en la canción', () => {
  const { l, tiempo } = Escena.deLetra('[Coro]\nuna línea corta\n\nesta línea es bastante más larga que la otra\nfin', 100000);
  assert.strictEqual(tiempo, false); assert.deepStrictEqual(l.map(q => q.x), ['una línea corta', 'esta línea es bastante más larga que la otra', 'fin']);
  assert.ok(l[0].t > 0 && l[1].t > l[0].t && l[2].t < 100000 && l[2].t - l[1].t > l[1].t - l[0].t);
});

test('la historia, en líneas que caben de un vistazo', () => {
  const f = Escena.frases('Primera frase. Segunda frase, que es muy larga y sigue y sigue contando cosas de la canción, de quien la escribió y de dónde salió en 1882. ¿Tercera?');
  assert.strictEqual(f[0], 'Primera frase.'); assert.ok(f.every(x => x.length <= 92)); assert.strictEqual(f.join(' '), 'Primera frase. Segunda frase, que es muy larga y sigue y sigue contando cosas de la canción, de quien la escribió y de dónde salió en 1882. ¿Tercera?');
  assert.deepStrictEqual(Escena.frases(''), []); assert.ok(Escena.frases('a'.repeat(300)).length);
});

test('la portada de repuesto siempre tiene colores', () => {
  for (const t of ['Hasta la Raíz', 'Bohemian Rhapsody', 'Cielito Lindo', '夜に駆ける', '🎵', '', 'x'.repeat(300)]) { const n = Escena.numero(t); for (let i = 0; i < 6; i++) assert.ok(Number.isInteger(n) && (n >> i * 5) >= 0, t); }
});
