//go:build windows

package main

import (
	"bytes"
	"encoding/base64"
	"image"
	"image/color"
	"image/png"
	"net/http"
	"os"
	"os/exec"
	"strings"
	"testing"
	"time"
)

// Pruebas en un Windows de verdad (o en Wine): lo que el simulador no puede comprobar.

func TestFlechaDeWindows(t *testing.T) {
	t.Setenv("LOCALAPPDATA", t.TempDir())
	im := image.NewNRGBA(image.Rect(0, 0, 192, 192))
	for i := range im.Pix {
		im.Pix[i] = 200
	}
	im.SetNRGBA(0, 0, color.NRGBA{})
	var b bytes.Buffer
	png.Encode(&b, im)
	if err := guardarFlecha("data:image/png;base64," + base64.StdEncoding.EncodeToString(b.Bytes())); err != nil {
		t.Fatal(err)
	}
	flecha.vuela()
	if flecha.puesta {
		t.Fatal("no la ha elegido y ya la puso")
	}
	os.WriteFile(archivoCfg(), []byte(`{"mia":true}`), 0o600)
	time.Sleep(1300 * time.Millisecond)
	flecha.vuela()
	flecha.mu.Lock()
	puesta := flecha.puesta
	flecha.mu.Unlock()
	if _, err := os.Stat(seniaFlecha()); !puesta || err != nil {
		t.Fatalf("Windows no aceptó el cursor: puesta=%v %v", puesta, err)
	}
	time.Sleep(1700 * time.Millisecond)
	flecha.mu.Lock()
	defer flecha.mu.Unlock()
	if _, err := os.Stat(seniaFlecha()); flecha.puesta || err == nil {
		t.Error("no devolvió la flecha de siempre")
	}
}

func TestVentanas(t *testing.T) {
	if w, h := pantallaTam(); w < 100 || h < 100 {
		t.Errorf("pantalla de %d×%d", w, h)
	}
	ventanas()
	sonando() // no se tiene que caer con lo que haya abierto
	frente()
}

func TestPanelAbre(t *testing.T) {
	d := t.TempDir()
	t.Setenv("LOCALAPPDATA", d)
	c := exec.Command(os.Args[0], "-test.run=TestAyudaPanel")
	c.Env = append(os.Environ(), "AYUDA_PANEL=1")
	s, _ := c.StdoutPipe()
	if err := c.Start(); err != nil {
		t.Fatal(err)
	}
	defer c.Process.Kill()
	l := make([]byte, 400)
	n, _ := s.Read(l)
	u := strings.TrimSpace(string(l[:n]))
	r, err := http.Get(u)
	if err != nil || r.StatusCode != 200 {
		t.Fatalf("%q: %v %v", u, r, err)
	}
	r.Body.Close()
	base, k, _ := strings.Cut(u, "?k=")
	q, _ := http.NewRequest("POST", base+"api", strings.NewReader(`{"op":"diagnostico"}`))
	q.Header.Set("X-Llave", k)
	r, err = http.DefaultClient.Do(q)
	if err != nil || r.StatusCode != 200 {
		t.Fatalf("%v %v", r, err)
	}
	r.Body.Close()
	q, _ = http.NewRequest("POST", base+"api", strings.NewReader(`{"op":"diagnostico"}`))
	if r, err = http.DefaultClient.Do(q); err != nil || r.StatusCode != 403 {
		t.Fatalf("sin llave entró: %v %v", r, err)
	}
}

func TestAyudaPanel(t *testing.T) {
	if os.Getenv("AYUDA_PANEL") != "" {
		correrPanel(false)
	}
}
