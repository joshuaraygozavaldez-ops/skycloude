//go:build simula || (!windows && !darwin && !linux)

package main

import (
	"context"
	"encoding/json"
	"os"
	"reflect"
	"strings"
	"testing"
	"time"
)

func limpiaSim(t *testing.T) {
	t.Helper()
	sim.Lock()
	sim.hechos, sim.pregunto, sim.avisos, sim.els, sim.alTocar, sim.punto = nil, nil, nil, nil, nil, nil
	sim.dice, sim.mouse, sim.secreto, sim.enFoco, sim.frente = true, false, false, "", ventana{App: "msedge", Titulo: "Prueba"}
	sim.Unlock()
	entrePartes = 1
	t.Setenv("SKYCLOUDE_DATOS", t.TempDir())
}

func corre1(t *testing.T, orden string) ([]string, string, bool, error) {
	t.Helper()
	limpiaSim(t)
	r := nuevoReloj(func(alarma) {}, func() {})
	defer r.quita(0)
	x, ok, err := alInstante(context.Background(), orden, r, func(string, string) {})
	sim.Lock()
	defer sim.Unlock()
	return sim.hechos, x, ok, err
}

func TestOrdenes(t *testing.T) {
	yt, g := "abre https://www.youtube.com/results?search_query=", "abre https://www.google.com/search?q="
	for _, c := range []struct {
		orden string
		hace  []string
	}{
		{"Abre YouTube y busca gatos", []string{yt + "gatos"}},
		{"Oye Skycloude, abre YouTube y busca gatos por favor.", []string{yt + "gatos"}},
		{"¿Puedes buscar?", nil},
		// se busca lo que se escribió, con sus acentos y su ñ
		{"busca feliz año nuevo", []string{g + "feliz%20a%C3%B1o%20nuevo"}},
		{"Pon Canción Mixteca", []string{yt + "Canci%C3%B3n%20Mixteca"}},
		{"busca Beyoncé en Spotify", []string{"abre https://open.spotify.com/search/Beyonc%C3%A9"}},
		{"busca pan y queso", []string{g + "pan%20y%20queso"}},
		{"busca recetas de pan, queso y jamón", []string{g + "recetas%20de%20pan%2C%20queso%20y%20jam%C3%B3n"}},
		{"pon el volumen al 40", []string{"volumen 40"}},
		{"abre la calculadora", []string{"app calculadora"}},
		{"abre la carpeta de descargas", []string{"app descargas"}},
		{"siguiente canción", []string{"música next"}},
		// varias en una
		{"abre la calculadora y sube el volumen", []string{"app calculadora", "volumen sube=true"}},
		{"abre YouTube y busca gatos y sube el volumen", []string{yt + "gatos", "volumen sube=true"}},
		{"Abre Spotify, pon el volumen al 30 y luego minimiza todo", []string{"app Spotify", "volumen 30", "teclas win+d"}},
		{"abre YouTube y pon el volumen al 40", []string{"abre https://www.youtube.com/", "volumen 40"}},
		{"busca recetas y abre WhatsApp", []string{g + "recetas", "app WhatsApp"}},
		{"pon Bad Bunny en Spotify y después baja el volumen", []string{"abre https://open.spotify.com/search/Bad%20Bunny", "volumen sube=false"}},
	} {
		h, _, ok, err := corre1(t, c.orden)
		if c.hace == nil {
			if ok {
				t.Errorf("%q no debería entenderse sin IA e hizo %q", c.orden, h)
			}
			continue
		}
		if !ok || err != nil || !reflect.DeepEqual(h, c.hace) {
			t.Errorf("%q\n  hizo  %q (%v, %v)\n  quería %q", c.orden, h, ok, err, c.hace)
		}
	}
}

// Si una parte hay que pensarla, no se hace nada a medias: la orden entera va a la IA.
func TestLoQueHayQuePensar(t *testing.T) {
	for _, o := range []string{
		"abre WhatsApp y manda un mensaje a mamá", "escribe una carta y ponle fecha", "resume esta página", "abre la calculadora y dime cuánto pago de renta",
		"compra unos audífonos", "avísame a las 5 si llueve", "ponme una alarma mañana", "abre Word y escribe hola y sube el volumen", "",
	} {
		if h, r, ok, err := corre1(t, o); ok || len(h) > 0 {
			t.Errorf("%q se hizo sin IA: %q %q %v", o, h, r, err)
		}
	}
}

func TestNoAbreTerminales(t *testing.T) {
	for _, o := range []string{"abre PowerShell", "abre la terminal", "abre cmd", "sube el volumen y abre powershell"} {
		h, _, ok, err := corre1(t, o)
		if !ok || err == nil || strings.Contains(strings.Join(h, " "), "app") {
			t.Errorf("%q: %q %v %v", o, h, ok, err)
		}
	}
}

func TestCuentas(t *testing.T) {
	b, err := os.ReadFile("../pruebas/cuentas.json") // los mismos casos que prueba la app del iPhone
	if err != nil {
		t.Skip("falta la carpeta de pruebas")
	}
	var casos [][2]string
	if err = json.Unmarshal(b, &casos); err != nil || len(casos) < 30 {
		t.Fatal(err, len(casos))
	}
	for _, c := range casos {

		r, ok, err := resuelve(nuevoDicho(c[0]).limpia().llano())
		if ok != (c[1] != "") || err != nil || r != c[1] {
			t.Errorf("%q = %q (%v, %v), quería %q", c[0], r, ok, err, c[1])
		}
	}
	if _, ok, err := resuelve("5 entre 0"); !ok || err == nil {
		t.Error("dividir entre cero tiene que avisar")
	}
	if _, ok, _ := resuelve(strings.Repeat("(", 150) + "1+1"); ok {
		t.Error("demasiados paréntesis")
	}
}

func TestDuracion(t *testing.T) {
	for _, c := range []struct {
		t   string
		d   time.Duration
		que string
	}{
		{"temporizador de 10 minutos", 10 * time.Minute, ""}, {"Pon un temporizador de 10 minutos para la pizza", 10 * time.Minute, "la pizza"}, {"timer 5 min", 5 * time.Minute, ""},
		{"temporizador de media hora", 30 * time.Minute, ""}, {"temporizador de una hora y media", 90 * time.Minute, ""}, {"temporizador de 1 hora y 20 minutos", 80 * time.Minute, ""},
		{"temporizador de un minuto y medio", 90 * time.Second, ""}, {"temporizador de 90 segundos", 90 * time.Second, ""}, {"temporizador de un cuarto de hora", 15 * time.Minute, ""},
		{"avísame en 20 minutos", 20 * time.Minute, ""}, {"Recuérdame en 20 minutos sacar la ropa", 20 * time.Minute, "sacar la ropa"}, {"avísame en 5 minutos que apague el horno", 5 * time.Minute, "apague el horno"},
		{"recuérdame sacar la Ropa en 20 minutos", 20 * time.Minute, "sacar la Ropa"}, {"recuérdame llamar a la abuela dentro de 2 horas", 2 * time.Hour, "llamar a la abuela"},
		{"temporizador para la pizza de 12 minutos", 12 * time.Minute, "para la pizza"}, {"ponme un temporizador de cinco minutos", 5 * time.Minute, ""}, {"temporizador de 10m", 10 * time.Minute, ""},
	} {
		d := nuevoDicho(c.t).limpia()
		m := d.casa(reTempo)
		if m == nil {
			m = d.casa(reAvisa)
		}
		if m == nil {
			t.Errorf("%q no se entendió", c.t)
			continue
		}
		if x, q := tiempoYque(m[1]); x != c.d || q != c.que && "para "+q != c.que {
			t.Errorf("%q = %v %q, quería %v %q", c.t, x, q, c.d, c.que)
		}
	}
	for d, q := range map[time.Duration]string{10 * time.Minute: "10 minutos", time.Hour: "1 hora", 90 * time.Minute: "1 hora y 30 minutos", 61 * time.Second: "1 minuto y 1 segundo", 3661 * time.Second: "1:01:01"} {
		if dura(d) != q {
			t.Errorf("%v = %q", d, dura(d))
		}
	}
}

func TestReloj(t *testing.T) {
	ya := time.Date(2026, 12, 28, 15, 0, 0, 0, time.Local)
	var sono []string
	r := &reloj{suena: func(a alarma) { sono = append(sono, a.Que) }, cambia: func() {}, ya: func() time.Time { return ya }, anda: true}
	ctx := context.Background()
	di := func(s string) string {
		h := planea(nuevoDicho(s), r)
		if h == nil {
			t.Fatalf("no entendí %q", s)
		}
		x, err := h(ctx)
		if err != nil {
			return "error: " + err.Error()
		}
		return x
	}
	for _, c := range [][2]string{
		{"temporizador de 10 minutos", "Temporizador de 10 minutos. Te aviso a las 3:10."}, {"avísame en 5 minutos que salga el Pan", "Te aviso a las 3:05: salga el Pan."},
		{"cuánto falta", "Faltan 5 minutos."}, {"temporizador de 30 horas", "error: Puedo avisarte desde 1 segundo hasta 24 horas."}, {"pon un temporizador", "error: ¿De cuánto tiempo? Dime, por ejemplo: «temporizador de 10 minutos»."},
	} {
		if x := di(c[0]); x != c[1] {
			t.Errorf("%q → %q, quería %q", c[0], x, c[1])
		}
	}
	ya = ya.Add(6 * time.Minute)
	if !r.revisa() || !reflect.DeepEqual(sono, []string{"salga el Pan"}) {
		t.Errorf("sonó %q", sono)
	}
	ya = ya.Add(9 * time.Hour) // la computadora se durmió: al despertar suena, una sola vez
	if r.revisa() || r.revisa() || len(sono) != 2 {
		t.Errorf("sonó %q", sono)
	}
	if x := di("cancela el temporizador"); x != "No hay ningún temporizador." {
		t.Error(x)
	}
	for i := 0; i < 12; i++ {
		di("temporizador de 1 minuto")
	}
	if x := di("temporizador de 1 minuto"); !strings.HasPrefix(x, "error: Ya tienes 12") {
		t.Error(x)
	}
	if x := di("cancela todos los temporizadores"); x != "Temporizadores cancelados." || len(r.lista()) != 0 {
		t.Error(x)
	}
}

func TestNorm(t *testing.T) {
	for _, c := range [][2]string{
		{"Com\u200bprar", "comprar"}, {"ＣＯＭＰＲＡＲ", "comprar"}, {"co\u0301digo de verificacio\u0301n", "codigo de verificacion"}, {"  Año_Nuevo  ", "ano nuevo"}, {"Pa\u00adgar", "pagar"}, {"À la carte ç", "a la carte c"},
	} {
		if norm(c[0]) != c[1] {
			t.Errorf("%q → %q", c[0], norm(c[0]))
		}
	}
	if x := compacta("man\u0303ana"); x != "mañana" {
		t.Errorf("%q", x)
	}
	d := nuevoDicho("¡Hola  Ñandú! 你好 😀 Ya")
	if len(d.tal) != len(d.n) {
		t.Error("las dos caras tienen que ir letra por letra")
	}
}

func FuzzPlanea(f *testing.F) {
	for _, s := range []string{"abre youtube y busca gatos", "temporizador de 10 minutos", "15% de 340", "Ñ y y y luego abre", "𝓪bre\u0301 , y busca"} {
		f.Add(s)
	}
	r := nuevoReloj(func(alarma) {}, func() {})
	f.Fuzz(func(t *testing.T, s string) {
		if len(s) < 2000 {
			planeaTodo(s, r) // no hace nada: solo no se tiene que caer
			norm(s)
		}
	})
}
