#!/usr/bin/env python3
"""Pone en la página la misma interfaz de la app de Android: copia lo compartido a web/ y arma demo/index.html."""
import os, re, shutil
R = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
I, W, D = (os.path.join(R, *p) for p in (('codigo', 'android', 'interfaz'), ('web',), ('demo',)))
PROPIOS = {'app.js', 'mas.js', 'telefono.css'}
s = open(I + '/index.html', encoding='utf-8').read()
usa = re.findall(r'(?:src|href)="([\w-]+\.(?:js|css))"', s)
s = re.sub(r'<meta http-equiv="Content-Security-Policy"[^>]*>', '', s, count=1)
s = re.sub(r'<title>[^<]*</title>', '<title>Demo de Skycloude</title><meta name="robots" content="noindex"><link rel="icon" href="../web/favicon.png">', s, count=1)
s = s.replace('<!--demo--><script src="viejo.js"></script>', '<script src="../web/red.js"></script><script src="demo.js"></script>').replace('<script src="admin.js"></script>', '')
for f in usa:
    if f in PROPIOS:
        shutil.copy(f'{I}/{f}', D)
    elif f not in ('viejo.js', 'admin.js'):
        s = s.replace(f'"{f}"', f'"../web/{f}"')
        shutil.copy(f'{I}/{f}', W)
open(D + '/index.html', 'w', encoding='utf-8').write(s)
