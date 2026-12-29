// Pruebas de la página: que cada descarga exista y que su huella sea la que se anuncia
const test = require('node:test'), assert = require('node:assert'), fs = require('node:fs'), path = require('node:path'), { createHash } = require('node:crypto');
const raiz = path.join(__dirname, '../..'), lee = f => fs.readFileSync(path.join(raiz, f), 'utf8');

test('las descargas de la página existen y sus huellas son las buenas', () => {
  const h = lee('index.html'), bajan = [...h.matchAll(/href="descargas\/([^"]+)"/g)].map(m => m[1]), pre = /class="huellas">.*?<pre>(.*?)<\/pre>/s.exec(h)[1].trim();
  assert.strictEqual(bajan.length, 3); assert.strictEqual(pre, lee('descargas/SHA256.txt').trim());
  for (const f of bajan) assert.ok(pre.includes(createHash('sha256').update(fs.readFileSync(path.join(raiz, 'descargas', f))).digest('hex') + '  ' + f), f);
  for (const m of lee('README.md').matchAll(/\]\(descargas\/([^)]+)\)/g)) assert.ok(bajan.includes(m[1]), m[1]);
});

test('las versiones que se pueden elegir están completas', () => {
  for (const v of JSON.parse(lee('servidor/versiones.json'))) for (const [f, s, n] of Object.values(v.archivos)) { const b = fs.readFileSync(path.join(raiz, 'descargas', f)); assert.strictEqual(b.length, n, f); assert.strictEqual(createHash('sha256').update(b).digest('hex'), s, f); }
});
