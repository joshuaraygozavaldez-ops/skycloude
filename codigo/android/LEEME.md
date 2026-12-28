# Android

Skycloude 3.4 parte de Vuelo 3.0, también de JOSHUARAY432. Aquí está todo lo que cambió:

- `interfaz/`: la app que ves (HTML, CSS y JavaScript). Va dentro del APK, en `assets/ui`. Falta `stockfish.js`, que se baja de https://github.com/niklasf/stockfish.js
- `Motor.java`: la conexión con OpenAI y Gemini, los diez colores y la personalidad.
- `Estela.java`: el arcoíris, el fuego, la galaxia y las demás estelas de la flecha que flota sobre el teléfono.
- `Tunel.java`: la conexión con Claude. Guarda la dirección para usarla otra vez y la levanta si se cae.
- `Servidor.java`: el contador de personas, los adelantos, las cosas secretas y el panel de admin.
- `Fotos.java`: elegir una foto para un adelanto.
- `Idioma.java` e `Ingles.java`: la app en inglés y las órdenes en inglés.
- `parche.py`: los puntos exactos del código de Vuelo 3.0 donde se conecta todo lo anterior, y el cambio de nombre.
