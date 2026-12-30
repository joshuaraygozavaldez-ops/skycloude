package mx.vuelo.tres;

import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.security.SecureRandom;
import java.security.cert.X509Certificate;
import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLSocket;
import javax.net.ssl.TrustManager;
import javax.net.ssl.X509TrustManager;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** Habla con un Chromecast, o con una tele que lo trae dentro, por la red de la casa: abre apps, pone pausa y cambia el volumen.
 *  Es el mismo camino que usa el boton de transmitir. Cada orden abre la conexion, la cumple y la cierra.
 *  Creado por JOSHUARAY432 (@djjshf46) */
final class Cromo {
    static final String CONEXION = "urn:x-cast:com.google.cast.tp.connection", LATIDO = "urn:x-cast:com.google.cast.tp.heartbeat", RECIBE = "urn:x-cast:com.google.cast.receiver", MEDIA = "urn:x-cast:com.google.cast.media", MDX = "urn:x-cast:com.google.youtube.mdx";
    static final String YOUTUBE = "233637DE", REPRODUCTOR = "CC1AD845";
    /** Las apps que se pueden abrir por su numero. Las demas piden tu cuenta, asi que esas se mandan desde su propia app. */
    private static final String[][] APPS = {{"youtube|you tube|yutub", YOUTUBE}, {"spotify", "CC32E753"}};

    private final Socket s;
    private final DataInputStream e;
    private final OutputStream o;
    private final long fin;
    private int num = (int) (System.currentTimeMillis() % 100000) + 1;
    JSONObject estado = new JSONObject();

    /** Abre la conexion. ms es el tiempo total que se le da a la orden completa. */
    Cromo(String ip, int puerto, long ms) throws IOException {
        fin = System.currentTimeMillis() + ms;
        Socket q = new Socket();
        try {
            q.connect(new InetSocketAddress(ip, puerto), 5000);
            // un Chromecast usa un certificado hecho por el mismo, asi que no hay a quien preguntarle si es bueno: solo se le habla
            // dentro de la red de la casa y nunca se le manda una clave ni nada de la persona
            SSLContext c = SSLContext.getInstance("TLS");
            c.init(null, new TrustManager[] { new X509TrustManager() {
                @Override public void checkClientTrusted(X509Certificate[] l, String t) { }
                @Override public void checkServerTrusted(X509Certificate[] l, String t) { }
                @Override public X509Certificate[] getAcceptedIssuers() { return new X509Certificate[0]; }
            } }, new SecureRandom());
            SSLSocket t = (SSLSocket) c.getSocketFactory().createSocket(q, ip, puerto, true);
            t.setSoTimeout(5000);
            t.startHandshake();
            s = t;
        } catch (java.security.GeneralSecurityException x) { q.close(); throw new IOException("sin TLS"); } catch (IOException x) { q.close(); throw x; }
        e = new DataInputStream(s.getInputStream());
        o = s.getOutputStream();
        manda("receiver-0", CONEXION, "{\"type\":\"CONNECT\"}");
    }

    void cierra() { try { s.close(); } catch (IOException x) { } }

    // ---------- el mensaje: un protobuf chiquito, escrito a mano
    private static void entero(ByteArrayOutputStream b, long n) { while (n > 127) { b.write((int) (n & 127) | 128); n >>>= 7; } b.write((int) n); }

    private static void campo(ByteArrayOutputStream b, int n, String t) throws IOException { byte[] x = t.getBytes("UTF-8"); b.write(n << 3 | 2); entero(b, x.length); b.write(x); }

    static byte[] arma(String de, String a, String tema, String t) throws IOException {
        ByteArrayOutputStream b = new ByteArrayOutputStream();
        b.write(1 << 3); b.write(0);
        campo(b, 2, de); campo(b, 3, a); campo(b, 4, tema);
        b.write(5 << 3); b.write(0);
        campo(b, 6, t);
        return b.toByteArray();
    }

    /** De quien, para quien, tema y texto. */
    static String[] abre(byte[] m) throws IOException {
        String[] r = {"", "", "", ""};
        for (int i = 0; i < m.length; ) {
            int k = m[i++] & 255, n = k >> 3;
            long v = 0;
            for (int j = 0; i < m.length; j += 7) { int q = m[i++] & 255; v |= (long) (q & 127) << j; if (q < 128) break; }
            if ((k & 7) == 0) continue;
            if ((k & 7) != 2 || v < 0 || v > m.length - i) throw new IOException("mensaje raro");
            int c = n == 2 ? 0 : n == 3 ? 1 : n == 4 ? 2 : n == 6 ? 3 : -1;
            if (c >= 0) r[c] = new String(m, i, (int) v, "UTF-8");
            i += (int) v;
        }
        return r;
    }

    private void manda(String a, String tema, String t) throws IOException {
        byte[] m = arma("sender-0", a, tema, t), l = {(byte) (m.length >> 24), (byte) (m.length >> 16), (byte) (m.length >> 8), (byte) m.length}, j = new byte[m.length + 4];
        System.arraycopy(l, 0, j, 0, 4);
        System.arraycopy(m, 0, j, 4, m.length);
        o.write(j);
        o.flush();
    }

    private int pide(String a, String tema, JSONObject q) throws IOException, JSONException { manda(a, tema, q.put("requestId", ++num).toString()); return num; }

    /** Espera una respuesta de esa pregunta (o de ese tipo, si id es 0) y contesta los latidos. */
    private JSONObject espera(int id, String tipo) throws IOException, JSONException {
        while (System.currentTimeMillis() < fin) {
            int n;
            try { n = e.readInt(); } catch (SocketTimeoutException x) { break; }
            if (n < 1 || n > 1 << 20) throw new IOException("mensaje raro");
            byte[] b = new byte[n];
            e.readFully(b);
            String[] m = abre(b);
            JSONObject j;
            try { j = new JSONObject(m[3]); } catch (JSONException x) { continue; }
            String t = j.optString("type");
            if (t.equals("PING")) { manda(m[0], LATIDO, "{\"type\":\"PONG\"}"); continue; }
            if (t.equals("RECEIVER_STATUS")) estado = j.optJSONObject("status") == null ? estado : j.getJSONObject("status");
            if (t.equals("LAUNCH_ERROR") || t.equals("INVALID_REQUEST")) throw new IOException("no la abrió");
            if (id > 0 ? j.optInt("requestId") == id : t.equals(tipo)) return j;
        }
        throw new IOException("no contestó");
    }

    // ---------- ordenes
    JSONObject mira() throws IOException, JSONException { espera(pide("receiver-0", RECIBE, new JSONObject().put("type", "GET_STATUS")), ""); return estado; }

    /** La app que esta puesta, o null. La pantalla de reposo no cuenta. */
    JSONObject app() { JSONArray l = estado.optJSONArray("applications"); JSONObject a = l == null ? null : l.optJSONObject(0); return a == null || a.optBoolean("isIdleScreen") ? null : a; }

    JSONObject lanza(String id) throws IOException, JSONException {
        mira();
        JSONObject a = app();
        if (a == null || !a.optString("appId").equals(id)) {
            pide("receiver-0", RECIBE, new JSONObject().put("type", "LAUNCH").put("appId", id));
            while ((a = app()) == null || !a.optString("appId").equals(id) || a.optString("transportId").isEmpty()) espera(0, "RECEIVER_STATUS");
        }
        return a;
    }

    void volumen(double n) throws IOException, JSONException { espera(pide("receiver-0", RECIBE, new JSONObject().put("type", "SET_VOLUME").put("volume", new JSONObject().put("level", Math.max(0, Math.min(1, n))))), ""); }

    void silencio(boolean si) throws IOException, JSONException { espera(pide("receiver-0", RECIBE, new JSONObject().put("type", "SET_VOLUME").put("volume", new JSONObject().put("muted", si))), ""); }

    double nivel() { JSONObject v = estado.optJSONObject("volume"); return v == null ? .5 : v.optDouble("level", .5); }

    boolean mudo() { JSONObject v = estado.optJSONObject("volume"); return v != null && v.optBoolean("muted"); }

    void quita() throws IOException, JSONException {
        mira();
        JSONObject a = app();
        if (a != null) espera(pide("receiver-0", RECIBE, new JSONObject().put("type", "STOP").put("sessionId", a.optString("sessionId"))), "");
    }

    /** Pausa, sigue, siguiente, anterior o saltar unos segundos en lo que se este viendo. */
    void media(String que, double seg) throws Exception {
        mira();
        JSONObject a = app();
        if (a == null) throw new Exception("La tele no tiene nada puesto.");
        String t = a.optString("transportId");
        manda(t, CONEXION, "{\"type\":\"CONNECT\"}");
        JSONObject r = espera(pide(t, MEDIA, new JSONObject().put("type", "GET_STATUS")), "");
        JSONArray l = r.optJSONArray("status");
        JSONObject m = l == null ? null : l.optJSONObject(0);
        if (m == null) throw new Exception("La tele no tiene nada puesto.");
        JSONObject q = new JSONObject().put("mediaSessionId", m.optInt("mediaSessionId"));
        if (que.equals("salta")) q.put("type", "SEEK").put("currentTime", Math.max(0, m.optDouble("currentTime", 0) + seg));
        else if (que.equals("next") || que.equals("prev")) q.put("type", "QUEUE_UPDATE").put("jump", que.equals("next") ? 1 : -1);
        else if (que.equals("alterna")) q.put("type", m.optString("playerState").equals("PAUSED") ? "PLAY" : "PAUSE");
        else q.put("type", que);
        pide(t, MEDIA, q);
        espera(0, "MEDIA_STATUS");
    }

    /** El numero de pantalla de YouTube, para poder ponerle un video. */
    String pantalla() throws IOException, JSONException {
        String t = lanza(YOUTUBE).optString("transportId");
        manda(t, CONEXION, "{\"type\":\"CONNECT\"}");
        for (int i = 0; ; i++) {
            pide(t, MDX, new JSONObject().put("type", "getMdxSessionStatus"));
            JSONObject r = espera(0, "mdxSessionStatus"), d = r.optJSONObject("data");
            if (d != null && !d.optString("screenId").isEmpty()) return d.getString("screenId");
            if (i > 4) throw new IOException("sin pantalla");
        }
    }

    /** Un archivo o una estacion de radio, con el reproductor de siempre. */
    void pon(String u, String tipo, String nombre, boolean enVivo) throws IOException, JSONException {
        String t = lanza(REPRODUCTOR).optString("transportId");
        manda(t, CONEXION, "{\"type\":\"CONNECT\"}");
        pide(t, MEDIA, new JSONObject().put("type", "LOAD").put("autoplay", true).put("media", new JSONObject().put("contentId", u).put("contentType", tipo).put("streamType", enVivo ? "LIVE" : "BUFFERED").put("metadata", new JSONObject().put("metadataType", 0).put("title", nombre))));
        espera(0, "MEDIA_STATUS");
    }

    /** El numero de una app por su nombre, o null si no se puede abrir asi. */
    static String cual(String n) { for (String[] a : APPS) if (n.matches("(?:" + a[0] + ")")) return a[1]; return null; }
}
