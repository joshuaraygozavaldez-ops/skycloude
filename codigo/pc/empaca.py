"""Mete lo que deja construir.sh en los .zip que se descargan. Uso: python3 codigo/pc/empaca.py VERSION ANTERIOR
Los LEEME y las licencias salen del .zip anterior, con la versión nueva."""
import os, sys, time, zipfile
V, X = sys.argv[1:3]; R = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', '..'); D, S, T = os.path.join(R, 'descargas'), os.path.join(R, 'codigo/pc/sal'), time.localtime()[:6]


def pone(z, n, b, m, carpeta=False):
    i = zipfile.ZipInfo(n + ('/' if carpeta else ''), T); i.create_system = 3
    i.external_attr = ((0o40000 if carpeta else 0o100000) | m) << 16 | (16 if carpeta else 0)
    i.compress_type = zipfile.ZIP_STORED if carpeta else zipfile.ZIP_DEFLATED
    z.writestr(i, b, compresslevel=9)


for so in ('Windows', 'Mac'):
    viejo = zipfile.ZipFile(f'{D}/Skycloude-{X}-{so}.zip')
    with zipfile.ZipFile(f'{D}/Skycloude-{V}-{so}.zip', 'w') as z:
        if so == 'Windows':
            pone(z, 'Skycloude.exe', open(S + '/Skycloude.exe', 'rb').read(), 0o755)
        else:
            for r, ds, fs in os.walk(S + '/Skycloude.app'):
                ds.sort(); q = os.path.relpath(r, S); pone(z, q, b'', 0o755, True)
                for f in sorted(fs): pone(z, f'{q}/{f}', open(f'{r}/{f}', 'rb').read(), 0o755 if r.endswith('MacOS') else 0o644)
        for n in ('LEEME.txt', 'LICENCIAS.txt'): pone(z, n, viejo.read(n).replace(X.encode(), V.encode()), 0o644)
