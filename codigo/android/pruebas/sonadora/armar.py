#!/usr/bin/env python3
"""Arma las dos apps chiquitas que usan las pruebas: una de música, de mentira, y una que lee los textos de la pantalla.
Van separadas porque Android cierra la app que se usa para leer. Uso: python3 armar.py sonadora.apk lee.apk"""
import glob, os, shutil, subprocess, sys, tempfile

AQUI = os.path.dirname(os.path.abspath(__file__))
SDK = '/usr/share/java/com.android.android-23.jar'
A = 'xmlns:android="http://schemas.android.com/apk/res/android" package="mx.skycloude.%s"'
APPS = {
    'sonadora': '<application android:label="@string/n"><activity android:name="mx.skycloude.sonadora.Sonadora" android:exported="true"><intent-filter><action android:name="android.intent.action.MAIN"/><category android:name="android.intent.category.LAUNCHER"/></intent-filter></activity><activity android:name="mx.skycloude.sonadora.Muestra" android:exported="true"/></application>',
    'lee': '<instrumentation android:name="mx.skycloude.sonadora.Lee" android:targetPackage="mx.skycloude.lee"/><application android:label="@string/n"/>',
}


def corre(*a):
    r = subprocess.run(a, stdout=subprocess.PIPE, stderr=subprocess.STDOUT, text=True)
    if r.returncode:
        sys.exit(' '.join(a[:3]) + '\n' + r.stdout[-2000:])


T = tempfile.mkdtemp()
os.makedirs(T + '/c')
corre('javac', '-nowarn', '--release', '8', '-encoding', 'UTF-8', '-cp', SDK, '-d', T + '/c', *glob.glob(os.path.join(AQUI, '*.java')))
corre('dalvik-exchange', '--dex', '--min-sdk-version=24', '--output=' + T + '/classes.dex', T + '/c')
for (n, app), salida in zip(APPS.items(), sys.argv[1:3]):
    D = T + '/' + n
    os.makedirs(D + '/res/values')
    shutil.copy(T + '/classes.dex', D)
    open(D + '/res/values/strings.xml', 'w').write(f'<?xml version="1.0" encoding="utf-8"?><resources><string name="n">{n.capitalize()}</string></resources>')
    open(D + '/AndroidManifest.xml', 'w').write('<?xml version="1.0" encoding="utf-8"?><manifest ' + A % n + '>' + app + '</manifest>')
    open(D + '/apktool.yml', 'w').write("!!brut.androlib.meta.MetaInfo\napkFileName: s.apk\ncompressionType: false\nisFrameworkApk: false\nsdkInfo:\n  minSdkVersion: '24'\n  targetSdkVersion: '29'\nsharedLibrary: false\nsparseResources: false\nusesFramework:\n  ids:\n  - 1\nversionInfo:\n  versionCode: '1'\n  versionName: '1'\n")
    corre('apktool', 'b', D, '-o', D + '.apk')
    corre('zipalign', '-f', '4', D + '.apk', salida)
shutil.rmtree(T)
