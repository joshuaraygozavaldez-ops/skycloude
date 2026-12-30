"""Prueba de Skycloude en una tele virtual con Android TV: la pantalla, juntar un teléfono, sus órdenes, el cursor y el teléfono virtual."""
import json, os, socket, urllib.request
s = open(os.path.join(os.path.dirname(os.path.abspath(__file__)), 'emulador.py'), encoding='utf-8').read()
exec(s[:s.index('def main():')])
import websocket, hashlib, hmac
from cryptography.hazmat.primitives.asymmetric import ec
from cryptography.hazmat.primitives import serialization as se
from cryptography.hazmat.primitives.ciphers.aead import AESGCM
PR, P = sys.argv[4], 'mx.skycloude.prueba'; S = P + '/mx.vuelo.tres.Servicio'; b64 = lambda b: base64.b64encode(b).decode()
adb('root'); time.sleep(4); adb('wait-for-device'); x = adb('install', '-g', PR, t=300); di('Success' in x, 'se instala en la tele', x.strip()[-200:])
D = f'/data/data/{P}'; u = re.search(r'(?:userId|appId)=(\d+)', sh(f'dumpsys package {P}')).group(1)
open('cfg.xml', 'w').write('<?xml version="1.0" encoding="utf-8" standalone="yes" ?>\n<map><string name="idioma">es</string><boolean name="contar" value="false" /><boolean name="visto" value="true" /></map>\n')
sh(f'mkdir -p {D}/shared_prefs'); adb('push', 'cfg.xml', D + '/shared_prefs/cfg.xml'); sh(f'chown -R {u}:{u} {D}/shared_prefs; restorecon -R {D}; logcat -c')
z = sh('cmd package query-activities -a android.intent.action.MAIN -c android.intent.category.LEANBACK_LAUNCHER'); di('mx.vuelo.tres.Tele' in z, 'sale en el inicio de la tele')
sh(f'am start -W -n {P}/mx.vuelo.tres.Principal'); time.sleep(12); z = sh('dumpsys activity activities | grep -i resumed'); di('.Tele' in z, 'el icono de siempre abre la pantalla de la tele', z.strip()[:200]); foto('tele1.png')
W = {}
def entra(que):
    for _ in range(10):
        m = re.search(r'@(webview_devtools_remote_\d+)', sh('cat /proc/net/unix'))
        if m:
            adb('forward', 'tcp:9333', 'localabstract:' + m[1])
            try:
                l = json.load(urllib.request.urlopen('http://127.0.0.1:9333/json', timeout=20)); q = [q for q in l if que in q.get('url', '')]
                if q: return websocket.create_connection(q[0]['webSocketDebuggerUrl'], timeout=120, suppress_origin=True)
                print([x.get('url') for x in l])
            except Exception as e: print('sin entrar', e)
        time.sleep(3)
N = [0]
def js(c, w='tele'):
    if w not in W: W[w] = entra(w + '.html')
    if W[w] is None: return None
    N[0] += 1; W[w].send(json.dumps({'id': N[0], 'method': 'Runtime.evaluate', 'params': {'expression': c, 'awaitPromise': True, 'returnByValue': True}}))
    while True:
        r = json.loads(W[w].recv())
        if r.get('id') == N[0]: return 'EXC ' + json.dumps(r['result']['exceptionDetails'])[:500] if 'exceptionDetails' in r['result'] else r['result']['result'].get('value')
print('raiz', sh('id').strip()[:60]); js("T.idioma('es')"); time.sleep(1); print('estado', js('T.estado()')); print(js('navigator.userAgent')); di(js("document.activeElement.id") == 'orbe', 'empieza en el micrófono', js("document.activeElement.id"))
for k in (20, 22): sh(f'input keyevent {k}'); time.sleep(.6)
print('foco', js("document.activeElement.textContent")); foto('tele2.png')
# ---------- un teléfono (en Python, con su propia criptografía) se junta y manda
adb('forward', 'tcp:18799', 'tcp:8799'); YO = '0123456789abcdef'
def una(q, sk=None):
    k = sk or socket.create_connection(('127.0.0.1', 18799), 15); k.settimeout(25); k.sendall((json.dumps(q) + '\n').encode()); b = b''
    while not b.endswith(b'\n'):
        x = k.recv(65536)
        if not x: break
        b += x
    if not sk: k.close()
    return json.loads(b or b'{}')
print('hola', una({'op': 'hola'})); mio = ec.generate_private_key(ec.SECP256R1()); pub = b64(mio.public_key().public_bytes(se.Encoding.DER, se.PublicFormat.SubjectPublicKeyInfo))
r = una({'op': 'une', 'id': YO, 'pub': pub}); time.sleep(2.5); c = json.loads(js('T.estado()'))['codigo']; di(len(c) == 6, 'enseña el código en grande', c and 'sí'); foto('codigo.png')
def llave(c):
    sec = mio.exchange(ec.ECDH(), se.load_der_public_key(base64.b64decode(r['pub']))); v = k = hmac.new(sec, f"skycloude-tele-1|{c}|{b64(hashlib.sha256((pub + '|' + r['pub']).encode()).digest())}".encode(), 'sha256').digest(); a = int.from_bytes(k, 'big')
    for _ in range(20000): v = hmac.new(sec, v, 'sha256').digest(); a ^= int.from_bytes(v, 'big')
    return a.to_bytes(32, 'big')
pr = lambda k, t: b64(hmac.new(k, t.encode(), 'sha256').digest())
x = una({'op': 'codigo', 'id': YO, 'como': 'prueba', 'pr': pr(llave('000000'), 'telefono')}); di(not x.get('ok'), 'con otro código no entra', x)
K = llave(c); t0 = time.time(); x = una({'op': 'codigo', 'id': YO, 'como': 'Teléfono de prueba', 'pr': pr(K, 'telefono')}); print('tardó en juntarse', round(time.time() - t0, 2)); di(x.get('ok') and x.get('pr') == pr(K, 'tele'), 'se juntan', x)
A = AESGCM(K); vez = [int(time.time() * 1000)]
def arma(o): vez[0] = max(vez[0] + 1, int(time.time() * 1000)); n = os.urandom(12); return {'op': 'orden', 'id': YO, 'n': b64(n), 'c': b64(A.encrypt(n, json.dumps({**o, 'vez': vez[0]}).encode(), f'tele|{YO}'.encode()))}
def abre(r): return json.loads(A.decrypt(base64.b64decode(r['n']), base64.b64decode(r['c']), f'telefono|{YO}'.encode())) if 'c' in r else r
def orden(sk=None, **o): return abre(una(arma(o), sk))
print(orden(a='hola')); m = arma({'a': 'hola'}); una(m); di(not una(m).get('c'), 'una orden repetida no se cumple'); m = arma({'a': 'hola'}); m['id'] = 'f' * 16; di('c' not in una(m), 'un teléfono extraño no entra')
l = json.loads(orden(a='apps')['t']); print('apps', [x['n'] for x in l]); di(len(l) > 0, 'dice qué apps tiene'); x = orden(a='cara', q=l[0]['p']); di(x['t'].startswith('data:image/png'), 'manda el icono', x['t'][:40])
sh('input keyevent 4'); time.sleep(1); sh(f'am start -n {P}/mx.vuelo.tres.Tele'); time.sleep(3); a = js("document.activeElement.textContent"); orden(a='tecla', q='abajo'); time.sleep(1); b = js("document.activeElement.textContent"); di(a != b, 'el control del teléfono mueve la selección', f'{a} -> {b}')
v = lambda: re.findall(r'STREAM_MUSIC[\s\S]*?streamVolume:(\d+)', sh('dumpsys audio'))[:1]; a = v(); print(orden(a='sube')); time.sleep(1); print('volumen', a, v()); print('fijo', orden(a='vol', n=30))
x = orden(a='texto', q='modo hacker'); time.sleep(5); print(x); foto('telehack.png'); di(js('Hacker.si') is True, 'modo hacker en la tele'); orden(a='hacker')
# ---------- teléfono virtual, con el cursor
x = orden(a='movil'); time.sleep(9); z = sh('dumpsys activity activities | grep -i resumed'); di('.Movil' in z, 'abre el teléfono virtual', [x, z.strip()[:160]]); foto('movil1.png'); print(js('JSON.stringify([innerWidth,innerHeight,devicePixelRatio])', 'movil'))
js("window.__t=[];addEventListener('click',e=>__t.push(e.target.closest('button,input')?.textContent||e.target.id));addEventListener('dblclick',e=>__t.push('doble'));$('apps').firstElementChild.onclick=()=>0;1", 'movil')
q = json.loads(js("JSON.stringify((()=>{const r=document.querySelector('.app').getBoundingClientRect();return [r.left+r.width/2,r.top+30,innerWidth,innerHeight]})())", 'movil')); im = foto('movil2.png', False); W0, H0 = im.size
e = H0 * .95 / 800; x0, y0 = W0 / 2 - 384 * e / 2 + 11 * e + q[0] * (362 * e / q[2]), H0 / 2 - 400 * e + 11 * e + q[1] * (778 * e / q[3]); print('blanco', x0, y0, im.size)
k = socket.create_connection(('127.0.0.1', 18799), 15); dp = float(re.search(r'density: (\d+)', sh('wm density')).group(1)) / 160; cx, cy = W0 / 2, H0 * .55
for i in range(12): orden(k, a='mueve', x=round((x0 - cx) / 12 / dp * 2), y=round((y0 - cy) / 12 / dp * 2))
time.sleep(.6); foto('movil3.png'); t0 = time.time(); orden(k, a='clic', n=1); print('clic en', round((time.time() - t0) * 1000), 'ms'); time.sleep(1.2); r1 = js('JSON.stringify(__t)', 'movil'); orden(k, a='clic', n=2); time.sleep(1.2); r2 = js('JSON.stringify(__t)', 'movil'); di('TikTok' in (r1 or ''), 'el clic le atina al icono', r1); di((r2 or '').count('TikTok') >= 3, 'doble clic', r2)
t0 = time.time()
for i in range(40): orden(k, a='mueve', x=2 if i % 2 else -2, y=0)
print('cada movimiento', round((time.time() - t0) / 40 * 1000), 'ms'); sh('input keyevent 82'); time.sleep(2.5); foto('girado.png'); di(json.loads(js('JSON.stringify([innerWidth,innerHeight])', 'movil'))[0] > 600, 'se gira', js('JSON.stringify([innerWidth,innerHeight])', 'movil')); sh('input keyevent 82'); time.sleep(2)
js("M.ve('https://example.com/')", 'movil'); time.sleep(9); foto('pagina.png'); orden(k, a='tecla', q='atras'); time.sleep(1.5); orden(k, a='tecla', q='atras'); time.sleep(2); z = sh('dumpsys activity activities | grep -i resumed'); di('.Movil' not in z, 'regresar sale del teléfono virtual', z.strip()[:160])
# ---------- encima de otras apps, con el permiso de accesibilidad
sh(f'settings put secure enabled_accessibility_services {S}; settings put secure accessibility_enabled 1'); time.sleep(5); sh('am start -a android.settings.SETTINGS'); time.sleep(5); x = orden(a='mueve', x=30, y=10); time.sleep(.8); foto('cursor.png'); z = sh('dumpsys window windows | grep -i "mx.skycloude.prueba"'); di(x.get('ok'), 'el cursor sale encima de otra app', [x, z.count('Window')]); print(orden(a='tecla', q='abajo'), orden(a='tecla', q='abajo'), orden(a='clic', n=1)); time.sleep(1.5); foto('ajustes.png'); x = orden(a='inicio'); time.sleep(3); z = sh('dumpsys activity activities | grep -i resumed'); di('settings' not in z.lower() or 'launcher' in z.lower(), 'va al inicio', z.strip()[:160]); print(orden(a='app', q='ajustes'), orden(a='video', q='gatos'))
x = orden(a='tecla', q='apaga'); time.sleep(3); z = sh('dumpsys power | grep mWakefulness='); di('Awake' not in z, 'la apaga', [x, z.strip()]); x = orden(a='tecla', q='apaga'); time.sleep(5); z = sh('dumpsys power | grep mWakefulness=; dumpsys power | grep -A6 "Wake Locks"'); di('Awake' in z, 'la prende', [x, z.strip()])
di('FATAL' not in (z := sh('logcat -d -b crash')), 'no se cayó', z[-900:]); sys.exit(1 if mal else 0)
