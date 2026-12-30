package mx.vuelo.tres;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.security.keystore.KeyGenParameterSpec;
import android.util.Base64;
import android.webkit.WebView;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.lang.ref.WeakReference;
import java.net.HttpURLConnection;
import java.net.URL;
import java.security.KeyFactory;
import java.security.KeyStore;
import java.security.Signature;
import java.security.spec.X509EncodedKeySpec;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;
import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** El servidor de Skycloude: el archivo publico que leen todos, el contador de personas y el panel del dueno.
 *  La pantalla pide las cosas por su nombre y las direcciones estan fijas aqui: nada de lo que llegue de internet
 *  puede mandar a la app a otro lado, y la llave del admin nunca pasa por la pantalla despues de guardarla.
 *  Creado por JOSHUARAY432 (@djjshf46) */
final class Servidor {
    static final int CODIGO = 309;
    static final String REPO = "joshuaraygozavaldez-ops/skycloude", ESPACIO = "skycloude.djjshf46";
    static String WEB = "https://joshuaraygozavaldez-ops.github.io/skycloude/", RAW = "https://raw.githubusercontent.com/" + REPO + "/main/", API = "https://api.github.com/repos/" + REPO, CUENTA = "https://abacus.jasoncameron.dev/";
    /** Con esta llave publica se comprueba que una version nueva la hizo quien hace Skycloude. */
    static String PUBLICA = "MFkwEwYHKoZIzj0CAQYIKoZIzj0DAQcDQgAEHrsVBwDrOy7LGY+IWn72JIFFQG4vH4O1vXoX9UM4IBQdzttCcXYNAzazDhcy/sSKJ1zvyCyyYNIpmdsBjr/pfw==";
    static final String CREAR = "https://github.com/settings/personal-access-tokens/new?name=Skycloude+admin&description=Panel+de+admin+de+Skycloude&target_name=joshuaraygozavaldez-ops&expires_in=180&contents=write";
    private static final String[] TIPOS = {"android", "windows", "mac"};
    private static final int TOPE = 3 << 20;

    private static WeakReference<WebView> lista = new WeakReference<WebView>(null);
    private static volatile long turno = -1, desfase;
    private static final Object UNO = new Object();

    private Servidor() {}

    // ---------- lo que pide la pantalla
    static String pide(final Activity a, final WebView w, String s) {
        final JSONObject q = lee(s);
        final String op = q.optString("op");
        JSONObject ya = alMomento(a, op, q);
        if (ya != null) return ya.toString();
        prepara(a, w);
        Thread t = new Thread(new Runnable() {
            @Override public void run() {
                JSONObject r;
                try { r = hace(a, op, q); } catch (Throwable e) { r = new JSONObject(); }
                pon(r, "n", q.optInt("n"));
                if (!r.has("e")) pon(r, "e", 0);
                final String js = "window.oye&&oye('red'," + r.toString().replace("\u2028", " ").replace("\u2029", " ") + ")";
                w.post(new Runnable() { @Override public void run() { try { w.evaluateJavascript(js, null); } catch (RuntimeException e) { } } });
            }
        }, "servidor");
        t.setDaemon(true);
        t.start();
        return "";
    }

    /** Lo que se contesta sin salir a internet; null si hay que esperar. */
    private static JSONObject alMomento(Context a, String op, JSONObject q) {
        SharedPreferences p = Cfg.de(a);
        JSONObject r = new JSONObject();
        boolean ultimo = op.equals("ultimo");
        try { JSONObject x = Nuevo.pide(a, op, q); if (x != null) return x; } catch (JSONException e) { return r; }
        if (op.equals("hay") || ultimo) pon(r, "hay", !llave(a).isEmpty());
        else if (op.equals("crear")) pon(r, "ok", abre(a, CREAR));
        else if (op.equals("contar")) { p.edit().putBoolean("contar", q.optBoolean("v", true)).apply(); pon(r, "ok", true); }
        else return null;
        if (ultimo) { pon(r, "t", p.getString("vivo", "")); pon(r, "f", p.getBoolean("vivo_f", false)); pon(r, "contar", p.getBoolean("contar", true)); }
        return r;
    }

    private static JSONObject lee(String s) { try { return new JSONObject(s); } catch (JSONException e) { return new JSONObject(); } }

    private static void pon(JSONObject o, String k, Object v) { try { o.put(k, v); } catch (JSONException e) { } }

    static JSONObject hace(Context c, String op, JSONObject q) throws Exception {
        JSONObject r = new JSONObject();
        if (op.equals("vivo")) {
            Res x = servidor("vivo.json", q.optBoolean("fresco"));
            if (x.fecha > 0) desfase = Math.abs(x.fecha - System.currentTimeMillis()) > 90000 ? x.fecha - System.currentTimeMillis() : 0;
            if (x.e == 200) {
                JSONObject o = new JSONObject(x.t), v = o.optJSONObject("version");
                boolean f = v != null && firma(v);
                Cfg.de(c).edit().putString("vivo", x.t).putBoolean("vivo_f", f).apply();
                r.put("t", x.t).put("f", f);
            }
            return r.put("e", x.e).put("d", x.fecha);
        }
        if (op.equals("voz")) return r.put("dato", Voces.graba(c, q.optString("v")));
        if (op.equals("llamatarda")) return Llama.tarda(c, q.optString("k"));
        if (op.equals("teletarda")) { try { return Casa.pide(c, q.optString("k"), q.optString("v")); } catch (Exception e) { return r.put("ok", false).put("t", e.getMessage() == null ? "No pude con esa tele." : e.getMessage()); } }
        if (op.equals("piensa")) return Voces.piensa(c, q.optString("v"));
        if (op.equals("pais")) return Viaje.pais(c);
        if (op.equals("late")) { late(c); return r.put("e", 200); }
        if (op.equals("cuenta")) {
            String k = q.optString("k");
            if (!k.matches("[a-z0-9-]{3,40}")) return r;
            Res x = trae(CUENTA + "get/" + ESPACIO + "/" + k);
            if (x.e == 200) r.put("v", new JSONObject(x.t).getLong("value"));
            return r.put("e", x.e);
        }
        if (op.equals("gh")) {
            String m = q.optString("m"), u = q.optString("r"), k = llave(c);
            if (k.isEmpty()) return r.put("e", 401);
            if (!m.matches("GET|PUT|POST|DELETE") || !ruta(u)) return r.put("e", 400);
            JSONObject b = q.optJSONObject("b");
            Res x = http(m, API + (u.isEmpty() ? "" : "/" + u), b == null ? null : b.toString().getBytes("UTF-8"), k);
            return r.put("e", x.e).put("t", x.t);
        }
        if (op.equals("llave")) return guarda(c, q.optString("v").trim()) ? r.put("ok", true) : r.put("ok", false).put("t", "Este teléfono no pudo guardarla cifrada.");
        if (op.equals("pregunta")) { // la historia de una cancion: solo a Wikipedia y a MusicBrainz
            String u = q.optString("k");
            if (!u.matches("https://(?:(?:es|en)\\.wikipedia\\.org/w/api\\.php|musicbrainz\\.org/ws/2/(?:recording|release-group|release/[0-9a-f-]{36}))\\?[\\w.~%+&=*-]{1,1500}")) return r.put("e", 400);
            Res x = http("GET", u, null, null);
            return r.put("e", x.e).put("t", x.t);
        }
        if (op.equals("portada")) { // la imagen del disco, de Cover Art Archive
            String k = q.optString("k");
            if (!k.matches("release(?:-group)?/[0-9a-f-]{36}")) return r.put("e", 400);
            Res x = http("GET", "https://coverartarchive.org/" + k + "/front-500", null, null);
            boolean b = x.e == 200 && x.tipo.matches("image/(?:jpeg|png|webp)") && x.crudo.length < TOPE;
            return r.put("e", x.e).put("dato", b ? "data:" + x.tipo + ";base64," + Base64.encodeToString(x.crudo, Base64.NO_WRAP) : "");
        }
        if (op.equals("versiones")) {
            JSONArray l = new JSONArray();
            for (JSONObject v : versiones()) l.put(new JSONObject().put("c", v.getInt("c")).put("v", v.getString("v")).put("es", v.optString("es")).put("en", v.optString("en")));
            return r.put("e", 200).put("l", l);
        }
        if (op.equals("baja") && q.optString("de").equals("otra")) { // una que eligio la persona, por su numero
            for (JSONObject v : versiones()) if (String.valueOf(v.getInt("c")).equals(q.optString("k"))) return r.put("ok", abre(c, WEB + "descargas/" + v.getJSONObject("archivos").getJSONArray("android").getString(0)));
            return r.put("ok", false).put("t", "Esa versión ya no está.");
        }
        if (op.equals("baja")) {
            boolean suelta = q.optString("de").equals("lista");
            Res x = servidor(suelta ? "lista.json" : "vivo.json", true);
            if (x.e != 200) return r.put("ok", false);
            JSONObject o = new JSONObject(x.t), v = suelta ? o : o.optJSONObject("version");
            // solo se ofrece lo que trae la firma de quien hace Skycloude; Android ademas revisa la suya al instalar
            if (v == null || !firma(v)) return r.put("ok", false).put("t", "Esa versión no trae la firma de Skycloude, así que no la abrí.");
            return r.put("ok", abre(c, x.base + "descargas/" + v.getJSONObject("archivos").getJSONArray("android").getString(0)));
        }
        return r;
    }

    /** Las que se pueden elegir, de la mas nueva a la mas vieja: solo las firmadas y las que ya se soltaron para todos. */
    private static List<JSONObject> versiones() throws JSONException {
        List<JSONObject> l = new ArrayList<JSONObject>();
        Res x = servidor("vivo.json", true);
        JSONObject ya = x.e == 200 ? new JSONObject(x.t).optJSONObject("version") : null;
        if (ya == null || !firma(ya)) return l;
        x = servidor("versiones.json", true);
        return junta(ya, x.e == 200 ? x.t : "[]");
    }

    static List<JSONObject> junta(JSONObject ya, String historial) throws JSONException {
        List<JSONObject> l = new ArrayList<JSONObject>();
        l.add(ya);
        JSONArray a;
        try { a = new JSONArray(historial); } catch (JSONException e) { return l; }
        for (int i = 0; i < a.length(); i++) {
            JSONObject v = a.optJSONObject(i);
            int c = v == null ? 0 : v.optInt("c");
            if (c >= ya.getInt("c") || c < 1 || !firma(v)) continue;
            int j = l.size();
            while (j > 0 && l.get(j - 1).getInt("c") < c) j--;
            if (l.get(j - 1).getInt("c") != c) l.add(j, v);
        }
        return l;
    }

    /** Lo unico que el panel puede tocar de GitHub: la carpeta servidor, y preguntar por el repositorio. */
    static boolean ruta(String u) { return u.isEmpty() || u.equals("git/blobs") || !u.contains("..") && u.matches("contents/servidor/[\\w./-]{1,90}(\\?ref=main)?"); }

    private static boolean abre(Context c, String u) {
        try { c.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(u)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); return true; } catch (RuntimeException e) { return false; }
    }

    /** Le avisa algo a la pantalla de la app, si esta abierta. dato ya va en JSON. */
    static void avisa(String k, String dato) {
        final WebView w = lista.get();
        final String js = "window.oye&&oye('" + k + "'," + dato + ")";
        if (w != null) w.post(new Runnable() { @Override public void run() { try { w.evaluateJavascript(js, null); } catch (RuntimeException e) { } } });
    }

    /** Para poder elegir una foto desde el panel. */
    private static void prepara(final Activity a, final WebView w) {
        if (lista.get() == w) return;
        lista = new WeakReference<WebView>(w);
        w.post(new Runnable() { @Override public void run() { try { w.setWebChromeClient(new Fotos(a)); } catch (RuntimeException e) { } } });
    }

    // ---------- el contador: suma uno por aparato, sin mandar nada mas
    /** Se llama cada vez que Skycloude hace algo, aunque la pantalla de la app este cerrada. */
    static void vuela(final Context c) {
        long t = (System.currentTimeMillis() + desfase) / 600000;
        if (t == turno) return;
        turno = t;
        Thread h = new Thread(new Runnable() { @Override public void run() { try { late(c); } catch (Throwable e) { } } }, "contador");
        h.setDaemon(true);
        h.start();
    }

    static String dia(long ms) {
        SimpleDateFormat f = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
        f.setTimeZone(TimeZone.getTimeZone("UTC"));
        return f.format(new Date(ms - 28800000L));
    }

    static void late(Context c) {
        synchronized (UNO) {
            SharedPreferences p = Cfg.de(c);
            if (!p.getBoolean("contar", true)) return;
            long ya = System.currentTimeMillis() + desfase, t = ya / 600000;
            String d = dia(ya);
            turno = t;
            if (p.getLong("uso_t", -1) != t && suma("a-" + t)) p.edit().putLong("uso_t", t).apply();
            if (!p.getString("uso_d", "").equals(d) && suma("d-" + d)) p.edit().putString("uso_d", d).apply();
            if (!p.getBoolean("uso_p", false) && suma("total")) { p.edit().putBoolean("uso_p", true).apply(); suma("total-android"); }
        }
    }

    private static boolean suma(String k) {
        try { return trae(CUENTA + "hit/" + ESPACIO + "/" + k).e == 200; } catch (IOException e) { return false; }
    }

    // ---------- la firma de las versiones
    static boolean firma(JSONObject v) {
        try {
            JSONObject a = v.getJSONObject("archivos");
            StringBuilder s = new StringBuilder("skycloude|").append(v.getInt("c")).append('|').append(v.getString("v"));
            for (String k : TIPOS) {
                JSONArray q = a.getJSONArray(k);
                if (!q.getString(0).matches("Skycloude-[\\d.]+-(Android\\.apk|Windows\\.zip|Mac\\.zip)") || !q.getString(1).matches("[0-9a-f]{64}")) return false;
                s.append('|').append(q.getString(0)).append('|').append(q.getString(1));
            }
            Signature f = Signature.getInstance("SHA256withECDSA");
            f.initVerify(KeyFactory.getInstance("EC").generatePublic(new X509EncodedKeySpec(Base64.decode(PUBLICA, 0))));
            f.update(s.toString().getBytes("UTF-8"));
            return f.verify(Base64.decode(v.getString("firma"), 0));
        } catch (Exception e) { return false; }
    }

    // ---------- la llave del admin, cifrada con el almacen seguro del telefono
    private static SecretKey secreta() throws Exception {
        KeyStore k = KeyStore.getInstance("AndroidKeyStore");
        k.load(null);
        SecretKey s = (SecretKey) k.getKey("skycloude_admin", null);
        if (s != null) return s;
        KeyGenerator g = KeyGenerator.getInstance("AES", "AndroidKeyStore");
        g.init(new KeyGenParameterSpec.Builder("skycloude_admin", 3).setBlockModes("GCM").setEncryptionPaddings("NoPadding").build());
        return g.generateKey();
    }

    static boolean guarda(Context c, String v) {
        SharedPreferences.Editor e = Cfg.de(c).edit();
        if (v.isEmpty()) { e.remove("admin").apply(); return true; }
        if (!v.matches("github_pat_\\w{40,300}|ghp_[A-Za-z0-9]{30,300}")) return false;
        try {
            Cipher x = Cipher.getInstance("AES/GCM/NoPadding");
            x.init(Cipher.ENCRYPT_MODE, secreta());
            byte[] b = x.doFinal(v.getBytes("UTF-8"));
            e.putString("admin", Base64.encodeToString(x.getIV(), Base64.NO_WRAP) + ":" + Base64.encodeToString(b, Base64.NO_WRAP)).apply();
            return true;
        } catch (Exception f) { return false; }
    }

    static String llave(Context c) {
        String v = Cfg.de(c).getString("admin", "");
        int i = v.indexOf(':');
        if (i < 1) return "";
        try {
            Cipher x = Cipher.getInstance("AES/GCM/NoPadding");
            x.init(Cipher.DECRYPT_MODE, secreta(), new GCMParameterSpec(128, Base64.decode(v.substring(0, i), Base64.NO_WRAP)));
            return new String(x.doFinal(Base64.decode(v.substring(i + 1), Base64.NO_WRAP)), "UTF-8");
        } catch (Exception e) { return ""; }
    }

    // ---------- internet
    static final class Res { int e; String t = "", base = "", tipo = ""; byte[] crudo = {}; long fecha; }

    /** Primero la pagina y, si no contesta, directo del repositorio. */
    private static Res servidor(String n, boolean fresco) {
        String u = "servidor/" + n + "?t=" + System.currentTimeMillis() / (fresco ? 4000 : 60000);
        Res a = intenta(WEB, u);
        if (a.e == 200) return a;
        Res b = intenta(RAW, u);
        return b.e == 200 ? b : a;
    }

    private static Res intenta(String base, String u) {
        Res r;
        try { r = trae(base + u); } catch (IOException e) { r = new Res(); }
        r.base = base;
        return r;
    }

    static Res trae(String u) throws IOException { return http("GET", u, null, null); }

    static Res http(String m, String u, byte[] cuerpo, String k) throws IOException {
        HttpURLConnection h = (HttpURLConnection) new URL(u).openConnection();
        IOException mal = null;
        Res r = null;
        try { r = manda(h, m, cuerpo, k); } catch (IOException e) { mal = e; }
        h.disconnect();
        if (mal != null) throw mal;
        return r;
    }

    private static Res manda(HttpURLConnection h, String m, byte[] cuerpo, String k) throws IOException {
        h.setConnectTimeout(12000);
        h.setReadTimeout(30000);
        h.setUseCaches(false);
        h.setRequestMethod(m);
        h.setRequestProperty("User-Agent", "Skycloude/3.5.1.2 ( " + WEB + " )"); // MusicBrainz pide decir quien pregunta
        if (k != null) {
            h.setInstanceFollowRedirects(false); // la llave no viaja a ninguna otra direccion
            h.setRequestProperty("Authorization", "Bearer " + k);
            h.setRequestProperty("Accept", "application/vnd.github+json");
            h.setRequestProperty("X-GitHub-Api-Version", "2022-11-28");
        }
        if (cuerpo != null) {
            h.setDoOutput(true);
            h.setRequestProperty("Content-Type", "application/json");
            OutputStream o = h.getOutputStream();
            o.write(cuerpo);
            o.close();
        }
        Res r = new Res();
        r.e = h.getResponseCode();
        r.fecha = h.getDate();
        InputStream s = r.e < 400 ? h.getInputStream() : h.getErrorStream();
        if (s != null) {
            ByteArrayOutputStream o = new ByteArrayOutputStream();
            byte[] b = new byte[8192];
            for (int n; (n = s.read(b)) > 0 && o.size() < TOPE; ) o.write(b, 0, n);
            String q = h.getContentType();
            r.tipo = q == null ? "" : q.split(";")[0].trim();
            if (r.tipo.startsWith("image/")) r.crudo = o.toByteArray(); else r.t = o.toString("UTF-8");
        }
        return r;
    }
}
