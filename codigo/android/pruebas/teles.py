#!/usr/bin/env python3
"""Teles de mentira para probar el control: Google TV, Samsung, LG, Roku, Chromecast y una con DIAL.
Hablan con las definiciones de librerías públicas (androidtvremote2), no con las de Skycloude, para que un error no se tape solo.
Uso: teles.py <carpeta de androidtvremote2> <archivo donde apunta lo que le llega>"""
import asyncio, hashlib, http.server, json, os, socket, ssl, struct, sys, tempfile, threading, time
sys.path.insert(0, sys.argv[1])
import polo_pb2 as polo, remotemessage_pb2 as rem
from OpenSSL import SSL, crypto
from cryptography import x509
from cryptography.hazmat.primitives import hashes, serialization
from cryptography.hazmat.primitives.asymmetric import rsa
import datetime, websockets
M = 0 if '--casa' in sys.argv else 10000 # con --casa usa los puertos de verdad, para probar desde un teléfono virtual
DE = '0.0.0.0' if M == 0 else '127.0.0.1'
APUNTE = open(sys.argv[2], 'w', buffering=1)
def apunta(q, *a): APUNTE.write(q + ' ' + ' '.join(str(x) for x in a) + '\n')

def cert(cn):
    k = rsa.generate_private_key(65537, 2048); n = x509.Name([x509.NameAttribute(x509.NameOID.COMMON_NAME, cn)]); h = datetime.datetime(2025, 1, 1)
    c = x509.CertificateBuilder().subject_name(n).issuer_name(n).public_key(k.public_key()).serial_number(7).not_valid_before(h).not_valid_after(h + datetime.timedelta(3650)).sign(k, hashes.SHA256())
    f = tempfile.mktemp('.pem'); open(f, 'wb').write(k.private_bytes(serialization.Encoding.PEM, serialization.PrivateFormat.TraditionalOpenSSL, serialization.NoEncryption()) + c.public_bytes(serialization.Encoding.PEM)); return f, c
F, C = cert('tele'); F2, _ = cert('otra')
bz = lambda n: n.to_bytes((n.bit_length() + 7) // 8, 'big')

def tls(puerto, atiende, pide_cert, archivo=F):
    ctx = SSL.Context(SSL.TLS_SERVER_METHOD); ctx.use_privatekey_file(archivo); ctx.use_certificate_file(archivo)
    if pide_cert: ctx.set_verify(SSL.VERIFY_PEER | SSL.VERIFY_FAIL_IF_NO_PEER_CERT, lambda *a: True)
    s = socket.create_server((DE, puerto + M - 10000))
    def va():
        while True:
            c, _ = s.accept(); k = SSL.Connection(ctx, c); k.set_accept_state()
            def uno(k=k):
                try: k.do_handshake(); atiende(k)
                except (SSL.Error, OSError, EOFError) as e: apunta('corte', puerto, repr(e)[:80])
                try: k.shutdown(); k.close()
                except Exception: pass
            threading.Thread(target=uno, daemon=True).start()
    threading.Thread(target=va, daemon=True).start()

def lee(k, n):
    b = b''
    while len(b) < n:
        x = k.recv(n - len(b))
        if not x: raise EOFError
        b += x
    return b
def leev(k):
    n = i = 0
    while True:
        q = lee(k, 1)[0]; n |= (q & 127) << i; i += 7
        if q < 128: return lee(k, n)
def envia(k, m):
    b = m.SerializeToString(); n = len(b); h = b''
    while n > 127: h += bytes([n & 127 | 128]); n >>= 7
    k.sendall(h + bytes([n]) + b)

# ---------- Google TV
CONOCIDOS = set(); CODIGO = ['']
def huella(k): return k.get_peer_certificate().to_cryptography().fingerprint(hashes.SHA256()).hex()
def juntar(k):
    def dale(campo, **q):
        m = polo.OuterMessage(protocol_version=2, status=200); getattr(m, campo).SetInParent()
        for a, b in q.items(): setattr(getattr(m, campo), a, b)
        return m
    while True:
        m = polo.OuterMessage(); m.ParseFromString(leev(k)); assert m.protocol_version == 2 and m.status == 200
        if m.HasField('pairing_request'): apunta('gtv pide', m.pairing_request.service_name, m.pairing_request.client_name); envia(k, dale('pairing_request_ack', server_name='tele'))
        elif m.HasField('options'):
            assert m.options.preferred_role == 1 and m.options.input_encodings[0].type == 3 and m.options.input_encodings[0].symbol_length == 6
            r = dale('options'); e = r.options.output_encodings.add(); e.type = 3; e.symbol_length = 6; envia(k, r)
        elif m.HasField('configuration'):
            assert m.configuration.client_role == 1 and m.configuration.encoding.type == 3
            c = k.get_peer_certificate().to_cryptography(); a, b = c.public_key().public_numbers(), C.public_key().public_numbers(); no = os.urandom(2)
            h = hashlib.sha256(bz(a.n) + bz(a.e) + bz(b.n) + bz(b.e) + no).digest(); CODIGO[0] = (h[:1] + no).hex().upper(); k.h = h
            open(sys.argv[2] + '.codigo', 'w').write(CODIGO[0]); envia(k, dale('configuration_ack'))
        elif m.HasField('secret'):
            if m.secret.secret != k.h: r = polo.OuterMessage(protocol_version=2, status=402); envia(k, r); return
            CONOCIDOS.add(huella(k)); apunta('gtv juntos'); envia(k, dale('secret_ack', secret=k.h))
class Junta:  # OpenSSL.Connection no deja ponerle atributos
    def __init__(s, k): s.k = k; s.h = b''
    def __getattr__(s, n): return getattr(s.k, n)
def control(k):
    if huella(k) not in CONOCIDOS: raise OSError('no lo conozco')
    m = rem.RemoteMessage(); m.remote_configure.code1 = 622; m.remote_configure.device_info.model = 'Sala'; envia(k, m); prendida = False
    while True:
        m = rem.RemoteMessage(); m.ParseFromString(leev(k)); r = rem.RemoteMessage()
        if m.HasField('remote_configure'): assert m.remote_configure.device_info.package_name == 'atvremote'; apunta('gtv puede', m.remote_configure.code1); r.remote_set_active.SetInParent(); envia(k, r)
        elif m.HasField('remote_set_active'):
            apunta('gtv activo', m.remote_set_active.active); r.remote_start.started = prendida; envia(k, r); r = rem.RemoteMessage(); r.remote_ping_request.val1 = 77; envia(k, r)
            r = rem.RemoteMessage(); r.remote_ime_key_inject.app_info.counter = 5; r.remote_ime_key_inject.app_info.app_package = 'com.netflix.ninja'; r.remote_ime_key_inject.text_field_status.counter_field = 9; envia(k, r)
        elif m.HasField('remote_ping_response'): apunta('gtv latido', m.remote_ping_response.val1)
        elif m.HasField('remote_key_inject'): apunta('gtv tecla', rem.RemoteKeyCode.Name(m.remote_key_inject.key_code), m.remote_key_inject.direction)
        elif m.HasField('remote_app_link_launch_request'): apunta('gtv abre', m.remote_app_link_launch_request.app_link)
        elif m.HasField('remote_ime_batch_edit'): b = m.remote_ime_batch_edit; apunta('gtv escribe', b.ime_counter, b.field_counter, b.edit_info[0].insert, b.edit_info[0].text_field_status.start, b.edit_info[0].text_field_status.value)
tls(16467, lambda k: juntar(Junta(k)), True); tls(16466, control, True); tls(16468, control, True, F2)

# ---------- Chromecast
def cast(k):
    est = {'volume': {'level': .4, 'muted': False}, 'applications': []}; vio = {'playerState': 'PLAYING', 'currentTime': 100.0, 'mediaSessionId': 3}
    def di(de, a, ns, o):
        def c(n, t): t = t.encode(); return bytes([n << 3 | 2]) + var(len(t)) + t
        def var(n):
            h = b''
            while n > 127: h += bytes([n & 127 | 128]); n >>= 7
            return h + bytes([n])
        m = b'\x08\x00' + c(2, de) + c(3, a) + c(4, ns) + b'\x28\x00' + c(6, json.dumps(o)); k.sendall(struct.pack('>I', len(m)) + m)
    di('receiver-0', 'sender-0', 'urn:x-cast:com.google.cast.tp.heartbeat', {'type': 'PING'})
    while True:
        b = lee(k, struct.unpack('>I', lee(k, 4))[0]); i = 0; f = {}
        while i < len(b):
            t = b[i]; i += 1; n = j = 0
            while True:
                q = b[i]; i += 1; n |= (q & 127) << j; j += 7
                if q < 128: break
            if t & 7 == 2: f[t >> 3] = b[i:i + n].decode(); i += n
        o = json.loads(f[6]); t = o['type']; q = o.get('requestId', 0); apunta('cast', f[3], t, json.dumps({a: b for a, b in o.items() if a not in ('type', 'requestId')}, sort_keys=True))
        if f[4].endswith('receiver'):
            if t == 'LAUNCH': est['applications'] = [{'appId': o['appId'], 'transportId': 'app-1', 'sessionId': 's1'}]
            if t == 'STOP': est['applications'] = []
            if t == 'SET_VOLUME': est['volume'].update(o['volume'])
            di('receiver-0', 'sender-0', f[4], {'type': 'RECEIVER_STATUS', 'requestId': q, 'status': est})
        elif f[4].endswith('youtube.mdx'): di('app-1', 'sender-0', f[4], {'type': 'mdxSessionStatus', 'data': {'screenId': 'pantalla-de-prueba'}})
        elif f[4].endswith('cast.media'):
            if t == 'PAUSE': vio['playerState'] = 'PAUSED'
            if t == 'PLAY': vio['playerState'] = 'PLAYING'
            if t == 'SEEK': vio['currentTime'] = o['currentTime']
            di('app-1', 'sender-0', f[4], {'type': 'MEDIA_STATUS', 'requestId': q, 'status': [vio]})
tls(18009, cast, False)

# ---------- Roku, Samsung (su parte http) y DIAL
class H(http.server.BaseHTTPRequestHandler):
    protocol_version = 'HTTP/1.1'
    def log_message(s, *a): pass
    def di(s, t='', e=200, **h):
        b = t.encode(); s.send_response(e); [s.send_header(a.replace('_', '-'), v) for a, v in h.items()]; s.send_header('Content-Length', str(len(b))); s.end_headers(); s.wfile.write(b)
    def cuerpo(s): return s.rfile.read(int(s.headers.get('Content-Length') or 0)).decode()
    def do_GET(s):
        p = s.server.server_port - M + 10000
        if s.path == '/query/device-info' and p == 18060: return s.di('<device-info><user-device-name>Roku de la sala</user-device-name><is-tv>true</is-tv></device-info>')
        if s.path == '/query/apps': return s.di('<apps><app id="12" type="appl">Netflix</app><app id="837" subtype="ndka">YouTube</app><app id="291097">Disney Plus</app></apps>')
        if s.path == '/api/v2/': return s.di(json.dumps({'device': {'name': 'Samsung', 'wifiMac': 'aa:bb:cc:dd:ee:ff', 'TokenAuthSupport': 'true', 'PowerState': 'on'}}))
        if s.path == '/dd.xml': return s.di(f'<root><device><friendlyName>Tele Vieja</friendlyName><manufacturer>Marca X</manufacturer><serviceList><service><serviceType>urn:schemas-upnp-org:service:RenderingControl:1</serviceType><controlURL>/son</controlURL></service></serviceList></device></root>', Application_URL=f'http://127.0.0.1:{p}/apps/')
        if s.path == '/apps/YouTube': return s.di('<service><link rel="run" href="run"/></service>')
        s.di('', 404)
    def do_POST(s):
        c = s.cuerpo(); apunta('http', s.server.server_port - M + 10000, s.path, c if len(c) < 200 else c[c.index('<u:') + 3:].split(' ')[0] + ' ' + ''.join(c.split('<Channel>')[1].split('</u:')[0]))
        if s.path == '/son': return s.di('<CurrentVolume>31</CurrentVolume>' if 'GetVolume' in c else '')
        if '/applications/' in s.path: return s.di('', 200 if s.path.endswith('3201907018807') else 404)
        s.di('')
    def do_DELETE(s): apunta('http', 'borra', s.path); s.di('')
for p in (18060, 18001, 18100): threading.Thread(target=http.server.ThreadingHTTPServer((DE, p + M - 10000), H).serve_forever, daemon=True).start()
def ssdp():
    u = socket.socket(socket.AF_INET, socket.SOCK_DGRAM); u.bind(('127.0.0.1', 11900))
    while True:
        d, a = u.recvfrom(4096)
        if b'dial-multiscreen' in d: u.sendto(b'HTTP/1.1 200 OK\r\nLOCATION: http://127.0.0.1:18100/dd.xml\r\nST: x\r\n\r\n', a); u.sendto(b'HTTP/1.1 200 OK\r\nLOCATION: http://8.8.8.8/dd.xml\r\n\r\n', a)
if M: threading.Thread(target=ssdp, daemon=True).start()

# ---------- Samsung y LG
async def samsung(w):
    v = w.request.path; apunta('samsung entra', v)
    if 'token=mala' in v: await w.send(json.dumps({'event': 'ms.channel.unauthorized'})); return
    await asyncio.sleep(.3); await w.send(json.dumps({'event': 'ms.channel.connect', 'data': {'token': '12345678', 'clients': []}}))
    async for m in w:
        o = json.loads(m); p = o['params']; apunta('samsung', o['method'], json.dumps(p, sort_keys=True))
        if p.get('event') == 'ed.installedApp.get': await w.send(json.dumps({'event': 'ed.installedApp.get', 'data': {'data': [{'appId': '3201907018807', 'name': 'Mi App Rara'}]}}))
async def lg(w):
    if 'pointer' in w.request.path:
        async for m in w: apunta('lg boton', m.strip().replace('\n', ' '))
        return
    async for m in w:
        o = json.loads(m); apunta('lg', o['type'], o.get('uri', ''), json.dumps(o['payload'], sort_keys=True) if o['type'] == 'request' and 'payload' in o else o.get('payload', {}).get('client-key', ''))
        if o['type'] == 'register':
            if not o['payload'].get('client-key'): await w.send(json.dumps({'type': 'response', 'id': o['id'], 'payload': {'pairingType': 'PROMPT', 'returnValue': True}})); await asyncio.sleep(.3)
            await w.send(json.dumps({'type': 'registered', 'id': o['id'], 'payload': {'client-key': 'llave-lg'}})); continue
        p = {'returnValue': True}; u = o['uri']
        if u.endswith('getPointerInputSocket'): p['socketPath'] = f'wss://10.9.9.9:{3001 + M}/resources/abc/netinput.pointer.sock'
        if u.endswith('listLaunchPoints'): p['launchPoints'] = [{'id': 'netflix', 'title': 'Netflix'}, {'id': 'com.disney.disneyplus-prod', 'title': 'Disney+'}]
        if u.endswith('getinfo'): p['wifiInfo'] = {'macAddress': '11:22:33:44:55:66'}
        await w.send(json.dumps({'type': 'response', 'id': o['id'], 'payload': p}))
async def main():
    c = ssl.SSLContext(ssl.PROTOCOL_TLS_SERVER); c.load_cert_chain(F)
    async with websockets.serve(samsung, DE, 8002 + M, ssl=c), websockets.serve(lg, DE, 3001 + M, ssl=c): print('listas', flush=True); await asyncio.sleep(3600)
asyncio.run(main())
