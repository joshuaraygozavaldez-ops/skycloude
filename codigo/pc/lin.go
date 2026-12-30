//go:build linux && !simula

package main

import (
	"bufio"
	"bytes"
	"context"
	"errors"
	"image"
	"image/jpeg"
	"math"
	"os"
	"os/exec"
	"path/filepath"
	"regexp"
	"sort"
	"strconv"
	"strings"
	"sync"
	"syscall"
	"time"

	"github.com/godbus/dbus/v5"
	"github.com/jezek/xgb"
	"github.com/jezek/xgb/xproto"
	"github.com/jezek/xgb/xtest"
)

// En Linux se habla directo con el servidor gráfico (X11) y con los servicios del escritorio (D-Bus): música, llavero, avisos y accesibilidad.
// No hace falta instalar programas aparte. En Wayland, el sistema no deja que una app mueva el mouse de otra: ahí se dice claro.

const so = "linux"

var errWay = errors.New("en Wayland, Linux no deja que una app mueva el mouse ni vea la pantalla. Cierra sesión, elige «Xorg» en el engrane de la pantalla de entrada, y funciona completo. La música, las apps y el volumen sí sirven aquí")

func corre(ms int, entra string, prog string, args ...string) (string, error) {
	ctx, fin := context.WithTimeout(context.Background(), time.Duration(ms)*time.Millisecond)
	defer fin()
	c := exec.CommandContext(ctx, prog, args...)
	var o, e bytes.Buffer
	c.Stdout, c.Stderr = &o, &e
	if entra != "" {
		c.Stdin = strings.NewReader(entra)
	}
	if err := c.Run(); err != nil {
		if ctx.Err() != nil {
			return "", errors.New("la computadora tardó demasiado")
		}
		return strings.TrimSpace(o.String()), err
	}
	return strings.TrimSpace(o.String()), nil
}

func hay(prog string) bool { _, e := exec.LookPath(prog); return e == nil }

// suelto abre un programa que sigue vivo aunque se cierre Skycloude.
func suelto(prog string, args ...string) error {
	c := exec.Command(prog, args...)
	c.SysProcAttr = &syscall.SysProcAttr{Setsid: true}
	if err := c.Start(); err != nil {
		return err
	}
	go c.Wait()
	return nil
}

func iniciar()      {}
func revisaFlecha() {}

// ---------- X11
type equis struct {
	sync.Mutex
	c     *xgb.Conn
	s     *xproto.ScreenInfo
	atoms map[string]xproto.Atom
	err   error
}

var x11 equis

func (q *equis) abre() error {
	q.Lock()
	defer q.Unlock()
	if q.c != nil || q.err != nil {
		return q.err
	}
	if os.Getenv("DISPLAY") == "" {
		q.err = errors.New("no encontré una pantalla gráfica. Abre Skycloude desde el escritorio")
		if os.Getenv("WAYLAND_DISPLAY") != "" {
			q.err = errWay
		}
		return q.err
	}
	c, err := xgb.NewConn()
	if err == nil {
		err = xtest.Init(c)
	}
	if err != nil {
		q.err = errors.New("no pude entrar a la pantalla: " + corta(err.Error(), 100))
		return q.err
	}
	q.c, q.s, q.atoms = c, xproto.Setup(c).DefaultScreen(c), map[string]xproto.Atom{}
	return nil
}

func wayland() bool {
	return os.Getenv("WAYLAND_DISPLAY") != "" || os.Getenv("XDG_SESSION_TYPE") == "wayland"
}

// manos es para lo que toca o mira otras ventanas.
func manos() error {
	if wayland() {
		return errWay
	}
	return x11.abre()
}

func (q *equis) atom(n string) xproto.Atom {
	q.Lock()
	defer q.Unlock()
	if a, ok := q.atoms[n]; ok {
		return a
	}
	if r, e := xproto.InternAtom(q.c, false, uint16(len(n)), n).Reply(); e == nil {
		q.atoms[n] = r.Atom
		return r.Atom
	}
	return 0
}

func (q *equis) prop(w xproto.Window, n string) []byte {
	r, e := xproto.GetProperty(q.c, false, w, q.atom(n), 0, 0, 1<<16).Reply()
	if e != nil || r == nil {
		return nil
	}
	return r.Value
}

func (q *equis) lista(n string) (o []xproto.Window) {
	b := q.prop(q.s.Root, n)
	for i := 0; i+4 <= len(b); i += 4 {
		o = append(o, xproto.Window(xgb.Get32(b[i:])))
	}
	return
}

func pantallaTam() (int, int) {
	if x11.abre() != nil {
		return 1920, 1080
	}
	if g, e := xproto.GetGeometry(x11.c, xproto.Drawable(x11.s.Root)).Reply(); e == nil {
		return int(g.Width), int(g.Height)
	}
	return int(x11.s.WidthInPixels), int(x11.s.HeightInPixels)
}

// ---------- mouse
var ultimo struct {
	x, y int
	hay  bool
}

func donde() (int, int, bool) {
	if wayland() || x11.abre() != nil {
		return 0, 0, false
	}
	r, e := xproto.QueryPointer(x11.c, x11.s.Root).Reply()
	if e != nil {
		return 0, 0, false
	}
	return int(r.RootX), int(r.RootY), true
}

func lejos(a, b int) int {
	if a > b {
		return a - b
	}
	return b - a
}

func marcar() { ultimo.x, ultimo.y, ultimo.hay = donde() }
func tomado() bool {
	x, y, ok := donde()
	return ok && ultimo.hay && lejos(x, ultimo.x)+lejos(y, ultimo.y) > 90
}
func movido() bool {
	x, y, ok := donde()
	return ok && ultimo.hay && lejos(x, ultimo.x)+lejos(y, ultimo.y) > 1
}

func (q *equis) falso(tipo, detalle byte, x, y int) {
	xtest.FakeInput(q.c, tipo, detalle, 0, q.s.Root, int16(x), int16(y), 0)
	q.c.Sync()
}
func (q *equis) mueve(x, y int) { q.falso(xproto.MotionNotify, 0, x, y) }
func (q *equis) boton(b byte, baja bool) {
	t := byte(xproto.ButtonRelease)
	if baja {
		t = xproto.ButtonPress
	}
	q.falso(t, b, 0, 0)
}

func vuela(x, y int) {
	x0, y0, ok := donde()
	if !ok {
		return
	}
	d := math.Hypot(float64(x-x0), float64(y-y0))
	n := limita(int(d/38), 6, 24)
	for i := 1; i <= n; i++ {
		e := 1 - math.Pow(1-float64(i)/float64(n), 3)
		x11.mueve(x0+int(float64(x-x0)*e), y0+int(float64(y-y0)*e-math.Sin(math.Pi*e)*math.Min(90, d*.13)))
		time.Sleep(9 * time.Millisecond)
	}
	x11.mueve(x, y)
	time.Sleep(25 * time.Millisecond)
}

func enPantalla(x, y int) error {
	w, h := pantallaTam()
	if x < 0 || y < 0 || x >= w || y >= h {
		return errors.New("ese punto está fuera de la pantalla")
	}
	return nil
}

func clic(x, y, veces int, der bool, ms int) error {
	if err := manos(); err != nil {
		return err
	}
	if err := enPantalla(x, y); err != nil {
		return err
	}
	defer marcar()
	vuela(x, y)
	b := byte(1)
	if der {
		b = 3
	}
	for i := 0; i < max(1, veces); i++ {
		x11.boton(b, true)
		time.Sleep(time.Duration(max(18, ms)) * time.Millisecond)
		x11.boton(b, false)
		time.Sleep(60 * time.Millisecond)
	}
	return nil
}

func arrastrar(x, y, x2, y2, ms int) error {
	if err := manos(); err != nil {
		return err
	}
	if err := errors.Join(enPantalla(x, y), enPantalla(x2, y2)); err != nil {
		return err
	}
	defer marcar()
	vuela(x, y)
	x11.boton(1, true)
	time.Sleep(80 * time.Millisecond)
	for i := 1; i <= 24; i++ {
		x11.mueve(x+(x2-x)*i/24, y+(y2-y)*i/24)
		time.Sleep(time.Duration(max(240, ms)) * time.Millisecond / 24)
	}
	time.Sleep(80 * time.Millisecond)
	x11.boton(1, false)
	return nil
}

func rueda(arriba bool, x, y int, en bool) error {
	if err := manos(); err != nil {
		return err
	}
	defer marcar()
	if en {
		if err := enPantalla(x, y); err != nil {
			return err
		}
		vuela(x, y)
	}
	b := byte(5)
	if arriba {
		b = 4
	}
	for i := 0; i < 8; i++ {
		x11.boton(b, true)
		x11.boton(b, false)
		time.Sleep(18 * time.Millisecond)
	}
	return nil
}

// ---------- teclado
var teclas = map[string]uint32{"enter": 0xff0d, "intro": 0xff0d, "return": 0xff0d, "tab": 0xff09, "esc": 0xff1b, "escape": 0xff1b, "espacio": 0x20, "space": 0x20, "borrar": 0xff08, "backspace": 0xff08, "suprimir": 0xffff, "supr": 0xffff, "delete": 0xffff,
	"inicio": 0xff50, "home": 0xff50, "fin": 0xff57, "end": 0xff57, "repag": 0xff55, "pageup": 0xff55, "avpag": 0xff56, "pagedown": 0xff56, "izquierda": 0xff51, "left": 0xff51, "arriba": 0xff52, "up": 0xff52, "derecha": 0xff53, "right": 0xff53, "abajo": 0xff54, "down": 0xff54,
	"mas": 0x2b, "menos": 0x2d, "imprpant": 0xff61, "printscreen": 0xff61, "insert": 0xff63, "menu": 0xff67}
var mods = map[string]uint32{"ctrl": 0xffe3, "control": 0xffe3, "alt": 0xffe9, "shift": 0xffe1, "mayus": 0xffe1, "win": 0xffeb, "super": 0xffeb, "cmd": 0xffe3, "command": 0xffe3, "option": 0xffe9}

func atajo(n string) string {
	return map[string]string{"atras": "alt+izquierda", "escritorio": "win+d", "ventanas": "alt+tab", "ejemplo": "ctrl+c"}[n]
}

type mapa struct {
	min  int
	por  int
	syms []xproto.Keysym
}

func leeMapa() (m mapa, err error) {
	s := xproto.Setup(x11.c)
	m.min = int(s.MinKeycode)
	r, err := xproto.GetKeyboardMapping(x11.c, s.MinKeycode, byte(int(s.MaxKeycode)-m.min+1)).Reply()
	if err != nil {
		return m, err
	}
	m.por, m.syms = int(r.KeysymsPerKeycode), r.Keysyms
	return
}

// busca dice con qué tecla sale un símbolo y si necesita mayúsculas.
func (m mapa) busca(k uint32) (byte, bool, bool) {
	for nivel := 0; nivel < min(2, m.por); nivel++ {
		for i := 0; i*m.por < len(m.syms); i++ {
			if uint32(m.syms[i*m.por+nivel]) == k {
				return byte(m.min + i), nivel == 1, true
			}
		}
	}
	return 0, false, false
}

func (m mapa) libres() (o []byte) {
	for i := len(m.syms)/m.por - 1; i >= 0; i-- {
		vacia := true
		for j := 0; j < m.por; j++ {
			vacia = vacia && m.syms[i*m.por+j] == 0
		}
		if vacia {
			o = append(o, byte(m.min+i))
		}
	}
	return
}

func (q *equis) tecla(c byte, baja bool) {
	t := byte(xproto.KeyRelease)
	if baja {
		t = xproto.KeyPress
	}
	q.falso(t, c, 0, 0)
}

var reF = regexp.MustCompile(`^f([1-9]|1[0-2])$`)

func combo(s string) error {
	if err := manos(); err != nil {
		return err
	}
	m, err := leeMapa()
	if err != nil {
		return err
	}
	var ms []byte
	var c byte
	hayc := false
	for _, k := range strings.Split(strings.ToLower(s), "+") {
		k = strings.TrimSpace(k)
		sym, esMod := mods[k]
		if !esMod {
			ok := false
			if sym, ok = teclas[k]; !ok {
				if f := reF.FindStringSubmatch(k); f != nil {
					n, _ := strconv.Atoi(f[1])
					sym = 0xffbd + uint32(n)
				} else if len(k) == 1 && k[0] > ' ' && k[0] < 127 {
					sym = uint32(k[0])
				} else {
					return errors.New("no conozco la tecla " + k)
				}
			}
		}
		t, may, ok := m.busca(sym)
		if !ok {
			return errors.New("tu teclado no tiene la tecla " + k)
		}
		if esMod {
			ms = append(ms, t)
			continue
		}
		if may {
			if y, _, ok := m.busca(0xffe1); ok {
				ms = append(ms, y)
			}
		}
		c, hayc = t, true
	}
	if !hayc && len(ms) == 1 { // la tecla de inicio sola
		c, ms, hayc = ms[0], nil, true
	}
	if !hayc {
		return errors.New("falta una tecla")
	}
	for _, t := range ms {
		x11.tecla(t, true)
	}
	time.Sleep(15 * time.Millisecond)
	x11.tecla(c, true)
	time.Sleep(25 * time.Millisecond)
	x11.tecla(c, false)
	for i := len(ms) - 1; i >= 0; i-- {
		x11.tecla(ms[i], false)
	}
	return nil
}

func simbolo(r rune) uint32 {
	switch {
	case r == '\n':
		return 0xff0d
	case r == '\t':
		return 0xff09
	case r >= 0x20 && r <= 0x7e || r >= 0xa0 && r <= 0xff:
		return uint32(r)
	}
	return 0x01000000 | uint32(r)
}

// teclear escribe con el teclado de verdad. Lo que tu teclado no tiene (acentos, emojis) se le presta a una tecla vacía y luego se le quita.
func teclear(s string, seguir func() error) error {
	if err := manos(); err != nil {
		return err
	}
	if _, err := puedoTeclear(); err != nil {
		return err
	}
	m, err := leeMapa()
	if err != nil {
		return err
	}
	shift, _, _ := m.busca(0xffe1)
	libres := m.libres()
	prestadas := map[uint32]byte{}
	defer func() {
		for _, c := range prestadas {
			xproto.ChangeKeyboardMapping(x11.c, 1, xproto.Keycode(c), byte(m.por), make([]xproto.Keysym, m.por))
		}
		x11.c.Sync()
	}()
	letras := []rune(strings.ReplaceAll(s, "\r", ""))
	for i, r := range letras {
		if i%12 == 0 {
			if err := seguir(); err != nil {
				return err
			}
		}
		k := simbolo(r)
		c, may, ok := m.busca(k)
		if !ok {
			if c, ok = prestadas[k]; !ok {
				if len(libres) == 0 {
					return errors.New("tu teclado no me deja escribir «" + string(r) + "»")
				}
				if len(prestadas) >= len(libres) { // se acabaron: se empieza otra vez con las mismas
					time.Sleep(60 * time.Millisecond)
					prestadas = map[uint32]byte{}
				}
				usadas := map[byte]bool{}
				for _, q := range prestadas {
					usadas[q] = true
				}
				for _, q := range libres {
					if !usadas[q] {
						c = q
						break
					}
				}
				l := make([]xproto.Keysym, m.por)
				for j := range l {
					l[j] = xproto.Keysym(k)
				}
				xproto.ChangeKeyboardMapping(x11.c, 1, xproto.Keycode(c), byte(m.por), l)
				x11.c.Sync()
				prestadas[k] = c
				time.Sleep(45 * time.Millisecond) // para que las apps se enteren
			}
			may = false
		}
		if may {
			x11.tecla(shift, true)
		}
		x11.tecla(c, true)
		x11.tecla(c, false)
		if may {
			x11.tecla(shift, false)
		}
		time.Sleep(7 * time.Millisecond)
	}
	time.Sleep(80 * time.Millisecond)
	return nil
}

// ---------- volumen: con lo que traiga el sistema
func volumen(pactl, wpctl, amixer string) error {
	err := errors.New("no encontré cómo cambiar el volumen en este Linux")
	for _, q := range [][]string{{"pactl", "set-sink-volume", "@DEFAULT_SINK@", pactl}, {"wpctl", "set-volume", "-l", "1.0", "@DEFAULT_AUDIO_SINK@", wpctl}, {"amixer", "-q", "sset", "Master", amixer}} {
		if hay(q[0]) {
			if _, err = corre(4000, "", q[0], q[1:]...); err == nil {
				return nil
			}
			err = errors.New("esta salida de audio no deja cambiar el volumen")
		}
	}
	return err
}
func volumenA(n int) error {
	t := strconv.Itoa(limita(n, 0, 100)) + "%"
	return volumen(t, t, t)
}
func volumenMas(sube bool) error {
	if sube {
		return volumen("+10%", "10%+", "10%+")
	}
	return volumen("-10%", "10%-", "10%-")
}

// ---------- D-Bus
var bus struct {
	sync.Mutex
	c *dbus.Conn
}

func sesion() (*dbus.Conn, error) {
	bus.Lock()
	defer bus.Unlock()
	if bus.c != nil && bus.c.Connected() {
		return bus.c, nil
	}
	c, err := dbus.ConnectSessionBus()
	if err != nil {
		return nil, errors.New("no pude hablar con el escritorio")
	}
	bus.c = c
	return c, nil
}

func plazo(ms int) (context.Context, context.CancelFunc) {
	return context.WithTimeout(context.Background(), time.Duration(ms)*time.Millisecond)
}

// ---------- música: todos los reproductores de Linux hablan igual (MPRIS)
type toca struct{ nombre, estado, titulo, artista string }

func reproductores() (o []toca) {
	c, err := sesion()
	if err != nil {
		return
	}
	var l []string
	if c.BusObject().Call("org.freedesktop.DBus.ListNames", 0).Store(&l) != nil {
		return
	}
	sort.Strings(l)
	for _, n := range l {
		if !strings.HasPrefix(n, "org.mpris.MediaPlayer2.") {
			continue
		}
		ctx, fin := plazo(900)
		var p map[string]dbus.Variant
		if c.Object(n, "/org/mpris/MediaPlayer2").CallWithContext(ctx, "org.freedesktop.DBus.Properties.GetAll", 0, "org.mpris.MediaPlayer2.Player").Store(&p) == nil {
			t := toca{nombre: n}
			t.estado, _ = p["PlaybackStatus"].Value().(string)
			if m, ok := p["Metadata"].Value().(map[string]dbus.Variant); ok {
				t.titulo, _ = m["xesam:title"].Value().(string)
				if a, ok := m["xesam:artist"].Value().([]string); ok {
					t.artista = strings.Join(a, ", ")
				}
			}
			o = append(o, t)
		}
		fin()
	}
	sort.SliceStable(o, func(i, j int) bool { return o[i].estado == "Playing" && o[j].estado != "Playing" })
	return
}

func sonando() (rola, bool) {
	for _, t := range reproductores() {
		if t.titulo == "" || t.estado != "Playing" {
			continue
		}
		n := strings.Split(strings.TrimPrefix(t.nombre, "org.mpris.MediaPlayer2."), ".")[0]
		if t.artista == "" { // un navegador a veces lo pone todo en el título
			if r, ok := rolaEn([]ventana{{App: "chrome", Titulo: t.titulo + " - YouTube"}}); ok {
				return r, true
			}
		}
		return rola{t.artista, t.titulo, mayus(n)}, true
	}
	return rola{}, false
}

func multimedia(k string) error {
	if k == "mute" {
		for _, q := range [][]string{{"pactl", "set-sink-mute", "@DEFAULT_SINK@", "toggle"}, {"wpctl", "set-mute", "@DEFAULT_AUDIO_SINK@", "toggle"}, {"amixer", "-q", "sset", "Master", "toggle"}} {
			if hay(q[0]) {
				if _, err := corre(4000, "", q[0], q[1:]...); err == nil {
					return nil
				}
			}
		}
		return errors.New("no pude silenciar la computadora")
	}
	if l := reproductores(); len(l) > 0 {
		c, err := sesion()
		if err != nil {
			return err
		}
		ctx, fin := plazo(3000)
		defer fin()
		return c.Object(l[0].nombre, "/org/mpris/MediaPlayer2").CallWithContext(ctx, "org.mpris.MediaPlayer2.Player."+map[string]string{"play": "PlayPause", "next": "Next", "prev": "Previous"}[k], 0).Err
	}
	return errors.New("no hay música abierta. Abre Spotify, un video o tu reproductor")
}

// ---------- ventanas
func (q *equis) titulo(w xproto.Window) string {
	if t := q.prop(w, "_NET_WM_NAME"); len(t) > 0 {
		return string(t)
	}
	return string(q.prop(w, "WM_NAME"))
}

// los nombres de siempre, para que las reglas de cuidado los reconozcan
var clases = map[string]string{"google-chrome": "chrome", "chromium-browser": "chrome", "chromium": "chrome", "brave-browser": "brave", "microsoft-edge": "msedge", "firefox-esr": "firefox", "navigator": "firefox", "org.keepassxc.keepassxc": "keepassxc", "keepass2": "keepass", "seahorse": "passwords", "org.gnome.seahorse.application": "passwords", "kwalletmanager5": "passwords", "org.gnome.passwordsafe": "passwords", "org.gnome.world.secrets": "passwords", "gcr-prompter": "consent", "polkit-gnome-authentication-agent-1": "consent", "org.kde.polkit-kde-authentication-agent-1": "consent",
	"gnome-control-center": "system settings", "org.gnome.settings": "system settings", "systemsettings": "systemsettings", "systemsettings5": "systemsettings", "cinnamon-settings": "system settings", "xfce4-settings-manager": "system settings", "mate-control-center": "system settings"}
var reTermL = regexp.MustCompile(`terminal|konsole|^xterm|^uxterm|^urxvt|^rxvt|tilix|terminator|guake|yakuake|^kitty|^alacritty|^foot|wezterm|ghostty|ptyxis|kgx|gnome\.console|^st-`)

func (q *equis) app(w xproto.Window) string {
	p := strings.Split(strings.TrimRight(string(q.prop(w, "WM_CLASS")), "\x00"), "\x00")
	n := strings.ToLower(p[len(p)-1])
	if reTermL.MatchString(n) {
		return "terminal"
	}
	if c := clases[n]; c != "" {
		return c
	}
	return n
}

func (q *equis) ventana(w xproto.Window) ventana { return ventana{q.app(w), q.titulo(w)} }

func activa() xproto.Window {
	if b := x11.prop(x11.s.Root, "_NET_ACTIVE_WINDOW"); len(b) >= 4 {
		return xproto.Window(xgb.Get32(b))
	}
	return 0
}

func frente() ventana {
	if x11.abre() != nil {
		return ventana{}
	}
	if w := activa(); w != 0 {
		return x11.ventana(w)
	}
	return ventana{}
}

func enPunto(x, y int) ventana {
	if x11.abre() != nil {
		return ventana{}
	}
	l := x11.lista("_NET_CLIENT_LIST_STACKING")
	for i := len(l) - 1; i >= 0; i-- {
		w := l[i]
		a, e := xproto.GetWindowAttributes(x11.c, w).Reply()
		if e != nil || a.MapState != xproto.MapStateViewable {
			continue
		}
		g, e1 := xproto.GetGeometry(x11.c, xproto.Drawable(w)).Reply()
		t, e2 := xproto.TranslateCoordinates(x11.c, w, x11.s.Root, 0, 0).Reply()
		if e1 != nil || e2 != nil {
			continue
		}
		var m [4]int // la orilla que pone el escritorio
		if b := x11.prop(w, "_NET_FRAME_EXTENTS"); len(b) >= 16 {
			for k := range m {
				m[k] = int(xgb.Get32(b[k*4:]))
			}
		}
		if x >= int(t.DstX)-m[0] && y >= int(t.DstY)-m[2] && x < int(t.DstX)+int(g.Width)+m[1] && y < int(t.DstY)+int(g.Height)+m[3] {
			return x11.ventana(w)
		}
	}
	return ventana{App: "escritorio"}
}

func ventanas() (o []string) {
	if x11.abre() != nil {
		return
	}
	for _, w := range x11.lista("_NET_CLIENT_LIST") {
		if v := x11.ventana(w); reservada(v) == "" && v.Titulo != "" {
			o = append(o, corta(v.Titulo, 80))
		}
	}
	return
}

func enfocar(q string) (string, error) {
	if err := x11.abre(); err != nil {
		return "", err
	}
	n := norm(q)
	for _, soloApp := range []bool{true, false} {
		for _, w := range x11.lista("_NET_CLIENT_LIST") {
			v := x11.ventana(w)
			d := v.App
			if !soloApp {
				d = v.Titulo
			}
			if n == "" || reservada(v) != "" || !strings.Contains(norm(d), n) {
				continue
			}
			x11.alFrente(w)
			time.Sleep(250 * time.Millisecond)
			return v.nombre(), nil
		}
	}
	return "", errors.New("no hay una ventana abierta con ese nombre")
}

func (q *equis) alFrente(w xproto.Window) {
	e := xproto.ClientMessageEvent{Format: 32, Window: w, Type: q.atom("_NET_ACTIVE_WINDOW"), Data: xproto.ClientMessageDataUnionData32New([]uint32{2, 0, 0, 0, 0})}
	xproto.SendEvent(q.c, false, q.s.Root, xproto.EventMaskSubstructureRedirect|xproto.EventMaskSubstructureNotify, string(e.Bytes()))
	q.c.Sync()
}

func abrir(u string) error {
	if !hay("xdg-open") {
		return errors.New("falta xdg-utils para abrir eso")
	}
	return suelto("xdg-open", u)
}

func abrirPanel(u string) error {
	for _, n := range []string{"google-chrome", "google-chrome-stable", "chromium", "chromium-browser", "brave-browser", "microsoft-edge", "microsoft-edge-stable"} {
		if hay(n) {
			return suelto(n, "--app="+u, "--window-size=1060,760", "--class=Skycloude")
		}
	}
	return abrir(u)
}

// ---------- avisos y preguntas
func avisar(t string, mal bool) {
	t = tr(t)
	i := "--info"
	k := "--msgbox"
	if mal {
		i, k = "--warning", "--sorry"
	}
	if hay("zenity") {
		corre(70000, "", "zenity", i, "--no-markup", "--title=Skycloude", "--width=360", "--text="+t)
	} else if hay("kdialog") {
		corre(70000, "", "kdialog", "--title", "Skycloude", k, t)
	} else {
		notifica(t, nil, 0)
	}
}

func preguntar(t string) bool {
	si := "Sí"
	if enIngles() {
		si = "Yes"
	}
	tit := tr("Skycloude pregunta")
	var err error
	switch {
	case hay("zenity"):
		_, err = corre(62000, "", "zenity", "--question", "--no-markup", "--default-cancel", "--title="+tit, "--ok-label="+si, "--cancel-label=No", "--timeout=60", "--width=380", "--text="+t)
	case hay("kdialog"):
		_, err = corre(60000, "", "kdialog", "--title", tit, "--yes-label", si, "--no-label", "No", "--warningyesno", t)
	default:
		return notifica(t, []string{"si", si, "no", "No"}, 60) == "si"
	}
	time.Sleep(200 * time.Millisecond)
	return err == nil
}

// notifica usa los avisos del escritorio. Con botones, espera la respuesta; si nadie contesta, regresa vacío.
func notifica(t string, botones []string, seg int) string {
	c, err := sesion()
	if err != nil {
		return ""
	}
	o := c.Object("org.freedesktop.Notifications", "/org/freedesktop/Notifications")
	sen := make(chan *dbus.Signal, 16)
	if len(botones) > 0 {
		c.AddMatchSignal(dbus.WithMatchInterface("org.freedesktop.Notifications"))
		c.Signal(sen)
		defer c.RemoveSignal(sen)
	}
	var id uint32
	h := map[string]dbus.Variant{"urgency": dbus.MakeVariant(byte(map[bool]int{true: 2, false: 1}[seg > 0]))}
	if o.Call("org.freedesktop.Notifications.Notify", 0, "Skycloude", uint32(0), "skycloude", "Skycloude", t, append([]string{}, botones...), h, int32(max(8, seg)*1000)).Store(&id) != nil || len(botones) == 0 {
		return ""
	}
	fin := time.After(time.Duration(seg) * time.Second)
	for {
		select {
		case s := <-sen:
			if s == nil || len(s.Body) < 2 || s.Body[0] != any(id) {
				continue
			}
			if strings.HasSuffix(s.Name, "ActionInvoked") {
				r, _ := s.Body[1].(string)
				return r
			}
			if strings.HasSuffix(s.Name, "NotificationClosed") {
				return ""
			}
		case <-fin:
			o.Call("org.freedesktop.Notifications.CloseNotification", 0, id)
			return ""
		}
	}
}

// ---------- lo que hay en la pantalla: accesibilidad de Linux (AT-SPI)
type nodo struct {
	N string
	P dbus.ObjectPath
}

var a11 struct {
	sync.Mutex
	c *dbus.Conn
}

func ayudas() (*dbus.Conn, error) {
	a11.Lock()
	defer a11.Unlock()
	if a11.c != nil && a11.c.Connected() {
		return a11.c, nil
	}
	s, err := sesion()
	if err != nil {
		return nil, err
	}
	var d string
	if err = s.Object("org.a11y.Bus", "/org/a11y/bus").Call("org.a11y.Bus.GetAddress", 0).Store(&d); err != nil {
		return nil, err
	}
	s.Object("org.a11y.Bus", "/org/a11y/bus").Call("org.freedesktop.DBus.Properties.Set", 0, "org.a11y.Status", "IsEnabled", dbus.MakeVariant(true)) // para que las apps cuenten lo que muestran
	c, err := dbus.Connect(d)
	if err != nil {
		return nil, err
	}
	a11.c = c
	return c, nil
}

const acc = "org.a11y.atspi.Accessible"

var papeles = map[uint32]string{43: "Button", 62: "Button", 129: "Button", 88: "Hyperlink", 79: "Edit", 61: "Edit", 40: "Edit", 77: "Edit", 11: "ComboBox", 7: "CheckBox", 44: "RadioButton", 35: "MenuItem", 33: "MenuItem", 8: "MenuItem", 45: "MenuItem", 37: "TabItem", 32: "ListItem", 91: "TreeItem", 51: "Slider", 52: "Spinner", 29: "Text", 83: "Text", 27: "Image", 130: "CheckBox"}

func pregunta(c *dbus.Conn, n nodo, ms int, metodo string, args ...any) *dbus.Call {
	ctx, fin := plazo(ms)
	defer fin()
	return c.Object(n.N, n.P).CallWithContext(ctx, metodo, 0, args...)
}

func estados(c *dbus.Conn, n nodo) uint64 {
	var e []uint32
	if pregunta(c, n, 500, acc+".GetState").Store(&e) != nil || len(e) < 2 {
		return 0
	}
	return uint64(e[0]) | uint64(e[1])<<32
}

func hijos(c *dbus.Conn, n nodo) (o []nodo) {
	pregunta(c, n, 900, acc+".GetChildren").Store(&o)
	return
}

// recorre la ventana que está al frente. f recibe cada cosa visible, y dice si sigue.
func recorre(f func(nodo, uint64) bool) error {
	c, err := ayudas()
	if err != nil {
		return errors.New("este Linux no tiene prendida la accesibilidad. Prueba con una captura")
	}
	fin := time.Now().Add(4500 * time.Millisecond)
	var cola []nodo
	for _, app := range hijos(c, nodo{"org.a11y.atspi.Registry", "/org/a11y/atspi/accessible/root"}) {
		for _, w := range hijos(c, app) {
			if e := estados(c, w); e&(1<<1) != 0 && e&(1<<25) != 0 { // activa y a la vista
				cola = append(cola, w)
			}
		}
	}
	for n := 0; len(cola) > 0 && n < 1500 && time.Now().Before(fin); n++ {
		w := cola[0]
		cola = cola[1:]
		for _, h := range hijos(c, w) {
			e := estados(c, h)
			if e&(1<<25) == 0 { // no se ve
				continue
			}
			if !f(h, e) {
				return nil
			}
			cola = append(cola, h)
		}
	}
	return nil
}

func detalle(n nodo, e uint64) (o elem, ok bool) {
	c, err := ayudas()
	if err != nil {
		return
	}
	var r uint32
	if pregunta(c, n, 500, acc+".GetRole").Store(&r) != nil || papeles[r] == "" {
		return
	}
	var v dbus.Variant
	if pregunta(c, n, 500, "org.freedesktop.DBus.Properties.Get", acc, "Name").Store(&v) == nil {
		o.N, _ = v.Value().(string)
	}
	var q struct{ X, Y, W, H int32 }
	if pregunta(c, n, 500, "org.a11y.atspi.Component.GetExtents", uint32(0)).Store(&q) != nil || q.W < 4 || q.H < 4 {
		return
	}
	o.N = corta(strings.Join(strings.Fields(o.N), " "), 200)
	o.T, o.X, o.Y, o.W, o.H, o.E, o.P = papeles[r], int(q.X), int(q.Y), int(q.W), int(q.H), e&(1<<8) != 0, r == 40
	return o, o.N != "" || o.edita() || o.boton()
}

func elementos() (o []elem, err error) {
	w, h := pantallaTam()
	err = recorre(func(n nodo, e uint64) bool {
		if q, ok := detalle(n, e); ok && q.X >= 0 && q.Y >= 0 && q.X < w && q.Y < h {
			o = append(o, q)
		}
		return len(o) < 160
	})
	return
}

func elemEn(x, y int) *elem { return nil } // aquí se busca en la última lista

func foco() (n string, p bool) {
	recorre(func(q nodo, e uint64) bool {
		if e&(1<<12) == 0 {
			return true
		}
		if d, ok := detalle(q, e); ok {
			n, p = d.N, d.P
		}
		return false
	})
	return
}

// ---------- captura
func capturar() ([]byte, int, int, float64, error) {
	if err := manos(); err != nil {
		return nil, 0, 0, 0, err
	}
	w, h := pantallaTam()
	const alto = 512 // por tiras: una pantalla grande no cabe en una sola respuesta
	f := 1.0
	if w > 1366 {
		f = float64(w) / 1366
	}
	W, H := int(float64(w)/f), int(float64(h)/f)
	im := image.NewRGBA(image.Rect(0, 0, W, H))
	todo := make([]byte, 0, w*h*4)
	for y := 0; y < h; y += alto {
		n := min(alto, h-y)
		r, err := xproto.GetImage(x11.c, xproto.ImageFormatZPixmap, xproto.Drawable(x11.s.Root), 0, int16(y), uint16(w), uint16(n), 0xffffffff).Reply()
		if err != nil {
			return nil, 0, 0, 0, errors.New("no pude ver la pantalla")
		}
		if len(r.Data) < w*n*4 {
			return nil, 0, 0, 0, errors.New("esta pantalla usa pocos colores y no la puedo leer")
		}
		todo = append(todo, r.Data[:w*n*4]...)
	}
	for y := 0; y < H; y++ {
		y0, y1 := int(float64(y)*f), max(int(float64(y+1)*f), int(float64(y)*f)+1)
		for x := 0; x < W; x++ {
			x0, x1 := int(float64(x)*f), max(int(float64(x+1)*f), int(float64(x)*f)+1)
			var a, b, c, n int
			for j := y0; j < min(y1, h); j++ {
				for i := x0; i < min(x1, w); i++ {
					p := (j*w + i) * 4
					a, b, c, n = a+int(todo[p+2]), b+int(todo[p+1]), c+int(todo[p]), n+1
				}
			}
			p := im.PixOffset(x, y)
			im.Pix[p], im.Pix[p+1], im.Pix[p+2], im.Pix[p+3] = byte(a/n), byte(b/n), byte(c/n), 255
		}
	}
	var b bytes.Buffer
	if err := jpeg.Encode(&b, im, &jpeg.Options{Quality: 72}); err != nil {
		return nil, 0, 0, 0, err
	}
	return b.Bytes(), W, H, float64(w) / float64(W), nil
}

// ---------- apps: los accesos del menú
type acceso struct {
	nombres, exec []string
	local         string // su nombre en español
}

func (a acceso) nombre() string {
	if a.local != "" && !enIngles() {
		return a.local
	}
	return a.nombres[0]
}

var appsLin = map[string]string{"navegador": "firefox", "archivos": "files", "explorador de archivos": "files", "explorador": "files", "ajustes": "settings", "configuracion": "settings", "calculadora": "calculator", "bloc de notas": "text editor", "notas": "text editor", "word": "writer", "excel": "calc", "powerpoint": "impress", "fotos": "photos", "camara": "cheese", "reloj": "clocks", "clima": "weather", "calendario": "calendar", "tienda": "software", "edge": "microsoft edge"}
var carpetasL = map[string]string{"descargas": "DOWNLOAD", "documentos": "DOCUMENTS", "imagenes": "PICTURES", "musica carpeta": "MUSIC", "videos": "VIDEOS", "escritorio": "DESKTOP"}

func casaDatos() string {
	if d := os.Getenv("XDG_DATA_HOME"); filepath.IsAbs(d) {
		return d
	}
	home, _ := os.UserHomeDir()
	return filepath.Join(home, ".local", "share")
}

func menus() (o []string) {
	d := os.Getenv("XDG_DATA_DIRS")
	if d == "" {
		d = "/usr/local/share:/usr/share"
	}
	o = []string{casaDatos(), filepath.Join(casaDatos(), "flatpak/exports/share"), "/var/lib/flatpak/exports/share", "/var/lib/snapd/desktop"}
	return append(o, strings.Split(d, ":")...)
}

// partes corta un comando como lo pide el estándar de los accesos: con comillas y sin los %f.
func partes(s string) (o []string) {
	var b strings.Builder
	com, hay := false, false
	for i := 0; i < len(s); i++ {
		switch c := s[i]; {
		case c == '"':
			com, hay = !com, true
		case c == '\\' && com && i+1 < len(s):
			i++
			b.WriteByte(s[i])
		case c == ' ' && !com:
			if hay {
				o = append(o, b.String())
			}
			b.Reset()
			hay = false
		case c == '%' && i+1 < len(s):
			i++
			if s[i] == '%' {
				b.WriteByte('%')
				hay = true
			}
		default:
			b.WriteByte(c)
			hay = true
		}
	}
	if hay {
		o = append(o, b.String())
	}
	return
}

func leeAcceso(p string) (a acceso, ok bool) {
	f, err := os.Open(p)
	if err != nil {
		return
	}
	defer f.Close()
	s := bufio.NewScanner(f)
	dentro := false
	for s.Scan() {
		l := strings.TrimSpace(s.Text())
		if strings.HasPrefix(l, "[") {
			dentro = l == "[Desktop Entry]"
			continue
		}
		k, v, si := strings.Cut(l, "=")
		if !dentro || !si {
			continue
		}
		k, v = strings.TrimSpace(k), strings.TrimSpace(v)
		switch {
		case (k == "NoDisplay" || k == "Hidden" || k == "Terminal") && v == "true", k == "Type" && v != "Application", k == "Categories" && strings.Contains(v, "TerminalEmulator"):
			return a, false
		case k == "Name" || k == "Name[es]" || k == "Name[es_MX]" || k == "GenericName" || k == "GenericName[es]":
			a.nombres = append(a.nombres, v)
			if k == "Name[es]" || k == "Name[es_MX]" {
				a.local = v
			}
		case k == "Exec":
			a.exec = partes(v)
		}
	}
	return a, len(a.nombres) > 0 && len(a.exec) > 0
}

func abrirApp(q string) (string, error) {
	n := norm(q)
	if k, ok := carpetasL[n]; ok {
		d, err := corre(3000, "", "xdg-user-dir", k)
		if err != nil || d == "" {
			d, _ = os.UserHomeDir()
		}
		return q, abrir(d)
	}
	buscas := []string{n}
	if a := appsLin[n]; a != "" {
		buscas = append(buscas, a)
	}
	mejor, pun, vistos := acceso{}, 0, map[string]bool{}
	for _, d := range menus() {
		l, _ := os.ReadDir(filepath.Join(d, "applications"))
		for _, i := range l {
			if !strings.HasSuffix(i.Name(), ".desktop") || vistos[i.Name()] {
				continue
			}
			vistos[i.Name()] = true
			a, ok := leeAcceso(filepath.Join(d, "applications", i.Name()))
			if !ok || rePideTerm.MatchString(norm(a.nombres[0])) || reTermL.MatchString(norm(a.nombres[0])) || reservada(ventana{App: a.nombres[0]}) != "" {
				continue
			}
			for j, m := range a.nombres {
				m = norm(m)
				for k, b := range buscas {
					p := 0
					switch {
					case b == "":
					case m == b:
						p = 90
					case strings.HasPrefix(m, b+" "):
						p = 70
					case strings.Contains(" "+m+" ", " "+b+" "):
						p = 55
					case len(b) > 3 && strings.Contains(m, b):
						p = 30
					}
					if p -= min(9, len(m)/5) + k*3 + min(j, 3); p > pun {
						pun, mejor = p, a
					}
				}
			}
		}
	}
	if pun <= 0 {
		return "", errors.New("no encontré esa app en esta computadora: " + corta(q, 60))
	}
	return mejor.nombre(), suelto(mejor.exec[0], mejor.exec[1:]...)
}

// ---------- clave de IA: en el llavero del escritorio (GNOME, KDE y KeePassXC lo traen)
func guardarClave(k string) error { return guardarSecreto("clave", k) }
func leerClave() string           { return leerSecreto("clave") }

type secreto struct {
	Sesion dbus.ObjectPath
	Extra  []byte
	Valor  []byte
	Tipo   string
}

const llav = "org.freedesktop.secrets"

var errLlavero = errors.New("no encontré un llavero en este Linux. Instala gnome-keyring o KWallet para guardar tu clave")

func llavero() (c *dbus.Conn, s dbus.ObjectPath, err error) {
	if c, err = sesion(); err != nil {
		return
	}
	var v dbus.Variant
	ctx, fin := plazo(8000)
	defer fin()
	if c.Object(llav, "/org/freedesktop/secrets").CallWithContext(ctx, "org.freedesktop.Secret.Service.OpenSession", 0, "plain", dbus.MakeVariant("")).Store(&v, &s) != nil {
		err = errLlavero
	}
	return
}

// abrelo le pide al escritorio que desbloquee el llavero: la contraseña la escribe la persona en la ventana de su escritorio.
func abrelo(c *dbus.Conn, l []dbus.ObjectPath) bool {
	var ya []dbus.ObjectPath
	var p dbus.ObjectPath
	if c.Object(llav, "/org/freedesktop/secrets").Call("org.freedesktop.Secret.Service.Unlock", 0, l).Store(&ya, &p) != nil {
		return false
	}
	return p == "/" || aguarda(c, p)
}

func aguarda(c *dbus.Conn, p dbus.ObjectPath) bool {
	sen := make(chan *dbus.Signal, 8)
	c.AddMatchSignal(dbus.WithMatchObjectPath(p))
	c.Signal(sen)
	defer c.RemoveSignal(sen)
	if c.Object(llav, p).Call("org.freedesktop.Secret.Prompt.Prompt", 0, "").Err != nil {
		return false
	}
	for fin := time.After(90 * time.Second); ; {
		select {
		case s := <-sen:
			if s != nil && s.Path == p && strings.HasSuffix(s.Name, "Completed") && len(s.Body) > 0 {
				no, _ := s.Body[0].(bool)
				return !no
			}
		case <-fin:
			return false
		}
	}
}

func marca(n string) map[string]string { return map[string]string{"app": "skycloude", "que": n} }

func buscaSecreto(c *dbus.Conn, n string, abre bool) (dbus.ObjectPath, bool) {
	var libres, cerrados []dbus.ObjectPath
	if c.Object(llav, "/org/freedesktop/secrets").Call("org.freedesktop.Secret.Service.SearchItems", 0, marca(n)).Store(&libres, &cerrados) != nil {
		return "", false
	}
	if len(libres) > 0 {
		return libres[0], true
	}
	if len(cerrados) > 0 && abre && abrelo(c, cerrados) {
		return cerrados[0], true
	}
	return "", false
}

func guardarSecreto(n, k string) error {
	c, s, err := llavero()
	if err != nil {
		if k == "" {
			return nil
		}
		return err
	}
	if k == "" {
		if p, ok := buscaSecreto(c, n, true); ok {
			c.Object(llav, p).Call("org.freedesktop.Secret.Item.Delete", 0)
		}
		return nil
	}
	if !reClave.MatchString(k) && !reAdmin.MatchString(k) {
		return errors.New("esa clave no se ve bien")
	}
	var col dbus.ObjectPath
	if c.Object(llav, "/org/freedesktop/secrets").Call("org.freedesktop.Secret.Service.ReadAlias", 0, "default").Store(&col) != nil || col == "/" {
		return errLlavero
	}
	if !abrelo(c, []dbus.ObjectPath{col}) {
		return errors.New("el llavero está cerrado, así que no guardé la clave")
	}
	var it, p dbus.ObjectPath
	prop := map[string]dbus.Variant{"org.freedesktop.Secret.Item.Label": dbus.MakeVariant("Skycloude"), "org.freedesktop.Secret.Item.Attributes": dbus.MakeVariant(marca(n))}
	if err = c.Object(llav, col).Call("org.freedesktop.Secret.Collection.CreateItem", 0, prop, secreto{s, []byte{}, []byte(k), "text/plain"}, true).Store(&it, &p); err == nil && p != "/" && !aguarda(c, p) {
		err = errors.New("no")
	}
	if err != nil || leerSecreto(n) != k {
		return errors.New("el llavero no guardó la clave")
	}
	return nil
}

func leerSecreto(n string) string {
	c, s, err := llavero()
	if err != nil {
		return ""
	}
	p, ok := buscaSecreto(c, n, false)
	if !ok {
		return ""
	}
	var x secreto
	if c.Object(llav, p).Call("org.freedesktop.Secret.Item.GetSecret", 0, s).Store(&x) != nil {
		return ""
	}
	return strings.TrimSpace(string(x.Valor))
}

// ---------- carpetas
func dirDatos() string { return filepath.Join(casaDatos(), "skycloude") }
func destino() string  { return filepath.Join(dirDatos(), "skycloude") }

func carpetasClaude() []string {
	d := os.Getenv("XDG_CONFIG_HOME")
	if !filepath.IsAbs(d) {
		home, _ := os.UserHomeDir()
		d = filepath.Join(home, ".config")
	}
	if d = filepath.Join(d, "Claude"); esDir(d) {
		return []string{d}
	}
	return nil
}

func arrancar(string) error { return errors.New("en Linux se instala la versión nueva encima") }

func permisos() map[string]any {
	v := !wayland()
	return map[string]any{"pantalla": v, "accesibilidad": v}
}
func pedirPermiso(string) { avisar(mayus(errWay.Error())+".", true) }

// demo hace volar tu cursor en forma de ocho.
func demo() {
	if manos() != nil {
		return
	}
	w, h := pantallaTam()
	for i := 0; i <= 150; i++ {
		t := float64(i) / 150 * 4 * math.Pi
		r := math.Min(1, math.Min(float64(i), float64(150-i))/18)
		x11.mueve(w/2+int(math.Cos(t/2-math.Pi/2)*float64(w)*.2*r), h/2+int(math.Sin(t)*float64(h)*.16*r))
		time.Sleep(13 * time.Millisecond)
	}
	marcar()
}
