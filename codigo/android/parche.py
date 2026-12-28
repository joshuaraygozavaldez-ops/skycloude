import re
D='sm/mx/vuelo/tres/'
def ed(f,a,b,n=1):
    p=D+f; s=open(p,encoding='utf8').read(); assert s.count(a)==n,(f,s.count(a),a[:60]); open(p,'w',encoding='utf8').write(s.replace(a,b))
M='Lmx/vuelo/tres/Motor;->'; SO='Ljava/lang/String;'
# IA: OpenAI y Gemini
p=D+'Cerebro.smali'; s=open(p,encoding='utf8').read()
a='.method static pedir('; i=s.index(a); j=s.index('    .prologue\n',i)+len('    .prologue\n')
s=s[:j]+f'''    invoke-static {{p0, p1, p2, p3}}, {M}pedir({SO}Lorg/json/JSONObject;Lmx/vuelo/tres/Piloto;I){SO}

    move-result-object v0

    if-eqz v0, :otra_ia

    return-object v0

    :otra_ia
'''+s[j:]
t='    sput-object v0, Lmx/vuelo/tres/Cerebro;->MODELOS:[[Ljava/lang/String;'
assert s.count(t)==1
s=s.replace(t,f'    invoke-static {{}}, {M}modelos()[[{SO}\n\n    move-result-object v0\n\n'+t)
m=re.search(r'    const-string v7, "Manejas el[^\n]*\n',s); s=s[:m.end()]+f'\n    invoke-static {{v7}}, {M}sistema({SO}){SO}\n\n    move-result-object v7\n'+s[m.end():]
open(p,'w',encoding='utf8').write(s)
# claves
P='Principal$Puerta.smali'
ed(P,'"sk-ant-[\\\\w-]{20,}"','"'+r"sk-ant-[\\w-]{20,}|sk-(?!ant-)[\\w-]{20,}|(AIza|AQ\\.)[\\w.-]{20,}"+'"')
ed(P,'Eso no parece una clave de API de Claude (empieza con sk-ant-).','Eso no parece una clave de API de Claude, OpenAI o Gemini.')
g='''    invoke-static {v1, v0}, Lmx/vuelo/tres/Cfg;->guardarApi(Landroid/content/Context;Ljava/lang/String;)Z

    move-result v1
'''
ed(P,g,g+f'''
    if-eqz v1, :sin_guardar

    iget-object v2, p0, Lmx/vuelo/tres/Principal$Puerta;->this$0:Lmx/vuelo/tres/Principal;

    invoke-static {{v2, v0}}, {M}guardada(Landroid/content/Context;{SO})V

    :sin_guardar
''')
# ajustes nuevos y diez colores
ed(P,'''    const-string v1, "modelo"

    invoke-virtual {p1, v1}, Ljava/lang/String;->equals(Ljava/lang/Object;)Z
''',f'    invoke-static {{p1}}, {M}texto({SO})Z\n')
ed(P,'    const/4 v2, 0x4\n\n    invoke-static {p2}, Ljava/lang/Integer;->parseInt','    const/16 v2, 0x9\n\n    invoke-static {p2}, Ljava/lang/Integer;->parseInt')
p=D+'Servicio$8.smali'; s=open(p,encoding='utf8').read(); n=0
def f(m):
    global n; n+=1; return m[0].replace('const/4','const/16').replace('0x4','0x9')
s=re.sub(r'const/4 v\d+, 0x4\n\n    const-string v\d+, "color"',f,s); assert n==1,n; open(p,'w',encoding='utf8').write(s)
for c in('COLOR','SOMBRA','BRILLO'):
    t=f'    sput-object v0, Lmx/vuelo/tres/Dibujo;->{c}:[I'
    ed('Dibujo.smali',t,f'    sget-object v0, {M}{c}:[I\n\n'+t)
ed('Principal.smali','const-string v7, "3.0"','const-string v7, "3.4"')
ed('Principal.smali','    :goto_20d\n    return-object v5',f'    :goto_20d\n    invoke-static {{p0, v5}}, {M}extra(Landroid/content/Context;Lorg/json/JSONObject;)Lorg/json/JSONObject;\n\n    move-result-object v5\n\n    return-object v5')
# el boton de TikTok usa la misma puerta que el de los conectores
ed(P,'''    const-string v0, "conectores"

    invoke-virtual {p1, v0}, Ljava/lang/String;->equals(Ljava/lang/Object;)Z

    move-result v0
''',f'''    invoke-static {{p1}}, {M}enlace({SO}){SO}

    move-result-object v0
''')
ed(P,'    const-string v3, "https://claude.ai/customize/connectors"\n',f'    invoke-static {{p1}}, {M}enlace({SO}){SO}\n\n    move-result-object v3\n')
import shutil,glob
MIAS=[p.split('/')[-1] for p in glob.glob('smm/mx/vuelo/tres/*.smali')]
for n in MIAS: shutil.copy('smm/mx/vuelo/tres/'+n,D+n)
# nombre nuevo
import glob
for p in glob.glob(D+'*.smali'):
    if p.split('/')[-1] in MIAS: continue
    s=open(p,encoding='utf8').read()
    f=lambda m: re.sub(r'\bVuelo( 3)?\b','Skycloude',m[0])
    t=re.sub(r'(?:const-string(?:/jumbo)? v\d+, |:Ljava/lang/String; = )".*"',f,s)
    if t!=s: open(p,'w',encoding='utf8').write(t)
ed('Ordenes.smali','hola)[, ]+)?vuelo[,:. ]+','hola)[, ]+)?(?:vuelo|sky ?cloude?|sky ?claude)[,:. ]+')
ed('Ordenes.smali','hey|oye|vuelo"','hey|oye|vuelo|sky ?cloude?|sky ?claude"')
# identidad propia: la IA no puede tocar Skycloude, igual que no podia tocar Vuelo
p=D+'Reglas.smali'; s=open(p,encoding='utf8').read()
a='.method static reservada(Ljava/lang/String;)Z'; assert s.count(a)==1
i=s.index(a); j=s.index('    .prologue\n',i)+len('    .prologue\n')
s=s[:j]+f'''    invoke-static {{p0}}, {M}propia({SO})Z

    move-result v0

    if-eqz v0, :no_propia

    return v0

    :no_propia
'''+s[j:]
open(p,'w',encoding='utf8').write(s)
ed('Puente.smali','"3.0"','"3.4"')
# ---------- idioma: cada mensaje se traduce justo antes de mostrarse
I='Lmx/vuelo/tres/Idioma;->'; CTX='Landroid/content/Context;'
def arriba(f,metodo,codigo):
    p=D+f; s=open(p,encoding='utf8').read(); i=[m.start() for m in re.finditer(r'^\.method(?: [^\n]*)?'+re.escape(metodo),s,re.M)]; assert len(i)==1,(f,metodo,len(i))
    j=s.index('    .prologue\n',i[0])+len('    .prologue\n'); assert j<s.index('.end method',i[0]); open(p,'w',encoding='utf8').write(s[:j]+codigo+'\n'+s[j:])
T_CTX=lambda r='p1': f'    invoke-static/range {{p0 .. {r}}}, {I}t({CTX}{SO}){SO}\n\n    move-result-object {r}\n'
for f,m in(('Servicio.smali',' nota('+SO+SO+')V'),('Servicio.smali',' decir('+SO+'Z)V'),('Servicio.smali',' hablar('+SO+')V'),('Servicio.smali',' texto('+SO),('Principal.smali',' nota_('+SO+')V')): arriba(f,m,T_CTX())
V_=lambda r: f'    invoke-static/range {{{r} .. {r}}}, {I}v({SO}){SO}\n\n    move-result-object {r}\n'
arriba('Principal.smali',' res(Z'+SO+')',V_('p1'))
arriba('Herramientas.smali',' h('+SO+SO+SO,V_('p1'))
arriba('Servicio.smali',' abrirUrl('+SO+SO+')Z',f'    invoke-static/range {{p0 .. p1}}, {I}url({CTX}{SO}){SO}\n\n    move-result-object p1\n')
arriba('Servicio.smali',' armarCapa()V',f'    invoke-static/range {{p0 .. p0}}, {I}en({CTX})Z\n')
arriba('Mosaico.smali',' pinta()V',f'    invoke-static/range {{p0 .. p0}}, {I}en({CTX})Z\n')
arriba('Servicio.smali',' decirVoz('+SO+')V',f'    iget-object v0, p0, Lmx/vuelo/tres/Servicio;->tts:Landroid/speech/tts/TextToSpeech;\n\n    invoke-static {{v0, p0}}, {I}tono(Landroid/speech/tts/TextToSpeech;{CTX})V\n')
VISTA=lambda c,r: f'    invoke-virtual {{p0}}, Lmx/vuelo/tres/{c};->getContext(){CTX}\n\n    move-result-object v0\n\n'+''.join(f'    invoke-static {{v0, {q}}}, {I}t({CTX}{SO}){SO}\n\n    move-result-object {q}\n\n' for q in r)
arriba('CapaView.smali',' decir('+SO+'Z)V',VISTA('CapaView',['p1']))
arriba('OidoView.smali',' poner('+SO+SO+')V',VISTA('OidoView',['p1','p2']))
def tras(f,literal,n=1):
    p=D+f; s=open(p,encoding='utf8').read(); L=literal.encode('ascii','backslashreplace').decode().replace('\\xbf','\\u00bf').replace('\\xe9','\\u00e9').replace('\\xf3','\\u00f3')
    k=[0]
    def g(m): k[0]+=1; return m[0]+'\n'+V_(m[1])
    s=re.sub(r'    const-string (v\d+), "'+re.escape(L)+r'"\n',g,s); assert k[0]==n,(f,literal,k[0]); open(p,'w',encoding='utf8').write(s)
tras('OidoView.smali','Toca arriba para cancelar'); tras('Voz.smali','¿A dónde volamos?'); tras('Servicio.smali','\\n\\n(Hazlo en mi teléfono con Skycloude.)')
tras('Mosaico.smali','Skycloude en el aire')
ed('BotonView.smali','    invoke-virtual {p0, v0}, Lmx/vuelo/tres/BotonView;->setContentDescription(Ljava/lang/CharSequence;)V',f'    invoke-static {{v0}}, {I}v({SO}){SO}\n\n    move-result-object v0\n\n    invoke-virtual {{p0, v0}}, Lmx/vuelo/tres/BotonView;->setContentDescription(Ljava/lang/CharSequence;)V')
ed('Voz.smali','    const-string v2, "es-MX"\n',f'    invoke-static/range {{p0 .. p0}}, {I}oido({CTX}){SO}\n\n    move-result-object v2\n')
arriba('Ordenes.smali',' leer('+SO+')Ljava/util/List;',f'    invoke-static {{p0}}, Lmx/vuelo/tres/Ingles;->leer({SO})Ljava/util/List;\n\n    move-result-object v0\n\n    if-eqz v0, :en_espanol\n\n    return-object v0\n\n    :en_espanol\n')
# ---------- estelas de verdad en la flecha flotante
E='Lmx/vuelo/tres/Estela;->'; CV='Lmx/vuelo/tres/CapaView;'
ed('CapaView.smali','    iget-boolean v2, v0, Lmx/vuelo/tres/CapaView;->quieto:Z\n\n    if-nez v2, :cond_3a2\n',f'    invoke-static {{v0}}, {E}tapa({CV})Z\n\n    move-result v2\n\n    if-nez v2, :cond_3a2\n')
ed('CapaView.smali','    iget-boolean v2, v0, Lmx/vuelo/tres/CapaView;->liga:Z\n\n    if-eqz v2, :cond_35f\n',f'    iget-boolean v2, v0, Lmx/vuelo/tres/CapaView;->liga:Z\n\n    invoke-static {{v2, v0}}, {E}arrastra(Z{CV})Z\n\n    move-result v2\n\n    if-eqz v2, :cond_35f\n')
ed('CapaView.smali','    .line 66\n    :cond_4cf\n',f'    .line 66\n    :cond_4cf\n    invoke-static/range {{p0 .. p1}}, {E}paso({CV}Landroid/graphics/Canvas;)V\n\n')
# ---------- el servidor: contador, adelantos, cosas secretas y panel de admin
Z='Lmx/vuelo/tres/Servidor;->'; WV='Landroid/webkit/WebView;'; PR='Lmx/vuelo/tres/Principal;'
p=D+P; s=open(p,encoding='utf8').read(); s=s.rstrip('\n')+f'''

.method public servidor({SO}){SO}
    .registers 4
    .annotation runtime Landroid/webkit/JavascriptInterface;
    .end annotation

    .prologue
    iget-object v0, p0, Lmx/vuelo/tres/Principal$Puerta;->this$0:{PR}

    invoke-static {{v0}}, {PR}->access$1000({PR}){WV}

    move-result-object v1

    invoke-static {{v0, v1, p1}}, {Z}pide(Landroid/app/Activity;{WV}{SO}){SO}

    move-result-object v0

    return-object v0
.end method
'''; open(p,'w',encoding='utf8').write(s)
p=D+'Principal.smali'; s=open(p,encoding='utf8').read(); assert 'onActivityResult' not in s
s=s.rstrip('\n')+'''

.method protected onActivityResult(IILandroid/content/Intent;)V
    .registers 4

    .prologue
    invoke-super {p0, p1, p2, p3}, Landroid/app/Activity;->onActivityResult(IILandroid/content/Intent;)V

    invoke-static {p1, p2, p3}, Lmx/vuelo/tres/Fotos;->resultado(IILandroid/content/Intent;)V

    return-void
.end method
'''; open(p,'w',encoding='utf8').write(s)
arriba('Servicio.smali',' nota('+SO+SO+')V',f'    invoke-static/range {{p0 .. p0}}, {Z}vuela({CTX})V\n')
