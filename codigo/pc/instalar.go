package main

import (
	"bytes"
	"encoding/json"
	"errors"
	"fmt"
	"os"
	"path/filepath"
	"strings"
	"time"
)

// Conexión con la app de Claude: agrega Skycloude a su lista de conectores locales.

const (
	entrada = "Skycloude"
	vieja   = "Vuelo 3 Windows" // la versión anterior de este mismo programa
)

func esDir(p string) bool { i, e := os.Stat(p); return e == nil && i.IsDir() }

func leerConfig(p string) (map[string]any, []byte, error) {
	m := map[string]any{}
	b, e := os.ReadFile(p)
	if os.IsNotExist(e) {
		return m, nil, nil
	}
	if e != nil {
		return nil, nil, e
	}
	t := bytes.TrimSpace(bytes.TrimPrefix(b, []byte("\xef\xbb\xbf")))
	if len(t) == 0 {
		return m, b, nil
	}
	d := json.NewDecoder(bytes.NewReader(t))
	d.UseNumber()
	if e = d.Decode(&m); e != nil || m == nil {
		return nil, nil, fmt.Errorf("El archivo de ajustes de Claude está dañado y no lo toqué:\n%s", p)
	}
	return m, b, nil
}

func hayClaude() bool { return len(carpetasClaude()) > 0 }

func conectado() bool {
	for _, d := range carpetasClaude() {
		if m, _, e := leerConfig(filepath.Join(d, "claude_desktop_config.json")); e == nil {
			if s, ok := m["mcpServers"].(map[string]any); ok && s[entrada] != nil {
				return true
			}
		}
	}
	return false
}

func conectar(poner bool) error {
	dirs := carpetasClaude()
	if len(dirs) == 0 {
		return errors.New("No encontré la app de Claude en esta computadora. Instálala desde claude.ai/download, ábrela una vez e inténtalo de nuevo.")
	}
	type cambio struct {
		p        string
		old, new []byte
	}
	var cs []cambio
	for _, d := range dirs {
		p := filepath.Join(d, "claude_desktop_config.json")
		m, old, e := leerConfig(p)
		if e != nil {
			return e
		}
		s, ok := m["mcpServers"].(map[string]any)
		if !ok {
			if m["mcpServers"] != nil {
				return fmt.Errorf("Los ajustes de Claude tienen un formato que no conozco y no los toqué:\n%s", p)
			}
			s = map[string]any{}
		}
		if _, hay := s[entrada]; !poner && !hay {
			continue
		}
		delete(s, vieja)
		if poner {
			s[entrada] = map[string]any{"command": destino(), "args": []string{"--mcp"}}
		} else {
			delete(s, entrada)
		}
		m["mcpServers"] = s
		var b bytes.Buffer
		enc := json.NewEncoder(&b)
		enc.SetEscapeHTML(false)
		enc.SetIndent("", "  ")
		if e := enc.Encode(m); e != nil {
			return e
		}
		cs = append(cs, cambio{p, old, b.Bytes()})
	}
	if poner {
		if e := copiarme(); e != nil {
			return e
		}
	}
	for _, c := range cs {
		if c.old != nil {
			if e := os.WriteFile(c.p+".antes-de-skycloude-"+time.Now().Format("20060102-150405"), c.old, 0o600); e != nil {
				return e
			}
		}
		tmp := c.p + ".skycloude.tmp"
		if e := os.WriteFile(tmp, c.new, 0o600); e != nil {
			return e
		}
		if e := os.Rename(tmp, c.p); e != nil {
			return e
		}
	}
	return nil
}

// copiarme deja el programa en una carpeta fija, para que Claude lo encuentre aunque borres la descarga.
func copiarme() error {
	yo, e := os.Executable()
	if e != nil {
		return e
	}
	if r, e := filepath.EvalSymlinks(yo); e == nil {
		yo = r
	}
	if strings.EqualFold(yo, destino()) {
		return nil
	}
	b, e := os.ReadFile(yo)
	if e != nil {
		return e
	}
	if ya, e := os.ReadFile(destino()); e == nil && bytes.Equal(ya, b) {
		return nil
	}
	if e = os.MkdirAll(filepath.Dir(destino()), 0o755); e != nil {
		return e
	}
	tmp := destino() + ".nuevo"
	if e = os.WriteFile(tmp, b, 0o755); e != nil {
		return e
	}
	if e = os.Rename(tmp, destino()); e != nil {
		os.Remove(tmp)
		return errors.New("No pude actualizar Skycloude porque Claude lo está usando. Cierra Claude por completo (también junto al reloj) e inténtalo otra vez.")
	}
	return nil
}
