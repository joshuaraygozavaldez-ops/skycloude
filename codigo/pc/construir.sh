#!/bin/bash
# Construye Skycloude para Windows, macOS y Linux desde Linux o Mac. Necesita Go 1.22 o más nuevo.
set -e
cd "$(dirname "$0")"; rm -rf sal; mkdir -p sal
export CGO_ENABLED=0
# nombre, versión e icono que se ven en las propiedades del .exe (opcional: hace falta binutils-mingw-w64)
if command -v x86_64-w64-mingw32-windres >/dev/null; then (cd recursos && x86_64-w64-mingw32-windres --preprocessor=gcc --preprocessor-arg=-E --preprocessor-arg=-xc-header --preprocessor-arg=-DRC_INVOKED -c 65001 -i skycloude.rc -O coff -o ../rsrc_windows_amd64.syso); fi
GOOS=windows GOARCH=amd64 go build -trimpath -ldflags "-s -w -H=windowsgui" -o sal/Skycloude.exe .
GOOS=darwin GOARCH=amd64 go build -trimpath -ldflags "-s -w" -o sal/mac-intel .
GOOS=darwin GOARCH=arm64 go build -trimpath -ldflags "-s -w" -o sal/mac-arm .
A=sal/Skycloude.app/Contents; mkdir -p $A/MacOS $A/Resources
python3 recursos/universal.py sal/mac-intel sal/mac-arm $A/MacOS/Skycloude; chmod 755 $A/MacOS/Skycloude
cp recursos/Info.plist $A/; cp recursos/skycloude.icns $A/Resources/; rm sal/mac-*
# firma local (ad hoc): sin ella, las Mac con Apple Silicon no abren el programa
if [ -n "$RCODESIGN" ]; then "$RCODESIGN" sign sal/Skycloude.app; elif command -v codesign >/dev/null; then codesign -s - -f sal/Skycloude.app; fi
GOOS=linux GOARCH=amd64 go build -trimpath -ldflags "-s -w" -o sal/linux-amd64 .
GOOS=linux GOARCH=arm64 go build -trimpath -ldflags "-s -w" -o sal/linux-arm64 .
ls -l sal
