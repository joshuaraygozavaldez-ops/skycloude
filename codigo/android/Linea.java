package mx.vuelo.tres;

import android.content.Context;
import java.io.IOException;
import org.json.JSONObject;

/** Un control remoto conectado a una tele. Se queda abierto mientras lo usas, para que cada boton llegue al instante, y se cierra solo.
 *  Teclas: arriba abajo izquierda derecha ok atras inicio menu apaga sube baja calla alterna atrasa adelanta prev next canalmas canalmenos entrada.
 *  Creado por JOSHUARAY432 (@djjshf46) */
abstract class Linea {
    private static Linea viva;
    private static String deQuien = "";
    private static long uso;
    private static Thread vigila;

    /** Presiona un boton. Exception si esa tele no lo tiene; IOException si se corto. */
    abstract void tecla(String k) throws Exception;
    abstract boolean abierta();
    abstract void cierra();
    void texto(String t) throws Exception { throw new Exception("En esa tele no puedo escribir."); }
    /** Abre una app por su nombre y devuelve como se llama. */
    String app(String q) throws Exception { throw new Exception("En esa tele no puedo abrir apps."); }
    void video(String id) throws Exception { throw new Exception("En esa tele no puedo poner videos."); }

    /** El cursor: moverlo, hacer clic (1), doble clic (2) o dejar presionado (0), y bajar la pagina. */
    void mueve(int x, int y) throws Exception { throw new Exception(SIN); }
    void clic(int n) throws Exception { throw new Exception(SIN); }
    void rueda(int y) throws Exception { throw new Exception(SIN); }
    static final String SIN = "Esa tele no tiene cursor. Usa las flechas.";

    static boolean conoce(String t) { return t.equals("gtv") || t.equals("samsung") || t.equals("lg") || t.equals("roku"); }

    /** Las mas pedidas y como se llaman en cada tele: nombre, paquete de Google TV, y numeros de Samsung. */
    static final String[][] FAMOSAS = {
        {"YouTube", "you ?tube|yutub", "com.google.android.youtube.tv", "111299001912"}, {"Netflix", "netflix", "com.netflix.ninja", "3201907018807,11101200001"}, {"Disney+", "disney.*", "com.disney.disneyplus", "3201901017640"},
        {"Prime Video", "(?:amazon )?prime.*", "com.amazon.amazonvideo.livingroom", "3201910019365,3201512006785"}, {"Spotify", "spotify", "com.spotify.tv.android", "3201606009684"}, {"Max", "(?:hbo ?)?max|hbo", "com.wbd.stream", ""}, {"ViX", "vix.*", "com.univision.prendetv", ""},
        {"Pluto TV", "pluto.*", "tv.pluto.android", ""}, {"Twitch", "twitch", "tv.twitch.android.app", ""}, {"Plex", "plex", "com.plexapp.android", ""}, {"Crunchyroll", "crunchyroll", "com.crunchyroll.crunchyroid", ""}, {"Tubi", "tubi", "com.tubitv", ""}};

    static String[] famosa(String q) { String n = Reglas.norm(q).replaceAll("[^a-z0-9 ]", " ").replaceAll("\\s+", " ").trim(); for (String[] f : FAMOSAS) if (n.matches(f[1])) return f; return null; }

    private static Linea abre(Context c, JSONObject t) throws Exception {
        String k = t.getString("t");
        if (k.equals("gtv")) return new Gtv(t, Casa.credencial(c));
        if (k.equals("samsung")) return new Marcas.Samsung(t, 5000);
        if (k.equals("lg")) return new Marcas.Lg(t, 5000);
        if (k.equals("roku")) return new Marcas.Roku(t);
        if (k.equals("sky")) return new Otras.Sky(c, t);
        if (k.equals("cast")) return new Otras.Cast(t);
        return new Otras.Simple(t);
    }

    static synchronized Linea de(Context c, JSONObject t) throws Exception {
        String id = t.optString("id") + "@" + t.optString("h");
        uso = System.currentTimeMillis();
        if (viva != null && deQuien.equals(id) && viva.abierta()) return viva;
        suelta();
        String antes = t.toString();
        viva = abre(c, t);
        if (!antes.equals(t.toString())) Casa.actualiza(c, t); // la tele dio una llave nueva
        deQuien = id;
        if (vigila == null || !vigila.isAlive()) {
            vigila = new Thread(new Runnable() { @Override public void run() {
                try { while (true) { Thread.sleep(5000); synchronized (Linea.class) { if (viva == null) return; if (System.currentTimeMillis() - uso > 60000 || !viva.abierta()) { suelta(); return; } } } } catch (InterruptedException e) { }
            } }, "control");
            vigila.setDaemon(true);
            vigila.start();
        }
        return viva;
    }

    static synchronized void suelta() { if (viva != null) viva.cierra(); viva = null; deQuien = ""; }

    interface Que<T> { T con(Linea l) throws Exception; }

    /** Hace algo con la tele; si la conexion se habia cortado, la abre otra vez una sola vez. */
    static synchronized <T> T usa(Context c, JSONObject t, Que<T> q) throws Exception {
        for (int i = 0; ; i++) {
            Linea l = de(c, t);
            try { return q.con(l); } catch (IOException e) { suelta(); if (i > 0) throw e; }
        }
    }

    // ---------- el cursor va por su lado: los movimientos se juntan para que no se atrasen
    private static int mx, my, rue;
    private static Thread mano;

    static void desliza(final Context c, final JSONObject t, int x, int y, int r) {
        synchronized (Otras.class) {
            mx += x; my += y; rue += r;
            if (mano != null && mano.isAlive()) return;
            mano = new Thread(new Runnable() { @Override public void run() {
                for (int nada = 0; nada < 40; ) {
                    final int a, b, d;
                    synchronized (Otras.class) { a = mx; b = my; d = rue; mx = my = rue = 0; if (a == 0 && b == 0 && d == 0 && ++nada >= 40) { mano = null; return; } }
                    if (a != 0 || b != 0 || d != 0) {
                        nada = 0;
                        try { usa(c, t, new Que<Object>() { @Override public Object con(Linea l) throws Exception { if (a != 0 || b != 0) l.mueve(a, b); if (d != 0) l.rueda(d); return null; } }); } catch (Exception e) { synchronized (Otras.class) { mano = null; } return; }
                    }
                    try { Thread.sleep(16); } catch (InterruptedException e) { return; }
                }
            } }, "cursor");
            mano.setDaemon(true);
            mano.start();
        }
    }
}
