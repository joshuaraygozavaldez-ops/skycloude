//go:build darwin

package main

import (
	"bytes"
	"context"
	"encoding/json"
	"errors"
	"image/jpeg"
	"math"
	"os"
	"os/exec"
	"path/filepath"
	"strconv"
	"strings"
	"time"
)

// En la Mac todo pasa por herramientas que ya trae el sistema: osascript, screencapture, open y security.
// Los datos viajan siempre como argumento JSON; nunca se arma código con texto de la pantalla o de la IA.

const so = "macos"

func corre(ms int, entra string, prog string, args ...string) (string, error) {
	ctx, fin := context.WithTimeout(context.Background(), time.Duration(ms)*time.Millisecond)
	defer fin()
	c := exec.CommandContext(ctx, prog, args...)
	c.Env = append(os.Environ(), "LC_CTYPE=UTF-8", "LANG=en_US.UTF-8")
	var o, e bytes.Buffer
	c.Stdout, c.Stderr = &o, &e
	if entra != "" {
		c.Stdin = strings.NewReader(entra)
	}
	err := c.Run()
	if ctx.Err() != nil {
		return "", errors.New("la Mac tardó demasiado")
	}
	if err != nil {
		t := strings.ToLower(e.String())
		for _, k := range []string{"assistive", "accessib", "-1719", "-25211", "1002", "not allowed", "not authori"} {
			if strings.Contains(t, k) {
				return "", errors.New("falta un permiso: Ajustes del Sistema › Privacidad y seguridad › Accesibilidad, y activa Claude y Skycloude")
			}
		}
		return "", errors.New("la Mac no pudo hacerlo: " + corta(e.String(), 160))
	}
	return strings.TrimRight(o.String(), "\n"), nil
}

const baseJXA = `ObjC.import('CoreGraphics');ObjC.import('AppKit');
function at(){const p=$.CGEventGetLocation($.CGEventCreate($()));return[p.x,p.y]}
function ms(t,x,y,b,n){const e=$.CGEventCreateMouseEvent($(),t,{x:x,y:y},b||0);if(n)$.CGEventSetIntegerValueField(e,1,n);$.CGEventPost(0,e)}
function fly(x,y){const h=at(),d=Math.hypot(x-h[0],y-h[1]),n=Math.max(6,Math.min(20,Math.round(d/45)));for(let i=1;i<=n;i++){const e=1-Math.pow(1-i/n,3);ms(5,h[0]+(x-h[0])*e,h[1]+(y-h[1])*e-Math.sin(Math.PI*e)*Math.min(90,d*.14));delay(.01)}ms(5,x,y);delay(.05)}
function run(v){return JSON.stringify(go(JSON.parse(v[0]))||{})}
`

func jxa(ms int, codigo string, a any, sale any) error {
	j, _ := json.Marshal(a)
	if a == nil {
		j = []byte("{}")
	}
	o, err := corre(ms, "", "/usr/bin/osascript", "-l", "JavaScript", "-e", baseJXA+codigo, string(j))
	if err != nil {
		return err
	}
	if sale != nil && o != "" {
		return json.Unmarshal([]byte(o), sale)
	}
	return nil
}

func iniciar()      {}
func revisaFlecha() {}

var tam struct{ w, h int }

func pantallaTam() (int, int) {
	if tam.w == 0 {
		var r struct{ W, H float64 }
		if jxa(5000, `function go(){const f=$.NSScreen.screens.objectAtIndex(0).frame;return{W:f.size.width,H:f.size.height}}`, nil, &r) == nil {
			tam.w, tam.h = int(r.W), int(r.H)
		}
		if tam.w == 0 {
			return 1440, 900
		}
	}
	return tam.w, tam.h
}

// ---------- mouse
var ultimo struct {
	x, y float64
	hay  bool
}

func donde() (float64, float64, bool) {
	var r struct{ P []float64 }
	if jxa(4000, `function go(){return{P:at()}}`, nil, &r) != nil || len(r.P) != 2 {
		return 0, 0, false
	}
	return r.P[0], r.P[1], true
}

func marcar() { ultimo.x, ultimo.y, ultimo.hay = donde() }

func tomado() bool {
	if !ultimo.hay {
		return false
	}
	x, y, ok := donde()
	return ok && math.Abs(x-ultimo.x)+math.Abs(y-ultimo.y) > 90
}

// movido es más sensible: sirve para esperar a que suelte el mouse.
func movido() bool {
	x, y, ok := donde()
	return ok && ultimo.hay && math.Abs(x-ultimo.x)+math.Abs(y-ultimo.y) > 1
}

func enPantalla(x, y int) error {
	w, h := pantallaTam()
	if x < 0 || y < 0 || x >= w || y >= h {
		return errors.New("ese punto está fuera de la pantalla principal")
	}
	return nil
}

func clic(x, y, veces int, der bool, ms int) error {
	if err := enPantalla(x, y); err != nil {
		return err
	}
	defer marcar()
	return jxa(15000, `function go(a){fly(a.x,a.y);const R=a.der?[3,4,1]:[1,2,0];for(let i=1;i<=a.n;i++){ms(R[0],a.x,a.y,R[2],i);delay(a.ms/1000);ms(R[1],a.x,a.y,R[2],i);delay(.06)}}`, obj{"x": x, "y": y, "n": veces, "der": der, "ms": ms}, nil)
}

func arrastrar(x, y, x2, y2, ms int) error {
	if err := enPantalla(x, y); err != nil {
		return err
	}
	if err := enPantalla(x2, y2); err != nil {
		return err
	}
	defer marcar()
	return jxa(15000, `function go(a){fly(a.x,a.y);ms(1,a.x,a.y,0,1);delay(.08);for(let i=1;i<=20;i++){ms(6,a.x+(a.x2-a.x)*i/20,a.y+(a.y2-a.y)*i/20,0,1);delay(a.ms/20000)}delay(.08);ms(2,a.x2,a.y2,0,1)}`, obj{"x": x, "y": y, "x2": x2, "y2": y2, "ms": ms}, nil)
}

func rueda(arriba bool, x, y int, en bool) error {
	if en {
		if err := enPantalla(x, y); err != nil {
			return err
		}
	}
	d := -6
	if arriba {
		d = 6
	}
	defer marcar()
	err := jxa(8000, `function go(a){if(a.en)ms(5,a.x,a.y);for(let i=0;i<4;i++){const e=$.CGEventCreateScrollWheelEvent2($(),1,1,a.d,0,0);$.CGEventPost(0,e);delay(.04)}}`, obj{"x": x, "y": y, "en": en, "d": d}, nil)
	if err != nil { // macOS viejo: con el teclado
		if arriba {
			return combo("repag")
		}
		return combo("avpag")
	}
	return nil
}

// ---------- teclado
var teclas = map[string]int{"enter": 36, "intro": 36, "return": 36, "tab": 48, "esc": 53, "escape": 53, "espacio": 49, "space": 49, "borrar": 51, "backspace": 51, "suprimir": 117, "supr": 117, "delete": 117,
	"inicio": 115, "home": 115, "fin": 119, "end": 119, "repag": 116, "pageup": 116, "avpag": 121, "pagedown": 121, "izquierda": 123, "left": 123, "derecha": 124, "right": 124, "abajo": 125, "down": 125, "arriba": 126, "up": 126,
	"f1": 122, "f2": 120, "f3": 99, "f4": 118, "f5": 96, "f6": 97, "f7": 98, "f8": 100, "f9": 101, "f10": 109, "f11": 103, "f12": 111, "mas": 24, "menos": 27}

var mods = map[string]string{"cmd": "command down", "command": "command down", "win": "command down", "ctrl": "control down", "control": "control down", "alt": "option down", "option": "option down", "shift": "shift down", "mayus": "shift down"}

func atajo(n string) string {
	return map[string]string{"atras": "cmd+izquierda", "escritorio": "f11", "ventanas": "ctrl+arriba", "ejemplo": "cmd+c o cmd+tab"}[n]
}

func combo(s string) error {
	var m []string
	cod, letra := -1, ""
	for _, k := range strings.Split(strings.ToLower(s), "+") {
		k = strings.TrimSpace(k)
		if q, ok := mods[k]; ok {
			m = append(m, q)
		} else if c, ok := teclas[k]; ok {
			cod = c
		} else if len(k) == 1 && (k[0] >= 'a' && k[0] <= 'z' || k[0] >= '0' && k[0] <= '9') {
			letra = k
		} else {
			return errors.New("no conozco la tecla " + k)
		}
	}
	if cod < 0 && letra == "" {
		return errors.New("falta una tecla")
	}
	return jxa(8000, `function go(a){const S=Application('System Events');a.c>=0?S.keyCode(a.c,{using:a.m}):S.keystroke(a.l,{using:a.m})}`, obj{"c": cod, "l": letra, "m": append([]string{}, m...)}, nil)
}

// teclear pega el texto: así salen bien los acentos y los emojis. Después regresa lo que tenías copiado.
func teclear(s string, seguir func() error) error {
	if err := seguir(); err != nil {
		return err
	}
	if _, err := puedoTeclear(); err != nil {
		return err
	}
	antes, _ := corre(4000, "", "/usr/bin/pbpaste")
	if _, err := corre(4000, s, "/usr/bin/pbcopy"); err != nil {
		return err
	}
	err := combo("cmd+v")
	time.Sleep(350 * time.Millisecond)
	if antes != "" {
		corre(4000, antes, "/usr/bin/pbcopy")
	}
	return err
}

func volumenA(n int) error {
	_, err := corre(5000, "", "/usr/bin/osascript", "-e", "set volume output volume "+strconv.Itoa(limita(n, 0, 100)))
	return err
}

func volumenMas(sube bool) error {
	t, err := corre(5000, "", "/usr/bin/osascript", "-e", "output volume of (get volume settings)")
	n, e := strconv.Atoi(strings.TrimSpace(t))
	if err != nil || e != nil {
		return errors.New("esta salida de audio no deja cambiar el volumen")
	}
	if sube {
		return volumenA(n + 10)
	}
	return volumenA(n - 10)
}

func multimedia(k string) error {
	if k == "mute" {
		_, err := corre(5000, "", "/usr/bin/osascript", "-e", "set volume output muted (not (output muted of (get volume settings)))")
		return err
	}
	c := map[string]int{"play": 16, "next": 17, "prev": 18}[k]
	return jxa(5000, `function go(a){for(const f of[0xA00,0xB00]){const e=$.NSEvent.otherEventWithTypeLocationModifierFlagsTimestampWindowNumberContextSubtypeData1Data2(14,{x:0,y:0},f,0,0,$(),8,(a.c<<16)|f,-1);$.CGEventPost(0,e.CGEvent)}}`, obj{"c": c}, nil)
}

// ---------- ventanas
func frente() ventana {
	var r struct{ App, Titulo string }
	jxa(6000, `function go(){const a=$.NSWorkspace.sharedWorkspace.frontmostApplication.localizedName.js;let t='';try{t=Application('System Events').processes.whose({frontmost:true})[0].windows[0].name()||''}catch(e){}return{App:a,Titulo:t}}`, nil, &r)
	return ventana{strings.ToLower(r.App), r.Titulo}
}

func enPunto(x, y int) ventana {
	var r struct{ App string }
	if jxa(6000, `function go(a){const l=ObjC.deepUnwrap(ObjC.castRefToObject($.CGWindowListCopyWindowInfo(17,0)));for(const w of l){const b=w.kCGWindowBounds;if((w.kCGWindowLayer||0)<100&&(w.kCGWindowAlpha===undefined||w.kCGWindowAlpha>0)&&a.x>=b.X&&a.x<b.X+b.Width&&a.y>=b.Y&&a.y<b.Y+b.Height)return{App:w.kCGWindowOwnerName||''}}return{App:''}}`, obj{"x": x, "y": y}, &r) != nil || r.App == "" {
		return frente()
	}
	f := frente()
	if strings.EqualFold(f.App, r.App) {
		return f
	}
	return ventana{App: strings.ToLower(r.App)}
}

// sonando le pregunta a Spotify y a Música, solo si ya están abiertas, y si no, mira los títulos de los navegadores.
func sonando() (rola, bool) {
	var r struct {
		A, T, De string
		V        []ventana
	}
	jxa(8000, `function go(){const hay=$.NSWorkspace.sharedWorkspace.runningApplications.js.map(a=>a.bundleIdentifier.js||'');for(const [id,n,de] of [['com.spotify.client','Spotify','Spotify'],['com.apple.Music','Music','Música']]){if(!hay.includes(id))continue;try{const a=Application(n);if(a.playerState()!=='playing')continue;const t=a.currentTrack;return{A:String(t.artist()||''),T:String(t.name()||''),De:de}}catch(e){}}
const v=[],S=Application('System Events');for(const n of ['Google Chrome','Safari','Firefox','Microsoft Edge','Brave Browser','Arc']){try{const p=S.processes.whose({name:n});if(p.length)for(const t of p[0].windows.name())v.push({App:n,Titulo:String(t||'')})}catch(e){}}return{V:v}}`, nil, &r)
	if r.T != "" {
		return rola{r.A, r.T, r.De}, true
	}
	return rolaEn(r.V)
}

func ventanas() (o []string) {
	var r struct{ L []string }
	jxa(6000, `function go(){const l=$.NSWorkspace.sharedWorkspace.runningApplications.js;return{L:l.filter(a=>a.activationPolicy==0).map(a=>a.localizedName.js)}}`, nil, &r)
	for _, a := range r.L {
		if reservada(ventana{App: a}) == "" {
			o = append(o, a)
		}
	}
	return
}

func enfocar(q string) (string, error) {
	for _, a := range ventanas() {
		if n := norm(q); n != "" && strings.Contains(norm(a), n) {
			_, err := corre(8000, "", "/usr/bin/open", "-a", a)
			return a, err
		}
	}
	return "", errors.New("no hay una app abierta con ese nombre")
}

func abrir(u string) error { _, err := corre(10000, "", "/usr/bin/open", u); return err }

func dialogo(t string, args ...string) (string, error) {
	return corre(70000, "", "/usr/bin/osascript", append([]string{"-e", t}, args...)...)
}

func avisar(t string, mal bool) {
	t = tr(t)
	i := "note"
	if mal {
		i = "caution"
	}
	dialogo("on run a\ndisplay dialog (item 1 of a) with title \"Skycloude\" buttons {\"OK\"} default button 1 with icon "+i+"\nend run", t)
}

// preguntar muestra Sí / No. Si nadie contesta en un minuto, es no.
func preguntar(t string) bool {
	si := "Sí"
	if enIngles() {
		si = "Yes"
	}
	r, err := dialogo("on run a\nactivate\nset r to display dialog (item 1 of a) with title \""+tr("Skycloude pregunta")+"\" buttons {\""+si+"\", \"No\"} default button 2 with icon caution giving up after 60\nif gave up of r then return \"no\"\nreturn button returned of r\nend run", tr(t))
	time.Sleep(200 * time.Millisecond)
	return err == nil && strings.TrimSpace(r) == si
}

func elementos() ([]elem, error) {
	var r struct{ L []elem }
	err := jxa(9000, `function go(){const S=Application('System Events'),p=S.processes.whose({frontmost:true})[0],o=[],t0=Date.now();let w;try{w=p.windows[0];w.position()}catch(e){return{L:[]}}
const T={AXButton:'Button',AXLink:'Hyperlink',AXTextField:'Edit',AXTextArea:'Document',AXComboBox:'ComboBox',AXSearchField:'Edit',AXCheckBox:'CheckBox',AXRadioButton:'RadioButton',AXPopUpButton:'ComboBox',AXMenuButton:'Button',AXMenuItem:'MenuItem',AXSlider:'Slider',AXStaticText:'Text',AXHeading:'Text',AXImage:'Image',AXTab:'TabItem'},q=[[w,0]];
while(q.length&&o.length<160&&Date.now()-t0<5000){const c=q.shift();let r,n,d,s,z,b,h;const U=c[0].uiElements;try{r=U.role();if(!r.length)continue;s=U.position();z=U.size();n=U.name();d=U.description();b=U.subrole();h=U.enabled()}catch(e){continue}
for(let i=0;i<r.length;i++){const R=r[i]||'',N=String(n[i]||d[i]||'').replace(/\s+/g,' ').trim().slice(0,200),k=T[R];if(!k&&c[1]<12)q.push([U[i],c[1]+1]);if(!k||!s[i]||!z[i]||z[i][0]<3||z[i][1]<3)continue;if(!N&&!/Edit|Button|ComboBox|CheckBox|Document/.test(k))continue;o.push({n:N,t:k,x:Math.round(s[i][0]+z[i][0]/2),y:Math.round(s[i][1]+z[i][1]/2),w:Math.round(z[i][0]),h:Math.round(z[i][1]),e:h[i]!==false,p:/Secure/.test(b[i]||'')})}}return{L:o}}`, nil, &r)
	w, h := pantallaTam()
	var o []elem
	for _, e := range r.L {
		if e.X >= 0 && e.Y >= 0 && e.X < w && e.Y < h {
			o = append(o, e)
		}
	}
	return o, err
}

func elemEn(x, y int) *elem { return nil } // aquí se busca en la última lista

func foco() (string, bool) {
	var r struct {
		N string
		P bool
	}
	jxa(5000, `function go(){const p=Application('System Events').processes.whose({frontmost:true})[0];let e;try{e=p.attributes.byName('AXFocusedUIElement').value()}catch(x){return{N:'',P:false}}const g=k=>{try{return String(e.attributes.byName(k).value()||'')}catch(x){return''}};return{N:g('AXTitle')||g('AXDescription')||g('AXPlaceholderValue'),P:/Secure/.test(g('AXSubrole'))}}`, nil, &r)
	return r.N, r.P
}

// ---------- captura
func capturar() ([]byte, int, int, float64, error) {
	d, err := os.MkdirTemp("", "skycloude")
	if err != nil {
		return nil, 0, 0, 0, err
	}
	defer os.RemoveAll(d)
	f := filepath.Join(d, "p.jpg")
	if _, err = corre(10000, "", "/usr/sbin/screencapture", "-x", "-m", "-t", "jpg", f); err == nil {
		corre(10000, "", "/usr/bin/sips", "-Z", "1366", f)
	}
	b, err := os.ReadFile(f)
	if err != nil || len(b) == 0 {
		return nil, 0, 0, 0, errors.New("no pude ver la pantalla. Revisa Ajustes del Sistema › Privacidad y seguridad › Grabación de pantalla, y activa Claude y Skycloude")
	}
	c, err := jpeg.DecodeConfig(bytes.NewReader(b))
	if err != nil {
		return nil, 0, 0, 0, err
	}
	w, _ := pantallaTam()
	return b, c.Width, c.Height, float64(w) / float64(c.Width), nil
}

// ---------- apps
var appsMac = map[string]string{"calculadora": "Calculator", "notas": "Notes", "bloc de notas": "TextEdit", "calendario": "Calendar", "musica": "Music", "fotos": "Photos", "mensajes": "Messages", "correo": "Mail", "mapas": "Maps", "recordatorios": "Reminders",
	"ajustes": "System Settings", "configuracion": "System Settings", "ajustes del sistema": "System Settings", "tienda": "App Store", "chrome": "Google Chrome", "edge": "Microsoft Edge", "word": "Microsoft Word", "excel": "Microsoft Excel", "powerpoint": "Microsoft PowerPoint", "camara": "Photo Booth",
	"explorador": "Finder", "explorador de archivos": "Finder", "archivos": "Finder", "navegador": "Safari", "reloj": "Clock", "clima": "Weather"}

var carpetasM = map[string]string{"descargas": "Downloads", "documentos": "Documents", "imagenes": "Pictures", "musica carpeta": "Music", "videos": "Movies", "escritorio": "Desktop"}

func abrirApp(q string) (string, error) {
	n := norm(q)
	if d, ok := carpetasM[n]; ok {
		home, _ := os.UserHomeDir()
		return q, abrir(filepath.Join(home, d))
	}
	for _, a := range []string{appsMac[n], strings.TrimSpace(q)} {
		if a == "" || strings.HasPrefix(a, "-") || strings.Contains(a, "/") {
			continue
		}
		if _, err := corre(10000, "", "/usr/bin/open", "-a", a); err == nil {
			return a, nil
		}
	}
	// por si el nombre no es exacto, busca entre las apps instaladas
	mejor := ""
	home, _ := os.UserHomeDir()
	for _, d := range []string{"/Applications", "/System/Applications", "/System/Applications/Utilities", filepath.Join(home, "Applications")} {
		l, _ := os.ReadDir(d)
		for _, i := range l {
			a := strings.TrimSuffix(i.Name(), ".app")
			if a == i.Name() || rePideTerm.MatchString(norm(a)) || reservada(ventana{App: a}) != "" {
				continue
			}
			if strings.Contains(" "+norm(a)+" ", " "+n+" ") && (mejor == "" || len(a) < len(mejor)) {
				mejor = a
			}
		}
	}
	if mejor == "" {
		return "", errors.New("no encontré esa app en esta Mac: " + corta(q, 60))
	}
	_, err := corre(10000, "", "/usr/bin/open", "-a", mejor)
	return mejor, err
}

// ---------- clave de IA: en tu llavero. Va por la entrada estándar para que no se vea en la lista de procesos.
func guardarClave(k string) error { return guardarSecreto("clave", k) }
func leerClave() string           { return leerSecreto("clave") }

// cuenta es el nombre con el que se guarda cada secreto en el llavero
func cuenta(n string) string {
	if n == "clave" {
		return "skycloude"
	}
	return "skycloude-" + n
}

func guardarSecreto(n, k string) error {
	if k == "" {
		corre(8000, "", "/usr/bin/security", "delete-generic-password", "-a", cuenta(n), "-s", "Skycloude")
		return nil
	}
	if !reClave.MatchString(k) && !reAdmin.MatchString(k) {
		return errors.New("esa clave no se ve bien")
	}
	if _, err := corre(8000, "add-generic-password -U -a "+cuenta(n)+" -s Skycloude -w \""+k+"\"\n", "/usr/bin/security", "-i"); err != nil {
		return err
	}
	if leerSecreto(n) != k {
		return errors.New("el llavero no guardó la clave")
	}
	return nil
}

func leerSecreto(n string) string {
	k, err := corre(8000, "", "/usr/bin/security", "find-generic-password", "-a", cuenta(n), "-s", "Skycloude", "-w")
	if err != nil {
		return ""
	}
	return strings.TrimSpace(k)
}

// ---------- carpetas
func apoyo(n string) string {
	home, _ := os.UserHomeDir()
	return filepath.Join(home, "Library", "Application Support", n)
}
func dirDatos() string { return apoyo("Skycloude") }
func destino() string  { return filepath.Join(dirDatos(), "skycloude") }

func carpetasClaude() []string {
	if d := apoyo("Claude"); esDir(d) {
		return []string{d}
	}
	return nil
}

func arrancar(p string) error { return errors.New("en la Mac se reemplaza a mano") }

func permisos() map[string]any {
	var r struct{ A, P *bool }
	jxa(5000, `ObjC.import('ApplicationServices');function go(){const r={};try{ObjC.bindFunction('AXIsProcessTrusted',['bool',[]]);r.A=!!$.AXIsProcessTrusted()}catch(e){}try{ObjC.bindFunction('CGPreflightScreenCaptureAccess',['bool',[]]);r.P=!!$.CGPreflightScreenCaptureAccess()}catch(e){}return r}`, nil, &r)
	return map[string]any{"accesibilidad": r.A, "pantalla": r.P}
}

func pedirPermiso(k string) {
	p := "Privacy_Accessibility"
	if k == "pantalla" {
		p = "Privacy_ScreenCapture"
	}
	corre(8000, "", "/usr/bin/open", "x-apple.systempreferences:com.apple.preference.security?"+p)
}

func abrirPanel(u string) error { return abrir(u) }

// demo hace volar tu cursor en forma de ocho.
func demo() {
	w, h := pantallaTam()
	jxa(12000, `function go(a){for(let i=0;i<=150;i++){const t=i/150*4*Math.PI,r=Math.min(1,Math.min(i,150-i)/18);ms(5,a.w/2+Math.cos(t/2-Math.PI/2)*a.w*.2*r,a.h/2+Math.sin(t)*a.h*.16*r);delay(.013)}}`, obj{"w": w, "h": h}, nil)
}
