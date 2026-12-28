package main

import (
	"errors"
	"math"
	"regexp"
	"strconv"
	"strings"
)

// Cuentas sin internet y sin IA: «cuánto es 15% de 340», «25 por 4», «raíz cuadrada de 81».
// Lee la operación con un analizador propio; nunca ejecuta texto como código.

var (
	reCuenta0  = regexp.MustCompile(`^(?:cuanto (?:es|son|da|sale|vale)|calcula|calculame|resuelve|a cuanto equivale)(?: el| la)? `)
	rePorCient = regexp.MustCompile(`(\d) ?(?:por ?ciento|%) de(?:l)? `)
	reMil      = regexp.MustCompile(`(\d),(\d{3})(\D|$)`)
	reComaDec  = regexp.MustCompile(`(\d),(\d)`)
	rePorX     = regexp.MustCompile(`([\d)%]) ?x ?([\d(])`)
	reSoloCta  = regexp.MustCompile(`^[\d.+*/^()%√ -]+$`)
	reOpera    = regexp.MustCompile(`[\d)%] *[+*/^-] *[\d(√-]|√|%`)
	reNoCuenta = regexp.MustCompile(`^\d+(?:-\d+){2,}$|^\d+(?:/\d+){2,}$`) // un teléfono o una fecha
	enSignos   = strings.NewReplacer(
		"la mitad de ", "0.5*", "mitad de ", "0.5*", "el doble de ", "2*", "doble de ", "2*", "el triple de ", "3*", "triple de ", "3*",
		"raiz cuadrada de ", "√", "raiz de ", "√", " al cuadrado", "^2", " al cubo", "^3", " elevado a la ", "^", " elevado al ", "^", " elevado a ", "^",
		" dividido entre ", "/", " dividido por ", "/", " dividido ", "/", " entre ", "/", " multiplicado por ", "*", " por ciento", "%", " por ", "*", " mas ", "+", " menos ", "-",
		"×", "*", "÷", "/", "·", "*", "−", "-", "$", "")
	errCero   = errors.New("No se puede dividir entre cero.")
	errCuenta = errors.New("cuenta rara")
)

// resuelve hace la operación si el texto llano es una. ok es false si no lo es.
func resuelve(n string) (r string, ok bool, err error) {
	if reNoCuenta.MatchString(n) {
		return "", false, nil
	}
	n = reCuenta0.ReplaceAllString(n, "")
	n = rePorCient.ReplaceAllString(n, "$1%*")
	n = enSignos.Replace(n)
	for reMil.MatchString(n) { // 1,200,000: aquí la coma separa miles
		n = reMil.ReplaceAllString(n, "$1$2$3")
	}
	n = reComaDec.ReplaceAllString(n, "$1.$2")
	for rePorX.MatchString(n) {
		n = rePorX.ReplaceAllString(n, "$1*$2")
	}
	if len(n) > 200 || !reSoloCta.MatchString(n) || !reOpera.MatchString(n) {
		return "", false, nil
	}
	c := &cta{s: strings.ReplaceAll(n, " ", "")}
	v, err := c.suma()
	if err == nil && c.i < len(c.s) {
		err = errCuenta
	}
	if errors.Is(err, errCuenta) {
		return "", false, nil
	}
	if err != nil {
		return "", true, err
	}
	if math.IsInf(v, 0) || math.IsNaN(v) {
		return "", true, errors.New("Ese resultado no lo puedo escribir.")
	}
	return numero(v), true, nil
}

// numero escribe el resultado con comas de miles y sin colas como 0.30000000000000004.
func numero(v float64) string {
	if v == 0 {
		return "0"
	}
	if a := math.Abs(v); a >= 1e15 || a < 1e-9 {
		return strconv.FormatFloat(v, 'g', 10, 64)
	}
	s := strconv.FormatFloat(v, 'f', max(0, min(10, 14-int(math.Floor(math.Log10(math.Abs(v)))))), 64)
	if strings.Contains(s, ".") {
		s = strings.TrimRight(strings.TrimRight(s, "0"), ".")
	}
	signo := ""
	if strings.HasPrefix(s, "-") {
		signo, s = "-", s[1:]
	}
	e, d, hay := strings.Cut(s, ".")
	for i := len(e) - 3; i > 0; i -= 3 {
		e = e[:i] + "," + e[i:]
	}
	if hay {
		e += "." + d
	}
	return signo + e
}

type cta struct {
	s string
	i int
	h int  // paréntesis abiertos
	p bool // lo último que leyó fue un porcentaje solo, como el de «340 + 15%»
}

func (c *cta) ve() byte {
	if c.i < len(c.s) {
		return c.s[c.i]
	}
	return 0
}

func (c *cta) suma() (float64, error) {
	a, err := c.producto()
	for err == nil && (c.ve() == '+' || c.ve() == '-') {
		op := c.ve()
		c.i++
		var b float64
		if b, err = c.producto(); err != nil {
			break
		}
		if c.p { // 340 + 15% es 340 más el 15% de 340
			b *= a
		}
		if op == '-' {
			b = -b
		}
		a, c.p = a+b, false
	}
	return a, err
}

func (c *cta) producto() (float64, error) {
	a, err := c.potencia()
	for err == nil && (c.ve() == '*' || c.ve() == '/') {
		op := c.ve()
		c.i++
		var b float64
		if b, err = c.potencia(); err != nil {
			break
		}
		c.p = false
		if op == '*' {
			a *= b
		} else if b == 0 {
			err = errCero
		} else {
			a /= b
		}
	}
	return a, err
}

func (c *cta) potencia() (float64, error) {
	a, err := c.signo()
	if err == nil && c.ve() == '^' {
		c.i++
		if c.h++; c.h > 40 {
			return 0, errCuenta
		}
		b, e := c.potencia() // 2^3^2 es 2^(3^2)
		c.h--
		c.p = false
		return math.Pow(a, b), e
	}
	return a, err
}

func (c *cta) signo() (float64, error) {
	c.p = false
	switch c.ve() {
	case '-', '+':
		s := c.ve()
		c.i++
		if c.h++; c.h > 40 {
			return 0, errCuenta
		}
		v, err := c.potencia() // -3^2 es -9
		c.h--
		if s == '-' {
			v = -v
		}
		return v, err
	}
	if strings.HasPrefix(c.s[c.i:], "√") {
		c.i += len("√")
		if c.h++; c.h > 40 {
			return 0, errCuenta
		}
		v, err := c.signo()
		c.h--
		if err == nil && v < 0 {
			err = errors.New("Un número negativo no tiene raíz cuadrada real.")
		}
		return math.Sqrt(v), err
	}
	var v float64
	if c.ve() == '(' {
		c.i++
		if c.h++; c.h > 40 {
			return 0, errCuenta
		}
		var err error
		if v, err = c.suma(); err != nil {
			return 0, err
		}
		if c.ve() != ')' {
			return 0, errCuenta
		}
		c.i++
		c.h--
	} else {
		j := c.i
		for j < len(c.s) && (c.s[j] >= '0' && c.s[j] <= '9' || c.s[j] == '.') {
			j++
		}
		var err error
		if v, err = strconv.ParseFloat(c.s[c.i:j], 64); err != nil {
			return 0, errCuenta
		}
		c.i = j
	}
	c.p = false
	if c.ve() == '%' {
		c.i++
		v /= 100
		c.p = true
	}
	return v, nil
}
