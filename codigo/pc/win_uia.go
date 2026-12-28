//go:build windows

package main

import (
	"errors"
	"runtime"
	"strings"
	"sync"
	"syscall"
	"time"
	"unsafe"
)

// Lectura de ventanas con UI Automation, la misma interfaz que usan los lectores de pantalla.
// Se llama directo por COM: sin PowerShell ni programas aparte.

var (
	ole      = syscall.NewLazyDLL("ole32.dll")
	oleaut   = syscall.NewLazyDLL("oleaut32.dll")
	pCoInit  = ole.NewProc("CoInitializeEx")
	pCoFin   = ole.NewProc("CoUninitialize")
	pCrea    = ole.NewProc("CoCreateInstance")
	pLibera  = ole.NewProc("CoTaskMemFree")
	pLibBSTR = oleaut.NewProc("SysFreeString")
)

type guid struct {
	A    uint32
	B, C uint16
	D    [8]byte
}

var (
	clsUIA8     = guid{0xe22ad333, 0xb25f, 0x460c, [8]byte{0x83, 0xd0, 0x05, 0x81, 0x10, 0x73, 0x95, 0xc9}}
	clsUIA      = guid{0xff48dba4, 0x60ef, 0x4201, [8]byte{0xaa, 0x87, 0x54, 0x10, 0x3e, 0xef, 0x59, 0x4e}}
	iidUIA      = guid{0x30cbe57d, 0xd9d0, 0x452a, [8]byte{0xab, 0x13, 0x7a, 0xc5, 0xac, 0x48, 0x25, 0xee}}
	iidUIA2     = guid{0x34723aff, 0x0c9d, 0x49d0, [8]byte{0x98, 0x96, 0x7a, 0xb5, 0x2d, 0xf8, 0xcd, 0x8a}}
	iidItem     = guid{0x43826d1e, 0xe718, 0x42ee, [8]byte{0xbc, 0x55, 0xa1, 0xe2, 0x61, 0xc3, 0x7b, 0xfe}}
	iidEnum     = guid{0x70629033, 0xe363, 0x4a28, [8]byte{0xa5, 0x67, 0x0d, 0xb7, 0x80, 0x06, 0xe6, 0xd7}}
	bhidEnum    = guid{0x94f60519, 0x2850, 0x4924, [8]byte{0xaa, 0x5a, 0xd1, 0x5e, 0x84, 0x86, 0x80, 0x39}}
	tiposUIA    = strings.Fields("Button Calendar CheckBox ComboBox Edit Hyperlink Image ListItem List Menu MenuBar MenuItem ProgressBar RadioButton ScrollBar Slider Spinner StatusBar Tab TabItem Text ToolBar ToolTip Tree TreeItem Custom Group Thumb DataGrid DataItem Document SplitButton Window Pane Header HeaderItem Table TitleBar Separator SemanticZoom AppBar")
	tiposFuera  = map[string]bool{"Custom": true, "Group": true, "Pane": true, "Window": true, "ScrollBar": true, "Thumb": true, "Separator": true, "TitleBar": true, "": true}
	tiposAnonim = map[string]bool{"Edit": true, "Button": true, "ComboBox": true, "CheckBox": true, "Document": true}
)

// com es un objeto de Windows; llama usa la función i de su tabla.
type com uintptr

//go:uintptrescapes
func (c com) llama(i int, a ...uintptr) uint32 {
	t := *(*uintptr)(unsafe.Pointer(uintptr(c)))
	f := *(*uintptr)(unsafe.Pointer(t + uintptr(i)*unsafe.Sizeof(uintptr(0))))
	r, _, _ := syscall.SyscallN(f, append([]uintptr{uintptr(c)}, a...)...)
	return uint32(r)
}

func (c com) suelta() {
	if c != 0 {
		c.llama(2)
	}
}

func deUTF16(p uintptr) string {
	if p == 0 {
		return ""
	}
	var o []uint16
	for i := 0; i < 4096; i++ {
		c := *(*uint16)(unsafe.Pointer(p + uintptr(i)*2))
		if c == 0 {
			break
		}
		o = append(o, c)
	}
	return syscall.UTF16ToString(o)
}

// texto lee una propiedad de texto (BSTR) y la libera.
func (c com) texto(i int) string {
	p := new(uintptr)
	if c.llama(i, uintptr(unsafe.Pointer(p))) != 0 || *p == 0 {
		return ""
	}
	defer pLibBSTR.Call(*p)
	return deUTF16(*p)
}

func (c com) entero(i int) int32 {
	p := new(int32)
	c.llama(i, uintptr(unsafe.Pointer(p)))
	return *p
}

type lector struct{ a, cond, cache com }

func (u *lector) abre() bool {
	if u.a != 0 {
		return u.cond != 0
	}
	p := new(uintptr)
	for _, k := range [][2]*guid{{&clsUIA8, &iidUIA2}, {&clsUIA, &iidUIA}} {
		if r, _, _ := pCrea.Call(uintptr(unsafe.Pointer(k[0])), 0, 1, uintptr(unsafe.Pointer(k[1])), uintptr(unsafe.Pointer(p))); uint32(r) == 0 && *p != 0 {
			u.a = com(*p)
			if k[1] == &iidUIA2 { // que una app trabada no me trabe a mí
				u.a.llama(61, 2000)
				u.a.llama(63, 5000)
			}
			break
		}
	}
	if u.a == 0 {
		return false
	}
	v := new([24]byte) // VARIANT con el booleano falso: solo lo que se ve
	v[0] = 11
	*p = 0
	u.a.llama(23, 30022, uintptr(unsafe.Pointer(v)), uintptr(unsafe.Pointer(p)))
	u.cond = com(*p)
	*p = 0
	u.a.llama(20, uintptr(unsafe.Pointer(p)))
	u.cache = com(*p)
	if u.cache != 0 {
		for _, k := range []uintptr{30005, 30003, 30001, 30010, 30019} {
			u.cache.llama(3, k)
		}
		u.cache.llama(11, 0)
	}
	return u.cond != 0
}

func tipo(n int32) string {
	if n >= 50000 && int(n-50000) < len(tiposUIA) {
		return tiposUIA[n-50000]
	}
	return ""
}

func (u *lector) ventana(h uintptr) (o []elem) {
	if h == 0 || !u.abre() {
		return
	}
	p := new(uintptr)
	if u.a.llama(6, h, uintptr(unsafe.Pointer(p))) != 0 || *p == 0 {
		return
	}
	raiz := com(*p)
	defer raiz.suelta()
	// primero todo de un jalón (rápido); si esa vía no contesta, preguntando uno por uno
	kTipo, kNombre, kCaja, kActivo, kClave, tope := 53, 55, 75, 60, 67, 2500
	*p = 0
	if raiz.llama(8, 4, uintptr(u.cond), uintptr(u.cache), uintptr(unsafe.Pointer(p))) != 0 || *p == 0 {
		kTipo, kNombre, kCaja, kActivo, kClave, tope = 21, 23, 43, 28, 35, 400
		if *p = 0; raiz.llama(6, 4, uintptr(u.cond), uintptr(unsafe.Pointer(p))) != 0 || *p == 0 {
			return
		}
	}
	lista := com(*p)
	defer lista.suelta()
	sw, sh := pantallaTam()
	n := int(lista.entero(3))
	r := new([4]int32)
	for i := 0; i < n && i < tope && len(o) < 420; i++ {
		*p = 0
		if lista.llama(4, uintptr(i), uintptr(unsafe.Pointer(p))) != 0 || *p == 0 {
			continue
		}
		e := com(*p)
		t := tipo(e.entero(kTipo))
		if !tiposFuera[t] {
			*r = [4]int32{}
			e.llama(kCaja, uintptr(unsafe.Pointer(r)))
			w, a := int(r[2]-r[0]), int(r[3]-r[1])
			q := elem{T: t, X: int(r[0]) + w/2, Y: int(r[1]) + a/2, W: w, H: a}
			if w > 2 && a > 2 && q.X >= 0 && q.Y >= 0 && q.X < sw && q.Y < sh {
				if q.N = strings.TrimSpace(e.texto(kNombre)); q.N != "" || tiposAnonim[t] {
					q.E, q.P = e.entero(kActivo) != 0, e.entero(kClave) != 0
					o = append(o, q)
				}
			}
		}
		e.suelta()
	}
	return
}

func (u *lector) suelto(e com) *elem {
	q := &elem{T: tipo(e.entero(21)), N: strings.TrimSpace(e.texto(23)), E: e.entero(28) != 0, P: e.entero(35) != 0}
	r := new([4]int32)
	e.llama(43, uintptr(unsafe.Pointer(r)))
	q.W, q.H = int(r[2]-r[0]), int(r[3]-r[1])
	q.X, q.Y = int(r[0])+q.W/2, int(r[1])+q.H/2
	return q
}

// ---------- hilo aparte para COM. Si una app no contesta, se abandona y se abre otro.
var hilo struct {
	sync.Mutex
	c chan func(*lector)
}

func conLector(ms int, f func(*lector)) error {
	hilo.Lock()
	if hilo.c == nil {
		c := make(chan func(*lector))
		hilo.c = c
		go func() {
			runtime.LockOSThread()
			pCoInit.Call(0, 0)
			u := &lector{}
			for g := range c {
				g(u)
			}
		}()
	}
	c := hilo.c
	hilo.Unlock()
	fin, tarde := make(chan struct{}), time.After(time.Duration(ms)*time.Millisecond)
	abandona := func() error {
		hilo.Lock()
		if hilo.c == c {
			hilo.c = nil
		}
		hilo.Unlock()
		return errors.New("esa ventana no contesta")
	}
	select {
	case c <- func(u *lector) { f(u); close(fin) }:
	case <-tarde:
		return abandona()
	}
	select {
	case <-fin:
		return nil
	case <-tarde:
		return abandona()
	}
}

var vistas sync.Map // navegadores que ya despertaron su lista de elementos

func elementos() ([]elem, error) {
	h := hFrente()
	lee := func() (o []elem, err error) {
		var r []elem
		if err = conLector(6500, func(u *lector) { r = u.ventana(h) }); err == nil {
			o = r
		}
		return
	}
	o, err := lee()
	if _, ya := vistas.LoadOrStore(h, true); !ya && err == nil && strings.HasPrefix(clase(h), "Chrome_WidgetWin") {
		time.Sleep(800 * time.Millisecond) // la primera vez, estas apps apenas están armando su lista
		if q, e := lee(); e == nil && len(q) > len(o) {
			o = q
		}
	}
	return o, err
}

func elemEn(x, y int) *elem {
	var q *elem
	if conLector(2500, func(u *lector) {
		if !u.abre() {
			return
		}
		p := new(uintptr)
		if u.a.llama(7, uintptr(uint64(uint32(int32(x)))|uint64(uint32(int32(y)))<<32), uintptr(unsafe.Pointer(p))) == 0 && *p != 0 {
			e := com(*p)
			q = u.suelto(e)
			e.suelta()
		}
	}) != nil {
		return nil
	}
	return q
}

// foco dice el nombre del campo donde se va a escribir y si es de contraseña.
func foco() (string, bool) {
	var q *elem
	if conLector(2500, func(u *lector) {
		if !u.abre() {
			return
		}
		p := new(uintptr)
		if u.a.llama(8, uintptr(unsafe.Pointer(p))) == 0 && *p != 0 {
			e := com(*p)
			q = u.suelto(e)
			e.suelta()
		}
	}) != nil || q == nil {
		return "", false
	}
	return q.N, q.P
}

// appsInstaladas lee la carpeta Aplicaciones de Windows, que incluye las de la tienda.
func appsInstaladas() []app {
	res := make(chan []app, 1)
	go func() {
		runtime.LockOSThread()
		defer runtime.UnlockOSThread()
		pCoInit.Call(0, 2)
		defer pCoFin.Call()
		var o []app
		defer func() { res <- o }()
		p := new(uintptr)
		f := shell.NewProc("SHCreateItemFromParsingName")
		if f.Find() != nil {
			return
		}
		if r, _, _ := f.Call(uintptr(unsafe.Pointer(u16("shell:AppsFolder"))), 0, uintptr(unsafe.Pointer(&iidItem)), uintptr(unsafe.Pointer(p))); uint32(r) != 0 || *p == 0 {
			return
		}
		carpeta := com(*p)
		defer carpeta.suelta()
		*p = 0
		if carpeta.llama(3, 0, uintptr(unsafe.Pointer(&bhidEnum)), uintptr(unsafe.Pointer(&iidEnum)), uintptr(unsafe.Pointer(p))) != 0 || *p == 0 {
			return
		}
		lista := com(*p)
		defer lista.suelta()
		nombre := func(c com, k uint32) string {
			q := new(uintptr)
			if c.llama(5, uintptr(k), uintptr(unsafe.Pointer(q))) != 0 || *q == 0 {
				return ""
			}
			defer pLibera.Call(*q)
			return deUTF16(*q)
		}
		for i := 0; i < 3000; i++ {
			*p = 0
			if lista.llama(3, 1, uintptr(unsafe.Pointer(p)), 0) != 0 || *p == 0 {
				return
			}
			c := com(*p)
			if n, id := nombre(c, 0), nombre(c, 0x80018001); n != "" && id != "" {
				o = append(o, app{n, `shell:AppsFolder\` + id})
			}
			c.suelta()
		}
	}()
	select {
	case o := <-res:
		return o
	case <-time.After(9 * time.Second):
		return nil
	}
}
