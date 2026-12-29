"""Qué hace lento al teléfono virtual."""
import os
s = open(os.path.join(os.path.dirname(os.path.abspath(__file__)), 'edits.py'), encoding='utf-8').read()
a, b = s.index("# un video parado"), s.index("D = f'/data/data")
s = s[:a] + s[b:s.index("time.sleep(1.5); foto('crear.png')")]
s = s.replace("for f in ('clip.mp4', 'cancion.m4a'): adb('push', f, D + '/files/' + f)", '')
CFG = '<?xml version="1.0" encoding="utf-8" standalone="yes" ?>\n<map><string name="idioma">es</string><boolean name="contar" value="false" /><boolean name="visto" value="true" />%s<string name="ui">{&quot;intro&quot;:false}</string></map>\n'
i = s.index("sh(f'am start -W -n"); base, conecta = s[:i], s[i:]
exec(base)
def carga(q):
    t = {}
    for l in sh(f"top -H -b -n 1 -d 1 -m {q} -o TID,%CPU,CMD,NAME", 60).split('\n')[-q - 1:]: print('   ', l.strip()[:90], flush=True)
def lee():
    t = time.time(); x = sh('am instrument -w mx.skycloude.lee/mx.skycloude.sonadora.Lee', 60); return round(time.time() - t, 1), len(x)
PROF = """(async()=>{const t0=performance.now();let n=0,mx=0,u=t0;await new Promise(r=>{const F=()=>{const q=performance.now();mx=Math.max(mx,q-u);u=q;n++;q-t0<6000?requestAnimationFrame(F):r()};requestAnimationFrame(F)});return JSON.stringify([Math.round(performance.now()),n,Math.round(mx),Avion.mide,Avion.puede,Avion.dibuja,Extra.real,document.body.className,Ligero.si])})()"""
for nombre, extra in [('sinreal', '<boolean name="sinreal" value="true" /><string name="nada">x</string>'), ('normal', ''), ('ligero', '<boolean name="ligero" value="true" />')]:
    print('=====', nombre, flush=True)
    sh(f'am force-stop {P}; logcat -c'); time.sleep(3)
    open('cfg.xml', 'w').write(CFG % extra); adb('push', 'cfg.xml', D + '/shared_prefs/cfg.xml'); sh(f'chown -R {u}:{u} {D}/shared_prefs; restorecon -R {D}; settings put secure enabled_accessibility_services {S}; settings put secure accessibility_enabled 1'); anima(False); time.sleep(6)
    print(sh(f'am start -W -n {P}/mx.vuelo.tres.Principal')[-120:]); t0 = time.time()
    for k in range(5):
        print(round(time.time() - t0), 'lee', lee(), flush=True); carga(9)
    try:
        exec(conecta.replace("sh(f'am start -W -n {P}/mx.vuelo.tres.Principal'); time.sleep(9)", ''))
        print('js', js(PROF), flush=True); print('js', js(PROF), flush=True)
        def cdp(m, p={}):
            n[0] += 1; w.send(json.dumps({'id': n[0], 'method': m, 'params': p}))
            while True:
                r = json.loads(w.recv())
                if r.get('id') == n[0]: return r.get('result', {})
        cdp('Profiler.enable'); cdp('Profiler.start'); time.sleep(8); p = cdp('Profiler.stop')['profile']; c = {}; no = {x['id']: x['callFrame'] for x in p['nodes']}
        for q, d in zip(p['samples'], p['timeDeltas']): f = no[q]; k = f"{f['functionName']} {f['url'].split('/')[-1]}:{f['lineNumber']}"; c[k] = c.get(k, 0) + d / 1000
        print('PERFIL', sorted(((round(v), k) for k, v in c.items()), reverse=True)[:14], flush=True); w.close()
    except Exception as e: print('sin js', e)
    sh('am start -W -a android.settings.SETTINGS'); time.sleep(8); print('--- ajustes encima', lee()); carga(9)
    sh(f'am start -W -n {P}/mx.vuelo.tres.Principal'); time.sleep(4)
    for k in range(3): print('--- de vuelta', lee(), flush=True); carga(7)
    foto(nombre + '.png')
    print(sh('logcat -d | grep -iE "ANR in|chromium|avion|skipped" | tail -12'))
