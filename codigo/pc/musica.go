package main

import (
	"regexp"
	"strings"
)

// Qué canción suena, según los títulos de las ventanas. Es solo leer lo que ya está a la vista en esta
// computadora; la historia de la canción la busca el panel, y solo si la persona lo prendió o lo pidió.

type rola struct {
	Artista string `json:"artista"`
	Titulo  string `json:"titulo"`
	De      string `json:"de"` // dónde suena
}

var (
	reNaveg   = regexp.MustCompile(`(?i)\s+[-–—]\s+(?:google chrome|chrome|microsoft\x{200b}? ?edge|microsoft edge|edge|mozilla firefox|firefox|brave|opera|vivaldi|safari|(?:personal|trabajo|work|perfil \d+|profile \d+))$`)
	reYT      = regexp.MustCompile(`^(?:\(\d+\+?\) )?(.+?) - YouTube( Music)?$`)
	reSpotWeb = regexp.MustCompile(`^(.+?) [•·] (.+?)(?: \| Spotify)?$`)
	reDos     = regexp.MustCompile(`^(.{1,80}?) [-–—] (.{1,140})$`)
	reNoRola  = regexp.MustCompile(`(?i)^(?:spotify(?: (?:free|premium))?|advertisement|anuncio|youtube(?: music)?|inicio|home)$`)
	navegador = map[string]bool{"chrome": true, "msedge": true, "firefox": true, "brave": true, "opera": true, "vivaldi": true, "safari": true, "google chrome": true, "microsoft edge": true, "brave browser": true, "arc": true}
)

// rolaDe entiende el título de una ventana. ok es false si no parece una canción.
func rolaDe(v ventana) (r rola, ok bool) {
	t := compacta(v.Titulo)
	a := norm(v.App)
	if a == "spotify" { // «Artista - Canción» mientras suena; «Spotify Premium» en pausa
		if m := reDos.FindStringSubmatch(t); m != nil && !reNoRola.MatchString(t) {
			return rola{m[1], m[2], "Spotify"}, true
		}
		return
	}
	if !navegador[a] {
		return
	}
	for i := 0; i < 3; i++ {
		t = reNaveg.ReplaceAllString(t, "")
	}
	if m := reYT.FindStringSubmatch(t); m != nil {
		if d := reDos.FindStringSubmatch(m[1]); d != nil {
			return rola{d[1], d[2], "YouTube"}, true
		}
		if m[2] != "" && !reNoRola.MatchString(m[1]) {
			return rola{"", m[1], "YouTube Music"}, true
		}
		return // un video cualquiera
	}
	if m := reSpotWeb.FindStringSubmatch(t); m != nil && !strings.Contains(t, " - ") {
		return rola{m[2], m[1], "Spotify"}, true
	}
	return
}

func rolaEn(l []ventana) (rola, bool) {
	for _, soloSpotify := range []bool{true, false} { // la app de Spotify dice la verdad: primero ella
		for _, v := range l {
			if (norm(v.App) == "spotify") == soloSpotify && reservada(v) == "" {
				if r, ok := rolaDe(v); ok {
					return r, true
				}
			}
		}
	}
	return rola{}, false
}
