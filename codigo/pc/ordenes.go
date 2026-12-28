package main

import (
	"context"
	"errors"
	"fmt"
	"math/rand"
	"net/url"
	"regexp"
	"strconv"
	"strings"
	"time"
)

// Órdenes que se cumplen al instante y gratis, sin ninguna IA.
//
// planea entiende la orden y devuelve lo que habría que hacer, sin hacerlo. Así se puede saber antes de empezar
// si una orden, una cadena de órdenes o una rutina completa necesita IA o no.

var sitios = map[string][2]string{
	"youtube": {"https://www.youtube.com/", "https://www.youtube.com/results?search_query="}, "google": {"https://www.google.com/", "https://www.google.com/search?q="},
	"imagenes": {"https://images.google.com/", "https://www.google.com/search?tbm=isch&q="}, "spotify": {"https://open.spotify.com/", "https://open.spotify.com/search/"},
	"maps": {"https://www.google.com/maps", "https://www.google.com/maps/search/"}, "tiktok": {"https://www.tiktok.com/", "https://www.tiktok.com/search?q="},
	"wikipedia": {"https://es.wikipedia.org/", "https://es.wikipedia.org/w/index.php?search="}, "netflix": {"https://www.netflix.com/", "https://www.netflix.com/search?q="},
	"twitch": {"https://www.twitch.tv/", "https://www.twitch.tv/search?term="}, "amazon": {"https://www.amazon.com.mx/", "https://www.amazon.com.mx/s?k="},
	"mercado libre": {"https://www.mercadolibre.com.mx/", "https://listado.mercadolibre.com.mx/"}, "instagram": {"https://www.instagram.com/", ""}, "facebook": {"https://www.facebook.com/", ""},
	"whatsapp": {"https://web.whatsapp.com/", ""}, "gmail": {"https://mail.google.com/", ""}, "discord": {"https://discord.com/app", ""}, "roblox": {"https://www.roblox.com/", "https://www.roblox.com/discover/?Keyword="},
	"canva": {"https://www.canva.com/", ""}, "chatgpt": {"https://chatgpt.com/", ""}, "github": {"https://github.com/", "https://github.com/search?q="},
}

// estos se abren en el navegador aunque haya una app con un nombre parecido
var soloWeb = map[string]bool{"google": true, "youtube": true, "maps": true, "gmail": true, "imagenes": true, "wikipedia": true, "github": true}

const (
	enSitio = `(youtube|google|imagenes|spotify|maps|tiktok|wikipedia|netflix|twitch|amazon|mercado libre|roblox|github)`
	// con estos verbos empieza otra orden
	verbos = `(?:manda|envia|compra|dile|dime|comparte|descarga|haz|resume|instala|publica|responde|contesta|agrega|crea|cambia|elige|escribe|toca|dale|abre|busca|pon|inicia|activa|silencia|minimiza|reproduce|calcula|avisa|recuerda|cancela|cierra|copia|pega)(?:me|le|lo|la|nos|les)?|(?:sube|baja|deja|quita)(?:le)? (?:el |al |a el )?(?:volumen|sonido)|subele|bajale|toma (?:una )?(?:captura|foto)|pausa la musica|cuanto es`
)

var (
	reMas     = regexp.MustCompile(`(?:[,;] | y |[,;]? luego |[,;]? despues )(?:me |le |lo |la )?(?:` + verbos + `)\b`)
	reCorte   = regexp.MustCompile(`[,;]? (?:y|e) (?:luego|despues|tambien) |[,;]? (?:luego|despues|y) |[,;] `)
	reEmpieza = regexp.MustCompile(`^(?:me |le |lo |la )?(?:` + verbos + `|siguiente|temporizador|captura|escritorio|muestra|ve a|entra a|googlea|lanza|tira|que hora es)\b`)
	reAbreBus = regexp.MustCompile(`^(?:abre|abreme|ve a|entra a) (?:el |la |mi )?` + enSitio + `(?: y|,)? (?:busca|buscame|pon|ponme|reproduce) (.+)$`)
	reNoBusca = regexp.MustCompile(`^(?:el |un |una |otro )?(?:volumen|temporizador|timer|alarma|recordatorio)\b`)
	reBuscaEn = regexp.MustCompile(`^(?:busca|buscame|googlea) (?:en ` + enSitio + ` )?(.+?)(?: en ` + enSitio + `)?$`)
	rePon     = regexp.MustCompile(`^(?:pon|ponme|reproduce) (?:musica de |la cancion |un video de |videos de )?(.+?)(?: en (youtube|spotify))?$`)
	reAbre    = regexp.MustCompile(`^(?:abre|abreme|inicia|ejecuta|entra a|ve a) (?:el |la |los |las |mi |mis )?(?:app |aplicacion |pagina |programa |juego |carpeta )?(?:de )?(.+)$`)
	reVolN    = regexp.MustCompile(`^(?:pon|sube|baja|deja) (?:el )?volumen (?:a|al|en) (\d{1,3})(?: ?%| por ciento)?$`)
	reEscribe = regexp.MustCompile(`^(?:escribe|teclea) `)
	reWeb     = regexp.MustCompile(`^[\w-]+(\.[\w-]+)+(/\S*)?$`)
	reAzar    = regexp.MustCompile(`^(?:dime |dame |elige )?(?:un )?numero (?:al azar )?(?:del|entre(?: el)?) (\d{1,9}) (?:al|y(?: el)?) (\d{1,9})$`)
)

var (
	dias  = strings.Fields("domingo lunes martes miércoles jueves viernes sábado")
	meses = strings.Fields("enero febrero marzo abril mayo junio julio agosto septiembre octubre noviembre diciembre")
)

func hoy(t time.Time) string {
	if enIngles() {
		return "Hoy es " + t.Format("Monday, January 2, 2006") + "."
	}
	return fmt.Sprintf("Hoy es %s %d de %s de %d.", dias[t.Weekday()], t.Day(), meses[t.Month()-1], t.Year())
}

// hazlo cumple una orden ya entendida y contesta con una frase.
type hazlo func(context.Context) (string, error)

func dice(t string, f func() error) hazlo {
	return func(context.Context) (string, error) {
		if f != nil {
			if err := f(); err != nil {
				return "", err
			}
		}
		return t, nil
	}
}

func no(t string) hazlo {
	return func(context.Context) (string, error) { return "", errors.New(t) }
}

// planea entiende una sola orden. Devuelve nil si hay que pensarla. Sin reloj no hay temporizadores.
func planea(d dicho, rel *reloj) hazlo {
	d = d.limpia()
	busca := func(q dicho, s string) hazlo {
		return dice("Buscando «"+q.String()+"» en "+s+".", func() error { return abrir(sitioLocal(sitios[s][1]) + url.PathEscape(q.String())) })
	}
	n := d.llano()
	switch n {
	case "":
		return nil
	case "hola", "buenas", "que tal", "que onda", "skycloude", "sky":
		return dice("¿A dónde volamos?", nil)
	case "sube el volumen", "subele", "subele al volumen", "sube volumen", "mas volumen":
		return dice("Volumen arriba.", func() error { return volumenMas(true) })
	case "baja el volumen", "bajale", "bajale al volumen", "baja volumen", "menos volumen":
		return dice("Volumen abajo.", func() error { return volumenMas(false) })
	case "silencio", "silencia", "mute", "quita el sonido", "activa el sonido", "quita el silencio":
		return dice("Listo.", func() error { return multimedia("mute") })
	case "pausa", "play", "pausa la musica", "reproduce", "continua", "dale play", "pausa el video":
		return dice("Listo.", func() error { return multimedia("play") })
	case "siguiente", "siguiente cancion", "la siguiente", "cambia de cancion", "pasa la cancion":
		return dice("Va la siguiente.", func() error { return multimedia("next") })
	case "anterior", "cancion anterior", "la anterior", "regresa la cancion":
		return dice("Va la anterior.", func() error { return multimedia("prev") })
	case "minimiza todo", "muestra el escritorio", "escritorio", "ve al escritorio":
		return dice("Escritorio despejado.", func() error { return combo(atajo("escritorio")) })
	case "toma captura", "captura", "toma una captura", "captura de pantalla", "toma una captura de pantalla", "screenshot", "toma una foto de la pantalla":
		return func(context.Context) (string, error) {
			f, err := guardarFoto()
			return "Captura guardada: " + f, err
		}
	case "que hora es", "dime la hora", "la hora":
		return func(context.Context) (string, error) { return "Son las " + time.Now().Format("3:04") + ".", nil }
	case "que dia es", "que dia es hoy", "que fecha es", "que fecha es hoy", "dime la fecha", "la fecha":
		return func(context.Context) (string, error) { return hoy(time.Now()), nil }
	case "lanza una moneda", "tira una moneda", "echa un volado", "cara o cruz", "aguila o sol":
		return func(context.Context) (string, error) {
			return map[bool]string{true: "Cayó cara.", false: "Cayó cruz."}[rand.Intn(2) == 0], nil
		}
	case "tira un dado", "lanza un dado", "tira el dado", "lanza el dado":
		return func(context.Context) (string, error) { return fmt.Sprintf("Salió el %d.", rand.Intn(6)+1), nil }
	}
	if m := d.casa(reAzar); m != nil {
		a, _ := strconv.Atoi(m[1].llano())
		b, _ := strconv.Atoi(m[2].llano())
		if a > b {
			a, b = b, a
		}
		return func(context.Context) (string, error) { return fmt.Sprintf("Salió el %d.", a+rand.Intn(b-a+1)), nil }
	}
	if r, ok, err := resuelve(n); ok {
		if err != nil {
			return no(err.Error())
		}
		return dice("Da "+r+".", nil)
	}
	if rel != nil {
		if h := planeaTiempo(d, rel); h != nil {
			return h
		}
	}
	if m := d.casa(reVolN); m != nil {
		v, _ := strconv.Atoi(m[1].llano())
		if v > 100 {
			return no("El volumen va de 0 a 100.")
		}
		return dice(fmt.Sprintf("Volumen al %d.", v), func() error { return volumenA(v) })
	}
	if m := abreYbusca(d); m != nil && !reMas.MatchString(m[2].llano()+" ") {
		return busca(m[2], m[1].llano())
	}
	if reMas.MatchString(n) || reEscribe.MatchString(n) {
		return nil
	}
	if m := d.casa(reBuscaEn); m != nil {
		s := m[1].llano() + m[3].llano()
		if s == "" {
			s = "google"
		}
		return busca(m[2], s)
	}
	if m := d.casa(rePon); m != nil {
		if reTempo.MatchString(n) || strings.Contains(n, "alarma") {
			return nil // sin reloj esto lo tiene que ver alguien más; no es una canción
		}
		s := m[2].llano()
		if s == "" {
			s = "youtube"
		}
		return busca(m[1], s)
	}
	if m := d.casa(reAbre); m != nil && len(strings.Fields(m[1].llano())) < 6 {
		return planeaAbrir(m[1])
	}
	return nil
}

// abreYbusca reconoce «abre YouTube y pon gatos», pero no «abre YouTube y pon el volumen al 30».
func abreYbusca(d dicho) []dicho {
	if m := d.casa(reAbreBus); m != nil && !reNoBusca.MatchString(m[2].llano()) {
		return m
	}
	return nil
}

func planeaAbrir(d dicho) hazlo {
	q, tal := d.llano(), d.String()
	if rePideTerm.MatchString(q) {
		return no("Las terminales ábrelas tú.")
	}
	if reWeb.MatchString(q) {
		return dice("Abriendo "+tal+".", func() error {
			u, err := direccion(tal)
			if err != nil {
				return err
			}
			return abrir(u)
		})
	}
	s, web := sitios[q]
	if web && soloWeb[q] {
		return dice("Abriendo "+tal+".", func() error { return abrir(sitioLocal(s[0])) })
	}
	return func(context.Context) (string, error) {
		a, err := abrirApp(tal)
		if o := otroNombre[q]; err != nil && o != "" {
			a, err = abrirApp(o)
		}
		if err == nil {
			return "Abriendo " + a + ".", nil
		}
		if web {
			return "Abriendo " + tal + ".", abrir(sitioLocal(s[0]))
		}
		return "", errors.New("No encontré «" + tal + "» en esta computadora.")
	}
}

func planeaTiempo(d dicho, rel *reloj) hazlo {
	n := d.llano()
	if reCancela.MatchString(n) {
		return func(context.Context) (string, error) {
			switch rel.quita(0) {
			case 0:
				return "No hay ningún temporizador.", nil
			case 1:
				return "Temporizador cancelado.", nil
			}
			return "Temporizadores cancelados.", nil
		}
	}
	if reFalta.MatchString(n) {
		return func(context.Context) (string, error) {
			l := rel.lista()
			if len(l) == 0 {
				return "No hay ningún temporizador.", nil
			}
			m := l[0]
			for _, a := range l {
				if a.Fin < m.Fin {
					m = a
				}
			}
			return "Faltan " + dura(max(time.Second, time.UnixMilli(m.Fin).Sub(rel.ya()).Round(time.Second))) + ".", nil
		}
	}
	m, tempo := d.casa(reTempo), true
	if m == nil {
		m, tempo = d.casa(reAvisa), false
	}
	if m == nil {
		return nil
	}
	if reMas.MatchString(n) {
		return nil // «avísame en 5 minutos y abre YouTube» son dos órdenes
	}
	t, que := tiempoYque(m[1])
	if t == 0 {
		if tempo && m[1].vacio() {
			return no("¿De cuánto tiempo? Dime, por ejemplo: «temporizador de 10 minutos».")
		}
		return nil // «avísame a las 5 si llueve»: eso ya es para pensarlo
	}
	return func(context.Context) (string, error) {
		if err := rel.pon(t, que); err != nil {
			return "", err
		}
		h := rel.ya().Add(t).Format("3:04")
		if que != "" {
			return "Te aviso a las " + h + ": " + que + ".", nil
		}
		return "Temporizador de " + dura(t) + ". Te aviso a las " + h + ".", nil
	}
}

type parte struct {
	t   string // lo que se escribió
	haz hazlo
}

// planeaTodo entiende también varias órdenes en una: «abre la calculadora y sube el volumen».
// Devuelve nil si alguna de las partes hay que pensarla: entonces la orden entera es para la IA.
func planeaTodo(t string, rel *reloj) []parte {
	d := nuevoDicho(t).limpia()
	if h := planea(d, rel); h != nil {
		return []parte{{d.String(), h}}
	}
	s := d.llano()
	var trozos [][2]int
	a := 0
	for _, x := range reCorte.FindAllStringIndex(s, -1) {
		if x[0] > a && reEmpieza.MatchString(s[x[1]:]) {
			trozos = append(trozos, [2]int{a, x[0]})
			a = x[1]
		}
	}
	trozos = append(trozos, [2]int{a, len(s)})
	if len(trozos) < 2 {
		return nil
	}
	var r []parte
	for i := 0; i < len(trozos); i++ {
		x := trozos[i]
		if i+1 < len(trozos) { // «abre YouTube y busca gatos» es una sola cosa
			if q := d.de(x[0], trozos[i+1][1]); abreYbusca(q) != nil {
				x[1] = trozos[i+1][1]
				i++
			}
		}
		q := d.de(x[0], x[1])
		h := planea(q, rel)
		if h == nil || len(r) == 8 {
			return nil
		}
		r = append(r, parte{q.String(), h})
	}
	return r
}

// alInstante cumple la orden si la conoce de memoria. ok es false si hay que pensarla.
// Si son varias, va contando cada una con nota.
func alInstante(ctx context.Context, t string, rel *reloj, nota func(t, tipo string)) (r string, ok bool, err error) {
	l := planeaTodo(t, rel)
	for i, p := range l {
		if i > 0 {
			nota(r, "paso")
			duerme(ctx, entrePartes)
		}
		if ctx.Err() != nil {
			return "", true, errAlto
		}
		if r, err = p.haz(ctx); err != nil {
			return "", true, err
		}
	}
	return r, l != nil, nil
}

var entrePartes = 900 // milisegundos: deja que la app de antes termine de abrirse
