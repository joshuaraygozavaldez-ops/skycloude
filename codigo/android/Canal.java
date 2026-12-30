package mx.vuelo.tres;

import android.content.Context;
import android.content.SharedPreferences;
import android.net.nsd.NsdManager;
import android.net.nsd.NsdServiceInfo;
import android.os.Build;
import java.io.BufferedInputStream;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.net.ServerSocket;
import java.net.Socket;
import java.security.KeyPair;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import org.json.JSONException;
import org.json.JSONObject;

/** El lado de la tele: espera ordenes de los telefonos que ya se juntaron con ella, y nada mas. Solo contesta dentro de la casa.
 *  Creado por JOSHUARAY432 (@djjshf46) */
final class Canal implements Runnable {
    static final String TIPO = "_skycloude._tcp";
    private static Canal uno;
    private final Context c;
    private volatile ServerSocket puerta;
    private volatile boolean vivo = true;
    private NsdManager.RegistrationListener anuncio;
    // lo que se esta juntando ahora
    private static volatile String codigo = "", quien = "";
    private static KeyPair mio;
    private static String suya = "";
    private static int fallas;
    private static long hasta;
    private static final Map<String, Long> VEZ = new HashMap<String, Long>();

    private Canal(Context c) { this.c = c.getApplicationContext(); }

    static boolean prendido(Context c) { return !Cfg.de(c).getBoolean("teleno", false); }

    static synchronized void mira(Context c) {
        boolean q = Tele.es(c) && prendido(c);
        if (q && uno == null) { uno = new Canal(c); Thread t = new Thread(uno, "canal"); t.setDaemon(true); t.start(); }
        else if (!q && uno != null) { uno.para(); uno = null; }
    }

    static String nombre(Context c) {
        String n = Cfg.de(c).getString("tele_n", "").trim();
        if (n.isEmpty()) try { n = android.provider.Settings.Global.getString(c.getContentResolver(), "device_name"); } catch (RuntimeException e) { }
        return n == null || n.isEmpty() ? Build.MODEL : n;
    }

    /** El codigo que sale en grande en la tele mientras alguien se junta; vacio si no hay nadie. */
    static String codigo() { return System.currentTimeMillis() < hasta ? codigo : ""; }

    static JSONObject amigos(Context c) { try { return new JSONObject(Cfg.de(c).getString("tele_a", "{}")); } catch (JSONException e) { return new JSONObject(); } }

    static void olvida(Context c, String id) { JSONObject a = amigos(c); a.remove(id); Cfg.de(c).edit().putString("tele_a", id.isEmpty() ? "{}" : a.toString()).apply(); }

    static String ip() {
        try { for (NetworkInterface n : Collections.list(NetworkInterface.getNetworkInterfaces())) if (n.isUp() && !n.isLoopback()) for (InetAddress a : Collections.list(n.getInetAddresses())) if (a.isSiteLocalAddress() && a.getAddress().length == 4) return a.getHostAddress(); } catch (Exception e) { }
        return "";
    }

    private void para() { vivo = false; try { if (puerta != null) puerta.close(); } catch (Exception e) { } calla(); }

    private void anuncia() {
        try {
            NsdServiceInfo s = new NsdServiceInfo();
            s.setServiceName("Skycloude " + Reglas.corta(nombre(c), 40));
            s.setServiceType(TIPO);
            s.setPort(puerta.getLocalPort());
            anuncio = new NsdManager.RegistrationListener() {
                @Override public void onRegistrationFailed(NsdServiceInfo i, int e) { }
                @Override public void onUnregistrationFailed(NsdServiceInfo i, int e) { }
                @Override public void onServiceRegistered(NsdServiceInfo i) { }
                @Override public void onServiceUnregistered(NsdServiceInfo i) { }
            };
            ((NsdManager) c.getSystemService(Context.NSD_SERVICE)).registerService(s, NsdManager.PROTOCOL_DNS_SD, anuncio);
        } catch (RuntimeException e) { anuncio = null; }
    }

    private void calla() { if (anuncio != null) try { ((NsdManager) c.getSystemService(Context.NSD_SERVICE)).unregisterService(anuncio); } catch (RuntimeException e) { } anuncio = null; }

    @Override public void run() {
        while (vivo) {
            try {
                try { puerta = new ServerSocket(Lazo.PUERTO); } catch (java.io.IOException e) { puerta = new ServerSocket(0); }
                anuncia();
                while (vivo) {
                    final Socket s = puerta.accept();
                    if (!Dial.casa(s.getInetAddress().getHostAddress())) { s.close(); continue; }
                    Thread t = new Thread(new Runnable() { @Override public void run() { atiende(s); } }, "canal-uno");
                    t.setDaemon(true);
                    t.start();
                }
            } catch (Exception e) { calla(); try { Thread.sleep(3000); } catch (InterruptedException x) { return; } }
        }
    }

    private void atiende(Socket s) {
        try {
            s.setSoTimeout(6000);
            s.setTcpNoDelay(true);
            java.io.InputStream e = new BufferedInputStream(s.getInputStream());
            while (vivo) { // el control deja la conexion abierta; los demas mandan una cosa y se van
                String l = Lazo.linea(e);
                if (l.isEmpty()) return;
                JSONObject r;
                try { r = contesta(c, new JSONObject(l)); } catch (JSONException x) { r = new JSONObject(); }
                s.getOutputStream().write((r.toString() + "\n").getBytes("UTF-8"));
                s.getOutputStream().flush();
                if (!r.has("c")) return;
                s.setSoTimeout(90000);
            }
        } catch (Exception e) { } finally { try { s.close(); } catch (Exception e) { } }
    }

    static JSONObject contesta(Context c, JSONObject q) throws JSONException {
        String op = q.optString("op"), id = q.optString("id");
        JSONObject r = new JSONObject();
        if (op.equals("hola")) return r.put("ok", true).put("sky", true).put("n", nombre(c)).put("id", miId(c));
        if (!id.matches("[0-9a-f]{16}")) return r.put("ok", false);
        try {
            if (op.equals("une")) {
                synchronized (VEZ) {
                    mio = Lazo.par();
                    suya = q.getString("pub");
                    quien = id;
                    fallas = 0;
                    codigo = String.valueOf(100000 + new java.security.SecureRandom().nextInt(900000));
                    hasta = System.currentTimeMillis() + 120000;
                    Tele.codigo(c);
                    return r.put("ok", true).put("pub", Lazo.b64(mio.getPublic().getEncoded()));
                }
            }
            if (op.equals("codigo")) {
                synchronized (VEZ) {
                    if (mio == null || !quien.equals(id) || codigo().isEmpty()) return r.put("ok", false).put("t", "El código ya venció. Vuelve a elegir tu tele.");
                    byte[] k = Lazo.llave(mio, suya, codigo, suya, Lazo.b64(mio.getPublic().getEncoded()));
                    if (!Lazo.igual(q.optString("pr"), Lazo.b64(Lazo.hmac(k, "telefono")))) {
                        if (++fallas >= 3) { mio = null; hasta = 0; Tele.avisa(c); return r.put("ok", false).put("t", "Tres intentos y no era. Vuelve a elegir tu tele para que salga otro código."); }
                        return r.put("ok", false).put("t", "Ese código no es. Mira la tele otra vez.");
                    }
                    JSONObject a = amigos(c).put(id, new JSONObject().put("k", Lazo.b64(k)).put("n", Reglas.corta(q.optString("como", "Teléfono"), 40)));
                    Cfg.de(c).edit().putString("tele_a", a.toString()).apply();
                    mio = null; hasta = 0;
                    Tele.avisa(c);
                    return r.put("ok", true).put("id", miId(c)).put("n", nombre(c)).put("pr", Lazo.b64(Lazo.hmac(k, "tele")));
                }
            }
            if (op.equals("orden")) {
                JSONObject a = amigos(c).optJSONObject(id);
                if (a == null) return r.put("ok", false).put("t", "Esta tele ya no te conoce. Vuelve a juntarla en Ajustes.").put("olvida", true);
                byte[] k = Lazo.de64(a.getString("k"));
                JSONObject o = Lazo.abre(k, "tele|" + id, q);
                long v = o.getLong("vez");
                synchronized (VEZ) { Long u = VEZ.get(id); if (u == null) u = Cfg.de(c).getLong("tele_v" + id, 0); if (v <= u) return r.put("ok", false).put("t", "Esa orden ya se había hecho."); VEZ.put(id, v); if (!o.optString("a").matches("mueve|rueda")) Cfg.de(c).edit().putLong("tele_v" + id, v).apply(); }
                String t;
                boolean ok = true;
                try { t = Mando.haz(c, o); } catch (Exception e) { ok = false; t = e.getMessage() == null ? "La tele no pudo." : e.getMessage(); }
                return Lazo.cierra(k, "telefono|" + id, new JSONObject().put("ok", ok).put("t", t));
            }
        } catch (JSONException e) { throw e; } catch (Exception e) { return new JSONObject().put("ok", false).put("t", "La tele no entendió."); }
        return r;
    }

    static String miId(Context c) {
        SharedPreferences p = Cfg.de(c);
        String i = p.getString("aparato", "");
        if (i.isEmpty()) { StringBuilder s = new StringBuilder(); for (byte b : Lazo.azar(8)) s.append(String.format(java.util.Locale.ROOT, "%02x", b & 255)); i = s.toString(); p.edit().putString("aparato", i).apply(); }
        return i;
    }
}
