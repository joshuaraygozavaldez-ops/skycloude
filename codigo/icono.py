from playwright.sync_api import sync_playwright
import os
# avión: punta arriba a la derecha
P=[(1,0),(0,.5),(.38,.6),(.34,.92),(.5,.72),(.56,1)]
def pts(l,s,ox,oy): return ' '.join(f'{ox+x*s:.2f},{oy+y*s:.2f}' for x,y in l)
def avion(s,ox,oy,mono=False):
    if mono: # silueta con pliegue recortado
        return f'<g fill="#fff"><polygon points="{pts([(1,0),(0,.5),(.36,.585)],s,ox,oy)}"/><polygon points="{pts([(1,0),(.41,.62),(.375,.86),(.47,.72)],s,ox,oy)}"/><polygon points="{pts([(1,0),(.525,.735),(.565,1)],s,ox,oy)}"/></g>'
    return f'''<g stroke-linejoin="round"><polygon points="{pts(P,s,ox,oy)}" fill="#C93A6E" stroke="#2A1250" stroke-opacity=".35" stroke-width="1.6"/>
<polygon points="{pts([(1,0),(0,.5),(.38,.6)],s,ox,oy)}" fill="url(#ala)"/><polygon points="{pts([(1,0),(.38,.6),(.34,.92),(.5,.72)],s,ox,oy)}" fill="#C93A6E"/><polygon points="{pts([(1,0),(.5,.72),(.56,1)],s,ox,oy)}" fill="url(#ala2)"/></g>'''
FORMA='<rect x="24.5" y="63" width="52" height="17.5" rx="8.75"/><circle cx="35" cy="69" r="10.2"/><circle cx="52" cy="60.5" r="13"/><circle cx="66" cy="66.5" r="10.6"/>'
def nube(f,m=''): return f'<g fill="{f}" {m}>{FORMA}</g>'
def arco():
    r=''
    for i,k in enumerate(['#FF6B7A','#FFB454','#FFDD4A','#7FE08A','#5AB0FF']):
        d=i*2.55; r+=f'<path d="M{28.5+d:.2f} 70C{28.5+d:.2f} {43+d*.95:.2f} {44+d*.5:.2f} {33.5+d:.2f} {62} {37+d:.2f}" fill="none" stroke="{k}" stroke-width="2.75"/>'
    return r
DEFS='''<defs><linearGradient id="cielo" x1=".1" y1="0" x2=".85" y2="1"><stop offset="0" stop-color="#1B1246"/><stop offset=".42" stop-color="#4B2DB0"/><stop offset=".78" stop-color="#9A5BF0"/><stop offset="1" stop-color="#FF8CC2"/></linearGradient>
<linearGradient id="ala" x1="1" y1="0" x2="0" y2="1"><stop offset="0" stop-color="#FFF6DC"/><stop offset=".45" stop-color="#FFC46B"/><stop offset="1" stop-color="#FF8A4C"/></linearGradient><linearGradient id="ala2" x1=".8" y1="0" x2=".3" y2="1"><stop offset="0" stop-color="#FFD9A0"/><stop offset="1" stop-color="#FF6B8F"/></linearGradient>
<linearGradient id="nub" gradientUnits="userSpaceOnUse" x1="0" y1="47" x2="0" y2="81"><stop offset="0" stop-color="#FFFFFF"/><stop offset="1" stop-color="#CDBBFF"/></linearGradient></defs>'''
FONDO='<rect width="108" height="108" fill="url(#cielo)"/><path d="M-4 40C20 24 38 46 62 30S98 20 114 30V8H-4z" fill="#4FD8B8" opacity=".16"/><path d="M-4 52C24 36 44 58 70 42S100 34 114 42V22H-4z" fill="#5AB0FF" opacity=".12"/>'+''.join(f'<circle cx="{x}" cy="{y}" r="{r}" fill="#fff" opacity="{o}"/>' for x,y,r,o in[(17,20,.9,.9),(33,13,.6,.7),(52,17,.8,.8),(88,60,.8,.7),(94,24,.6,.8),(14,47,.6,.7),(80,92,.7,.6),(22,92,.6,.5),(97,80,.9,.6)])
FRENTE=arco()+nube('#2A1250','opacity=".25" transform="translate(0 2)"')+nube('url(#nub)')+avion(33,50,20.5)
MONO=nube('#fff')+avion(31,52,20,True)
def svg(b,vb='0 0 108 108'): return f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="{vb}" width="100%" height="100%">{DEFS}{b}</svg>'
# recorte de la parte visible, para los iconos que no son adaptables
RED='<clipPath id="r"><rect x="17" y="16" width="74" height="74" rx="{r}"/></clipPath><g clip-path="url(#r)">'+FONDO+FRENTE+'</g>'
V='17 16 74 74'
SAL=[('icono_fondo',432,svg(FONDO)),('icono_frente',432,svg(FRENTE)),('icono_mono',432,svg(MONO)),('icono',192,svg(RED.replace('{r}','17'),V)),('i1024',1024,svg(RED.replace('{r}','17'),V)),('lleno1024',1024,svg(FONDO+FRENTE,V)),
 ('mac1024',1024,svg('<clipPath id="r"><rect x="17" y="16" width="74" height="74" rx="16.600"/></clipPath>'.replace('600','6')+'<g clip-path="url(#r)">'+FONDO+FRENTE+'</g>','8.2 7.2 91.6 91.6'))]
if __name__=='__main__':
    open('icono.svg','w').write(svg(RED.replace('{r}','17'),V).replace('width="100%" height="100%"','width="512" height="512"'))
    with sync_playwright() as p:
        b=p.chromium.launch(executable_path='/usr/bin/google-chrome',args=['--no-sandbox'])
        for n,t,s in SAL:
            g=b.new_page(viewport={'width':t,'height':t}); g.set_content(f'<body style="margin:0;background:transparent"><div style="width:{t}px;height:{t}px">{s}</div>'); g.screenshot(path=n+'.png',omit_background=True); g.close()
