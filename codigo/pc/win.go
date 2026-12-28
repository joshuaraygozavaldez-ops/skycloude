//go:build windows

package main

import (
	"bytes"
	"encoding/binary"
	"errors"
	"image"
	"image/color"
	"image/jpeg"
	"math"
	"os"
	"path/filepath"
	"strings"
	"sync"
	"syscall"
	"time"
	"unicode/utf16"
	"unsafe"
)

const so = "windows"

var (
	user   = syscall.NewLazyDLL("user32.dll")
	gdi    = syscall.NewLazyDLL("gdi32.dll")
	shell  = syscall.NewLazyDLL("shell32.dll")
	dwm    = syscall.NewLazyDLL("dwmapi.dll")
	crypt  = syscall.NewLazyDLL("crypt32.dll")
	kernel = syscall.NewLazyDLL("kernel32.dll")

	pSendInput   = user.NewProc("SendInput")
	pGetCursor   = user.NewProc("GetCursorPos")
	pSetCursor   = user.NewProc("SetCursorPos")
	pForeground  = user.NewProc("GetForegroundWindow")
	pWindowPoint = user.NewProc("WindowFromPoint")
	pAncestor    = user.NewProc("GetAncestor")
	pTitulo      = user.NewProc("GetWindowTextW")
	pClase       = user.NewProc("GetClassNameW")
	pPid         = user.NewProc("GetWindowThreadProcessId")
	pOpenProcess = kernel.NewProc("OpenProcess")
	pImagen      = kernel.NewProc("QueryFullProcessImageNameW")
	pClose       = kernel.NewProc("CloseHandle")
)

type punto struct{ X, Y int32 }

func u16(s string) *uint16 {
	p, _ := syscall.UTF16PtrFromString(strings.ReplaceAll(s, "\x00", ""))
	return p
}

func iniciar() {
	if p := user.NewProc("SetProcessDpiAwarenessContext"); p.Find() == nil {
		if r, _, _ := p.Call(^uintptr(3)); r != 0 { // por monitor, v2
			return
		}
	}
	user.NewProc("SetProcessDPIAware").Call()
}

func pantallaTam() (int, int) {
	m := user.NewProc("GetSystemMetrics")
	w, _, _ := m.Call(0)
	h, _, _ := m.Call(1)
	return int(int32(w)), int(int32(h))
}

// ---------- mouse
var ux, uy int32 = -1, -1

func cursor() punto {
	var p punto
	pGetCursor.Call(uintptr(unsafe.Pointer(&p)))
	return p
}
func ponCursor(x, y int) { pSetCursor.Call(uintptr(int32(x)), uintptr(int32(y))) }
func marcar()            { p := cursor(); ux, uy = p.X, p.Y }

// lleva mueve el mouse y deja la estela que eligió la persona
func lleva(x, y int) { ponCursor(x, y); capa.pasa(x, y); flecha.vuela() }

// tomado dice si la persona movió el mouse desde la última marca: entonces ella manda.
func tomado() bool {
	if ux < 0 {
		return false
	}
	p := cursor()
	return math.Abs(float64(p.X-ux))+math.Abs(float64(p.Y-uy)) > 90
}

// movido es más sensible: sirve para esperar a que suelte el mouse.
func movido() bool {
	p := cursor()
	return p.X != ux || p.Y != uy
}

func manda(in ...[]byte) error {
	b := bytes.Join(in, nil)
	r, _, _ := pSendInput.Call(uintptr(len(in)), uintptr(unsafe.Pointer(&b[0])), 40)
	if int(r) != len(in) {
		return errors.New("Windows bloqueó la acción; puede que esa ventana sea de administrador")
	}
	return nil
}

func raton(flags uint32, data int32) error {
	b := make([]byte, 40)
	binary.LittleEndian.PutUint32(b[16:], uint32(data))
	binary.LittleEndian.PutUint32(b[20:], flags)
	return manda(b)
}

func tecla(vk, scan uint16, flags uint32) []byte {
	b := make([]byte, 40)
	b[0] = 1
	binary.LittleEndian.PutUint16(b[8:], vk)
	binary.LittleEndian.PutUint16(b[10:], scan)
	binary.LittleEndian.PutUint32(b[12:], flags)
	return b
}

func vuela(x, y int) {
	a := cursor()
	capa.pasa(int(a.X), int(a.Y))
	d := math.Hypot(float64(x)-float64(a.X), float64(y)-float64(a.Y))
	n := limita(int(d/45), 6, 22)
	for i := 1; i <= n; i++ {
		t := float64(i) / float64(n)
		e := 1 - math.Pow(1-t, 3)
		c := math.Sin(math.Pi*e) * -math.Min(90, d*.14)
		lleva(int(float64(a.X)+(float64(x)-float64(a.X))*e), int(float64(a.Y)+(float64(y)-float64(a.Y))*e+c))
		time.Sleep(9 * time.Millisecond)
	}
	lleva(x, y)
	time.Sleep(40 * time.Millisecond)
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
	vuela(x, y)
	defer marcar()
	d, u := uint32(2), uint32(4)
	if der {
		d, u = 8, 16
	}
	capa.toca(x, y)
	for i := 0; i < veces; i++ {
		if err := raton(d, 0); err != nil {
			return err
		}
		time.Sleep(time.Duration(ms) * time.Millisecond)
		if err := raton(u, 0); err != nil {
			return err
		}
		time.Sleep(55 * time.Millisecond)
	}
	return nil
}

func arrastrar(x, y, x2, y2, ms int) error {
	if err := enPantalla(x, y); err != nil {
		return err
	}
	if err := enPantalla(x2, y2); err != nil {
		return err
	}
	vuela(x, y)
	defer marcar()
	if err := raton(2, 0); err != nil {
		return err
	}
	time.Sleep(70 * time.Millisecond)
	for i := 1; i <= 20; i++ {
		lleva(x+(x2-x)*i/20, y+(y2-y)*i/20)
		time.Sleep(time.Duration(ms) * time.Millisecond / 20)
	}
	time.Sleep(80 * time.Millisecond)
	return raton(4, 0)
}

func rueda(arriba bool, x, y int, en bool) error {
	if en {
		if err := enPantalla(x, y); err != nil {
			return err
		}
		ponCursor(x, y)
		marcar()
	} else if w, h := pantallaTam(); reservada(enPunto(int(cursor().X), int(cursor().Y))) != "" {
		ponCursor(w/2, h/2)
		marcar()
	}
	d := int32(-120)
	if arriba {
		d = 120
	}
	for i := 0; i < 5; i++ {
		if err := raton(0x800, d); err != nil {
			return err
		}
		time.Sleep(30 * time.Millisecond)
	}
	return nil
}

// ---------- teclado
var teclas = map[string]uint16{"ctrl": 17, "control": 17, "shift": 16, "mayus": 16, "alt": 18, "win": 91, "enter": 13, "intro": 13, "return": 13, "tab": 9, "esc": 27, "escape": 27,
	"espacio": 32, "space": 32, "borrar": 8, "backspace": 8, "suprimir": 46, "supr": 46, "delete": 46, "inicio": 36, "home": 36, "fin": 35, "end": 35, "repag": 33, "pageup": 33, "avpag": 34, "pagedown": 34,
	"izquierda": 37, "left": 37, "arriba": 38, "up": 38, "derecha": 39, "right": 39, "abajo": 40, "down": 40, "volup": 175, "voldown": 174, "mute": 173, "next": 176, "prev": 177, "play": 179, "impr": 44, "mas": 187, "menos": 189}

func atajo(n string) string {
	return map[string]string{"atras": "alt+izquierda", "escritorio": "win+d", "ventanas": "win+tab", "ejemplo": "ctrl+c o alt+tab"}[n]
}

func combo(s string) error {
	var v []uint16
	for _, k := range strings.Split(strings.ToLower(s), "+") {
		k = strings.TrimSpace(k)
		c, ok := teclas[k]
		if !ok && len(k) == 1 && (k[0] >= 'a' && k[0] <= 'z' || k[0] >= '0' && k[0] <= '9') {
			c, ok = uint16(strings.ToUpper(k)[0]), true
		}
		if !ok && len(k) > 1 && len(k) < 4 && k[0] == 'f' {
			n := 0
			for _, d := range k[1:] {
				if d < '0' || d > '9' {
					n = 99
					break
				}
				n = n*10 + int(d-'0')
			}
			if n >= 1 && n <= 12 {
				c, ok = uint16(111+n), true
			}
		}
		if !ok {
			return errors.New("no conozco la tecla " + k)
		}
		v = append(v, c)
	}
	ext := func(c uint16) uint32 {
		if c >= 33 && c <= 46 || c == 91 || c >= 173 && c <= 179 {
			return 1
		}
		return 0
	}
	var in [][]byte
	for _, c := range v {
		in = append(in, tecla(c, 0, ext(c)))
	}
	for i := len(v) - 1; i >= 0; i-- {
		in = append(in, tecla(v[i], 0, ext(v[i])|2))
	}
	return manda(in...)
}

func teclear(s string, seguir func() error) error {
	for _, c := range utf16.Encode([]rune(strings.ReplaceAll(s, "\r", ""))) {
		if err := seguir(); err != nil {
			return err
		}
		if _, err := puedoTeclear(); err != nil { // por si otra ventana se puso enfrente
			return err
		}
		var err error
		if c == '\n' {
			err = manda(tecla(13, 0, 0), tecla(13, 0, 2))
		} else {
			err = manda(tecla(0, c, 4), tecla(0, c, 6))
		}
		if err != nil {
			return err
		}
		time.Sleep(4 * time.Millisecond)
	}
	return nil
}

func volumenA(n int) error {
	for i := 0; i < 50; i++ {
		combo("voldown")
	}
	for i := 0; i < n/2; i++ {
		if err := combo("volup"); err != nil {
			return err
		}
	}
	return nil
}

func volumenMas(sube bool) error {
	k := "voldown"
	if sube {
		k = "volup"
	}
	for i := 0; i < 5; i++ {
		if err := combo(k); err != nil {
			return err
		}
	}
	return nil
}

func multimedia(k string) error { return combo(k) }

// ---------- ventanas
func titulo(h uintptr) string {
	b := make([]uint16, 400)
	pTitulo.Call(h, uintptr(unsafe.Pointer(&b[0])), 400)
	return syscall.UTF16ToString(b)
}

func clase(h uintptr) string {
	b := make([]uint16, 200)
	pClase.Call(h, uintptr(unsafe.Pointer(&b[0])), 200)
	return syscall.UTF16ToString(b)
}

func deVentana(h uintptr) ventana {
	if h == 0 {
		return ventana{}
	}
	v := ventana{Titulo: titulo(h)}
	var pid uint32
	pPid.Call(h, uintptr(unsafe.Pointer(&pid)))
	if p, _, _ := pOpenProcess.Call(0x1000, 0, uintptr(pid)); p != 0 {
		b := make([]uint16, 1024)
		n := uint32(len(b))
		if r, _, _ := pImagen.Call(p, 0, uintptr(unsafe.Pointer(&b[0])), uintptr(unsafe.Pointer(&n))); r != 0 {
			f := syscall.UTF16ToString(b)
			f = f[strings.LastIndexAny(f, `\/`)+1:]
			v.App = strings.TrimSuffix(strings.ToLower(f), ".exe")
		}
		pClose.Call(p)
	}
	if c := clase(h); c == "ConsoleWindowClass" || c == "CASCADIA_HOSTING_WINDOW_CLASS" {
		v.App = "windowsterminal"
	}
	return v
}

func hFrente() uintptr { h, _, _ := pForeground.Call(); return h }
func frente() ventana  { return deVentana(hFrente()) }

func enPunto(x, y int) ventana {
	h, _, _ := pWindowPoint.Call(uintptr(uint64(uint32(int32(x))) | uint64(uint32(int32(y)))<<32))
	if capa.es(h) { // la estela no cuenta: se quita y se mira qué hay debajo
		capa.aparta()
		h, _, _ = pWindowPoint.Call(uintptr(uint64(uint32(int32(x))) | uint64(uint32(int32(y)))<<32))
	}
	if h == 0 {
		return ventana{}
	}
	if r, _, _ := pAncestor.Call(h, 2); r != 0 {
		h = r
	}
	return deVentana(h)
}

var (
	hallMu sync.Mutex
	halla  []uintptr
	hallCB = syscall.NewCallback(func(h, _ uintptr) uintptr {
		if r, _, _ := user.NewProc("IsWindowVisible").Call(h); r == 0 || titulo(h) == "" {
			return 1
		}
		if c := clase(h); c == "Progman" || c == "WorkerW" || c == "Shell_TrayWnd" {
			return 1
		}
		if s, _, _ := user.NewProc("GetWindowLongW").Call(h, ^uintptr(19)); s&0x80 != 0 {
			return 1
		}
		if p := dwm.NewProc("DwmGetWindowAttribute"); p.Find() == nil {
			var tapada uint32
			p.Call(h, 14, uintptr(unsafe.Pointer(&tapada)), 4)
			if tapada != 0 {
				return 1
			}
		}
		halla = append(halla, h)
		return 1
	})
)

func todas() []uintptr {
	hallMu.Lock()
	defer hallMu.Unlock()
	halla = nil
	user.NewProc("EnumWindows").Call(hallCB, 0)
	return append([]uintptr(nil), halla...)
}

func sonando() (rola, bool) {
	var l []ventana
	for _, h := range todas() {
		l = append(l, deVentana(h))
	}
	return rolaEn(l)
}

func ventanas() (r []string) {
	for _, h := range todas() {
		if v := deVentana(h); reservada(v) == "" {
			r = append(r, v.Titulo)
		}
	}
	return
}

func enfocar(q string) (string, error) {
	q = norm(q)
	for _, h := range todas() {
		v := deVentana(h)
		if q == "" || reservada(v) != "" || !strings.Contains(norm(v.Titulo), q) && norm(v.App) != q {
			continue
		}
		if r, _, _ := user.NewProc("IsIconic").Call(h); r != 0 {
			user.NewProc("ShowWindow").Call(h, 9)
		}
		for i := 0; i < 5; i++ {
			if hFrente() == h {
				return v.nombre(), nil
			}
			if i > 0 { // Windows solo deja cambiar de ventana a quien acaba de usar el teclado
				manda(tecla(18, 0, 0))
			}
			user.NewProc("SetForegroundWindow").Call(h)
			if i > 0 {
				manda(tecla(18, 0, 2))
			}
			time.Sleep(90 * time.Millisecond)
		}
		return "", errors.New("Windows no me dejó pasar a esa ventana")
	}
	return "", errors.New("no hay una ventana abierta con ese nombre")
}

func abrir(t string) error { return ejecuta(t, "") }

func ejecuta(t, args string) error {
	var a *uint16
	if args != "" {
		a = u16(args)
	}
	r, _, _ := shell.NewProc("ShellExecuteW").Call(0, uintptr(unsafe.Pointer(u16("open"))), uintptr(unsafe.Pointer(u16(t))), uintptr(unsafe.Pointer(a)), 0, 1)
	if r <= 32 {
		return errors.New("Windows no pudo abrirlo")
	}
	return nil
}

func avisar(t string, mal bool) {
	t = tr(t)
	f := uintptr(0x40)
	if mal {
		f = 0x30
	}
	user.NewProc("MessageBoxW").Call(0, uintptr(unsafe.Pointer(u16(t))), uintptr(unsafe.Pointer(u16("Skycloude"))), f|0x50000)
}

// preguntar muestra Sí / No por encima de todo. Si nadie contesta en un minuto, es no.
func preguntar(t string) bool {
	const f = 0x4 | 0x30 | 0x100 | 0x50000 // Sí/No, advertencia, No por defecto, al frente
	a, b := u16(tr(t)), u16(tr("Skycloude pregunta"))
	var r uintptr
	if p := user.NewProc("MessageBoxTimeoutW"); p.Find() == nil {
		r, _, _ = p.Call(0, uintptr(unsafe.Pointer(a)), uintptr(unsafe.Pointer(b)), f, 0, 60000)
	} else {
		r, _, _ = user.NewProc("MessageBoxW").Call(0, uintptr(unsafe.Pointer(a)), uintptr(unsafe.Pointer(b)), f)
	}
	time.Sleep(150 * time.Millisecond)
	return r == 6
}

// ---------- captura de la pantalla principal, reducida para que sea ligera
func capturar() ([]byte, int, int, float64, error) {
	capa.aparta()
	w, h := pantallaTam()
	mal := func() ([]byte, int, int, float64, error) {
		return nil, 0, 0, 0, errors.New("no pude leer la pantalla; puede estar bloqueada")
	}
	dc, _, _ := user.NewProc("GetDC").Call(0)
	if dc == 0 {
		return mal()
	}
	defer user.NewProc("ReleaseDC").Call(0, dc)
	mem, _, _ := gdi.NewProc("CreateCompatibleDC").Call(dc)
	defer gdi.NewProc("DeleteDC").Call(mem)
	bmp, _, _ := gdi.NewProc("CreateCompatibleBitmap").Call(dc, uintptr(w), uintptr(h))
	defer gdi.NewProc("DeleteObject").Call(bmp)
	sel := gdi.NewProc("SelectObject")
	old, _, _ := sel.Call(mem, bmp)
	ok, _, _ := gdi.NewProc("BitBlt").Call(mem, 0, 0, uintptr(w), uintptr(h), dc, 0, 0, 0x40CC0020)
	sel.Call(mem, old)
	if ok == 0 {
		return mal()
	}
	hd := make([]byte, 40)
	le := binary.LittleEndian
	le.PutUint32(hd, 40)
	le.PutUint32(hd[4:], uint32(w))
	le.PutUint32(hd[8:], uint32(int32(-h)))
	le.PutUint16(hd[12:], 1)
	le.PutUint16(hd[14:], 32)
	px := make([]byte, w*h*4)
	if n, _, _ := gdi.NewProc("GetDIBits").Call(mem, bmp, 0, uintptr(h), uintptr(unsafe.Pointer(&px[0])), uintptr(unsafe.Pointer(&hd[0])), 0); n == 0 {
		return mal()
	}
	s := math.Max(1, math.Max(float64(w), float64(h))/1366)
	ow, oh := int(float64(w)/s), int(float64(h)/s)
	im := image.NewRGBA(image.Rect(0, 0, ow, oh))
	for y := 0; y < oh; y++ {
		y0, y1 := int(float64(y)*s), min(h, int(math.Ceil(float64(y+1)*s)))
		for x := 0; x < ow; x++ {
			x0, x1 := int(float64(x)*s), min(w, int(math.Ceil(float64(x+1)*s)))
			var r, g, b, n int
			for yy := y0; yy < y1; yy++ {
				for xx := x0; xx < x1; xx++ {
					i := (yy*w + xx) * 4
					b += int(px[i])
					g += int(px[i+1])
					r += int(px[i+2])
					n++
				}
			}
			if n > 0 {
				im.SetRGBA(x, y, color.RGBA{uint8(r / n), uint8(g / n), uint8(b / n), 255})
			}
		}
	}
	var o bytes.Buffer
	if err := jpeg.Encode(&o, im, &jpeg.Options{Quality: 78}); err != nil {
		return nil, 0, 0, 0, err
	}
	return o.Bytes(), ow, oh, s, nil
}

// ---------- apps
var sistemaApps = map[string]string{"calculadora": "calc.exe", "calculator": "calc.exe", "bloc de notas": "notepad.exe", "notepad": "notepad.exe", "notas": "notepad.exe", "paint": "mspaint.exe",
	"explorador de archivos": "explorer.exe", "explorador": "explorer.exe", "archivos": "explorer.exe", "configuracion": "ms-settings:", "ajustes": "ms-settings:", "settings": "ms-settings:",
	"camara": "microsoft.windows.camera:", "tienda": "ms-windows-store:"}

var carpetasW = map[string]string{"descargas": "Downloads", "documentos": "Documents", "imagenes": "Pictures", "musica": "Music", "videos": "Videos", "escritorio": "Desktop"}

type app struct{ N, ID string }

var (
	appsMu sync.Mutex
	apps   []app
)

func abrirApp(q string) (string, error) {
	n := norm(q)
	if t, ok := sistemaApps[n]; ok {
		return q, abrir(t)
	}
	if t, ok := carpetasW[n]; ok {
		home, _ := os.UserHomeDir()
		return q, abrir(filepath.Join(home, t))
	}
	appsMu.Lock()
	defer appsMu.Unlock()
	if apps == nil {
		apps = appsInstaladas()
		for _, d := range []string{os.Getenv("ProgramData"), os.Getenv("APPDATA")} {
			filepath.Walk(filepath.Join(d, `Microsoft\Windows\Start Menu\Programs`), func(p string, i os.FileInfo, e error) error {
				if e == nil && strings.EqualFold(filepath.Ext(p), ".lnk") {
					apps = append(apps, app{strings.TrimSuffix(filepath.Base(p), filepath.Ext(p)), p})
				}
				return nil
			})
		}
	}
	mejor, bs := app{}, 0
	for _, a := range apps {
		m, s := norm(a.N), 0
		if m == "" || strings.Contains(m, "uninstall") || strings.Contains(m, "desinstalar") || rePideTerm.MatchString(m) || reservada(ventana{App: m}) != "" {
			continue
		}
		switch {
		case m == n:
			s = 1000
		case strings.HasPrefix(m, n+" "):
			s = 700
		case strings.Contains(" "+m+" ", " "+n+" "):
			s = 500
		case len(n) > 3 && strings.Contains(m, n):
			s = 300
		}
		if s > 0 {
			if s -= min(len(m), 150); s > bs {
				mejor, bs = a, s
			}
		}
	}
	if bs == 0 {
		return "", errors.New("no encontré esa app en el menú Inicio: " + corta(q, 60))
	}
	return mejor.N, abrir(mejor.ID)
}

// ---------- clave de IA: cifrada con tu usuario de Windows
type blob struct {
	n uint32
	p *byte
}

func cifra(p string, in []byte) ([]byte, error) {
	if len(in) == 0 {
		return nil, errors.New("vacío")
	}
	i, o := blob{uint32(len(in)), &in[0]}, blob{}
	r, _, _ := crypt.NewProc(p).Call(uintptr(unsafe.Pointer(&i)), 0, 0, 0, 0, 1, uintptr(unsafe.Pointer(&o)))
	if r == 0 || o.p == nil {
		return nil, errors.New("Windows no pudo cifrar la clave")
	}
	defer kernel.NewProc("LocalFree").Call(uintptr(unsafe.Pointer(o.p)))
	return append([]byte(nil), unsafe.Slice(o.p, o.n)...), nil
}

func archivoSecreto(n string) string { return filepath.Join(dirDatos(), n+".bin") }

func guardarClave(k string) error { return guardarSecreto("clave", k) }
func leerClave() string           { return leerSecreto("clave") }

func guardarSecreto(n, k string) error {
	if k == "" {
		if err := os.Remove(archivoSecreto(n)); err != nil && !os.IsNotExist(err) {
			return err
		}
		return nil
	}
	b, err := cifra("CryptProtectData", []byte(k))
	if err != nil {
		return err
	}
	os.MkdirAll(dirDatos(), 0o755)
	return os.WriteFile(archivoSecreto(n), b, 0o600)
}

func leerSecreto(n string) string {
	b, err := os.ReadFile(archivoSecreto(n))
	if err != nil {
		return ""
	}
	k, _ := cifra("CryptUnprotectData", b)
	return string(k)
}

// ---------- carpetas
func dirDatos() string { return filepath.Join(os.Getenv("LOCALAPPDATA"), "Skycloude") }
func destino() string  { return filepath.Join(dirDatos(), "Skycloude.exe") }

func carpetasClaude() []string {
	var r []string
	if d := filepath.Join(os.Getenv("APPDATA"), "Claude"); esDir(d) {
		r = append(r, d)
	}
	pk, _ := filepath.Glob(filepath.Join(os.Getenv("LOCALAPPDATA"), "Packages", "Claude_*"))
	for _, p := range pk {
		if d := filepath.Join(p, "LocalCache", "Roaming", "Claude"); esDir(d) {
			r = append(r, d)
		}
	}
	return r
}

// arrancar abre un programa aparte, sin esperar a que termine
func arrancar(p string) error { return ejecuta(p, "") }

func permisos() map[string]any { return nil } // Windows no pide permisos aparte
func pedirPermiso(string)      {}

func abrirPanel(u string) error {
	for _, d := range []string{os.Getenv("ProgramFiles(x86)"), os.Getenv("ProgramFiles"), os.Getenv("LOCALAPPDATA")} {
		for _, x := range []string{`Microsoft\Edge\Application\msedge.exe`, `Google\Chrome\Application\chrome.exe`} {
			if p := filepath.Join(d, x); d != "" {
				if _, err := os.Stat(p); err == nil {
					return ejecuta(p, `--app="`+u+`" --window-size=1080,760`)
				}
			}
		}
	}
	return abrir(u)
}

// demo hace volar tu cursor en forma de ocho.
func demo() {
	w, h := pantallaTam()
	for i := 0; i <= 150; i++ {
		t := float64(i) / 150 * 4 * math.Pi
		r := math.Min(1, math.Min(float64(i), float64(150-i))/18)
		lleva(w/2+int(math.Cos(t/2-math.Pi/2)*float64(w)*.2*r), h/2+int(math.Sin(t)*float64(h)*.16*r))
		time.Sleep(15 * time.Millisecond)
	}
}
