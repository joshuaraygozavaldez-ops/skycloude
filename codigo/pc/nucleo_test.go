//go:build simula || (!windows && !darwin && !linux)

package main

import (
	"context"
	"encoding/json"
	"io"
	"net/http"
	"net/http/httptest"
	"os"
	"reflect"
	"strings"
	"testing"
	"time"
)

func num(i int) *int { return &i }

func boton(n string, x, y int) elem {
	return elem{N: n, T: "Button", X: x, Y: y, W: 80, H: 30, E: true}
}

func pon1(els ...elem) {
	sim.Lock()
	sim.els = els
	sim.Unlock()
}

func hechos() []string { sim.Lock(); defer sim.Unlock(); return append([]string{}, sim.hechos...) }
func preguntas() []string {
	sim.Lock()
	defer sim.Unlock()
	return append([]string{}, sim.pregunto...)
}

func TestRiesgo(t *testing.T) {
	for _, c := range []struct {
		n     string
		boton bool
		r     string
	}{
		{"Comprar ahora", true, "dura"}, {"Place your order", true, "dura"}, {"Com\u200bprar", true, "dura"}, {"Sí", true, "dura"}, {"Enviar", true, "suave"}, {"Buscar", true, ""}, {"Siguiente", true, ""},
		// un botón con una frase larga se lee completo: antes solo contaba la primera palabra
		{"Al hacer clic aquí confirmas la compra de tu carrito por $499.00 MXN", true, "dura"},
		{"By clicking here you agree to pay $49.99 every month until you cancel", true, "dura"},
		{"Ver más tarde este video si quieres seguir donde te quedaste ayer en la noche", true, ""},
		// un correo o un video largo no pregunta por lo que diga a la mitad
		{"Juan Pérez, ayer, te mando el pago de la renta y el recibo de la compra del mes", false, ""},
		{"Eliminar todos los correos de esta carpeta y de las carpetas que hay adentro", false, "dura"},
	} {
		if r := riesgo(c.n, c.boton); r != c.r {
			t.Errorf("riesgo(%q) = %q, quería %q", c.n, r, c.r)
		}
	}
}

func TestTocarPorNombre(t *testing.T) {
	limpiaSim(t)
	v := nuevoPiloto(context.Background(), true)
	pon1(boton("Enviar dinero", 50, 50), boton("Abrir", 100, 100), elem{N: "Abrir", T: "Text", X: 300, Y: 300, W: 50, H: 20, E: true}, boton("Archivo", 200, 100), boton("Archivo", 600, 100))
	if _, err := v.hacer(paso{Action: "tap", En: "abrir"}); err != nil {
		t.Fatal(err)
	}
	if h := hechos(); !reflect.DeepEqual(h, []string{"clic 100,100 ×1"}) {
		t.Errorf("%q", h)
	}
	if _, err := v.hacer(paso{Action: "tap", En: "Archivo"}); err == nil || !strings.Contains(err.Error(), "hay 2") {
		t.Errorf("con dos iguales no se adivina: %v", err)
	}
	if _, err := v.hacer(paso{Action: "tap", En: "Nada"}); err == nil {
		t.Error("no existe")
	}
	if _, err := v.hacer(paso{Action: "tap"}); err == nil {
		t.Error("falta decir qué")
	}
	// por nombre también se pregunta antes de lo delicado
	sim.dice = false
	if _, err := v.hacer(paso{Action: "tap", En: "Enviar"}); err != errNo {
		t.Errorf("%v", err)
	}
	if p := preguntas(); len(p) != 1 || !strings.Contains(p[0], "Enviar dinero") {
		t.Errorf("%q", p)
	}
	if h := hechos(); len(h) != 1 {
		t.Errorf("dijo que no y aun así: %q", h)
	}
}

// Los números son de una pantalla: si cambió, no se puede tocar lo que ahora esté ahí.
func TestNumerosViejos(t *testing.T) {
	limpiaSim(t)
	v := nuevoPiloto(context.Background(), true)
	pon1(boton("Uno", 100, 100))
	v.mirar()
	if _, err := v.hacer(paso{Action: "tap", ID: num(0)}); err != nil {
		t.Fatal(err)
	}
	if _, err := v.hacer(paso{Action: "scroll_down"}); err != nil {
		t.Fatal(err)
	}
	if _, err := v.hacer(paso{Action: "tap", ID: num(0)}); err == nil || !strings.Contains(err.Error(), "ya no vale") {
		t.Errorf("después de desplazarse: %v", err)
	}
	v.mirar()
	sim.Lock()
	sim.frente.App = "otra"
	sim.Unlock()
	if _, err := v.hacer(paso{Action: "tap", ID: num(0)}); err == nil {
		t.Error("cambió la app de enfrente")
	}
	if n := len(hechos()); n != 2 {
		t.Errorf("%q", hechos())
	}
}

// Si la página cambia el botón justo antes del clic, se pregunta por el que está ahora.
func TestCambiazo(t *testing.T) {
	limpiaSim(t)
	v := nuevoPiloto(context.Background(), false)
	pon1(boton("Ver más", 100, 100))
	v.mirar()
	pon1(boton("Comprar ahora", 100, 100))
	sim.dice = false
	if _, err := v.hacer(paso{Action: "tap", ID: num(0)}); err != errNo {
		t.Errorf("%v %q", err, preguntas())
	}
	if len(hechos()) > 0 {
		t.Errorf("%q", hechos())
	}
}

func TestEsperaAQueAparezca(t *testing.T) {
	limpiaSim(t)
	v := nuevoPiloto(context.Background(), false)
	go func() { time.Sleep(500 * time.Millisecond); pon1(boton("Descarga lista", 10, 10)) }()
	r, err := v.hacer(paso{Action: "wait", En: "descarga lista", Segundos: 5})
	if err != nil || !strings.Contains(r, "Descarga lista") {
		t.Errorf("%q %v", r, err)
	}
	if _, err = v.hacer(paso{Action: "wait", En: "otra cosa", Segundos: .5}); err == nil {
		t.Error("no apareció y no lo dijo")
	}
}

func TestVariosPasosPorNombre(t *testing.T) {
	limpiaSim(t)
	v := nuevoPiloto(context.Background(), false)
	pon1(boton("Menú", 10, 10))
	sim.alTocar = func(x, y int) {
		pon1(boton("Menú", 10, 10), elem{N: "Buscar en ajustes", T: "Edit", X: 400, Y: 50, W: 200, H: 30, E: true})
	}
	b, mal, _ := v.usar("varios_pasos", json.RawMessage(`{"pasos":[{"action":"tap","en":"Menú"},{"action":"wait","en":"Buscar en ajustes"},{"action":"type","en":"Buscar en ajustes","text":"pantalla","enter":true}]}`))
	if mal {
		t.Fatalf("%v", b)
	}
	if h := hechos(); !reflect.DeepEqual(h, []string{"clic 10,10 ×1", "clic 400,50 ×1", "escribe pantalla", "teclas enter"}) {
		t.Errorf("%q", h)
	}
}

func TestLoProhibidoSigueProhibido(t *testing.T) {
	limpiaSim(t)
	v := nuevoPiloto(context.Background(), true)
	pon1(elem{N: "Contraseña", T: "Edit", X: 10, Y: 10, W: 90, H: 20, E: true, P: true}, elem{N: "Código de verificación", T: "Edit", X: 10, Y: 90, W: 90, H: 20, E: true})
	for _, n := range []string{"Contraseña", "Código de verificación"} {
		if _, err := v.hacer(paso{Action: "type", En: n, Text: "1234"}); err == nil || !strings.Contains(err.Error(), "bloqueado") {
			t.Errorf("%s: %v", n, err)
		}
	}
	sim.Lock()
	sim.frente = ventana{App: "chrome", Titulo: "BBVA México | Banca en línea"}
	sim.Unlock()
	pon1(boton("Entrar", 10, 10))
	for _, p := range []paso{{Action: "tap", En: "Entrar"}, {Action: "wait", En: "Entrar", Segundos: .1}, {Action: "type", Text: "hola"}} {
		if _, err := v.hacer(p); err == nil || !strings.Contains(err.Error(), "bloqueado") {
			t.Errorf("%s en un banco: %v", p.Action, err)
		}
	}
	if len(hechos()) > 0 {
		t.Errorf("%q", hechos())
	}
	sim.Lock()
	sim.mouse = true
	sim.Unlock()
	if _, err := v.hacer(paso{Action: "back"}); err != errTomado {
		t.Errorf("movió el mouse: %v", err)
	}
}

func TestRepetido(t *testing.T) {
	var r repetido
	c := []obj{{"type": "text", "text": "igual"}}
	if r.ve("tocar", []byte(`{}`), c) != "" || r.ve("tocar", []byte(`{}`), c) != "" || r.ve("tocar", []byte(`{}`), c) == "" {
		t.Error("a la tercera avisa")
	}
	if r.ve("tocar", []byte(`{}`), []obj{{"type": "text", "text": "cambió"}}) != "" {
		t.Error("si la pantalla cambió, no está atorada")
	}
}

func TestEspera(t *testing.T) {
	for _, c := range []struct {
		s    string
		i, r int
	}{{"", 0, 2200}, {"", 1, 4400}, {"3", 0, 3200}, {"9999", 0, 30200}, {"mañana", 0, 2200}, {"-1", 0, 2200}} {
		if x := espera(c.s, c.i); x != c.r {
			t.Errorf("espera(%q, %d) = %d", c.s, c.i, x)
		}
	}
}

// Una conversación completa con un Claude de mentira: revisa el formato que se manda y que se siga el camino.
func TestAgenteConClaude(t *testing.T) {
	limpiaSim(t)
	pon1(boton("Reproducir", 40, 40))
	var pidio []map[string]any
	s := httptest.NewServer(http.HandlerFunc(func(w http.ResponseWriter, q *http.Request) {
		var m map[string]any
		b, _ := io.ReadAll(q.Body)
		json.Unmarshal(b, &m)
		pidio = append(pidio, m)
		switch len(pidio) {
		case 1:
			w.Header().Set("Retry-After", "0")
			w.WriteHeader(429)
		case 2:
			io.WriteString(w, `{"content":[{"type":"text","text":"Voy."},{"type":"tool_use","id":"a1","name":"tocar","input":{"action":"tap","en":"Reproducir"}}],"usage":{"input_tokens":100,"output_tokens":10,"cache_read_input_tokens":1000}}`)
		default:
			io.WriteString(w, `{"content":[{"type":"text","text":"Ya está sonando."}],"usage":{"input_tokens":50,"output_tokens":5}}`)
		}
	}))
	defer s.Close()
	defer func(u string) { urlClaude = u }(urlClaude)
	urlClaude = s.URL
	gasto, notas := int64(0), []string{}
	a := &agente{clave: "sk-ant-prueba", modelo: "claude-haiku-5-5", nota: func(t, _ string) { notas = append(notas, t) }, gasto: func(n int64) { gasto += n }}
	r, err := a.cumplir(context.Background(), "dale a reproducir", "")
	if err != nil || r != "Ya está sonando." || gasto != 265 {
		t.Fatalf("%q %v gasto=%d", r, err, gasto)
	}
	if h := hechos(); !reflect.DeepEqual(h, []string{"clic 40,40 ×1"}) || !reflect.DeepEqual(notas, []string{"¡Clic! «Reproducir»"}) {
		t.Errorf("%q %q", h, notas)
	}
	ms := pidio[2]["messages"].([]any)
	marcas := 0
	for i, m := range ms {
		for _, b := range m.(map[string]any)["content"].([]any) {
			if b.(map[string]any)["cache_control"] != nil {
				if marcas++; i != len(ms)-1 {
					t.Error("la marca de caché va solo en el último mensaje")
				}
			}
		}
	}
	if len(ms) != 3 || marcas != 1 {
		t.Errorf("%d mensajes, %d marcas", len(ms), marcas)
	}
}

func TestMCP(t *testing.T) {
	limpiaSim(t)
	if err := ponRutina("", rutina{Nombre: "Modo estudio", Pasos: []pasoR{{T: "abre la calculadora"}, {T: "resume mis notas"}, {T: "sube el volumen"}}}); err != nil {
		t.Fatal(err)
	}
	var o strings.Builder
	servir(strings.NewReader(`{"jsonrpc":"2.0","id":1,"method":"initialize","params":{"protocolVersion":"2025-06-18"}}
{"jsonrpc":"2.0","method":"notifications/initialized"}
{"jsonrpc":"2.0","id":2,"method":"tools/list"}
{"jsonrpc":"2.0","id":3,"method":"tools/call","params":{"name":"rutina","arguments":{}}}
{"jsonrpc":"2.0","id":4,"method":"tools/call","params":{"name":"rutina","arguments":{"nombre":"estudio"}}}
{"jsonrpc":"2.0","id":5,"method":"tools/call","params":{"name":"rutina","arguments":{"nombre":"no existe"}}}
esto no es json
`), &o)
	l := strings.Split(strings.TrimSpace(o.String()), "\n")
	if len(l) != 6 {
		t.Fatalf("%d respuestas:\n%s", len(l), o.String())
	}
	for i, q := range [][]string{{`"Skycloude"`, `"` + version + `"`}, {`"rutina"`, `"varios_pasos"`, `"en"`}, {"Modo estudio (3 pasos)"}, {"Abriendo la calculadora", "2. resume mis notas", "3. sube el volumen"}, {`"isError":true`}, {"-32700"}} {
		for _, x := range q {
			if x == "Abriendo la calculadora" {
				x = "Abriendo calculadora"
			}
			if !strings.Contains(l[i], x) {
				t.Errorf("respuesta %d sin %q: %s", i+1, x, l[i])
			}
		}
	}
	// lo que toca pensar y lo que va después no se hizo: se le dejó a Claude, en orden
	if h := hechos(); !reflect.DeepEqual(h, []string{"app calculadora"}) {
		t.Errorf("%q", h)
	}
}

func TestDiagnosticoNoCuentaSecretos(t *testing.T) {
	limpiaSim(t)
	guardarClave("sk-ant-SECRETO-123456789012345")
	defer guardarClave("")
	ponRutina("", rutina{Nombre: "Rutina privada", Pasos: []pasoR{{T: "abre mi diario"}}})
	d := diagnostico(ajustes{Modelo: "claude-haiku-5-5", Estilo: "habla como mi ex"}, "claude")
	for _, x := range []string{"SECRETO", "privada", "diario", "mi ex", os.Getenv("SKYCLOUDE_DATOS")} {
		if strings.Contains(d, x) {
			t.Errorf("el diagnóstico cuenta %q:\n%s", x, d)
		}
	}
	if !strings.Contains(d, "Rutinas: 1") || !strings.Contains(d, version) {
		t.Error(d)
	}
}
