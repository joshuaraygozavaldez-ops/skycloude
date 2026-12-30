//go:build simula || (!windows && !darwin && !linux)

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
	// la lista crece con cada versión: se revisa el orden y que no salga ninguna que todavía no se suelta
	nueva, vieja := l[0], l[len(l)-1]
	if n := num(juntaVersiones(nueva, b)); len(n) != len(l) || n[0] != nueva.C || n[len(n)-1] != vieja.C {
		t.Errorf("%v", n)
	}
	if n := num(juntaVersiones(vieja, b)); len(n) != 1 || n[0] != vieja.C {
		t.Errorf("aparece una que todavía no sale: %v", n)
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
