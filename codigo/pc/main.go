package main

import (
	"context"
	"encoding/json"
	"errors"
	"fmt"
	"os"
	"strings"
)

// soloUna hace una orden gratis o una rutina sin abrir el panel. Lo que hay que pensar no va aquí:
// mientras la IA trabaja, la persona tiene que poder ver la bitácora y frenarla.
func soloUna(t string) error {
	nota := func(t, _ string) { fmt.Println(tr(t)) }
	falta := errors.New("Eso lo tiene que pensar una IA: pídelo desde el panel.")
	if l, _ := leerRutinas(); len(l) > 0 {
		if r := buscarRutina(l, t); r != nil {
			_, err := correrRutina(context.Background(), *r, nil, nota, func(context.Context, pasoR) (string, error) { return "", falta })
			return err
		}
	}
	r, ok, err := alInstante(context.Background(), t, nil, nota)
	if !ok {
		return falta
	}
	if err == nil {
		nota(r, "")
	}
	return err
}

func main() {
	iniciar()
	revisaFlecha()
	a := ""
	if len(os.Args) > 1 {
		a = os.Args[1]
	}
	switch a {
	case "--mcp":
		servir(os.Stdin, os.Stdout)
	case "--conectar", "--desconectar": // sin ventanas, para quien prefiere la terminal
		if err := conectar(a == "--conectar"); err != nil {
			fmt.Fprintln(os.Stderr, err)
			os.Exit(1)
		}
	case "--diagnostico":
		var c ajustes
		if b, err := os.ReadFile(archivoCfg()); err == nil {
			json.Unmarshal(b, &c)
		}
		prov := ""
		if k := leerClave(); k != "" {
			prov = proveedor(k)
		}
		fmt.Println(diagnostico(c, prov))
	case "--orden": // para accesos directos: skycloude --orden "modo estudio"
		if err := soloUna(strings.Join(os.Args[2:], " ")); err != nil {
			fmt.Fprintln(os.Stderr, err)
			os.Exit(1)
		}
	case "--version":
		fmt.Println("Skycloude", version, "· creado por JOSHUARAY432 (@djjshf46)")
	default:
		if err := correrPanel(a != "--sin-abrir"); err != nil {
			avisar("No pude abrir el panel: "+err.Error(), true)
			os.Exit(1)
		}
	}
}
