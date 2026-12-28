#!/usr/bin/env python3
"""Prueba Skycloude en un teléfono Android virtual, como lo usaría una persona: abre la app, escribe órdenes y lee lo que contesta.

Uso: python3 emulador.py app-firmada.apk   (con un emulador encendido, de imagen sin Play Store para poder usar «adb root»)
Antes de abrirla por primera vez apaga el contador público: una prueba no es una persona.
"""
import re, subprocess, sys, time, html

APK, P = sys.argv[1], 'mx.skycloude'
S = P + '/mx.vuelo.tres.Servicio'
mal = 0


def adb(*a, t=90):
    r = subprocess.run(['adb', *a], stdout=subprocess.PIPE, stderr=subprocess.STDOUT, timeout=t)
    return r.stdout.decode('utf-8', 'replace')


def sh(c, t=90):
    return adb('shell', c, t=t)


def di(bien, que, dio=''):
    global mal
    mal += not bien
    print(f"::{'notice' if bien else 'error'} title={'Bien' if bien else 'MAL'}: {que}::{str(dio).replace('%', '%25').replace(chr(10), ' / ')[:900]}", flush=True)


def pantalla():
    """Los textos que se ven y dónde están. uiautomator desconecta un momento a los demás servicios, así que se espera a que vuelva."""
    for _ in range(4):
        sh('uiautomator dump /sdcard/v.xml')
        x = sh('cat /sdcard/v.xml')
        l = [(html.unescape(t or d), [int(v) for v in re.findall(r'\d+', b)]) for t, d, b in re.findall(r'<node[^>]*? text="([^"]*)"[^>]*? content-desc="([^"]*)"[^>]*? bounds="([^"]*)"', x)]
        l = [q for q in l if q[0].strip()]
        time.sleep(2.5)
        if l:
            return l
    return []


def toca(texto, l=None):
    for t, b in l or pantalla():
        if t.strip() == texto:
            sh(f'input tap {(b[0] + b[2]) // 2} {(b[1] + b[3]) // 2}')
            time.sleep(1.2)
            return True
    return False


def ve(patron, veces=6):
    l = []
    for _ in range(veces):
        l = pantalla()
        if re.search(patron, '\n'.join(t for t, _ in l)):
            return True, l
        time.sleep(2)
    return False, l


def orden(t):
    """Escribe una orden en la app y la manda."""
    l = pantalla()
    campo = [b for q, b in l if q.startswith(('Dime', 'Dime:'))]
    if not campo:
        return False
    b = campo[-1]
    sh(f'input tap {(b[0] + b[2]) // 2} {(b[1] + b[3]) // 2}')
    time.sleep(1)
    sh("input text '" + t.replace(' ', '%s') + "'")
    time.sleep(.6)
    sh('input keyevent 66')
    time.sleep(2.5)
    return True


def morado(nombre):
    """Cuenta los puntos magenta puro de la pantalla: solo los tiene la flecha de prueba."""
    from PIL import Image
    with open(nombre, 'wb') as f:
        f.write(subprocess.run(['adb', 'exec-out', 'screencap', '-p'], stdout=subprocess.PIPE, timeout=60).stdout)
    im = Image.open(nombre).convert('RGB')
    return sum(c for c, (r, g, b) in im.getcolors(1 << 24) if r > 225 and b > 225 and g < 60)


def main():
    adb('root')
    time.sleep(4)
    adb('wait-for-device')
    x = adb('install', '-g', APK, t=240)
    di('Success' in x, 'se instala', x.strip()[-200:])
    v = sh(f'dumpsys package {P}')
    di('versionName=3.5' in v and 'versionCode=38' in v, 'es la 3.5', ' '.join(re.findall(r'version(?:Name|Code)=\S+', v)))
    # como si ya la hubiera usado: en español, sin contar y con una flecha magenta
    dueno = re.search(r'userId=(\d+)', v).group(1)
    from PIL import Image, ImageDraw
    im = Image.new('RGBA', (192, 192))
    ImageDraw.Draw(im).polygon([(12, 12), (12, 160), (45, 126), (70, 180), (98, 168), (72, 116), (118, 116)], fill=(255, 0, 255, 255))
    im.save('flecha.png')
    open('cfg.xml', 'w').write('<?xml version="1.0" encoding="utf-8" standalone="yes" ?>\n<map><string name="idioma">es</string><boolean name="contar" value="false" /><boolean name="visto" value="true" /><boolean name="mia" value="true" /><int name="flecha" value="1" /><int name="flecha_n" value="1" />'
                               '<string name="ui">{&quot;intro&quot;:false}</string><string name="rutinas">[{&quot;nombre&quot;:&quot;Modo prueba&quot;,&quot;pasos&quot;:[{&quot;t&quot;:&quot;cuanto es 2 + 2&quot;},{&quot;t&quot;:&quot;pon el volumen al 20&quot;},{&quot;t&quot;:&quot;resume mis notas&quot;}]}]</string></map>\n')
    D = f'/data/data/{P}'
    sh(f'mkdir -p {D}/shared_prefs {D}/files')
    adb('push', 'cfg.xml', D + '/shared_prefs/cfg.xml')
    adb('push', 'flecha.png', D + '/files/flecha.png')
    sh(f'chown -R {dueno}:{dueno} {D}/shared_prefs {D}/files; chmod 660 {D}/shared_prefs/cfg.xml {D}/files/flecha.png; restorecon -R {D}')
    sh('logcat -c')
    sh(f'settings put secure enabled_accessibility_services {S}; settings put secure accessibility_enabled 1')
    for _ in range(20):
        time.sleep(2)
        x = sh('dumpsys accessibility | grep -i "Bound services"')
        if 'kycloude' in x:
            break
    di('kycloude' in x, 'arranca el permiso de accesibilidad', x.strip()[:200])
    time.sleep(4)
    n = morado('inicio.png')
    di(n > 150, 'la flecha con imagen vuela sobre el teléfono', f'{n} puntos')

    sh(f'am start -W -n {P}/mx.vuelo.tres.Principal')
    time.sleep(9)
    ok, l = ve(r'(?m)^(?:En tierra|En el aire)$')
    di(ok, 'abre la app', ' · '.join(t for t, _ in l)[:500])
    n = morado('app.png')
    di(n > 300, 'la flecha con imagen vuela en el cielo de la app', f'{n} puntos')

    orden('cuanto es 15% de 340')
    ok, l = ve(r'Da 51\.')
    di(ok, 'hace cuentas', ' · '.join(t for t, _ in l)[-300:])
    orden('activa el modo prueba')
    ok, l = ve(r'Hice 2 de 3 en «Modo prueba»')
    di(ok, 'corre una rutina y se detiene en lo que necesita IA', ' · '.join(t for t, _ in l)[-500:])
    orden('lanza una moneda')
    ok, l = ve(r'Cayó (?:cara|cruz)\.')
    di(ok, 'lanza una moneda')

    di(toca('Rutinas'), 'abre Rutinas')
    ok, l = ve(r'Modo prueba')
    di(ok and bool(re.search(r'3 órdenes · 1 con IA', '\n'.join(t for t, _ in l))), 'dice qué órdenes son gratis', ' · '.join(t for t, _ in l)[:300])
    di(toca('Música'), 'abre Música')
    ok, l = ve(r'Dar permiso')
    di(ok, 'explica el permiso antes de pedirlo')
    sh(f'cmd notification allow_listener {P}/mx.vuelo.tres.Oreja')
    toca('Volar')
    orden('cuentame la historia de la cancion Bohemian Rhapsody')
    ok, l = ve(r'Queen', 14)
    t = '\n'.join(q for q, _ in l)
    di(ok and 'Dónde se publicó' in t, 'cuenta la historia de una canción de verdad', t[t.find('Bohemian'):][:700])
    morado('musica.png')

    x = sh('logcat -d')
    f = [q for q in x.split('\n') if 'FATAL EXCEPTION' in q or 'VerifyError' in q and P in q or 'AndroidRuntime' in q and 'mx.vuelo' in q]
    di(not f, 'no se cierra ni una vez', ' | '.join(f[:6]))
    if f:
        i = x.find('FATAL EXCEPTION')
        print(x[i:i + 4000])
    sys.exit(1 if mal else 0)


def fallas():
    x = sh('logcat -d')
    l = [q for q in x.split('\n') if re.search(r'AndroidRuntime|mx\.vuelo|mx\.skycloude|VerifyError|dex2oat.*kycloude', q)]
    di(False, 'bitácora', '\n'.join(q[31:] for q in l[:14]))
    di(False, 'bitácora, final', '\n'.join(q[31:] for q in l[-10:]))


try:
    main()
except SystemExit as e:
    if e.code:
        fallas()
    raise
except Exception as e:
    import traceback
    di(False, 'la prueba se cayó', traceback.format_exc()[-800:])
    fallas()
    sys.exit(1)
