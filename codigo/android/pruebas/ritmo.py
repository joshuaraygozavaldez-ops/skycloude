"""Prueba corta de «Al ritmo» y los widgets. Usa las mismas ayudas que emulador.py."""
import os
s = open(os.path.join(os.path.dirname(os.path.abspath(__file__)), 'emulador.py'), encoding='utf-8').read()
exec(s[:s.index('def main():')])
adb('root'); time.sleep(4); adb('wait-for-device')
for a in (APK, SONADORA, LEE): adb('install', '-g', a, t=240)
D = f'/data/data/{P}'
u = re.search(r'(?:userId|appId)=(\d+)', sh(f'dumpsys package {P}')).group(1)
open('cfg.xml', 'w').write('<?xml version="1.0" encoding="utf-8" standalone="yes" ?>\n<map><string name="idioma">es</string><boolean name="contar" value="false" /><boolean name="visto" value="true" /><boolean name="ligero" value="false" /><boolean name="ritmo" value="true" /><string name="ui">{&quot;intro&quot;:false}</string></map>\n')
sh(f'mkdir -p {D}/shared_prefs'); adb('push', 'cfg.xml', D + '/shared_prefs/cfg.xml'); sh(f'chown -R {u}:{u} {D}/shared_prefs; restorecon -R {D}')
sh(f'settings put secure enabled_accessibility_services {S}; settings put secure accessibility_enabled 1; cmd notification allow_listener {P}/mx.vuelo.tres.Oreja; appwidget grantbind --package mx.skycloude.sonadora --user 0; logcat -c')
time.sleep(4)
sh('am start -W -n mx.skycloude.sonadora/.Sonadora'); sh(f'am start -W -n {P}/mx.vuelo.tres.Principal'); time.sleep(8)
sh('cmd media_session volume --stream 3 --set 2'); print('volumen bajito', sh('cmd media_session volume --stream 3 --get')[-160:])  # como en un teléfono de verdad
toca('Música'); time.sleep(1); [(sh('input swipe 1000 1650 1000 950 700'), time.sleep(1.5)) for _ in range(3)]
ok, l = ve(r'Voy a 1(?:1[3-9]|2[0-7]) BPM', 6)
for _ in range(3):  # la lista de textos a veces llega atrasada: un empujoncito la refresca
    if ok: break
    sh('input swipe 1000 1300 1000 1180 400'); time.sleep(2); ok, l = ve(r'Voy a 1(?:1[3-9]|2[0-7]) BPM', 5)
t = ' · '.join(t for t, _ in l)
di(ok, 'saca los BPM', t[-600:])
foto('ritmo.png')
from PIL import ImageChops
def baila(nombre, veces=9):  # fotos seguidas: en alguna la pantalla tiene que ir movida, y en ninguna debe salir la linea naranja
    f = [foto(f'{nombre}{i}.png', i < 6) for i in range(veces)]
    z = [x.crop((130, 330, x.width - 130, x.height - 330)) for x in f]
    d = [sum(ImageChops.difference(x, y).convert('L').point(lambda v: v > 40 and 255).histogram()[255:]) for x, y in zip(z, z[1:])]
    n = max(puntos(x.crop((0, 300, 8, x.height - 300)), 255, 122, 0, 60) for x in f)
    return d, n
sh('am start -W -a android.settings.SETTINGS'); time.sleep(6)
d, n = baila('ajustes')
di(sum(x > 2500 for x in d) >= 2, 'mueve otra app', str(d))
di(n < 300, 'sin linea naranja', f'{n} puntos')
print(sh('dumpsys accessibility | grep -i magnif | head -5'))
sh('input keyevent 3'); time.sleep(7)
d, n = baila('inicio', 8)
di(sum(x > 2500 for x in d) >= 2, 'mueve inicio y sus iconos', str(d))
sh('am start -W -n mx.skycloude.sonadora/.Muestra'); time.sleep(9)
l = pantalla(); print(l)
foto('widgets.png'); time.sleep(4); foto('widgets2.png')
toca('Next', l)
ok, q = ve(r'Bohemian Rhapsody', 5)
di(ok, 'el widget cambia de canción', ' · '.join(t for t, _ in q)[:200])
print(sh('dumpsys media_session | grep -iE "sonadora|description|state=" | head -8'))
# en una tablet: dos columnas, y el marco y los iconos siguen en su lugar
sh('wm size 1600x2560; wm density 280'); time.sleep(6)
sh('input keyevent 3'); time.sleep(6); foto('tablet_inicio.png'); foto('tablet_inicio2.png')
sh(f'am start -W -n {P}/mx.vuelo.tres.Principal'); time.sleep(8); foto('tablet.png')
sh('wm size reset; wm density reset')
print(sh('logcat -d -s Baile | tail -230'))
x = sh('logcat -d')
print('\n'.join(q for q in x.split('\n') if re.search(r'mx\.vuelo|Baile|Visualizer|AudioEffect|EffectProxy|W System.err|FATAL|Cartel|RemoteViews|appwidget', q, re.I))[-5000:])
sys.exit(1 if mal else 0)
