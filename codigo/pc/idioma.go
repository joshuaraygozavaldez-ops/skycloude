package main

import (
	"encoding/json"
	"os"
	"regexp"
	"strings"
)

// Idioma elegido en el panel. El panel se traduce solo, en la página; aquí se traducen las ventanitas
// que pregunta el programa. El proceso que usa Claude lee el mismo archivo de ajustes.

func idiomaElegido() string {
	var a struct {
		Idioma string `json:"idioma"`
	}
	if b, err := os.ReadFile(archivoCfg()); err == nil {
		json.Unmarshal(b, &a)
	}
	return a.Idioma
}

func enIngles() bool { return idiomaElegido() == "en" }

var aIngles = []struct {
	re  *regexp.Regexp
	por string
}{
	{regexp.MustCompile(`¿Dejo que la IA toque la configuración de esta computadora\?`), "Let the AI change this computer's settings?"},
	{regexp.MustCompile(`¿Dejo que la IA haga clic libremente en «(.*?)»\?`), "Let the AI click freely in “$1”?"},
	{regexp.MustCompile(`¿Dejo que la IA arrastre cosas en «(.*?)»\?`), "Let the AI drag things in “$1”?"},
	{regexp.MustCompile(`¿Hago clic en «(.*?)»\?`), "Click “$1”?"},
	{regexp.MustCompile(`¿Hago clic en un (?:elemento|botón) sin nombre\?`), "Click something with no name?"},
	{regexp.MustCompile(`¿Hago clic en (.*?)\?`), "Click $1?"},
	{regexp.MustCompile(`¿Presiono Enter\?`), "Press Enter?"},
	{regexp.MustCompile(`(?s)¿Envío esto\?\n\n«(.*?)»`), "Send this?\n\n“$1”"},
	{regexp.MustCompile(`¿Borro lo que está seleccionado\?`), "Delete what's selected?"},
	{regexp.MustCompile(`Vale solo para esta tarea\.`), "Only for this task."},
	{regexp.MustCompile(`\nVentana: `), "\nWindow: "},
	{regexp.MustCompile(`^No pude abrir el panel: `), "I couldn't open the panel: "},
	{regexp.MustCompile(`^Skycloude pregunta$`), "Skycloude asks"},
	{regexp.MustCompile(`^Ver pantalla$`), "See the screen"}, {regexp.MustCompile(`^Ver captura$`), "Take a screenshot"}, {regexp.MustCompile(`^Navegar$`), "Navigate"}, {regexp.MustCompile(`^Tocar$`), "Click and type"}, {regexp.MustCompile(`^Varios pasos$`), "Several steps"}, {regexp.MustCompile(`^Rutina$`), "Routine"},
}

// tr traduce lo que ve la persona; si eligió español, lo deja igual.
func tr(t string) string {
	if !enIngles() {
		return t
	}
	for _, r := range aIngles {
		t = r.re.ReplaceAllString(t, r.por)
	}
	return t
}

// en inglés, Wikipedia y Amazon se abren en su versión en inglés
func sitioLocal(u string) string {
	if !enIngles() {
		return u
	}
	return strings.NewReplacer("https://es.wikipedia.org/", "https://en.wikipedia.org/", "https://www.amazon.com.mx/", "https://www.amazon.com/").Replace(u)
}

// nombres en inglés de apps que en una computadora en español se llaman distinto
var otroNombre = map[string]string{"calculator": "calculadora", "settings": "configuracion", "notepad": "bloc de notas", "file explorer": "explorador de archivos", "files": "explorador de archivos", "clock": "reloj", "calendar": "calendario", "camera": "camara", "photos": "fotos", "mail": "correo", "weather": "el tiempo", "snipping tool": "recortes", "task manager": "administrador de tareas", "control panel": "panel de control", "voice recorder": "grabadora de voz", "sticky notes": "notas rapidas"}
