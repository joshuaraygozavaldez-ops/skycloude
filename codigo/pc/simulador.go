//go:build simula || (!windows && !darwin && !linux)

package main

import (
	"errors"
	"fmt"
	"os"
	"path/filepath"
	"strings"
	"sync"
)

// Una computadora de mentira. Sirve para probar Skycloude sin Windows ni Mac: las pruebas dicen qué hay en la
// pantalla, y aquí se apunta cada cosa que el programa habría hecho. No se incluye en lo que se descarga.

const so = "simulador"

type simulada struct {
	sync.Mutex
	hechos   []string // lo que se hizo, en orden
	pregunto []string // lo que se le preguntó a la persona
	dice     bool     // qué contesta la persona
	frente   ventana
	punto    *ventana // si no es nil, la ventana que hay debajo de cualquier punto
	els      []elem
	alTocar  func(x, y int) // para que un clic cambie la pantalla
	enFoco   string
	secreto  bool
	mouse    bool
	secretos map[string]string
	avisos   []string
	abiertas []ventana
}

var sim = &simulada{dice: true, secretos: map[string]string{}}

func (s *simulada) apunta(f string, a ...any) error {
	s.Lock()
	defer s.Unlock()
	s.hechos = append(s.hechos, fmt.Sprintf(f, a...))
	return nil
}

func iniciar()                {}
func pantallaTam() (int, int) { return 1920, 1080 }
func marcar()                 {}
func tomado() bool            { sim.Lock(); defer sim.Unlock(); return sim.mouse }
func movido() bool            { return false }

func clic(x, y, veces int, der bool, ms int) error {
	b := "clic"
	if der {
		b = "clic derecho"
	}
	sim.apunta("%s %d,%d ×%d", b, x, y, veces)
	sim.Lock()
	f := sim.alTocar
	sim.Unlock()
	if f != nil {
		f(x, y)
	}
	return nil
}
func arrastrar(x, y, x2, y2, ms int) error {
	return sim.apunta("arrastra %d,%d a %d,%d", x, y, x2, y2)
}
func rueda(arriba bool, x, y int, en bool) error {
	return sim.apunta("rueda arriba=%v", arriba)
}
func atajo(n string) string {
	return map[string]string{"atras": "alt+izquierda", "escritorio": "win+d", "ventanas": "alt+tab", "ejemplo": "ctrl+c"}[n]
}
func combo(s string) error                        { return sim.apunta("teclas %s", s) }
func teclear(s string, seguir func() error) error { return sim.apunta("escribe %s", s) }
func volumenA(n int) error                        { return sim.apunta("volumen %d", n) }
func volumenMas(sube bool) error                  { return sim.apunta("volumen sube=%v", sube) }
func multimedia(k string) error                   { return sim.apunta("música %s", k) }
func frente() ventana                             { sim.Lock(); defer sim.Unlock(); return sim.frente }
func sonando() (rola, bool) {
	sim.Lock()
	defer sim.Unlock()
	if t := os.Getenv("SKYCLOUDE_SUENA"); t != "" {
		return rolaEn([]ventana{{"spotify", t}})
	}
	return rolaEn(sim.abiertas)
}
func revisaFlecha()                                {}
func ventanas() []string                           { return nil }
func enfocar(q string) (string, error)             { return q, sim.apunta("ventana %s", q) }
func abrir(t string) error                         { return sim.apunta("abre %s", t) }
func capturar() ([]byte, int, int, float64, error) { return []byte("foto"), 960, 540, 2, nil }
func demo()                                        { sim.apunta("demostración") }
func arrancar(string) error                        { return nil }
func permisos() map[string]any                     { return nil }
func pedirPermiso(string)                          {}
func abrirPanel(u string) error                    { fmt.Println(u); return nil }
func guardarClave(k string) error                  { return guardarSecreto("clave", k) }
func leerClave() string                            { return leerSecreto("clave") }
func destino() string                              { return filepath.Join(dirDatos(), "skycloude") }

func enPunto(x, y int) ventana {
	sim.Lock()
	defer sim.Unlock()
	if sim.punto != nil {
		return *sim.punto
	}
	return sim.frente
}

func avisar(t string, mal bool) {
	sim.Lock()
	defer sim.Unlock()
	sim.avisos = append(sim.avisos, t)
}

func preguntar(t string) bool {
	sim.Lock()
	defer sim.Unlock()
	sim.pregunto = append(sim.pregunto, t)
	return sim.dice
}

func elementos() ([]elem, error) {
	sim.Lock()
	defer sim.Unlock()
	return append([]elem(nil), sim.els...), nil
}

func elemEn(x, y int) *elem {
	sim.Lock()
	defer sim.Unlock()
	var m *elem
	for i := range sim.els {
		if e := sim.els[i]; e.dentro(x, y) && (m == nil || e.W*e.H < m.W*m.H) {
			m = &e
		}
	}
	return m
}

func foco() (string, bool) {
	sim.Lock()
	defer sim.Unlock()
	return sim.enFoco, sim.secreto
}

func abrirApp(q string) (string, error) {
	if strings.Contains(norm(q), "no existe") {
		return "", errors.New("no encontré esa app: " + q)
	}
	return q, sim.apunta("app %s", q)
}

func guardarSecreto(n, k string) error {
	sim.Lock()
	defer sim.Unlock()
	sim.secretos[n] = k
	return nil
}
func leerSecreto(n string) string { sim.Lock(); defer sim.Unlock(); return sim.secretos[n] }

func dirDatos() string {
	if d := os.Getenv("SKYCLOUDE_DATOS"); d != "" {
		return d
	}
	return filepath.Join(os.TempDir(), "skycloude-simulador")
}

func carpetasClaude() []string {
	if d := os.Getenv("SKYCLOUDE_CLAUDE"); d != "" {
		return []string{d}
	}
	return nil
}
