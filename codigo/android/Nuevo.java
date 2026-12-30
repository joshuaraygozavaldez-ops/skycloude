package mx.vuelo.tres;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** Lo nuevo de Skycloude 3.5 en Android: ordenes gratis, rutinas, tocar por nombre y botones mas seguros.
 *  Creado por JOSHUARAY432 (@djjshf46). construir.py dice en que puntos de la app se conecta cada cosa. */
final class Nuevo {
    private Nuevo() {}

    // ---------- texto
    /** Quita las letras invisibles y pasa las de ancho completo a normales. Una pagina podria escribir «Com​prar» con
     *  un espacio de ancho cero en medio para que no se reconozca el boton. */
    static String visible(String s) {
        if (s == null) return null;
        StringBuilder b = null;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            boolean fuera = Character.getType(c) == Character.FORMAT || c == 0x34F || c >= 0xFE00 && c <= 0xFE0F;
            boolean ancha = c >= 0xFF01 && c <= 0xFF5E;
            if ((fuera || ancha) && b == null) b = new StringBuilder(s.substring(0, i));
            if (fuera) continue;
            if (b != null) b.append(ancha ? (char) (c - 0xFEE0) : c);
        }
        return b == null ? s : b.toString();
    }

    private static final Pattern SALUDO = Pattern.compile("^(?:[\u00BF\u00A1,.:; ]+|(?:(?:oye|hey|ok|okay|hola|hi|hello)[, ]+)?(?:sky ?cloude?|sky ?claude)[,:. ]+|(?:oye|por favor|porfa|puedes|quiero que|please|can you|could you)[, ]+)");
    private static final Pattern FINAL = Pattern.compile("(?:[, ]+(?:por favor|porfa|gracias|please|thanks|thank you))?[.!?\u00BF\u00A1 ]*$");

    /** La orden sin saludo, sin acentos y sin signos en las orillas. */
    static String llano(String s) {
        String n = Reglas.norm(s).replace('\u2019', '\'').replaceAll("\\s+", " ").trim();
        for (int i = 0; i < 5; i++) {
            Matcher m = SALUDO.matcher(n);
            if (!m.find() || m.end() == 0) break;
            n = n.substring(m.end());
        }
        return FINAL.matcher(n).replaceFirst("");
    }

    // ---------- botones delicados
    private static final Pattern MAS_DURA = Pattern.compile("(?:place|complete|submit)(?: your| my)? order|free trial|prueba gratis|\\bdonar|\\bdonat|\\bapostar|\\bplace bet");
    private static final Pattern SI_NO = Pattern.compile("\\b(?:si|yes)\\b");

    /** Que tan delicado es tocar algo. Un boton con una frase larga («Al tocar aqui confirmas tu compra…») se lee entero;
     *  en una lista de correos o videos solo cuenta como empieza. */
    static String riesgo(Elem e) {
        String n = Reglas.norm(e.nombre).replaceAll("\\s+", " ").trim();
        if (n.isEmpty()) return "suave";
        if (n.length() > 48) {
            if (e.tipo.endsWith("Button")) n = SI_NO.matcher(n).replaceAll(" ");
            else {
                String[] p = n.split(" ");
                n = p[0] + (p.length > 1 ? " " + p[1] : "") + (p.length > 2 ? " " + p[2] : "");
            }
        }
        if (Reglas.DURA.matcher(n).find() || MAS_DURA.matcher(n).find()) return "dura";
        return Reglas.SUAVE.matcher(n).find() ? "suave" : null;
    }

    // ---------- tocar por nombre: la IA dice «en»: "Guardar" y se busca en la pantalla de ese momento
    private static final Map<Piloto.Paso, String> EN = Collections.synchronizedMap(new WeakHashMap<Piloto.Paso, String>());

    static Piloto.Paso lee(Piloto.Paso p, JSONObject o) {
        String e = o.isNull("en") ? "" : o.optString("en").trim();
        if (!e.isEmpty() && p.id < 0) EN.put(p, Reglas.corta(e, 160));
        return p;
    }

    static JSONObject campos(JSONObject o) throws JSONException {
        return o.put("en", new JSONObject().put("type", "string").put("description", "En vez de id: el nombre del elemento como se lee en la pantalla. Se busca en ese momento, así que sirve aunque la pantalla haya cambiado. Con wait, espera a que aparezca."));
    }

    /** null si el paso sigue como siempre; si no, lo que se le contesta a la IA. */
    static String nombra(Piloto v, Piloto.Paso p, int vuelo) throws Exception {
        String en = EN.remove(p);
        if (en == null) return null;
        String n = Reglas.norm(en).trim();
        if (p.action.equals("wait")) {
            for (long fin = System.currentTimeMillis() + 12000; ; Thread.sleep(300)) {
                v.mirar(vuelo);
                for (Elem e : v.els) if ((" " + Reglas.norm(e.nombre) + " ").contains(" " + n + " ")) return "hecho: ya apareció «" + Reglas.corta(e.nombre, 60) + "»";
                if (System.currentTimeMillis() > fin) return "error: esperé y no apareció «" + Reglas.corta(en, 60) + "»";
            }
        }
        if (!Piloto.TOCA.contains(p.action) || p.action.endsWith("_xy")) return null;
        v.mirar(vuelo);
        int mejor = 0, hay = 0, cual = -1;
        for (int i = 0; i < v.els.size(); i++) {
            Elem e = v.els.get(i);
            String m = Reglas.norm(e.nombre).trim();
            int q = m.isEmpty() ? 0 : m.equals(n) ? 30 : m.startsWith(n + " ") ? 20 : (" " + m + " ").contains(" " + n + " ") ? 10 : 0;
            if (q == 0) continue;
            if (p.action.equals("type") || p.action.equals("enter") ? e.edita : e.toca || e.edita) q += 5; // un boton antes que un letrero con el mismo texto
            if (e.activo) q++;
            if (q > mejor) { mejor = q; hay = 1; cual = i; }
            else if (q == mejor) {
                Elem a = v.els.get(cual);
                if (a.dentro(e.x, e.y)) cual = i; // uno dentro de otro con el mismo nombre es el mismo boton
                else if (!e.dentro(a.x, a.y)) hay++;
            }
        }
        if (cual < 0) return "error: no veo nada que se llame «" + Reglas.corta(en, 60) + "»; usa ver_pantalla";
        if (hay > 1) return "error: hay " + hay + " que se llaman «" + Reglas.corta(en, 60) + "»; usa ver_pantalla y el número";
        p.id = cual;
        return null;
    }

    // ---------- ordenes gratis
    private static final Pattern AZAR = Pattern.compile("(?:dime |dame |elige |pick |give me |choose )?(?:un |a )?(?:random )?(?:numero|number) (?:al azar )?(?:del|entre(?: el)?|between|from) (\\d{1,9}) (?:al|y(?: el)?|and|to) (\\d{1,9})");
    private static final Pattern SUENA = Pattern.compile("que cancion (?:es|suena|esta sonando)(?: esta)?|que (?:suena|esta sonando)|como se llama (?:esta|la) cancion|what(?:'s| is) (?:this song|playing|the name of this song)|what song is (?:this|playing)|(?:(?:cuentame|dime|dame|muestrame|tell me|show me) )?(?:la |the )?(?:historia|story|history) (?:de|of|behind) (?:esta cancion|lo que (?:suena|esta sonando|escucho)|la cancion que (?:suena|esta sonando)|this song|what's playing)");
    private static final Pattern EDIT = Pattern.compile("(?:(?:crea|creame|haz|hazme|quiero(?: hacer)?|abre|make|create|open)(?: me)? )?(?:un |una |los |el |an? |the )?(?:edits?|editor(?: de videos?)?|video editor)");
    private static final Pattern JUEGO = Pattern.compile("(?:(?:abre|open)(?: los| the)? (?:juegos|games)|(?:quiero jugar|vamos a jugar|juegos|let's play|i want to play)|(?:juega(?: a)?|jugar(?: a)?|abre|play|open) ((?:entre )?(?:las )?nubes|al golpe|2048|(?:la )?estela|clouds|on the beat|the trail))");
    private static final Pattern CUENTO = Pattern.compile("(?:(?:haz|hazme|crea|creame|quiero(?: hacer)?|abre|make|create|open)(?: me)? )?(?:una? |las |los |el |an? |the )?(?:animacion(?:es)?|historias? animadas?|caricaturas?|animations?|animated (?:story|stories)|cartoons?)");
    private static final Pattern VIVO = Pattern.compile("(?:(?:abre|empieza|inicia|prende|haz|open|start)(?: me)? )(?:un |el |mi |a |the |my )?(?:live|en vivo|directo|escenario|stage)(?: (?:de|en|on) tiktok)?");
    private static final Pattern VPN = Pattern.compile("(?:(?:abre|prende|activa|enciende|conecta|pon|open|turn on|start|connect)(?: me)? )?(?:una |la |el |mi |the |my |a )?vpn(?: gratis)?");
    private static final Pattern HISTORIA = Pattern.compile("(?:(?:cuentame|dime|dame|busca|muestrame|tell me|show me) )?(?:la |the )?(?:historia|story|history) (?:de|of|behind) (?:la |the )?(?:cancion|rola|song)(?: (?:de|llamada|called))? (.+)");
    private static final Pattern TEMPO = Pattern.compile("(?:(?:pon|ponme|crea|creame|inicia|activa|haz|dame|programa|set|start|create)(?: me)? )?(?:un |una |el |otro |an? |another )?(?:temporizador|timer|cuenta regresiva)(?:[ :]+(.*))?");
    private static final Pattern AVISA = Pattern.compile("(?:avisame|recuerdame|despiertame|remind me|let me know|wake me up) (.+)");
    private static final Pattern UNIDO = Pattern.compile("(?:,| y| and| luego| then) (?:me |le )?(?:abre|busca|pon|sube|baja|toca|escribe|toma|prende|apaga|manda|open|search|play|set|turn|take|send)\\b");
    private static final String[] DIAS = "domingo lunes martes miércoles jueves viernes sábado".split(" "), MESES = "enero febrero marzo abril mayo junio julio agosto septiembre octubre noviembre diciembre".split(" ");
    private static volatile boolean dentro; // una rutina no llama a otra

    /** Entiende una sola orden de las nuevas. null si no es de esas: entonces la leen las de siempre. No hace nada todavia. */
    static Ordenes.Orden una(String s) {
        if (s == null || s.length() > LARGO) return null;
        String n = llano(s);
        if (n.isEmpty()) return null;
        if (!dentro && Servicio.yo != null) {
            JSONObject r = Rutinas.busca(Servicio.yo, s);
            if (r != null) return new Ordenes.Orden("rutina", r.optString("nombre"));
        }
        if (n.matches("(?:abre |muestra |saca |open |show )?(?:el |the |mi |my )?(?:control(?: remoto| virtual)?(?: de)?(?: la| mi)? (?:tele|tv|television|pantalla)|(?:tv|tele) remote|remote(?: control)?(?: for (?:the|my) tv)?|control (?:remoto|virtual))")) return new Ordenes.Orden("crea", "control");
        if (n.matches("(?:abre |open )?(?:la |the )?(?:camara 3d|3d camera|camara ia|ai camera)")) return new Ordenes.Orden("crea", "camara");
        if (n.matches("(?:(?:activa|prende|pon|entra (?:a|al|en)|quita|apaga|desactiva|turn on|turn off|enable|disable)(?: el| the| me)? )?(?:modo hacker|hacker mode|modo hack)")) return new Ordenes.Orden("crea", "hacker");
        JSONObject t = Casa.lee(n);
        if (t == null && Casa.directo()) try { t = Casa.accion(n); } catch (JSONException e) { }
        if (t != null) return new Ordenes.Orden("tele", t.toString(), s);
        String c = Cuentas.resuelve(n);
        if (c != null) return new Ordenes.Orden("di", c);
        if (n.matches("(?:lanza|tira|echa) una moneda|echa un volado|cara o cruz|aguila o sol|(?:flip|toss) a coin|heads or tails")) return new Ordenes.Orden("moneda");
        if (n.matches("(?:lanza|tira) (?:un|el) dado|roll (?:a|the) (?:die|dice)")) return new Ordenes.Orden("azar").n(1, 6);
        if (n.matches("(?:que (?:dia|fecha) es(?: hoy)?|dime la fecha|la fecha|what day is (?:it|today)(?: today)?|what(?:'s| is) (?:the|today's) date(?: today)?)")) return new Ordenes.Orden("fecha");
        if (n.matches("(?:abre|abreme|open)(?: me)?(?: los| la| the| my| mis)? (?:ajustes|configuracion|settings)(?: (?:del|de mi) (?:telefono|celular))?")) return new Ordenes.Orden("ajustes"); // aunque el telefono este en otro idioma
        Matcher m = AZAR.matcher(n);
        if (m.matches()) {
            int a = Integer.parseInt(m.group(1)), b = Integer.parseInt(m.group(2));
            return new Ordenes.Orden("azar").n(Math.min(a, b), Math.max(a, b));
        }
        if (EDIT.matcher(n).matches()) return new Ordenes.Orden("crea", "edit");
        if (CUENTO.matcher(n).matches()) return new Ordenes.Orden("crea", "cuento");
        if (VIVO.matcher(n).matches()) return new Ordenes.Orden("crea", "vivo");
        if (VPN.matcher(n).matches()) return new Ordenes.Orden("crea", "vpn");
        m = JUEGO.matcher(n);
        if (m.matches()) { String j = m.group(1) == null ? "" : m.group(1); return new Ordenes.Orden("crea", "juego" + (j.contains("nube") || j.contains("cloud") ? " nubes" : j.contains("golpe") || j.contains("beat") ? " golpe" : j.contains("2048") ? " dos" : j.contains("estela") || j.contains("trail") ? " estela" : "")); }
        if (SUENA.matcher(n).matches()) return new Ordenes.Orden("rola", "");
        m = HISTORIA.matcher(n);
        if (m.matches()) return new Ordenes.Orden("rola", tal(s, m.group(1)));
        if (UNIDO.matcher(n).find()) return null; // «avisame en 5 minutos y abre YouTube» son dos ordenes
        m = TEMPO.matcher(n);
        boolean tempo = m.matches();
        if (!tempo) { m = AVISA.matcher(n); if (!m.matches()) return null; }
        return Tiempo.lee(s, m.group(1));
    }

    static final int LARGO = 400;

    /** El pedazo de la orden original que corresponde a un pedazo del texto llano, con sus acentos y mayusculas. */
    static String tal(String s, String p) {
        String t = java.text.Normalizer.normalize(visible(s), java.text.Normalizer.Form.NFC).replaceAll("\\s+", " ").trim(), n = Reglas.norm(t);
        int i = n.length() == t.length() ? n.lastIndexOf(p) : -1;
        return i < 0 ? p : t.substring(i, i + p.length());
    }

    /** Hace una orden de las nuevas. null si no es de esas. */
    static String hace(Servicio s, Ordenes.Orden o, int vuelo) throws Exception {
        if (o.k.equals("di")) return o.a;
        if (o.k.equals("moneda")) return Reglas.AZAR.nextBoolean() ? "Cayó cara." : "Cayó cruz.";
        if (o.k.equals("azar")) return "Salió el " + (o.n + (int) (Reglas.AZAR.nextDouble() * ((long) o.m - o.n + 1))) + ".";
        if (o.k.equals("fecha")) return fecha(s, Calendar.getInstance());
        if (o.k.equals("crea")) { Director.abre(s, o.a); return ""; }
        if (o.k.equals("rola")) { Rola.pide(s, o.a); return ""; }
        if (o.k.equals("tele")) return Casa.manda(s, new JSONObject(o.a), o.b);
        if (o.k.equals("ajustes")) { s.startActivity(new Intent(android.provider.Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); return "Listo."; }
        if (o.k.equals("timer") && !o.a.isEmpty()) {
            try {
                s.startActivity(new Intent("android.intent.action.SET_TIMER").putExtra("android.intent.extra.alarm.LENGTH", o.n).putExtra("android.intent.extra.alarm.MESSAGE", o.a).putExtra("android.intent.extra.alarm.SKIP_UI", true).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            } catch (RuntimeException e) { throw new Exception("No encontré una app de reloj."); }
            return "Temporizador de " + Tiempo.dura(o.n) + ": " + o.a + ".";
        }
        return o.k.equals("rutina") ? corre(s, o.a, vuelo) : null;
    }

    static String fecha(Context c, Calendar h) {
        if (Idioma.en(c)) return "Today is " + new java.text.SimpleDateFormat("EEEE, MMMM d, yyyy", Locale.US).format(h.getTime()) + ".";
        return "Hoy es " + DIAS[h.get(Calendar.DAY_OF_WEEK) - 1] + " " + h.get(Calendar.DAY_OF_MONTH) + " de " + MESES[h.get(Calendar.MONTH)] + " de " + h.get(Calendar.YEAR) + ".";
    }

    /** Hace las ordenes una por una. Si una gratis falla, sigue; si falla una que penso la IA, para. */
    private static String corre(Servicio s, String nombre, int vuelo) throws Exception {
        JSONObject r = null;
        JSONArray l = Rutinas.lista(s);
        for (int i = 0; i < l.length(); i++) if (l.getJSONObject(i).optString("nombre").equals(nombre)) r = l.getJSONObject(i);
        if (r == null) throw new Exception("Esa rutina ya no está.");
        JSONArray p = r.getJSONArray("pasos");
        SharedPreferences c = Cfg.de(s);
        boolean piensa = !Cfg.api(s).isEmpty() && !c.getBoolean("planear", false);
        int bien = 0;
        dentro = true;
        try {
            for (int i = 0; i < p.length(); i++) {
                if (i > 0) Thread.sleep(900);
                s.piloto.check(vuelo);
                String t = p.getJSONObject(i).optString("t");
                boolean gratis = Ordenes.leer(t) != null;
                s.nota(t, "paso");
                if (!gratis && !piensa) { s.nota("Eso lo tiene que pensar una IA. Guarda tu clave en Ajustes, o pídeselo a Claude.", "error"); break; }
                try {
                    String q = s.cumple_(t, vuelo);
                    if (!q.isEmpty()) s.nota(q, "paso");
                    bien++;
                } catch (Piloto.Alto e) { throw e; } catch (Exception e) {
                    if (!gratis) throw e;
                    String q = e.getMessage() == null ? "Algo falló." : e.getMessage();
                    s.nota(q.substring(0, 1).toUpperCase(Locale.ROOT) + q.substring(1), "error");
                }
            }
        } finally { dentro = false; }
        return bien < p.length() ? "Hice " + bien + " de " + p.length() + " en «" + nombre + "»." : "Rutina «" + nombre + "» lista.";
    }

    // ---------- lo que pide la pantalla de la app, sin salir a internet
    static JSONObject pide(Context c, String op, JSONObject q) throws JSONException {
        JSONObject r = new JSONObject();
        String k = q.optString("k"), v = q.optString("v");
        if (op.equals("sonando")) return Rola.suena(c);
        if (op.equals("arte")) return r.put("ok", true).put("dato", Rola.arte(c));
        if (op.equals("media")) return r.put("ok", Rola.control(c, k));
        if (op.equals("letra")) return r.put("ok", true).put("dato", Letras.dame(c, k));
        if (op.equals("letraapp")) { String t = Letras.enLaApp(c); return r.put("ok", t.isEmpty()).put("t", t); }
        if (op.equals("elegidos")) return r.put("ok", true).put("l", Fotos.elegidos(c));
        if (op.equals("camara")) return Camara.pide(c, k, v);
        if (op.equals("taller")) return Taller.pide(c, k, v);
        if (op.equals("envivo")) return EnVivo.pide(c, k, v);
        if (op.equals("vpn")) return Viaje.pide(c, k);
        if (op.equals("llama")) return Llama.pide(c, k, v);
        if (op.equals("tele")) return Casa.ya(c, k, v);
        if (op.equals("director")) { Director.contesta(k, v); return r.put("ok", true); }
        if (op.equals("conia")) return Director.elige(c, k, v);
        if (op.equals("cajon") && k.matches("edit|juegos|cuento|skill|directo|viral|pais|hacker") && v.length() < 60000) { Cfg.de(c).edit().putString("cajon_" + k, v).apply(); return r.put("ok", true); }
        if (op.equals("cajonver")) return r.put("ok", true).put("dato", Cfg.de(c).getString("cajon_" + k, ""));
        if (op.equals("traje") && k.equals("ver")) return r.put("ok", true).put("dato", Traje.dato(c));
        if (op.equals("traje")) { String t = Traje.pon(c, k, v); cambio(); return r.put("ok", t.isEmpty()).put("t", t); }
        if (op.equals("pruebas") && c.getPackageName().endsWith(".prueba")) { Taller.PRUEBAS = true; return r.put("ok", true).put("id", Fotos.recuerda(android.net.Uri.fromFile(new java.io.File(c.getFilesDir(), k.replaceAll("[^\\w.-]", ""))))); } // solo en la app de pruebas
        if (op.equals("ritmo")) Ritmo.mira(Servicio.yo); // la pantalla pregunta seguido: asi arranca o para en cuanto se cambia el ajuste
        if (op.equals("ritmo")) return Ritmo.estado(c).put("papel", papel(c));
        if (op.equals("ritmof")) { Cfg.de(c).edit().putInt("ritmof", Math.max(0, Math.min(2, k.isEmpty() ? 0 : k.charAt(0) - '0'))).apply(); cambio(); return r.put("ok", true); }
        if (op.equals("ritmofijo")) { Ritmo.fija(k.matches("\\d{1,3}") ? Integer.parseInt(k) : 0); return r.put("ok", true); }
        if (op.equals("ritmopermiso")) { if (c instanceof android.app.Activity) ((android.app.Activity) c).requestPermissions(new String[] { "android.permission.RECORD_AUDIO" }, 21); return r.put("ok", true); }
        if (op.equals("papel")) {
            try { c.startActivity(new Intent("android.service.wallpaper.CHANGE_LIVE_WALLPAPER").putExtra("android.service.wallpaper.extra.LIVE_WALLPAPER_COMPONENT", new android.content.ComponentName(c, Papel.class))); } catch (RuntimeException e) {
                try { c.startActivity(new Intent("android.service.wallpaper.LIVE_WALLPAPER_CHOOSER")); } catch (RuntimeException f) { return r.put("ok", false).put("t", "Este teléfono no deja poner fondos animados."); }
            }
            return r.put("ok", true);
        }
        if (op.equals("ponwidget")) { boolean b = Cartel.ofrece(c, k); return r.put("ok", b).put("t", b ? "" : "Mantén presionada tu pantalla de inicio, toca Widgets y busca Skycloude."); }
        if (op.equals("ponletra")) { boolean b = Letras.pon(c, k, v); return r.put("ok", b).put("t", b ? "" : "No pude guardar la letra en este aparato."); }
        if (op.equals("buscaweb")) {
            try { c.startActivity(new Intent(Intent.ACTION_VIEW, android.net.Uri.parse("https://www.google.com/search?q=" + android.net.Uri.encode(Reglas.corta(v, 200)))).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); } catch (RuntimeException e) { return r.put("ok", false); }
            return r.put("ok", true);
        }
        if (op.equals("permisomusica")) { try { Rola.pidePermiso(c); return r.put("ok", true); } catch (RuntimeException e) { return r.put("ok", false); } }
        if (op.equals("gratis")) {
            JSONArray a = new JSONArray(v), g = new JSONArray();
            dentro = true;
            try { for (int i = 0; i < Math.min(40, a.length()); i++) g.put(Ordenes.leer(a.optString(i)) != null); } finally { dentro = false; }
            return r.put("ok", true).put("l", g);
        }
        if (op.equals("rutina")) {
            JSONObject o = new JSONObject(v);
            String m = Rutinas.pon(c, o.optString("viejo"), o.optString("nombre"), o.optJSONArray("pasos"));
            Principal.avisar();
            return r.put("ok", m.isEmpty()).put("t", m.isEmpty() ? "Rutina guardada." : m);
        }
        if (op.equals("rutinaborra")) {
            boolean b = Rutinas.borra(c, k);
            Principal.avisar();
            return r.put("ok", b).put("t", b ? "Rutina borrada." : "Esa rutina ya no está.");
        }
        if (op.equals("rutinava")) {
            if (Servicio.yo == null) return r.put("ok", false).put("t", "Primero activa el permiso, en Volar.");
            Servicio.yo.ordenar("Rutina " + apodo(k), false);
            return r.put("ok", true);
        }
        if (op.equals("flecha")) {
            if (v.isEmpty()) { Tuya.borra(c); cambio(); return r.put("ok", true).put("t", "Tu flecha volvió a ser la de siempre."); }
            boolean b = Tuya.guarda(c, v);
            cambio();
            return r.put("ok", b).put("t", b ? "¡Lista! Ya vuela con tu imagen." : "Esa imagen no la pude leer.");
        }
        return op.equals("flechaver") ? r.put("ok", true).put("dato", Tuya.dato(c)) : null;
    }

    private static boolean papel(Context c) {
        try { android.app.WallpaperInfo i = android.app.WallpaperManager.getInstance(c).getWallpaperInfo(); return i != null && i.getPackageName().equals(c.getPackageName()); } catch (RuntimeException e) { return false; }
    }

    // lo que se pidio desde un widget: la pantalla lo lee al abrirse
    private static volatile String pedido = "";
    private static volatile long pedidoN;

    static void pidio(String que) { pedido = que; pedidoN = System.currentTimeMillis(); Principal.avisar(); }

    private static String apodo(String nombre) { return Rutinas.apodo(llano(nombre)); }

    private static void cambio() {
        if (Servicio.yo != null) { Tuya.mira(Servicio.yo); Traje.mira(Servicio.yo); Servicio.yo.estilo(); Ritmo.mira(Servicio.yo); }
        Principal.avisar();
    }

    private static Boolean flojo;
    private static boolean abierta;

    /** El modo ligero: lo que eligio la persona o, si no ha elegido, prendido cuando el telefono tiene 3 GB de memoria o menos. */
    static boolean ligero(Context c) {
        if (flojo == null) try {
            android.app.ActivityManager a = (android.app.ActivityManager) c.getSystemService(Context.ACTIVITY_SERVICE);
            android.app.ActivityManager.MemoryInfo m = new android.app.ActivityManager.MemoryInfo();
            a.getMemoryInfo(m);
            flojo = a.isLowRamDevice() || m.totalMem < 3200000000L;
        } catch (RuntimeException e) { flojo = false; }
        return Cfg.de(c).getBoolean("ligero", flojo);
    }

    /** La app de pruebas se deja manejar desde afuera; la de verdad, no. */
    static void prueba(Context c) {
        if (abierta || !c.getPackageName().endsWith(".prueba")) return;
        abierta = true;
        new android.os.Handler(android.os.Looper.getMainLooper()).post(new Runnable() { @Override public void run() { android.webkit.WebView.setWebContentsDebuggingEnabled(true); } });
    }

    /** Lo nuevo del estado que recibe la pantalla. */
    static void estado(Context c, JSONObject o) throws JSONException {
        SharedPreferences p = Cfg.de(c);
        prueba(c);
        Tuya.mira(c);
        Traje.mira(c);
        Director.estado(c, o.getJSONObject("cfg"));
        o.put("boton", p.getInt("botimg", 0)).getJSONObject("cfg").put("gira", Traje.gira).put("tira", Traje.de).put("colorp", p.getString("colorp", ""));
        o.getJSONObject("cfg").put("musica", p.getBoolean("musica", false)).put("mia", p.getBoolean("mia", false)).put("ritmof", p.getInt("ritmof", 0)).put("ligero", ligero(c));
        for (String k : new String[] { "ritmo", "ritmosolo", "ritmov", "sinambiente", "orillas", "letraauto", "siniconos", "ritmolupa", "sinmarco", "sinvisual", "visualizq", "sinreal", "sinviento" }) o.getJSONObject("cfg").put(k, p.getBoolean(k, false));
        if (System.currentTimeMillis() - pedidoN < 30000) o.put("pedido", new JSONObject().put("n", pedidoN).put("q", pedido));
        o.put("rutinas", Rutinas.lista(c)).put("flecha", p.getInt("flecha", 0)).put("rola", Rola.pedida());
    }
}
