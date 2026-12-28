package main

import (
	"regexp"
	"strings"
	"unicode"
	"unicode/utf8"
)

// Texto: comparar sin acentos ni mayúsculas, y sin perder lo que la persona escribió de verdad.

// acentos sueltos (así los manda la Mac) que se juntan con su letra
var junta = map[[2]rune]rune{
	{'a', 0x301}: 'á', {'e', 0x301}: 'é', {'i', 0x301}: 'í', {'o', 0x301}: 'ó', {'u', 0x301}: 'ú', {'u', 0x308}: 'ü', {'n', 0x303}: 'ñ',
	{'A', 0x301}: 'Á', {'E', 0x301}: 'É', {'I', 0x301}: 'Í', {'O', 0x301}: 'Ó', {'U', 0x301}: 'Ú', {'U', 0x308}: 'Ü', {'N', 0x303}: 'Ñ',
}

// compacta junta los acentos sueltos, deja un solo espacio y quita las letras invisibles. Una página podría
// escribir «Com​prar» con un espacio de ancho cero en medio para que Skycloude no reconozca el botón.
func compacta(s string) string {
	var o []rune
	espacio := false
	for _, r := range s {
		switch {
		case unicode.IsSpace(r) || r == 0x2800 || r == 0x3164:
			espacio = len(o) > 0
			continue
		case unicode.Is(unicode.Cf, r) || r == 0x34F || r >= 0xFE00 && r <= 0xFE0F:
			continue
		case r >= 0x300 && r <= 0x36F:
			if !espacio && len(o) > 0 {
				if j, ok := junta[[2]rune{o[len(o)-1], r}]; ok {
					o[len(o)-1] = j
				}
			}
			continue
		}
		if espacio {
			o = append(o, ' ')
			espacio = false
		}
		o = append(o, r)
	}
	return string(o)
}

var plano = func() map[rune]rune {
	m := map[rune]rune{}
	for b, l := range map[rune]string{'a': "áàâäãå", 'e': "éèêë", 'i': "íìîï", 'o': "óòôöõ", 'u': "úùûü", 'n': "ñ", 'c': "ç"} {
		for _, r := range l {
			m[r] = b
		}
	}
	return m
}()

// llano pasa una letra a minúscula sin acento. Siempre es una por una: así se puede volver al texto original.
func llano(r rune) rune {
	if r >= 0xFF01 && r <= 0xFF5E { // letras de ancho completo
		r -= 0xFEE0
	}
	r = unicode.ToLower(r)
	if b, ok := plano[r]; ok {
		return b
	}
	return r
}

func norm(s string) string {
	s = strings.Map(func(r rune) rune {
		if r == '_' {
			return ' '
		}
		return llano(r)
	}, compacta(s))
	return strings.Join(strings.Fields(s), " ")
}

func corta(s string, n int) string {
	s = strings.Join(strings.Fields(s), " ")
	if r := []rune(s); len(r) > n {
		return string(r[:n]) + "…"
	}
	return s
}

// dicho es una orden con sus dos caras, letra por letra: tal como se escribió, y en llano para entenderla.
type dicho struct{ tal, n []rune }

func nuevoDicho(t string) dicho {
	d := dicho{tal: []rune(compacta(t))}
	d.n = make([]rune, len(d.tal))
	for i, r := range d.tal {
		d.n[i] = llano(r)
	}
	return d
}

func (d dicho) String() string { return string(d.tal) }
func (d dicho) llano() string  { return string(d.n) }
func (d dicho) vacio() bool    { return len(d.n) == 0 }
func (d dicho) de(a, b int) dicho { // a y b son bytes del texto llano
	s := d.llano()
	i := utf8.RuneCountInString(s[:a])
	j := i + utf8.RuneCountInString(s[a:b])
	return dicho{d.tal[i:j], d.n[i:j]}
}

// casa devuelve los grupos de la expresión, o nil si no es una orden de esas.
func (d dicho) casa(re *regexp.Regexp) []dicho {
	s := d.llano()
	x := re.FindStringSubmatchIndex(s)
	if x == nil {
		return nil
	}
	g := make([]dicho, len(x)/2)
	for i := range g {
		if x[2*i] >= 0 {
			g[i] = d.de(x[2*i], x[2*i+1])
		}
	}
	return g
}

var (
	reLimpia = regexp.MustCompile(`^(?:[¿¡,.:; ]+|((oye|hey|ok|hola|por favor|porfa),? )?(sky ?cloude?|sky ?claude|sky)[,:.]? +|(oye|por favor|porfa|puedes|quiero que),? +)`)
	reFinal  = regexp.MustCompile(`(?:[,]? *\b(por favor|porfa|gracias))?[.!?¿¡ ]*$`)
)

// limpia quita el saludo, el «por favor» y los signos de los lados.
func (d dicho) limpia() dicho {
	for i := 0; i < 6; i++ {
		x := reLimpia.FindStringIndex(d.llano())
		if x == nil || x[1] == 0 {
			break
		}
		d = d.de(x[1], len(d.llano()))
	}
	if x := reFinal.FindStringIndex(d.llano()); x != nil {
		d = d.de(0, x[0])
	}
	return d
}
