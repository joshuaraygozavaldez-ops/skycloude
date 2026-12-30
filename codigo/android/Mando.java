package mx.vuelo.tres;

import android.accessibilityservice.AccessibilityService;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.media.AudioManager;
import android.net.Uri;
import android.os.Build;
import android.os.PowerManager;
import android.os.SystemClock;
import android.view.KeyEvent;
import java.util.ArrayList;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** Lo que la tele hace cuando se lo pides, con su control o desde el telefono. Creado por JOSHUARAY432 (@djjshf46) */
final class Mando {
    private Mando() {}

    private static PowerManager.WakeLock luz;

    private static boolean lanza(Context c, Intent i) { try { c.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); return true; } catch (RuntimeException e) { return false; } }

    /** Android no deja que una app abra otra desde atras, salvo con uno de estos dos permisos. */
    static boolean puedeAbrir(Context c) {
        if (Build.VERSION.SDK_INT < 29 || Servicio.yo != null || Tele.enfrente()) return true;
        return Build.VERSION.SDK_INT >= 23 && android.provider.Settings.canDrawOverlays(c);
    }

    private static void revisa(Context c) throws Exception { if (!puedeAbrir(c)) throw new Exception("La tele no me deja abrir apps todavía. Ábreme en la tele y dame el permiso que te pido ahí."); }

    static void tecla(Context c, int k) {
        AudioManager a = (AudioManager) c.getSystemService(Context.AUDIO_SERVICE);
        long t = SystemClock.uptimeMillis();
        a.dispatchMediaKeyEvent(new KeyEvent(t, t, KeyEvent.ACTION_DOWN, k, 0));
        a.dispatchMediaKeyEvent(new KeyEvent(t, t + 40, KeyEvent.ACTION_UP, k, 0));
    }

    private static boolean global(int que) { Servicio s = Servicio.yo; return s != null && s.performGlobalAction(que); }

    /** Las apps de esta tele, con su nombre. */
    static List<ResolveInfo> apps(Context c) {
        PackageManager p = c.getPackageManager();
        List<ResolveInfo> l = new ArrayList<ResolveInfo>();
        List<String> ya = new ArrayList<String>();
        for (String k : new String[] { "android.intent.category.LEANBACK_LAUNCHER", Intent.CATEGORY_LAUNCHER })
            for (ResolveInfo r : p.queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(k), 0)) if (!ya.contains(r.activityInfo.packageName) && !r.activityInfo.packageName.equals(c.getPackageName())) { ya.add(r.activityInfo.packageName); l.add(r); }
        return l;
    }

    static JSONArray lista(Context c) throws JSONException {
        JSONArray a = new JSONArray();
        PackageManager p = c.getPackageManager();
        for (ResolveInfo r : apps(c)) if (a.length() < 60) a.put(new JSONObject().put("n", r.loadLabel(p).toString()).put("p", r.activityInfo.packageName));
        return a;
    }

    static String abreApp(Context c, String q) throws Exception {
        String n = Reglas.norm(q).replaceAll("[^a-z0-9 ]", " ").replaceAll("\\s+", " ").trim();
        if (n.isEmpty()) throw new Exception("¿Qué abro?");
        if (n.matches("ajustes|configuracion|settings|ajustes de la tele")) { revisa(c); if (lanza(c, new Intent("android.settings.SETTINGS"))) return "Abriendo los ajustes de la tele."; }
        if (n.matches("tienda|play store|google play|tienda de apps")) n = "play store";
        ResolveInfo mejor = null;
        int pun = 0;
        PackageManager p = c.getPackageManager();
        for (ResolveInfo r : apps(c)) {
            String m = Reglas.norm(r.loadLabel(p).toString()).replaceAll("[^a-z0-9 ]", " ").replaceAll("\\s+", " ").trim();
            int s = r.activityInfo.packageName.equals(q) ? 100 : m.equals(n) ? 90 : m.replace(" ", "").equals(n.replace(" ", "")) ? 85 : m.startsWith(n + " ") ? 70 : (" " + m + " ").contains(" " + n + " ") ? 60 : n.length() > 3 && m.contains(n) ? 40 : m.length() > 3 && (" " + n + " ").contains(" " + m + " ") ? 30 : 0;
            if (s > 0) s -= Math.min(9, m.length() / 4);
            if (s > pun) { pun = s; mejor = r; }
        }
        if (mejor == null) throw new Exception("No encontré «" + Reglas.corta(q, 40) + "» en la tele.");
        revisa(c);
        if (!lanza(c, new Intent(Intent.ACTION_MAIN).setClassName(mejor.activityInfo.packageName, mejor.activityInfo.name))) throw new Exception("La tele no dejó abrirla.");
        return "Abriendo " + mejor.loadLabel(p) + " en la tele.";
    }

    static String video(Context c, String q, String num) throws Exception {
        revisa(c);
        String t = q;
        if (num.isEmpty()) try { String[] v = Tubo.busca(q); num = v[0]; if (!v[1].isEmpty()) t = v[1]; } catch (Exception e) { num = ""; }
        for (String p : new String[] { "com.google.android.youtube.tv", "com.amazon.firetv.youtube", "com.google.android.youtube", "" }) {
            Intent i = num.isEmpty() ? new Intent(Intent.ACTION_VIEW, Uri.parse("https://www.youtube.com/results?search_query=" + Uri.encode(q))) : new Intent(Intent.ACTION_VIEW, Uri.parse("https://www.youtube.com/watch?v=" + num));
            if (!p.isEmpty()) i.setPackage(p);
            if (c.getPackageManager().resolveActivity(i, 0) != null && lanza(c, i)) return (num.isEmpty() ? "Buscando " : "Poniendo ") + Reglas.corta(t, 70) + " en la tele.";
        }
        throw new Exception("Esta tele no tiene YouTube.");
    }

    /** Hace una orden ya entendida (ver Casa.lee). Devuelve lo que se le contesta a la persona. */
    static String haz(Context c, JSONObject o) throws Exception {
        String a = o.optString("a"), q = o.optString("q");
        AudioManager s = (AudioManager) c.getSystemService(Context.AUDIO_SERVICE);
        int M = AudioManager.STREAM_MUSIC, max = Math.max(1, s.getStreamMaxVolume(M));
        if (a.equals("hola")) return "Listo.";
        if (a.equals("mueve")) { Raton.mueve(o.optInt("x"), o.optInt("y")); return ""; }
        if (a.equals("rueda")) { Raton.rueda(o.optInt("n")); return ""; }
        if (a.equals("clic")) { Raton.clic(o.optInt("n", 1)); return ""; }
        if (a.equals("escribe")) { Raton.escribe(q); return "Listo."; }
        if (a.equals("movil")) { revisa(c); Movil.abre(c); return "Teléfono virtual en la tele."; }
        if (a.equals("tecla")) return boton(c, s, q);
        if (a.equals("app")) return abreApp(c, q);
        if (a.equals("video")) return video(c, q, o.optString("v"));
        if (a.equals("pausa")) { tecla(c, KeyEvent.KEYCODE_MEDIA_PAUSE); return "Pausa en la tele."; }
        if (a.equals("sigue")) { tecla(c, KeyEvent.KEYCODE_MEDIA_PLAY); return "Sigue la tele."; }
        if (a.equals("next")) { tecla(c, KeyEvent.KEYCODE_MEDIA_NEXT); return "Siguiente."; }
        if (a.equals("prev")) { tecla(c, KeyEvent.KEYCODE_MEDIA_PREVIOUS); return "Anterior."; }
        if (a.equals("salta")) { tecla(c, o.optInt("n") < 0 ? KeyEvent.KEYCODE_MEDIA_REWIND : KeyEvent.KEYCODE_MEDIA_FAST_FORWARD); return "Listo."; }
        if (a.equals("sube") || a.equals("baja")) { for (int i = 0; i < 3; i++) s.adjustStreamVolume(M, a.equals("sube") ? AudioManager.ADJUST_RAISE : AudioManager.ADJUST_LOWER, AudioManager.FLAG_SHOW_UI); return a.equals("sube") ? "Más fuerte." : "Más bajito."; }
        if (a.equals("vol")) { if (s.isVolumeFixed()) throw new Exception("Esta tele solo deja subir y bajar el volumen con su control."); s.setStreamVolume(M, Math.round(max * Math.max(0, Math.min(100, o.optInt("n"))) / 100f), AudioManager.FLAG_SHOW_UI); return "Volumen de la tele al " + o.optInt("n") + "."; }
        if (a.equals("calla") || a.equals("suena")) { if (Build.VERSION.SDK_INT >= 23) s.adjustStreamVolume(M, a.equals("calla") ? AudioManager.ADJUST_MUTE : AudioManager.ADJUST_UNMUTE, AudioManager.FLAG_SHOW_UI); else s.setStreamMute(M, a.equals("calla")); return a.equals("calla") ? "Tele en silencio." : "Ya suena."; }
        if (a.equals("inicio") || a.equals("quita")) { if (!global(AccessibilityService.GLOBAL_ACTION_HOME)) { revisa(c); lanza(c, new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)); } return "Tele en el inicio."; }
        if (a.equals("atras") || a.matches("arriba|abajo|izquierda|derecha|ok")) { boton(c, s, a); return "Listo."; }
        if (a.equals("apaga")) { if (Build.VERSION.SDK_INT < 28 || !global(8)) throw new Exception(Build.VERSION.SDK_INT < 28 ? "Apagarla necesita una tele con Android 9 o más nuevo." : FALTA); return "Apagando la tele."; }
        if (a.equals("prende")) {
            if (luz == null) { luz = ((PowerManager) c.getSystemService(Context.POWER_SERVICE)).newWakeLock(PowerManager.SCREEN_BRIGHT_WAKE_LOCK | PowerManager.ACQUIRE_CAUSES_WAKEUP | PowerManager.ON_AFTER_RELEASE, "skycloude:tele"); luz.setReferenceCounted(false); }
            luz.acquire(15000);
            Tele.prende(c);
            return "Prendiendo la tele.";
        }
        if (a.equals("apps")) return lista(c).toString();
        if (a.equals("cara")) return Tele.cara(c, q, false);
        if (a.equals("hacker")) { boolean v = !Cfg.de(c).getString("cajon_hacker", "").equals("si"); Cfg.de(c).edit().putString("cajon_hacker", v ? "si" : "").apply(); Tele.avisa(c); return v ? "Modo hacker en la tele." : "La tele ya se ve normal."; }
        if (a.equals("texto")) return libre(c, q);
        throw new Exception("La tele no entendió.");
    }

    /** Un boton del control que se tiene en el telefono. */
    private static String boton(Context c, AudioManager s, String k) throws Exception {
        int M = AudioManager.STREAM_MUSIC;
        boolean dir = k.matches("arriba|abajo|izquierda|derecha|ok");
        if (dir || k.equals("atras")) {
            if (Movil.enfrente() && Movil.tecla(k) || Tele.enfrente() && Tele.boton(k)) return "";
            int g = k.equals("arriba") ? 16 : k.equals("abajo") ? 17 : k.equals("izquierda") ? 18 : k.equals("derecha") ? 19 : 20; // desde Android 13
            if (k.equals("atras") ? global(AccessibilityService.GLOBAL_ACTION_BACK) : Build.VERSION.SDK_INT >= 33 ? global(g) : Raton.flecha(k)) return "";
            throw new Exception(Servicio.yo == null ? FALTA : "Aquí no hay nada hacia ese lado.");
        }
        if (k.equals("inicio")) return haz(c, new JSONObject().put("a", "inicio"));
        if (k.equals("apaga")) return haz(c, new JSONObject().put("a", ((PowerManager) c.getSystemService(Context.POWER_SERVICE)).isInteractive() ? "apaga" : "prende"));
        if (k.equals("sube") || k.equals("baja")) { s.adjustStreamVolume(M, k.equals("sube") ? AudioManager.ADJUST_RAISE : AudioManager.ADJUST_LOWER, AudioManager.FLAG_SHOW_UI); return ""; }
        if (k.equals("calla")) { if (Build.VERSION.SDK_INT >= 23) s.adjustStreamVolume(M, AudioManager.ADJUST_TOGGLE_MUTE, AudioManager.FLAG_SHOW_UI); return ""; }
        int t = k.equals("alterna") ? KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE : k.equals("atrasa") ? KeyEvent.KEYCODE_MEDIA_REWIND : k.equals("adelanta") ? KeyEvent.KEYCODE_MEDIA_FAST_FORWARD : k.equals("prev") ? KeyEvent.KEYCODE_MEDIA_PREVIOUS : k.equals("next") ? KeyEvent.KEYCODE_MEDIA_NEXT : 0;
        if (t == 0) throw new Exception("Ese botón no lo tiene esa tele.");
        tecla(c, t);
        return "";
    }

    static final String FALTA = "Eso necesita el permiso de accesibilidad en la tele. Ábreme en la tele y actívalo ahí.";

    /** Lo que dijo la persona frente a la tele, tal cual. */
    static String libre(Context c, String t) throws Exception {
        String n = Nuevo.llano(Llama.limpia(c, t));
        JSONObject o = Casa.accion(n);
        if (!o.optString("a").equals("texto")) return haz(c, o);
        if (Servicio.yo != null) { Servicio.yo.ordenar(t, false); return "Voy."; }
        List<Ordenes.Orden> l = Ordenes.leer(t);
        if (l != null && l.size() == 1 && l.get(0).k.equals("di")) return l.get(0).a;
        if (l != null && l.size() == 1 && l.get(0).k.equals("abre")) return abreApp(c, l.get(0).a);
        if (l != null && l.size() == 1 && l.get(0).k.equals("busca")) return video(c, l.get(0).a, "");
        throw new Exception("Eso necesita el permiso de accesibilidad en la tele. Actívalo y lo intento.");
    }
}
