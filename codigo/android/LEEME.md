# Android

Skycloude 3.4 parte de Vuelo 3.0, también de JOSHUARAY432. Aquí está todo lo que cambió:

- `interfaz/`: la app que ves (HTML, CSS y JavaScript). Va dentro del APK, en `assets/ui`. Falta `stockfish.js`, que se toma del APK 3.4 (viene de https://github.com/niklasf/stockfish.js)
- `Motor.java`: la conexión con OpenAI y Gemini, los diez colores y la personalidad.
- `Estela.java`: el arcoíris, el fuego, la galaxia y las demás estelas de la flecha que flota sobre el teléfono.
- `Tunel.java`: la conexión con Claude. Guarda la dirección para usarla otra vez y la levanta si se cae.
- `Servidor.java`: el contador de personas, los adelantos, las cosas secretas y el panel de admin.
- `Fotos.java`: elegir una foto para un adelanto.
- `Idioma.java` e `Ingles.java`: la app en inglés y las órdenes en inglés.
- `parche.py` (de la 3.4): los puntos exactos del código de Vuelo 3.0 donde se conecta todo lo anterior, y el cambio de nombre.

## Lo nuevo de la 3.5

- `construir.py`: arma la 3.5 a partir de `descargas/Skycloude-3.4-Android.apk`. Cada parche revisa que el código sea exactamente el que espera; si algo no cuadra, se detiene.
- `Nuevo.java`: las órdenes nuevas, la regla de los botones delicados y lo que pide la pantalla.
- `Rutinas.java`, `Tiempo.java` y `Cuentas.java`: rutinas, temporizadores y cuentas.
- `Rola.java` y `Oreja.java`: qué canción suena, su portada, por dónde va y sus botones. Usan el permiso de notificaciones de Android, que es el que el sistema pide para ver la música. `Oreja` está vacía: Skycloude no lee ni guarda notificaciones.
- `Letras.java`: las letras que pega la persona. Se quedan en el teléfono.
- `Tuya.java`: la flecha con la imagen de la persona.
- `Taller.java` (3.6.20.1): hace el video de un edit dentro del teléfono, con los cuadros que calcula `interfaz/edits.js`. `interfaz/oido.js` encuentra los golpes de la canción y cómo está hecho otro edit.
- `Director.java` (3.6.20.1): la herramienta `editar_video`, para que la IA vea los clips y arme el edit, y con qué IA se hacen las cosas.
- `Logro.java` (3.6.20.1): el diamante que sale al terminar un video, y sus notificaciones.
- `Traje.java` y `BotonView.java` (3.6.20.1): el botón que flota, con su color, su imagen y cómo gira.
- `Voces.java` (3.6.20.1): las voces de los personajes, hechas con el lector de voz del teléfono, y lo que contesta la IA en un live, sin herramientas.
- `EnVivo.java` (3.6.20.1): mientras el escenario está abierto lee los comentarios que TikTok enseña en la pantalla, y nada más.
- `Viaje.java` (3.6.20.1): abre Orbot o Proton VPN, dice si hay una VPN puesta y desde qué país se sale. No pasa internet por ningún lado.
- `Director.java` también tiene `hacer_animacion`, para que la IA escriba historias y conduzca el live. `Taller.java` guarda las historias cuadro por cuadro.
- `interfaz/avion.js`: el avión de papel en WebGL2: la hoja que se dobla, la mesa, las nubes y lo que pasa en el viaje. Si el teléfono no puede, queda el dibujo de siempre.
- `interfaz/munecos.js`, `voces.js`, `cuentos.js`, `directo.js` y `viaje.js`: los personajes, el sonido, las historias, el live y la VPN.
- `pruebas/`: `Prueba.java` revisa todas las clases y las órdenes en la compu; `emulador.py` usa la app en un teléfono Android virtual, con una app de música de mentira (`sonadora/`). GitHub las corre en cada cambio.

```
sudo apt install apktool apksigner zipalign smali dalvik-exchange libandroid-23-java libandroid-json-org-java default-jdk-headless
DEX2JAR=/ruta/a/dex-tools-v2.4 python3 construir.py Skycloude-3.5-Android.apk --probar
apksigner sign --ks TU_LLAVE.keystore Skycloude-3.5-Android.apk
```

Tiene que firmarse con la misma llave que la 3.4. Con otra, Android no la deja instalar encima.

Con `--prueba` también deja otra copia, «Skycloude 3.5 prueba», que se instala junto a la de siempre sin tocarla. Sirve para probar; no se publica.
