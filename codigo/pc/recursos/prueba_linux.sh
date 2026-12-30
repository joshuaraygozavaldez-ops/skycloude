#!/bin/bash
# Prueba Skycloude en un escritorio de Linux virtual: Xvfb, openbox, D-Bus, accesibilidad y llavero.
set -e; cd "$(dirname "$0")/.."; export SKYCLOUDE_ESCRITORIO=$(mktemp -d) XDG_DATA_HOME=$(mktemp -d) HOME=$(mktemp -d) NO_AT_BRIDGE=0 GOCACHE=${GOCACHE:-/tmp/gocache} GOPATH=${GOPATH:-$(go env GOPATH)} LANG=C.UTF-8 XDG_RUNTIME_DIR=$(mktemp -d)
mkdir -p "$XDG_DATA_HOME/applications"; printf '[Desktop Entry]\nType=Application\nName=Test editor\nName[es]=Editor de prueba\nExec=touch "%s/abierto" %%U\n' "$SKYCLOUDE_ESCRITORIO" > "$XDG_DATA_HOME/applications/prueba.desktop"
go test -c -o "$SKYCLOUDE_ESCRITORIO/t" . ; unset WAYLAND_DISPLAY; export XDG_SESSION_TYPE=x11
xvfb-run -a -s "-screen 0 1280x800x24" dbus-run-session -- bash -c 'openbox & sleep 1; eval $(echo -n clave | gnome-keyring-daemon --unlock --components=secrets 2>/dev/null) ; sleep 1; "$SKYCLOUDE_ESCRITORIO/t" -test.v'
