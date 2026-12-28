package main

import (
	"bytes"
	"crypto/sha256"
	"encoding/base64"
	"encoding/binary"
	"encoding/hex"
	"errors"
	"image"
	"image/color"
	"image/png"
	"os"
	"path/filepath"
	"strings"
)

// La flecha con la imagen de la persona. El panel la manda ya recortada como PNG; aquí se comprueba, se guarda
// en esta computadora y se convierte en un cursor de Windows (.cur) con la punta en su lugar.

const margenFlecha = .06 // igual que MARGEN en comun.js: la punta está a este tanto de la esquina

func archivoFlecha() string { return filepath.Join(dirDatos(), "flecha.png") }
func archivoCursor() string { return filepath.Join(dirDatos(), "flecha.cur") }

// marcaFlecha cambia cuando cambia la imagen, para que el panel sepa que tiene que volver a pedirla.
func marcaFlecha() string {
	b, err := os.ReadFile(archivoFlecha())
	if err != nil {
		return ""
	}
	h := sha256.Sum256(b)
	return hex.EncodeToString(h[:6])
}

func guardarFlecha(dato string) error {
	mal := errors.New("Esa imagen no la pude leer.")
	s, ok := strings.CutPrefix(dato, "data:image/png;base64,")
	if !ok || len(s) > 700<<10 {
		return mal
	}
	b, err := base64.StdEncoding.DecodeString(s)
	if err != nil {
		return mal
	}
	c, err := png.DecodeConfig(bytes.NewReader(b))
	if err != nil || c.Width != c.Height || c.Width < 32 || c.Width > 512 { // se mira el tamaño antes de abrirla entera
		return mal
	}
	im, err := png.Decode(bytes.NewReader(b))
	if err != nil {
		return mal
	}
	var limpia bytes.Buffer // se guarda de nuevo: así no queda nada más de lo que traía el archivo
	if png.Encode(&limpia, im) != nil {
		return mal
	}
	if escribe(archivoFlecha(), limpia.Bytes()) != nil || escribe(archivoCursor(), cursorDe(im, 32, 48, 64, 96, 128)) != nil {
		return errors.New("No pude guardar tu flecha en esta computadora.")
	}
	return nil
}

func quitarFlecha() {
	os.Remove(archivoFlecha())
	os.Remove(archivoCursor())
}

// achica promedia los puntos: es más lento que saltarse algunos, pero los bordes quedan suaves.
func achica(im image.Image, n int) *image.NRGBA {
	o, r := image.NewNRGBA(image.Rect(0, 0, n, n)), im.Bounds()
	for y := 0; y < n; y++ {
		y0, y1 := r.Min.Y+y*r.Dy()/n, r.Min.Y+max((y+1)*r.Dy()/n, y*r.Dy()/n+1)
		for x := 0; x < n; x++ {
			x0, x1 := r.Min.X+x*r.Dx()/n, r.Min.X+max((x+1)*r.Dx()/n, x*r.Dx()/n+1)
			var sr, sg, sb, sa, k uint64
			for j := y0; j < y1; j++ {
				for i := x0; i < x1; i++ {
					cr, cg, cb, ca := im.At(i, j).RGBA() // ya viene multiplicado por la transparencia
					sr, sg, sb, sa, k = sr+uint64(cr), sg+uint64(cg), sb+uint64(cb), sa+uint64(ca), k+1
				}
			}
			if sa > 0 {
				o.SetNRGBA(x, y, color.NRGBA{uint8(min(255, sr*255/sa)), uint8(min(255, sg*255/sa)), uint8(min(255, sb*255/sa)), uint8(sa / k >> 8)})
			}
		}
	}
	return o
}

// cursorDe arma un archivo .cur con varios tamaños de 32 bits.
func cursorDe(im image.Image, tams ...int) []byte {
	var cab, cuerpo bytes.Buffer
	le := binary.LittleEndian
	w := func(b *bytes.Buffer, v ...any) {
		for _, x := range v {
			binary.Write(b, le, x)
		}
	}
	w(&cab, uint16(0), uint16(2), uint16(len(tams)))
	for _, n := range tams {
		q := achica(im, n)
		masc := (n + 31) / 32 * 4 // cada renglón de la máscara va en múltiplos de 32 bits
		punta := uint16(float64(n)*margenFlecha + .5)
		w(&cab, uint8(n), uint8(n), uint16(0), punta, punta, uint32(40+n*n*4+masc*n), uint32(6+16*len(tams)+cuerpo.Len()))
		w(&cuerpo, uint32(40), int32(n), int32(2*n), uint16(1), uint16(32), uint32(0), uint32(n*n*4+masc*n), int32(0), int32(0), uint32(0), uint32(0))
		for y := n - 1; y >= 0; y-- {
			for x := 0; x < n; x++ {
				c := q.NRGBAAt(x, y)
				cuerpo.Write([]byte{c.B, c.G, c.R, c.A})
			}
		}
		for y := n - 1; y >= 0; y-- {
			f := make([]byte, masc)
			for x := 0; x < n; x++ {
				if q.NRGBAAt(x, y).A == 0 {
					f[x/8] |= 0x80 >> (x % 8)
				}
			}
			cuerpo.Write(f)
		}
	}
	return append(cab.Bytes(), cuerpo.Bytes()...)
}
