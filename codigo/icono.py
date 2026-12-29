#!/usr/bin/env python3
"""El icono de Skycloude: una flecha doblada y tres rayas de velocidad. Deja todos los tamaños en su lugar.
Uso: python3 codigo/icono.py [--web]   (necesita playwright y Chrome)"""
import os, sys
from playwright.sync_api import sync_playwright
R = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
# todo va sobre el mismo eje, de abajo a la izquierda hacia arriba a la derecha, en una cuadrícula de 108
ALA, DOBLEZ = 'M73.500 34.500 37 49.800 52.900 55.100z', 'M73.500 34.500 52.900 55.100 58.200 71z'
RAYAS = 'M47 61 34.800 73.200M39.700 56.400 32.600 63.500M51.600 68.300 44.500 75.400'


def figura(blanco='#FFFFFF', tono='#A48BFF', opaco=1):
    return (f'<g transform="translate(1 -.4)" stroke-linejoin="round" stroke-linecap="round"><path d="{DOBLEZ}" fill="{tono}" stroke="{tono}" stroke-width="2.600" opacity="{opaco}"/>'
            f'<path d="{ALA}" fill="{blanco}" stroke="{blanco}" stroke-width="2.600"/><path d="{RAYAS}" fill="none" stroke="{tono}" stroke-width="4.200" opacity="{opaco}"/></g>')


DEFS = '<defs><radialGradient id="f" cx=".56" cy=".42" r=".75"><stop offset="0" stop-color="#2B1C5C"/><stop offset="1" stop-color="#150D2E"/></radialGradient></defs>'
FONDO = '<rect width="108" height="108" fill="url(#f)"/>'


def svg(dentro, caja='0 0 108 108', redondo=0):
    x, y, w, h = map(float, caja.split())
    if redondo:
        dentro = f'<clipPath id="r"><rect x="{x}" y="{y}" width="{w}" height="{h}" rx="{redondo}"/></clipPath><g clip-path="url(#r)">{dentro}</g>'
    return f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="{caja}">{DEFS}{dentro}</svg>'


V = '17 17 74 74'  # lo que se ve cuando el teléfono recorta el icono
A, W = os.path.join(R, 'codigo/android/recursos/iconos/'), os.path.join(R, 'web/')
SAL = [(A + 'icono_fondo.png', 432, svg(FONDO)), (A + 'icono_frente.png', 432, svg(figura())), (A + 'icono_mono.png', 432, svg(figura(tono='#FFFFFF', opaco=.72))), (A + 'icono.png', 192, svg(FONDO + figura(), V, 17))]
if '--web' in sys.argv:
    SAL += [(W + 'icono-512.png', 512, svg(FONDO + figura(), V, 17)), (W + 'icono-192.png', 192, svg(FONDO + figura(), V, 17)), (W + 'apple-touch-icon.png', 180, svg(FONDO + figura(), V)), (W + 'favicon.png', 64, svg(FONDO + figura(), V, 17))]
    open(W + 'icono.svg', 'w').write(svg(FONDO + figura(), V, 17))
if '--muestra' in sys.argv:
    SAL += [(sys.argv[-1], 1024, svg(FONDO + figura(), V, 17))]
if __name__ == '__main__':
    with sync_playwright() as p:
        b = p.chromium.launch(executable_path='/usr/bin/google-chrome', args=['--no-sandbox'])
        for n, t, s in SAL:
            os.makedirs(os.path.dirname(n), exist_ok=True)
            g = b.new_page(viewport={'width': t, 'height': t})
            g.set_content(f'<style>svg{{width:{t}px;height:{t}px;display:block}}</style><body style="margin:0;background:transparent">{s}')
            g.screenshot(path=n, omit_background=True)
            g.close()
        b.close()
