"""Arma los paquetes de Linux con lo que deja construir.sh: un .deb (Ubuntu, Debian, Mint) y un .tar.gz con instalador para los demás.
Uso: python3 codigo/pc/empaca_linux.py VERSION. Necesita Pillow para los iconos."""
import gzip, io, os, sys, tarfile, time
from PIL import Image
V = sys.argv[1]; A = os.path.dirname(os.path.abspath(__file__)); R = os.path.join(A, '..', '..'); D = os.path.join(R, 'descargas'); YA = int(os.environ.get('SOURCE_DATE_EPOCH', time.time())); W = 'https://joshuaraygozavaldez-ops.github.io/skycloude/'
DESK = '[Desktop Entry]\nType=Application\nName=Skycloude\nComment=Control your computer with your voice and Claude\nComment[es]=Maneja tu computadora con tu voz y Claude\nExec={}\nIcon=skycloude\nTerminal=false\nCategories=Utility;\nStartupWMClass=Skycloude\nKeywords=claude;ai;voice;ia;voz;\n'
LEE = f'''SKYCLOUDE {V}
Creado por JOSHUARAY432 (@djjshf46)
{W}

ESPAÑOL
Ubuntu, Debian o Mint: abre el archivo .deb, o en una terminal:  sudo apt install ./Skycloude-{V}-Linux-amd64.deb
Otros Linux: descomprime el .tar.gz y corre ./instalar.sh (no pide contraseña: se instala solo para ti).
Para que mueva el mouse y vea la pantalla, entra con «Xorg»: en la pantalla de entrada, toca el engrane y elígelo.
Con Wayland sirven la música, el volumen, abrir apps y el panel, pero Linux no deja mover el mouse.
Para frenarlo, mueve el mouse. Mientras trabaja, la IA que elijas recibe el texto y las capturas de tu pantalla.
Para saber cuánta gente usa Skycloude, cada aparato suma uno a un contador público, Abacus, sin tu nombre. Lo apagas en «En vivo».

ENGLISH
Ubuntu, Debian or Mint: open the .deb file, or in a terminal:  sudo apt install ./Skycloude-{V}-Linux-amd64.deb
Other Linux: extract the .tar.gz and run ./instalar.sh (no password needed: it installs only for you).
To let it move the mouse and see the screen, sign in with "Xorg": on the login screen, click the gear and pick it.
On Wayland, music, volume, opening apps and the panel work, but Linux won't let it move the mouse.
To stop it, move your mouse. While it works, the AI you choose receives the text and screenshots of your screen.
To know how many people use Skycloude, each device adds one to a public counter, Abacus, without your name. Turn it off in "Live".
'''
INST = '''#!/bin/sh
# Instala Skycloude solo para ti, sin contraseña. / Installs Skycloude just for you, no password.
set -e
cd "$(dirname "$0")"; D="${XDG_DATA_HOME:-$HOME/.local/share}"; mkdir -p "$D/skycloude" "$D/applications" "$HOME/.local/bin"
cp skycloude "$D/skycloude/skycloude.nuevo" && chmod 755 "$D/skycloude/skycloude.nuevo" && mv -f "$D/skycloude/skycloude.nuevo" "$D/skycloude/skycloude"
for t in 48 128 256; do mkdir -p "$D/icons/hicolor/${t}x$t/apps"; cp "iconos/$t.png" "$D/icons/hicolor/${t}x$t/apps/skycloude.png"; done
sed "s|^Exec=.*|Exec=\\"$D/skycloude/skycloude\\"|" skycloude.desktop > "$D/applications/skycloude.desktop"
ln -sf "$D/skycloude/skycloude" "$HOME/.local/bin/skycloude"
command -v update-desktop-database >/dev/null && update-desktop-database "$D/applications" 2>/dev/null || true
echo "Listo. Búscalo como Skycloude en tu menú. / Done. Find Skycloude in your menu."
'''
ico = Image.open(os.path.join(R, 'codigo/android/recursos/iconos/icono.png')).convert('RGBA')
def png(t): b = io.BytesIO(); ico.resize((t, t), Image.LANCZOS).save(b, 'PNG', optimize=True); return b.getvalue()
ICO = {t: png(t) for t in (48, 128, 256)}
lic = open(os.path.join(R, 'LICENCIAS.md'), 'rb').read() + b'\n\n' + open(os.path.join(R, 'LICENSE'), 'rb').read()


def tar(fs, raiz=''):
    b = io.BytesIO(); hechos = set()
    with gzip.GzipFile(fileobj=b, mode='wb', mtime=YA) as z, tarfile.open(fileobj=z, mode='w', format=tarfile.GNU_FORMAT) as t:
        for n, (c, m) in fs.items():
            p = n.split('/')[:-1]
            for i in range(1, len(p) + 1):
                d = raiz + '/'.join(p[:i])
                if d not in hechos: hechos.add(d); i_ = tarfile.TarInfo(d); i_.type, i_.mode, i_.mtime, i_.uname, i_.gname = tarfile.DIRTYPE, 0o755, YA, 'root', 'root'; t.addfile(i_)
            q = tarfile.TarInfo(raiz + n); q.size, q.mode, q.mtime, q.uname, q.gname = len(c), m, YA, 'root', 'root'; t.addfile(q, io.BytesIO(c))
    return b.getvalue()


def ar(ps):
    o = b'!<arch>\n'
    for n, c in ps: o += f'{n:<16}{YA:<12}{0:<6}{0:<6}{100644:<8}{len(c):<10}`\n'.encode() + c + b'\n' * (len(c) % 2)
    return o


for arq in ('amd64', 'arm64'):
    prog = open(f'{A}/sal/linux-{arq}', 'rb').read()
    fs = {'usr/bin/skycloude': (prog, 0o755), 'usr/share/applications/skycloude.desktop': (DESK.format('skycloude').encode(), 0o644), 'usr/share/doc/skycloude/copyright': (lic, 0o644), 'usr/share/doc/skycloude/LEEME.txt': (LEE.encode(), 0o644), **{f'usr/share/icons/hicolor/{t}x{t}/apps/skycloude.png': (b, 0o644) for t, b in ICO.items()}}
    con = f'Package: skycloude\nVersion: {V}\nArchitecture: {arq}\nMaintainer: JOSHUARAY432 <346246627+joshuaraygozavaldez-ops@users.noreply.github.com>\nInstalled-Size: {sum(len(c) for c, _ in fs.values()) // 1024 + 40}\nDepends: xdg-utils\nRecommends: zenity | kdialog, pulseaudio-utils | wireplumber | alsa-utils, at-spi2-core, gnome-keyring | kwalletmanager | keepassxc\nSection: utils\nPriority: optional\nHomepage: {W}\nDescription: Control your computer with your voice and Claude\n Skycloude opens apps, plays music, clicks and types for you.\n'
    f = f'{D}/Skycloude-{V}-Linux-{arq}.deb'; open(f, 'wb').write(ar([('debian-binary', b'2.0\n'), ('control.tar.gz', tar({'control': (con.encode(), 0o644)}, './')), ('data.tar.gz', tar(fs, './'))])); print(f, os.path.getsize(f))
    f = f'{D}/Skycloude-{V}-Linux-{arq}.tar.gz'; open(f, 'wb').write(tar({'skycloude': (prog, 0o755), 'instalar.sh': (INST.encode(), 0o755), 'skycloude.desktop': (DESK.format('skycloude').encode(), 0o644), 'LEEME.txt': (LEE.encode(), 0o644), 'LICENCIAS.txt': (lic, 0o644), **{f'iconos/{t}.png': (b, 0o644) for t, b in ICO.items()}}, f'Skycloude-{V}/')); print(f, os.path.getsize(f))
