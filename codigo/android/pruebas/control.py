"""Prueba del control de la tele, el oído y el modo hacker en el teléfono virtual, contra las teles de mentira de teles.py."""
import os
s = open(os.path.join(os.path.dirname(os.path.abspath(__file__)), 'edits.py'), encoding='utf-8').read()
exec(s[:s.index("time.sleep(1.5); foto('crear.png')")])
pide = lambda op, k='', v='': js(f"(async()=>JSON.stringify(await pide({json.dumps(op)},{json.dumps(k)},{json.dumps(v if isinstance(v, str) else json.dumps(v))})))()")
AP = os.environ['APUNTE']
def llego(t, que=None):
    for _ in range(40):
        if t in open(AP, encoding='utf-8').read(): return di(True, que or 'llega ' + t)
        time.sleep(.15)
    di(False, que or 'llega ' + t, open(AP, encoding='utf-8').read()[-500:])
ya = time.time(); print('credencial', pide('tele', 'lista'))
for _ in range(3):
    r = pide('teletarda', 'ip', '10.0.2.2'); print(r); l = json.loads(r).get('l', [])
    if len(l) == 5: break
di({'gtv', 'roku', 'samsung', 'lg', 'cast'} <= {x['t'] for x in l}, 'por su dirección sabe qué tele es', r)
id_ = {x['t']: x['id'] for x in l}
r = json.loads(pide('teletarda', 'elige', id_['gtv'])); di(r.get('codigo') and r.get('letras'), 'Google TV enseña su código', r)
c = open(AP + '.codigo').read(); r = json.loads(pide('teletarda', 'codigo', {'id': id_['gtv'], 'codigo': c})); di(r.get('ok') and r['l'][0]['t'] == 'gtv', 'se juntan con el código', r)
pide('teletarda', 'tecla', {'v': 'arriba'}) # lo que cuenta es cuándo le llega a la tele: se mandan 12 botones de corrido, como al tocar rápido
hay = lambda: open(AP, encoding='utf-8').read().count('KEYCODE_DPAD_RIGHT 3'); n0 = hay(); t0 = time.time(); js("(()=>{for(let i=0;i<12;i++)pide('teletarda','tecla',JSON.stringify({v:'derecha'}));return 1})()")
while hay() < n0 + 12 and time.time() - t0 < 9: time.sleep(.01)
b = round((time.time() - t0) * 1000); di(hay() == n0 + 12 and b < 2500, 'cada botón llega rápido', f'{hay() - n0} botones en {b} ms')
llego('gtv tecla KEYCODE_DPAD_UP 3'); pide('teletarda', 'escribe', {'v': 'hola ñ'}); llego('hola ñ', 'escribe en Google TV'); print(pide('teletarda', 'abre', {'v': 'netflix'})); llego('market://launch?id=com.netflix.ninja', 'abre Netflix')
for k in ('samsung', 'lg', 'roku', 'cast'): r = json.loads(pide('teletarda', 'elige', id_[k])); di(r.get('ok') and r['l'][0]['t'] == k, 'se elige ' + k, r)
print(pide('teletarda', 'tecla', {'id': id_['samsung'], 'v': 'ok'})); llego('KEY_ENTER', 'botón en Samsung')
pide('teletarda', 'tecla', {'id': id_['lg'], 'v': 'ok'}); llego('lg boton type:button name:ENTER', 'botón en LG')
pide('tele', 'mueve', f"40,-12,{id_['lg']}"); llego('dy:-12', 'mueve el cursor en LG'); pide('teletarda', 'clic', {'id': id_['lg'], 'v': 2}); time.sleep(3); cu = open(AP).read().count('type:click'); di(cu == 2, 'doble clic', cu)
pide('teletarda', 'tecla', {'id': id_['roku'], 'v': 'inicio'}); llego('/keypress/Home', 'botón en Roku'); pide('teletarda', 'tecla', {'id': id_['cast'], 'v': 'sube'}); llego('"level": 0.45', 'volumen del Chromecast')
r = json.loads(pide('tele', 'lista')); di(len(r['l']) == 5 and not any('k' in x or 'huella' in x for x in r['l']), 'la pantalla nunca ve las llaves', r)
# por voz: la orden gratis
js("J.orden('pausa la tele')"); time.sleep(3); print([t for t, _ in pantalla()][:14]); js("J.orden('abre el control de la tele')"); time.sleep(5); di(js("Control.estado.abierto") is True, 'se abre diciéndolo'); foto('control.png')
js("document.querySelectorAll('.cmodos button')[1].click()"); time.sleep(1); foto('pad.png'); js("document.querySelector('#control select').value=" + json.dumps(id_['lg']) + ";document.querySelector('#control select').onchange()"); time.sleep(1.5)
n0 = open(AP).read().count('type:move'); sh('input swipe 300 900 700 1000 1800'); time.sleep(1.5); n1 = open(AP).read().count('type:move'); di(n1 - n0 > 1, 'el dedo mueve el cursor', n1 - n0); foto('pad2.png')
sh('input keyevent 4'); time.sleep(1); di(js("Control.estado.abierto") is False, 'se cierra con regresar')
js("J.orden('modo hacker')"); time.sleep(6); di(js("Hacker.si") is True, 'modo hacker diciéndolo'); foto('hacker.png'); js("ir('ajustes');document.getElementById('llama').scrollIntoView()"); time.sleep(1.5); foto('ajustes.png'); js("Hacker.pon(false)")
# ---------- la cámara 3D, con la cámara de mentira del teléfono virtual
js("ir('crear');document.querySelector('#camara .b1').click()"); time.sleep(9); foto('camara.png'); di(js("!!document.querySelector('#cam3 video')&&document.querySelector('#cam3 video').videoWidth>0") is True, 'abre la cámara', js("document.querySelector('#camara .res').textContent"))
if js("!!document.querySelector('.cam3dis')"):
    for _ in range(7): js("document.querySelector('.cam3dis').click()"); time.sleep(.7)
    print('fotos', js("document.querySelector('.cam3n').textContent")); js("window.__t0=performance.now();Array.from(document.querySelectorAll('#cam3 .b1')).pop().click()"); time.sleep(14); e = js("JSON.stringify(Camara.estado)"); print('camara', e); js("document.getElementById('camara').scrollIntoView()"); time.sleep(1); foto('camara2.png'); di(json.loads(e)['n'] >= 1, 'une lo que se fotografió', e)
r = json.loads(pide('camara', 'datos')); print('guardadas', str(r)[:200])
# ---------- el oído
r = pide('llama', 'como'); print(r); r = json.loads(pide('llama', 'prende', 'true')); time.sleep(6); r = pide('llama', 'como'); print('oido', r); z = sh(f'dumpsys activity services {P}'); di('Guardia' in z and 'isForeground=true' in z, 'el oído queda prendido fuera de la app', re.findall(r'isForeground=\S+', z)); di(json.loads(r)['va'] and not json.loads(r)['falla'].startswith('No pude'), 'el oído no se cae', r)
sh('input keyevent 3'); time.sleep(5); z = sh(f'dumpsys notification --noredact | grep -A40 "pkg={P}"'); di('Skycloude' in z, 'avisa que está escuchando', re.findall(r'android\.title=.*', z)[:3]); time.sleep(6); print('gasto', sh(f'top -H -b -n 1 -p $(pidof {P}) | head -14')); sh('cmd statusbar expand-notifications'); time.sleep(2); foto('aviso.png'); sh('cmd statusbar collapse')
r = json.loads(pide('llama', 'empieza', 'ana')); di(not r['ok'], 'no acepta nombres muy cortos', r); r = json.loads(pide('llama', 'empieza', 'alexa')); di(not r['ok'], 'ni los de otros asistentes', r); pide('llama', 'deja'); pide('llama', 'prende', 'false'); time.sleep(3); di('Guardia' not in sh(f'dumpsys activity services {P}'), 'se apaga')
# ---------- la pantalla que escucha se abre y se cierra bien, y Android acepta todas las clases
sh(f'pm grant {P} android.permission.RECORD_AUDIO; input keyevent 3; logcat -c'); time.sleep(1); print(sh(f'am start -n {P}/mx.vuelo.tres.Voz')); time.sleep(2.5); z = sh('dumpsys activity activities | grep -m3 -i "resumed"'); foto('voz.png'); di('tres.Voz' in z or 'speech' in z.lower() or 'voicesearch' in z.lower(), 'se abre la pantalla que escucha', z)
sh('input keyevent 4'); time.sleep(1.5); sh('input keyevent 4'); time.sleep(3); z = sh(f'dumpsys activity activities | grep "tres.Voz"'); di(not z.strip(), 'y se cierra', z[:300])
print(sh(f'cmd package compile -m verify -f {P}')); z = '\n'.join(q for q in sh('logcat -d').split('\n') if 'mx.vuelo' in q and ('failed to verify' in q or 'VerifyError' in q or 'Verification error' in q)); di(not z, 'Android acepta todas las clases', z[-900:])
sh(f'am start -n {P}/mx.vuelo.tres.Principal'); time.sleep(3)
print('errores', js('JSON.stringify(__e)')); di('FATAL' not in (z := sh('logcat -d -b crash')), 'no se cayó', z[-600:])
sys.exit(1 if mal else 0)
