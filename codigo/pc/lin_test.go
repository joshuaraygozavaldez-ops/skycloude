//go:build linux && !simula

package main

import (
	"bytes"
	"errors"
	"image/jpeg"
	"os"
	"os/exec"
	"strings"
	"testing"
	"time"
)

// Pruebas en un escritorio de verdad (Xvfb con openbox y D-Bus). Ver .github/workflows/pruebas.yml. Sin pantalla, se saltan.

func pantalla(t *testing.T) {
	t.Helper()
	if os.Getenv("DISPLAY") == "" || os.Getenv("SKYCLOUDE_ESCRITORIO") == "" {
		t.Skip("sin escritorio")
	}
}

func hasta(t *testing.T, que string, f func() bool) {
	t.Helper()
	for i := 0; i < 80; i++ {
		if f() {
			return
		}
		time.Sleep(100 * time.Millisecond)
	}
	t.Fatal("nunca pasó: " + que)
}

func TestPartes(t *testing.T) {
	for s, q := range map[string]string{`spotify %U`: "spotify", `"/opt/mi app/x" --a="b c" %f`: "/opt/mi app/x|--a=b c", `env A=1 prog 100%%`: "env|A=1|prog|100%", `a "di \"hola\""`: `a|di "hola"`} {
		if r := strings.Join(partes(s), "|"); r != q {
			t.Errorf("%s: %s", s, r)
		}
	}
}

func TestReglasEnLinux(t *testing.T) {
	for _, n := range []string{"gnome-terminal-server", "org.gnome.ptyxis", "konsole", "xterm", "kitty", "com.mitchellh.ghostty", "tilix"} {
		if !reTermL.MatchString(n) {
			t.Error("no reconoce la terminal " + n)
		}
	}
	for _, n := range []string{"spotify", "firefox", "libreoffice-writer", "code", "org.gnome.nautilus"} {
		if reTermL.MatchString(n) {
			t.Error("confunde con una terminal " + n)
		}
	}
	if reservada(ventana{App: clases["keepass2"]}) == "" || reservada(ventana{App: clases["seahorse"]}) == "" {
		t.Error("no cuida los programas de contraseñas")
	}
}

func TestEscritorio(t *testing.T) {
	pantalla(t)
	if w, h := pantallaTam(); w != 1280 || h != 800 {
		t.Fatal(w, h)
	}
	c := exec.Command(piton(), "recursos/prueba_linux.py")
	o := &bytes.Buffer{}
	c.Stdout, c.Stderr = o, os.Stderr
	if err := c.Start(); err != nil {
		t.Fatal(err)
	}
	defer c.Process.Kill()
	hasta(t, "se abre la ventana", func() bool { return strings.Contains(frente().Titulo, "Ventana de prueba") })
	t.Log("frente", frente(), ventanas())
	var l []elem
	hasta(t, "se leen los botones", func() bool { l, _ = elementos(); return len(l) >= 3 })
	b, e, p := elem{}, elem{}, elem{}
	for _, q := range l {
		t.Logf("%+v", q)
		switch {
		case q.N == "Tócame":
			b = q
		case q.P:
			p = q
		case q.edita():
			e = q
		}
	}
	if b.W == 0 || e.W == 0 || p.W == 0 {
		t.Fatal("faltan cosas", l)
	}
	if v := enPunto(b.X+b.W/2, b.Y+b.H/2); !strings.Contains(v.Titulo, "Ventana de prueba") {
		t.Error("en ese punto hay", v)
	}
	if err := clic(b.X+b.W/2, b.Y+b.H/2, 1, false, 20); err != nil {
		t.Fatal(err)
	}
	hasta(t, "el clic", func() bool { return strings.Contains(o.String(), "tocado") })
	clic(b.X+b.W/2, b.Y+b.H/2, 1, true, 20)
	hasta(t, "el clic derecho", func() bool { return strings.Contains(o.String(), "derecho") })
	clic(e.X+e.W/2, e.Y+e.H/2, 1, false, 20)
	time.Sleep(200 * time.Millisecond)
	q := "Hola, ¿qué tal? Ñandú 100% @#$ «ok» 😀 日本"
	if err := teclear(q, func() error { return nil }); err != nil {
		t.Fatal(err)
	}
	hasta(t, "escribe con acentos y emojis", func() bool { return strings.Contains(o.String(), "texto "+q+"\n") })
	if err := combo("ctrl+a"); err != nil {
		t.Fatal(err)
	}
	combo("borrar")
	hasta(t, "ctrl+a y borrar", func() bool { return strings.HasSuffix(o.String(), "texto \n") })
	para := errors.New("alto")
	if err := teclear(strings.Repeat("a", 60), func() error { return para }); err != para {
		t.Error("no se detiene", err)
	}
	clic(p.X+p.W/2, p.Y+p.H/2, 1, false, 20)
	hasta(t, "ve que es una contraseña", func() bool { _, si := foco(); return si })
	f, w, h, k, err := capturar()
	if err != nil || w != 1280 || h != 800 || k != 1 {
		t.Fatal(err, w, h, k)
	}
	im, err := jpeg.Decode(bytes.NewReader(f))
	if err != nil {
		t.Fatal(err)
	}
	r, g, a, _ := im.At(e.X+e.W-40, e.Y+e.H+190).RGBA()
	t.Log("color", r>>8, g>>8, a>>8, len(f))
	if r>>8 < 200 || g>>8 > 60 || a>>8 > 60 {
		t.Error("la captura no trae el cuadro rojo", r>>8, g>>8, a>>8)
	}
	marcar()
	if tomado() || movido() {
		t.Error("nadie movió el mouse")
	}
	exec.Command("xdotool", "mousemove", "5", "5").Run()
	if !tomado() {
		t.Error("no se dio cuenta de que tomaste el mouse")
	}
	if v, err := enfocar("ventana de prueba"); err != nil {
		t.Error(v, err)
	}
}

func TestLlavero(t *testing.T) {
	pantalla(t)
	k := "sk-ant-api03-" + strings.Repeat("aB3_", 24)
	if err := guardarClave(k); err != nil {
		t.Fatal(err)
	}
	if leerClave() != k {
		t.Error("no la leyó igual")
	}
	if err := guardarClave(""); err != nil || leerClave() != "" {
		t.Error("no la borró", err)
	}
}

func TestMusicaMPRIS(t *testing.T) {
	pantalla(t)
	c := exec.Command(piton(), "recursos/prueba_linux.py", "musica")
	o := &bytes.Buffer{}
	c.Stdout, c.Stderr = o, os.Stderr
	c.Start()
	defer c.Process.Kill()
	var r rola
	hasta(t, "ve qué suena", func() (ok bool) { r, ok = sonando(); return })
	if r.Titulo != "Canción de prueba" || r.Artista != "Uno, Dos" || r.De != "Prueba" {
		t.Error(r)
	}
	for _, k := range []string{"play", "next", "prev"} {
		if err := multimedia(k); err != nil {
			t.Error(k, err)
		}
	}
	hasta(t, "le llegan los botones", func() bool {
		return strings.Contains(o.String(), "PlayPause") && strings.Contains(o.String(), "Next") && strings.Contains(o.String(), "Previous")
	})
}

func TestApps(t *testing.T) {
	pantalla(t)
	for _, q := range []string{"xterm", "terminal", "no existe esta app"} {
		if n, err := abrirApp(q); err == nil {
			t.Error("abrió", n)
		}
	}
	n, err := abrirApp("editor de prueba")
	if err != nil || n != "Editor de prueba" {
		t.Fatal(n, err)
	}
	hasta(t, "se abre", func() bool { _, e := os.Stat(os.Getenv("SKYCLOUDE_ESCRITORIO") + "/abierto"); return e == nil })
}

func piton() string {
	if p := os.Getenv("PITON"); p != "" {
		return p
	}
	return "/usr/bin/python3"
}
