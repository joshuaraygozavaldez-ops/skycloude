<p align="center"><img src="web/icono-512.png?2" width="140" alt="Skycloude"></p>
<h1 align="center">Skycloude 3.6.3</h1>
<p align="center">Dile qué hacer. Skycloude lo hace. · Tell it what to do. Skycloude does it.<br><b>Creado por JOSHUARAY432 · <a href="https://www.tiktok.com/@djjshf46">@djjshf46 en TikTok</a></b></p>
<p align="center"><a href="https://joshuaraygozavaldez-ops.github.io/skycloude/"><b>Abrir la página · Open the website</b></a></p>

## Descargas · Downloads

| Aparato · Device | Archivo · File |
|---|---|
| Android 7+ · Google TV | [Skycloude-3.6.3-Android.apk](descargas/Skycloude-3.6.3-Android.apk) |
| Windows 10/11 (64 bits) | [Skycloude-3.6.3-Windows.zip](descargas/Skycloude-3.6.3-Windows.zip) |
| macOS 13+ | [Skycloude-3.6.3-Mac.zip](descargas/Skycloude-3.6.3-Mac.zip) |
| Linux (Ubuntu, Debian, Mint) | [amd64 .deb](descargas/Skycloude-3.6.3-Linux-amd64.deb) · [arm64 .deb](descargas/Skycloude-3.6.3-Linux-arm64.deb) |
| Linux (otros · others) | [amd64 .tar.gz](descargas/Skycloude-3.6.3-Linux-amd64.tar.gz) · [arm64 .tar.gz](descargas/Skycloude-3.6.3-Linux-arm64.tar.gz) |
| iPhone (iOS 16+) | [Ábrela en Safari · Open it in Safari](https://joshuaraygozavaldez-ops.github.io/skycloude/iphone/) |

El tutorial completo, en español y en inglés, está en [la página](https://joshuaraygozavaldez-ops.github.io/skycloude/).
The full tutorial, in Spanish and English, is on [the website](https://joshuaraygozavaldez-ops.github.io/skycloude/).

## Español

Skycloude mueve tu teléfono o tu computadora con la IA que elijas: tu chat de Claude, o tu propia clave de OpenAI, Gemini o Claude. Lo básico («abre YouTube y busca gatos») funciona gratis y sin IA. La app te pregunta si la quieres en español o en inglés, y entiende las órdenes en los dos.

- **Android:** instala el APK, activa el permiso de accesibilidad y conecta tu IA.
- **Windows, Mac y Linux:** abre Skycloude, presiona «Conectar con Claude» y reinicia Claude.
- **Tele:** en la app de Android, ve a Ajustes, «Tu tele». Controla Google TV, Chromecast, Roku, Samsung y LG. En Google TV también se instala.
- **iPhone:** Apple no permite que una app controle a las demás, así que aquí abre la app correcta con tu búsqueda lista.
- **¿Saltó el antivirus?** Puede pasar, porque no tiene una firma pagada y toca la pantalla por ti. Compara el SHA-256 y sigue [estos pasos](https://joshuaraygozavaldez-ops.github.io/skycloude/#antivirus). No apagues tu antivirus.

**Cuidado:** pide permisos fuertes. Mientras trabaja, la IA que elijas recibe el texto y las capturas de tu pantalla. Pregunta antes de tocar botones como comprar, enviar, borrar o instalar, pero no es infalible: míralo mientras trabaja. La dirección de conexión de Android es como la llave de tu teléfono: no la compartas.

## English

Skycloude drives your phone or computer with the AI you choose: your Claude chat, or your own OpenAI, Gemini or Claude API key. The basics (“open YouTube and search for cats”) work for free with no AI. The app asks whether you want it in English or Spanish, and understands orders in both.

- **Android:** install the APK, turn on the accessibility permission and connect your AI.
- **Windows, Mac and Linux:** open Skycloude, press “Connect to Claude” and restart Claude.
- **TV:** in the Android app, go to Settings, “Your TV”. It controls Google TV, Chromecast, Roku, Samsung and LG. It can also be installed on Google TV.
- **iPhone:** Apple doesn't let one app control the others, so here it opens the right app with your search ready.

**Be careful:** it asks for strong permissions. While it works, the AI you choose receives the text and screenshots of your screen. It asks before pressing buttons like buy, send, delete or install, but it isn't perfect, so watch it. The Android connection address is like the key to your phone: never share it.

## En vivo y panel de admin · Live and admin panel

La página y las apps leen un solo archivo público, `servidor/vivo.json`: los adelantos, qué está suelto para todos y cuál es la última versión. Son datos; de ahí nunca se ejecuta nada. Solo lo puede cambiar el dueño, desde el panel de admin (en la app: **En vivo › Soy el admin**; en la web: `admin/`). El panel usa una llave de GitHub del dueño, limitada a este repositorio, y cada versión nueva va firmada: Skycloude no abre ni instala una que no traiga esa firma.

Para saber cuánta gente la usa, cada aparato suma uno a un contador público y gratuito, [Abacus](https://github.com/JasonLovesDoggo/abacus). No manda tu nombre, tu cuenta ni nada de tu pantalla, y se apaga en **En vivo**. El número es aproximado.

Si pides la historia de una canción, el aparato le pregunta a Wikipedia y a MusicBrainz por su nombre y quién la canta, y a Cover Art Archive por la portada, y nada más. Las letras que pegas se quedan en tu aparato. · If you ask for the story of a song, the device asks Wikipedia and MusicBrainz for its name and artist, and Cover Art Archive for its cover, and nothing else. Lyrics you paste stay on your device.

The website and the apps read one public file, `servidor/vivo.json`: sneak peeks, what has been released and the latest version. It's data only; nothing in it is ever executed. Only the owner can change it, from the admin panel, with a GitHub key limited to this repository. Every new version is signed, and Skycloude won't open or install one without that signature. To know how many people use it, each device adds one to a free public counter, Abacus. It doesn't send your name, your account or anything from your screen, and you can turn it off in **Live**. The number is approximate.

## Reseñas y estrellas · Reviews and stars

La página muestra las reseñas reales del repositorio. Cada una es un *issue* cuyo título empieza con estrellas, por ejemplo `★★★★☆ Reseña`. La gente la escribe desde la página, con su cuenta de GitHub. Para quitar una reseña, cierra o borra ese *issue*. Si usas tu propio dominio, escribe tu repositorio en `<meta name="repositorio">`, dentro de `index.html`.

The page shows this repository's real reviews. Each one is an issue whose title starts with stars, like `★★★★☆ Review`. People write it from the page with their GitHub account. To remove one, close or delete that issue.

## Código · Source code

- `codigo/pc`: Windows, macOS y Linux (Go). Se construye con `construir.sh` y se prueba con `go test -tags simula`: `simulador.go` es una computadora de mentira. `recursos/prueba_linux.sh` la prueba en un escritorio de Linux virtual.
- `codigo/pruebas`: pruebas de la app del iPhone, de las órdenes en inglés y de la historia de las canciones. Se corren con `node --test codigo/pruebas/*.test.js`.
- `codigo/android`: la interfaz de la app, lo que cambió desde Vuelo 3 y `construir.py`, que arma la app a partir del APK 3.4. En `pruebas` hay teles de mentira y un teléfono y una tele virtuales.
- `iphone`, `demo`, `web`, `admin`: la página, la app web y el panel de admin.
- `servidor`: lo que leen todos en vivo.

Lo que cambia en cada versión está en [CAMBIOS.md](CAMBIOS.md). · What changes in each version is in [CAMBIOS.md](CAMBIOS.md).

Skycloude se publica bajo la licencia [GPL-3.0](LICENSE). Las piezas de terceros conservan la suya. · Skycloude is released under the [GPL-3.0](LICENSE) license. Third-party parts keep their own.

Las licencias de terceros están en [LICENCIAS.md](LICENCIAS.md). Skycloude no es una app oficial de Anthropic, OpenAI, Google, Apple ni Microsoft.
