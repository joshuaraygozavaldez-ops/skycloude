#!/bin/bash
# ¿Se cae el teléfono virtual con la 3.4 o con cualquier página? Así se sabe si la falla es de la app o del emulador.
vivo() { adb shell getprop sys.boot_completed 2>&1 | grep -q 1 && echo "::notice title=$1::sigue vivo" || echo "::error title=$1::se cayó"; }
adb shell am start -W -a android.settings.SETTINGS; sleep 10; vivo ajustes
adb install -g descargas/Skycloude-3.4-Android.apk
adb shell am start -W -n mx.skycloude/mx.vuelo.tres.Principal; sleep 25; vivo "la 3.4"
