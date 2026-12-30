package main

import (
	"archive/zip"
	"bytes"
	"crypto/ecdsa"
	"crypto/sha256"
	"crypto/x509"
	"encoding/base64"
	"encoding/hex"
	"encoding/json"
	"errors"
	"fmt"
	"io"
	"net/http"
	"os"
	"path/filepath"
	"regexp"
	"slices"
	"strconv"
	"strings"
	"sync"
	"sync/atomic"
	"time"
)

// El servidor de Skycloude: el archivo público que leen todos, el contador de personas y el panel del dueño.
// El panel pide las cosas por su nombre y las direcciones están fijas aquí: nada de lo que llegue de internet puede
// mandar al programa a otro lado, y la llave del admin no vuelve a pasar por la página después de guardarla.

const (
	codigo  = 309
	espacio = "skycloude.djjshf46"
	crear   = "https://github.com/settings/personal-access-tokens/new?name=Skycloude+admin&description=Panel+de+admin+de+Skycloude&target_name=joshuaraygozavaldez-ops&expires_in=180&contents=write"
)

var (
	sitioWeb = "https://joshuaraygozavaldez-ops.github.io/skycloude/"
	sitioRaw = "https://raw.githubusercontent.com/joshuaraygozavaldez-ops/skycloude/main/"
	sitioAPI = "https://api.github.com/repos/joshuaraygozavaldez-ops/skycloude"
	contador = "https://abacus.jasoncameron.dev/"
	// con esta llave pública se comprueba que una versión nueva la hizo quien hace Skycloude
	publica = "MFkwEwYHKoZIzj0CAQYIKoZIzj0DAQcDQgAEHrsVBwDrOy7LGY+IWn72JIFFQG4vH4O1vXoX9UM4IBQdzttCcXYNAzazDhcy/sSKJ1zvyCyyYNIpmdsBjr/pfw=="

	reCuenta  = regexp.MustCompile(`^[a-z0-9-]{3,40}$`)
	reRuta    = regexp.MustCompile(`^contents/servidor/[\w./-]{1,90}(\?ref=main)?$`)
	reAdmin   = regexp.MustCompile(`^(github_pat_\w{40,300}|ghp_[A-Za-z0-9]{30,300})$`)
	reArchivo = regexp.MustCompile(`^Skycloude-[\d.]+-(Android\.apk|Windows\.zip|Mac\.zip)$`)
	reHuella  = regexp.MustCompile(`^[0-9a-f]{64}$`)

	desfase atomic.Int64 // diferencia entre el reloj de esta compu y el del servidor, en milisegundos
	turno   atomic.Int64
	unoSolo sync.Mutex
)

type respuesta struct {
	e     int
	t     []byte
	fecha time.Time
}

// salir hace una petición. La llave solo se manda a la API de GitHub y no sigue ninguna redirección.
func salir(metodo, u string, cuerpo []byte, llave string, tope int64) (r respuesta, err error) {
	var c io.Reader
	if cuerpo != nil {
		c = bytes.NewReader(cuerpo)
	}
	q, err := http.NewRequest(metodo, u, c)
	if err != nil {
		return r, err
	}
	q.Header.Set("User-Agent", "Skycloude")
	cl := &http.Client{Timeout: 40 * time.Second}
	if tope > 8<<20 {
		cl.Timeout = 10 * time.Minute
	}
	if llave != "" {
		q.Header.Set("Authorization", "Bearer "+llave)
		q.Header.Set("Accept", "application/vnd.github+json")
		q.Header.Set("X-GitHub-Api-Version", "2022-11-28")
		cl.CheckRedirect = func(*http.Request, []*http.Request) error { return http.ErrUseLastResponse }
	}
	if cuerpo != nil {
		q.Header.Set("Content-Type", "application/json")
	}
	x, err := cl.Do(q)
	if err != nil {
		return r, err
	}
	defer x.Body.Close()
	r.e = x.StatusCode
	r.fecha, _ = http.ParseTime(x.Header.Get("Date"))
	r.t, err = io.ReadAll(io.LimitReader(x.Body, tope))
	return r, err
}

func traer(u string) (respuesta, error) { return salir("GET", u, nil, "", 3<<20) }

// ---------- la versión firmada
type edicion struct {
	C        int              `json:"c"`
	V        string           `json:"v"`
	Es       string           `json:"es"`
	En       string           `json:"en"`
	Archivos map[string][]any `json:"archivos"`
	Firma    string           `json:"firma"`
}

func (v *edicion) archivo(k string) (nombre, huella string) {
	if a := v.Archivos[k]; len(a) >= 2 {
		nombre, _ = a[0].(string)
		huella, _ = a[1].(string)
	}
	return
}

func (v *edicion) firmada() bool {
	if v == nil {
		return false
	}
	s := fmt.Sprintf("skycloude|%d|%s", v.C, v.V)
	for _, k := range []string{"android", "windows", "mac"} {
		n, h := v.archivo(k)
		if !reArchivo.MatchString(n) || !reHuella.MatchString(h) {
			return false
		}
		s += "|" + n + "|" + h
	}
	der, e1 := base64.StdEncoding.DecodeString(publica)
	f, e2 := base64.StdEncoding.DecodeString(v.Firma)
	if e1 != nil || e2 != nil {
		return false
	}
	p, err := x509.ParsePKIXPublicKey(der)
	k, ok := p.(*ecdsa.PublicKey)
	if err != nil || !ok {
		return false
	}
	h := sha256.Sum256([]byte(s))
	return ecdsa.VerifyASN1(k, h[:], f)
}

// leerServidor trae vivo.json o lista.json: primero de la página y, si no contesta, directo del repositorio.
func leerServidor(n string, fresco bool) (r respuesta, base string) {
	paso := int64(60000)
	if fresco {
		paso = 4000
	}
	k := time.Now().UnixMilli() / paso
	for _, b := range []string{sitioWeb, sitioRaw} {
		if x, err := traer(fmt.Sprintf("%sservidor/%s?t=%d", b, n, k)); err == nil {
			if r, base = x, b; x.e == 200 {
				return
			}
		}
	}
	return
}

func archivoVivo() string { return filepath.Join(dirDatos(), "vivo.json") }

func edicionDe(b []byte, suelta bool) *edicion {
	var v edicion
	if suelta {
		if json.Unmarshal(b, &v) != nil {
			return nil
		}
		return &v
	}
	var o struct{ Version *edicion }
	if json.Unmarshal(b, &o) != nil {
		return nil
	}
	return o.Version
}

// versiones junta las que se pueden elegir, de la más nueva a la más vieja: solo las que trae firmadas el dueño y
// que ya soltó para todos. Una que todavía está esperando no aparece.
func versiones() (l []edicion, base string) {
	r, base := leerServidor("vivo.json", true)
	ya := edicionDe(r.t, false)
	if r.e != 200 || !ya.firmada() {
		return nil, base
	}
	r, _ = leerServidor("versiones.json", true)
	return juntaVersiones(*ya, r.t), base
}

func juntaVersiones(ya edicion, historial []byte) []edicion {
	var h []edicion
	json.Unmarshal(historial, &h)
	l := []edicion{ya}
	for i := range h {
		if h[i].C < ya.C && h[i].firmada() && !slices.ContainsFunc(l, func(e edicion) bool { return e.C == h[i].C }) {
			l = append(l, h[i])
		}
	}
	slices.SortFunc(l, func(a, b edicion) int { return b.C - a.C })
	return l
}

// ---------- el contador: suma uno por aparato, sin mandar nada más
type usoT struct {
	T  int64  `json:"t"`
	D  string `json:"d"`
	P  bool   `json:"p"`
	No bool   `json:"no"`
}

func archivoUso() string { return filepath.Join(dirDatos(), "uso.json") }

func leerUso() (u usoT) {
	if b, err := os.ReadFile(archivoUso()); err == nil {
		json.Unmarshal(b, &u)
	}
	return
}

func (u usoT) guarda() {
	os.MkdirAll(dirDatos(), 0o755)
	b, _ := json.Marshal(u)
	os.WriteFile(archivoUso(), b, 0o600)
}

func dia(ms int64) string { return time.UnixMilli(ms - 28800000).UTC().Format("2006-01-02") }

func suma(k string) bool {
	r, err := traer(contador + "hit/" + espacio + "/" + k)
	return err == nil && r.e == 200
}

func late() {
	unoSolo.Lock()
	defer unoSolo.Unlock()
	u := leerUso()
	if u.No || so == "simulador" { // las pruebas no son personas
		return
	}
	ya := time.Now().UnixMilli() + desfase.Load()
	t, d := ya/600000, dia(ya)
	turno.Store(t)
	if u.T != t && suma(fmt.Sprint("a-", t)) {
		u.T = t
	}
	if u.D != d && suma("d-"+d) {
		u.D = d
	}
	if !u.P && suma("total") {
		u.P = true
		suma("total-" + so)
	}
	u.guarda()
}

// presente se llama cada vez que Skycloude hace algo, aunque el panel esté cerrado.
func presente() {
	if t := (time.Now().UnixMilli() + desfase.Load()) / 600000; turno.Swap(t) != t {
		go late()
	}
}

// ---------- lo que pide el panel
func (p *panel) red(w http.ResponseWriter, q *http.Request) {
	var m struct {
		Op     string          `json:"op"`
		K      string          `json:"k"`
		M      string          `json:"m"`
		R      string          `json:"r"`
		V      any             `json:"v"`
		De     string          `json:"de"`
		Fresco bool            `json:"fresco"`
		B      json.RawMessage `json:"b"`
	}
	if q.Method != "POST" || json.NewDecoder(http.MaxBytesReader(w, q.Body, 4<<20)).Decode(&m) != nil {
		http.Error(w, "no", 400)
		return
	}
	json.NewEncoder(w).Encode(atender(m.Op, m.K, m.M, m.R, m.De, m.V, m.B, m.Fresco))
}

func atender(op, k, metodo, ruta, de string, v any, b json.RawMessage, fresco bool) obj {
	switch op {
	case "vivo":
		r, _ := leerServidor("vivo.json", fresco)
		if !r.fecha.IsZero() {
			d := r.fecha.UnixMilli() - time.Now().UnixMilli()
			if d > -90000 && d < 90000 {
				d = 0
			}
			desfase.Store(d)
		}
		o := obj{"e": r.e, "t": string(r.t), "d": 0}
		if !r.fecha.IsZero() {
			o["d"] = r.fecha.UnixMilli()
		}
		if r.e == 200 && json.Valid(r.t) {
			o["f"] = edicionDe(r.t, false).firmada()
			os.MkdirAll(dirDatos(), 0o755)
			os.WriteFile(archivoVivo(), r.t, 0o600)
		}
		return o
	case "late":
		late()
		return obj{"e": 200}
	case "contar":
		u := leerUso()
		u.No = v == false
		u.guarda()
		return obj{"ok": true}
	case "cuenta":
		if !reCuenta.MatchString(k) {
			return obj{"e": 400}
		}
		r, err := traer(contador + "get/" + espacio + "/" + k)
		if err != nil {
			return obj{"e": 0}
		}
		var j struct{ Value int64 }
		json.Unmarshal(r.t, &j)
		if r.e != 200 {
			return obj{"e": r.e}
		}
		return obj{"e": 200, "v": j.Value}
	case "gh":
		l := leerSecreto("admin")
		if l == "" {
			return obj{"e": 401}
		}
		// lo único que el panel puede tocar de GitHub: la carpeta servidor, y preguntar por el repositorio
		if metodo != "GET" && metodo != "PUT" && metodo != "POST" && metodo != "DELETE" || strings.Contains(ruta, "..") || ruta != "" && ruta != "git/blobs" && !reRuta.MatchString(ruta) {
			return obj{"e": 400}
		}
		if len(b) == 0 || string(b) == "null" {
			b = nil
		}
		u := sitioAPI
		if ruta != "" {
			u += "/" + ruta
		}
		r, err := salir(metodo, u, b, l, 3<<20)
		if err != nil {
			return obj{"e": 0}
		}
		return obj{"e": r.e, "t": string(r.t)}
	case "llave":
		s, _ := v.(string)
		if s = strings.TrimSpace(s); s != "" && !reAdmin.MatchString(s) {
			return obj{"ok": false}
		}
		if err := guardarSecreto("admin", s); err != nil {
			return obj{"ok": false, "t": "Esta computadora no pudo guardarla cifrada."}
		}
		return obj{"ok": true}
	case "hay":
		return obj{"hay": leerSecreto("admin") != ""}
	case "crear":
		return obj{"ok": abrir(crear) == nil}
	case "versiones":
		l, _ := versiones()
		o := []obj{}
		for _, e := range l {
			o = append(o, obj{"c": e.C, "v": e.V, "es": e.Es, "en": e.En})
		}
		return obj{"l": o, "mia": codigo}
	case "baja", "actualiza":
		var e *edicion
		var base string
		if de == "otra" { // una que eligió la persona, por su número
			var l []edicion
			if l, base = versiones(); l == nil {
				return obj{"ok": false}
			}
			for i := range l {
				if strconv.Itoa(l[i].C) == k {
					e = &l[i]
				}
			}
			if e == nil {
				return obj{"ok": false, "t": "Esa versión ya no está."}
			}
		} else {
			n := "vivo.json"
			if de == "lista" {
				n = "lista.json"
			}
			var r respuesta
			if r, base = leerServidor(n, true); r.e != 200 {
				return obj{"ok": false}
			}
			e = edicionDe(r.t, de == "lista")
		}
		if !e.firmada() {
			return obj{"ok": false, "t": "Esa versión no trae la firma de Skycloude, así que no la abrí."}
		}
		if so == "linux" { // en Linux cada quien instala su paquete: se abre la página para bajarlo
			return obj{"ok": abrir(sitioWeb+"#descargar") == nil}
		}
		f, h := e.archivo(map[bool]string{true: "windows", false: "mac"}[so == "windows"])
		if op == "actualiza" && so == "windows" {
			err := cambiarme(base+"descargas/"+f, h)
			if err == nil {
				return obj{"ok": true, "t": map[bool]string{true: "Listo. Se abre la " + e.V + ".", false: "Listo. Se abre la versión nueva."}[de == "otra"]}
			}
			if !errors.Is(err, os.ErrPermission) {
				return obj{"ok": false, "t": mayus(err.Error())}
			}
			abrir(base + "descargas/" + f)
			return obj{"ok": false, "t": "No pude guardar la versión nueva en esa carpeta. Bájala desde la página."}
		}
		return obj{"ok": abrir(base+"descargas/"+f) == nil}
	}
	return obj{"e": 0}
}

// cambiarme baja la versión nueva, comprueba su huella, la pone en el lugar de esta y la abre.
func cambiarme(u, huella string) error {
	r, err := salir("GET", u, nil, "", 60<<20)
	if err != nil || r.e != 200 {
		return errors.New("no se pudo bajar. Revisa tu internet")
	}
	if h := sha256.Sum256(r.t); hex.EncodeToString(h[:]) != huella {
		return errors.New("la descarga llegó incompleta o cambiada, así que no la usé")
	}
	z, err := zip.NewReader(bytes.NewReader(r.t), int64(len(r.t)))
	if err != nil {
		return err
	}
	var nuevo []byte
	for _, f := range z.File {
		if f.Name == "Skycloude.exe" && f.UncompressedSize64 < 90<<20 {
			c, err := f.Open()
			if err != nil {
				return err
			}
			nuevo, err = io.ReadAll(io.LimitReader(c, 90<<20))
			c.Close()
			if err != nil {
				return err
			}
		}
	}
	if len(nuevo) < 1<<20 {
		return errors.New("la descarga no trae el programa")
	}
	yo, err := os.Executable()
	if err != nil {
		return err
	}
	if err = reemplazar(yo, nuevo); err != nil {
		return err
	}
	// la copia que usa la app de Claude también se cambia
	if d := destino(); !strings.EqualFold(d, yo) {
		if _, err := os.Stat(d); err == nil {
			reemplazar(d, nuevo)
		}
	}
	if err = arrancar(yo); err != nil {
		return err
	}
	go func() { time.Sleep(4 * time.Second); os.Exit(0) }()
	return nil
}

// reemplazar pone b en el lugar de p. Un programa abierto no se puede borrar en Windows, pero sí cambiar de nombre.
func reemplazar(p string, b []byte) error {
	tmp, viejo := p+".nuevo", p+".viejo"
	if err := os.WriteFile(tmp, b, 0o755); err != nil {
		return err
	}
	os.Remove(viejo)
	if _, err := os.Stat(viejo); err == nil { // sigue abierto uno de antes
		viejo = fmt.Sprintf("%s.%d.viejo", p, time.Now().Unix())
	}
	if err := os.Rename(p, viejo); err != nil {
		os.Remove(tmp)
		return err
	}
	if err := os.Rename(tmp, p); err != nil {
		os.Rename(viejo, p)
		os.Remove(tmp)
		return err
	}
	return nil
}

// limpiarViejos borra lo que dejó una actualización anterior.
func limpiarViejos() {
	yo, err := os.Executable()
	if err != nil {
		return
	}
	for _, p := range []string{yo, destino()} {
		l, _ := filepath.Glob(p + "*.viejo")
		for _, f := range l {
			os.Remove(f)
		}
	}
}
