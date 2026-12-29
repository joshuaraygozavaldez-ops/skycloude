"""Prueba de las historias animadas, el live, la VPN y el avión de papel, en el teléfono virtual."""
import os
s = open(os.path.join(os.path.dirname(os.path.abspath(__file__)), 'edits.py'), encoding='utf-8').read()
exec(s[:s.index("time.sleep(1.5); foto('crear.png')")].replace('&quot;intro&quot;:false', '&quot;intro&quot;:false').replace('name="gira" value="4"', 'name="gira" value="5"'))
print('avion', js("JSON.stringify([Avion.mide,Avion.puede,Tres.puede,Ligero.si,document.body.className,navigator.userAgent.match(/Chrome.\\d+/)[0]])"))
time.sleep(2); foto('crear.png')
# ---------- las voces del teléfono y una historia, hasta el archivo
v = js("(async()=>{const t=performance.now(),r=await pide('voz','',JSON.stringify({t:'Hola, soy Leo',tono:1.1,ritmo:1,en:false}));return [(r.dato||'').length,Math.round(performance.now()-t)]})()"); print('voz', v)
js("window.__h=(async()=>{Voces.di.length;Cuentos.est='tres';Cuentos.modo='muneco';await Cuentos.escribe('# Prueba\\n[Calle]\\nLeo (feliz, saluda): Hola.\\nMia (sorpresa): Adios.');window.__d=Cuentos.estado.L.dur;return 1})()")
for _ in range(40):
    time.sleep(1.5); d = js("window.__d||0")
    if d: break
di(bool(d) and 1.5 < d < 12, 'arma la historia', d); foto('historia.png')
js("Cuentos.para();Cuentos.guarda();1"); ya = time.time()
for i in range(110):
    time.sleep(2); e = js("JSON.stringify([Cuentos.estado.guardado,Cuentos.estado.haciendo,Cuentos.estado.dice,__e])"); e = json.loads(e or '[0,1,"",[]]')
    if e[0] or not e[1]: break
print('tardó', round(time.time() - ya), e); di(bool(e[0]), 'guarda el video de la historia', e)
z = sh('ls -l /sdcard/Movies/Skycloude/').strip(); m = re.findall(r'\S+\.mp4', z); print(z)
if m:
    adb('pull', '/sdcard/Movies/Skycloude/' + m[-1], 'historia.mp4'); i = json.loads(subprocess.run(['ffprobe', '-v', 'error', '-show_streams', '-of', 'json', 'historia.mp4'], stdout=subprocess.PIPE).stdout); q = {x['codec_type']: x for x in i['streams']}; print([(x['codec_name'], x.get('width'), x.get('height'), x.get('nb_frames'), x.get('duration')) for x in i['streams']])
    di('video' in q and abs(float(q['video']['duration']) - d) < .4 and q['video']['height'] == 1280, 'dura lo mismo que la historia', q.get('video', {}).get('duration')); di('audio' in q, 'trae las voces')
    from PIL import Image
    ff('-i', 'historia.mp4', '-vf', 'fps=2,scale=180:320', 'h%02d.png'); import glob; l = sorted(glob.glob('h[0-9]*.png'))[:8]; im = Image.new('RGB', (180 * len(l), 320))
    for k, x in enumerate(l): im.paste(Image.open(x).convert('RGB'), (k * 180, 0))
    b = io.BytesIO(); im.save(b, 'JPEG', quality=72); print('FOTO tomas.png ' + base64.b64encode(b.getvalue()).decode(), flush=True); di(len(set(im.crop((0, 0, 180, 320)).resize((12, 20)).getdata())) > 30, 'el video tiene dibujo')
r = js("(async()=>{const c=document.createElement('canvas');c.width=108;c.height=192;c.getContext('2d').fillRect(0,0,108,192);return (await pide('taller','portada',c.toDataURL('image/jpeg',.9))).ok})()"); di(r is True and '.jpg' in sh('ls /sdcard/Pictures/Skycloude/'), 'guarda la portada')
# ---------- el formato viral, sin IA
r = js("(async()=>{const r=[];for(let i=0;i<10;i++){const [k,t]=Viral.inventa(),g=Cuentos.deTexto(t);r.push([k,g.tomas.length,g.titulo])}return JSON.stringify(r)})()"); print(r); r = json.loads(r); di(len({x[2] for x in r}) >= 6 and all(x[1] >= 7 for x in r), 'cada video viral es distinto')
# ---------- el live: cada persona una sola vez
js("Directo.abre();1"); time.sleep(4); js("for(const [n,t] of [['Ana','hola'],['ana','baila'],['@Ana','otra vez'],['Beto','salta']]) Directo.llega(n,t);1"); time.sleep(3); foto('live.png')
r = js("JSON.stringify(Directo.estado.gente.map(g=>[g.n,g.c]))"); di(r == '[["Ana",3],["Beto",1]]', 'cada persona sale una sola vez', r)
js("Directo.cierra();Directo.formato='carrera';Directo.abre();1"); time.sleep(3)
for i in range(5): js(f"Directo.llega('Ana','corre {i}');1"); time.sleep(1.1)
r = json.loads(js("JSON.stringify(Directo.estado.juego.meta)")); v = js("(async()=>{const v=await Voces.di('No mames eso',Munecos.normal({}),'voz');return JSON.stringify([v.dur>.9,Voces.limpia('¡No mames!'),Voces.fea('computadora')])})()"); di(v == '[true,"¡No @$#&!",false]', 'las palabrotas salen censuradas y con el delfín', v)
di(bool(r) and r[0][1] > 25, 'en la carrera avanza quien comenta', r); foto('carrera.png')
di('KEEP_SCREEN_ON' in sh(f'dumpsys window windows | grep -A30 "{P}"'), 'la pantalla no se apaga en el live')
js("Directo.cierra();1")
# ---------- la VPN y las órdenes gratis
r = js("(async()=>JSON.stringify(await pide('vpn','como')))()"); print('vpn', r); di(json.loads(r).get('puesta') is False, 'sabe que no hay VPN')
js("ir('ajustes');document.getElementById('vpn').scrollIntoView();1"); time.sleep(2.5); foto('vpn.png')
r = js("(async()=>JSON.stringify((await pide('gratis','',JSON.stringify(['haz una animación','abre el live','prende la vpn','haz un edit']))).l))()"); di(r == '[true,true,true,true]', 'las órdenes nuevas son gratis', r)
js("document.querySelector('#vpn select').value='FR';document.querySelector('#vpn select').onchange();1"); time.sleep(4); foto('francia.png'); di(js("!Avion.puede||!document.querySelector('.vistazo').hidden") is True, 'se ve el país')
js("document.querySelector('#vpn select').value='XX';document.querySelector('#vpn select').onchange();1"); time.sleep(9); foto('broma.png')
# ---------- el avión de papel: el fondo y el botón
js("son('toc');1")
js("ir('volar');1"); time.sleep(3); foto('mesa.png'); js("J.alterna(true);1"); time.sleep(6); foto('vuelo.png')
for _ in range(10):
    time.sleep(3); t = js("E.cfg.tira||''")
    if t: break
print('tira', t); sh('input keyevent 3'); time.sleep(2.5); f = [foto(f'papel{i}.png', i < 2) for i in range(3)]
if t:
    from PIL import ImageChops
    c = [x.crop((x.width - 230, int(x.height * .55), x.width, int(x.height * .78))) for x in f]; g = [sum(ImageChops.difference(x, y).convert('L').point(lambda v: v > 30 and 255).histogram()[255:]) for x, y in zip(c, c[1:])]; di(max(g) > 150, 'el avión de papel da vueltas afuera de la app', g)
# ---------- la herramienta para la IA
k = re.search(r'name="llave">([^<]+)', sh(f'cat {D}/shared_prefs/cfg.xml')); sh(f'am start -n {P}/mx.vuelo.tres.Principal'); time.sleep(3)
for q in [8797, 8798] if k else []:
    adb('forward', 'tcp:9444', f'tcp:{q}')
    def mcp(m, a):
        r = urllib.request.Request(f'http://127.0.0.1:9444/mcp/{k[1]}', json.dumps({'jsonrpc': '2.0', 'id': 1, 'method': m, 'params': a}).encode(), {'Content-Type': 'application/json', 'Accept': 'application/json'}); return json.load(urllib.request.urlopen(r, timeout=70))
    try: l = [t['name'] for t in mcp('tools/list', {})['result']['tools']]
    except Exception as e: print(q, e); continue
    di('hacer_animacion' in l and 'editar_video' in l, 'las dos herramientas están en la lista', l); js("J.alterna(true)"); time.sleep(2)
    r = mcp('tools/call', {'name': 'hacer_animacion', 'arguments': {'action': 'armar', 'guion': {'titulo': 'Con IA', 'estilo': 'tres', 'tomas': [{'lugar': 'playa', 'dice': {'quien': 'Zoe', 'texto': 'Hola'}}, {'dice': {'quien': 'Max', 'texto': 'Que tal'}}]}}})['result']; di('2 tomas' in str(r), 'la IA arma la animación', str(r)[:300])
    r = mcp('tools/call', {'name': 'hacer_animacion', 'arguments': {'action': 'ver'}})['result']; di('Con IA' in str(r), 'la IA ve cómo va', str(r)[:160]); break
print('errores', js('JSON.stringify(__e)')); di(js('__e.length') == 0, 'sin errores en la pantalla')
x = sh('logcat -d'); print('\n'.join(q for q in x.split('\n') if re.search(r'Taller|Logro|FATAL|AndroidRuntime|mx\.vuelo|avion|chromium', q))[-4500:])
di('FATAL' not in x, 'no se cierra sola')
sys.exit(1 if mal else 0)
