package mx.vuelo.tres;

import android.content.Context;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** Rutinas: un nombre que hace muchas ordenes. Las escribe la persona y se guardan solo en su telefono. */
final class Rutinas {
    static final int MAX = 30, PASOS = 12, LETRAS = 300;
    private static final Pattern MODO = Pattern.compile("(?:(?:activa|activame|inicia|empieza|corre|haz|pon|ponme|start|run|activate|begin|turn on|abre) )?(?:el |la |mi |mis |my |the )?(?:modo|rutina|routine|mode) (?:de |del )?(.+)");
    private static final Pattern MODO_I = Pattern.compile("(?:(?:start|run|activate|begin|turn on|abre) )?(?:my |the )?(.+) (?:mode|routine)");
    private static final Pattern CORRE = Pattern.compile("(?:activa|empieza|corre|run|activate) (?:el |la |mi |my |the )?(.+)");
    private static final Object UNO = new Object();

    private Rutinas() {}

    static JSONArray lista(Context c) {
        try { return new JSONArray(Cfg.de(c).getString("rutinas", "[]")); } catch (JSONException e) { return new JSONArray(); }
    }

    private static boolean guarda(Context c, List<JSONObject> l) {
        JSONArray a = new JSONArray();
        for (JSONObject o : l) a.put(o);
        return Cfg.de(c).edit().putString("rutinas", a.toString()).commit();
    }

    private static List<JSONObject> todas(Context c) {
        JSONArray a = lista(c);
        List<JSONObject> l = new ArrayList<JSONObject>();
        for (int i = 0; i < a.length(); i++) if (a.optJSONObject(i) != null) l.add(a.optJSONObject(i));
        return l;
    }

    /** Lo que distingue a una rutina: «Modo estudio», «activa el modo estudio» y «study mode» sin lo de siempre. */
    static String apodo(String llano) {
        Matcher m = MODO.matcher(llano);
        if (m.matches()) return m.group(1);
        m = MODO_I.matcher(llano);
        return m.matches() ? m.group(1) : llano;
    }

    static JSONObject busca(Context c, String orden) {
        String n = Nuevo.llano(orden);
        if (n.isEmpty()) return null;
        List<String> q = new ArrayList<String>();
        q.add(n);
        q.add(apodo(n));
        Matcher m = CORRE.matcher(n);
        if (m.matches()) { q.add(m.group(1)); q.add(apodo(m.group(1))); }
        for (JSONObject r : todas(c)) {
            String s = Nuevo.llano(r.optString("nombre"));
            if (q.contains(s) || q.contains(apodo(s))) return r;
        }
        return null;
    }

    /** Guarda una nueva, o cambia la que se llamaba viejo. Devuelve "" si todo salio bien, o que le falta. */
    static String pon(Context c, String viejo, String nombre, JSONArray pasos) throws JSONException {
        nombre = Reglas.corta(Nuevo.visible(nombre), 40);
        if (Nuevo.llano(nombre).isEmpty()) return "Ponle un nombre a la rutina.";
        JSONArray p = new JSONArray();
        for (int i = 0; pasos != null && i < pasos.length(); i++) {
            JSONObject o = pasos.optJSONObject(i);
            String t = o == null ? "" : o.optString("t").trim();
            if (t.isEmpty()) continue;
            if (t.length() > LETRAS) return "Un paso puede tener hasta " + LETRAS + " letras.";
            p.put(new JSONObject().put("t", t));
        }
        if (p.length() == 0) return "Escribe por lo menos una orden.";
        if (p.length() > PASOS) return "Una rutina puede tener hasta " + PASOS + " órdenes.";
        synchronized (UNO) {
            List<JSONObject> l = todas(c);
            int lugar = -1;
            for (int i = 0; i < l.size(); i++) {
                String s = l.get(i).optString("nombre");
                if (!viejo.isEmpty() && s.equals(viejo)) lugar = i;
                else if (apodo(Nuevo.llano(s)).equals(apodo(Nuevo.llano(nombre)))) return "Ya tienes una rutina con ese nombre.";
            }
            JSONObject r = new JSONObject().put("nombre", nombre).put("pasos", p);
            if (lugar >= 0) l.set(lugar, r);
            else if (l.size() >= MAX) return "Puedes tener hasta " + MAX + " rutinas.";
            else l.add(r);
            return guarda(c, l) ? "" : "No pude guardar tus rutinas en este teléfono.";
        }
    }

    static boolean borra(Context c, String nombre) {
        synchronized (UNO) {
            List<JSONObject> l = todas(c);
            for (int i = 0; i < l.size(); i++) if (l.get(i).optString("nombre").equals(nombre)) { l.remove(i); return guarda(c, l); }
            return false;
        }
    }
}
