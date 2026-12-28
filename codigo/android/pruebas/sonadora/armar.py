#!/usr/bin/env python3
"""Arma la app de música de mentira que usan las pruebas. Uso: python3 armar.py salida.apk"""
import glob, os, shutil, subprocess, sys, tempfile

AQUI = os.path.dirname(os.path.abspath(__file__))
SDK = '/usr/share/java/com.android.android-23.jar'
T = tempfile.mkdtemp()


def corre(*a):
    r = subprocess.run(a, stdout=subprocess.PIPE, stderr=subprocess.STDOUT, text=True)
    if r.returncode:
        sys.exit(' '.join(a[:3]) + '\n' + r.stdout[-2000:])


os.makedirs(T + '/ap/res/values')
corre('javac', '-nowarn', '--release', '8', '-encoding', 'UTF-8', '-cp', SDK, '-d', T + '/c', os.path.join(AQUI, 'Sonadora.java'))
corre('dalvik-exchange', '--dex', '--min-sdk-version=24', '--output=' + T + '/ap/classes.dex', T + '/c')
open(T + '/ap/res/values/strings.xml', 'w').write('<?xml version="1.0" encoding="utf-8"?><resources><string name="n">Sonadora</string></resources>')
open(T + '/ap/AndroidManifest.xml', 'w').write('<?xml version="1.0" encoding="utf-8"?><manifest xmlns:android="http://schemas.android.com/apk/res/android" package="mx.skycloude.sonadora"><application android:label="@string/n"><activity android:name=".Sonadora" android:exported="true"><intent-filter><action android:name="android.intent.action.MAIN"/><category android:name="android.intent.category.LAUNCHER"/></intent-filter></activity></application></manifest>')
open(T + '/ap/apktool.yml', 'w').write("!!brut.androlib.meta.MetaInfo\napkFileName: s.apk\ncompressionType: false\nisFrameworkApk: false\nsdkInfo:\n  minSdkVersion: '24'\n  targetSdkVersion: '29'\nsharedLibrary: false\nsparseResources: false\nusesFramework:\n  ids:\n  - 1\nversionInfo:\n  versionCode: '1'\n  versionName: '1'\n")
corre('apktool', 'b', T + '/ap', '-o', T + '/s.apk')
corre('zipalign', '-f', '4', T + '/s.apk', sys.argv[1])
shutil.rmtree(T)
