#!/usr/bin/env python3
"""Arma Skycloude 3.6.3 para Android a partir del APK 3.4, que es la app completa de JOSHUARAY432.

Uso: python3 construir.py [salida.apk] [--probar] [--prueba]
Deja un APK sin firmar. Para que se instale encima de la 3.4 hay que firmarlo con la misma llave de siempre, que solo
tiene el dueño: apksigner sign --ks TU_LLAVE.keystore salida.apk

Necesita (en Ubuntu): apt install apktool apksigner zipalign smali dalvik-exchange libandroid-23-java libandroid-json-org-java default-jdk-headless
y dex2jar 2.4 (https://github.com/pxb1988/dex2jar) en la variable DEX2JAR.
Cada parche revisa que el código sea exactamente el que espera: si algo no cuadra, se detiene en vez de adivinar.
"""
import glob, os, re, shutil, subprocess, sys, zipfile

AQUI = os.path.dirname(os.path.abspath(__file__))
RAIZ = os.path.dirname(os.path.dirname(AQUI))
BASE = os.path.join(RAIZ, 'descargas', 'Skycloude-3.4-Android.apk')
T = os.environ.get('TRABAJO', os.path.join(AQUI, 'sal'))
PROBAR, PRUEBA = '--probar' in sys.argv, '--prueba' in sys.argv
A = [a for a in sys.argv[1:] if not a.startswith('--')]
SALIDA = os.path.abspath(A[0] if A else os.path.join(T, 'Skycloude-3.6.3-Android-sin-firmar.apk'))
SDK = '/usr/share/java/com.android.android-23.jar'
D = os.path.join(T, 'sm/mx/vuelo/tres/')
CODIGO, VERSION, VIEJA = 43, '3.6.3', '3.4'
MIAS = 'Ambiente Barras BotonView Director Logro Taller Traje Cartel Cuentas Estela Fotos Golpe Baile Lupa Luz Papel Pregunta Ritmo Salto Idioma Ingles Letras Motor Nuevo Oreja Rola Rutinas Servidor Tiempo Tuya Tunel Voces EnVivo Viaje Oyente Nombre Llama Guardia Lazo Canal Mando Casa Dial Cromo Tubo Tele Tls Linea Gtv Enchufe Marcas Otras Raton Movil Camara'.split()
N, SO, JS = 'Lmx/vuelo/tres/Nuevo;->', 'Ljava/lang/String;', 'Lorg/json/JSONObject;'


PALABRAS = {
    'w_cartel': ('Skycloude: la canción', 'Skycloude: the song'), 'w_cartel_d': ('La portada se mueve con los BPM, con atrás, pausa y adelante.', 'The cover moves with the BPM, with back, pause and next.'),
    'w_pregunta': ('Pregúntale a Skycloude', 'Ask Skycloude'), 'w_pregunta_d': ('Toca para escribirle una orden, o el micrófono para hablarle.', 'Tap to type a command, or the microphone to talk.'),
    'w_papel': ('Ambiente de la canción', 'Song colors'), 'w_papel_d': ('Los colores de la portada se mueven con lo que suena.', 'The colors of the cover move with what is playing.'),
    'w_vacio': ('Pon una canción y aquí la sigo.', 'Play a song and I will follow it here.'), 'w_hablar': ('Hablar', 'Talk'),
    'w_anterior': ('Anterior', 'Previous'), 'w_pausa_': ('Reproducir o pausar', 'Play or pause'), 'w_siguiente': ('Siguiente', 'Next'),
}
DICE = (('No entra a bancos ni contraseñas, y pregunta antes de comprar, enviar o borrar.', ' Si prendes «Al ritmo», también mueve la pantalla con la música.'),
        ('and it asks before buying, sending or deleting.', ' If you turn on “Move to the beat”, it also moves the screen with the music.'))


def corre(*a, **k):
    r = subprocess.run(a, stdout=subprocess.PIPE, stderr=subprocess.STDOUT, text=True, **k)
    if r.returncode:
        sys.exit(' '.join(a[:3]) + '\n' + r.stdout[-3000:])
    return r.stdout


def lee(p):
    return open(p, encoding='utf-8').read()


def pon(p, s):
    open(p, 'w', encoding='utf-8').write(s)


def cambia(f, a, b, n=1):
    s = lee(D + f)
    assert s.count(a) == n, (f, s.count(a), a[:90])
    pon(D + f, s.replace(a, b))


def arriba(f, firma, codigo):
    """Pone código al principio de un método."""
    s = lee(D + f)
    m = [x for x in re.finditer(r'^\.method[^\n]* ' + re.escape(firma) + '$', s, re.M)]
    assert len(m) == 1, (f, firma, len(m))
    j = s.index('    .prologue\n', m[0].start()) + len('    .prologue\n')
    assert j < s.index('.end method', m[0].start())
    pon(D + f, s[:j] + codigo + '\n' + s[j:])


def al_salir(f, firma, codigo):
    """Pone código justo antes del único return-object de un método. {r} es el registro que devuelve."""
    s = lee(D + f)
    m = [x for x in re.finditer(r'^\.method[^\n]* ' + re.escape(firma) + '$', s, re.M)]
    assert len(m) == 1, (f, firma, len(m))
    i, j = m[0].start(), s.index('.end method', m[0].start())
    r = re.findall(r'    return-object (v\d+)\n', s[i:j])
    assert len(r) == 1, (f, firma, r)
    t = f'    return-object {r[0]}\n'
    k = s.index(t, i)
    pon(D + f, s[:k] + codigo.format(r=r[0]) + '\n' + s[k:])


def orillas(css):
    """«inset» no lo entienden los WebView de antes de 2021: se escribe con top, right, bottom y left."""
    def una(m):
        v, n = [''], 0
        for x in m[2].strip():
            n += (x == '(') - (x == ')')
            if x == ' ' and not n:
                v.append('')
            else:
                v[-1] += x
        v = [x for x in v if x]
        v = [v[0], v[1] if len(v) > 1 else v[0], v[2] if len(v) > 2 else v[0], v[3] if len(v) > 3 else v[1] if len(v) > 1 else v[0]]
        return m[1] + ';'.join(f'{k}:{x}' for k, x in zip(('top', 'right', 'bottom', 'left'), v))
    css = re.sub(r'(?<!-)\bappearance:none', '-webkit-appearance:none;appearance:none', css)
    return re.sub(r'([;{\s"])inset:([^;}"]+)', una, css)


def parches():
    # órdenes nuevas: se prueban antes que las de siempre, y se hacen antes que las de siempre
    arriba('Ordenes.smali', f'una({SO})Lmx/vuelo/tres/Ordenes$Orden;', f'''    invoke-static/range {{p0 .. p0}}, {N}una({SO})Lmx/vuelo/tres/Ordenes$Orden;

    move-result-object v0

    if-eqz v0, :de_siempre

    return-object v0

    :de_siempre''')
    arriba('Servicio.smali', f'una(Lmx/vuelo/tres/Ordenes$Orden;I){SO}', f'''    invoke-static/range {{p0 .. p2}}, {N}hace(Lmx/vuelo/tres/Servicio;Lmx/vuelo/tres/Ordenes$Orden;I){SO}

    move-result-object v0

    if-eqz v0, :de_siempre

    return-object v0

    :de_siempre''')
    s = lee(D + 'Ordenes.smali')
    n = s.count('bloquea|muestra|marca)\\\\b')
    assert n >= 2, n
    pon(D + 'Ordenes.smali', s.replace('bloquea|muestra|marca)\\\\b', 'bloquea|muestra|marca|avisame|recuerdame|calcula|lanza una|tira un)\\\\b'))
    # las rutinas hacen cada paso por el mismo camino que una orden escrita
    s = lee(D + 'Servicio.smali').rstrip('\n')
    pon(D + 'Servicio.smali', s + f'''

.method cumple_({SO}I){SO}
    .registers 4
    .annotation system Ldalvik/annotation/Throws;
        value = {{
            Ljava/lang/Exception;
        }}
    .end annotation

    .prologue
    invoke-direct {{p0, p1, p2}}, Lmx/vuelo/tres/Servicio;->cumplir({SO}I){SO}

    move-result-object v0

    return-object v0
.end method
''')
    # botones delicados: se mira el elemento completo, y sin letras invisibles
    s = lee(D + 'Piloto.smali')
    s, n = re.subn(r'    iget-object (v\d+), (v\d+), Lmx/vuelo/tres/Elem;->nombre:Ljava/lang/String;\n\n    invoke-static \{\1\}, Lmx/vuelo/tres/Reglas;->riesgo\(Ljava/lang/String;\)Ljava/lang/String;',
                   r'    invoke-static {\2}, Lmx/vuelo/tres/Nuevo;->riesgo(Lmx/vuelo/tres/Elem;)Ljava/lang/String;', s)
    assert n == 2, n
    pon(D + 'Piloto.smali', s)
    arriba('Reglas.smali', f'norm({SO}){SO}', f'    invoke-static {{p0}}, {N}visible({SO}){SO}\n\n    move-result-object p0\n')
    # tocar por nombre
    al_salir('Piloto$Paso.smali', f'de({JS})Lmx/vuelo/tres/Piloto$Paso;', f'    invoke-static {{{{{{r}}, p0}}}}, {N}lee(Lmx/vuelo/tres/Piloto$Paso;{JS})Lmx/vuelo/tres/Piloto$Paso;\n\n    move-result-object {{r}}\n')
    al_salir('Herramientas.smali', f'campos(ZZ){JS}', f'    invoke-static {{{{{{r}}}}}}, {N}campos({JS}){JS}\n\n    move-result-object {{r}}\n')
    arriba('Piloto.smali', f'paso(Lmx/vuelo/tres/Piloto$Paso;I){SO}', f'''    invoke-static {{p0, p1, p2}}, {N}nombra(Lmx/vuelo/tres/Piloto;Lmx/vuelo/tres/Piloto$Paso;I){SO}

    move-result-object v0

    if-eqz v0, :por_numero

    return-object v0

    :por_numero''')
    a, b = 'usa solo los n\\u00fameros de la \\u00faltima pantalla.', 'usa solo los n\\u00fameros de la \\u00faltima pantalla, o en con el nombre de lo que quieres tocar; en varios_pasos usa en, y wait con en para esperar a que algo aparezca.'
    n = 0
    for p in glob.glob(D + '*.smali'):
        s = lee(p)
        k = s.count(a) + s.count(a[0].upper() + a[1:])
        if k:
            n += k
            pon(p, s.replace(a, b).replace(a[0].upper() + a[1:], b[0].upper() + b[1:]))
    assert n >= 1, n
    # la flecha con su imagen
    arriba('Dibujo.smali', 'dibuja(Landroid/graphics/Canvas;FIZFFZ)V', '''    invoke-static/range {p1 .. p7}, Lmx/vuelo/tres/Traje;->pinta(Landroid/graphics/Canvas;FIZFFZ)Z

    move-result v0

    if-eqz v0, :la_de_siempre

    return-void

    :la_de_siempre''')
    # la IA también edita videos: una herramienta más, y se contesta antes de mirar la pantalla
    al_salir('Herramientas.smali', 'lista()Lorg/json/JSONArray;', '    invoke-static {{{r}}}, Lmx/vuelo/tres/Director;->lista(Lorg/json/JSONArray;)Lorg/json/JSONArray;\n\n    move-result-object {r}\n')
    arriba('Piloto.smali', f'usar({SO}{JS}Z)Lorg/json/JSONArray;', f'''    invoke-static/range {{p0 .. p3}}, Lmx/vuelo/tres/Director;->usa(Lmx/vuelo/tres/Piloto;{SO}{JS}Z)Lorg/json/JSONArray;

    move-result-object v0

    if-eqz v0, :de_siempre

    return-object v0

    :de_siempre''')
    # con qué IA se piensa, y tiempo de sobra para cuando piensa mucho
    cambia('Servicio.smali', f'    invoke-static {{p0}}, Lmx/vuelo/tres/Cfg;->api(Landroid/content/Context;){SO}\n', f'    invoke-static {{p0}}, Lmx/vuelo/tres/Director;->clave(Landroid/content/Context;){SO}\n')
    cambia('Cerebro.smali', '    const v2, 0x15f90\n', '    const v2, 0x927c0\n')
    # el color propio es el once
    cambia('Principal$Puerta.smali', '    const/16 v2, 0x9\n\n    invoke-static {p2}, Ljava/lang/Integer;->parseInt', '    const/16 v2, 0xa\n\n    invoke-static {p2}, Ljava/lang/Integer;->parseInt')
    s = lee(D + 'Servicio$8.smali')
    s, n = re.subn(r'(const/16 v\d+, )0x9(\n\n    const-string v\d+, "color")', r'\g<1>0xa\2', s)
    assert n == 1, n
    pon(D + 'Servicio$8.smali', s)
    # ajustes nuevos y número de versión
    cambia('Principal$Puerta.smali', '"avion|planear|sonido|habla|vibra|boton|rapido|lejos|visto|cambio"', '"avion|planear|sonido|habla|vibra|boton|rapido|lejos|visto|cambio|musica|mia|ritmo|ritmosolo|ritmov|sinambiente|orillas|sinreal|sinviento|letraauto|siniconos|ritmolupa|sinmarco|sinvisual|visualizq|ligero"')
    # el ritmo, el ambiente y el widget siguen al servicio: se revisan cada vez que algo cambia y se sueltan al apagarlo
    arriba('Servicio.smali', 'cambio()V', '    invoke-static/range {p0 .. p0}, Lmx/vuelo/tres/Ritmo;->mira(Lmx/vuelo/tres/Servicio;)V\n\n    invoke-static/range {p0 .. p0}, Lmx/vuelo/tres/Cartel;->mira(Landroid/content/Context;)V\n\n    invoke-static/range {p0 .. p0}, Lmx/vuelo/tres/Llama;->mira(Landroid/content/Context;)V\n')
    # su nombre: se quita del principio de la orden, y con el teléfono bloqueado lo delicado espera
    arriba('Servicio.smali', f'ordenar({SO}Z)V', f'''    invoke-static/range {{p0 .. p1}}, Lmx/vuelo/tres/Llama;->limpia(Landroid/content/Context;{SO}){SO}

    move-result-object p1

    invoke-static/range {{p0 .. p2}}, Lmx/vuelo/tres/Llama;->espera(Lmx/vuelo/tres/Servicio;{SO}Z)Z

    move-result v0

    if-eqz v0, :ahora_si

    return-void

    :ahora_si''')
    arriba('Voz.smali', 'onCreate(Landroid/os/Bundle;)V', '    invoke-static/range {p0 .. p0}, Lmx/vuelo/tres/Llama;->vista(Landroid/app/Activity;)V\n')
    arriba('Voz.smali', 'oir()V', '    const-wide/16 v0, 0x2710\n\n    invoke-static {v0, v1}, Lmx/vuelo/tres/Llama;->ocupa(J)V\n')
    arriba('Voz.smali', 'onDestroy()V', '    invoke-static {}, Lmx/vuelo/tres/Llama;->suelta()V\n')
    # para que el oído también conteste en voz alta
    for p in glob.glob(D + 'Servicio*.smali'):
        t = lee(p)
        pon(p, re.sub(r'invoke-direct(/range)? (\{[^}]*\}, Lmx/vuelo/tres/Servicio;->hablar\()', r'invoke-virtual\1 \2', t).replace('.method private hablar(', '.method public hablar('))
    # en la tele: la pantalla de la tele, y el botón del control que la persona eligió para hablar
    arriba('Principal.smali', 'onResume()V', '    invoke-static/range {p0 .. p0}, Lmx/vuelo/tres/Tele;->cambia(Landroid/app/Activity;)V\n')
    arriba('Servicio.smali', 'onKeyEvent(Landroid/view/KeyEvent;)Z', '''    invoke-static/range {p0 .. p1}, Lmx/vuelo/tres/Tele;->tecla(Lmx/vuelo/tres/Servicio;Landroid/view/KeyEvent;)Z

    move-result v0

    if-eqz v0, :otra_tecla

    return v0

    :otra_tecla''')
    arriba('Servicio.smali', 'onAccessibilityEvent(Landroid/view/accessibility/AccessibilityEvent;)V', '    invoke-static {p1}, Lmx/vuelo/tres/Baile;->evento(Landroid/view/accessibility/AccessibilityEvent;)V\n')
    arriba('Servicio.smali', 'onDestroy()V', '    invoke-static {}, Lmx/vuelo/tres/Ritmo;->para()V\n')
    cambia('Principal.smali', f'"{VIEJA}"', f'"{VERSION}"')
    cambia('Puente.smali', f'"{VIEJA}"', f'"{VERSION}"')


def pares():
    """Un número de 64 bits ocupa dos lugares. Si el segundo cae encima de un parámetro, Android no abre la clase; la revisión de Java no lo nota."""
    ancho = re.compile(r'(?:const-wide\S*|move-wide\S*|move-result-wide|[ais]get-wide|(?:add|sub|mul|div|rem|and|or|xor|shl|shr|ushr|neg|not)-(?:long|double)\S*|(?:int|float|double|long)-to-(?:long|double))\s+v(\d+)')
    for r, _, fs in os.walk(D):
        for f in fs:
            for m in re.finditer(r'^\.method([^\n]*)\n\s*\.(registers|locals) (\d+)(.*?)^\.end method', lee(os.path.join(r, f)), re.M | re.S):
                q = re.sub(r'\[+(?:L[^;]*;|.)', 'I', m[1][m[1].index('(') + 1:m[1].index(')')]); q = re.sub(r'L[^;]*;', 'I', q)
                n = int(m[3]) - (0 if m[2] == 'locals' else len(q) + len(re.findall('[JD]', q)) + (' static ' not in m[1]))
                malos = [x[0] for x in ancho.finditer(m[4]) if int(x[1]) == n - 1]
                assert not malos, (f, m[1], malos)


def dex(carpeta, salida):
    corre('smali', 'a', '-a', '26', carpeta, '-o', salida)


def probar():
    """Revisa el código ya armado en esta computadora: el verificador de Java en cada clase y las órdenes, cuentas y reglas."""
    json_, aqui = '/usr/share/java/json-android.jar', os.path.join(AQUI, 'pruebas')
    lib = os.path.join(os.environ['DEX2JAR'], 'lib')
    asm = ':'.join(glob.glob(lib + '/asm*.jar'))
    corre('bash', os.path.join(os.environ['DEX2JAR'], 'd2j-dex2jar.sh'), '-f', '-o', T + '/final.jar', T + '/classes.dex')
    os.makedirs(T + '/pr', exist_ok=True)
    corre('javac', '-nowarn', '-cp', asm, '-d', T + '/pr', aqui + '/Arregla.java')
    corre('java', '-cp', T + '/pr:' + asm, 'Arregla', T + '/final.jar', T + '/final49.jar')
    corre('javac', '-nowarn', '-encoding', 'UTF-8', '-cp', ':'.join([T + '/final49.jar', json_, SDK]), '-d', T + '/pr', aqui + '/Prueba.java', *glob.glob(aqui + '/moldes/**/*.java', recursive=True))
    print(corre('java', '-Dstdout.encoding=UTF-8', '-Xverify:all', '-cp', ':'.join([T + '/pr', T + '/final49.jar', json_, SDK]), 'mx.vuelo.tres.Prueba', T + '/final49.jar', os.path.join(RAIZ, 'codigo/pruebas/cuentas.json')).split('\n111')[-1][-600:])


def main():
    shutil.rmtree(T, ignore_errors=True)
    os.makedirs(T)
    with zipfile.ZipFile(BASE) as z:
        z.extract('classes.dex', T)
    corre('baksmali', 'd', T + '/classes.dex', '-o', T + '/sm')
    parches()
    pares()
    # las clases de Java se compilan contra la app ya parchada
    for m in MIAS:
        for p in glob.glob(D + m + '.smali') + glob.glob(D + m + '$*.smali'):
            os.remove(p)
    s2 = T + '/sm_base'
    shutil.copytree(T + '/sm', s2)
    dex(s2, T + '/base.dex')
    corre('bash', os.path.join(os.environ['DEX2JAR'], 'd2j-dex2jar.sh'), '-f', '-o', T + '/base.jar', T + '/base.dex')
    os.makedirs(T + '/cl')
    corre('javac', '-nowarn', '-source', '8', '-target', '8', '-Xlint:-options', '-encoding', 'UTF-8', '-bootclasspath', SDK, '-cp', T + '/base.jar', '-d', T + '/cl', *[os.path.join(AQUI, m + '.java') for m in MIAS])
    corre('dalvik-exchange', '--dex', '--min-sdk-version=24', '--output=' + T + '/mias.dex', T + '/cl')
    corre('baksmali', 'd', T + '/mias.dex', '-o', T + '/mias')
    for p in glob.glob(T + '/mias/mx/vuelo/tres/*.smali'):
        assert not os.path.exists(D + os.path.basename(p)), p
        shutil.copy(p, D)
    dex(T + '/sm', T + '/classes.dex')
    # manifiesto, nombre e interfaz
    corre('apktool', 'd', '-s', '-f', BASE, '-o', T + '/ap')
    M = T + '/ap/AndroidManifest.xml'
    s = lee(M)
    a = '    </application>'
    assert s.count(a) == 1
    pon(M, s.replace(a, '''        <service android:exported="true" android:label="@string/app" android:name="mx.vuelo.tres.Oreja" android:permission="android.permission.BIND_NOTIFICATION_LISTENER_SERVICE">
            <intent-filter>
                <action android:name="android.service.notification.NotificationListenerService"/>
            </intent-filter>
            <meta-data android:name="android.service.notification.default_filter_types" android:value=""/>
            <meta-data android:name="android.service.notification.disabled_filter_types" android:value="conversations|alerting|ongoing|silent"/>
        </service>
        <service android:exported="true" android:label="@string/w_papel" android:name="mx.vuelo.tres.Papel" android:permission="android.permission.BIND_WALLPAPER">
            <intent-filter>
                <action android:name="android.service.wallpaper.WallpaperService"/>
            </intent-filter>
            <meta-data android:name="android.service.wallpaper" android:resource="@xml/papel"/>
        </service>
        <receiver android:exported="true" android:label="@string/w_cartel" android:name="mx.vuelo.tres.Cartel">
            <intent-filter>
                <action android:name="android.appwidget.action.APPWIDGET_UPDATE"/>
            </intent-filter>
            <meta-data android:name="android.appwidget.provider" android:resource="@xml/cartel_info"/>
        </receiver>
        <receiver android:exported="true" android:label="@string/w_pregunta" android:name="mx.vuelo.tres.Pregunta">
            <intent-filter>
                <action android:name="android.appwidget.action.APPWIDGET_UPDATE"/>
            </intent-filter>
            <meta-data android:name="android.appwidget.provider" android:resource="@xml/pregunta_info"/>
        </receiver>
        <activity android:excludeFromRecents="true" android:exported="false" android:name="mx.vuelo.tres.Salto" android:noHistory="true" android:taskAffinity="mx.vuelo.tres.salto" android:theme="@android:style/Theme.NoDisplay"/>
        <activity android:banner="@drawable/banda" android:configChanges="keyboard|keyboardHidden|navigation|orientation|screenLayout|screenSize|smallestScreenSize|uiMode" android:exported="true" android:launchMode="singleTask" android:name="mx.vuelo.tres.Tele" android:screenOrientation="landscape" android:theme="@style/Vuelo">
            <intent-filter>
                <action android:name="android.intent.action.MAIN"/>
                <category android:name="android.intent.category.LEANBACK_LAUNCHER"/>
            </intent-filter>
        </activity>
        <activity android:configChanges="keyboard|keyboardHidden|navigation|orientation|screenLayout|screenSize|smallestScreenSize|uiMode" android:exported="false" android:launchMode="singleTask" android:name="mx.vuelo.tres.Movil" android:screenOrientation="landscape" android:theme="@style/Vuelo"/>
        <service android:exported="false" android:foregroundServiceType="microphone" android:label="@string/app" android:name="mx.vuelo.tres.Guardia"/>
        <receiver android:enabled="true" android:exported="true" android:name="mx.vuelo.tres.Guardia$Arranque">
            <intent-filter>
                <action android:name="android.intent.action.BOOT_COMPLETED"/>
                <action android:name="android.intent.action.MY_PACKAGE_REPLACED"/>
            </intent-filter>
        </receiver>
''' + a).replace('    <uses-permission android:name="android.permission.RECORD_AUDIO"/>\n', '    <uses-permission android:name="android.permission.RECORD_AUDIO"/>\n    <uses-permission android:name="android.permission.MODIFY_AUDIO_SETTINGS"/>\n    <uses-permission android:name="android.permission.VIBRATE"/>\n    <uses-permission android:name="android.permission.POST_NOTIFICATIONS"/>\n    <uses-permission android:name="android.permission.FOREGROUND_SERVICE"/>\n    <uses-permission android:name="android.permission.FOREGROUND_SERVICE_MICROPHONE"/>\n    <uses-permission android:name="android.permission.WAKE_LOCK"/>\n    <uses-permission android:name="android.permission.RECEIVE_BOOT_COMPLETED"/>\n    <uses-permission android:name="android.permission.ACCESS_WIFI_STATE"/>\n    <uses-permission android:name="android.permission.CHANGE_WIFI_MULTICAST_STATE"/>\n    <uses-permission android:name="android.permission.SYSTEM_ALERT_WINDOW"/>\n    <uses-permission android:name="android.permission.CAMERA"/>\n    <uses-feature android:name="android.hardware.camera" android:required="false"/>\n    <uses-feature android:name="android.hardware.camera.autofocus" android:required="false"/>\n    <uses-feature android:name="android.software.leanback" android:required="false"/>\n    <uses-feature android:name="android.hardware.touchscreen" android:required="false"/>\n    <uses-feature android:name="android.hardware.wifi" android:required="false"/>\n    <uses-feature android:name="android.hardware.location" android:required="false"/>\n    <uses-permission android:name="android.permission.WRITE_EXTERNAL_STORAGE" android:maxSdkVersion="28"/>\n'))
    assert lee(M).count('MODIFY_AUDIO_SETTINGS') == 1
    # recursos nuevos, y el permiso de la lupa para mover la pantalla con la música
    for p in glob.glob(os.path.join(AQUI, 'recursos', 'iconos', '*.png')): # el icono nuevo, en el lugar del de siempre
        q = glob.glob(T + '/ap/res/mipmap-xxxhdpi*/' + os.path.basename(p))
        assert len(q) == 1, p
        shutil.copy(p, q[0])
    shutil.copy(os.path.join(AQUI, 'recursos', 'banda.png'), glob.glob(T + '/ap/res/drawable-nodpi*')[0] if glob.glob(T + '/ap/res/drawable-nodpi*') else os.makedirs(T + '/ap/res/drawable-xhdpi', exist_ok=True) or T + '/ap/res/drawable-xhdpi')
    for n in ('oido.bin', 'nombre.bin'): # con lo que reconoce su nombre
        shutil.copy(os.path.join(AQUI, 'recursos', n), T + '/ap/assets/')
    for p in glob.glob(os.path.join(AQUI, 'recursos', '*', '*.xml')):
        q = os.path.join(T, 'ap/res', os.path.basename(os.path.dirname(p)))
        os.makedirs(q, exist_ok=True)
        shutil.copy(p, q)
    X = T + '/ap/res/xml/servicio.xml'
    s = lee(X)
    assert s.count('android:canTakeScreenshot="true"') == 1
    pon(X, s.replace('android:canTakeScreenshot="true"', 'android:canTakeScreenshot="true" android:canControlMagnification="true"').replace('typeWindowsChanged"', 'typeWindowsChanged|typeViewScrolled"'))
    for carpeta, i in (('values', 0), ('values-en', 1)):
        p = T + f'/ap/res/{carpeta}/strings.xml'
        s = lee(p)
        s = s.replace(DICE[i][0], DICE[i][0] + DICE[i][1])
        assert DICE[i][1] in s, p
        pon(p, s.replace('</resources>', ''.join(f'    <string name="{k}">{v[i]}</string>\n' for k, v in PALABRAS.items()) + '</resources>'))
    for p in glob.glob(T + '/ap/res/values*/strings.xml'):
        s = lee(p)
        if 'Skycloude ' + VIEJA in s:
            pon(p, s.replace('Skycloude ' + VIEJA, 'Skycloude ' + VERSION))
    s = lee(T + '/ap/apktool.yml')
    s = re.sub(r"versionCode: '\d+'", f"versionCode: '{CODIGO}'", s)
    s = re.sub(r"versionName: '[^']+'", f"versionName: '{VERSION}'", s)
    pon(T + '/ap/apktool.yml', s)
    shutil.copy(T + '/classes.dex', T + '/ap/classes.dex')
    U = T + '/ap/assets/ui/'
    for p in glob.glob(os.path.join(AQUI, 'interfaz', '*')):
        shutil.copy(p, U)
    pon(U + 'index.html', lee(U + 'index.html').replace('<!--demo-->', ''))
    for p in glob.glob(U + '*.css') + [U + 'index.html']:
        pon(p, orillas(lee(p)))
    corre('apktool', 'b', T + '/ap', '-o', T + '/armado.apk')
    os.makedirs(os.path.dirname(SALIDA), exist_ok=True)
    corre('zipalign', '-f', '-p', '4', T + '/armado.apk', SALIDA)
    print(SALIDA, os.path.getsize(SALIDA))
    if PROBAR:
        probar()
    if PRUEBA:
        # la misma app con otro nombre de paquete: se instala junto a la de siempre, sin tocarla ni ocupar su llave
        s = lee(T + '/ap/apktool.yml')
        assert 'renameManifestPackage: mx.skycloude\n' in s
        pon(T + '/ap/apktool.yml', s.replace('renameManifestPackage: mx.skycloude\n', 'renameManifestPackage: mx.skycloude.prueba\n'))
        for p in glob.glob(T + '/ap/res/values*/strings.xml'):
            pon(p, lee(p).replace('>Skycloude ' + VERSION + '<', '>Skycloude ' + VERSION + ' prueba<'))
        corre('apktool', 'b', T + '/ap', '-o', T + '/armado2.apk')
        p = SALIDA[:-4] + '-prueba.apk'
        corre('zipalign', '-f', '-p', '4', T + '/armado2.apk', p)
        print(p, os.path.getsize(p))


main()
