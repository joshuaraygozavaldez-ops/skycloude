package mx.vuelo.tres;

import android.content.Context;
import android.content.SharedPreferences;
import android.net.nsd.NsdManager;
import android.net.nsd.NsdServiceInfo;
import android.os.Build;
import java.io.IOException;
import java.net.InetAddress;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** «Pon Karol G en la tele»: entiende las ordenes para la tele y las manda a la que tengas: una con Skycloude, un Chromecast o una smart TV.
 *  Creado por JOSHUARAY432 (@djjshf46) */
final class Casa {
    private static final String TV = "(?:tele|tv|televi(?:sion|sor)|smart ?tv|google ?tv|android ?tv|chrome ?cast|telly|television|big screen|pantalla grande)";
    private static final Pattern FIN = Pattern.compile("^(.*?)[, ]*\\b(?:en|a|de|para|desde|on|to|in|of)(?: (?:la|el|mi|tu|the|my))? " + TV + "(?: (?:de|del|in)(?: (?:la|el|mi|the|my))? (.{2,30}))?$");
    private static final Pattern OBJ = Pattern.compile("^(prende(?:me)?|enciende|apaga(?:me)?|pausa|para|calla|silencia|sube(?:le)?|baja(?:le)?|quita|mute|unmute|pause|turn on|turn off|switch on|switch off|turn up|turn down)(?: (?:el volumen|the volume))?(?: (?:a|de|of|on))?(?: (?:la|el|mi|the|my))? " + TV + "(?: (?:al?|to) (\\d{1,3})(?: ?%| por ciento| percent)?)?$");

    private Casa() {}

    /** Si la orden es para la tele, la entiende; si no, null. n ya viene sin saludo, sin acentos y en minusculas. */
    static JSONObject lee(String n) {
        try {
            Matcher m = OBJ.matcher(n);
            if (m.matches()) {
                String v = m.group(1);
                if (m.group(2) != null && v.matches("sube.*|baja.*|turn (?:up|down)")) return accion("volumen al " + m.group(2));
                return accion(v.matches("prende.*|enciende|turn on|switch on") ? "prende" : v.matches("apaga.*|turn off|switch off") ? "apaga" : v.matches("sube.*|turn up") ? "sube" : v.matches("baja.*|turn down") ? "baja" : v);
            }
            m = FIN.matcher(n);
            if (!m.matches() || m.group(1).trim().isEmpty()) return null;
            JSONObject o = accion(m.group(1).trim());
            return m.group(2) == null ? o : o.put("cual", m.group(2).trim());
        } catch (JSONException e) { return null; }
    }

    private static JSONObject a(String k) throws JSONException { return new JSONObject().put("a", k); }

    private static final Pattern SITIO = Pattern.compile("^(.*?)(?: (?:en|on|from|de) (?:youtube|you tube|yutub))$");

    /** Que hay que hacer, ya sin la parte de «en la tele». */
    static JSONObject accion(String t) throws JSONException {
        t = t.replaceAll("^(?:y|and|que|me) ", "").trim();
        if (t.matches("(?:pon(?:le)? )?(?:pausa|pausala|pausalo|para|parala|deten|detenla|detente|pause|pause it|stop)")) return a("pausa");
        if (t.matches("(?:sigue|siguele|continua|reanuda|resume|play|dale play|pon play|quita(?:le)? (?:la )?pausa|unpause|keep playing)")) return a("sigue");
        if (t.matches("(?:pon |pasa |cambia )?(?:a )?(?:la |el |the )?(?:siguiente|proxim[ao]|next|skip)(?: (?:cancion|video|capitulo|episodio|song|episode))?")) return a("next");
        if (t.matches("(?:pon |regresa |vuelve )?(?:a )?(?:la |el |the )?(?:anterior|previous)(?: (?:cancion|video|capitulo|episodio|song|episode))?")) return a("prev");
        Matcher m = Pattern.compile("(adelanta(?:le)?|avanza|regresa(?:le)?|atrasa|retrocede|forward|skip forward|rewind|go back)(?: (\\d{1,4}|un|one))? ?(segundos?|minutos?|seconds?|minutes?)?").matcher(t);
        if (m.matches() && (m.group(2) != null || t.matches("adelanta(?:le)?|avanza|retrocede|rewind|atrasa"))) {
            int n = m.group(2) == null ? 30 : m.group(2).matches("un|one") ? 1 : Integer.parseInt(m.group(2));
            if (m.group(3) != null && m.group(3).startsWith("min")) n *= 60;
            return a("salta").put("n", m.group(1).matches("adelanta.*|avanza|forward|skip forward") ? n : -n);
        }
        m = Pattern.compile("(?:(?:pon(?:le|me)?|set|deja|sube(?:le)?|baja(?:le)?|turn)(?: (?:el|the|al?))? )?(?:volumen|volume)(?: (?:al?|en|to|at))? (\\d{1,3})(?: ?%| por ciento| percent)?").matcher(t);
        if (m.matches()) return a("vol").put("n", Math.min(100, Integer.parseInt(m.group(1))));
        if (t.matches("(?:sube(?:le)?|mas fuerte|turn (?:it )?up|louder)(?: (?:el|al|the))?(?: (?:volumen|volume))?|turn up the volume|(?:mas|more) volum(?:en|e)")) return a("sube");
        if (t.matches("(?:baja(?:le)?|mas bajito|turn (?:it )?down|quieter)(?: (?:el|al|the))?(?: (?:volumen|volume))?|turn down the volume|(?:menos|less) volum(?:en|e)")) return a("baja");
        if (t.matches("(?:calla(?:la|lo)?|silencia(?:la|lo)?|silencio|mute(?: it)?|quita(?:le)? (?:el )?(?:sonido|volumen)|sin sonido|pon(?:la)? en silencio)")) return a("calla");
        if (t.matches("(?:unmute(?: it)?|quita(?:le)? (?:el )?silencio|con sonido|pon(?:le)? (?:el )?sonido)")) return a("suena");
        if (t.matches("(?:(?:activa|prende|pon|quita|apaga|turn on|turn off)(?: el| the)? )?(?:modo hacker|hacker mode)")) return a("hacker");
        if (t.matches("(?:(?:abre|pon|saca|open|show)(?: me)? )?(?:el |un |the |a )?(?:telefono|celular|movil|phone)(?: virtual)?|(?:open |show )?(?:the |a )?virtual phone|(?:abre |pon )?(?:el )?emulador(?: de telefono)?")) return a("movil");
        if (t.matches("(?:prende(?:la)?|enciende(?:la)?|turn (?:it )?on|switch on)")) return a("prende");
        if (t.matches("(?:apaga(?:la)?|turn (?:it )?off|switch off)")) return a("apaga");
        if (t.matches("(?:quita(?:lo|la)?|quita (?:eso|el video|la cancion|la musica)|cierra(?:lo|la)?(?: (?:eso|todo|youtube|la app))?|sal(?:te)?|close(?: it)?|exit|stop casting)")) return a("quita");
        if (t.matches("(?:ve(?:te)? a(?:l)? |go )?(?:el )?(?:inicio|menu|home)")) return a("inicio");
        if (t.matches("(?:regresa|vuelve|atras|ve(?:te)? (?:para )?atras|back|go back)")) return a("atras");
        if (t.matches("(?:ve(?:te)? (?:a la |para |hacia )?)?(?:arriba|abajo|izquierda|derecha)")) return a(t.replaceAll(".* ", ""));
        if (t.matches("up|down|left|right")) return a(t.equals("up") ? "arriba" : t.equals("down") ? "abajo" : t.equals("left") ? "izquierda" : "derecha");
        if (t.matches("(?:ok|okay|aceptar|acepta|selecciona|elige ese|entra|dale ok|select|enter)")) return a("ok");
        m = Pattern.compile("(?:abre(?:me)?|abrir|lanza|inicia|entra a|open|launch|start)(?: (?:la app de|la app|el|la|the))? (.{2,60})").matcher(t);
        if (m.matches()) {
            String q = m.group(1).replaceAll("^(?:app(?: de)?|aplicacion(?: de)?) ", "").trim();
            Matcher y = Pattern.compile("(?:youtube|you tube|yutub) (?:y |and )?(?:busca|pon|search(?: for)?|play) (.+)").matcher(q);
            return y.matches() ? a("video").put("q", y.group(1)) : a("app").put("q", q);
        }
        m = Pattern.compile("(?:pon(?:me|le)?|reproduce|busca(?:me)?|quiero ver|quiero escuchar|quiero oir|ver|toca|play|put on|search(?: for)?|watch|show(?: me)?|i want to watch)(?: (?:un video de|videos de|la cancion|la musica de|musica de|el video de|a video of|videos of|the song|some))? (.{2,120})").matcher(t);
        if (m.matches()) {
            String q = m.group(1).trim();
            Matcher s = SITIO.matcher(q);
            if (s.matches()) q = s.group(1);
            if (q.matches("youtube|you tube|yutub|netflix|spotify|disney(?: plus)?|prime(?: video)?|max|hbo(?: max)?|vix|pluto(?: tv)?|crunchyroll|twitch|plex|tubi")) return a("app").put("q", q);
            return a("video").put("q", q);
        }
        return a("texto").put("q", t);
    }

    // ---------- las teles que ya conoce
    static JSONArray lista(Context c) { try { return new JSONArray(Cfg.de(c).getString("teles", "[]")); } catch (JSONException e) { return new JSONArray(); } }

    private static void guarda(Context c, JSONArray l) { Cfg.de(c).edit().putString("teles", l.toString()).apply(); }

    static void pon(Context c, JSONObject t) throws JSONException {
        JSONArray l = lista(c), n = new JSONArray().put(t); // la ultima que se elige es la de siempre
        for (int i = 0; i < l.length() && n.length() < 8; i++) if (!l.getJSONObject(i).optString("id").equals(t.optString("id"))) n.put(l.get(i));
        guarda(c, n);
    }

    /** Lo que ve la pantalla: sin la llave. */
    static JSONArray limpias(Context c) throws JSONException {
        JSONArray l = lista(c), n = new JSONArray();
        for (int i = 0; i < l.length(); i++) { JSONObject t = l.getJSONObject(i); n.put(new JSONObject().put("id", t.optString("id")).put("n", t.optString("n")).put("t", t.optString("t")).put("son", t.has("son"))); }
        return n;
    }

    // ---------- buscar en la casa
    private static void nsd(final Context c, final String tipo, final int ms, final Map<String, JSONObject> sale) {
        final NsdManager m = (NsdManager) c.getSystemService(Context.NSD_SERVICE);
        final List<NsdServiceInfo> cola = new ArrayList<NsdServiceInfo>();
        final CountDownLatch paro = new CountDownLatch(1);
        NsdManager.DiscoveryListener d = new NsdManager.DiscoveryListener() {
            @Override public void onDiscoveryStarted(String s) { }
            @Override public void onDiscoveryStopped(String s) { }
            @Override public void onStartDiscoveryFailed(String s, int e) { paro.countDown(); }
            @Override public void onStopDiscoveryFailed(String s, int e) { }
            @Override public void onServiceLost(NsdServiceInfo i) { }
            @Override public void onServiceFound(NsdServiceInfo i) { synchronized (cola) { cola.add(i); cola.notifyAll(); } }
        };
        long fin = System.currentTimeMillis() + ms;
        try { m.discoverServices(tipo, NsdManager.PROTOCOL_DNS_SD, d); } catch (RuntimeException e) { return; }
        try {
            while (System.currentTimeMillis() < fin && paro.getCount() > 0) {
                NsdServiceInfo i;
                synchronized (cola) { if (cola.isEmpty()) cola.wait(200); i = cola.isEmpty() ? null : cola.remove(0); }
                if (i == null) continue;
                final CountDownLatch ya = new CountDownLatch(1); // de una en una: Android no resuelve dos a la vez
                m.resolveService(i, new NsdManager.ResolveListener() {
                    @Override public void onResolveFailed(NsdServiceInfo s, int e) { ya.countDown(); }
                    @Override public void onServiceResolved(NsdServiceInfo s) { try { JSONObject o = de(s, tipo); if (o != null) synchronized (sale) { sale.put(o.getString("id"), o); } } catch (JSONException e) { } ya.countDown(); }
                });
                ya.await(2500, TimeUnit.MILLISECONDS);
            }
        } catch (InterruptedException e) { } catch (RuntimeException e) { } finally { try { m.stopServiceDiscovery(d); } catch (RuntimeException e) { } }
    }

    private static JSONObject de(NsdServiceInfo s, String tipo) throws JSONException {
        InetAddress h = s.getHost();
        if (h == null || !Dial.casa(h.getHostAddress())) return null;
        String ip = h.getHostAddress();
        if (tipo.equals(Canal.TIPO)) return new JSONObject().put("t", "sky").put("id", "sky-" + ip).put("h", ip).put("p", s.getPort()).put("n", s.getServiceName().replaceFirst("^Skycloude ", "").replaceFirst(" \\(\\d+\\)$", ""));
        String n = "", id = "", md = "";
        if (Build.VERSION.SDK_INT >= 21) { Map<String, byte[]> a = s.getAttributes(); n = txt(a, "fn"); id = txt(a, "id"); md = txt(a, "md"); }
        if (md.matches("(?i).*(?:group|mini|google home|nest audio|home max).*") && !md.matches("(?i).*(?:hub|display).*")) return null; // una bocina no es una tele
        if (tipo.equals(GTV)) return new JSONObject().put("t", "gtv").put("id", "gtv-" + (txt(a_(s), "bt").isEmpty() ? s.getServiceName() : txt(a_(s), "bt"))).put("h", ip).put("p", s.getPort()).put("n", s.getServiceName().replaceFirst(" \\(\\d+\\)$", ""));
        return new JSONObject().put("t", "cast").put("id", "cast-" + (id.isEmpty() ? ip : id)).put("h", ip).put("p", s.getPort()).put("n", n.isEmpty() ? s.getServiceName().replaceFirst("-[0-9a-f]{32}$", "") : n).put("marca", md);
    }

    static final String GTV = "_androidtvremote2._tcp";

    private static Map<String, byte[]> a_(NsdServiceInfo s) { return Build.VERSION.SDK_INT >= 21 ? s.getAttributes() : new java.util.HashMap<String, byte[]>(); }

    private static String txt(Map<String, byte[]> a, String k) { byte[] b = a.get(k); try { return b == null ? "" : new String(b, "UTF-8"); } catch (IOException e) { return ""; } }

    /** Todas las teles que hay en el wifi. */
    static JSONArray busca(final Context c, final int ms) throws Exception {
        final Map<String, JSONObject> l = new LinkedHashMap<String, JSONObject>();
        android.net.wifi.WifiManager.MulticastLock k = null;
        try { k = ((android.net.wifi.WifiManager) c.getApplicationContext().getSystemService(Context.WIFI_SERVICE)).createMulticastLock("skycloude"); k.acquire(); } catch (RuntimeException e) { k = null; }
        Thread[] h = new Thread[4];
        for (int i = 0; i < 4; i++) { final int n = i; h[i] = new Thread(new Runnable() { @Override public void run() {
            if (n == 0) nsd(c, Canal.TIPO, ms, l); else if (n == 1) nsd(c, "_googlecast._tcp", ms, l); else if (n == 3) nsd(c, GTV, ms, l);
            else try { for (JSONObject o : Dial.busca(ms - 1000)) { Marcas.mira(o); synchronized (l) { l.put("dial-" + o.getString("h"), o.put("id", o.getString("t") + "-" + (o.optString("mac").isEmpty() ? o.getString("h") : o.getString("mac")))); } } } catch (JSONException e) { }
        } }, "teles" + i); h[i].start(); }
        for (Thread t : h) t.join(ms + 6000);
        if (k != null) try { k.release(); } catch (RuntimeException e) { }
        JSONArray r = new JSONArray();
        List<String> ips = new ArrayList<String>();
        synchronized (l) { // un mismo aparato sale una sola vez, por su mejor camino
            for (String t : new String[] { "sky", "gtv", "roku", "samsung", "lg", "cast", "dial" }) for (JSONObject o : l.values()) if (o.optString("t").equals(t) && !ips.contains(o.optString("h"))) { if (!t.equals("sky")) ips.add(o.optString("h")); r.put(o); }
        }
        return r;
    }

    private static JSONArray halladas = new JSONArray();
    private static Gtv.Junta junta;

    /** La credencial de este telefono para el control de Google TV: se hace una sola vez y no sale de aqui. */
    static synchronized JSONObject credencial(Context c) throws Exception {
        String t = Cfg.de(c).getString("tele_c", "");
        if (!t.isEmpty()) return new JSONObject(t);
        JSONObject o = Tls.credencial();
        Cfg.de(c).edit().putString("tele_c", o.toString()).commit();
        return o;
    }

    static synchronized void actualiza(Context c, JSONObject t) throws JSONException { JSONArray q = lista(c); for (int j = 0; j < q.length(); j++) if (q.getJSONObject(j).optString("id").equals(t.optString("id"))) q.put(j, t); guarda(c, q); }

    /** La que se esta usando: la primera de la lista, o la que diga la pantalla. */
    private static JSONObject mia(Context c, String id) throws Exception {
        JSONArray l = lista(c);
        for (int i = 0; i < l.length(); i++) if (id.isEmpty() || l.getJSONObject(i).optString("id").equals(id)) return l.getJSONObject(i);
        throw new Exception("Primero elige tu tele en Ajustes, en «Tu tele».");
    }

    /** La proxima orden de voz va para la tele aunque no lo diga: se hablo desde el control. */
    private static volatile long directo;
    static boolean directo() { return directo > System.currentTimeMillis(); }

    private static JSONObject pinta(JSONObject r) throws JSONException {
        JSONArray l = new JSONArray();
        for (int i = 0; i < halladas.length(); i++) { JSONObject t = halladas.getJSONObject(i); l.put(new JSONObject().put("id", t.optString("id")).put("n", t.optString("n")).put("t", t.optString("t")).put("marca", t.optString("marca"))); }
        return r.put("ok", true).put("l", l);
    }

    private static boolean abierto(String ip, int p) { java.net.Socket s = new java.net.Socket(); try { s.connect(new java.net.InetSocketAddress(ip, p), 2500); return true; } catch (IOException e) { return false; } finally { try { s.close(); } catch (IOException e) { } } }

    /** Cuando el wifi no deja encontrarla sola: con su direccion, que sale en los ajustes de red de la tele, se le pregunta que es. */
    private static JSONArray porIp(String ip) throws Exception {
        if (!ip.matches("\\d{1,3}(?:\\.\\d{1,3}){3}") || !Dial.casa(ip)) throw new Exception("Escribe la dirección de tu tele, como 192.168.1.20. Sale en sus ajustes de red.");
        JSONArray r = new JSONArray();
        if (abierto(ip, Lazo.PUERTO)) try { JSONObject o = Lazo.pide(ip, Lazo.PUERTO, new JSONObject().put("op", "hola"), 4000); if (o.optBoolean("sky")) r.put(new JSONObject().put("t", "sky").put("id", "sky-" + ip).put("n", Reglas.corta(o.optString("n"), 40)).put("h", ip).put("p", Lazo.PUERTO)); } catch (Exception e) { }
        if (abierto(ip, 6466)) r.put(new JSONObject().put("t", "gtv").put("id", "gtv-" + ip).put("n", "Google TV").put("h", ip).put("p", 6466));
        if (abierto(ip, Marcas.ROKU)) { JSONObject t = new JSONObject().put("t", "dial").put("n", "Roku").put("marca", "roku").put("h", ip); Marcas.mira(t); if (t.getString("t").equals("roku")) r.put(t.put("id", "roku-" + ip)); }
        if (abierto(ip, Marcas.S_DATOS)) { JSONObject t = new JSONObject().put("t", "dial").put("n", "Samsung").put("marca", "samsung").put("h", ip); Marcas.mira(t); if (t.getString("t").equals("samsung")) r.put(t.put("id", "samsung-" + ip)); }
        if (abierto(ip, Marcas.LG_LLAVE) || abierto(ip, Marcas.LG)) r.put(new JSONObject().put("t", "lg").put("id", "lg-" + ip).put("n", "LG").put("h", ip));
        if (abierto(ip, 8009)) r.put(new JSONObject().put("t", "cast").put("id", "cast-" + ip).put("n", "Chromecast").put("h", ip).put("p", 8009));
        return r;
    }

    /** Lo que pide la pantalla y tarda. */
    static JSONObject pide(Context c, String k, String v) throws Exception {
        JSONObject r = new JSONObject();
        if (k.equals("busca")) {
            halladas = busca(c, 4500);
            return pinta(r);
        }
        if (k.equals("ip")) { halladas = porIp(v.trim()); return pinta(r); }
        if (k.equals("elige")) {
            JSONObject t = null;
            for (int i = 0; i < halladas.length(); i++) if (halladas.getJSONObject(i).optString("id").equals(v)) t = halladas.getJSONObject(i);
            if (t == null) return r.put("ok", false).put("t", "Esa tele ya no está. Búscala otra vez.");
            if (t.getString("t").equals("sky")) { Lazo.saluda(t.getString("h"), t.getInt("p"), Canal.miId(c)); return r.put("ok", true).put("codigo", true).put("n", t.optString("n")); }
            if (t.getString("t").equals("gtv")) { if (junta != null) junta.cierra(); junta = new Gtv.Junta(t.getString("h"), credencial(c), "Skycloude"); return r.put("ok", true).put("codigo", true).put("letras", true).put("n", t.optString("n")); }
            // Samsung y LG preguntan en la tele si dejan entrar: hay que esperar a que la persona acepte
            if (t.getString("t").equals("samsung")) new Marcas.Samsung(t, 35000).cierra();
            if (t.getString("t").equals("lg")) { Marcas.Lg q = new Marcas.Lg(t, 35000); q.direccion(); q.cierra(); }
            pon(c, t);
            return r.put("ok", true).put("l", limpias(c)).put("t", "Listo. Di: pon música en la tele.");
        }
        if (k.equals("codigo")) {
            JSONObject q = new JSONObject(v), t = null;
            for (int i = 0; i < halladas.length(); i++) if (halladas.getJSONObject(i).optString("id").equals(q.optString("id"))) t = halladas.getJSONObject(i);
            if (t == null) return r.put("ok", false).put("t", "Vuelve a elegir tu tele.");
            if (t.getString("t").equals("gtv")) {
                if (junta == null) return r.put("ok", false).put("t", "Vuelve a elegir tu tele.");
                try { t.put("huella", junta.codigo(q.optString("codigo"))); } catch (IOException e) { junta = null; return r.put("ok", false).put("t", "El código ya venció. Vuelve a elegir tu tele."); }
                junta = null;
                pon(c, t);
                return r.put("ok", true).put("l", limpias(c)).put("t", "¡Juntos! Di: pon música en la tele.");
            }
            JSONObject j = Lazo.junta(t.getString("h"), t.getInt("p"), Canal.miId(c), Build.MODEL, q.optString("codigo"));
            pon(c, new JSONObject().put("t", "sky").put("id", "sky-" + j.getString("id")).put("n", j.optString("n", t.optString("n"))).put("h", t.getString("h")).put("p", t.getInt("p")).put("k", j.getString("k")));
            return r.put("ok", true).put("l", limpias(c)).put("t", "¡Juntos! Di: pon música en la tele.");
        }
        if (k.equals("tecla") || k.equals("escribe") || k.equals("abre") || k.equals("clic")) {
            final JSONObject q = new JSONObject(v), t = mia(c, q.optString("id"));
            final String x = q.optString("v"), que = k;
            if (que.equals("tecla") && x.equals("apaga") && despierta(c, t)) return r.put("ok", true).put("t", "Prendiendo la tele.");
            try {
                String d = Linea.usa(c, t, new Linea.Que<String>() { @Override public String con(Linea l) throws Exception {
                    if (que.equals("tecla")) l.tecla(x); else if (que.equals("escribe")) l.texto(x); else if (que.equals("clic")) l.clic(q.optInt("v", 1)); else return "Abriendo " + l.app(x) + " en «" + Reglas.corta(t.optString("n"), 30) + "».";
                    return "";
                } });
                return d.isEmpty() ? r.put("ok", true) : r.put("ok", true).put("t", d);
            } catch (IOException e) { throw new Exception("«" + t.optString("n") + "» no contesta. Revisa que esté prendida y en el mismo wifi que tu teléfono."); }
        }
        if (k.equals("apps") || k.equals("cara")) { // las de la tele, si tiene Skycloude; con las demas, el icono de tu telefono si la tienes
            JSONObject q = new JSONObject(v), t = mia(c, q.optString("id"));
            if (!t.optString("t").equals("sky")) return k.equals("cara") ? r.put("ok", false) : r.put("ok", true).put("caras", caras(c));
            JSONObject d = Lazo.orden(t, Canal.miId(c), new JSONObject().put("a", k).put("q", q.optString("v")), 9000);
            if (!d.optBoolean("ok")) return r.put("ok", false);
            return k.equals("cara") ? r.put("ok", true).put("dato", d.optString("t")) : r.put("ok", true).put("l", new JSONArray(d.optString("t", "[]")));
        }
        if (k.equals("orden")) { JSONObject o = accion(Nuevo.llano(v)); return r.put("ok", true).put("t", manda(c, o, v)); }
        return r;
    }

    private static final String[][] MIAS = {{"YouTube", "com.google.android.youtube"}, {"Netflix", "com.netflix.mediaclient"}, {"Disney+", "com.disney.disneyplus"}, {"Prime Video", "com.amazon.avod.thirdpartyclient"}, {"Max", "com.wbd.stream"}, {"Spotify", "com.spotify.music"}, {"ViX", "com.univision.prendetv"}, {"Pluto TV", "tv.pluto.android"}};
    private static JSONObject caras;

    /** Los iconos de verdad de las apps que tienes en el telefono. */
    private static synchronized JSONObject caras(Context c) throws JSONException {
        if (caras != null) return caras;
        JSONObject o = new JSONObject();
        for (String[] a : MIAS) try { o.put(a[0], Tele.icono(c.getPackageManager().getApplicationIcon(a[1]), 112, 112)); } catch (android.content.pm.PackageManager.NameNotFoundException e) { }
        return caras = o;
    }

    /** Lo que se contesta al momento. */
    static JSONObject ya(Context c, String k, String v) throws JSONException {
        JSONObject r = new JSONObject();
        if (k.equals("lista")) return r.put("ok", true).put("l", limpias(c));
        if (k.equals("web")) { try { c.startActivity(new android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse("https://joshuaraygozavaldez-ops.github.io/skycloude/#tele")).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)); return r.put("ok", true); } catch (RuntimeException e) { return r.put("ok", false); } }
        if (k.equals("mueve") || k.equals("rueda")) { String[] q = v.split(",", 3); try { int a = Integer.parseInt(q[0]), b = Integer.parseInt(q[1]); Linea.desliza(c, mia(c, q.length > 2 ? q[2] : ""), k.equals("mueve") ? a : 0, k.equals("mueve") ? b : 0, k.equals("rueda") ? b : 0); } catch (Exception e) { } return r.put("ok", true); }
        if (k.equals("mic")) { Servicio s = Servicio.yo; if (s == null) return r.put("ok", false).put("t", "Prende el permiso de accesibilidad para hablarle a la tele desde aquí."); directo = System.currentTimeMillis() + 25000; Llama.ocupa(9000); s.escuchar(); return r.put("ok", true); }
        JSONArray l = lista(c), n = new JSONArray();
        if (k.equals("olvida")) { for (int i = 0; i < l.length(); i++) if (!l.getJSONObject(i).optString("id").equals(v)) n.put(l.get(i)); guarda(c, n); return r.put("ok", true).put("l", limpias(c)); }
        if (k.equals("primera")) { for (int i = 0; i < l.length(); i++) if (l.getJSONObject(i).optString("id").equals(v)) { pon(c, l.getJSONObject(i)); break; } return r.put("ok", true).put("l", limpias(c)); }
        return null;
    }

    // ---------- cumplir
    /** Manda una orden a la tele que toca y devuelve lo que se le dice a la persona. */
    static String manda(Context c, JSONObject o, String completo) throws Exception {
        directo = 0;
        JSONArray l = lista(c);
        JSONObject t = null;
        String cual = o.optString("cual");
        for (int i = 0; i < l.length() && t == null; i++) if (cual.isEmpty() || Reglas.norm(l.getJSONObject(i).optString("n")).contains(cual)) t = l.getJSONObject(i);
        if (t == null && l.length() > 0) throw new Exception("No conozco una tele que se llame «" + cual + "». Búscala en Ajustes, en «Tu tele».");
        if (t == null) { // la primera vez, si solo hay una, no hace falta configurar nada
            JSONArray h = busca(c, 3500);
            if (h.length() == 0) throw new Exception("No encontré ninguna tele en tu wifi. Revisa que esté prendida y en la misma red que tu teléfono.");
            if (h.length() > 1) throw new Exception("Encontré " + h.length() + " teles. Elige la tuya en Ajustes, en «Tu tele».");
            t = h.getJSONObject(0);
            if (!t.getString("t").matches("cast|dial|roku")) throw new Exception("Encontré tu tele. Júntala una vez en Ajustes, en «Tu tele», con el código o el aviso que sale en ella.");
            pon(c, t);
        }
        try { return una(c, t, o, completo); } catch (IOException e) {
            // cambio de direccion: el modem le da otra cada tanto
            JSONArray h = busca(c, 3500);
            for (int i = 0; i < h.length(); i++) {
                JSONObject n = h.getJSONObject(i);
                if (!n.optString("t").equals(t.optString("t")) || !n.optString("id").equals(t.optString("id")) && !n.optString("n").equals(t.optString("n"))) continue;
                t.put("h", n.getString("h"));
                for (String k : new String[] { "p", "apps", "son", "av", "mac" }) if (n.has(k)) t.put(k, n.get(k));
                JSONArray q = lista(c);
                for (int j = 0; j < q.length(); j++) if (q.getJSONObject(j).optString("id").equals(t.optString("id"))) q.put(j, t);
                guarda(c, q);
                try { return una(c, t, o, completo); } catch (IOException x) { break; }
            }
            throw new Exception("«" + t.optString("n") + "» no contesta. Revisa que esté prendida y en el mismo wifi que tu teléfono.");
        }
    }

    /** Prende una tele apagada, si se puede desde la red. false si ya estaba prendida o hay que mandarle el boton. */
    private static boolean despierta(Context c, final JSONObject t) {
        String m = t.optString("mac");
        if (m.isEmpty() || !t.optString("t").matches("samsung|lg")) return false;
        try { java.net.Socket s = new java.net.Socket(); try { s.connect(new java.net.InetSocketAddress(t.getString("h"), t.getString("t").equals("lg") ? Marcas.LG : Marcas.S_DATOS), 900); } finally { s.close(); } if (t.getString("t").equals("lg") || !new JSONObject(Dial.http("GET", "http://" + t.getString("h") + ":" + Marcas.S_DATOS + "/api/v2/", null, null).t).getJSONObject("device").optString("PowerState").equals("standby")) return false; } catch (Exception e) { }
        try { Marcas.despierta(m); return true; } catch (IOException e) { return false; }
    }

    /** Google TV, Samsung, LG y Roku: lo mismo que haria la persona con el control. */
    private static String conControl(Context c, final JSONObject t, final JSONObject o, final String en) throws Exception {
        final String a = o.optString("a"), q = o.optString("q"), k = t.getString("t");
        if ((a.equals("prende") || a.equals("apaga")) && t.optString("t").matches("samsung|lg")) {
            boolean estaba = despierta(c, t);
            if (estaba) return a.equals("prende") ? "Prendiendo la tele." : "La tele ya estaba apagada.";
        }
        final String[] v = a.equals("video") ? Tubo.busca(q) : null;
        return Linea.usa(c, t, new Linea.Que<String>() { @Override public String con(Linea l) throws Exception {
            if (v != null) { l.video(v[0]); return "Poniendo " + (v[1].isEmpty() ? q : Reglas.corta(v[1], 70)) + en; }
            if (a.equals("app")) return "Abriendo " + l.app(q) + en;
            if (a.equals("prende") || a.equals("apaga")) {
                if (l instanceof Gtv) { if (((Gtv) l).prendida == a.equals("prende")) return a.equals("prende") ? "La tele ya estaba prendida." : "La tele ya estaba apagada."; l.tecla("apaga"); }
                else if (k.equals("roku")) l.tecla(a.equals("prende") ? "despierta" : "duerme"); else if (a.equals("apaga")) l.tecla("apaga"); else return "La tele ya estaba prendida.";
                return a.equals("prende") ? "Prendiendo la tele." : "Apagando la tele.";
            }
            if (a.equals("sube") || a.equals("baja")) { for (int i = 0; i < 3; i++) l.tecla(a); return a.equals("sube") ? "Más fuerte." : "Más bajito."; }
            if (a.equals("calla") || a.equals("suena")) { l.tecla("calla"); return a.equals("calla") ? "Tele en silencio." : "Ya suena."; }
            if (a.equals("vol")) { if (!t.optString("son").isEmpty()) { Dial.volumen(t, o.optInt("n")); return "Volumen al " + o.optInt("n") + en; } throw new Exception("En esa tele solo puedo subir y bajar el volumen, no ponerle un número."); }
            if (a.equals("salta")) { l.tecla(o.optInt("n") < 0 ? "atrasa" : "adelanta"); return "Listo."; }
            if (a.equals("quita")) { l.tecla("inicio"); return "Listo."; }
            if (a.matches("pausa|sigue|next|prev|inicio|atras|arriba|abajo|izquierda|derecha|ok")) { l.tecla(a); return a.equals("pausa") ? "Pausa en la tele." : a.equals("sigue") ? "Sigue la tele." : "Listo."; }
            if (a.equals("hacker")) throw new Exception("El modo hacker sale en una tele con Skycloude instalado.");
            if (a.equals("movil")) throw new Exception("El teléfono virtual sale en una tele con Skycloude instalado.");
            throw new Exception("No entendí qué hacer en la tele. Di, por ejemplo: pon música en la tele.");
        } });
    }

    private static String una(Context c, JSONObject t, JSONObject o, String completo) throws Exception {
        String k = t.getString("t"), a = o.optString("a"), q = o.optString("q"), en = " en «" + Reglas.corta(t.optString("n"), 30) + "».";
        if (k.equals("sky")) {
            if (a.equals("video")) try { String[] v = Tubo.busca(q); o.put("v", v[0]); if (!v[1].isEmpty()) o.put("q", v[1]); } catch (Exception e) { } // si el telefono no pudo, lo busca la tele
            if (a.equals("texto")) o.put("q", completo == null || completo.isEmpty() ? q : quita(completo));
            JSONObject r = Lazo.orden(t, Canal.miId(c), o, 15000);
            if (!r.optBoolean("ok")) throw new Exception(r.optString("t", "La tele no pudo."));
            return r.optString("t", "Listo.");
        }
        if (Linea.conoce(k)) return conControl(c, t, o, en);
        if (k.equals("dial")) {
            if (a.equals("video")) { String[] v = Tubo.busca(q); Dial.youtube(t, v[0]); return "Poniendo " + (v[1].isEmpty() ? q : Reglas.corta(v[1], 70)) + en; }
            if (a.equals("app") && q.matches("youtube|you tube|yutub")) { Dial.youtube(t, ""); return "Abriendo YouTube" + en; }
            if (a.equals("quita")) { Dial.cierra(t); return "Listo."; }
            if (a.equals("vol")) { Dial.volumen(t, o.optInt("n")); return "Volumen al " + o.optInt("n") + en; }
            if (a.equals("sube") || a.equals("baja")) { int v = Dial.volumen(t); Dial.volumen(t, v + (a.equals("sube") ? 6 : -6)); return a.equals("sube") ? "Más fuerte." : "Más bajito."; }
            if (a.equals("calla") || a.equals("suena")) { Dial.silencio(t, a.equals("calla")); return a.equals("calla") ? "Tele en silencio." : "Ya suena."; }
            throw new Exception("En esa tele puedo poner YouTube y mover el volumen. Para lo demás, conéctale un Chromecast o instálale Skycloude si tiene Google TV.");
        }
        Cromo x = new Cromo(t.getString("h"), t.optInt("p", 8009), 20000);
        try {
            if (a.equals("video")) { String[] v = Tubo.busca(q); Tubo.pon(x.pantalla(), v[0]); return "Poniendo " + (v[1].isEmpty() ? q : Reglas.corta(v[1], 70)) + en; }
            if (a.equals("app")) { String id = Cromo.cual(q); if (id == null) throw new Exception("Un Chromecast no abre " + q + " desde afuera. Ábrela en tu teléfono y toca el botón de transmitir."); x.lanza(id); return "Abriendo " + q + en; }
            if (a.equals("vol")) { x.volumen(o.optInt("n") / 100.); return "Volumen al " + o.optInt("n") + en; }
            if (a.equals("sube") || a.equals("baja")) { x.mira(); x.volumen(x.nivel() + (a.equals("sube") ? .1 : -.1)); return a.equals("sube") ? "Más fuerte." : "Más bajito."; }
            if (a.equals("calla") || a.equals("suena")) { x.silencio(a.equals("calla")); return a.equals("calla") ? "Tele en silencio." : "Ya suena."; }
            if (a.equals("pausa")) { x.media("PAUSE", 0); return "Pausa en la tele."; }
            if (a.equals("sigue")) { x.media("PLAY", 0); return "Sigue la tele."; }
            if (a.equals("next") || a.equals("prev")) { x.media(a, 0); return a.equals("next") ? "Siguiente." : "Anterior."; }
            if (a.equals("salta")) { x.media("salta", o.optInt("n")); return "Listo."; }
            if (a.equals("quita") || a.equals("inicio")) { x.quita(); return "Listo."; }
            if (a.equals("prende")) { x.lanza(Cromo.REPRODUCTOR); return "Prendiendo la tele."; } // al abrir algo, el Chromecast la enciende por el cable HDMI
            if (a.equals("apaga")) { x.quita(); throw new Exception("Quité lo que estaba puesto. Un Chromecast no puede apagar la tele: eso va con su control."); }
            throw new Exception("Eso no lo puede hacer un Chromecast. Puedo poner videos, pausar, adelantar y mover el volumen.");
        } finally { x.cierra(); }
    }

    /** La orden sin «en la tele», con sus acentos, para cuando la tiene que pensar la tele. */
    private static String quita(String t) { return t.replaceFirst("(?iu)[, ]*\\b(?:en|on)(?: (?:la|el|mi|the|my))? (?:tele|tv|televisi[oó]n|televisor|smart ?tv|google ?tv|chrome ?cast)[.!?]*$", ""); }
}
