package mx.vuelo.tres;

import android.content.Context;
import android.content.Intent;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.SynchronousQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** Para que la IA edite el video: ve los clips que eligio la persona y arma el edit en la seccion Crear.
 *  Solo toca el edit: no abre archivos ni ve la galeria. Creado por JOSHUARAY432 (@djjshf46) */
final class Director {
    static final String NOMBRE = "editar_video";
    private static final ConcurrentHashMap<Integer, SynchronousQueue<String>> CARTAS = new ConcurrentHashMap<Integer, SynchronousQueue<String>>();
    private static final AtomicInteger CUENTA = new AtomicInteger();

    private Director() {}

    /** La herramienta nueva, junto a las de siempre. */
    static JSONArray lista(JSONArray l) throws JSONException {
        JSONObject p = new JSONObject()
            .put("action", new JSONObject().put("type", "string").put("enum", new JSONArray().put("ver").put("armar").put("guardar")).put("description", "ver: los clips con foto y número, la canción y cómo va el edit; armar: cambia el edit; guardar: hace el video y lo deja en la galería"))
            .put("plan", new JSONObject().put("type", "object").put("additionalProperties", true).put("description", "Solo para armar. Todo es opcional; lo que no pongas se queda igual. "
                + "estilo: golpe, veloz, glitch, giro, phonk, suave o cine, como base. formato: 9:16, 1:1 o 16:9. dura: 4 a 60 segundos. desde: segundo de la canción donde empieza. fuerza: 0.4 a 1.8. "
                + "efectos: objeto que ajusta el estilo; de 0 a 1 salvo que diga otra cosa: punch (acercamiento en cada golpe, 0 a 0.4), flash, tiembla, rgb (colores separados, 0 a 0.03), vel (1 = entra rápido y se frena), lente (desenfoque al cortar, 0 a 0.3), tres (1 = giro 3D al cortar), bw (blanco y negro), sat (0 a 2), cont (0.7 a 1.6), vin (orillas oscuras), mezcla (segundos de fundido, 0 a 1), zoom (acercamiento lento, -0.3 a 0.3), tinte (tono de cine), barras (1 = barras negras), inv (1 = destellos en negativo). "
                + "tomas: lista en orden, cada una {clip: número, golpes: cuántos golpes de la canción dura (0.5 a 16), desde: segundo del video donde empieza, efectos: {…} solo para esa toma}; si no alcanzan para la duración, se repiten. "
                + "textos: lista de hasta 8 {t0, t1, texto} en segundos, cortos. Sin tomas, el estilo corta solo."));
        l.put(new JSONObject().put("name", NOMBRE).put("title", Idioma.v("Editar video")).put("description", "Edita el video que la persona está armando en Skycloude, en la sección Crear, con sus fotos, videos y canción. Úsala cuando pida un edit o cambiarlo, en vez de tocar la pantalla. Primero ver, para mirar los clips; luego armar con un plan que siga la canción: cortes en los golpes, lo más fuerte en el drop y un clip distinto en cada toma. Guarda solo si lo pide. Si no hay clips, dile que los agregue en Crear.")
            .put("inputSchema", new JSONObject().put("type", "object").put("properties", p).put("required", new JSONArray().put("action")))
            .put("annotations", new JSONObject().put("title", Idioma.v("Editar video")).put("readOnlyHint", false).put("destructiveHint", false).put("openWorldHint", false)));
        return l;
    }

    /** null si piden otra herramienta. */
    static JSONArray usa(Piloto p, String que, JSONObject a, boolean propia) throws Exception {
        if (!NOMBRE.equals(que)) return null;
        if (!p.activo) throw new Exception("Skycloude está en tierra. Pídele a la persona que toque «¡Despegar!» y vuelve a intentar.");
        int id = CUENTA.incrementAndGet();
        SynchronousQueue<String> q = new SynchronousQueue<String>();
        CARTAS.put(id, q);
        try {
            Servidor.avisa("director", new JSONObject().put("id", id).put("a", a).toString().replace("\u2028", " ").replace("\u2029", " "));
            String r = q.poll(30, TimeUnit.SECONDS);
            if (r == null) throw new Exception("Skycloude no contestó. Pídele a la persona que abra Skycloude en la sección Crear y vuelve a intentar.");
            JSONObject o = new JSONObject(r);
            if (o.has("mal")) throw new Exception(o.getString("mal"));
            JSONArray l = new JSONArray().put(new JSONObject().put("type", "text").put("text", o.optString("t")));
            if (!o.optString("img").isEmpty()) l.put(new JSONObject().put("type", "image").put("mimeType", "image/jpeg").put("data", o.getString("img")));
            return l;
        } finally { CARTAS.remove(id); }
    }

    static void contesta(String id, String r) {
        SynchronousQueue<String> q = id.matches("\\d{1,9}") ? CARTAS.get(Integer.parseInt(id)) : null;
        if (q != null) try { q.offer(r, 3, TimeUnit.SECONDS); } catch (InterruptedException e) { }
    }

    // ---------- con que IA se hacen las cosas
    /** La clave con la que piensa Skycloude, o "" si la persona eligio su cuenta de Claude: entonces la orden se manda a la app de Claude. */
    static String clave(Context c) { return Cfg.de(c).getBoolean("concuenta", false) ? "" : Cfg.api(c); }

    /** Guarda una clave por cada IA, para poder cambiar de una a otra sin volver a pegarla. */
    static JSONObject elige(Context c, String k, String v) throws JSONException {
        android.content.SharedPreferences p = Cfg.de(c);
        JSONObject r = new JSONObject();
        String ya = p.getString("prov", "claude");
        if (k.equals("borra")) { p.edit().remove("api_" + ya).apply(); return r.put("ok", true); }
        if (k.equals("esfuerzo") && v.matches("medium|high|xhigh|max")) { p.edit().putString("esfuerzo", v).apply(); Principal.avisar(); return r.put("ok", true); }
        if (k.equals("cuenta")) { p.edit().putBoolean("concuenta", true).putBoolean("planear", false).apply(); Principal.avisar(); return r.put("ok", true); }
        if (!k.matches("claude|openai|gemini")) return r.put("ok", false);
        junta(c);
        String api = p.getString("api_" + k, "");
        if (api.isEmpty()) return r.put("ok", false);
        android.content.SharedPreferences.Editor e = p.edit().putBoolean("concuenta", false).putBoolean("planear", false).putString("modelo_" + ya, p.getString("modelo", "")).putString("api", api).putString("prov", k);
        String m = k.equals(ya) ? p.getString("modelo", "") : p.getString("modelo_" + k, "");
        e.putString("modelo", m.isEmpty() || !Motor.cuadra(k, m) ? Motor.base(k) : m).apply();
        Principal.avisar();
        return r.put("ok", true);
    }

    private static void junta(Context c) {
        android.content.SharedPreferences p = Cfg.de(c);
        String a = p.getString("api", ""), k = "api_" + p.getString("prov", "claude");
        if (!a.isEmpty() && !a.equals(p.getString(k, ""))) p.edit().putString(k, a).apply();
    }

    static void estado(Context c, JSONObject cfg) throws JSONException {
        junta(c);
        android.content.SharedPreferences p = Cfg.de(c);
        JSONObject l = new JSONObject();
        for (String k : new String[] { "claude", "openai", "gemini" }) l.put(k, !p.getString("api_" + k, "").isEmpty());
        cfg.put("llaves", l).put("concuenta", p.getBoolean("concuenta", false)).put("esfuerzo", p.getString("esfuerzo", "medium"));
    }

    /** Cuanto piensa Claude con clave. Lo que piensa cuenta en el tope, asi que entre mas esfuerzo, mas espacio. */
    static void esfuerzo(JSONObject a) throws JSONException {
        Servicio y = Servicio.yo;
        String e = y == null ? "medium" : Cfg.de(y).getString("esfuerzo", "medium"), m = a.optString("model");
        if (!m.matches("claude-(?:opus|sonnet|fable)-[5-9].*|claude-haiku-(?:5-[5-9]|[6-9]).*")) return;
        a.put("output_config", new JSONObject().put("effort", e)).put("max_tokens", e.equals("medium") ? 12000 : e.equals("high") ? 20000 : 32000);
    }

    /** Abre la app en la seccion Crear. */
    static void abre(Context c, String que) {
        Nuevo.pidio(que);
        c.startActivity(new Intent(c, Principal.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
    }
}
