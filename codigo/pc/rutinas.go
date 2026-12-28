package main

import (
	"context"
	"encoding/json"
	"errors"
	"fmt"
	"os"
	"path/filepath"
	"regexp"
	"strings"
	"sync"
)

// Rutinas: un nombre que hace muchas órdenes. «Modo estudio» puede abrir el cuaderno, poner música y bajar el volumen.
// Las escribe la persona en el panel. Se guardan en esta computadora y también las puede usar el chat de Claude.

const (
	maxRutinas = 30
	maxPasos   = 12
	maxLetras  = 300
)

type pasoR struct {
	T string `json:"t"`           // como lo escribió la persona
	E string `json:"e,omitempty"` // lo mismo en español, si lo escribió en inglés y se conoce
}

func (p pasoR) orden() string {
	if p.E != "" {
		return p.E
	}
	return p.T
}

type rutina struct {
	Nombre string  `json:"nombre"`
	Pasos  []pasoR `json:"pasos"`
}

var muRutinas sync.Mutex

func archivoRutinas() string { return filepath.Join(dirDatos(), "rutinas.json") }

// escribe guarda un archivo entero o no lo toca: si se va la luz a la mitad, queda el de antes.
func escribe(p string, b []byte) error {
	if err := os.MkdirAll(filepath.Dir(p), 0o755); err != nil {
		return err
	}
	f, err := os.CreateTemp(filepath.Dir(p), ".tmp-*")
	if err != nil {
		return err
	}
	_, err = f.Write(b)
	if e := f.Sync(); err == nil {
		err = e
	}
	if e := f.Close(); err == nil {
		err = e
	}
	if err == nil {
		err = os.Chmod(f.Name(), 0o600)
	}
	if err == nil {
		err = os.Rename(f.Name(), p)
	}
	if err != nil {
		os.Remove(f.Name())
	}
	return err
}

func leerRutinas() ([]rutina, error) {
	b, err := os.ReadFile(archivoRutinas())
	if os.IsNotExist(err) {
		return []rutina{}, nil
	}
	if err != nil {
		return []rutina{}, err
	}
	l := []rutina{}
	if err = json.Unmarshal(b, &l); err != nil || l == nil {
		return []rutina{}, errors.New("El archivo de tus rutinas está dañado y no lo toqué.")
	}
	return l, nil
}

func guardarRutinas(l []rutina) error {
	b, err := json.MarshalIndent(l, "", "  ")
	if err != nil {
		return err
	}
	if escribe(archivoRutinas(), b) != nil {
		return errors.New("No pude guardar tus rutinas en esta computadora.")
	}
	return nil
}

var (
	reModo  = regexp.MustCompile(`^(?:(?:activa|activame|inicia|empieza|corre|haz|pon|ponme|start|run|activate|begin|turn on|abre) )?(?:el |la |mi |mis |my |the )?(?:modo|rutina|routine|mode) (?:de |del )?(.+)$`)
	reModoI = regexp.MustCompile(`^(?:(?:start|run|activate|begin|turn on|abre) )?(?:my |the )?(.+) (?:mode|routine)$`)
	reCorre = regexp.MustCompile(`^(?:activa|empieza|corre|run|activate) (?:el |la |mi |my |the )?(.+)$`)
)

// apodo deja lo que distingue a una rutina: «Modo estudio», «activa el modo estudio» y «study mode» sin lo de siempre.
func apodo(d dicho) string {
	for _, re := range []*regexp.Regexp{reModo, reModoI} {
		if m := d.casa(re); m != nil {
			return m[1].llano()
		}
	}
	return d.llano()
}

// buscarRutina dice si una orden es el nombre de una rutina.
func buscarRutina(l []rutina, ordenes ...string) *rutina {
	for _, o := range ordenes {
		d := nuevoDicho(o).limpia()
		if d.vacio() {
			continue
		}
		q := []string{d.llano(), apodo(d)}
		if m := d.casa(reCorre); m != nil {
			q = append(q, m[1].llano(), apodo(m[1]))
		}
		for i := range l {
			n := nuevoDicho(l[i].Nombre).limpia()
			for _, x := range q {
				if x == n.llano() || x == apodo(n) {
					return &l[i]
				}
			}
		}
	}
	return nil
}

// revisa limpia la rutina que llega del panel y dice qué le falta.
func (r *rutina) revisa() error {
	r.Nombre = corta(compacta(r.Nombre), 40)
	if nuevoDicho(r.Nombre).limpia().vacio() {
		return errors.New("Ponle un nombre a la rutina.")
	}
	var p []pasoR
	for _, x := range r.Pasos {
		if x.T = strings.TrimSpace(x.T); x.T == "" {
			continue
		}
		if len([]rune(x.T)) > maxLetras {
			return fmt.Errorf("Un paso puede tener hasta %d letras.", maxLetras)
		}
		if len([]rune(x.E)) > 2*maxLetras {
			x.E = ""
		}
		p = append(p, x)
	}
	if len(p) == 0 {
		return errors.New("Escribe por lo menos una orden.")
	}
	if len(p) > maxPasos {
		return fmt.Errorf("Una rutina puede tener hasta %d órdenes.", maxPasos)
	}
	r.Pasos = p
	return nil
}

// ponRutina guarda una rutina nueva, o cambia la que se llamaba viejo.
func ponRutina(viejo string, r rutina) error {
	if err := r.revisa(); err != nil {
		return err
	}
	muRutinas.Lock()
	defer muRutinas.Unlock()
	l, err := leerRutinas()
	if err != nil {
		return err
	}
	lugar := -1
	mio := apodo(nuevoDicho(r.Nombre).limpia())
	for i, x := range l {
		if x.Nombre == viejo && viejo != "" {
			lugar = i
		} else if apodo(nuevoDicho(x.Nombre).limpia()) == mio {
			return errors.New("Ya tienes una rutina con ese nombre.")
		}
	}
	if lugar < 0 {
		if len(l) >= maxRutinas {
			return fmt.Errorf("Puedes tener hasta %d rutinas.", maxRutinas)
		}
		l = append(l, r)
	} else {
		l[lugar] = r
	}
	return guardarRutinas(l)
}

func borrarRutina(nombre string) error {
	muRutinas.Lock()
	defer muRutinas.Unlock()
	l, err := leerRutinas()
	if err != nil {
		return err
	}
	for i, x := range l {
		if x.Nombre == nombre {
			return guardarRutinas(append(l[:i], l[i+1:]...))
		}
	}
	return errors.New("Esa rutina ya no está.")
}

// correrRutina hace las órdenes una por una. Si una de las gratis falla, sigue con las demás;
// si falla una que pensó la IA, para, porque las que siguen pueden depender de ella.
func correrRutina(ctx context.Context, r rutina, rel *reloj, nota func(t, tipo string), piensa func(context.Context, pasoR) (string, error)) (string, error) {
	bien := 0
	for i, p := range r.Pasos {
		if i > 0 {
			duerme(ctx, entrePartes)
		}
		if ctx.Err() != nil {
			return "", errAlto
		}
		nota(p.T, "paso")
		t, ok, err := alInstante(ctx, p.orden(), rel, nota)
		if !ok {
			if t, err = piensa(ctx, p); err != nil {
				return "", err
			}
		}
		switch {
		case errors.Is(err, errAlto), errors.Is(err, errTomado), errors.Is(err, errNo):
			return "", err
		case err != nil:
			nota(mayus(err.Error()), "error")
		default:
			bien++
			nota(t, "paso")
		}
	}
	if bien < len(r.Pasos) {
		return fmt.Sprintf("Hice %d de %d en «%s».", bien, len(r.Pasos), r.Nombre), nil
	}
	return "Rutina «" + r.Nombre + "» lista.", nil
}

// rutinaParaIA hace al instante lo que se pueda desde el principio y le deja el resto a la IA que la pidió, en orden.
func rutinaParaIA(ctx context.Context, nombre string, seguir func() error) (string, error) {
	l, err := leerRutinas()
	if err != nil {
		return "", err
	}
	if strings.TrimSpace(nombre) == "" || len(l) == 0 {
		if len(l) == 0 {
			return "La persona todavía no ha guardado ninguna rutina. Se crean en el panel de Skycloude, en «Rutinas».", nil
		}
		var b strings.Builder
		b.WriteString("Rutinas guardadas:\n")
		for _, r := range l {
			fmt.Fprintf(&b, "- %s (%d pasos)\n", r.Nombre, len(r.Pasos))
		}
		return strings.TrimSpace(b.String()), nil
	}
	r := buscarRutina(l, nombre)
	if r == nil {
		return "", errors.New("no hay una rutina que se llame «" + corta(nombre, 40) + "»; llámame sin nombre para ver cuáles hay")
	}
	var b strings.Builder
	for i, p := range r.Pasos {
		if err := seguir(); err != nil {
			return b.String(), err
		}
		partes := planeaTodo(p.orden(), nil)
		if partes == nil {
			b.WriteString("Faltan estos pasos. Los escribió la persona; hazlos tú, en orden, con las demás herramientas:\n")
			for j, q := range r.Pasos[i:] {
				fmt.Fprintf(&b, "%d. %s\n", i+j+1, q.T)
			}
			return strings.TrimSpace(b.String()), nil
		}
		for _, h := range partes {
			t, err := h.haz(ctx)
			if err != nil {
				t = "no se pudo: " + err.Error()
			}
			fmt.Fprintf(&b, "%d. %s → %s\n", i+1, h.t, t)
			duerme(ctx, entrePartes)
		}
	}
	b.WriteString("Rutina completa.")
	return b.String(), nil
}
