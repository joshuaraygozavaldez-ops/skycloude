//go:build windows || prueba

package main

import (
	"math"
	"math/rand/v2"
)

// La estela que deja el mouse cuando lo mueve Skycloude: arcoíris, fuego, estrellas, corazones,
// burbujas, galaxia, rayos, hielo o puntos. Aquí está el dibujo; la ventana transparente donde se ve está en estela_win.go.

type pt struct{ x, y float64 }

// ---------- lienzo: rellena figuras con bordes suaves en una imagen BGRA premultiplicada

type lienzo struct {
	px             []uint32
	w, h           int
	x0, y0, x1, y1 int // lo que se ha pintado en este cuadro
	acu            []float32
	iz, de         [franja]int
}

const franja = 96

func (l *lienzo) limpia() {
	for y := l.y0; y < l.y1; y++ {
		clear(l.px[y*l.w+l.x0 : y*l.w+l.x1])
	}
	l.x0, l.y0, l.x1, l.y1 = l.w, l.h, 0, 0
}

// rellena pinta un polígono. col es 0xRRGGBB y alfa va de 0 a 1.
func (l *lienzo) rellena(p []pt, col uint32, alfa float64) {
	if len(p) < 3 || alfa <= 0.004 {
		return
	}
	ax, ay, bx, by := math.Inf(1), math.Inf(1), math.Inf(-1), math.Inf(-1)
	for _, q := range p {
		ax, ay, bx, by = min(ax, q.x), min(ay, q.y), max(bx, q.x), max(by, q.y)
	}
	x0, y0, x1, y1 := max(0, int(math.Floor(ax))), max(0, int(math.Floor(ay))), min(l.w, int(math.Ceil(bx))+1), min(l.h, int(math.Ceil(by))+1)
	if x0 >= x1 || y0 >= y1 {
		return
	}
	l.x0, l.y0, l.x1, l.y1 = min(l.x0, x0), min(l.y0, y0), max(l.x1, x1), max(l.y1, y1)
	an := x1 - x0
	if len(l.acu) < (an+3)*franja {
		l.acu = make([]float32, (an+3)*franja)
	}
	r, g, b, a := float32(col>>16&255), float32(col>>8&255), float32(col&255), float32(min(alfa, 1))
	for y := y0; y < y1; y += franja {
		alto := min(franja, y1-y)
		for i := 0; i < alto; i++ {
			l.iz[i], l.de[i] = an+2, -1
		}
		ant := p[len(p)-1]
		for _, q := range p {
			l.borde(ant.x-float64(x0), ant.y-float64(y), q.x-float64(x0), q.y-float64(y), an, alto)
			ant = q
		}
		for i := 0; i < alto; i++ {
			if l.de[i] < 0 {
				continue
			}
			fila := l.acu[i*(an+3) : (i+1)*(an+3)]
			sal := l.px[(y+i)*l.w+x0 : (y+i)*l.w+x1]
			var s float32
			for x := l.iz[i]; x <= l.de[i]; x++ {
				s += fila[x]
				fila[x] = 0
				if x >= an {
					continue
				}
				c := s
				if c < 0 {
					c = -c
				}
				if c < .004 {
					continue
				}
				c = min(c, 1) * a
				v := sal[x]
				k := 1 - c
				sal[x] = uint32(float32(v>>24)*k+255*c+.5)<<24 | uint32(float32(v>>16&255)*k+r*c+.5)<<16 | uint32(float32(v>>8&255)*k+g*c+.5)<<8 | uint32(float32(v&255)*k+b*c+.5)
			}
		}
	}
}

// borde suma el área que deja un lado a su derecha, fila por fila
func (l *lienzo) borde(ax, ay, bx, by float64, an, alto int) {
	if ay == by {
		return
	}
	dir := 1.0
	if ay > by {
		dir, ax, ay, bx, by = -1, bx, by, ax, ay
	}
	if by <= 0 || ay >= float64(alto) {
		return
	}
	m := (bx - ax) / (by - ay)
	x := ax
	if ay < 0 {
		x -= ay * m
		ay = 0
	}
	tope := float64(an) + .999
	for y := int(ay); y < min(alto, int(math.Ceil(by))); y++ {
		dy := min(float64(y+1), by) - max(float64(y), ay)
		sig := x + m*dy
		d := dy * dir
		u, v := max(0, min(tope, min(x, sig))), max(0, min(tope, max(x, sig)))
		x = sig
		f := l.acu[y*(an+3):]
		i, j := int(u), int(math.Ceil(v))
		l.iz[y], l.de[y] = min(l.iz[y], i), max(l.de[y], j, i+1)
		if j <= i+1 {
			q := (u+v)/2 - float64(i)
			f[i] += float32(d - d*q)
			f[i+1] += float32(d * q)
			continue
		}
		s := 1 / (v - u)
		uf := u - float64(i)
		a0 := .5 * s * (1 - uf) * (1 - uf)
		vf := v - float64(j) + 1
		am := .5 * s * vf * vf
		f[i] += float32(d * a0)
		if j == i+2 {
			f[i+1] += float32(d * (1 - a0 - am))
		} else {
			a1 := s * (1.5 - uf)
			f[i+1] += float32(d * (a1 - a0))
			for k := i + 2; k < j-1; k++ {
				f[k] += float32(d * s)
			}
			a2 := a1 + float64(j-i-3)*s
			f[j-1] += float32(d * (1 - a2 - am))
		}
		f[j] += float32(d * am)
	}
}

// ---------- figuras
func pon(o []pt, f []pt, x, y, n, giro float64) []pt {
	s, c := math.Sincos(giro)
	o = o[:0]
	for _, q := range f {
		o = append(o, pt{x + (q.x*c-q.y*s)*n, y + (q.x*s+q.y*c)*n})
	}
	return o
}

func curva(o []pt, a, b, c, d pt, n int) []pt {
	for i := 1; i <= n; i++ {
		t := float64(i) / float64(n)
		u := 1 - t
		k0, k1, k2, k3 := u*u*u, 3*u*u*t, 3*u*t*t, t*t*t
		o = append(o, pt{a.x*k0 + b.x*k1 + c.x*k2 + d.x*k3, a.y*k0 + b.y*k1 + c.y*k2 + d.y*k3})
	}
	return o
}

var (
	fCirculo  = haz(28, func(a float64) pt { return pt{math.Cos(a), math.Sin(a)} })
	fEstrella = func() (o []pt) {
		for i := 0; i < 10; i++ {
			a, h := math.Pi*float64(i)/5-math.Pi/2, 1.0
			if i%2 == 1 {
				h = .47
			}
			o = append(o, pt{math.Cos(a) * h, math.Sin(a) * h})
		}
		return
	}()
	fLlama = func() []pt {
		o := []pt{{2.5, 0}}
		o = curva(o, pt{2.5, 0}, pt{1.35, .28}, pt{.8, 1}, pt{0, 1}, 7)
		o = curva(o, pt{0, 1}, pt{-.5523, 1}, pt{-1, .5523}, pt{-1, 0}, 6)
		o = curva(o, pt{-1, 0}, pt{-1, -.5523}, pt{-.5523, -1}, pt{0, -1}, 6)
		return curva(o, pt{0, -1}, pt{.8, -1}, pt{1.35, -.28}, pt{2.5, 0}, 7)
	}()
	fChispa = func() (o []pt) {
		for i := 0; i < 8; i++ {
			a, h := math.Pi*float64(i)/4, 1.0
			if i%2 == 1 {
				h = .24
			}
			o = append(o, pt{math.Cos(a) * h, math.Sin(a) * h})
		}
		return
	}()
	fCristal = []pt{{0, -1}, {.42, -.1}, {0, 1}, {-.42, -.1}}
	// un copo y el mismo copo más gordo, que hace de orilla
	brazo    = []pt{{.14, -.09}, {.46, -.08}, {.64, -.3}, {.76, -.22}, {.66, -.08}, {1, -.07}, {1, .07}, {.66, .08}, {.76, .22}, {.64, .3}, {.46, .08}, {.14, .09}}
	fCopo    = copo(brazo)
	fOrilla  = copo([]pt{{.2, -.2}, {.44, -.2}, {.62, -.47}, {.95, -.26}, {.82, -.2}, {1.14, -.2}, {1.14, .2}, {.82, .2}, {.95, .26}, {.62, .47}, {.44, .2}, {.2, .2}})
	fCorazon = func() []pt {
		o := []pt{{0, .95}}
		o = curva(o, pt{0, .95}, pt{-1.5, -.1}, pt{-.85, -1.15}, pt{0, -.42}, 14)
		return curva(o, pt{0, -.42}, pt{.85, -1.15}, pt{1.5, -.1}, pt{0, .95}, 14)
	}()
)

func copo(b []pt) (o []pt) {
	for i := 0; i < 6; i++ {
		s, c := math.Sincos(float64(i) * math.Pi / 3)
		for _, q := range b {
			o = append(o, pt{q.x*c - q.y*s, q.x*s + q.y*c})
		}
	}
	return
}

func haz(n int, f func(float64) pt) (o []pt) {
	for i := 0; i < n; i++ {
		o = append(o, f(2*math.Pi*float64(i)/float64(n)))
	}
	return
}

// aro es un círculo hueco: el de fuera y, de regreso, el de dentro
func aro(o []pt, x, y, n, g float64) []pt {
	o = o[:0]
	for _, q := range fCirculo {
		o = append(o, pt{x + q.x*(n+g/2), y + q.y*(n+g/2)})
	}
	o = append(o, o[0])
	z := max(0, n-g/2)
	o = append(o, pt{x + z, y})
	for i := len(fCirculo) - 1; i >= 0; i-- {
		o = append(o, pt{x + fCirculo[i].x*z, y + fCirculo[i].y*z})
	}
	return o
}

// tramo es una raya de a a b con ese grueso y puntas cuadradas
func tramo(o []pt, a, b pt, g float64) []pt {
	dx, dy := b.x-a.x, b.y-a.y
	h := math.Hypot(dx, dy)
	if h < .01 {
		return o[:0]
	}
	dx, dy = dx/h*g/2, dy/h*g/2
	return append(o[:0], pt{a.x - dx*.6 - dy, a.y - dy*.6 + dx}, pt{b.x + dx*.6 - dy, b.y + dy*.6 + dx}, pt{b.x + dx*.6 + dy, b.y + dy*.6 - dx}, pt{a.x - dx*.6 + dy, a.y - dy*.6 - dx})
}

// tiembla da siempre lo mismo para el mismo nudo y el mismo instante: así el rayo tiembla sin parpadear
func tiembla(n, t, s int) float64 {
	v := math.Sin(float64(n)*127.1+float64(t)*311.7+float64(s)*74.7) * 43758.5453
	return (v-math.Floor(v))*2 - 1
}

// ---------- estela
var (
	nebula = [4]uint32{0x7A5CFF, 0xC86BFF, 0x4F9DFF, 0xFF6BD6}
	astro  = [4]uint32{0xFFFFFF, 0xBFE3FF, 0xFFD0F2, 0xFFF3B8}
	nieve  = [4]uint32{0xFFFFFF, 0xCDEBFF, 0x8FD6FF, 0xE6F7FF}
	arco   = [5]uint32{0xFF6B7A, 0xFFB454, 0xFFDD4A, 0x9BE35A, 0x5AB0FF}
	amor   = [4]uint32{0xFF7EB6, 0xFF5C8A, 0xFFB3D1, 0xFF6B7A}
	colorE = [10]uint32{0xA48BFF, 0x4FD8B8, 0xFF8A65, 0xFF7EB6, 0xFFB454, 0xFF6B7A, 0x5AB0FF, 0x9BE35A, 0xFFDD4A, 0xDC78FF}
	brilla = [10]uint32{0xD9CDFF, 0xC2F6EA, 0xFFD0C2, 0xFFD0E5, 0xFFE2B8, 0xFFCDD2, 0xCDE6FF, 0xDDF8C2, 0xFFF3B8, 0xF3D2FF}
)

type mota struct {
	x, y, vx, vy, t, m, s, r, w float64
	k                           int
}

type nudo struct {
	x, y, vx, vy, t float64
	n               int
}

type toque struct{ x, y, t float64 }

const vidaCinta = .8

type estela struct {
	cual    string
	col     int
	d       float64 // escala de la pantalla: 1 al 100 %
	cola    pt      // de dónde sale, visto desde la punta del mouse
	motas   []mota
	cinta   []nudo
	toques  []toque
	ult     pt
	hay     bool
	resto   float64
	cuenta  int
	t       float64
	buf     []pt
	centros []pt
}

func nuevaEstela(cual string, col int, d float64) *estela {
	return &estela{cual: cual, col: limita(col, 0, len(colorE)-1), d: d, cola: pt{8 * d, 15 * d}}
}

func (e *estela) vacia() bool { return len(e.motas)+len(e.cinta)+len(e.toques) == 0 }

func az() float64 { return rand.Float64() }

// anda avanza dt segundos. puntos son los lugares por donde pasó el mouse; vuela dice si sigue en vuelo.
func (e *estela) anda(dt float64, puntos []pt, vuela bool) {
	e.t += dt
	j := 0
	for _, m := range e.motas {
		if m.t += dt; m.t >= m.m {
			continue
		}
		m.x += m.vx * dt
		m.y += m.vy * dt
		if e.cual == "fuego" {
			m.vy -= 95 * e.d * dt
		}
		e.motas[j] = m
		j++
	}
	e.motas = e.motas[:j]
	j = 0
	for _, n := range e.cinta {
		if n.t += dt; n.t >= vidaCinta || e.cual == "rayos" && n.t >= .5 {
			continue
		}
		f := 1 - min(1, dt*1.4)
		n.x += n.vx * dt
		n.y += n.vy * dt
		n.vx *= f
		n.vy *= f
		e.cinta[j] = n
		j++
	}
	e.cinta = e.cinta[:j]
	j = 0
	for _, q := range e.toques {
		if q.t += dt; q.t < .45 {
			e.toques[j] = q
			j++
		}
	}
	e.toques = e.toques[:j]
	if len(puntos) == 0 && vuela && e.hay { // quieto un momento: la estela sigue viva
		puntos = append(e.centros[:0], pt{e.ult.x - e.cola.x, e.ult.y - e.cola.y})
	}
	for i, p := range puntos {
		c := pt{p.x + e.cola.x, p.y + e.cola.y}
		if !e.hay {
			e.ult, e.hay, e.resto = c, true, 0
		}
		e.suelta(e.ult, c, dt/float64(len(puntos)), dt*(1-float64(i+1)/float64(len(puntos))))
		e.ult = c
	}
	if !vuela {
		e.hay = false
	}
}

// suelta deja estela de a a b. atraso es hace cuánto pasó por b.
func (e *estela) suelta(a, b pt, dt, atraso float64) {
	d := e.d
	largo := math.Hypot(b.x-a.x, b.y-a.y) / d
	if e.cual == "arcoiris" {
		n := limita(int(largo/9), 1, 16)
		for i := 1; i <= n; i++ {
			u := float64(i) / float64(n)
			if len(e.cinta) >= 260 {
				e.cinta = append(e.cinta[:0], e.cinta[1:]...)
			}
			e.cinta = append(e.cinta, nudo{a.x + (b.x-a.x)*u, a.y + (b.y-a.y)*u, 16 * d, 34 * d, atraso + (1-u)*dt, e.cuenta})
			e.cuenta++
		}
		return
	}
	if e.cual == "rayos" {
		e.resto = min(60, e.resto+(dt*60+largo)/9)
		n := int(e.resto)
		e.resto -= float64(n)
		for i := 1; i <= n; i++ {
			u := float64(i) / float64(n)
			if len(e.cinta) >= 260 {
				e.cinta = append(e.cinta[:0], e.cinta[1:]...)
			}
			e.cinta = append(e.cinta, nudo{a.x + (b.x-a.x)*u, a.y + (b.y-a.y)*u, 34 * d, 58 * d, atraso + (1-u)*dt, e.cuenta})
			e.cuenta++
		}
		return
	}
	quieta, cada := 0.0, 13.0
	switch e.cual {
	case "fuego":
		quieta, cada = 70, 3.8
	case "estrellas":
		quieta, cada = 7, 13
	case "corazones":
		quieta, cada = 4.5, 19
	case "burbujas":
		quieta, cada = 5.5, 15
	case "galaxia":
		quieta, cada = 18, 5
	case "hielo":
		quieta, cada = 7, 12
	}
	e.resto += dt*quieta + largo/cada
	for i := 0; e.resto >= 1 && i < 220 && len(e.motas) < 1100; i++ {
		e.resto--
		u := az()
		if e.cual == "puntos" {
			u = float64(i+1) * cada / max(largo, cada)
		}
		m := mota{x: a.x + (b.x-a.x)*u, y: a.y + (b.y-a.y)*u, t: atraso + (1-u)*dt, r: az() * 2 * math.Pi, k: rand.IntN(4)}
		switch e.cual {
		case "fuego":
			m.x += (az() - .5) * 11 * d
			m.y += (az() - .5) * 11 * d
			f := 30 + az()*60
			m.vx, m.vy = (.45*f+(az()-.5)*46)*d, (.5*f+(az()-.5)*40-18)*d
			m.m, m.s = .36+az()*.36, (5.2+az()*5.6)*d
			m.t += az() * .42 * m.m
		case "estrellas":
			m.x += (az() - .5) * 8 * d
			m.y += (az() - .5) * 8 * d
			m.vx, m.vy = (10+(az()-.5)*60)*d, (16+(az()-.5)*60)*d
			m.m, m.s, m.w = .75+az()*.5, (4.8+az()*5)*d, (az()-.5)*4.6
		case "corazones":
			m.vx, m.vy = (az()-.5)*34*d, -(34+az()*40)*d
			m.m, m.s, m.w = .95+az()*.5, (6.5+az()*5.5)*d, az()*6
		case "burbujas":
			m.vx, m.vy = (az()-.5)*30*d, -(24+az()*42)*d
			m.m, m.s, m.w = .95+az()*.55, (3.6+az()*6.4)*d, az()*6
		case "galaxia": // las nubecitas llevan 10 más en k
			m.x += (az() - .5) * 6 * d
			m.y += (az() - .5) * 6 * d
			if az() < .42 {
				m.k += 10
				m.vx, m.vy = (7+(az()-.5)*16)*d, (9+(az()-.5)*16)*d
				m.m, m.s = .8+az()*.5, (7+az()*6)*d
			} else {
				m.vx, m.vy = (9+(az()-.5)*34)*d, (12+(az()-.5)*34)*d
				m.m, m.s, m.w = .7+az()*.6, (4+az()*5)*d, az()*6
			}
		case "hielo":
			m.x += (az() - .5) * 8 * d
			m.y += (az() - .5) * 8 * d
			m.vx, m.vy = (5+(az()-.5)*30)*d, (16+az()*34)*d
			m.m, m.s, m.w = .9+az()*.55, (6+az()*5.4)*d, (az()-.5)*3.4
		default:
			m.m, m.s = .62, 3.4*d
		}
		e.motas = append(e.motas, m)
	}
	e.resto = min(e.resto, 1)
}

func (e *estela) pinta(l *lienzo) {
	d := e.d
	switch e.cual {
	case "arcoiris":
		e.pintaCinta(l)
	case "rayos":
		e.pintaRayos(l)
	case "galaxia": // primero las nubecitas de color, y encima las estrellas que dan vueltas
		for _, m := range e.motas {
			if m.k < 10 {
				continue
			}
			z := 1 - m.t/m.m
			n, a := m.s*(1+1.1*(1-z)), min(1, z*1.7)*min(1, m.t/.1)
			for i := 0; i < 6; i++ { // seis círculos encimados hacen la orilla suave
				e.buf = pon(e.buf, fCirculo, m.x, m.y, n*(1-float64(i)*.16), 0)
				l.rellena(e.buf, nebula[m.k-10], .115*a)
			}
		}
		for _, m := range e.motas {
			if m.k >= 10 {
				continue
			}
			z, g := 1-m.t/m.m, m.t*5+m.w
			r := 6 * d * (1 - z)
			e.buf = pon(e.buf, fChispa, m.x+math.Cos(g)*r, m.y+math.Sin(g)*r, m.s*min(1, m.t/.12)*(.5+.5*z), m.r+m.t)
			l.rellena(e.buf, astro[m.k], (.45+.55*math.Abs(math.Sin(m.t*8+m.w)))*min(1, z*2.2))
		}
	case "fuego": // primero lo rojo y naranja de todas las llamas, y encima los centros amarillos
		for capa := 0; capa < 2; capa++ {
			for _, m := range e.motas {
				z := 1 - m.t/m.m
				n := m.s * (.32 + .68*z) * min(1, .45+m.t/.07)
				c, a := uint32(0xE23B2E), .88*min(1, z*2.4)
				if capa == 1 {
					n *= .54
					c, a = 0xFFD447, .94*min(1, z*1.5)
					if z > .52 {
						c = 0xFFF6C4
					}
				} else if z > .66 {
					c = 0xFFC23C
				} else if z > .34 {
					c = 0xFF7A29
				}
				e.buf = pon(e.buf, fLlama, m.x, m.y, n, math.Atan2(m.vy, m.vx))
				l.rellena(e.buf, c, a)
			}
		}
	default:
		for _, m := range e.motas {
			z, sale := 1-m.t/m.m, min(1, m.t/.12)
			switch e.cual {
			case "estrellas":
				c := [4]uint32{0xFFDD4A, 0xFFF3B8, brilla[e.col], colorE[e.col]}[m.k]
				e.buf = pon(e.buf, fEstrella, m.x, m.y, m.s*sale*(.45+.55*z), m.r+m.w*m.t)
				l.rellena(e.buf, c, .98*min(1, z*2))
			case "hielo":
				x, n, g, a := m.x+math.Sin(m.t*3+m.r)*5*d, m.s*sale*(.62+.38*z), m.r+m.w*m.t, min(1, z*2.1)
				if m.k == 2 {
					e.buf = pon(e.buf, fCristal, x, m.y, n*1.24, g)
					l.rellena(e.buf, 0x3F9AE0, .6*a)
					e.buf = pon(e.buf, fCristal, x, m.y, n, g)
				} else {
					e.buf = pon(e.buf, fOrilla, x, m.y, n, g) // sin esta orilla la nieve no se ve sobre fondo blanco
					l.rellena(e.buf, 0x3F9AE0, .6*a)
					e.buf = pon(e.buf, fCopo, x, m.y, n, g)
				}
				l.rellena(e.buf, nieve[m.k], .98*a)
			case "corazones":
				e.buf = pon(e.buf, fCorazon, m.x+math.Sin(m.t*5+m.w)*4*d, m.y, m.s*sale*(.7+.3*z), math.Sin(m.t*4+m.w)*.24)
				l.rellena(e.buf, amor[m.k], .98*min(1, z*2.2))
			case "burbujas":
				f, a := 1.0, 1.0
				if z < .14 {
					f, a = 1+(.14-z)*3.4, z/.14
				}
				n, x := m.s*sale*f, m.x+math.Sin(m.t*4+m.w)*5*d
				c := uint32(0xCDE6FF)
				if m.k%2 == 0 {
					c = brilla[e.col]
				}
				e.buf = pon(e.buf, fCirculo, x, m.y, n, 0)
				l.rellena(e.buf, brilla[e.col], .25*a)
				e.buf = aro(e.buf, x, m.y, n, 1.6*d)
				l.rellena(e.buf, c, .92*a)
				e.buf = pon(e.buf, fCirculo, x-n*.36, m.y-n*.38, n*.2, 0)
				l.rellena(e.buf, 0xFFFFFF, .86*a)
			default:
				e.buf = pon(e.buf, fCirculo, m.x, m.y, m.s*(.35+.65*z), 0)
				l.rellena(e.buf, colorE[e.col], .95*min(1, z*1.8))
			}
		}
	}
	for _, q := range e.toques { // dónde hizo clic
		u := q.t / .45
		s := 1 - (1-u)*(1-u)*(1-u)
		e.buf = aro(e.buf, q.x, q.y, (6+24*s)*d, 3*(1-u)*d)
		l.rellena(e.buf, colorE[e.col], .9*(1-u))
	}
}

// pintaRayos dibuja dos hilos eléctricos que tiemblan por donde pasó el mouse
func (e *estela) pintaRayos(l *lienzo) {
	n := len(e.cinta)
	if n < 2 {
		return
	}
	d, tic := e.d, int(e.t*22)
	p, z := make([]pt, n, n+1), make([]float64, n, n+1)
	for hilo := 1; hilo >= 0; hilo-- {
		p, z = p[:n], z[:n]
		for i, q := range e.cinta {
			k := q.t / .5
			a := 9 * d * min(1, k*4.5)
			p[i], z[i] = pt{q.x + tiembla(q.n, tic, hilo)*a, q.y + tiembla(q.n, tic, hilo+5)*a}, max(0, 1-k)
		}
		if e.hay {
			p, z = append(p, e.ult), append(z, 1)
		}
		luz, centro := colorE[e.col], uint32(0xFFFFFF)
		if hilo == 1 {
			luz, centro = 0x5AB0FF, 0xD9F1FF
		}
		for i := 1; i < len(p); i++ {
			for v := 0.0; v < 2; v++ {
				e.buf = tramo(e.buf, p[i-1], p[i], (2+6*z[i])*(1-v*.45)*d)
				l.rellena(e.buf, luz, .2*min(1, z[i]*1.6))
			}
		}
		for i := 1; i < len(p); i++ {
			a := .96 * min(1, z[i]*1.8)
			e.buf = tramo(e.buf, p[i-1], p[i], (.8+1.5*z[i])*d)
			l.rellena(e.buf, centro, a)
			m := e.cuenta
			if i < n {
				m = e.cinta[i].n
			}
			if tiembla(m, tic, 9) > .62 { // una chispa que se abre
				s, c := math.Sincos(tiembla(m, tic, 11) * math.Pi)
				r := (8 + 8*z[i]) * d
				medio := pt{p[i-1].x + c*r*.5 + tiembla(m, tic, 13)*3*d, p[i-1].y + s*r*.5}
				e.buf = tramo(e.buf, p[i-1], medio, (.7+.7*z[i])*d)
				l.rellena(e.buf, centro, a)
				e.buf = tramo(e.buf, medio, pt{p[i-1].x + c*r, p[i-1].y + s*r}, (.7+.5*z[i])*d)
				l.rellena(e.buf, centro, a)
			}
		}
	}
}

// pintaCinta dibuja el arcoíris: cinco franjas que siguen el camino, ondean y se adelgazan
func (e *estela) pintaCinta(l *lienzo) {
	n := len(e.cinta)
	if n < 3 {
		return
	}
	d := e.d
	s, o, v, g := make([]pt, n), make([]pt, n), make([]pt, n), make([]float64, n)
	for i := range s {
		var a, b, h float64
		r := min(4, i, n-1-i)
		for k := -r; k <= r; k++ {
			f := 5 - math.Abs(float64(k))
			a += e.cinta[i+k].x * f
			b += e.cinta[i+k].y * f
			h += f
		}
		s[i] = pt{a / h, b / h}
	}
	for i := range s {
		a, b := s[max(0, i-2)], s[min(n-1, i+2)]
		dx, dy := b.x-a.x, b.y-a.y
		h := math.Hypot(dx, dy)
		if h < .01 {
			dx, dy, h = -.5, -.86, 1
		}
		v[i] = pt{-dy / h, dx / h}
		edad := e.cinta[i].t / vidaCinta
		g[i] = 3.7 * d * math.Pow(max(0, 1-edad), .72)
		onda := math.Sin(float64(e.cinta[i].n)*.16-e.t*10.5) * 3.2 * d * min(1, edad*2.6)
		o[i] = pt{s[i].x + v[i].x*onda, s[i].y + v[i].y*onda}
	}
	for f, c := range arco {
		a, b := float64(f)-2.5, float64(f)-1.42
		e.buf = e.buf[:0]
		for i := range o {
			e.buf = append(e.buf, pt{o[i].x + v[i].x*a*g[i], o[i].y + v[i].y*a*g[i]})
		}
		for i := n - 1; i >= 0; i-- {
			e.buf = append(e.buf, pt{o[i].x + v[i].x*b*g[i], o[i].y + v[i].y*b*g[i]})
		}
		l.rellena(e.buf, c, .96)
	}
}
