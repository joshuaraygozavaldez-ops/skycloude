package mx.vuelo.tres;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Ordenes en ingles, al instante y gratis, igual que las de espanol. Si no entiende algo contesta null y sigue el camino de siempre. */
final class Ingles {
    private static final String SI = "(youtube|you tube|google maps|google images|google play|google|spotify|maps|tik ?tok|netflix|wikipedia|amazon|mercado ?libre|twitch|reddit|pinterest|(?:the )?play store|chrome|twitter|images)";
    private static final String NUM = "(\\d{1,3}|one|two|three|four|five|six|seven|eight|nine|ten|eleven|twelve|fifteen|twenty|thirty|forty|forty[ -]five|fifty|sixty|seventy|eighty|ninety|a hundred|one hundred)";
    private static final String HORA = NUM + "(?:(?::| )(\\d{2}|fifteen|thirty|forty[ -]five))?(?: o'?clock)?(?: ?(a\\.? ?m\\.?|p\\.? ?m\\.?|in the morning|in the afternoon|in the evening|at night|tonight))?";
    private static final String DURA = "(?:" + NUM + "|(an?)|(half an))[ -](sec|second|min|minute|hr|hour)s?";
    private static final String VERBO = "open|launch|start|search|look|find|google|play|put on|listen|watch|pause|stop|resume|skip|turn|switch|raise|increase|lower|decrease|mute|set|create|wake|take|grab|lock|scroll|go|show|tap|click|press|touch|hit|select|choose|type|write|send|call|dial|navigate|close";
    private static final int CI = Pattern.CASE_INSENSITIVE;
    private static final Pattern PRE = Pattern.compile("^(?:(?:hey|ok|okay|hi|hello|yo)[, ]+)?(?:(?:sky ?cloude?|sky ?claude|vuelo)[,:. ]+)?(?:(?:please|can you|could you|would you|will you|i want you to|i need you to|i want to|i'd like to|i would like to|let's|just|go ahead and)[, ]+)*", CI);
    private static final Pattern POST = Pattern.compile("(?:[, ]+(?:please|thanks|thank you|for me|right now))?[.!?, ]*$", CI);
    private static final Pattern CORTE = Pattern.compile("(?:,? (?:and then|then|and),?|,) (?=(?:" + VERBO + ")\\b)", CI);
    /** En espanol: abre Spotify y pon algo busca en Spotify, no en YouTube. */
    private static final Pattern ABRE_PON = Pattern.compile("^(?:abre|abreme|entra a|ve a) (?:el |la )?(spotify|youtube|netflix|tiktok) y (?:pon|ponme|reproduce)(?: la cancion(?: de)?| musica de| un video de| a)? (.+)$");
    private static final Map<String, Pattern> CACHE = new HashMap<String, Pattern>();
    private static final Map<String, Integer> N = new HashMap<String, Integer>();
    private static final Map<String, String> APP = new HashMap<String, String>();

    static {
        String[] n = "one,two,three,four,five,six,seven,eight,nine,ten,eleven,twelve,fifteen,twenty,thirty,forty,forty five,fifty,sixty,seventy,eighty,ninety,a hundred,one hundred".split(",");
        int[] v = {1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 15, 20, 30, 40, 45, 50, 60, 70, 80, 90, 100, 100};
        for (int i = 0; i < n.length; i++) N.put(n[i], v[i]);
        // si el telefono esta en espanol, sus apps tienen nombre en espanol
        String[] a = {"settings", "ajustes", "clock", "reloj", "calculator", "calculadora", "calendar", "calendario", "contacts", "contactos", "messages", "mensajes", "photos", "fotos", "gallery", "galeria", "phone", "telefono", "files", "archivos", "weather", "clima", "notes", "notas", "recorder", "grabadora", "send", "enviar"};
        for (int i = 0; i < a.length; i += 2) APP.put(a[i], a[i + 1]);
    }

    private Ingles() {}

    private static Matcher es(String re, String s) {
        Pattern p;
        synchronized (CACHE) {
            p = CACHE.get(re);
            if (p == null) CACHE.put(re, p = Pattern.compile(re, CI));
        }
        Matcher m = p.matcher(s);
        return m.matches() ? m : null;
    }

    private static boolean si(String re, String s) { return es(re, s) != null; }

    private static int num(String s) {
        if (s == null) return -1;
        s = s.toLowerCase(Locale.ROOT).replace('-', ' ');
        if (s.matches("\\d+")) return Integer.parseInt(s);
        Integer i = N.get(s);
        return i == null ? -1 : i;
    }

    private static String local(String s) {
        String e = Locale.getDefault().getLanguage().equals("es") ? APP.get(s.toLowerCase(Locale.ROOT)) : null;
        return e == null ? s : e;
    }

    private static String sitio(String s, String base) {
        if (s == null) return base;
        s = s.toLowerCase(Locale.ROOT).replaceFirst("^the ", "");
        if (s.equals("images") || s.equals("google images")) return "imagenes";
        String r = Ordenes.sitio(s);
        return r == null ? base : r;
    }

    private static Ordenes.Orden paso(String a, String b) { return new Ordenes.Orden("paso", a, b); }

    static List<Ordenes.Orden> leer(String s) {
        if (s == null) return null;
        List<Ordenes.Orden> r = new ArrayList<Ordenes.Orden>();
        Ordenes.Orden z = Nuevo.una(s); // lo nuevo se entiende igual en los dos idiomas
        if (z != null) { r.add(z); return r; }
        String t = s.trim().replace('\u2019', '\'');
        Matcher ap = ABRE_PON.matcher(Reglas.norm(t).replaceAll("[.!? ]+$", ""));
        if (ap.matches() && !ap.group(2).matches("(?:el |un |una |otro )?(?:volumen|temporizador|timer|alarma|recordatorio)\\b.*") && !Ordenes.MAS.matcher(ap.group(2) + " ").find() && !Ordenes.YVERBO.matcher(ap.group(2) + " ").find()) {
            String q = Reglas.norm(t).length() == t.length() ? t.substring(ap.start(2), ap.end(2)) : ap.group(2);
            r.add(new Ordenes.Orden("busca", q.trim(), ap.group(1)));
            return r;
        }
        t = PRE.matcher(t).replaceFirst("");
        t = POST.matcher(t).replaceFirst("").trim();
        if (t.isEmpty()) return null;
        List<Boolean> suelto = new ArrayList<Boolean>();
        Matcher c = CORTE.matcher(t);
        int i = 0;
        List<String> partes = new ArrayList<String>();
        while (c.find()) { partes.add(t.substring(i, c.start())); i = c.end(); }
        partes.add(t.substring(i));
        for (String q : partes) {
            q = q.trim();
            Ordenes.Orden o = q.isEmpty() ? null : (z = Nuevo.una(q)) != null ? z : una(q);
            if (o == null) return null;
            r.add(o);
            suelto.add(o.k.equals("busca") && !si(".* (?:on|in|from) " + SI, q) && !si("search " + SI + " for .+", q));
        }
        // abrir YouTube y buscar gatos es una sola cosa
        for (i = 0; i + 1 < r.size(); i++) {
            if (!r.get(i).k.equals("abre") || !r.get(i + 1).k.equals("busca") || !suelto.get(i + 1)) continue;
            String x = Ordenes.sitio(r.get(i).a);
            if (x == null || Ordenes.SITIO.get(x)[1].isEmpty()) return null;
            r.set(i, new Ordenes.Orden("busca", r.get(i + 1).a, x));
            r.remove(i + 1);
            suelto.remove(i + 1);
        }
        return r;
    }

    static Ordenes.Orden una(String q) {
        String poco = "(?: a (?:bit|little)| more| a lot)?", el = "(?: the| my)?";
        if (si("(?:(?:hi|hello|hey|yo|sup|good (?:morning|afternoon|evening|night)|what'?s up)(?:,? (?:sky ?cloude?|sky ?claude))?|sky ?cloude?|sky ?claude)", q)) return new Ordenes.Orden("hola");
        if (si("(?:(?:turn|crank) (?:it|the volume|the sound|the music|volume|sound) up|(?:turn|crank) up" + el + " (?:volume|sound|music)|(?:raise|increase)" + el + " (?:volume|sound)|volume up|louder|make it louder)" + poco, q)) return paso("volume", "sube");
        if (si("(?:turn (?:it|the volume|the sound|the music|volume|sound) down|turn down" + el + " (?:volume|sound|music)|(?:lower|decrease|reduce)" + el + " (?:volume|sound)|volume down|quieter|make it quieter)" + poco, q)) return paso("volume", "baja");
        Matcher m = es("(?:(?:set|turn|put|bring)" + el + " volume(?: up| down)? (?:to|at)|volume(?: to| at)?) " + NUM + "(?: ?%| percent)?", q);
        if (m != null) return paso("volume", String.valueOf(Math.min(100, num(m.group(1)))));
        if (si("mute(?: (?:the |my )?(?:phone|sound|volume|music|video|it|everything))?|silence(?: (?:the |my )?(?:phone|sound))?|turn (?:the )?sound off|turn off (?:the )?sound", q)) return paso("volume", "0");
        m = es("(?:turn|switch) (on|off)" + el + " (?:flashlight|torch|light)|(?:turn|switch)" + el + " (?:flashlight|torch|light) (on|off)|(?:flashlight|torch)(?: (on|off))?", q);
        if (m != null) { String v = m.group(1) != null ? m.group(1) : m.group(2) != null ? m.group(2) : m.group(3); return new Ordenes.Orden("linterna").n("off".equalsIgnoreCase(v) ? 0 : 1, 0); }
        if (si("(?:play |skip to )?(?:the )?next(?: song| track| video| one)?|skip(?: this| the)?(?: song| track| one)?", q)) return paso("media_next", "");
        if (si("(?:play |go back to )?(?:the )?(?:previous|last) (?:song|track|one)", q)) return paso("media_prev", "");
        if (si("(?:pause|stop|resume|play|continue|unpause)" + el + "(?: music| song| video| movie| it)?", q)) return paso("media_play", "");
        if (si("(?:(?:set|create|make|add|put)(?: me)?(?: an| the| my)? )?alarm (?:for|at|to) (?:noon|midnight)|wake me(?: up)? at (?:noon|midnight)", q)) return new Ordenes.Orden("alarma").n(q.toLowerCase(Locale.ROOT).endsWith("noon") ? 12 : 0, 0);
        m = es("(?:(?:(?:set|create|make|add|put)(?: me)?(?: an| the| my)? )?alarm (?:for|at|to)|wake me(?: up)? at) " + HORA, q);
        if (m == null) m = es("(?:set|create|make|add)(?: an?| the| my)? " + HORA + " alarm", q);
        if (m != null) {
            int h = num(m.group(1)), min = m.group(2) == null ? 0 : num(m.group(2));
            String g = m.group(3) == null ? "" : m.group(3).toLowerCase(Locale.ROOT);
            if (h < 0 || h > 24 || min < 0 || min > 59) return null;
            boolean pm = g.startsWith("p") || g.contains("afternoon") || g.contains("evening") || g.contains("night");
            if (pm && h < 12) h += 12; else if (!pm && !g.isEmpty() && h == 12) h = 0;
            return new Ordenes.Orden("alarma").n(h % 24, min);
        }
        m = es("(?:(?:set|start|create|make|put)(?: me)?(?: a| the| my)? )?(?:timer|countdown) (?:for|of|to) " + DURA, q);
        if (m == null) m = es("(?:(?:set|start|create|make)(?: an?)? )?" + DURA + " (?:timer|countdown)", q);
        if (m != null) {
            String u = m.group(4).toLowerCase(Locale.ROOT);
            int s = u.startsWith("h") ? 3600 : u.startsWith("m") ? 60 : 1, n = m.group(1) != null ? num(m.group(1)) * s : m.group(3) != null ? s / 2 : s;
            return n > 0 ? new Ordenes.Orden("timer").n(n, 0) : null;
        }
        if (si("(?:(?:take|grab|get|capture)(?: a| the)? )?(?:screen ?shot|screen capture)(?: of (?:this|the screen|my screen))?|capture (?:the |my )?screen", q)) return new Ordenes.Orden("captura");
        if (si("(?:take|snap)(?: me)?(?: an?)? (?:photo|picture|pic|selfie)|(?:open|launch|start)" + el + " camera|camera", q)) return new Ordenes.Orden("camara");
        if (si("lock(?: (?:it|(?:the |my )?(?:phone|screen|device)))?", q)) return new Ordenes.Orden("bloquea");
        if (si("(?:scroll|go|move|page) down" + poco + "|scroll", q)) return paso("scroll_down", "");
        if (si("(?:scroll|go|move|page) up" + poco, q)) return paso("scroll_up", "");
        if (si("(?:go )?back|previous screen", q)) return paso("back", "");
        if (si("(?:go )?(?:to )?(?:the )?home(?: screen)?|exit(?: the app)?|close (?:this|the app|it|this app)", q)) return paso("home", "");
        if (si("(?:(?:show|open|see)(?: me)?(?: the| my)? )?(?:recent apps|recents|open apps|running apps)|switch apps?", q)) return paso("recents", "");
        if (si("(?:(?:show|open|see|check|read)(?: me)?(?: the| my)? )?notifications", q)) return paso("notifications", "");
        if (si("(?:(?:show|open)(?: me)?(?: the| my)? )?quick settings", q)) return paso("quick_settings", "");
        m = es("(?:(?:open|show|go to|turn on|turn off|enable|disable)(?: me)?(?: the| my)? )?(wi-?fi|wi fi|bluetooth|mobile data|cellular data|location|gps)(?: settings)?", q);
        if (m != null) { String g = m.group(1).toLowerCase(Locale.ROOT); return new Ordenes.Orden("panel", g.startsWith("wi") ? "wifi" : g.startsWith("b") ? "bluetooth" : g.endsWith("data") ? "datosmoviles" : "ubicacion"); }
        if (si("what(?:'s| is) the time|what time is it|(?:tell me )?the time", q)) return new Ordenes.Orden("hora");
        if (si("(?:how much |what(?:'s| is) (?:the |my )?)?battery(?: (?:level|left|percentage|life))?(?: do i have(?: left)?| is left)?", q)) return new Ordenes.Orden("bateria");
        if (si("send(?: it| this| that| the message)?|(?:hit|press|tap) send", q)) return new Ordenes.Orden("toca", local("send"));
        if (si("(?:press|hit|tap) (?:enter|return)", q)) return new Ordenes.Orden("intro");
        m = es("(?:call|dial)(?: the number)? ([+\\d][\\d ()-]{2,18})", q);
        if (m != null) return new Ordenes.Orden("marca", m.group(1).replaceAll("[^\\d+]", ""));
        m = es("(?:take me|get me|drive me|drive|bring me|guide me|navigate|(?:(?:get|give|show)(?: me)?(?: the)? )?directions|how do i get|show me the way) to (?:the )?(.+)|take me (home)", q);
        if (m != null) return new Ordenes.Orden("ruta", (m.group(1) != null ? m.group(1) : m.group(2)).trim());
        m = es("(?:tap|click|press|touch|hit|select|choose)(?: on)?(?: (?:the|where it says))?(?: (?:button|link|icon|tab)(?: (?:that says|called|named|for))?)? (.+?)(?: (?:button|link|icon|tab))?", q);
        if (m != null) {
            Matcher o = es("(first|second|third|fourth)(?: .*)?", m.group(1));
            if (o == null) return new Ordenes.Orden("toca", m.group(1).trim());
            String g = o.group(1).toLowerCase(Locale.ROOT);
            return new Ordenes.Orden("toca", g.equals("first") ? "primero" : g.equals("second") ? "segundo" : g.equals("third") ? "tercero" : "cuarto");
        }
        // escribir una carta o un correo lo piensa la IA; escribir unas palabras, no
        if (si("write (?:me )?(?:an?|the|my) (?:essay|email|mail|letter|poem|story|message|note|song|paragraph|report|comment|reply|review|caption|post|summary)\\b.*", q)) return null;
        m = es("(?:type|write|enter)(?: in)?(?: the (?:text|words?))? (.+)", q);
        if (m != null) return new Ordenes.Orden("escribe", m.group(1).trim().replaceAll("^[\"“']|[\"”']$", ""));
        m = es("search " + SI + " for (.+)", q);
        if (m != null) return new Ordenes.Orden("busca", m.group(2).trim(), sitio(m.group(1), "google"));
        m = es("(?:search(?: for)?|look up|look for|find(?: me)?|google) (.+?)(?: (?:on|in) " + SI + ")?", q);
        if (m != null && !q.toLowerCase(Locale.ROOT).matches("google (?:maps|play|chrome|images)")) return new Ordenes.Orden("busca", m.group(1).trim(), sitio(m.group(2), "google"));
        m = es("(?:play|put on|listen to|watch)(?: (?:the song|some|music by|songs by|a video of|videos of|the video of))? (.+?)(?: (?:on|in|from) " + SI + ")?", q);
        if (m != null) return new Ordenes.Orden("busca", m.group(1).trim(), sitio(m.group(2), "youtube"));
        m = es("(?:open|launch|start|run|go to|open up|bring up)(?: (?:the|my|a|an))?(?: (?:app|page|game|website|site)(?: (?:called|named))?)? (.+?)(?: (?:app|game|website|site))?", q);
        if (m != null) {
            String g = m.group(1).trim();
            return g.split(" ").length > 4 || g.matches("(?i).* (?:and|to|then) .*") ? null : new Ordenes.Orden("abre", local(g));
        }
        return Ordenes.sitio(q) != null ? new Ordenes.Orden("abre", q) : null;
    }
}
