package main

import (
	"context"
	"crypto/rand"
	"crypto/subtle"
	"embed"
	"encoding/hex"
	"encoding/json"
	"errors"
	"fmt"
	"io/fs"
	"net"
	"net/http"
	"net/url"
	"os"
	"path/filepath"
	"strconv"
	"strings"
	"sync"
	"sync/atomic"
	"time"
)

//go:embed panel
var archivos embed.FS

// ajustes son las preferencias que se guardan. La clave de IA no va aquí: va cifrada aparte.
type ajustes struct {
	Tema   string `json:"tema"`
	Estela string `json:"estela"`
	Color  int    `json:"color"`
	Avion  bool   `json:"avion"`
	Sonido bool   `json:"sonido"`
	Intro  bool   `json:"intro"`
	Modelo string `json:"modelo"`
	Estilo string `json:"estilo"`
	Idioma string `json:"idioma"`
	Leidos int    `json:"leidos"` // el último aviso del servidor que ya vio
	Musica bool   `json:"musica"` // buscar sola la historia de la canción que suena
	Mia    bool   `json:"mia"`    // usar la flecha con su imagen
	// lo guardo al revés para que quien no lo ha tocado lo tenga prendido
	MiaNoMouse  bool `json:"mianomouse"`
	Ritmo       bool `json:"ritmo"`       // moverse al ritmo que marque la persona
	RitmoF      int  `json:"ritmof"`      // 0 normal, 1 suave, 2 fuerte
	SinAmbiente bool `json:"sinambiente"` // al revés, para que venga prendido
	Hacker      bool `json:"hacker"`
}

type panel struct {
	mu      sync.Mutex
	cfg     ajustes
	prov    string // de quién es la clave guardada, o ""
	ocupado bool
	frenar  context.CancelFunc
	reinic  bool
	antes   []string
	gasto   int64
	oyentes map[chan []byte]bool
	vacio   time.Time
	llave   string
	host    string
	perm    map[string]any
	reloj   *reloj
	avisos  atomic.Int32 // ventanitas de aviso abiertas
}

func archivoCfg() string { return filepath.Join(dirDatos(), "ajustes.json") }

func (p *panel) guarda() {
	b, _ := json.MarshalIndent(p.cfg, "", "  ")
	escribe(archivoCfg(), b)
}

func (p *panel) estado() obj {
	rs, _ := leerRutinas()
	ts, fl := p.reloj.lista(), marcaFlecha()
	p.mu.Lock()
	defer p.mu.Unlock()
	return obj{"so": so, "version": version, "claude": hayClaude(), "conectado": conectado(), "reiniciar": p.reinic, "ocupado": p.ocupado, "cfg": p.cfg, "prov": p.prov, "modelos": modelos, "gasto": p.gasto, "permisos": p.perm, "rutinas": rs, "tiempos": ts, "flecha": fl}
}

func (p *panel) manda(tipo string, v any) {
	b, _ := json.Marshal(obj{"k": tipo, "d": v})
	p.mu.Lock()
	defer p.mu.Unlock()
	for c := range p.oyentes {
		select {
		case c <- b:
		default:
		}
	}
}

func (p *panel) cambio() { p.manda("estado", p.estado()) }
func (p *panel) nota(t, tipo string) {
	p.manda("nota", obj{"t": t, "tipo": tipo, "h": time.Now().UnixMilli()})
}

// orden cumple lo que se pide desde el panel: de memoria si puede, y si no, con la IA del usuario.
// enEsp es la misma orden ya pasada a español, cuando se escribió en inglés y se conoce.
func (p *panel) orden(t, enEsp string) {
	t = strings.TrimSpace(t)
	if t == "" {
		return
	}
	if r := []rune(t); len(r) > 1500 {
		t = string(r[:1500])
	}
	if enEsp == "" {
		enEsp = t
	}
	if l, _ := leerRutinas(); len(l) > 0 {
		if r := buscarRutina(l, t, enEsp); r != nil {
			p.rutina(*r)
			return
		}
	}
	p.trabaja(t, func(ctx context.Context, cfg ajustes, antes string) (string, error) {
		return p.cumple(ctx, t, enEsp, cfg, antes)
	})
}

func (p *panel) rutina(r rutina) {
	p.trabaja("Rutina «"+r.Nombre+"»", func(ctx context.Context, cfg ajustes, antes string) (string, error) {
		return correrRutina(ctx, r, p.reloj, p.nota, func(ctx context.Context, q pasoR) (string, error) {
			return p.piensa(ctx, q.T, cfg, antes)
		})
	})
}

// cumple hace una orden: de memoria si la conoce y, si no, con la IA de la persona.
func (p *panel) cumple(ctx context.Context, t, enEsp string, cfg ajustes, antes string) (string, error) {
	if r, ok, err := alInstante(ctx, enEsp, p.reloj, p.nota); ok {
		return r, err
	}
	return p.piensa(ctx, t, cfg, antes)
}

func (p *panel) piensa(ctx context.Context, t string, cfg ajustes, antes string) (string, error) {
	clave := leerClave()
	if clave == "" {
		return "", errors.New("Eso lo tiene que pensar una IA. Conéctame con Claude y pídeselo ahí, o guarda tu clave en «Tu IA».")
	}
	quieto(ctx)
	a := &agente{clave: clave, modelo: cfg.Modelo, estilo: cfg.Estilo, nota: p.nota, gasto: func(n int64) { p.mu.Lock(); p.gasto += n; p.mu.Unlock(); p.cambio() }}
	return a.cumplir(ctx, t, antes)
}

// trabaja corre una sola cosa a la vez y cuenta en la bitácora cómo terminó.
func (p *panel) trabaja(t string, haz func(ctx context.Context, cfg ajustes, antes string) (string, error)) {
	p.mu.Lock()
	if p.ocupado {
		p.mu.Unlock()
		p.nota("Todavía estoy con lo anterior.", "no")
		return
	}
	ctx, fin := context.WithCancel(context.Background())
	p.ocupado, p.frenar = true, fin
	cfg, antes := p.cfg, strings.Join(p.antes, "\n")
	p.mu.Unlock()
	p.nota(t, "orden")
	p.cambio()
	go func() {
		defer fin()
		r, err := haz(ctx, cfg, antes)
		p.mu.Lock()
		p.ocupado, p.frenar = false, nil
		if err == nil {
			p.antes = append(p.antes, corta(t, 200))
			if len(p.antes) > 6 {
				p.antes = p.antes[1:]
			}
		}
		p.mu.Unlock()
		switch {
		case errors.Is(err, errTomado):
			p.nota("Moviste el mouse, así que me detuve.", "no")
		case errors.Is(err, errAlto) || ctx.Err() != nil:
			p.nota("Frenado.", "no")
		case err != nil:
			p.nota(mayus(err.Error()), "error")
		default:
			p.nota(r, "listo")
		}
		p.cambio()
	}()
}

// suena avisa que se acabó un temporizador: en el panel, y en una ventanita por si está cerrado o tapado.
func (p *panel) suena(a alarma) {
	que := mayus(a.Que)
	if que == "" {
		que = dura(time.Duration(a.Total) * time.Millisecond)
	}
	p.nota("¡Tiempo! "+que, "suena")
	p.avisos.Add(1)
	go func() {
		defer p.avisos.Add(-1)
		for p.trabajando() { // no le quito la ventana a la IA a medio trabajo
			time.Sleep(300 * time.Millisecond)
		}
		if enIngles() {
			if a.Que == "" {
				que = strings.NewReplacer("horas", "hours", "hora", "hour", "minutos", "minutes", "minuto", "minute", "segundos", "seconds", "segundo", "second", " y ", " and ").Replace(que)
			}
			avisar("Time's up!\n\n"+que, false)
			return
		}
		avisar("¡Tiempo!\n\n"+que, false)
	}()
}

func (p *panel) trabajando() bool { p.mu.Lock(); defer p.mu.Unlock(); return p.ocupado }

// quieto espera a que la persona suelte el mouse después de mandar la orden.
func quieto(ctx context.Context) {
	for i := 0; i < 10 && ctx.Err() == nil; i++ {
		marcar()
		duerme(ctx, 400)
		if !movido() {
			return
		}
	}
}

func mayus(s string) string {
	r := []rune(s)
	if len(r) > 0 {
		r[0] = []rune(strings.ToUpper(string(r[0])))[0]
	}
	return string(r)
}

func (p *panel) api(w http.ResponseWriter, q *http.Request) {
	var m struct{ Op, K, V string }
	if q.Method != "POST" || json.NewDecoder(http.MaxBytesReader(w, q.Body, 1<<20)).Decode(&m) != nil {
		http.Error(w, "no", 400)
		return
	}
	res := func(ok bool, t string) { json.NewEncoder(w).Encode(obj{"ok": ok, "t": t}) }
	switch m.Op {
	case "estado":
		json.NewEncoder(w).Encode(p.estado())
		return
	case "conectar", "desconectar":
		err := conectar(m.Op == "conectar")
		if err == nil {
			p.mu.Lock()
			p.reinic = true
			p.mu.Unlock()
		}
		p.cambio()
		if err != nil {
			res(false, err.Error())
		} else if m.Op == "conectar" {
			res(true, "¡Conectado! Cierra Claude por completo y ábrelo otra vez.")
		} else {
			res(true, "Desconectado. Reinicia Claude para terminar.")
		}
		return
	case "orden":
		p.orden(m.V, m.K)
	case "frenar":
		p.mu.Lock()
		if p.frenar != nil {
			p.frenar()
		}
		p.mu.Unlock()
	case "clave":
		k := strings.TrimSpace(m.V)
		if k != "" && !reClave.MatchString(k) {
			res(false, "Eso no parece una clave de API de Claude, OpenAI o Gemini.")
			return
		}
		if err := guardarClave(k); err != nil {
			res(false, mayus(err.Error()))
			return
		}
		p.mu.Lock()
		if p.prov = ""; k != "" {
			p.prov = proveedor(k)
			if deModelo(p.cfg.Modelo) != p.prov {
				p.cfg.Modelo = modeloBase(p.prov)
				p.guarda()
			}
		}
		p.mu.Unlock()
		p.cambio()
		if k == "" {
			res(true, "Clave borrada.")
		} else {
			res(true, "Clave guardada y cifrada en esta computadora.")
		}
		return
	case "cfg":
		p.mu.Lock()
		c := &p.cfg
		switch m.K {
		case "tema":
			c.Tema = corta(m.V, 20)
		case "estela":
			c.Estela = corta(m.V, 20)
		case "color":
			fmt.Sscanf(m.V, "%d", &c.Color)
			c.Color = limita(c.Color, 0, 9)
		case "avion":
			c.Avion = m.V == "true"
		case "sonido":
			c.Sonido = m.V == "true"
		case "intro":
			c.Intro = m.V == "true"
		case "modelo":
			c.Modelo = corta(m.V, 80)
		case "estilo":
			c.Estilo = corta(m.V, 300)
		case "musica":
			c.Musica = m.V == "true"
		case "hacker":
			c.Hacker = m.V == "true"
		case "mia":
			c.Mia = m.V == "true"
		case "ritmo":
			c.Ritmo = m.V == "true"
		case "ritmof":
			fmt.Sscanf(m.V, "%d", &c.RitmoF)
			c.RitmoF = limita(c.RitmoF, 0, 2)
		case "sinambiente":
			c.SinAmbiente = m.V == "true"
		case "mianomouse":
			c.MiaNoMouse = m.V == "true"
		case "leidos":
			fmt.Sscanf(m.V, "%d", &c.Leidos)
		case "idioma":
			if m.V == "es" || m.V == "en" {
				c.Idioma = m.V
			}
		}
		p.guarda()
		p.mu.Unlock()
		p.cambio()
	case "rutina":
		var r struct {
			Viejo string `json:"viejo"`
			rutina
		}
		err := json.Unmarshal([]byte(m.V), &r)
		if err == nil {
			err = ponRutina(r.Viejo, r.rutina)
		}
		if err != nil {
			res(false, mayus(err.Error()))
			return
		}
		p.cambio()
		res(true, "Rutina guardada.")
		return
	case "rutinaborra":
		if err := borrarRutina(m.K); err != nil {
			res(false, err.Error())
			return
		}
		p.cambio()
		res(true, "Rutina borrada.")
		return
	case "rutinava":
		l, _ := leerRutinas()
		for _, r := range l {
			if r.Nombre == m.K {
				p.rutina(r)
				res(true, "")
				return
			}
		}
		res(false, "Esa rutina ya no está.")
		return
	case "gratis": // qué órdenes de una rutina no necesitan IA
		var l []string
		json.Unmarshal([]byte(m.V), &l)
		g := make([]bool, min(len(l), 40))
		for i := range g {
			g[i] = planeaTodo(l[i], p.reloj) != nil
		}
		json.NewEncoder(w).Encode(obj{"ok": true, "l": g})
		return
	case "tiempo":
		n, _ := strconv.Atoi(m.K)
		if n > 0 {
			p.reloj.quita(n)
		}
	case "sonando":
		o := obj{"ok": true, "rola": nil}
		if r, ok := sonando(); ok {
			o["rola"] = r
		}
		json.NewEncoder(w).Encode(o)
		return
	case "media":
		if m.K == "play" || m.K == "next" || m.K == "prev" {
			multimedia(m.K)
		}
	case "buscaweb":
		if t := corta(m.V, 200); t != "" {
			abrir("https://www.google.com/search?q=" + url.QueryEscape(t))
		}
	case "letra":
		json.NewEncoder(w).Encode(obj{"ok": true, "dato": leerLetra(m.K)})
		return
	case "ponletra":
		if err := ponLetra(m.K, m.V); err != nil {
			res(false, err.Error())
			return
		}
	case "flecha":
		if m.V == "" {
			quitarFlecha()
			p.mu.Lock()
			p.cfg.Mia = false
			p.guarda()
			p.mu.Unlock()
			p.cambio()
			res(true, "Tu flecha volvió a ser la de siempre.")
			return
		}
		if err := guardarFlecha(m.V); err != nil {
			res(false, err.Error())
			return
		}
		p.mu.Lock()
		p.cfg.Mia = true
		p.guarda()
		p.mu.Unlock()
		p.cambio()
		res(true, "¡Lista! Ya vuela con tu imagen.")
		return
	case "diagnostico":
		p.mu.Lock()
		c, q := p.cfg, p.prov
		p.mu.Unlock()
		res(true, diagnostico(c, q))
		return
	case "demo":
		go demo()
	case "permiso":
		go pedirPermiso(m.K)
	case "revisar":
		go p.revisar()
	default:
		http.Error(w, "no", 400)
		return
	}
	res(true, "")
}

func (p *panel) revisar() {
	r := permisos()
	p.mu.Lock()
	p.perm = r
	p.mu.Unlock()
	p.cambio()
}

// eventos deja una línea abierta con la página. Cuando se cierra la última, el programa termina solo.
func (p *panel) eventos(w http.ResponseWriter, q *http.Request) {
	f, ok := w.(http.Flusher)
	if !ok {
		http.Error(w, "no", 500)
		return
	}
	c := make(chan []byte, 64)
	p.mu.Lock()
	p.oyentes[c] = true
	p.mu.Unlock()
	defer func() {
		p.mu.Lock()
		delete(p.oyentes, c)
		p.vacio = time.Now()
		p.mu.Unlock()
	}()
	w.Header().Set("Content-Type", "text/event-stream")
	b, _ := json.Marshal(obj{"k": "estado", "d": p.estado()})
	fmt.Fprintf(w, "data: %s\n\n", b)
	f.Flush()
	late := time.NewTicker(10 * time.Second)
	defer late.Stop()
	for {
		select {
		case <-q.Context().Done():
			return
		case b := <-c:
			fmt.Fprintf(w, "data: %s\n\n", b)
		case <-late.C:
			fmt.Fprint(w, ": aquí\n\n")
		}
		f.Flush()
	}
}

// protege solo deja pasar a la página que abrió este programa: misma dirección y misma llave.
func (p *panel) protege(h http.HandlerFunc) http.HandlerFunc {
	return func(w http.ResponseWriter, q *http.Request) {
		k := q.Header.Get("X-Llave")
		if k == "" {
			k = q.URL.Query().Get("k")
		}
		if o := q.Header.Get("Origin"); q.Host != p.host || o != "" && o != "http://"+p.host || subtle.ConstantTimeCompare([]byte(k), []byte(p.llave)) != 1 {
			http.Error(w, "no", 403)
			return
		}
		w.Header().Set("Cache-Control", "no-store")
		h(w, q)
	}
}

func correrPanel(abre bool) error {
	l, err := net.Listen("tcp", "127.0.0.1:0")
	if err != nil {
		return err
	}
	b := make([]byte, 24)
	rand.Read(b)
	p := &panel{cfg: ajustes{Tema: "noche", Estela: "puntos", Avion: true, Sonido: true, Intro: true, Modelo: modelos[0][0]}, oyentes: map[chan []byte]bool{}, vacio: time.Now().Add(80 * time.Second), llave: hex.EncodeToString(b), host: l.Addr().String()}
	p.reloj = nuevoReloj(p.suena, p.cambio)
	if b, err := os.ReadFile(archivoCfg()); err == nil {
		json.Unmarshal(b, &p.cfg)
	}
	if k := leerClave(); k != "" {
		p.prov = proveedor(k)
	}
	go p.revisar()
	go limpiarViejos()
	raiz, _ := fs.Sub(archivos, "panel")
	est := http.FileServer(http.FS(raiz))
	mux := http.NewServeMux()
	mux.HandleFunc("/api", p.protege(p.api))
	mux.HandleFunc("/eventos", p.protege(p.eventos))
	mux.HandleFunc("/red", p.protege(p.red))
	mux.HandleFunc("/", func(w http.ResponseWriter, q *http.Request) {
		if q.Host != p.host {
			http.Error(w, "no", 403)
			return
		}
		h := w.Header()
		if q.URL.Path == "/flecha.png" {
			p.protege(func(w http.ResponseWriter, q *http.Request) {
				b, err := os.ReadFile(archivoFlecha())
				if err != nil {
					http.NotFound(w, q)
					return
				}
				w.Header().Set("Content-Type", "image/png")
				w.Header().Set("X-Content-Type-Options", "nosniff")
				w.Write(b)
			})(w, q)
			return
		}
		h.Set("Content-Security-Policy", "default-src 'self'; connect-src 'self' https://es.wikipedia.org https://en.wikipedia.org https://musicbrainz.org; style-src 'self' 'unsafe-inline'; img-src 'self' data: blob: https://joshuaraygozavaldez-ops.github.io https://raw.githubusercontent.com https://coverartarchive.org https://archive.org https://*.archive.org; frame-ancestors 'none'; base-uri 'none'; form-action 'none'")
		h.Set("X-Content-Type-Options", "nosniff")
		h.Set("Referrer-Policy", "no-referrer")
		h.Set("Cache-Control", "no-store")
		if q.URL.Path == "/lengua.js" { // el idioma se sabe antes de pintar la página
			h.Set("Content-Type", "text/javascript; charset=utf-8")
			p.mu.Lock()
			l, n := p.cfg.Idioma, p.cfg.Leidos
			p.mu.Unlock()
			v, _ := os.ReadFile(archivoVivo()) // lo último que se supo del servidor, para no empezar en blanco
			j, _ := json.Marshal(obj{"t": string(v), "f": edicionDe(v, false).firmada(), "contar": !leerUso().No, "hay": leerSecreto("admin") != "", "leidos": n})
			fmt.Fprintf(w, "window.LENGUA=%q;window.VIVO=%s", l, j)
			return
		}
		est.ServeHTTP(w, q)
	})
	u := "http://" + p.host + "/?k=" + p.llave
	if abre {
		if err := abrirPanel(u); err != nil {
			return err
		}
	} else {
		fmt.Println(u)
	}
	go func() {
		for range time.Tick(2 * time.Second) {
			pendiente := len(p.reloj.lista()) > 0 || p.avisos.Load() > 0 // un temporizador suena aunque se cierre la ventana
			p.mu.Lock()
			solo := !pendiente && len(p.oyentes) == 0 && time.Since(p.vacio) > 9*time.Second
			if solo && p.frenar != nil {
				p.frenar()
			}
			p.mu.Unlock()
			if solo {
				os.Exit(0)
			}
		}
	}()
	return http.Serve(l, mux)
}
