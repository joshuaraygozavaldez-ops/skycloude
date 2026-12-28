package main

import (
	"fmt"
	"os"
	"runtime"
	"strings"
	"time"
)

// diagnostico junta lo que hace falta para arreglar un problema. No lleva la clave, las órdenes, los nombres de
// las rutinas ni nada de la pantalla: se puede pegar en un reporte público.
func diagnostico(cfg ajustes, prov string) string {
	si := func(b bool) string { return map[bool]string{true: "sí", false: "no"}[b] }
	w, h := pantallaTam()
	var b strings.Builder
	p := func(k string, v any) { fmt.Fprintf(&b, "%s: %v\n", k, v) }
	p("Skycloude", version+" ("+so+" "+runtime.GOARCH+")")
	p("Fecha", time.Now().UTC().Format("2006-01-02 15:04 UTC"))
	p("Idioma", cfg.Idioma)
	p("Pantalla", fmt.Sprintf("%d×%d", w, h))
	p("Claude instalado", si(hayClaude()))
	p("Conectado con Claude", si(conectado()))
	if prov == "" {
		prov = "ninguna"
	}
	p("Clave propia", prov)
	p("Modelo", cfg.Modelo)
	if l, err := leerRutinas(); err != nil {
		p("Rutinas", "archivo dañado")
	} else {
		p("Rutinas", len(l))
	}
	for _, k := range []string{"accesibilidad", "pantalla"} {
		if v, ok := permisos()[k].(bool); ok {
			p("Permiso de "+k, si(v))
		}
	}
	t := "sí"
	os.MkdirAll(dirDatos(), 0o755)
	if f, err := os.CreateTemp(dirDatos(), ".prueba-*"); err != nil {
		t = "no"
	} else {
		f.Close()
		os.Remove(f.Name())
	}
	p("Puede guardar ajustes", t)
	return strings.TrimSpace(b.String())
}
