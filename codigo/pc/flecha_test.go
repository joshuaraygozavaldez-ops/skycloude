//go:build simula || (!windows && !darwin && !linux)

package main

import (
	"bytes"
	"encoding/base64"
	"encoding/binary"
	"image"
	"image/color"
	"image/png"
	"os"
	"testing"
)

func pngDe(w, h int) string {
	im := image.NewNRGBA(image.Rect(0, 0, w, h))
	for y := 0; y < h; y++ {
		for x := 0; x < w && x <= y; x++ {
			im.SetNRGBA(x, y, color.NRGBA{200, 40, 10, 255})
		}
	}
	var b bytes.Buffer
	png.Encode(&b, im)
	return "data:image/png;base64," + base64.StdEncoding.EncodeToString(b.Bytes())
}

func TestFlecha(t *testing.T) {
	limpiaSim(t)
	for _, x := range []string{"", "hola", "data:image/png;base64,", "data:image/png;base64,AAAA", "data:image/svg+xml;base64,PHN2Zz4=", pngDe(192, 100), pngDe(8, 8), pngDe(600, 600)} {
		if guardarFlecha(x) == nil {
			t.Errorf("no debió aceptar %.40q", x)
		}
	}
	if marcaFlecha() != "" {
		t.Error("todavía no hay")
	}
	if err := guardarFlecha(pngDe(192, 192)); err != nil {
		t.Fatal(err)
	}
	if len(marcaFlecha()) != 12 {
		t.Error(marcaFlecha())
	}
	b, err := os.ReadFile(archivoCursor())
	if err != nil {
		t.Fatal(err)
	}
	le := binary.LittleEndian
	if le.Uint16(b[2:]) != 2 || le.Uint16(b[4:]) != 5 {
		t.Fatalf("% x", b[:6])
	}
	fin := 6 + 16*5
	for i, n := range []int{32, 48, 64, 96, 128} {
		e := b[6+16*i:]
		tam, en := int(le.Uint32(e[8:])), int(le.Uint32(e[12:]))
		if int(e[0]) != n || en != fin || int(le.Uint32(b[en+4:])) != n || int(le.Uint32(b[en+8:])) != 2*n {
			t.Errorf("tamaño %d mal: % x", n, e[:16])
		}
		if p := int(le.Uint16(e[4:])); p < 1 || p > n/10 {
			t.Errorf("la punta quedó en %d de %d", p, n)
		}
		abajo := b[en+40:] // el primer renglón guardado es el de abajo: ahí todo es rojo
		if abajo[0] != 10 || abajo[1] != 40 || abajo[2] != 200 || abajo[3] != 255 {
			t.Errorf("color % x", abajo[:4])
		}
		arriba := b[en+40+n*(n-1)*4+(n-1)*4:] // la esquina de arriba a la derecha es transparente
		if arriba[3] != 0 {
			t.Errorf("transparencia % x", arriba[:4])
		}
		fin = en + tam
	}
	if fin != len(b) {
		t.Errorf("sobran bytes: %d de %d", fin, len(b))
	}
	quitarFlecha()
	if marcaFlecha() != "" {
		t.Error("no se quitó")
	}
}
