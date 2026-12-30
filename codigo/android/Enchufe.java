package mx.vuelo.tres;

import java.io.ByteArrayOutputStream;
import java.io.EOFException;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.util.Locale;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import javax.net.ssl.SSLSocket;

/** Un WebSocket chiquito, para las teles Samsung y LG. Creado por JOSHUARAY432 (@djjshf46) */
final class Enchufe {
    private final Socket s;
    private final InputStream e;
    private final OutputStream o;
    private final LinkedBlockingQueue<String> llego = new LinkedBlockingQueue<String>(200);
    private volatile boolean bien = true;
    String huella = "";

    Enchufe(String ip, int puerto, boolean llave, String esperada, String via) throws IOException {
        if (!Dial.casa(ip)) throw new IOException("fuera de la casa");
        if (llave) { SSLSocket t = Tls.abre(ip, puerto, null, esperada, 8000); s = t; try { huella = Tls.huella(Tls.suyo(t)); } catch (java.security.GeneralSecurityException x) { t.close(); throw new IOException("sin TLS"); } }
        else { s = new Socket(); s.connect(new InetSocketAddress(ip, puerto), 4000); s.setSoTimeout(8000); s.setTcpNoDelay(true); }
        try {
            e = s.getInputStream();
            o = s.getOutputStream();
            o.write(("GET " + via + " HTTP/1.1\r\nHost: " + ip + ":" + puerto + "\r\nUpgrade: websocket\r\nConnection: Upgrade\r\nSec-WebSocket-Key: " + Lazo.b64(Lazo.azar(16)) + "\r\nSec-WebSocket-Version: 13\r\n\r\n").getBytes("UTF-8"));
            o.flush();
            StringBuilder t = new StringBuilder();
            while (t.indexOf("\r\n\r\n") < 0) { int b = e.read(); if (b < 0 || t.length() > 8000) throw new IOException("no contestó"); t.append((char) b); }
            if (!t.toString().toUpperCase(Locale.ROOT).matches("(?s)HTTP/1\\.1 101 .*")) throw new IOException("no quiso");
            s.setSoTimeout(0);
        } catch (IOException x) { s.close(); throw x; }
        Thread h = new Thread(new Runnable() { @Override public void run() { try { while (bien) { String t = lee(); if (t != null) { if (!llego.offer(t)) { llego.poll(); llego.offer(t); } } } } catch (IOException x) { } finally { cierra(); } } }, "enchufe");
        h.setDaemon(true);
        h.start();
    }

    private void lleno(byte[] b) throws IOException { for (int i = 0; i < b.length; ) { int n = e.read(b, i, b.length - i); if (n < 0) throw new EOFException(); i += n; } }

    private final ByteArrayOutputStream junta = new ByteArrayOutputStream();

    private String lee() throws IOException {
        byte[] c = new byte[2];
        lleno(c);
        int op = c[0] & 15;
        long n = c[1] & 127;
        if (n == 126) { byte[] x = new byte[2]; lleno(x); n = (x[0] & 255) << 8 | x[1] & 255; } else if (n == 127) { byte[] x = new byte[8]; lleno(x); n = 0; for (byte q : x) n = n << 8 | q & 255; }
        byte[] m = null;
        if ((c[1] & 128) != 0) { m = new byte[4]; lleno(m); }
        if (n < 0 || n > 4 << 20) throw new IOException("mensaje raro");
        byte[] d = new byte[(int) n];
        lleno(d);
        if (m != null) for (int i = 0; i < d.length; i++) d[i] ^= m[i & 3];
        if (op == 8) throw new EOFException();
        if (op == 9) { manda(10, d); return null; }
        if (op > 2) return null;
        if (junta.size() + d.length > 4 << 20) throw new IOException("mensaje raro");
        junta.write(d);
        if ((c[0] & 128) == 0) return null;
        String t = new String(junta.toByteArray(), "UTF-8");
        junta.reset();
        return t;
    }

    private synchronized void manda(int op, byte[] d) throws IOException {
        ByteArrayOutputStream b = new ByteArrayOutputStream();
        b.write(128 | op);
        if (d.length < 126) b.write(128 | d.length); else if (d.length < 65536) { b.write(254); b.write(d.length >> 8); b.write(d.length); } else { b.write(255); for (int i = 7; i >= 0; i--) b.write((int) ((long) d.length >> 8 * i)); }
        byte[] m = Lazo.azar(4);
        b.write(m);
        for (int i = 0; i < d.length; i++) b.write(d[i] ^ m[i & 3]);
        o.write(b.toByteArray());
        o.flush();
    }

    void manda(String t) throws IOException { if (!bien) throw new IOException("cortado"); manda(1, t.getBytes("UTF-8")); }

    /** Lo siguiente que diga la tele, o null si pasa ese tiempo. */
    String espera(long ms) throws IOException {
        try { for (long fin = System.currentTimeMillis() + ms; ; ) { long q = Math.min(300, fin - System.currentTimeMillis()); if (q <= 0) return null; String t = llego.poll(q, TimeUnit.MILLISECONDS); if (t != null) return t; if (!bien && llego.isEmpty()) throw new IOException("cortado"); } }
        catch (InterruptedException x) { throw new SocketTimeoutException(); }
    }

    boolean abierto() { return bien; }

    void cierra() { bien = false; try { s.close(); } catch (IOException x) { } }
}
