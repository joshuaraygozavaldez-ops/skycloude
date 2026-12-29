#!/bin/bash
# Instala la versión anterior, la usa y pone la nueva encima: tiene que aceptarla, conservar los ajustes y abrir.
# Uso: encima.sh vieja.apk nueva.apk
P=mx.skycloude; F=0
di() { [ "$1" = 0 ] && echo "::notice title=Bien: $2::$3" || { echo "::error title=MAL: $2::$3"; F=1; }; }
adb root; sleep 4; adb wait-for-device
adb install -g "$1"; adb shell am force-stop $P
adb shell "mkdir -p /data/data/$P/shared_prefs"; printf '<?xml version="1.0" encoding="utf-8" standalone="yes" ?>\n<map><string name="idioma">es</string><boolean name="contar" value="false" /><boolean name="visto" value="true" /><int name="color" value="4" /></map>\n' > cfg.xml
adb push cfg.xml /data/data/$P/shared_prefs/cfg.xml; U=$(adb shell stat -c %u /data/data/$P | tr -d '\r'); adb shell "chown -R $U:$U /data/data/$P/shared_prefs; restorecon -R /data/data/$P"
R=$(adb install -r "$2" 2>&1); echo "$R" | grep -q Success; di $? "se instala encima de la anterior" "$(echo "$R" | tail -1)"
V=$(adb shell dumpsys package $P | grep -m1 versionName | tr -d ' \r'); [ "$V" = "versionName=3.6.20.1" ]; di $? "queda en la 3.6.20.1" "$V"
adb logcat -c; adb shell am start -W -n $P/mx.vuelo.tres.Principal; sleep 12
adb shell cat /data/data/$P/shared_prefs/cfg.xml | grep -q 'name="color" value="4"'; di $? "conserva los ajustes" "color 4"
adb shell pidof $P >/dev/null; di $? "abre" "$(adb shell pidof $P)"
! adb logcat -d | grep -E "FATAL EXCEPTION|VerifyError" ; di $? "no se cierra" "sin fallas"
exit $F
