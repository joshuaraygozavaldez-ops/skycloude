package mx.vuelo.tres;

import android.util.Base64;
import java.io.BufferedInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.security.KeyFactory;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.security.spec.ECGenParameterSpec;
import java.security.spec.X509EncodedKeySpec;
import javax.crypto.Cipher;
import javax.crypto.KeyAgreement;
import javax.crypto.Mac;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import org.json.JSONObject;

/** El lazo entre tu telefono y tu tele: se juntan una vez con el codigo que sale en la tele y, desde ahi, todo lo que se dicen va cifrado.
 *  Otra persona en el mismo wifi no puede leerlo, repetirlo ni mandar ordenes. Creado por JOSHUARAY432 (@djjshf46) */
final class Lazo {
    static final int PUERTO = 8799;
    private static final SecureRandom AZ = new SecureRandom();

    private Lazo() {}

    static String b64(byte[] b) { return Base64.encodeToString(b, Base64.NO_WRAP); }

    static byte[] de64(String s) { return Base64.decode(s, Base64.NO_WRAP); }

    static KeyPair par() throws Exception { KeyPairGenerator g = KeyPairGenerator.getInstance("EC"); g.initialize(new ECGenParameterSpec("secp256r1"), AZ); return g.generateKeyPair(); }

    static byte[] azar(int n) { byte[] b = new byte[n]; AZ.nextBytes(b); return b; }

    static byte[] hmac(byte[] k, String t) throws Exception { Mac m = Mac.getInstance("HmacSHA256"); m.init(new SecretKeySpec(k, "HmacSHA256")); return m.doFinal(t.getBytes("UTF-8")); }

    /** La llave que comparten: sale de las dos llaves de un solo uso y del codigo de la tele. Sin el codigo, sale otra. */
    static byte[] llave(KeyPair yo, String otra, String codigo, String telefono, String tele) throws Exception {
        KeyAgreement a = KeyAgreement.getInstance("ECDH");
        a.init(yo.getPrivate());
        a.doPhase(KeyFactory.getInstance("EC").generatePublic(new X509EncodedKeySpec(de64(otra))), true);
        MessageDigest d = MessageDigest.getInstance("SHA-256");
        d.update((telefono + "|" + tele).getBytes("UTF-8"));
        byte[] sec = a.generateSecret(), k = hmac(sec, "skycloude-tele-1|" + codigo + "|" + b64(d.digest())), v = k.clone();
        // con muchas vueltas, probar todos los codigos toma mas de lo que dura el codigo
        Mac m = Mac.getInstance("HmacSHA256");
        m.init(new SecretKeySpec(sec, "HmacSHA256"));
        for (int i = 0; i < 20000; i++) { v = m.doFinal(v); for (int j = 0; j < 32; j++) k[j] ^= v[j]; }
        return k;
    }

    static boolean igual(String a, String b) { try { return MessageDigest.isEqual(a.getBytes("UTF-8"), b.getBytes("UTF-8")); } catch (IOException e) { return false; } }

    static JSONObject cierra(byte[] k, String para, JSONObject o) throws Exception {
        byte[] n = azar(12);
        Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
        c.init(Cipher.ENCRYPT_MODE, new SecretKeySpec(k, "AES"), new GCMParameterSpec(128, n));
        c.updateAAD(para.getBytes("UTF-8"));
        return new JSONObject().put("n", b64(n)).put("c", b64(c.doFinal(o.toString().getBytes("UTF-8"))));
    }

    static JSONObject abre(byte[] k, String para, JSONObject o) throws Exception {
        Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
        c.init(Cipher.DECRYPT_MODE, new SecretKeySpec(k, "AES"), new GCMParameterSpec(128, de64(o.getString("n"))));
        c.updateAAD(para.getBytes("UTF-8"));
        return new JSONObject(new String(c.doFinal(de64(o.getString("c"))), "UTF-8"));
    }

    static String linea(InputStream e) throws IOException {
        ByteArrayOutputStream o = new ByteArrayOutputStream();
        for (int c; (c = e.read()) >= 0 && c != '\n'; ) { if (o.size() > 60000) throw new IOException("muy largo"); o.write(c); }
        return o.toString("UTF-8");
    }

    // ---------- el lado del telefono
    /** Manda una sola cosa y espera la respuesta. */
    static JSONObject pide(String ip, int puerto, JSONObject q, int ms) throws Exception {
        if (!Dial.casa(ip)) throw new IOException("fuera de la casa");
        Socket s = new Socket();
        try {
            s.connect(new InetSocketAddress(ip, puerto), 3500);
            s.setSoTimeout(ms);
            s.getOutputStream().write((q.toString() + "\n").getBytes("UTF-8"));
            s.getOutputStream().flush();
            String r = linea(new BufferedInputStream(s.getInputStream()));
            if (r.isEmpty()) throw new IOException("no contestó");
            return new JSONObject(r);
        } finally { s.close(); }
    }

    private static KeyPair mio;
    private static JSONObject saludo;
    private static String aQuien = "";

    /** Primer paso: la tele enseña un codigo. */
    static void saluda(String ip, int puerto, String yo) throws Exception {
        mio = par();
        saludo = pide(ip, puerto, new JSONObject().put("op", "une").put("id", yo).put("pub", b64(mio.getPublic().getEncoded())), 8000);
        aQuien = ip;
        if (saludo.optString("pub").isEmpty()) throw new Exception(saludo.optString("t", "La tele no contestó."));
    }

    /** Segundo paso: con el codigo que leyo la persona. Devuelve la llave si la tele la acepta. */
    static JSONObject junta(String ip, int puerto, String yo, String como, String codigo) throws Exception {
        if (mio == null || saludo == null || !aQuien.equals(ip)) throw new Exception("Vuelve a elegir tu tele.");
        String mia = b64(mio.getPublic().getEncoded()), suya = saludo.getString("pub");
        byte[] k = llave(mio, suya, codigo.replaceAll("\\D", ""), mia, suya);
        JSONObject r = pide(ip, puerto, new JSONObject().put("op", "codigo").put("id", yo).put("como", como).put("pr", b64(hmac(k, "telefono"))), 8000);
        if (!r.optBoolean("ok")) throw new Exception(r.optString("t", "Ese código no es. Mira la tele otra vez."));
        if (!igual(r.optString("pr"), b64(hmac(k, "tele")))) throw new Exception("La tele no comprobó quién es, así que no la junté.");
        mio = null; saludo = null;
        return new JSONObject().put("k", b64(k)).put("id", r.optString("id")).put("n", r.optString("n"));
    }

    private static long ultima;
    private static synchronized long vez() { return ultima = Math.max(ultima + 1, System.currentTimeMillis()); }

    static JSONObject orden(JSONObject tele, String yo, JSONObject q, int ms) throws Exception {
        Hilo h = new Hilo(tele, yo);
        try { return h.orden(q, ms); } finally { h.cierra(); }
    }

    /** Una conexion que se queda abierta, para el control y el cursor: cada mensaje va cifrado y no se puede repetir. */
    static final class Hilo {
        private final Socket s = new Socket();
        private final InputStream e;
        private final byte[] k;
        private final String yo;
        volatile boolean bien = true;

        Hilo(JSONObject tele, String yo) throws Exception {
            String ip = tele.getString("h");
            if (!Dial.casa(ip)) throw new IOException("fuera de la casa");
            this.yo = yo;
            k = de64(tele.getString("k"));
            try { s.connect(new InetSocketAddress(ip, tele.optInt("p", PUERTO)), 3500); s.setTcpNoDelay(true); e = new BufferedInputStream(s.getInputStream()); } catch (IOException x) { s.close(); throw x; }
        }

        synchronized JSONObject orden(JSONObject q, int ms) throws Exception {
            try {
                s.setSoTimeout(ms);
                s.getOutputStream().write((Lazo.cierra(k, "tele|" + yo, q.put("vez", vez())).put("op", "orden").put("id", yo) + "\n").getBytes("UTF-8"));
                s.getOutputStream().flush();
                String t = linea(e);
                if (t.isEmpty()) throw new IOException("no contestó");
                JSONObject r = new JSONObject(t);
                if (!r.has("c")) throw new Exception(r.optString("t", "La tele no entendió."));
                return Lazo.abre(k, "telefono|" + yo, r);
            } catch (IOException x) { cierra(); throw x; }
        }

        void cierra() { bien = false; try { s.close(); } catch (IOException x) { } }
    }
}
