package main

import (
	"encoding/json"
	"errors"
	"os"
	"path/filepath"
	"strings"
	"sync"
)

// Las letras que pega la persona para verlas en grande. Skycloude no las baja de ningún lado ni las manda a
// nadie: se quedan en esta computadora.

const (
	maxLetra   = 12000 // letras de una canción
	maxGuardar = 400   // canciones
)

var muLetras sync.Mutex

func archivoLetras() string { return filepath.Join(dirDatos(), "letras.json") }

func leerLetras() (map[string]string, error) {
	m := map[string]string{}
	b, err := os.ReadFile(archivoLetras())
	if os.IsNotExist(err) {
		return m, nil
	}
	if err == nil {
		err = json.Unmarshal(b, &m)
	}
	return m, err
}

func leerLetra(k string) string {
	muLetras.Lock()
	defer muLetras.Unlock()
	m, _ := leerLetras()
	return m[k]
}

func ponLetra(k, t string) error {
	muLetras.Lock()
	defer muLetras.Unlock()
	m, err := leerLetras()
	t = strings.TrimSpace(t)
	if err != nil || k == "" || len([]rune(k)) > 220 || len([]rune(t)) > maxLetra+2000 || m[k] == "" && len(m) >= maxGuardar {
		return errors.New("No pude guardar la letra en este aparato.")
	}
	if t == "" {
		delete(m, k)
	} else {
		m[k] = t
	}
	b, _ := json.Marshal(m)
	if escribe(archivoLetras(), b) != nil {
		return errors.New("No pude guardar la letra en este aparato.")
	}
	return nil
}
