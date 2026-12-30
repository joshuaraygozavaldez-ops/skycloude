package mx.vuelo.tres;

import java.io.File;
import java.lang.invoke.MethodHandles;
import java.nio.file.Files;
import java.util.Enumeration;
import java.util.List;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;
import org.json.JSONArray;
import org.json.JSONObject;

/** Pruebas sobre el codigo ya armado del APK, en una computadora. Las corre construir.py con --probar. */
public final class Prueba {
    static int mal, bien;
    static void igual(String que, Object a, Object b) { if (String.valueOf(a).equals(String.valueOf(b))) bien++; else { mal++; System.out.println("MAL " + que + "\n  dio    " + a + "\n  quería " + b); } }
    static String o(String s) { List<Ordenes.Orden> l = Ordenes.leer(s); return l == null ? "null" : l.toString(); }
    static Elem e(String tipo, String n) { Elem e = new Elem(); e.tipo = tipo; e.nombre = n; e.toca = true; e.w = 80; e.h = 30; return e; }

    public static void main(String[] a) throws Exception {
        // ---------- cada clase del APK pasa el verificador de Java
        JarFile j = new JarFile(a[0]);
        int clases = 0;
        for (Enumeration<JarEntry> x = j.entries(); x.hasMoreElements(); ) {
            String n = x.nextElement().getName();
            if (!n.endsWith(".class")) continue;
            clases++;
            try {
                Class<?> c = Class.forName(n.substring(0, n.length() - 6).replace('/', '.'), false, Prueba.class.getClassLoader());
                MethodHandles.privateLookupIn(c, MethodHandles.lookup()).ensureInitialized(c);
            } catch (LinkageError q) { if (!(q instanceof ExceptionInInitializerError) && !String.valueOf(q.getMessage()).startsWith("Could not initialize")) { mal++; System.out.println("MAL " + n + ": " + q); } }
            catch (IllegalAccessException q) { }
        }
        System.out.println(clases + " clases revisadas");

        // ---------- cuentas: los mismos casos que en la compu y en el iPhone
        JSONArray c = new JSONArray(new String(Files.readAllBytes(new File(a[1]).toPath()), "UTF-8"));
        for (int i = 0; i < c.length(); i++) { String t = c.getJSONArray(i).getString(0), r = c.getJSONArray(i).getString(1); igual(t, Cuentas.resuelve(Nuevo.llano(t)), r.isEmpty() ? null : "Da " + r + "."); }
        igual("entre cero", Cuentas.resuelve("5 entre 0"), "No se puede dividir entre cero.");
        igual("what's 15% of 340", Cuentas.resuelve(Nuevo.llano("What's 15% of 340?")), "Da 51.");
        igual("25 times 4", o("25 times 4"), "[di:Da 100.]");

        // ---------- por donde va la cancion, y las letras que caben
        igual("va, sonando", Rola.va(10000, 5000, 8000, 1f, 200000, true), 13000L);
        igual("va, en pausa", Rola.va(10000, 5000, 8000, 1f, 200000, false), 10000L);
        igual("va, no pasa del final", Rola.va(199000, 5000, 9000, 1f, 200000, true), 200000L);
        igual("va, al doble y sin duracion", Rola.va(1000, 1000, 3000, 2f, 0, true), 5000L);
        igual("va, no se sabe", Rola.va(-1, 0, 3000, 1f, 0, true), -1L);
        igual("letra que cabe", Letras.cabe("a|b", "hola"), true);
        igual("letra sin nombre", Letras.cabe("", "hola"), false);

        igual("su propia pantalla", Motor.propia("mx.skycloude") && Motor.propia("mx.skycloude.prueba") && !Motor.propia("mx.otra") && !Motor.propia(null), true);

        // ---------- los golpes de una cancion inventada: bombo a 120, bajo sostenido y platillos
        for (int bpm : new int[] {90, 120, 150}) {
            int hz = 44100, largo = hz * 14, cada = hz * 60 / bpm;
            float[] x = new float[largo];
            java.util.Random al = new java.util.Random(7);
            for (int i = 0; i < largo; i++) {
                float t = (i % cada) / (float) hz, m = (i % (cada / 2)) / (float) hz;
                x[i] = (float) (.62 * Math.exp(-t * 14) * Math.sin(2 * Math.PI * (52 * t + 9 * (1 - Math.exp(-t * 30)) / 3)) + .1 * Math.sin(2 * Math.PI * 110 * i / hz) + .12 * Math.sin(2 * Math.PI * 440 * i / hz) + .16 * Math.exp(-m * 60) * (al.nextFloat() - .5));
            }
            Golpe g = new Golpe();
            int golpes = 0, falsos = 0;
            for (int ms = 1000; ms * (long) hz / 1000 + 1024 < largo; ms += 20) {
                int d = (int) (ms * (long) hz / 1000);
                float[] v = new float[1024];
                for (int i = 0; i < 1024; i++) v[i] = Math.round(x[d + i] * 128) / 128f; // Android solo da 8 bits
                if (g.mira(Golpe.graves(v, hz), ms) > 0 && ms > 3000) { golpes++; float f = (ms + 12) * hz / 1000f % cada / hz; if (f > .13f && f < 60f / bpm - .05f) falsos++; }
            }
            int hay = 11 * bpm / 60;
            igual("golpes a " + bpm + " (" + golpes + " de " + hay + ", " + falsos + " falsos)", Math.abs(golpes - hay) <= 2 && falsos <= 1, true);
            igual("bpm " + bpm, Math.abs(g.bpm(13900) - bpm) <= 4, true);
        }
        Golpe callada = new Golpe();
        int de = 0;
        for (int i = 0; i < 400; i++) if (callada.mira(.0015f * (i % 7), 1000 + i * 20) > 0) de++;
        igual("silencio", de, 0);
        for (String q : new String[] {"Letra", "Lyrics", "Ver letra", "Show lyrics"}) igual("letra: " + q, Letras.esLetra(q), true);
        for (String q : new String[] {"Compartir", "Letras de cambio por pagar", "Comprar"}) igual("no es letra: " + q, Letras.esLetra(q), false);

        // ---------- lo de siempre sigue igual
        for (String[] q : new String[][] {
            {"abre YouTube y busca gatos", "[busca:gatos@youtube]"}, {"busca feliz año nuevo", "[busca:feliz año nuevo@google]"}, {"pon Bad Bunny en Spotify", "[busca:Bad Bunny@spotify]"}, {"prende la linterna", "[linterna#1,0]"}, {"pon el volumen al 40", "[paso:volume@40]"},
            {"pon una alarma a las 7 de la mañana", "[alarma#7,0]"}, {"abre la calculadora", "[abre:calculadora]"}, {"sube el volumen", "[paso:volume@sube]"}, {"llévame a la playa", "[ruta:la playa]"}, {"abre Discord, toca Juan y escribe hola", "[abre:Discord, toca:Juan, escribe:hola]"},
            {"open YouTube and search for cats", "[busca:cats@youtube]"}, {"turn on the flashlight", "[linterna#1,0]"}, {"hola", "[hola]"}, {"resume esta página", "null"}, {"manda un mensaje a mamá", "null"}, {"", "null"},
            {"abre YouTube y pon el volumen al 40", "[abre:YouTube, paso:volume@40]"}, {"escribe 2 + 2", "[escribe:2 + 2]"}, {"toca 5", "[toca:5]"}, {"marca 555 123 4567", "[marca:5551234567]"},
            // lo nuevo
            {"¿Cuánto es 15% de 340?", "[di:Da 51.]"}, {"temporizador de 10 minutos", "[timer#600,0]"}, {"Pon un temporizador de una hora y media para la Tarea", "[timer:la Tarea#5400,0]"}, {"recuérdame sacar la Ropa en 20 minutos", "[timer:sacar la Ropa#1200,0]"},
            {"avísame en 5 minutos", "[timer#300,0]"}, {"set a 10 minute timer", "[timer#600,0]"}, {"set a timer for 1 hour 20 minutes", "[timer#4800,0]"}, {"remind me to call grandma in 20 minutes", "[timer:call grandma#1200,0]"},
            {"temporizador de 10 minutos y abre YouTube", "[timer#600,0, abre:YouTube]"}, {"abre YouTube y avísame en 10 minutos", "[abre:YouTube, timer#600,0]"}, {"avísame a las 5 si llueve", "null"},
            {"abre YouTube, pon el volumen al 30 y avísame en 10 minutos", "[abre:YouTube, paso:volume@30, timer#600,0]"}, {"open YouTube, set the volume to 30 and set a 10 minute timer", "[abre:YouTube, paso:volume@30, timer#600,0]"}, {"abre ajustes", "[ajustes]"}, {"Abre la configuración del teléfono", "[ajustes]"}, {"open settings", "[ajustes]"}, {"abre ajustes y sube el volumen", "[ajustes, paso:volume@sube]"}, {"lanza una moneda", "[moneda]"}, {"tira un dado", "[azar#1,6]"}, {"número al azar del 1 al 10", "[azar#1,10]"}, {"qué día es hoy", "[fecha]"}, {"¿Qué canción es?", "[rola]"}, {"Oye Skycloude, qué canción es esta", "[rola]"},
            {"cuéntame la historia de la canción Cielito Lindo", "[rola:Cielito Lindo]"}, {"tell me the story of the song Yesterday", "[rola:Yesterday]"}, {"historia de la revolución mexicana", "null"},
        }) igual(q[0], o(q[0]), q[1]);

        // ---------- botones delicados
        for (Object[] q : new Object[][] {
            {"Button", "Comprar ahora", "dura"}, {"Button", "Com\u200Bprar", "dura"}, {"Button", "Al tocar aquí confirmas la compra de tu carrito por $499.00 MXN", "dura"}, {"MaterialButton", "By tapping here you agree to pay $49.99 every month until you cancel", "dura"}, {"Button", "Place your order", "dura"},
            {"TextView", "Juan Pérez, ayer, te mando el pago de la renta y el recibo de la compra del mes", null}, {"TextView", "Eliminar todos los correos de esta carpeta y de las carpetas que hay adentro", "dura"}, {"Button", "Ver más tarde este video si quieres seguir donde te quedaste ayer", null},
            {"Button", "Enviar", "suave"}, {"Button", "Buscar", null}, {"Button", "", "suave"}, {"ImageButton", "ＣＯＭＰＲＡＲ", "dura"},
        }) igual("riesgo " + q[1], Nuevo.riesgo(e((String) q[0], (String) q[1])), q[2]);

        // ---------- rutinas, cache de la IA y versiones firmadas
        igual("apodo", Rutinas.apodo("activa el modo estudio") + "|" + Rutinas.apodo("study mode") + "|" + Rutinas.apodo("start my study routine") + "|" + Rutinas.apodo("tarea"), "estudio|study|study|tarea");
        JSONObject m = new JSONObject("{\"messages\":[{\"role\":\"user\",\"content\":[{\"type\":\"text\",\"text\":\"a\",\"cache_control\":{\"type\":\"ephemeral\"}}]},{\"role\":\"assistant\",\"content\":[{\"type\":\"text\",\"text\":\"b\"}]},{\"role\":\"user\",\"content\":[{\"type\":\"tool_result\"},{\"type\":\"tool_result\"}]}]}");
        Motor.cache(m); Motor.cache(m);
        String t = m.toString();
        igual("una sola marca", t.split("cache_control", -1).length - 1, 1);
        igual("va al final", m.getJSONArray("messages").getJSONObject(2).getJSONArray("content").getJSONObject(1).has("cache_control"), true);
        igual("traduce", Idioma.a("Temporizador de 10 min: la pizza.") + Idioma.a("Hice 2 de 3 en «X».") + Idioma.a("Da 51."), "Timer set for 10 min: la pizza.Did 2 of 3 in “X”.That's 51.");
        // ---------- la tele: que se entiende, y que no se confunde con el telefono
        String[][] tv = {
            {"pon a karol g en la tele", "video|a karol g"}, {"Pon música para dormir en la tv", "video|musica para dormir"}, {"busca goles de messi en mi tele", "video|goles de messi"}, {"play lofi beats on the tv", "video|lofi beats"},
            {"abre netflix en la tele", "app|netflix"}, {"pon youtube en la television", "app|youtube"}, {"open disney plus on my tv", "app|disney plus"}, {"abre youtube y busca shrek en la tele", "video|shrek"},
            {"pausa la tele", "pausa|"}, {"sigue en la tele", "sigue|"}, {"súbele a la tele", "sube|"}, {"bájale el volumen a la tele", "baja|"}, {"apaga la tele", "apaga|"}, {"prende la tele", "prende|"}, {"turn off the tv", "apaga|"}, {"turn on the tv", "prende|"},
            {"pon el volumen al 30 en la tele", "vol|"}, {"súbele a la tele al 40", "vol|"}, {"adelanta 2 minutos en la tele", "salta|"}, {"silencia la tele", "silencia|"}, {"siguiente video en la tele", "next|"}, {"teléfono virtual en la tele", "movil|"}, {"modo hacker en la tele", "hacker|"}, {"pon karol g en la tele de la sala", "video|karol g"}, {"pon bad bunny en el chromecast", "video|bad bunny"}};
        for (String[] q : tv) { JSONObject x = Casa.lee(Nuevo.llano(q[0])); igual("tele: " + q[0], x == null ? "null" : (x.optString("a").matches("silencia|calla|mute") ? "silencia" : x.optString("a")) + "|" + x.optString("q"), q[1]); }
        igual("cuál tele", Casa.lee(Nuevo.llano("pon karol g en la tele de la sala")).optString("cual"), "sala");
        igual("minutos", Casa.lee(Nuevo.llano("adelanta 2 minutos en la tele")).optInt("n"), 120);
        igual("volumen", Casa.lee(Nuevo.llano("súbele a la tele al 40")).optInt("n"), 40);
        for (String q : new String[] { "pon a karol g", "abre netflix", "busca una tele barata en amazon", "sube el volumen", "apaga la linterna", "escribe hola", "busca cuánto cuesta una tv", "qué hora es" }) igual("no es para la tele: " + q, Casa.lee(Nuevo.llano(q)), null);
        igual("control", o("abre el control de la tele"), "[crea:control]");
        igual("control en inglés", o("open the tv remote"), "[crea:control]");
        igual("hacker", o("activa el modo hacker"), "[crea:hacker]");
        igual("orden para la tele", o("pausa la tele").startsWith("[tele:{"), true);

        // ---------- el lazo entre el telefono y la tele
        java.security.KeyPair tel = Lazo.par(), tele = Lazo.par();
        String pt = Lazo.b64(tel.getPublic().getEncoded()), pv = Lazo.b64(tele.getPublic().getEncoded());
        byte[] ka = Lazo.llave(tel, pv, "482913", pt, pv), kb = Lazo.llave(tele, pt, "482913", pt, pv), kc = Lazo.llave(tele, pt, "482914", pt, pv);
        igual("misma llave", java.util.Arrays.equals(ka, kb), true);
        igual("con otro código, otra llave", java.util.Arrays.equals(ka, kc), false);
        JSONObject sobre = Lazo.cierra(ka, "tele|a", new JSONObject().put("a", "pausa"));
        igual("sobre", Lazo.abre(kb, "tele|a", sobre).optString("a"), "pausa");
        igual("no se lee sin abrir", sobre.toString().contains("pausa"), false);
        for (String malo : new String[] { "telefono|a", "tele|b" }) { String r = "abrió"; try { Lazo.abre(kb, malo, sobre); } catch (Exception q) { r = "no"; } igual("sobre para otro", r, "no"); }

        // ---------- su nombre
        igual("de fábrica", Nombre.deFabrica("Skycloude") && Nombre.deFabrica("oye skycloud") && !Nombre.deFabrica("Jarvis"), true);
        igual("no es de la casa", Dial.casa("8.8.8.8") || Dial.casa("example.com"), false);
        igual("es de la casa", Dial.casa("192.168.1.20") && Dial.casa("10.0.0.3") && Dial.casa("127.0.0.1"), true);
        igual("Netflix en Samsung", Linea.famosa("Netflix")[3].startsWith("3201907018807"), true);
        igual("la que más se parece", Marcas.parecida(java.util.Arrays.asList(new String[] { "YouTube Kids", "1" }, new String[] { "YouTube", "2" }), "youtube")[1], "2");

        System.out.println(bien + " bien, " + mal + " mal");
        System.exit(mal > 0 ? 1 : 0);
    }
}
