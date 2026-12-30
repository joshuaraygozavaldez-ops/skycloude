package mx.vuelo.tres;

import android.content.Context;
import org.json.JSONObject;

/** El mismo control, para una tele con Skycloude, un Chromecast y las teles que solo dejan YouTube y volumen.
 *  Creado por JOSHUARAY432 (@djjshf46) */
final class Otras {
    private Otras() {}

    static final class Sky extends Linea {
        private final Lazo.Hilo h;
        Sky(Context c, JSONObject t) throws Exception { h = new Lazo.Hilo(t, Canal.miId(c)); }

        private String di(String a, JSONObject o) throws Exception { JSONObject r = h.orden(o.put("a", a), 9000); if (!r.optBoolean("ok")) throw new Exception(r.optString("t", "La tele no pudo.")); return r.optString("t"); }

        @Override void tecla(String k) throws Exception { di("tecla", new JSONObject().put("q", k)); }
        @Override void texto(String t) throws Exception { di("escribe", new JSONObject().put("q", t)); }
        @Override void mueve(int x, int y) throws Exception { di("mueve", new JSONObject().put("x", x).put("y", y)); }
        @Override void clic(int n) throws Exception { di("clic", new JSONObject().put("n", n)); }
        @Override void rueda(int y) throws Exception { di("rueda", new JSONObject().put("n", y)); }
        @Override String app(String q) throws Exception { di("app", new JSONObject().put("q", q)); return q; }
        @Override void video(String id) throws Exception { di("video", new JSONObject().put("v", id)); }
        @Override boolean abierta() { return h.bien; }
        @Override void cierra() { h.cierra(); }
    }

    /** Un Chromecast sin menus: las flechas adelantan y suben el volumen, y OK pausa. */
    static final class Cast extends Linea {
        private final JSONObject t;
        Cast(JSONObject t) { this.t = t; }

        @Override void tecla(String k) throws Exception {
            Cromo x = new Cromo(t.getString("h"), t.optInt("p", 8009), 9000);
            try {
                if (k.equals("arriba") || k.equals("sube")) { x.mira(); x.volumen(x.nivel() + .05); }
                else if (k.equals("abajo") || k.equals("baja")) { x.mira(); x.volumen(x.nivel() - .05); }
                else if (k.equals("derecha") || k.equals("adelanta")) x.media("salta", 30);
                else if (k.equals("izquierda") || k.equals("atrasa")) x.media("salta", -10);
                else if (k.equals("ok") || k.equals("alterna")) x.media("alterna", 0);
                else if (k.equals("pausa")) x.media("PAUSE", 0);
                else if (k.equals("sigue")) x.media("PLAY", 0);
                else if (k.equals("next") || k.equals("prev")) x.media(k, 0);
                else if (k.equals("calla")) { x.mira(); x.silencio(!x.mudo()); }
                else if (k.equals("inicio") || k.equals("atras") || k.equals("apaga")) x.quita();
                else throw new Exception("Un Chromecast no tiene ese botón.");
            } finally { x.cierra(); }
        }
        @Override String app(String q) throws Exception { String[] f = famosa(q); String id = Cromo.cual(f == null ? q : f[0].toLowerCase(java.util.Locale.ROOT)); if (id == null) throw new Exception("Un Chromecast no abre " + q + " desde afuera. Ábrela en tu teléfono y toca el botón de transmitir."); Cromo x = new Cromo(t.getString("h"), t.optInt("p", 8009), 15000); try { x.lanza(id); } finally { x.cierra(); } return f == null ? q : f[0]; }
        @Override void video(String id) throws Exception { Cromo x = new Cromo(t.getString("h"), t.optInt("p", 8009), 20000); try { Tubo.pon(x.pantalla(), id); } finally { x.cierra(); } }
        @Override boolean abierta() { return true; }
        @Override void cierra() { }
    }

    static final class Simple extends Linea {
        private final JSONObject t;
        private boolean mudo;
        Simple(JSONObject t) { this.t = t; }
        @Override void tecla(String k) throws Exception {
            if (k.equals("sube") || k.equals("arriba") || k.equals("baja") || k.equals("abajo")) Dial.volumen(t, Dial.volumen(t) + (k.equals("sube") || k.equals("arriba") ? 3 : -3));
            else if (k.equals("calla")) { Dial.silencio(t, !mudo); mudo = !mudo; }
            else if (k.equals("inicio") || k.equals("atras")) Dial.cierra(t);
            else throw new Exception("Esa tele solo me deja poner YouTube y mover el volumen.");
        }
        @Override String app(String q) throws Exception { String[] f = famosa(q); if (f == null || !f[0].equals("YouTube")) throw new Exception("Esa tele solo me deja poner YouTube y mover el volumen."); Dial.youtube(t, ""); return "YouTube"; }
        @Override void video(String id) throws Exception { Dial.youtube(t, id); }
        @Override boolean abierta() { return true; }
        @Override void cierra() { }
    }
}
