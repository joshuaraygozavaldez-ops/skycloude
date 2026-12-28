#!/bin/bash
# ¿Se cae el teléfono virtual con la 3.4? Así se sabe si una falla es de la versión nueva o del emulador.
vivo() { adb shell getprop sys.boot_completed 2>&1 | grep -q 1 && echo "::notice title=$1::sigue vivo" || echo "::error title=$1::se cayó"; }
S=mx.skycloude/mx.vuelo.tres.Servicio
adb root; sleep 4; adb wait-for-device
adb install -g descargas/Skycloude-3.4-Android.apk
adb shell am start -W -n mx.skycloude/mx.vuelo.tres.Principal; sleep 20; vivo "3.4 abierta"
adb shell "settings put secure enabled_accessibility_services $S; settings put secure accessibility_enabled 1"; sleep 20; vivo "3.4 con permiso"
adb shell "am force-stop mx.skycloude; settings put secure enabled_accessibility_services none; settings put secure enabled_accessibility_services $S"; sleep 5; adb shell am start -W -n mx.skycloude/mx.vuelo.tres.Principal; sleep 30; vivo "3.4 abierta con permiso"
adb shell uiautomator dump /sdcard/v.xml; sleep 5; vivo "3.4 leída"
