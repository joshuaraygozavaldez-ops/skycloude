package mx.vuelo.tres;

import android.content.Context;
import android.speech.tts.TextToSpeech;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Todo lo que Skycloude le dice a la persona, en el idioma que eligio al abrir la app.
 *  Los mensajes nacen en espanol y se traducen justo antes de mostrarse. Lo que va para la IA no pasa por aqui. */
final class Idioma {
    private static volatile boolean ingles;
    private static final Map<String, String> T = new HashMap<String, String>();
    private static final Object[][] P;

    private Idioma() {}

    /** Mientras nadie elija, se usa el idioma del telefono. */
    static boolean en(Context c) {
        String v = c == null ? "" : Cfg.de(c).getString("idioma", "");
        Tuya.mira(c); // por aqui pasan todas las ventanas de la app antes de dibujar
        ingles = v.isEmpty() ? Locale.getDefault().getLanguage().equals("en") : v.equals("en");
        return ingles;
    }

    static String t(Context c, String s) { return en(c) ? a(s) : s; }

    /** Igual que t, para donde no hay contexto a la mano. */
    static String v(String s) { return ingles ? a(s) : s; }

    /** Idioma del microfono. */
    static String oido(Context c) { return en(c) ? "en-US" : "es-MX"; }

    /** Idioma con el que contesta en voz alta. */
    static void tono(TextToSpeech t, Context c) {
        try {
            if (en(c)) { if (t.setLanguage(Locale.US) < 0) t.setLanguage(Locale.ENGLISH); }
            else if (t.setLanguage(new Locale("es", "MX")) < 0) t.setLanguage(new Locale("es"));
        } catch (RuntimeException e) { }
    }

    /** En ingles, Wikipedia y Amazon se abren en su version en ingles. */
    static String url(Context c, String u) {
        if (u == null || !en(c)) return u;
        if (u.startsWith("https://es.wikipedia.org/w/index.php?search=") || u.equals("https://es.wikipedia.org/")) return u.replace("//es.", "//en.");
        if (u.startsWith("https://www.amazon.com.mx/s?k=") || u.equals("https://www.amazon.com.mx/")) return u.replace(".com.mx/", ".com/");
        return u;
    }

    static String a(String s) {
        if (s == null || s.isEmpty()) return s;
        String r = T.get(s);
        if (r != null) return r;
        char c = s.charAt(0);
        if (Character.isUpperCase(c)) {
            r = T.get(Character.toLowerCase(c) + s.substring(1));
            if (r != null) return Character.toUpperCase(r.charAt(0)) + r.substring(1);
        }
        for (Object[] p : P) {
            Matcher m = ((Pattern) p[0]).matcher(s);
            if (m.matches()) return arma((String) p[1], m);
        }
        return s;
    }

    /** $1 copia el pedazo tal cual y @1 lo traduce. */
    private static String arma(String f, Matcher m) {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < f.length(); i++) {
            char c = f.charAt(i);
            if ((c == '$' || c == '@') && i + 1 < f.length() && Character.isDigit(f.charAt(i + 1))) {
                String g = m.group(f.charAt(++i) - '0');
                if (g != null) b.append(c == '@' ? a(g) : g);
            } else b.append(c);
        }
        return b.toString();
    }

    private static Object[] p(String re, String f) { return new Object[] {Pattern.compile(re, Pattern.DOTALL), f}; }

    static {
        String[] x = {
            "Claude dejó de mandar pasos. Si se te acabaron los mensajes, sigue conmigo: mantén presionado el avión y dime qué toco.", "Claude stopped sending steps. If you ran out of messages, keep going with me: press and hold the plane and tell me what to tap.",
            "Claude se quedó callado. Yo sigo aquí", "Claude went quiet. I'm still here",
            "Despegamos. Claude puede usar este teléfono.", "We're flying. Claude can use this phone.",
            "En tierra. Nadie toca nada.", "Landed. Nothing gets touched.",
            "En tierra", "Landed", "¡Despegamos!", "Takeoff!", "Frenaste.", "You stopped me.", "Ya paré", "Stopped", "Frené.", "Stopped.",
            "¡Mira cómo vuelo!", "Watch me fly!", "Algo falló.", "Something went wrong.",
            "Tu dirección cambió: cópiala otra vez en Claude.", "Your address changed: copy it into Claude again.",
            "Se la pasé a Claude: toca enviar.", "I handed it to Claude: tap send.", "Toca enviar y yo hago el resto", "Tap send and I'll do the rest",
            "Copiada: pégala en Claude", "Copied: paste it in Claude", "La copié: pégala en Claude.", "I copied it: paste it in Claude.",
            "\n\n(Hazlo en mi teléfono con Skycloude.)", "\n\n(Do it on my phone with Skycloude.)",
            "Todavía estoy con lo anterior", "Still busy with the last one",
            "Sin tokens: sigo planeando", "Out of tokens: still gliding", "Se acabó el tanque de tokens de hoy.", "Today's token tank is empty.",
            "Se acabaron tus tokens de la API.", "You're out of API tokens.", "Llegaste al límite de tokens por ahora.", "You hit the token limit for now.",
            "Sin tokens no puedo pensar eso. Sí puedo abrir, buscar, tocar por nombre y escribir. Prueba: «abre Discord, toca Juan y escribe hola».", "I can't think that through without tokens. I can still open, search, tap by name and type. Try: “open Discord, tap John and type hello”.",
            "Eso lo piensa Claude. Instala su app, o guarda una clave de API en Ajustes.", "That one needs Claude. Install its app, or save an API key in Settings.",
            "Paré tras 45 pasos sin terminar.", "I stopped after 45 steps without finishing.",
            "¡Luz!", "Let there be light!", "Linterna apagada.", "Flashlight off.", "Este teléfono no tiene linterna.", "This phone has no flashlight.",
            "No encontré una app de reloj.", "I couldn't find a clock app.", "No encontré la cámara.", "I couldn't find the camera.", "Cámara lista. Tú disparas.", "Camera's ready. You take the shot.",
            "Eso necesita Android 9 o posterior.", "That needs Android 9 or later.", "El teléfono no la permitió.", "The phone didn't allow it.", "Captura guardada.", "Screenshot saved.",
            "Ahí está. El cambio lo haces tú.", "There it is. You make the change.", "No pude abrir esos ajustes.", "I couldn't open those settings.",
            "Marcado. Tú tocas llamar.", "Dialed. You tap call.", "No encontré el teléfono.", "I couldn't find the phone app.", "No pude abrir Maps.", "I couldn't open Maps.",
            "¿A dónde volamos?", "Where are we flying?", "Motores listos. Tú dime.", "Engines ready. Just say it.", "Aquí tu piloto.", "Your pilot speaking.",
            "Pregúntale a Skycloude", "Ask Skycloude", "Pon una canción y aquí la sigo.", "Play a song and I'll follow it here.", "Toca para darme permiso de ver la música.", "Tap to let me see the music.", "Primero pon una canción en Spotify.", "Play a song on Spotify first.", "Para abrir la letra necesito saber qué suena. Dame permiso aquí, en Música.", "To open the lyrics I need to know what's playing. Give me permission here, in Music.", "No pude abrir la app de música.", "I couldn't open the music app.", "No encontré la letra de esta canción. Búscala más abajo en la pantalla.", "I couldn't find this song's lyrics. Look further down the screen.",
            "Volumen listo.", "Volume set.", "Listo.", "Done.", "Hecho.", "Done.", "¡Listo!", "Done!", "Enviado.", "Sent.", "Escrito.", "Typed.",
            "Esa app la abres tú: es reservada.", "You open that app yourself: it's off-limits for me.", "Está bien, no lo toco.", "Okay, I won't tap it.", "Está bien, no lo mando.", "Okay, I won't send it.",
            "No veo dónde escribir. Dime qué campo toco primero.", "I don't see where to type. Tell me which field to tap first.",
            // preguntas y bitacora
            "Dijiste que sí.", "You said yes.", "Dijiste que no.", "You said no.", "Sí, dale", "Yes, go", "Miró la pantalla.", "Looked at the screen.", "Tomó una captura.", "Took a screenshot.",
            "Sirve para juegos y mapas. Vale hasta que pongas Skycloude en pausa.", "Useful for games and maps. It lasts until you pause Skycloude.",
            // el logro y sus avisos
            "¡Video terminado!", "Video finished!", "Está en tu galería. Toca para verlo.", "It's in your gallery. Tap to watch it.", "Quedó sin sonido: no pude leer la canción.", "It has no sound: I couldn't read the song.", "Haciendo tu video", "Making your video", "Ya casi termina tu video", "Your video is almost done", "Le falta muy poquito.", "Just a little more.", "No pude hacer tu video", "I couldn't make your video", "Compartir", "Share", "Logros", "Achievements", "Editar video", "Edit video", "No pude hacer el video en este teléfono. Prueba con 720p.", "I couldn't make the video on this phone. Try 720p.", "Al teléfono le faltó memoria. Prueba con 720p y menos clips.", "The phone ran out of memory. Try 720p and fewer clips.", "No hay espacio en el teléfono.", "There's no space left on the phone.",
            // frases de la flecha
            "otra pista", "another runway", "Despegando a", "Taking off to", "Rumbo a", "Heading to", "Volando a", "Flying to",
            "¡Toc!", "Tap!", "Aquí mero", "Right here", "Le pico", "Tapping", "¡Toc, toc!", "Tap, tap!", "Manteniendo", "Holding", "Arrastrando…", "Dragging…", "De aquí para allá", "From here to there",
            "Tecleando…", "Typing…", "Escribiendo…", "Writing…", "¡Intro!", "Enter!", "Bajando…", "Scrolling down…", "A ver qué hay abajo", "Let's see what's below", "Subiendo…", "Scrolling up…", "Deslizando…", "Swiping…",
            "Reversa", "Going back", "De vuelta a casa", "Back home", "Viendo tus apps abiertas", "Looking at your open apps", "Viendo notificaciones", "Checking notifications", "Ajustes rápidos", "Quick settings",
            "Volumen", "Volume", "La que sigue", "Next one", "La anterior", "Previous one", "Digan whisky", "Say cheese", "Tomando foto", "Taking a picture", "Echando un ojo", "Taking a look", "Mirando…", "Looking…",
            "Pensando la jugada…", "Thinking about the move…", "Déjame ver el tablero", "Let me see the board", "Un momento…", "One moment…",
            // voz
            "Te escucho…", "I'm listening…", "Toca arriba para cancelar", "Tap above to cancel", "No te oí", "I didn't hear you", "Toca para intentar otra vez", "Tap to try again",
            "Sin internet para la voz", "No internet for voice", "¡Va!", "On it!", "Aquí no hay voz", "No voice here", "Escribe la orden en Skycloude", "Type your command in Skycloude",
            // boton flotante, mosaico y herramientas
            "Activar Skycloude", "Start Skycloude", "Pausar Skycloude", "Pause Skycloude", "Frenar", "Stop", "Skycloude en el aire", "Skycloude flying",
            "Ver pantalla", "See the screen", "Ver captura", "Take a screenshot", "Navegar", "Navigate", "Tocar", "Tap", "Varios pasos", "Several steps", "Mejor jugada de ajedrez", "Best chess move",
            // rutinas, cuentas, musica y tu flecha
            "Rutina", "Routine", "Rutina guardada.", "Routine saved.", "Rutina borrada.", "Routine deleted.", "Esa rutina ya no está.", "That routine is gone.", "Ponle un nombre a la rutina.", "Give the routine a name.", "Escribe por lo menos una orden.", "Write at least one command.", "Ya tienes una rutina con ese nombre.", "You already have a routine with that name.", "No pude guardar tus rutinas en este teléfono.", "I couldn't save your routines on this phone.",
            "Eso lo tiene que pensar una IA. Guarda tu clave en Ajustes, o pídeselo a Claude.", "That one needs an AI. Save your key in Settings, or ask Claude.", "Cayó cara.", "Heads.", "Cayó cruz.", "Tails.", "No se puede dividir entre cero.", "You can't divide by zero.", "Un número negativo no tiene raíz cuadrada real.", "A negative number has no real square root.", "Ese resultado no lo puedo escribir.", "I can't write that result.",
            "¡Lista! Ya vuela con tu imagen.", "Done! It now flies with your picture.", "Esa imagen no la pude leer.", "I couldn't read that picture.", "Tu flecha volvió a ser la de siempre.", "Your arrow is back to normal.", "Primero activa el permiso, en Volar.", "First turn on the permission, in Fly.",
            // app
            "No pude abrir eso en este teléfono.", "I couldn't open that on this phone.", "No tienes Termux instalado.", "You don't have Termux installed.",
            "Clave borrada.", "Key deleted.", "Eso no parece una clave de API de Claude, OpenAI o Gemini.", "That doesn't look like a Claude, OpenAI or Gemini API key.",
            "Clave guardada y cifrada en este teléfono.", "Key saved and encrypted on this phone.", "Este teléfono no pudo guardarla cifrada.", "This phone couldn't save it encrypted.",
            "Todo listo. Claude ya puede volar.", "All set. Claude is ready to fly.", "La conexión funciona. Falta tocar ¡Despegar!", "The connection works. Now tap Take off!",
            "La llave no coincide. Copia otra vez la dirección.", "The key doesn't match. Copy the address again.", "Cloudflare contesta, pero el túnel todavía no está listo.", "Cloudflare answers, but the tunnel isn't ready yet.",
            "No pude llegar a la dirección desde aquí. Revisa tu internet.", "I couldn't reach the address from here. Check your internet.",
            "Cloudflare pide esperar un poco.", "Cloudflare asks to wait a bit.", "No llego a Cloudflare. Revisa tu internet.", "I can't reach Cloudflare. Check your internet.", "La conexión se cayó.", "The connection dropped.", "El túnel se cerró solo.", "The tunnel closed by itself.",
            "poner el botón", "button", "dibujar el cursor", "cursor",
            // lo que el telefono contesta cuando algo no se puede
            "Aquí no puedo tocar.", "I can't tap here.", "aquí no puedo tocar", "I can't tap here", "el teléfono rechazó la acción", "the phone rejected the action",
            "la app cambió antes de tocar; vuelve a mirar", "the app changed before I tapped, so I stopped", "la pantalla cambió antes de tocar; vuelve a mirar", "the screen changed before I tapped, so I stopped", "la pantalla cambió antes de escribir; vuelve a mirar", "the screen changed before I typed, so I stopped",
            "esa app es reservada; la abre el usuario", "you open that app yourself: it's off-limits for me", "Android no me dejó abrirla", "Android didn't let me open it", "el usuario NO lo permitió; no lo intentes por otra vía", "you said no, so I didn't do it",
            "las contraseñas las escribe el usuario", "you type passwords yourself", "las contraseñas y los códigos los escribe el usuario", "you type passwords and codes yourself", "los permisos y las instalaciones los toca el usuario", "you tap permissions and installs yourself",
            "esa dirección no es válida", "that address isn't valid", "no hay con qué abrir esa dirección", "there's nothing to open that address with", "aquí Intro no funciona; usa un botón de la pantalla", "Enter doesn't work here; use a button on the screen",
            "no es un campo editable", "that's not a text field", "ese número no está en pantalla", "that item isn't on the screen", "falta el nombre de la app", "the app name is missing",
            "la captura necesita Android 11 o posterior", "screenshots need Android 11 or later", "la captura no respondió", "the screenshot didn't respond", "esta app no permite capturas", "this app doesn't allow screenshots",
            "hay un campo de contraseña en pantalla; no tomo capturas aquí", "there's a password field on screen, so I don't take screenshots here", "la app cambió mientras tomaba la captura; vuelve a intentarlo", "the app changed while I took the screenshot; try again", "el motor de ajedrez tardó demasiado", "the chess engine took too long",
            // modelos
            "Haiku 5.5: rápido y barato", "Haiku 5.5: fast and cheap", "Sonnet 5.6: equilibrado", "Sonnet 5.6: balanced", "Opus 5.6: más capaz y caro", "Opus 5.6: most capable, costs more",
            "GPT-6 Luna: rápido y barato", "GPT-6 Luna: fast and cheap", "GPT-6.1 Terra: equilibrado", "GPT-6.1 Terra: balanced", "GPT-6.2 Sol: más capaz y caro", "GPT-6.2 Sol: most capable, costs more",
            "Gemini 3.5 Flash-Lite: el más barato", "Gemini 3.5 Flash-Lite: the cheapest", "Gemini 3.8 Flash: más listo", "Gemini 3.8 Flash: smarter", "Imágenes", "Images"};
        for (int i = 0; i < x.length; i += 2) T.put(x[i], x[i + 1]);
        P = new Object[][] {
            p("(.*) Me faltó: (.*)\\. Eso necesita tokens\\.", "@1 I still need to: $2. That takes tokens."), p("(.*) Sigo planeando\\.", "@1 I'll keep gliding."),
            p("Pregunté: (.*)", "I asked: @1"),
            p("¿Toco «(.*?)»\\?(.*)", "Tap “$1”?$2"), p("¿Toco un botón sin nombre\\?(.*)", "Tap a button with no name?$1"),
            p("¿Pulso Intro en ese campo\\?(.*)", "Press Enter in that field?$1"), p("¿Pulso Intro en «?(.*?)»?\\?(.*)", "Press Enter in “$1”?$2"),
            p("¿Dejo que Claude toque libremente dentro de «(.*?)»\\?(\\s*)(.*)", "Let Claude tap freely inside “$1”?$2@3"),
            p("(Despegando a|Rumbo a|Volando a) otra pista", "@1 another runway"), p("(Despegando a|Rumbo a|Volando a) (.+)", "@1 $2"),
            p("Volumen sube", "Volume up"), p("Volumen baja", "Volume down"), p("Volumen (.+)", "Volume $1"),
            p("Abriendo (.+)\\.", "Opening $1."), p("Buscando (.+) en (.+)\\.", "Searching for $1 on @2."), p("Toqué «(.*)»\\.", "Tapped “$1”."),
            p("No pude abrir el puente: (.*)", "I couldn't open the bridge: $1"), p("No pude abrir (.+)\\.", "I couldn't open @1."),
            p("No veo «(.*)» en la pantalla\\.", "I don't see “$1” on the screen."), p("No encontré «(.*)» en tu teléfono\\.", "I couldn't find “$1” on your phone."),
            p("Alarma a las (.+)\\.", "Alarm set for $1."), p("Temporizador de ([^:]+): (.+)\\.", "Timer set for $1: $2."), p("Temporizador de (.+)\\.", "Timer set for $1."), p("Da (.+)\\.", "That's $1."), p("Salió el (\\d+)\\.", "It landed on $1."), p("Rutina «(.+)» lista\\.", "Routine “$1” done."), p("Hice (\\d+) de (\\d+) en «(.+)»\\.", "Did $1 of $2 in “$3”."), p("Rutina (.+)", "Routine $1"),
            p("Un paso puede tener hasta (\\d+) letras\\.", "A command can have up to $1 characters."), p("Una rutina puede tener hasta (\\d+) órdenes\\.", "A routine can have up to $1 commands."), p("Puedes tener hasta (\\d+) rutinas\\.", "You can have up to $1 routines."), p("Son las (.+)\\.", "It's $1."), p("Te queda (.+) % de batería\\.", "You have $1% battery left."),
            p("No pude hablar con (.+)\\. Revisa tu internet\\.", "I couldn't reach $1. Check your internet."), p("La clave de (.+) no es válida\\.", "The $1 key isn't valid."),
            p("Se acabó tu saldo de (.+)\\.", "Your $1 balance ran out."), p("Llegaste al límite de (.+) por ahora\\.", "You hit the $1 limit for now."),
            p("Tu cuenta de (.+) no tiene el modelo (.+)\\. Elige otro en Ajustes\\.", "Your $1 account doesn't have the model $2. Choose another one in Settings."),
            p("Error (\\d+) de la API\\. ?(.*)", "API error $1. $2"), p("Error (\\d+) de (\\w+)\\. ?(.*)", "$2 error $1. $3"),
            p("Me dormí tras (\\d+) minutos sin uso\\.", "I fell asleep after $1 minutes without use."), p("Regreso a (.+)", "Back to $1"),
            p("[Nn]o está instalada\\. Apps: .*", "That app isn't installed."), p("[Ee]scribí el texto, pero Intro no: (.*)", "I typed the text, but Enter didn't work: @1"),
            p("[Ee]l teléfono no permitió la captura \\(código (.+)\\)", "The phone didn't allow the screenshot (code $1)"),
            p("Android no me dejó (poner el botón|dibujar el cursor): (.*)", "Android didn't let me show the @1: $2"), p("No pude encender el túnel: (.*)", "I couldn't start the tunnel: $1"),
            p("Contestó algo raro \\(código (.+?)\\)(.*)", "It answered something odd (code $1)$2"), p("(.*) Reintento en (\\d+) s\\.", "@1 Retrying in $2 s."),
            p("(.{2,24}?) «(.*)»", "@1 “$2”")};
    }
}
