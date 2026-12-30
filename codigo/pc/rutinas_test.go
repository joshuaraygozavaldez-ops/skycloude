//go:build simula || (!windows && !darwin && !linux)

package main

import (
	"context"
	"errors"
	"os"
	"reflect"
	"strings"
	"testing"
)

func TestRutinas(t *testing.T) {
	limpiaSim(t)
	r := rutina{Nombre: "  Modo   estudio ", Pasos: []pasoR{{T: "abre la calculadora"}, {T: "  "}, {T: "set volume to 30", E: "pon volumen al 30"}}}
	if err := ponRutina("", r); err != nil {
		t.Fatal(err)
	}
	l, err := leerRutinas()
	if err != nil || len(l) != 1 || l[0].Nombre != "Modo estudio" || len(l[0].Pasos) != 2 {
		t.Fatalf("%+v %v", l, err)
	}
	for _, o := range []string{"modo estudio", "Oye Skycloude, activa el modo estudio por favor", "Modo Estudio!", "pon el modo estudio", "estudio", "corre estudio", "start study"} {
		if (buscarRutina(l, o) != nil) != (o != "start study") {
			t.Errorf("%q", o)
		}
	}
	for _, o := range []string{"abre estudio", "busca estudio", "pon estudio", "modo", ""} {
		if buscarRutina(l, o) != nil {
			t.Errorf("%q no es la rutina", o)
		}
	}
	if buscarRutina([]rutina{{Nombre: "Study mode"}}, "start study mode") == nil || buscarRutina([]rutina{{Nombre: "Study"}}, "run my study routine") == nil {
		t.Error("en inglés")
	}
	for _, x := range []rutina{{Nombre: "", Pasos: r.Pasos}, {Nombre: "¡!", Pasos: r.Pasos}, {Nombre: "Vacía"}, {Nombre: "rutina estudio", Pasos: r.Pasos}, {Nombre: "Larga", Pasos: make([]pasoR, 0)}, {Nombre: "Muchas", Pasos: repite(13)}, {Nombre: "Letras", Pasos: []pasoR{{T: strings.Repeat("a", 301)}}}} {
		if ponRutina("", x) == nil {
			t.Errorf("no debió guardar %+v", x)
		}
	}
	if err = ponRutina("Modo estudio", rutina{Nombre: "Tarea", Pasos: repite(12)}); err != nil {
		t.Fatal(err)
	}
	if l, _ = leerRutinas(); len(l) != 1 || l[0].Nombre != "Tarea" {
		t.Errorf("%+v", l)
	}
	if i, _ := os.Stat(archivoRutinas()); i.Mode().Perm() != 0o600 {
		t.Errorf("permisos %v", i.Mode())
	}
	if borrarRutina("Tarea") != nil || borrarRutina("Tarea") == nil {
		t.Error("borrar")
	}
	// un archivo dañado no se pisa: podría traer las rutinas de alguien
	os.WriteFile(archivoRutinas(), []byte(`[{"nombre":`), 0o600)
	if ponRutina("", r) == nil {
		t.Error("pisó un archivo dañado")
	}
	if b, _ := os.ReadFile(archivoRutinas()); string(b) != `[{"nombre":` {
		t.Errorf("%s", b)
	}
}

func repite(n int) (p []pasoR) {
	for i := 0; i < n; i++ {
		p = append(p, pasoR{T: "sube el volumen"})
	}
	return
}

func TestCorrerRutina(t *testing.T) {
	limpiaSim(t)
	r := rutina{"Prueba", []pasoR{{T: "abre la calculadora"}, {T: "abre app que no existe"}, {T: "open notes and write", E: ""}, {T: "turn it up", E: "sube el volumen"}}}
	var penso []string
	x, err := correrRutina(context.Background(), r, nil, func(string, string) {}, func(_ context.Context, p pasoR) (string, error) { penso = append(penso, p.T); return "ok", nil })
	if err != nil || x != "Hice 3 de 4 en «Prueba»." {
		t.Errorf("%q %v", x, err)
	}
	if h := hechos(); !reflect.DeepEqual(h, []string{"app calculadora", "volumen sube=true"}) || !reflect.DeepEqual(penso, []string{"open notes and write"}) {
		t.Errorf("%q %q", h, penso)
	}
	// si la IA no pudo o la persona frenó, lo que sigue no se hace
	limpiaSim(t)
	if _, err = correrRutina(context.Background(), r, nil, func(string, string) {}, func(context.Context, pasoR) (string, error) { return "", errTomado }); !errors.Is(err, errTomado) {
		t.Error(err)
	}
	if h := hechos(); len(h) != 1 {
		t.Errorf("%q", h)
	}
	ctx, fin := context.WithCancel(context.Background())
	fin()
	if _, err = correrRutina(ctx, r, nil, func(string, string) {}, nil); !errors.Is(err, errAlto) {
		t.Error(err)
	}
}
