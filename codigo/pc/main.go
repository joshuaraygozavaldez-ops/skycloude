package main

import (
	"fmt"
	"os"
)

func main() {
	iniciar()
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
	case "--version":
		fmt.Println("Skycloude", version, "· creado por JOSHUARAY432 (@djjshf46)")
	default:
		if err := correrPanel(a != "--sin-abrir"); err != nil {
			avisar("No pude abrir el panel: "+err.Error(), true)
			os.Exit(1)
		}
	}
}
