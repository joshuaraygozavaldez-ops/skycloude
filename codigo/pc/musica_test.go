//go:build simula || (!windows && !darwin && !linux)

package main

import (
	"strings"
	"testing"
)

func TestRola(t *testing.T) {
	for _, c := range []struct{ app, titulo, artista, cancion, de string }{
		{"Spotify", "Queen - Bohemian Rhapsody - Remastered 2011", "Queen", "Bohemian Rhapsody - Remastered 2011", "Spotify"},
		{"Spotify", "Spotify Premium", "", "", ""}, {"Spotify", "Advertisement", "", "", ""},
		{"chrome", "(3) The Weeknd - Blinding Lights (Official Video) - YouTube - Google Chrome", "The Weeknd", "Blinding Lights (Official Video)", "YouTube"},
		{"msedge", "Natalia Lafourcade - Hasta la Raíz - YouTube - Personal - Microsoft\u200b Edge", "Natalia Lafourcade", "Hasta la Raíz", "YouTube"},
		{"firefox", "Hasta la Raíz - YouTube Music — Mozilla Firefox", "", "Hasta la Raíz", "YouTube Music"},
		{"chrome", "Blinding Lights • The Weeknd - Google Chrome", "The Weeknd", "Blinding Lights", "Spotify"},
		{"chrome", "Cómo hacer pan en casa - YouTube - Google Chrome", "Cómo hacer pan en casa", "", ""},
		{"chrome", "YouTube - Google Chrome", "", "", ""}, {"chrome", "Mi banco - Estado de cuenta - Google Chrome", "", "", ""}, {"winword", "Carta - Word", "", "", ""}, {"", "", "", "", ""},
	} {
		r, ok := rolaDe(ventana{c.app, c.titulo})
		if ok != (c.de != "") || ok && (r != rola{c.artista, c.cancion, c.de}) {
			t.Errorf("%q → %+v %v", c.titulo, r, ok)
		}
	}
	r, ok := rolaEn([]ventana{{"chrome", "A - B - YouTube - Google Chrome"}, {"spotify", "C - D"}})
	if !ok || r.Titulo != "D" {
		t.Errorf("primero Spotify: %+v", r)
	}
}

func TestLetras(t *testing.T) {
	limpiaSim(t)
	if leerLetra("a|b") != "" {
		t.Error("todavía no hay")
	}
	if err := ponLetra("a|b", " línea uno\nlínea dos \n"); err != nil || leerLetra("a|b") != "línea uno\nlínea dos" {
		t.Errorf("%v %q", err, leerLetra("a|b"))
	}
	if ponLetra("", "x") == nil || ponLetra("a|b", strings.Repeat("x", 20000)) == nil {
		t.Error("aceptó algo que no debía")
	}
	if ponLetra("a|b", "") != nil || leerLetra("a|b") != "" {
		t.Error("no se borró")
	}
}
