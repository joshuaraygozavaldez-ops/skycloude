package main

import (
	"context"
	"errors"
	"fmt"
	"net/url"
	"regexp"
	"strconv"
	"strings"
	"time"
)

// Órdenes que se cumplen al instante y gratis, sin ninguna IA.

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
	mas     = `( y | luego | despues |, )(me |le |lo |la )?(manda|envia|compra|dile|dime|comparte|descarga|haz|resume|instala|publica|responde|contesta|agrega|crea|cambia|elige|escribe|toca|dale|abre|busca|pon)`
)

var (
	reLimpia  = regexp.MustCompile(`^((oye|hey|ok|hola|por favor|porfa),? )?(sky ?cloude?|sky ?claude|sky)[,:.]? +|^(oye|por favor|porfa|puedes|quiero que),? +`)
	reFinal   = regexp.MustCompile(`[,]? *(por favor|porfa|gracias)?[.!?¿¡ ]*$`)
	reMas     = regexp.MustCompile(mas)
	reAbreBus = regexp.MustCompile(`^(?:abre|abreme|ve a|entra a) (?:el |la |mi )?` + enSitio + ` y (?:busca|buscame|pon|ponme|reproduce) (.+)$`)
	reBuscaEn = regexp.MustCompile(`^(?:busca|buscame|googlea) (?:en ` + enSitio + ` )?(.+?)(?: en ` + enSitio + `)?$`)
	rePon     = regexp.MustCompile(`^(?:pon|ponme|reproduce) (?:musica de |la cancion |un video de |videos de )?(.+?)(?: en (youtube|spotify))?$`)
	reAbre    = regexp.MustCompile(`^(?:abre|abreme|inicia|ejecuta|entra a|ve a) (?:el |la |los |las |mi |mis )?(?:app |aplicacion |pagina |programa |juego )?(?:de )?(.+)$`)
	reVolN    = regexp.MustCompile(`^(?:pon|sube|baja|deja) (?:el )?volumen (?:a|al|en) (\d{1,3})(?: ?%| por ciento)?$`)
	reEscribe = regexp.MustCompile(`^(?:escribe|teclea) `)
)

// alInstante cumple la orden si la conoce de memoria. ok es false si hay que pensarla.
func alInstante(ctx context.Context, t string) (r string, ok bool, err error) {
	n := norm(t)
	for i := 0; i < 3; i++ {
		n = reLimpia.ReplaceAllString(n, "")
	}
	n = reFinal.ReplaceAllString(strings.TrimLeft(n, "¿¡ "), "")
	hecho := func(m string, e error) (string, bool, error) { return m, true, e }
	busca := func(q, s string) (string, bool, error) {
		return hecho("Buscando «"+q+"» en "+s+".", abrir(sitioLocal(sitios[s][1])+url.PathEscape(q)))
	}
	switch n {
	case "":
		return "", false, nil
	case "hola", "buenas", "que tal", "que onda", "skycloude", "sky":
		return hecho("¿A dónde volamos?", nil)
	case "sube el volumen", "subele", "subele al volumen", "sube volumen", "mas volumen":
		return hecho("Volumen arriba.", volumenMas(true))
	case "baja el volumen", "bajale", "bajale al volumen", "baja volumen", "menos volumen":
		return hecho("Volumen abajo.", volumenMas(false))
	case "silencio", "silencia", "mute", "quita el sonido", "activa el sonido", "quita el silencio":
		return hecho("Listo.", multimedia("mute"))
	case "pausa", "play", "pausa la musica", "reproduce", "continua", "dale play", "pausa el video":
		return hecho("Listo.", multimedia("play"))
	case "siguiente", "siguiente cancion", "la siguiente", "cambia de cancion", "pasa la cancion":
		return hecho("Va la siguiente.", multimedia("next"))
	case "anterior", "cancion anterior", "la anterior", "regresa la cancion":
		return hecho("Va la anterior.", multimedia("prev"))
	case "minimiza todo", "muestra el escritorio", "escritorio", "ve al escritorio":
		return hecho("Escritorio despejado.", combo(atajo("escritorio")))
	case "toma captura", "captura", "toma una captura", "captura de pantalla", "toma una captura de pantalla", "screenshot", "toma una foto de la pantalla":
		f, e := guardarFoto()
		return hecho("Captura guardada: "+f, e)
	case "que hora es", "dime la hora", "la hora":
		return hecho("Son las "+time.Now().Format("3:04")+".", nil)
	}
	if m := reVolN.FindStringSubmatch(n); m != nil {
		v, _ := strconv.Atoi(m[1])
		if v > 100 {
			return hecho("", errors.New("El volumen va de 0 a 100."))
		}
		return hecho(fmt.Sprintf("Volumen al %d.", v), volumenA(v))
	}
	if m := reAbreBus.FindStringSubmatch(n); m != nil && !reMas.MatchString(m[2]+" ") && sitios[m[1]][1] != "" {
		return busca(m[2], m[1])
	}
	if reMas.MatchString(n) || reEscribe.MatchString(n) {
		return "", false, nil
	}
	if m := reBuscaEn.FindStringSubmatch(n); m != nil {
		s := m[1] + m[3]
		if s == "" {
			s = "google"
		}
		return busca(m[2], s)
	}
	if m := rePon.FindStringSubmatch(n); m != nil {
		s := m[2]
		if s == "" {
			s = "youtube"
		}
		return busca(m[1], s)
	}
	if m := reAbre.FindStringSubmatch(n); m != nil && len(strings.Fields(m[1])) < 6 {
		q := m[1]
		if rePideTerm.MatchString(q) {
			return hecho("", errors.New("Las terminales ábrelas tú."))
		}
		if regexp.MustCompile(`^[\w-]+(\.[\w-]+)+(/\S*)?$`).MatchString(q) {
			u, e := direccion(q)
			if e == nil {
				e = abrir(u)
			}
			return hecho("Abriendo "+q+".", e)
		}
		if s, hay := sitios[q]; hay && soloWeb[q] {
			return hecho("Abriendo "+q+".", abrir(sitioLocal(s[0])))
		}
		a, e := abrirApp(q)
		if o := otroNombre[q]; e != nil && o != "" {
			a, e = abrirApp(o)
		}
		if e == nil {
			return hecho("Abriendo "+a+".", nil)
		} else if s, hay := sitios[q]; hay {
			return hecho("Abriendo "+q+".", abrir(sitioLocal(s[0])))
		} else {
			return hecho("", errors.New("No encontré «"+q+"» en esta computadora."))
		}
	}
	return "", false, nil
}
