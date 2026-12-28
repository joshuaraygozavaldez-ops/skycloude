package main

import (
	"errors"
	"fmt"
	"regexp"
	"strconv"
	"strings"
	"sync"
	"time"
)

// Temporizadores y recordatorios. Viven en el programa, no en la página: suenan aunque cierres la ventana.

type alarma struct {
	ID    int    `json:"id"`
	Que   string `json:"que"`   // para qué es, o ""
	Fin   int64  `json:"fin"`   // cuándo suena, en milisegundos
	Total int64  `json:"total"` // cuánto dura, en milisegundos
}

type reloj struct {
	mu     sync.Mutex
	n      int
	l      []alarma
	anda   bool
	suena  func(alarma)
	cambia func()
	ya     func() time.Time // se cambia en las pruebas
}

func nuevoReloj(suena func(alarma), cambia func()) *reloj {
	return &reloj{suena: suena, cambia: cambia, ya: time.Now}
}

func (r *reloj) pon(d time.Duration, que string) error {
	if d < time.Second || d > 24*time.Hour {
		return errors.New("Puedo avisarte desde 1 segundo hasta 24 horas.")
	}
	r.mu.Lock()
	if len(r.l) >= 12 {
		r.mu.Unlock()
		return errors.New("Ya tienes 12 temporizadores. Quita alguno.")
	}
	r.n++
	r.l = append(r.l, alarma{r.n, corta(que, 80), r.ya().Add(d).UnixMilli(), d.Milliseconds()})
	if !r.anda {
		r.anda = true
		go r.gira()
	}
	r.mu.Unlock()
	r.cambia()
	return nil
}

// gira mira la hora de verdad cada poco. Un time.Timer se atrasa si la computadora se duerme.
func (r *reloj) gira() {
	for {
		time.Sleep(200 * time.Millisecond)
		if !r.revisa() {
			return
		}
	}
}

func (r *reloj) revisa() (quedan bool) {
	r.mu.Lock()
	t := r.ya().UnixMilli()
	var suenan, siguen []alarma
	for _, a := range r.l {
		if a.Fin <= t {
			suenan = append(suenan, a)
		} else {
			siguen = append(siguen, a)
		}
	}
	r.l = siguen
	quedan = len(siguen) > 0
	r.anda = quedan
	r.mu.Unlock()
	for _, a := range suenan {
		r.suena(a)
	}
	if len(suenan) > 0 {
		r.cambia()
	}
	return quedan
}

// quita cancela uno, o todos si id es 0. Dice cuántos quitó.
func (r *reloj) quita(id int) (n int) {
	r.mu.Lock()
	var siguen []alarma
	for _, a := range r.l {
		if id == 0 || a.ID == id {
			n++
		} else {
			siguen = append(siguen, a)
		}
	}
	r.l = siguen
	r.mu.Unlock()
	if n > 0 {
		r.cambia()
	}
	return n
}

func (r *reloj) lista() []alarma {
	r.mu.Lock()
	defer r.mu.Unlock()
	return append([]alarma{}, r.l...)
}

// ---------- entender cuánto tiempo es
var (
	cifras = map[string]float64{"un": 1, "una": 1, "uno": 1, "dos": 2, "tres": 3, "cuatro": 4, "cinco": 5, "seis": 6, "siete": 7, "ocho": 8, "nueve": 9, "diez": 10,
		"once": 11, "doce": 12, "quince": 15, "veinte": 20, "veinticinco": 25, "treinta": 30, "cuarenta": 40, "cuarenta y cinco": 45, "cincuenta": 50, "sesenta": 60, "noventa": 90}
	reTramo = func() *regexp.Regexp {
		var c []string
		for k := range cifras {
			c = append(c, k)
		}
		return regexp.MustCompile(`^(?:(\d+(?:[.,]\d+)?|media|(?:un )?cuarto de|cuarenta y cinco|` + strings.Join(c, "|") + `) ?)?(horas?|hrs?|h|minutos?|mins?|m|segundos?|segs?|s)\b(?: y (media|medio|cuarto)\b)?`)
	}()
	reUne = regexp.MustCompile(`^(?:,? y |, | con | )`)
)

// duracion lee un tiempo al principio del texto llano y dice cuántos bytes ocupó.
func duracion(s string) (d time.Duration, usa int) {
	for i := 0; i < 3; i++ {
		resto := s[usa:]
		salto := 0
		if i > 0 {
			x := reUne.FindStringIndex(resto)
			if x == nil {
				break
			}
			salto = x[1]
		}
		m := reTramo.FindStringSubmatch(resto[salto:])
		if m == nil || i > 0 && m[1] == "" {
			break
		}
		n := 1.0
		switch {
		case m[1] == "media":
			n = .5
		case strings.HasSuffix(m[1], "cuarto de"):
			n = .25
		case m[1] != "":
			if v, ok := cifras[m[1]]; ok {
				n = v
			} else {
				n, _ = strconv.ParseFloat(strings.Replace(m[1], ",", ".", 1), 64)
			}
		}
		switch m[3] {
		case "media", "medio":
			n += .5
		case "cuarto":
			n += .25
		}
		if n > 100000 {
			return 0, 0
		}
		u := time.Second
		if m[2][0] == 'h' {
			u = time.Hour
		} else if m[2][0] == 'm' {
			u = time.Minute
		}
		d += time.Duration(n * float64(u))
		usa += salto + len(m[0])
	}
	return d.Round(time.Second), usa
}

// dura lo dice con palabras: «10 minutos», «1 hora y 30 minutos».
func dura(d time.Duration) string {
	s := int(d.Seconds())
	h, m := s/3600, s/60%60
	s %= 60
	var p []string
	for _, x := range []struct {
		n int
		t string
	}{{h, "hora"}, {m, "minuto"}, {s, "segundo"}} {
		if x.n == 1 {
			p = append(p, "1 "+x.t)
		} else if x.n > 1 {
			p = append(p, fmt.Sprintf("%d %ss", x.n, x.t))
		}
	}
	if len(p) == 3 {
		return fmt.Sprintf("%d:%02d:%02d", h, m, s)
	}
	return strings.Join(p, " y ")
}

var (
	reTempo   = regexp.MustCompile(`^(?:(?:pon|ponme|crea|creame|inicia|activa|haz|dame|programa) )?(?:un |una |el |otro )?(?:temporizador|timer|cuenta regresiva|cuenta atras)(?:[ :]+(.*))?$`)
	reAvisa   = regexp.MustCompile(`^(?:avisame|recuerdame|despiertame) (.+)$`)
	reDentro  = regexp.MustCompile(`^(?:de|para|por|a|en|dentro de) `)
	reEnlace  = regexp.MustCompile(`^(?:,? ?(?:que diga|que se llame|llamado|de que|que|para|de|sobre|:) |, | )`)
	reQueEs   = regexp.MustCompile(`^(?:que |de que |de )`)
	reCancela = regexp.MustCompile(`^(?:cancela|quita|borra|elimina|deten|apaga|para) (?:el |los |mi |mis |todos los |todos mis )?(?:temporizador(?:es)?|timers?|recordatorios?|avisos?|cuenta regresiva)$`)
	reFalta   = regexp.MustCompile(`^(?:cuanto (?:tiempo )?(?:le |me )?(?:falta|queda)(?: al temporizador| en el temporizador| de tiempo| del temporizador| al timer)?|como va el temporizador)$`)
)

// tiempoYque separa «10 minutos para la pizza» en el tiempo y para qué es. También entiende «la pizza en 10 minutos».
func tiempoYque(d dicho) (time.Duration, string) {
	quita := func(d dicho, re *regexp.Regexp) dicho {
		if x := re.FindStringIndex(d.llano()); x != nil {
			return d.de(x[1], len(d.llano()))
		}
		return d
	}
	e := quita(d, reDentro)
	if t, n := duracion(e.llano()); n > 0 {
		r := e.de(n, len(e.llano()))
		if r.vacio() {
			return t, ""
		}
		if q := quita(r, reEnlace); len(q.n) < len(r.n) {
			return t, q.String()
		}
	}
	s := e.llano()
	for i := len(s) - 1; i > 0; i-- { // el último «en …» que sea un tiempo
		for _, k := range []string{" en ", " de "} {
			if !strings.HasPrefix(s[i:], k) {
				continue
			}
			if t, n := duracion(s[i+len(k):]); n > 0 && i+len(k)+n == len(s) {
				q := quita(e.de(0, len(strings.TrimSuffix(s[:i], " dentro"))), reQueEs)
				return t, strings.TrimRight(q.String(), ", ")
			}
		}
	}
	return 0, ""
}
