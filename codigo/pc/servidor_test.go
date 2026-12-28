//go:build !windows && !darwin

package main

import (
	"encoding/json"
	"os"
	"testing"
)

// Las versiones que se pueden elegir: solo las firmadas y solo las que ya se soltaron.
func TestVersiones(t *testing.T) {
	b, err := os.ReadFile("../../servidor/versiones.json")
	if err != nil {
		t.Skip("falta la carpeta servidor")
	}
	var l []edicion
	if json.Unmarshal(b, &l) != nil || len(l) < 2 {
		t.Fatal("la lista de versiones está mal")
	}
	for _, e := range l {
		if !e.firmada() {
			t.Errorf("la %s no trae firma buena", e.V)
		}
	}
	num := func(l []edicion) (n []int) {
		for _, e := range l {
			n = append(n, e.C)
		}
		return
	}
	nueva, vieja := l[0], l[1]
	if n := num(juntaVersiones(nueva, b)); len(n) != 2 || n[0] != 304 || n[1] != 303 {
		t.Errorf("%v", n)
	}
	if n := num(juntaVersiones(vieja, b)); len(n) != 1 || n[0] != 303 {
		t.Errorf("la 3.4 todavía no sale y ya aparece: %v", n)
	}
	falsa := vieja
	falsa.C, falsa.V = 200, "2.0"
	j, _ := json.Marshal([]edicion{falsa, vieja, vieja})
	if n := num(juntaVersiones(nueva, j)); len(n) != 2 {
		t.Errorf("aceptó una sin firma o repetida: %v", n)
	}
	if n := num(juntaVersiones(nueva, []byte("nada"))); len(n) != 1 {
		t.Errorf("%v", n)
	}
}
