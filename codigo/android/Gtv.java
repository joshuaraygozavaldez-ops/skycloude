package mx.vuelo.tres;

import java.io.ByteArrayOutputStream;
import java.io.EOFException;
import java.io.IOException;
import java.io.InputStream;
import java.math.BigInteger;
import java.security.MessageDigest;
import java.security.interfaces.RSAPublicKey;
import java.util.ArrayList;
import java.util.List;
import javax.net.ssl.SSLSocket;
import org.json.JSONObject;

/** El control de Google TV y Android TV, el mismo que usa la app Google Home: la tele ya lo trae y no hay que instalarle nada.
 *  Se juntan una vez con el codigo de 6 letras y numeros que sale en la tele. Creado por JOSHUARAY432 (@djjshf46) */
final class Gtv extends Linea {
    static int JUNTAR = 6467; // el del control es el que se anuncia, casi siempre 6466

    // ---------- mensajes: protobuf escrito a mano
    static void entero(ByteArrayOutputStream b, long n) { while ((n & ~127L) != 0) { b.write((int) (n & 127) | 128); n >>>= 7; } b.write((int) n); }
    static byte[] num(int c, long v) { ByteArrayOutputStream b = new ByteArrayOutputStream(); entero(b, c << 3); entero(b, v); return b.toByteArray(); }
    static byte[] bits(int c, byte[]... p) throws IOException { ByteArrayOutputStream d = new ByteArrayOutputStream(), b = new ByteArrayOutputStream(); for (byte[] x : p) d.write(x); entero(b, c << 3 | 2); entero(b, d.size()); b.write(d.toByteArray()); return b.toByteArray(); }
    static byte[] txt(int c, String t) throws IOException { return bits(c, t.getBytes("UTF-8")); }

    /** Los campos de un mensaje: numero, y su valor como Long o byte[]. */
    static List<Object[]> lee(byte[] m) throws IOException {
        List<Object[]> l = new ArrayList<Object[]>();
        int[] i = {0};
        while (i[0] < m.length) {
            long k = var(m, i);
            int c = (int) (k >> 3), w = (int) (k & 7);
            if (w == 0) l.add(new Object[] { c, var(m, i) });
            else if (w == 2) { long n = var(m, i); if (n < 0 || n > m.length - i[0]) throw new IOException("mensaje raro"); byte[] b = new byte[(int) n]; System.arraycopy(m, i[0], b, 0, b.length); i[0] += b.length; l.add(new Object[] { c, b }); }
            else if (w == 5) i[0] += 4; else if (w == 1) i[0] += 8; else throw new IOException("mensaje raro");
        }
        return l;
    }
    private static long var(byte[] m, int[] i) throws IOException { long v = 0; for (int j = 0; j < 64; j += 7) { if (i[0] >= m.length) throw new IOException("mensaje raro"); int q = m[i[0]++]; v |= (long) (q & 127) << j; if (q >= 0) return v; } throw new IOException("mensaje raro"); }
    static byte[] sub(List<Object[]> l, int c) { for (Object[] o : l) if ((Integer) o[0] == c && o[1] instanceof byte[]) return (byte[]) o[1]; return null; }
    static long nu(List<Object[]> l, int c) { for (Object[] o : l) if ((Integer) o[0] == c && o[1] instanceof Long) return (Long) o[1]; return 0; }

    private static byte[] recibe(InputStream e) throws IOException {
        long n = 0;
        for (int j = 0; ; j += 7) { int q = e.read(); if (q < 0) throw new EOFException(); n |= (long) (q & 127) << j; if (q < 128) break; if (j > 28) throw new IOException("mensaje raro"); }
        if (n > 1 << 20) throw new IOException("mensaje raro");
        byte[] b = new byte[(int) n];
        for (int i = 0; i < b.length; ) { int q = e.read(b, i, b.length - i); if (q < 0) throw new EOFException(); i += q; }
        return b;
    }
    private static void envia(SSLSocket s, byte[] m) throws IOException { ByteArrayOutputStream b = new ByteArrayOutputStream(); entero(b, m.length); b.write(m); synchronized (s) { s.getOutputStream().write(b.toByteArray()); s.getOutputStream().flush(); } }

    // ---------- juntarse
    /** La tele esta mostrando su codigo; con el se termina. */
    static final class Junta {
        private final SSLSocket s;
        private final JSONObject yo;
        final long nace = System.currentTimeMillis();

        Junta(String ip, JSONObject yo, String nombre) throws Exception {
            this.yo = yo;
            s = Tls.abre(ip, JUNTAR, yo, "", 12000);
            try {
                pide(bits(10, txt(1, "atvremote"), txt(2, nombre)), 11);
                pide(bits(20, bits(1, num(1, 3), num(2, 6)), num(3, 1)), 20); // codigo de 6, en hexadecimal; el telefono es el que lo escribe
                pide(bits(30, bits(1, num(1, 3), num(2, 6)), num(2, 1)), 31);
            } catch (Exception e) { cierra(); throw e; }
        }

        private List<Object[]> pide(byte[] m, int espera) throws Exception {
            ByteArrayOutputStream b = new ByteArrayOutputStream();
            b.write(num(1, 2)); b.write(num(2, 200)); b.write(m);
            envia(s, b.toByteArray());
            List<Object[]> r = lee(recibe(s.getInputStream()));
            if (nu(r, 2) != 200) throw new Exception(nu(r, 2) == 402 ? "Ese no es el código. Vuelve a elegir tu tele para que salga otro." : "La tele no quiso juntarse. Vuelve a intentarlo.");
            if (sub(r, espera) == null) throw new IOException("contestó otra cosa");
            return r;
        }

        private static byte[] pelon(BigInteger n) { byte[] b = n.toByteArray(); if (b[0] != 0 || b.length == 1) return b; byte[] r = new byte[b.length - 1]; System.arraycopy(b, 1, r, 0, r.length); return r; }

        /** Devuelve la huella de la tele, para reconocerla despues. */
        String codigo(String c) throws Exception {
            c = c.toUpperCase(java.util.Locale.ROOT).replaceAll("[^0-9A-F]", "");
            if (c.length() != 6) throw new Exception("Son 6 letras o números, de la A a la F.");
            java.security.cert.X509Certificate su = Tls.suyo(s);
            RSAPublicKey a = (RSAPublicKey) Tls.certificado(yo).getPublicKey(), b = (RSAPublicKey) su.getPublicKey();
            MessageDigest d = MessageDigest.getInstance("SHA-256");
            d.update(pelon(a.getModulus())); d.update(pelon(a.getPublicExponent())); d.update(pelon(b.getModulus())); d.update(pelon(b.getPublicExponent()));
            d.update((byte) Integer.parseInt(c.substring(2, 4), 16)); d.update((byte) Integer.parseInt(c.substring(4), 16));
            byte[] h = d.digest();
            if ((h[0] & 255) != Integer.parseInt(c.substring(0, 2), 16)) throw new Exception("Ese no es el código. Revísalo: lleva letras de la A a la F.");
            s.setSoTimeout(12000);
            pide(bits(40, bits(1, h)), 41);
            cierra();
            return Tls.huella(su);
        }

        void cierra() { try { s.close(); } catch (IOException e) { } }
    }

    // ---------- usarlo
    private final SSLSocket s;
    private volatile boolean bien = true, lista;
    private volatile int campo, cuenta, puede = PUEDO;
    private volatile long nacio;
    volatile boolean prendida;
    volatile String enfrente = "";

    Gtv(JSONObject t, JSONObject yo) throws Exception {
        try { s = Tls.abre(t.getString("h"), t.optInt("p", 6466), yo, t.optString("huella"), 20000); }
        catch (javax.net.ssl.SSLException e) { throw new Exception("Tu tele ya no reconoce este teléfono. Quítala de la lista y júntala otra vez."); }
        Thread h = new Thread(new Runnable() { @Override public void run() { try { while (bien) atiende(lee(recibe(s.getInputStream()))); } catch (IOException e) { } finally { cierra(); } } }, "gtv");
        h.setDaemon(true);
        h.start();
        synchronized (this) { for (long fin = System.currentTimeMillis() + 7000; bien && !lista; ) { long q = fin - System.currentTimeMillis(); if (q <= 0) break; wait(q); } }
        nacio = System.currentTimeMillis();
        if (!lista) { boolean corto = !bien; cierra(); if (corto) throw new Exception("Tu tele ya no reconoce este teléfono. Quítala de la lista y júntala otra vez."); throw new IOException("no contestó"); }
    }

    static final int PUEDO = 1 | 2 | 4 | 32 | 64 | 512; // latido, teclas, escribir, encender, volumen y abrir enlaces

    private void atiende(List<Object[]> m) throws IOException {
        byte[] b;
        if ((b = sub(m, 1)) != null) { int su = (int) nu(lee(b), 1); if (su != 0) puede = PUEDO & su; envia(s, bits(1, num(1, puede), bits(2, num(3, 1), txt(4, "1"), txt(5, "atvremote"), txt(6, "1.0.0")))); }
        else if (sub(m, 2) != null) envia(s, bits(2, num(1, puede)));
        else if ((b = sub(m, 8)) != null) envia(s, bits(9, num(1, nu(lee(b), 1))));
        else if ((b = sub(m, 20)) != null) { List<Object[]> l = lee(b); byte[] a = sub(l, 1), f = sub(l, 2); if (a != null) { List<Object[]> q = lee(a); cuenta = (int) nu(q, 1); byte[] p = sub(q, 12); enfrente = p == null ? "" : new String(p, "UTF-8"); } if (f != null) campo = (int) nu(lee(f), 1); synchronized (this) { notifyAll(); } }
        else if ((b = sub(m, 22)) != null) { byte[] f = sub(lee(b), 2); if (f != null) campo = (int) nu(lee(f), 1); synchronized (this) { notifyAll(); } }
        else if ((b = sub(m, 40)) != null) { prendida = nu(lee(b), 1) != 0; synchronized (this) { lista = true; notifyAll(); } }
    }

    @Override boolean abierta() { return bien && lista; }
    @Override void cierra() { bien = false; try { s.close(); } catch (IOException e) { } synchronized (this) { notifyAll(); } }

    static int cual(String k) {
        String[] n = {"arriba", "abajo", "izquierda", "derecha", "ok", "atras", "inicio", "menu", "apaga", "sube", "baja", "calla", "alterna", "atrasa", "adelanta", "prev", "next", "canalmas", "canalmenos", "entrada", "pausa", "sigue", "intro", "borra", "despierta", "duerme"};
        int[] v = {19, 20, 21, 22, 23, 4, 3, 82, 26, 24, 25, 164, 85, 89, 90, 88, 87, 166, 167, 178, 127, 126, 66, 67, 224, 223};
        for (int i = 0; i < n.length; i++) if (n[i].equals(k)) return v[i];
        return 0;
    }

    @Override void tecla(String k) throws Exception { int c = cual(k); if (c == 0) throw new Exception("Ese botón no lo tiene esa tele."); envia(s, bits(10, num(1, c), num(2, 3))); }

    // recién conectada, la tele tarda un poco en decir en qué cuadro se escribe; sin eso el texto se pierde
    @Override void texto(String t) throws Exception {
        synchronized (this) { for (long fin = nacio + 1500; bien && cuenta == 0 && campo == 0; ) { long q = fin - System.currentTimeMillis(); if (q <= 0) break; wait(q); } }
        int n = t.length(); envia(s, bits(21, num(1, cuenta), num(2, campo), bits(3, num(1, 1), bits(2, num(1, n), num(2, n), txt(3, t)))));
    }

    void enlace(String u) throws IOException { envia(s, bits(90, txt(1, u))); }

    @Override String app(String q) throws Exception { String[] f = famosa(q); if (f == null) throw new Exception("No sé abrir «" + Reglas.corta(q, 30) + "» desde aquí. Búscala con las flechas del control."); enlace("market://launch?id=" + f[2]); return f[0]; }

    @Override void video(String id) throws Exception { enlace("https://www.youtube.com/watch?v=" + id); }
}
