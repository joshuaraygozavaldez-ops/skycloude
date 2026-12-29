// Pruebas de la app del iPhone y de las órdenes en inglés. Se corren con: node --test codigo/pruebas
const test = require('node:test'), assert = require('node:assert'), fs = require('node:fs'), path = require('node:path');
const { entiende, resuelve } = require('../../iphone/ordenes.js');
const plano = s => s.normalize('NFD').replace(/\p{M}/gu, '').toLowerCase().replace(/\s+/g, ' ').replace(/^[¿¡ ]+|[?!. ]+$/g, '').trim();

test('las cuentas dan lo mismo que en la compu', () => {
  for (const [t, r] of JSON.parse(fs.readFileSync(path.join(__dirname, 'cuentas.json'), 'utf8'))) assert.strictEqual(resuelve(plano(t))?.t ?? '', r && `Da ${r}.`, t);
  assert.ok(resuelve('5 entre 0').mal); assert.strictEqual(resuelve('('.repeat(150) + '1+1'), null);
});

test('las órdenes del iPhone', () => {
  const u = (t, o) => decodeURIComponent(entiende(t, o)?.u || '');
  assert.match(u('Busca feliz año nuevo'), /google.*q=feliz año nuevo$/); assert.match(u('Pon Bad Bunny en Spotify'), /spotify.*Bad Bunny$/); assert.strictEqual(u('Llama al 555 123 4567'), 'tel:5551234567');
  assert.match(u('Manda un WhatsApp que diga ya voy'), /wa\.me.*ya voy$/); assert.match(u('Explícame un agujero negro'), /claude\.ai/); assert.match(u('Llévame a la playa'), /daddr=la playa$/);
  for (const t of ['temporizador de 10 minutos', 'Pon un temporizador de 5 minutos para la pizza', 'avísame en 20 minutos', 'recuérdame sacar la ropa en 20 minutos']) assert.strictEqual(entiende(t).falta, 'temporizador', t);
  assert.strictEqual(entiende('¿Cuánto es 15% de 340?').t, 'Da 51.'); assert.match(entiende('Qué día es hoy').t, /^Hoy es /); assert.match(entiende('lanza una moneda').t, /^Cayó/);
});

test('el inglés se entiende', () => {
  globalThis.document = { documentElement: {} }; if (!globalThis.navigator) globalThis.navigator = { language: 'en' };
  const I = new Function(fs.readFileSync(path.join(__dirname, '../pc/panel/idioma.js'), 'utf8') + ';return Idioma;')(); I.pon('en');
  for (const [a, b] of Object.entries({
    'open YouTube and search for cats': 'abre youtube y busca cats', "what's 15% of 340": 'cuanto es 15% de 340', 'what is love': '', 'set a timer for an hour and a half': 'temporizador de 1 hora y media', 'Set a 10 minute timer for the pizza': 'temporizador de 10 minuto para the pizza',
    'remind me to get the laundry in 20 minutes': 'avisame en 20 minuto que get the laundry', 'cancel the timer': 'cancela el temporizador', 'open the calculator and turn it up': 'abre calculator y luego sube el volumen', 'open YouTube and search for cats and turn up the volume': 'abre youtube y busca cats y luego sube el volumen', 'open WhatsApp and send a message to mom': '', 'search for bread and cheese': 'busca bread and cheese',
  })) assert.strictEqual(I.cadena(a), b, a);
  assert.strictEqual(I.tr('Temporizador de 1 hora y 30 minutos. Te aviso a las 3:42.'), "Timer set for 1 h 30 min. I'll let you know at 3:42.".replace('1 h 30 min', '1 hour 30 minutes')); assert.strictEqual(I.tr('Hice 3 de 4 en «X».'), 'Did 3 of 4 in “X”.');
});

test('las copias compartidas son iguales', () => {
  const raiz = path.join(__dirname, '../..'), lee = f => fs.readFileSync(path.join(raiz, f), 'utf8');
  for (const f of ['idioma.js', 'comun.js', 'fondo.js', 'cielo.js', 'admin.js', 'vivo.css', 'flecha.js', 'cancion.js', 'escena.js', 'ritmo.js', 'vivo.js', 'rutinas.js', 'musica.js', 'estilo.css', 'mas.css']) assert.ok((/^(?:estilo|mas)\.css$/.test(f) || lee('web/' + f) === lee('codigo/pc/panel/' + f)) && lee('web/' + f) === lee('codigo/android/interfaz/' + f), f);
  for (const f of ['app.js', 'mas.js', 'telefono.css']) assert.ok(lee('demo/' + f) === lee('codigo/android/interfaz/' + f), 'demo/' + f);
});
