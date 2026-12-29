"""Prueba de «Crear», el botón que flota y el logro, en el teléfono virtual: hace un video de verdad y lo revisa cuadro por cuadro.
Usa la app de pruebas (otro nombre de paquete), que es la única que se deja manejar desde afuera."""
import json, os, urllib.request
s = open(os.path.join(os.path.dirname(os.path.abspath(__file__)), 'emulador.py'), encoding='utf-8').read()
exec(s[:s.index('def main():')])
import websocket
PR, P = sys.argv[4], 'mx.skycloude.prueba'
S = P + '/mx.vuelo.tres.Servicio'
adb('root'); time.sleep(4); adb('wait-for-device')
x = adb('install', '-g', PR, t=240); di('Success' in x, 'se instala la de pruebas', x.strip()[-160:]); adb('install', '-g', LEE, t=120)
# un video parado, de colores que cambian cada segundo, y una canción con golpes conocidos
ff = lambda *a: subprocess.run(['ffmpeg', '-y', '-v', 'error', *a], check=True)
COL = ['red', 'lime', 'blue', 'yellow', 'magenta', 'cyan']
ff(*sum([['-f', 'lavfi', '-i', f'color=c={c}:s=360x640:r=30:d=1'] for c in COL], []), '-filter_complex', ''.join(f'[{i}]' for i in range(6)) + 'concat=n=6', '-c:v', 'libx264', '-profile:v', 'baseline', '-g', '15', '-pix_fmt', 'yuv420p', 'clip.mp4')
ff('-f', 'lavfi', '-i', "aevalsrc='0.7*sin(2*PI*220*t)*exp(-12*mod(t,0.5))':s=44100:d=20", '-c:a', 'aac', 'cancion.m4a')
D = f'/data/data/{P}'
u = re.search(r'(?:userId|appId)=(\d+)', sh(f'dumpsys package {P}')).group(1)
open('cfg.xml', 'w').write('<?xml version="1.0" encoding="utf-8" standalone="yes" ?>\n<map><string name="idioma">es</string><boolean name="contar" value="false" /><boolean name="visto" value="true" /><boolean name="ligero" value="false" /><string name="ui">{&quot;intro&quot;:false}</string><string name="colorp">#00FF66</string><int name="color" value="10" /><int name="gira" value="4" /></map>\n')
sh(f'mkdir -p {D}/shared_prefs {D}/files'); adb('push', 'cfg.xml', D + '/shared_prefs/cfg.xml')
for f in ('clip.mp4', 'cancion.m4a'): adb('push', f, D + '/files/' + f)
sh(f'chown -R {u}:{u} {D}/shared_prefs {D}/files; restorecon -R {D}; settings put secure enabled_accessibility_services {S}; settings put secure accessibility_enabled 1; logcat -c')
anima(True); time.sleep(5)
sh(f'am start -W -n {P}/mx.vuelo.tres.Principal'); time.sleep(9)
# ---------- por dentro
n, w = [0], None
for _ in range(8):
    m = re.search(r'@(webview_devtools_remote_\d+)', sh('cat /proc/net/unix'))
    if m:
        adb('forward', 'tcp:9333', 'localabstract:' + m[1])
        try:
            l = json.load(urllib.request.urlopen('http://127.0.0.1:9333/json', timeout=20)); print([q.get('url') for q in l], json.load(urllib.request.urlopen('http://127.0.0.1:9333/json/version', timeout=20)).get('Browser'))
            w = websocket.create_connection([q for q in l if 'vuelo.local' in q.get('url', '')][0]['webSocketDebuggerUrl'], timeout=200, suppress_origin=True); break
        except Exception as e: print('sin entrar', e)
    time.sleep(3)
di(w is not None, 'se puede manejar la app de pruebas')


def js(c, t=200):
    n[0] += 1; w.settimeout(t); w.send(json.dumps({'id': n[0], 'method': 'Runtime.evaluate', 'params': {'expression': c, 'awaitPromise': True, 'returnByValue': True}}))
    while True:
        r = json.loads(w.recv())
        if r.get('id') == n[0]:
            q = r['result']
            if 'exceptionDetails' in q: return 'EXC ' + json.dumps(q['exceptionDetails'])[:600]
            return q['result'].get('value')


js("window.__e=[];addEventListener('error',e=>__e.push(e.message));addEventListener('unhandledrejection',e=>__e.push(String(e.reason)));ir('crear')")
time.sleep(1.5); foto('crear.png')
r = js("""(async()=>{ const col=(c,w,h)=>{const q=document.createElement('canvas');q.width=w;q.height=h;const g=q.getContext('2d');g.fillStyle=c;g.fillRect(0,0,w,h);return q}, cl=[]; for (const [i,c] of [['1','#ff8800'],['2','#8800ff']]) { const q=col(c,600,800); cl.push({tipo:'img',w:600,h:800,lienzo:q,mini:col(c,90,120),id:'',url:''}); }
 const v=await pide('pruebas','clip.mp4'), s=await pide('pruebas','cancion.m4a'); cl.push({tipo:'vid',w:360,h:640,dur:6,id:v.id,url:'',mini:col('#fff',90,120),minis:[]});
 const golpes=Array.from({length:39},(_,i)=>i*.5), can={id:s.id,url:'',nombre:'prueba',ini:2,vel:1.25,a:{bpm:120,golpes,fuerza:golpes.map(()=>1),uno:0,drop:2,dur:20,env:new Float32Array(2000),fue:new Float32Array(2000).fill(1),FPS:100}};
 await Edits.prueba(cl,can,{estilo:'golpe',dura:6,calidad:720}); const r=await Edits.director('9',{action:'armar',plan:{estilo:'golpe',dura:6,efectos:{punch:.1,flash:0,tiembla:0,rgb:0,vin:0,sat:1,cont:1},tomas:[{clip:1,golpes:2},{clip:3,golpes:2,desde:1.2},{clip:2,golpes:2},{clip:3,golpes:3,desde:3.1},{clip:1,golpes:20,efectos:{bw:1}}],textos:[{t0:0,t1:2,texto:'HOLA'}]}}); window.__cortes=Edits.estado.cortes.map(c=>[c.t0,c.clip,c.src]); Edits.guarda(); return [r.t||r.mal,__cortes] })()""")
print('plan', str(r)[:900])
ya, dice = time.time(), ''
sh('input keyevent 3')  # en el inicio, para ver que avisa encima de otra cosa
for i in range(120):
    time.sleep(1.5)
    e = js("JSON.stringify([Edits.estado.guardado,Edits.estado.dice,__e])") or '[]'
    e = json.loads(e)
    if i == 4: print('avisos', re.findall(r'android\.title=.*|android\.progress=.*', sh(f'dumpsys notification --noredact | grep -A45 "pkg={P}"'))[:6]); sh('cmd statusbar expand-notifications'); time.sleep(1.5); foto('avisando.png'); sh('cmd statusbar collapse')
    if e and (e[0] or (e[1] and re.search('No pude|error', e[1]))): break
print('tardó', round(time.time() - ya), e)
f = [foto(f'logro{i}.png', i < 4) for i in range(5)]
di(bool(e and e[0]), 'hace el video', e)
z = sh('ls -l /sdcard/Movies/Skycloude/').strip(); print(z)
m = re.findall(r'\S+\.mp4', z)
if m:
    adb('pull', '/sdcard/Movies/Skycloude/' + m[-1], 'hecho.mp4')
    i = json.loads(subprocess.run(['ffprobe', '-v', 'error', '-show_streams', '-show_format', '-of', 'json', 'hecho.mp4'], stdout=subprocess.PIPE).stdout)
    print([(q['codec_name'], q.get('width'), q.get('height'), q.get('nb_frames'), q.get('duration')) for q in i['streams']], i['format']['size'])
    v, a = [q for q in i['streams'] if q['codec_type'] == 'video'], [q for q in i['streams'] if q['codec_type'] == 'audio']
    di(bool(v) and abs(float(v[0]['duration']) - 6) < .2 and v[0]['height'] in (1280, 854, 570), 'dura lo que debe', v and v[0]['duration']); di(bool(a) and abs(float(a[0]['duration']) - 6) < .3, 'trae la canción')
    from PIL import Image
    ff('-i', 'hecho.mp4', '-vf', 'fps=30,scale=90:160', 'c%03d.png')
    ve_ = lambda t: Image.open(f'c{int(t * 30) + 1:03d}.png').convert('RGB').getpixel((45, 60))
    # a 1.25x los golpes van cada 0.4 s: tomas en 0, 0.8, 1.6, 2.4 y 3.6
    esperado = {.4: (255, 136, 0), .85: (0, 255, 0), 1.75: (136, 0, 255), 2.45: (255, 255, 0), 3.4: (255, 0, 255), 4.4: (150, 150, 150)}
    vio = {t: ve_(t) for t in esperado}
    di(all(all(abs(p - q) < 70 for p, q in zip(vio[t], c)) for t, c in esperado.items()), 'cada toma sale en su momento', vio)
    im = Image.new('RGB', (90 * 12, 160))
    for k in range(12): im.paste(Image.open(f'c{k * 15 + 1:03d}.png').convert('RGB'), (k * 90, 0))
    b = io.BytesIO(); im.save(b, 'JPEG', quality=70); print('FOTO hecho.png ' + base64.b64encode(b.getvalue()).decode(), flush=True)
    r = subprocess.run(['ffmpeg', '-v', 'error', '-i', 'hecho.mp4', '-f', 's16le', '-ac', '1', '-ar', '8000', '-'], stdout=subprocess.PIPE).stdout
    import array
    q = array.array('h', r); en = [sum(abs(x) for x in q[k:k + 80]) / 80 for k in range(0, len(q) - 80, 80)]; pi = [k / 100 for k in range(3, len(en) - 3) if en[k] > 2500 and en[k] > 1.8 * en[k - 3] and en[k] >= max(en[k - 2:k + 3])]
    print('golpes', pi[:16]); di(len(pi) > 8 and all(min(abs(p % .4), .4 - p % .4) < .06 for p in pi), 'la canción va acelerada y en su lugar', pi[:10])
t = sh(f'dumpsys notification --noredact | grep -A45 "pkg={P}"'); di('Video terminado' in t and 'Compartir' in t, 'queda en las notificaciones', re.findall(r'android\.title=.*', t)[:4])
sh('cmd statusbar expand-notifications'); time.sleep(2); foto('aviso.png'); sh('cmd statusbar collapse'); time.sleep(1.5)
# ---------- el botón que flota: gira, con el color propio
f = [foto(f'boton{i}.png', i < 3) for i in range(4)]
from PIL import ImageChops
ver = [puntos(x, 0, 255, 102, 60) for x in f]
c = [x.crop((x.width - 230, int(x.height * .55), x.width, int(x.height * .78))) for x in f]
gira = [sum(ImageChops.difference(x, y).convert('L').point(lambda v: v > 40 and 255).histogram()[255:]) for x, y in zip(c, c[1:])]
di(min(ver) > 200, 'el botón trae el color propio', ver); di(sum(g > 150 for g in gira) >= 2, 'el botón gira', gira)
b = io.BytesIO(); c[0].save(b, 'PNG'); print('FOTO deCerca.png ' + base64.b64encode((lambda im: (lambda o: (im.convert('RGB').save(o, 'JPEG'), o.getvalue())[1])(io.BytesIO()))(c[0])).decode(), flush=True)
sh(f'am start -n {P}/mx.vuelo.tres.Principal'); time.sleep(3)
js("(async()=>{const q=document.createElement('canvas');q.width=q.height=256;const g=q.getContext('2d');g.fillStyle='#ff00ff';g.fillRect(0,0,256,256);return (await pide('traje','foto',q.toDataURL('image/png'))).ok})()"); time.sleep(2); js("pide('traje','gira','3')"); time.sleep(1); sh('input keyevent 3'); time.sleep(3)
f = [puntos(foto(f'moneda{i}.png', i == 0), 255, 0, 255, 60) for i in range(5)]; di(max(f) > 1500 and min(f) < max(f) * .75, 'lleva la imagen y da vueltas como moneda', f)
# ---------- la IA edita, por el mismo camino que usa Claude
k = re.search(r'name="llave">([^<]+)', sh(f'cat {D}/shared_prefs/cfg.xml')); p = sorted(set(int(x, 16) for x in re.findall(r'0100007F:([0-9A-F]{4}) 00000000:0000 0A', sh('cat /proc/net/tcp')))); print('puertos', p, bool(k))
sh(f'am start -n {P}/mx.vuelo.tres.Principal'); time.sleep(3)
for q in p if k else []:
    adb('forward', 'tcp:9444', f'tcp:{q}')
    def mcp(m, a):
        r = urllib.request.Request(f'http://127.0.0.1:9444/mcp/{k[1]}', json.dumps({'jsonrpc': '2.0', 'id': 1, 'method': m, 'params': a}).encode(), {'Content-Type': 'application/json', 'Accept': 'application/json'}); return json.load(urllib.request.urlopen(r, timeout=60))
    try: l = [t['name'] for t in mcp('tools/list', {})['result']['tools']]
    except Exception as e: print(q, e); continue
    di('editar_video' in l, 'la herramienta de editar está en la lista', l)
    js("J.alterna(true)"); time.sleep(2)
    r = mcp('tools/call', {'name': 'editar_video', 'arguments': {'action': 'ver'}})['result']; di('Clips (3)' in str(r) and any(c['type'] == 'image' for c in r['content']), 'la IA ve los clips', str(r)[:300])
    r = mcp('tools/call', {'name': 'editar_video', 'arguments': {'action': 'armar', 'plan': {'estilo': 'cine', 'dura': 8}}})['result']; di('base cine' in str(r) and '8.0 s' in str(r), 'la IA arma el edit', str(r)[-300:]); break
print('errores', js('JSON.stringify(__e)'))
x = sh('logcat -d'); print('\n'.join(q for q in x.split('\n') if re.search(r'Taller|Logro|FATAL|AndroidRuntime|mx\.vuelo', q))[-5000:])
di('FATAL' not in x, 'no se cierra sola')
sys.exit(1 if mal else 0)
