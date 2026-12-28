//go:build windows

package main

import (
	"os"
	"path/filepath"
	"sync"
	"time"
	"unsafe"
)

// Mientras Skycloude mueve el mouse, la flecha de Windows se cambia por la de la persona. Al soltar el mouse
// vuelve la de siempre. Si el programa se cierra a la mitad, la próxima vez que se abra se devuelve sola.

type flechaT struct {
	mu     sync.Mutex
	puesta bool
	hasta  time.Time
}

var flecha flechaT

func seniaFlecha() string { return filepath.Join(dirDatos(), "flecha.puesta") }

// vuela se llama en cada movimiento.
func (f *flechaT) vuela() {
	f.mu.Lock()
	defer f.mu.Unlock()
	nueva := time.Now().After(f.hasta) // solo al despegar se mira si hay que ponerla
	f.hasta = time.Now().Add(1200 * time.Millisecond)
	if f.puesta || !nueva {
		return
	}
	if a := leeAjustes(); !a.Mia || a.MiaNoMouse {
		return
	}
	if _, err := os.Stat(archivoCursor()); err != nil {
		return
	}
	ppp := uintptr(96)
	if p := user.NewProc("GetDpiForSystem"); p.Find() == nil {
		ppp, _, _ = p.Call()
	}
	t := uintptr(limita(int(48*max(ppp, 96)/96), 32, 128))
	h, _, _ := user.NewProc("LoadImageW").Call(0, uintptr(unsafe.Pointer(u16(archivoCursor()))), 2, t, t, 0x10) // un cursor, desde un archivo
	if h == 0 {
		return
	}
	os.WriteFile(seniaFlecha(), nil, 0o600)
	if r, _, _ := user.NewProc("SetSystemCursor").Call(h, 32512); r == 0 { // la flecha normal. Windows se queda con h
		os.Remove(seniaFlecha())
		return
	}
	f.puesta = true
	go f.cuida()
}

func (f *flechaT) cuida() {
	for {
		time.Sleep(150 * time.Millisecond)
		f.mu.Lock()
		if time.Now().After(f.hasta) {
			f.puesta = false
			devuelveFlecha()
			f.mu.Unlock()
			return
		}
		f.mu.Unlock()
	}
}

// devuelveFlecha le pide a Windows que vuelva a leer los cursores que eligió la persona en su sistema.
func devuelveFlecha() {
	user.NewProc("SystemParametersInfoW").Call(0x57, 0, 0, 0)
	os.Remove(seniaFlecha())
}

// revisaFlecha arregla la flecha si la última vez el programa se cerró sin devolverla.
func revisaFlecha() {
	if _, err := os.Stat(seniaFlecha()); err == nil {
		devuelveFlecha()
	}
}
