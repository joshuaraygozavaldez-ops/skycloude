//go:build windows

package main

import (
	"encoding/binary"
	"encoding/json"
	"os"
	"runtime"
	"sync"
	"time"
	"unsafe"
)

// capa es una ventana transparente que va encima de todo y deja pasar los clics. Ahí se pinta la
// estela mientras Skycloude mueve el mouse; el resto del tiempo no existe.
type capaT struct {
	mu     sync.Mutex
	viva   bool
	hwnd   uintptr
	puntos []pt
	toques []toque
	hasta  time.Time
	pide   chan struct{}
}

var capa capaT

func leeAjustes() ajustes {
	a := ajustes{Estela: "puntos"}
	if b, err := os.ReadFile(archivoCfg()); err == nil {
		json.Unmarshal(b, &a)
	}
	return a
}

// animaciones dice si Windows tiene prendidos los efectos de animación
func animaciones() bool {
	si := int32(1)
	user.NewProc("SystemParametersInfoW").Call(0x1042, 0, uintptr(unsafe.Pointer(&si)), 0)
	return si != 0
}

func (c *capaT) despierta() {
	if !c.viva {
		c.viva = true
		go c.hilo()
	}
}

// pasa avisa por dónde va el mouse; toca, dónde hizo clic.
func (c *capaT) pasa(x, y int) {
	c.mu.Lock()
	defer c.mu.Unlock()
	c.puntos = append(c.puntos, pt{float64(x), float64(y)})
	c.hasta = time.Now().Add(70 * time.Millisecond)
	c.despierta()
}

func (c *capaT) toca(x, y int) {
	c.mu.Lock()
	defer c.mu.Unlock()
	c.toques = append(c.toques, toque{x: float64(x), y: float64(y)})
	c.despierta()
}

// aparta quita la estela antes de una captura, para que la IA vea la pantalla limpia.
func (c *capaT) aparta() {
	c.mu.Lock()
	if !c.viva {
		c.mu.Unlock()
		return
	}
	ya := make(chan struct{})
	c.pide = ya
	c.mu.Unlock()
	select {
	case <-ya:
	case <-time.After(150 * time.Millisecond):
	}
	if p := dwm.NewProc("DwmFlush"); p.Find() == nil {
		p.Call()
	}
}

func (c *capaT) es(h uintptr) bool {
	c.mu.Lock()
	defer c.mu.Unlock()
	return h != 0 && h == c.hwnd
}

func (c *capaT) hilo() {
	runtime.LockOSThread()
	defer runtime.UnlockOSThread()
	adios := false // true si ya avisó que se va; entonces puede haber otro hilo y no se toca nada
	defer func() {
		if adios {
			return
		}
		c.mu.Lock()
		c.viva, c.hwnd = false, 0
		if c.pide != nil {
			close(c.pide)
			c.pide = nil
		}
		c.mu.Unlock()
	}()
	vacia := func() { c.mu.Lock(); c.puntos, c.toques = nil, nil; c.mu.Unlock() }
	if !animaciones() {
		vacia()
		return
	}
	w, h := pantallaTam()
	// encima, sin foco, sin botón en la barra, por capas y transparente a los clics
	v, _, _ := user.NewProc("CreateWindowExW").Call(0x8|0x20|0x80|0x80000|0x8000000, uintptr(unsafe.Pointer(u16("Static"))), 0, 0x80000000, 0, 0, 1, 1, 0, 0, 0, 0)
	dc, _, _ := gdi.NewProc("CreateCompatibleDC").Call(0)
	if v == 0 || dc == 0 || w < 1 || h < 1 {
		vacia()
		return
	}
	defer user.NewProc("DestroyWindow").Call(v)
	defer gdi.NewProc("DeleteDC").Call(dc)
	ppp, _, _ := gdi.NewProc("GetDeviceCaps").Call(dc, 88)
	hd := make([]byte, 44)
	le := binary.LittleEndian
	le.PutUint32(hd, 40)
	le.PutUint32(hd[4:], uint32(w))
	le.PutUint32(hd[8:], uint32(int32(-h)))
	le.PutUint16(hd[12:], 1)
	le.PutUint16(hd[14:], 32)
	var bits unsafe.Pointer
	bmp, _, _ := gdi.NewProc("CreateDIBSection").Call(dc, uintptr(unsafe.Pointer(&hd[0])), 0, uintptr(unsafe.Pointer(&bits)), 0, 0)
	if bmp == 0 || bits == nil {
		vacia()
		return
	}
	sel := gdi.NewProc("SelectObject")
	antes, _, _ := sel.Call(dc, bmp)
	defer func() { sel.Call(dc, antes); gdi.NewProc("DeleteObject").Call(bmp) }()
	c.mu.Lock()
	c.hwnd = v
	c.mu.Unlock()

	l := &lienzo{px: unsafe.Slice((*uint32)(bits), w*h), w: w, h: h, x0: w, y0: h}
	var (
		e       *estela
		mira    = user.NewProc("PeekMessageW")
		manda   = user.NewProc("DispatchMessageW")
		actua   = user.NewProc("UpdateLayeredWindow")
		muestra = user.NewProc("ShowWindow")
		encima  = user.NewProc("SetWindowPos")
		msg     [48]byte
		mezcla  = uint32(0x01FF0000) // alfa por pixel, opacidad completa
		visible bool
		volaba  bool
		ult     = time.Now()
		uso     = time.Now()
	)
	for {
		for {
			if r, _, _ := mira.Call(uintptr(unsafe.Pointer(&msg)), 0, 0, 0, 1); r == 0 {
				break
			}
			manda.Call(uintptr(unsafe.Pointer(&msg)))
		}
		ya := time.Now()
		dt := min(.05, ya.Sub(ult).Seconds())
		ult = ya
		c.mu.Lock()
		ps, ts, vuela, pide := c.puntos, c.toques, ya.Before(c.hasta), c.pide
		c.puntos, c.toques, c.pide = nil, nil, nil
		c.mu.Unlock()
		if a := len(ps) > 0 && !volaba; a || e == nil { // al despegar se vuelve a leer qué estela eligió
			if q := leeAjustes(); e == nil || q.Estela != e.cual || q.Color != e.col {
				e = nuevaEstela(q.Estela, q.Color, float64(max(ppp, 96))/96)
			}
		}
		volaba = vuela
		if pide != nil {
			e = nuevaEstela(e.cual, e.col, e.d)
			l.limpia()
			muestra.Call(v, 0)
			visible = false
			close(pide)
			time.Sleep(60 * time.Millisecond)
			continue
		}
		e.toques = append(e.toques, ts...)
		e.anda(dt, ps, vuela)
		l.limpia()
		e.pinta(l)
		if l.x0 < l.x1 && l.y0 < l.y1 {
			gdi.NewProc("GdiFlush").Call()
			en, tam := punto{int32(l.x0), int32(l.y0)}, punto{int32(l.x1 - l.x0), int32(l.y1 - l.y0)}
			actua.Call(v, 0, uintptr(unsafe.Pointer(&en)), uintptr(unsafe.Pointer(&tam)), dc, uintptr(unsafe.Pointer(&en)), 0, uintptr(unsafe.Pointer(&mezcla)), 2)
			if !visible {
				muestra.Call(v, 8)                            // sin robar el foco
				encima.Call(v, ^uintptr(0), 0, 0, 0, 0, 0x13) // encima de todo, sin moverla
				visible = true
			}
			uso = ya
		} else {
			if visible {
				muestra.Call(v, 0)
				visible = false
			}
			if vuela {
				uso = ya
			}
			c.mu.Lock()
			if ya.Sub(uso) > 3*time.Second && len(c.puntos)+len(c.toques) == 0 { // ya nadie la usa: se va
				c.viva, c.hwnd, adios = false, 0, true
				if c.pide != nil {
					close(c.pide)
					c.pide = nil
				}
				c.mu.Unlock()
				return
			}
			c.mu.Unlock()
		}
		time.Sleep(max(4*time.Millisecond, 15*time.Millisecond-time.Since(ya)))
	}
}
