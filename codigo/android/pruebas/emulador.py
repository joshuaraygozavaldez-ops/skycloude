#!/usr/bin/env python3
"""Prueba Skycloude en un teléfono Android virtual, como lo usaría una persona: abre la app, escribe órdenes y lee lo que contesta.

Uso: python3 emulador.py app-firmada.apk sonadora.apk lee.apk   (con un emulador encendido, de imagen sin Play Store para poder usar «adb root»)
Antes de abrirla por primera vez apaga el contador público: una prueba no es una persona.
"""
import base64, html, io, re, subprocess, sys, threading, time

APK, SONADORA, LEE, P = *sys.argv[1:4], 'mx.skycloude'
S = P + '/mx.vuelo.tres.Servicio'
mal = 0


def adb(*a, t=90):
    try:
        return subprocess.run(['adb', *a], stdout=subprocess.PIPE, stderr=subprocess.STDOUT, timeout=t).stdout.decode('utf-8', 'replace')
    except subprocess.TimeoutExpired:
        print('no contestó a tiempo:', a, flush=True)
        return ''


def sh(c, t=90):
    return adb('shell', c, t=t)


def di(bien, que, dio=''):
    global mal
    mal += not bien
    print(f"::{'notice' if bien else 'error'} title={'Bien' if bien else 'MAL'}: {que}::{str(dio).replace('%', '%25').replace(chr(10), ' / ')[:900]}", flush=True)


def anima(si):
    """El teléfono virtual dibuja lento: las animaciones se prenden solo cuando se van a ver."""
    for k in ('animator_duration_scale', 'transition_animation_scale', 'window_animation_scale'):
        sh(f'settings put global {k} {1 if si else 0}')


def pantalla():
    """Los textos que se ven y dónde están."""
    for _ in range(4):
        x = sh('am instrument -w mx.skycloude.lee/mx.skycloude.sonadora.Lee')
        m = re.search(r'textos=(\S+)', x)
        l = [(q[4], [int(v) for v in q[:4]]) for q in (r.split(' ', 4) for r in base64.b64decode(m[1]).decode('utf-8', 'replace').split('\n')) if len(q) == 5] if m else []
        if l:
            return l
        print('sin textos', x.strip()[-300:], flush=True)
        time.sleep(1)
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
    """Escribe una orden en la app, revisa que haya quedado completa y la manda. El teléfono virtual es lento y a veces se come letras."""
    for vez in range(4):
        campo = [(q, b) for q, b in pantalla() if q.startswith('CAMPO')]
        if not campo:
            print('sin campo para escribir', flush=True)
            time.sleep(2)
            continue
        q, b = campo[0]
        if q[6:].strip() == t:
            sh('input keyevent 66')
            time.sleep(2.5)
            return True
        sh(f'input tap {(b[0] + b[2]) // 2} {(b[1] + b[3]) // 2}')
        time.sleep(1.5)
        if q[6:].strip():
            sh('input keyevent 123; input keyevent ' + ' '.join(['67'] * (len(q) + 4)))
        for i, w in enumerate(t.split(' ')):
            if i:
                sh('input keyevent 62')
            for k in range(0, len(w), 4):
                sh(f"input text '{w[k:k + 4]}'")
                time.sleep(.2)
        time.sleep(2)
        print('escribí', [q for q, _ in pantalla() if q.startswith('CAMPO')], flush=True)
    return False


def foto(nombre, mira=True):
    """Guarda la pantalla y deja una copia chiquita en la bitácora, para poder ver qué pasó."""
    from PIL import Image
    with open(nombre, 'wb') as f:
        f.write(subprocess.run(['adb', 'exec-out', 'screencap', '-p'], stdout=subprocess.PIPE, timeout=60).stdout)
    im = Image.open(nombre).convert('RGB')
    if mira:
        b = io.BytesIO()
        im.resize((im.width // 4, im.height // 4)).save(b, 'JPEG', quality=60)
        print('FOTO ' + nombre + ' ' + base64.b64encode(b.getvalue()).decode(), flush=True)
    return im


def puntos(im, r, g, b, k=60):
    """Cuántos puntos de la pantalla son de ese color."""
    return sum(c for c, q in im.getcolors(1 << 24) if all(abs(x - y) < k for x, y in zip(q, (r, g, b))))


def morado(nombre):
    """Cuenta los puntos magenta puro de la pantalla: solo los tiene la flecha de prueba."""
    return puntos(foto(nombre), 255, 0, 255, 32)


def main():
    adb('root')
    time.sleep(4)
    adb('wait-for-device')
    x = adb('install', '-g', APK, t=240)
    di('Success' in x, 'se instala', x.strip()[-200:])
    x = adb('install', SONADORA, t=120) + adb('install', LEE, t=120)
    di(x.count('Success') == 2, 'se instalan las dos apps de prueba', x.strip()[-200:])
    v = sh(f'dumpsys package {P}')
    di('versionName=3.5.1' in v and 'versionCode=39' in v, 'es la 3.5.1', ' '.join(re.findall(r'version(?:Name|Code)=\S+', v)))
    anima(False)
    # como si ya la hubiera usado: en español, sin contar y con una flecha magenta
    dueno = re.search(r'(?:userId|appId)=(\d+)', v).group(1)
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
    foto('inicio.png')
    x = sh(f'am start -W -n {P}/mx.vuelo.tres.Principal')
    di('Status: ok' in x, 'arranca la pantalla', x.strip()[-300:] or 'sin respuesta')
    time.sleep(9)
    ok, l = ve(r'(?m)^(?:En tierra|En el aire)$')
    di(ok, 'abre la app', ' · '.join(t for t, _ in l)[:500])
    n = morado('app.png')
    di(n > 300, 'la flecha con imagen vuela en el cielo de la app', f'{n} puntos')

    anima(True)
    # la flecha solo sale del botón mientras hace algo: se le pide abrir una app y se mira en el camino
    fotos = []
    h = threading.Thread(target=orden, args=('abre ajustes',))
    h.start()
    while h.is_alive() or len(fotos) < 5 or time.time() < fin:
        if len(fotos) < 5:
            fin = time.time() + 5
        fotos.append(puntos(foto('vuelo.png', False), 255, 0, 255, 32))
    h.join()
    foto('vuelo.png')
    x = sh('dumpsys activity activities | grep -m1 -i resumed')
    di('ettings' in x, 'abre Ajustes', x.strip()[:200])
    di(max(fotos) > 150 and fotos.count(0) < len(fotos), 'la flecha con imagen vuela sobre el teléfono', fotos)
    anima(False)
    sh(f'am start -W -n {P}/mx.vuelo.tres.Principal')
    time.sleep(3)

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
    orden('historia de la cancion Thriller')
    ok, l = ve(r'Michael Jackson', 14)
    t = '\n'.join(q for q, _ in l)
    di(ok and 'Wikipedia' in t and not re.search(r'(?m)^(?:.* de )?(?:199|20[012])\d$', t), 'cuenta la historia de una canción de verdad', t[t.find('Thriller'):][:700])
    foto('musica.png')
    sh('input keyevent 4')
    time.sleep(1.5)
    ok, l = ve(r'Ver en grande')
    di(ok, 'con Atrás se cierra la pantalla grande', ' · '.join(t for t, _ in l)[:300])

    # lo que suena en otra app: con su portada, sus tiempos y sus botones
    sh('am start -W -n mx.skycloude.sonadora/.Sonadora')
    time.sleep(2)
    sh(f'am start -W -n {P}/mx.vuelo.tres.Principal')
    time.sleep(2)
    toca('Música')
    ok, l = ve(r'Hasta la Raíz')
    di(ok and 'Natalia Lafourcade · Sonadora' in '\n'.join(t for t, _ in l), 've qué canción suena', ' · '.join(t for t, _ in l)[:400])
    di(toca('Ver su historia'), 'abre la canción en grande')
    ok, l = ve(r'(?m)^Pausa$')
    di(ok, 'tiene los botones de la canción', ' · '.join(t for t, _ in l)[:400])
    toca('Portada', l)
    time.sleep(2)
    n = puntos(foto('grande.png'), 0, 255, 0)
    di(n > 200000, 'la portada es la que trae la app de música', f'{n} puntos verdes')
    toca('Pausa')
    ok, l = ve(r'(?m)^Reproducir$')
    x = sh('dumpsys media_session | grep -A12 -i sonadora | grep -m1 -i "state=PlaybackState"')
    di(ok and re.search(r'state=(?:2|PAUSED)', x.split('PlaybackState', 1)[-1]), 'la pausa pone en pausa de verdad', x.strip()[:200])
    toca('Siguiente')
    ok, l = ve(r'Bohemian Rhapsody', 8)
    n = puntos(foto('grande2.png'), 255, 0, 0)
    di(ok and n > 20000, 'al cambiar de canción cambia la pantalla', f'{n} puntos rojos · ' + ' · '.join(t for t, _ in l)[:300])
    # al ritmo: la app de música toca un bombo a 120
    sh('input keyevent 4')
    time.sleep(1)
    sh('am force-stop mx.skycloude.sonadora; appwidget grantbind --package mx.skycloude.sonadora --user 0; am start -W -n mx.skycloude.sonadora/.Sonadora')
    sh(f'am start -W -n {P}/mx.vuelo.tres.Principal')
    time.sleep(2)
    sh('input swipe 540 1500 540 500 300')
    ok, l = ve(r'Mover las apps al ritmo')
    toca('Mover las apps al ritmo', l) or toca([t for t, _ in l if t.startswith('Mover las apps')][0], l)
    anima(True)
    ok, l = ve(r'Voy a 1(?:1[6-9]|2[0-4]) BPM', 10)
    di(ok, 'escucha la música y saca sus BPM', ' · '.join(t for t, _ in l)[-500:])
    n = puntos(foto('ritmo.png'), 255, 122, 0, 30)
    di(n > 2000, 'mueve la pantalla completa', f'{n} puntos de la orilla que Android le pone a la lupa')
    anima(False)
    sh('am start -W -n mx.skycloude.sonadora/.Muestra')
    time.sleep(8)
    ok, l = ve(r'Pregúntale a Skycloude')
    t = '\n'.join(t for t, _ in l)
    di(ok and 'Hasta la Raíz' in t, 'los widgets enseñan la canción y preguntan', t[:300])
    foto('widgets.png')
    anima(True)
    time.sleep(3)
    foto('widgets2.png')
    anima(False)
    toca('Next', l)
    ok, l = ve(r'Bohemian Rhapsody', 8)
    di(ok, 'el widget cambia de canción', ' · '.join(t for t, _ in l)[:200])
    foto('widgets3.png')
    toca('Pregúntale a Skycloude', l)
    ok, l = ve(r'CAMPO')
    di(ok and any(t in ('En el aire', 'En tierra') for t, _ in l), 'el widget abre la app para escribir', ' · '.join(t for t, _ in l)[:200])
    sh(f'am start -a android.service.wallpaper.CHANGE_LIVE_WALLPAPER --ecn android.service.wallpaper.extra.LIVE_WALLPAPER_COMPONENT {P}/mx.vuelo.tres.Papel')
    time.sleep(6)
    foto('papel.png')
    sh('input keyevent 3')

    # y con las animaciones prendidas, para verla como se ve en un teléfono
    sh(f'am force-stop {P}')
    anima(True)
    sh(f'settings put secure enabled_accessibility_services none; settings put secure enabled_accessibility_services {S}')
    time.sleep(3)
    sh(f'am start -W -n {P}/mx.vuelo.tres.Principal')
    time.sleep(12)
    foto('animada.png')
    sh('am force-stop mx.skycloude.sonadora')

    # la de prueba se instala junto a la otra y abre
    if len(sys.argv) > 4:
        x = adb('install', '-g', sys.argv[4], t=240)
        sh(f'am force-stop {P}')
        anima(False)
        sh(f'am start -W -n {P}.prueba/mx.vuelo.tres.Principal')
        ok, l = ve(r'Espa[nñ]ol|Dale alas|Get wings|English')
        q = sh('pm list packages mx.skycloude').split()
        di('Success' in x and ok and f'package:{P}' in q and f'package:{P}.prueba' in q, 'la de prueba se instala junto a la de siempre', ' · '.join(t for t, _ in l)[:200])
        foto('prueba.png')
        adb('uninstall', P + '.prueba')

    x = sh('logcat -d')
    f = [q for q in x.split('\n') if 'FATAL EXCEPTION' in q or 'VerifyError' in q and P in q or 'AndroidRuntime' in q and 'mx.vuelo' in q]
    di(not f, 'no se cierra ni una vez', ' | '.join(f[:6]))
    if f:
        i = x.find('FATAL EXCEPTION')
        print(x[i:i + 4000])
    sys.exit(1 if mal else 0)


def fallas():
    print(subprocess.run('adb devices; sudo dmesg | tail -25; free -m', shell=True, stdout=subprocess.PIPE, stderr=subprocess.STDOUT).stdout.decode('utf-8', 'replace'), flush=True)
    try:
        foto('falla.png')
    except Exception as e:
        print(repr(e))
    x = sh('logcat -d')
    l = [q for q in x.split('\n') if re.search(r'AndroidRuntime|mx\.vuelo|VerifyError|dex2oat.*kycloude|CONSOLE', q)]
    di(False, 'bitácora', '\n'.join(q[31:] for q in l[:14]) or 'vacía: el teléfono virtual ya no contesta')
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
