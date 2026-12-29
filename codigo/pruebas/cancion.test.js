// Pruebas de la historia de las canciones, con respuestas de mentira que tienen la forma de las de verdad.
const test = require('node:test'), assert = require('node:assert'), path = require('node:path');
globalThis.tr = s => s; globalThis.Idioma = { zona: 'es-MX' };
const { Cancion } = require(path.join(__dirname, '../pc/panel/cancion.js'));

test('separa artista y canción', () => {
  for (const [t, a, c] of [
    ['Queen - Bohemian Rhapsody (Official Video Remastered)', 'Queen', 'Bohemian Rhapsody'], ['The Weeknd - Blinding Lights (Official Video)', 'The Weeknd', 'Blinding Lights'], ['Michael Jackson – Billie Jean [4K]', 'Michael Jackson', 'Billie Jean'],
    ['Artista ft. Otro - Una Canción (feat. Alguien)', 'Artista', 'Una Canción'], ['Bailando con Lola', '', 'Bailando con Lola'], ['Thriller', '', 'Thriller'], ['Grupo - Tema | Letra', 'Grupo', 'Tema'],
  ]) assert.deepStrictEqual(Cancion.parte(t), { artista: a, titulo: c }, t);
});

test('entiende cuándo piden una historia', () => {
  for (const t of ['¿Qué canción es?', 'qué está sonando', 'Cuéntame la historia de esta canción', 'the story behind this song', 'What song is this?', 'Oye Skycloude, qué canción es esta']) assert.deepStrictEqual(Cancion.deOrden(t), { ahora: true }, t);
  assert.deepStrictEqual(Cancion.deOrden('Cuéntame la historia de la canción Cielito Lindo'), { q: 'Cielito Lindo' }); assert.deepStrictEqual(Cancion.deOrden('historia de la canción de Thriller'), { q: 'Thriller' }); assert.deepStrictEqual(Cancion.deOrden('tell me the story of the song Yesterday'), { q: 'Yesterday' });
  for (const t of ['historia de la revolución mexicana', 'busca gatos', 'pon una canción', 'qué hora es', '']) assert.strictEqual(Cancion.deOrden(t), null, t);
});

const disco = (title, date, o = {}) => ({ id: 'd-' + title + date, title, date, country: 'US', status: 'Official', 'release-group': { 'primary-type': 'Album' }, ...o });
const GRABA = [
  { id: 'c1', score: 100, title: 'Mi Canción', 'artist-credit': [{ name: 'Una Imitadora' }], 'first-release-date': '1970-01-01', releases: [disco('Versiones', '1970-01-01')] },
  { id: 'r1', score: 98, title: 'Mi Canción', 'artist-credit': [{ name: 'La Banda', joinphrase: ' & ' }, { name: 'Ana' }], 'first-release-date': '1982', releases: [disco('Recopilado', '1980-02-02', { 'release-group': { 'primary-type': 'Album', 'secondary-types': ['Compilation'] } }), disco('Año', '1982'), disco('El Disco', '1982-11-30'), disco('El Sencillo', '1982-11-30', { country: 'MX', 'release-group': { 'primary-type': 'Single' } }), disco('Pirata', '1981-01-01', { status: 'Bootleg' })] },
  { id: 'r2', score: 40, title: 'Mi Canción', 'artist-credit': [{ name: 'La Banda' }], releases: [disco('Otro', '1960')] },
];

test('elige la primera publicación oficial', () => {
  const m = Cancion.mejor(GRABA, { titulo: 'mi cancion', artista: '' });
  assert.deepStrictEqual([m.artista, m.disco, m.fecha, m.pais, m.tipo], ['La Banda & Ana', 'El Sencillo', '1982-11-30', 'MX', 'Single']);
  assert.strictEqual(Cancion.mejor(GRABA, { titulo: 'Mi Canción', artista: 'Una Imitadora' }).disco, 'Versiones'); assert.strictEqual(Cancion.mejor(GRABA, { titulo: 'Otra', artista: '' }), null); assert.strictEqual(Cancion.mejor(undefined, { titulo: 'x', artista: '' }), null);
});

test('no confunde la página de Wikipedia', () => {
  const p = (index, title, extract, o = {}) => ({ index, title, extract, fullurl: 'https://es.wikipedia.org/wiki/' + title, ...o }), l = [
    p(1, 'Mi Canción', 'Mi Canción puede referirse a: una canción…', { pageprops: { disambiguation: '' } }), p(2, 'Mi Canción (película)', 'Mi Canción es una película de 1990 sobre La Banda.'), p(3, 'Anexo:Discografía de La Banda', 'Lista de cada canción de La Banda.'), p(4, 'Mi Canción (canción)', 'Mi Canción es una canción de La Banda publicada en 1982.')];
  assert.strictEqual(Cancion.elige(l, { titulo: 'Mi canción', artista: 'La Banda' }).title, 'Mi Canción (canción)'); assert.strictEqual(Cancion.elige(l, { titulo: 'Mi canción', artista: 'Otra Persona' }), undefined); assert.strictEqual(Cancion.elige(undefined, { titulo: 'x', artista: '' }), undefined);
});

test('junta todo y respeta a los servidores', async () => {
  const fue = []; let red = true;
  globalThis.fetch = async u => { fue.push([Date.now(), u]); if (!red) throw new TypeError('sin red'); const j = u.includes('/recording?') ? { recordings: GRABA } : u.includes('/release/') ? { 'label-info': [{ label: { name: 'Discos Uno' } }, { label: { name: 'Discos Uno' } }, { label: null }] } : u.includes('//es.wiki') ? { query: { pages: [] } } : { query: { pages: [{ index: 1, title: 'Mi Canción', extract: 'Mi Canción is a song by La Banda. ' + 'It was a hit. '.repeat(90), fullurl: 'https://en.wikipedia.org/wiki/x' }] } }; return { ok: true, json: async () => j }; };
  const h = await Cancion.historia({ titulo: 'Mi canción (Official Video)', artista: '' }); assert.deepStrictEqual([h.titulo, h.artista, h.disquera, h.lengua, h.pais], ['Mi Canción', 'La Banda & Ana', 'Discos Uno', 'en', 'MX']); assert.ok(h.texto.length <= 900 && h.texto.endsWith('.'), h.texto.length);
  const mb = fue.filter(f => f[1].includes('musicbrainz')); assert.ok(mb[1][0] - mb[0][0] >= 1000, 'una pregunta por segundo'); assert.ok(fue.every(f => /^https:\/\/(?:es|en)\.wikipedia\.org\/|^https:\/\/musicbrainz\.org\//.test(f[1])));
  const n = fue.length; await Cancion.historia({ titulo: 'MI CANCIÓN', artista: '' }); assert.strictEqual(fue.length, n, 'la segunda vez no pregunta'); assert.strictEqual(await Cancion.historia({ titulo: '  ', artista: '' }), null);
  { const v = globalThis.fetch; globalThis.fetch = async u => u.includes('wikipedia') ? { ok: true, json: async () => ({ query: { pages: [{ index: 1, title: 'Bésame mucho', extract: 'Bésame mucho es una canción de Consuelo Velázquez, de 1940.', fullurl: 'https://es.wikipedia.org/wiki/B' }] } }) } : { ok: true, json: async () => ({ recordings: [] }) }; const a = await Cancion.historia({ titulo: 'Bésame Mucho', artista: 'Otro Cantante' }), b = await Cancion.historia({ titulo: 'Bésame mucho', artista: '' }); assert.deepStrictEqual([a.duda, b.duda, b.lengua], [true, false, 'es']); globalThis.fetch = v; }
  red = false; await assert.rejects(Cancion.historia({ titulo: 'Algo nuevo', artista: '' })); red = true; assert.strictEqual(await Cancion.historia({ titulo: 'Nadie La Conoce', artista: 'Nadie' }), null);
});

test('fechas y países', () => {
  assert.strictEqual(Cancion.fecha('1982-11-30', 'es-MX'), '30 de noviembre de 1982'); assert.strictEqual(Cancion.fecha('1982', 'es-MX'), '1982'); assert.strictEqual(Cancion.fecha('', 'es-MX'), ''); assert.strictEqual(Cancion.pais('MX', 'es-MX'), 'México'); assert.strictEqual(Cancion.pais('XW', 'es-MX'), 'Todo el mundo'); assert.strictEqual(Cancion.pais('??', 'es-MX'), '');
});

test('saca los nombres propios de Wikipedia', () => {
  const n = Cancion.nombres('«Bohemian Rhapsody» es una canción y sencillo de la banda británica Queen. Fue escrita por Freddie Mercury para el álbum A Night at the Opera de 1975.', 'Bohemian Rhapsody');
  assert.ok(n.includes('Queen') && n.includes('Freddie Mercury') && !n.includes('Bohemian Rhapsody') && !n.includes('Fue'), n.join()); assert.deepStrictEqual(Cancion.nombres('', 'x'), []);
  assert.ok(Cancion.nombres('«Bésame mucho» es una canción escrita por Consuelo Velázquez.', 'Bésame mucho').includes('Consuelo Velázquez'));
});

test('no dice una fecha que no cuadra con la historia', () => {
  const m = { titulo: 'Thriller', artista: 'Michael Jackson', principal: 'Michael Jackson', fecha: '1994' }, p = 'thriller es una cancion de michael jackson de 1982';
  assert.deepStrictEqual(Cancion.conAnio(m, 1982, p), { titulo: 'Thriller', artista: 'Michael Jackson', principal: 'Michael Jackson' }); assert.strictEqual(Cancion.conAnio({ ...m, fecha: '1982-11-30' }, 1982, p).fecha, '1982-11-30');
  assert.strictEqual(Cancion.conAnio({ ...m, principal: 'Otro' }, 1982, p), null); assert.strictEqual(Cancion.conAnio(m, NaN, p), m);
  const l = ['2001', '', '1982-11-30', '1983'].map((f, i) => ({ id: 'r' + i, score: 100, title: 'Mi Canción', 'artist-credit': [{ name: 'La Banda' }], 'first-release-date': f })); assert.strictEqual(Cancion.mejor(l, { titulo: 'Mi canción', artista: '' }).fecha, '1982-11-30');
});

test('si no sale el disco entre las grabaciones, lo busca entre los discos', () => {
  const q = (id, title, f, t, s = [], a = 'Michael Jackson') => ({ id, score: 100, title, 'first-release-date': f, 'primary-type': t, 'secondary-types': s, 'artist-credit': [{ name: a }] }), m = { titulo: 'Thriller', principal: 'Michael Jackson' };
  const g = Cancion.grupo([q('a', 'Thriller', '2001', 'Album', ['Compilation']), q('b', 'Thriller', '1983-11-02', 'Single'), q('c', 'Thriller', '1982-11-29', 'Album'), q('d', 'Thriller', '1970', 'Album', [], 'Otro'), q('e', 'Thriller Night', '1960', 'Album')], m);
  assert.deepStrictEqual([g.fecha, g.tipo, g.grupo], ['1982-11-29', 'Album', 'c']); assert.strictEqual(Cancion.grupo([], m), null);
  assert.strictEqual(Cancion.portada({ grupo: '96e5dc55-fa8b-483e-a673-e04e1f4cfd2b' }), 'https://coverartarchive.org/release-group/96e5dc55-fa8b-483e-a673-e04e1f4cfd2b/front-500'); assert.strictEqual(Cancion.portada({ id: 'x' }), null);
});
