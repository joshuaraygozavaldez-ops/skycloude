package mx.vuelo.tres;

import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.URL;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.net.ssl.HttpsURLConnection;
import javax.net.ssl.SSLSocket;
import javax.net.ssl.SSLSocketFactory;

/** Skycloude 3.4, creado por JOSHUARAY432 (@djjshf46): el tunel que lleva las ordenes de Claude al telefono.
 *  Guarda la direccion que presta Cloudflare y la vuelve a usar al reiniciar, para que el conector siga sirviendo.
 *  Si Cloudflare ya la solto, pide una nueva. Y la revisa cada rato: si deja de contestar, se levanta sola. */
final class Tunel {
    static final Pattern DIR = Pattern.compile("https://((?!api\\.)[a-z0-9-]+\\.trycloudflare\\.com)");
    static final Pattern RAPIDO = Pattern.compile("\"hostname\"\\s*:\\s*\"([a-z0-9-]+\\.trycloudflare\\.com)\"");
    static String SERVICIO = "https://api.trycloudflare.com/tunnel", CERCA = "api.trycloudflare.com";
    static int PTLS = 443;
    static long PASO = 1000; // las pruebas lo achican

    interface Aviso {
        String dns();

        void tunel(Tunel t);
    }

    final Aviso aviso;
    final File casa, exe;
    private boolean http2, directo;
    private int intento, malos, tercas;
    private volatile int turno;
    private Process p;
    volatile int puerto;
    volatile boolean quiero, termux;
    volatile String estado = "apagado", url = "", fallo = "", clave = "";

    Tunel(File exe, File casa, Aviso aviso) {
        this.exe = exe;
        this.casa = casa;
        this.aviso = aviso;
    }

    boolean propio() { return exe != null && exe.exists(); }

    String direccion() {
        String u = url;
        return u.isEmpty() ? "" : u + "/mcp/" + clave;
    }

    private void pon(int t, String e, String u, String f) {
        synchronized (this) {
            if (t != turno) return;
            estado = e;
            url = u;
            fallo = f;
        }
        aviso.tunel(this);
    }

    synchronized void prender(int puerto, String clave) {
        this.puerto = puerto;
        this.clave = clave;
        if (quiero) return;
        quiero = true;
        intento = 0;
        malos = 0;
        lanzar(0);
    }

    void apagar() {
        int t;
        synchronized (this) {
            quiero = false;
            t = ++turno;
            if (p != null) p.destroy();
            p = null;
        }
        pon(t, "apagado", "", "");
    }

    private synchronized void lanzar(final long espera) {
        final int t = ++turno;
        hilo("tunel", new Runnable() {
            @Override public void run() {
                try {
                    if (espera > 0) Thread.sleep(espera);
                    vivir(t);
                } catch (InterruptedException e) { }
            }
        });
    }

    private static Thread hilo(String n, Runnable r) {
        Thread h = new Thread(r, n);
        h.setDaemon(true);
        h.start();
        return h;
    }

    /** Lo que se sabe de una vuelta del tunel. */
    private static final class Vuelta {
        final StringBuilder cola = new StringBuilder();
        volatile Process fq;
        volatile boolean visto, listo, registrado, cambia;

        void apunta(String l) {
            synchronized (cola) {
                cola.append(l).append('\n');
                if (cola.length() > 8000) cola.delete(0, cola.length() - 6000);
            }
        }

        boolean dice(String... s) {
            synchronized (cola) {
                for (String x : s) if (cola.indexOf(x) >= 0) return true;
            }
            return false;
        }
    }

    private void vivir(final int t) throws InterruptedException {
        if (t != turno) return;
        pon(t, "abriendo", "", "");
        if (!propio()) {
            conTermux(t);
            return;
        }
        final Vuelta v = new Vuelta();
        Ventanilla caja = null;
        String mal = null;
        Thread reloj = null;
        boolean solo = directo; // tras un tropiezo de la ventanilla, una vuelta como siempre
        directo = false;
        try {
            File yml = new File(casa, "tunel.yml");
            new FileOutputStream(yml).close();
            List<String> a = new ArrayList<String>(Arrays.asList(exe.getPath(), "tunnel", "--no-autoupdate", "--config", yml.getPath(),
                "--protocol", http2 ? "http2" : "auto", "--url", "http://127.0.0.1:" + puerto));
            if (!solo) {
                caja = new Ventanilla(v);
                a.add("--quick-service");
                a.add(caja.base());
            }
            ProcessBuilder pb = new ProcessBuilder(a).redirectErrorStream(true).directory(casa);
            pb.environment().put("HOME", casa.getPath());
            pb.environment().put("TMPDIR", casa.getPath());
            pb.environment().put("VUELO_DNS", aviso.dns());
            pb.environment().put("SSL_CERT_DIR", "/apex/com.android.conscrypt/cacerts:/system/etc/security/cacerts");
            synchronized (this) {
                if (t != turno) return;
                p = v.fq = pb.start();
            }
            reloj = hilo("reloj", new Runnable() {
                @Override public void run() {
                    try {
                        Thread.sleep(50 * PASO);
                        if (v.listo || t != turno) return;
                        v.apunta("TARDE");
                        v.fq.destroy();
                    } catch (InterruptedException e) { }
                }
            });
            final Ventanilla c = caja;
            BufferedReader r = new BufferedReader(new InputStreamReader(v.fq.getInputStream(), "UTF-8"));
            for (String l; (l = r.readLine()) != null; ) {
                v.apunta(l);
                if (l.contains("Registered tunnel connection")) v.registrado = true;
                // Cloudflare ya no reconoce la direccion guardada: se pide otra sin esperar
                if (c != null && c.repetida && !v.listo && (l.contains("Unauthorized") || l.contains("Register tunnel error") && l.contains("not found"))) olvida(v);
                Matcher m = v.visto ? null : DIR.matcher(l);
                if (m == null || !m.find()) continue;
                v.visto = true;
                final String u = "https://" + m.group(1);
                pon(t, "probando", u, "");
                hilo("prueba", new Runnable() {
                    @Override public void run() {
                        try {
                            comprobar(t, u, v, c != null && c.repetida);
                        } catch (InterruptedException e) { }
                    }
                });
            }
            v.fq.waitFor();
        } catch (IOException e) {
            if (v.fq == null) {
                mal = "No pude encender el túnel: " + e.getMessage();
                malos++;
            }
        } finally {
            if (reloj != null) reloj.interrupt();
            if (caja != null) caja.cerrar();
        }
        if (t != turno) return;
        if (v.cambia) {
            lanzar(0);
            return;
        }
        directo = caja != null && !v.visto && !v.dice("429", "Too Many"); // la ventanilla no sirvio: la siguiente vuelta, como siempre
        if (v.listo) tercas = 0;
        else if (caja != null && caja.repetida && internet() && ++tercas >= 2) {
            carta().delete();
            tercas = 0;
        }
        if (mal == null) mal = v.dice("429", "Too Many") ? "Cloudflare pide esperar un poco." : v.dice("no such host", "dial tcp", "TARDE") ? "No llego a Cloudflare. Revisa tu internet." : v.listo ? "La conexión se cayó." : "El túnel se cerró solo.";
        if (!v.listo && !v.dice("429")) http2 = !http2;
        if (v.listo) intento = 0;
        long s = Math.min(60, 3 << Math.min(5, intento++));
        if (malos >= 2) termux = true;
        pon(t, "reintento", "", mal + " Reintento en " + s + " s.");
        lanzar(s * PASO);
    }

    private void olvida(Vuelta v) {
        carta().delete();
        v.cambia = true;
        v.fq.destroy();
    }

    private void comprobar(int t, String u, Vuelta v, boolean repetida) throws InterruptedException {
        // preguntar antes de que exista hace que el internet del telefono recuerde un rato que "no existe"
        for (int i = 0; i < 24 && !v.registrado && t == turno; i++) Thread.sleep(PASO / 2);
        int c = 0;
        for (int i = 0; i < (repetida ? 9 : 24) && t == turno && !v.cambia; i++) {
            Thread.sleep(PASO * 9 / (i == 0 ? 10 : 5));
            c = saludar(u, clave);
            if (c == 200) break;
        }
        if (t != turno || v.cambia) return;
        if (c != 200 && repetida) {
            if (internet()) olvida(v);
            return;
        }
        v.listo = true;
        pon(t, "listo", u, explicar(c));
        cuidar(t, u, v, c == 200);
    }

    /** Mientras el tunel viva, revisa que la direccion siga contestando. Si no, lo levanta otra vez con la misma direccion. */
    private void cuidar(int t, String u, Vuelta v, boolean bien) throws InterruptedException {
        for (int malas = 0; t == turno && v.fq != null; ) {
            Thread.sleep(PASO * (bien ? 120 : 15));
            if (t != turno) return;
            int c = saludar(u, clave);
            if (c == 200) {
                if (!fallo.isEmpty()) pon(t, "listo", u, "");
                bien = true;
                malas = 0;
                continue;
            }
            bien = false;
            if (c != -1 || internet()) malas++;
            if (malas >= 4) {
                v.fq.destroy();
                return;
            }
        }
    }

    private void conTermux(int t) throws InterruptedException {
        termux = true;
        while (t == turno && quiero) {
            String u = buscar(20241, 20245, clave);
            if (u == null) {
                pon(t, "termux", "", "");
                Thread.sleep(3000);
                continue;
            }
            pon(t, "listo", u, "");
            while (t == turno && saludar(u, clave) != 404 && buscar(20241, 20245, clave) != null) Thread.sleep(20000);
        }
    }

    // ---------------------------------------------------------------- la direccion guardada

    private File carta() { return new File(casa, "tunel.json"); }

    private byte[] guardada() {
        try {
            InputStream f = new FileInputStream(carta());
            try {
                byte[] b = todo(f, 65536);
                return sirve(b) ? b : null;
            } finally {
                f.close();
            }
        } catch (IOException e) {
            return null;
        }
    }

    private static boolean sirve(byte[] b) throws IOException {
        String s = new String(b, "UTF-8");
        return RAPIDO.matcher(s).find() && s.contains("\"secret\"") && s.trim().endsWith("}");
    }

    private void guarda(byte[] b) {
        try {
            File f = new File(casa, "tunel.json.tmp");
            FileOutputStream o = new FileOutputStream(f);
            try {
                o.write(b);
            } finally {
                o.close();
            }
            if (!f.renameTo(carta())) f.delete();
        } catch (IOException e) { }
    }

    static byte[] todo(InputStream e, int tope) throws IOException {
        ByteArrayOutputStream o = new ByteArrayOutputStream();
        byte[] b = new byte[4096];
        for (int n; e != null && (n = e.read(b)) > 0; ) {
            o.write(b, 0, n);
            if (o.size() > tope) throw new IOException("respuesta larga");
        }
        return o.toByteArray();
    }

    /** cloudflared pide aqui su direccion, solo dentro del telefono y con una ruta secreta de un solo uso.
     *  Si hay una guardada recibe la misma; si no, la pregunta sigue hasta Cloudflare y la respuesta se guarda. */
    private final class Ventanilla implements Runnable {
        final ServerSocket s = new ServerSocket();
        final Vuelta v;
        final String ruta;
        volatile boolean repetida;

        Ventanilla(Vuelta v) throws IOException {
            this.v = v;
            s.bind(new InetSocketAddress(InetAddress.getByName("127.0.0.1"), 0), 4);
            byte[] r = new byte[16];
            new SecureRandom().nextBytes(r);
            StringBuilder h = new StringBuilder("/");
            for (byte x : r) h.append(Character.forDigit(x >> 4 & 15, 16)).append(Character.forDigit(x & 15, 16));
            ruta = h.toString();
            hilo("ventanilla", this);
        }

        String base() { return "http://127.0.0.1:" + s.getLocalPort() + ruta; }

        void cerrar() {
            try {
                s.close();
            } catch (IOException e) { }
        }

        @Override public void run() {
            while (!s.isClosed()) {
                try {
                    Socket c = s.accept();
                    try {
                        c.setSoTimeout(5000);
                        atender(c);
                    } finally {
                        c.close();
                    }
                } catch (IOException e) { }
            }
        }

        private void atender(Socket c) throws IOException {
            InputStream e = c.getInputStream();
            String l = Puente.linea(e), quien = null;
            boolean mia = l != null && l.startsWith("POST " + ruta + "/tunnel ");
            while ((l = Puente.linea(e)) != null && !l.isEmpty()) if (l.regionMatches(true, 0, "user-agent:", 0, 11)) quien = l.substring(11).trim();
            if (!mia) {
                responde(c, 404, new byte[0]);
                return;
            }
            byte[] b = guardada();
            if (b != null) {
                repetida = true;
                responde(c, 200, b);
                return;
            }
            int cod = 502;
            b = new byte[0];
            try {
                HttpURLConnection h = (HttpURLConnection) new URL(SERVICIO).openConnection();
                try {
                    h.setConnectTimeout(7000);
                    h.setReadTimeout(7000);
                    h.setRequestMethod("POST");
                    h.setDoOutput(true);
                    h.setFixedLengthStreamingMode(0);
                    h.setRequestProperty("Content-Type", "application/json");
                    if (quien != null) h.setRequestProperty("User-Agent", quien);
                    h.getOutputStream().close();
                    cod = h.getResponseCode();
                    b = todo(cod < 400 ? h.getInputStream() : h.getErrorStream(), 65536);
                } finally {
                    h.disconnect();
                }
                if (cod == 200 && sirve(b)) guarda(b);
                else v.apunta("HTTP " + cod);
            } catch (IOException x) {
                v.apunta("dial tcp"); // sin internet: cuenta como "No llego a Cloudflare"
            }
            responde(c, cod, b);
        }

        private void responde(Socket c, int cod, byte[] b) throws IOException {
            OutputStream o = c.getOutputStream();
            o.write(Puente.utf("HTTP/1.1 " + cod + " " + (cod == 200 ? "OK" : "Error") + "\r\nContent-Type: application/json\r\nContent-Length: " + b.length + "\r\nConnection: close\r\n\r\n"));
            o.write(b);
            o.flush();
        }
    }

    // ---------------------------------------------------------------- preguntas

    private static final String PING = "{\"jsonrpc\":\"2.0\",\"id\":1,\"method\":\"ping\"}";

    static int saludar(String u, String clave) {
        HttpURLConnection h = null;
        try {
            h = (HttpURLConnection) new URL(u + "/mcp/" + clave).openConnection();
            h.setConnectTimeout(8000);
            h.setReadTimeout(8000);
            h.setDoOutput(true);
            h.setRequestMethod("POST");
            h.setRequestProperty("Content-Type", "application/json");
            h.setRequestProperty("Accept", "application/json, text/event-stream");
            OutputStream o = h.getOutputStream();
            o.write(Puente.utf(PING));
            o.close();
            return h.getResponseCode();
        } catch (Exception e) {
            return u.endsWith(".trycloudflare.com") ? cerca(u.substring(8), clave) : -1;
        } finally {
            if (h != null) h.disconnect();
        }
    }

    /** Lo mismo sin preguntar el nombre: entra por la puerta de Cloudflare que ya conoce. Sirve cuando el internet del telefono
     *  todavia no sabe que la direccion existe. El certificado se revisa igual. */
    static int cerca(String nombre, String clave) {
        Socket s = new Socket();
        try {
            s.connect(new InetSocketAddress(InetAddress.getByName(CERCA), PTLS), 8000);
            s.setSoTimeout(8000);
            SSLSocket t = (SSLSocket) ((SSLSocketFactory) SSLSocketFactory.getDefault()).createSocket(s, nombre, PTLS, true);
            t.startHandshake();
            if (!HttpsURLConnection.getDefaultHostnameVerifier().verify(nombre, t.getSession())) return -1;
            OutputStream o = t.getOutputStream();
            o.write(Puente.utf("POST /mcp/" + clave + " HTTP/1.1\r\nHost: " + nombre + "\r\nContent-Type: application/json\r\nAccept: application/json, text/event-stream\r\nContent-Length: " + PING.length() + "\r\nConnection: close\r\n\r\n" + PING));
            o.flush();
            String[] l = String.valueOf(Puente.linea(t.getInputStream())).split(" ");
            return l.length > 1 && l[0].startsWith("HTTP/") ? Integer.parseInt(l[1]) : -1;
        } catch (Exception e) {
            return -1;
        } finally {
            try {
                s.close();
            } catch (IOException e) { }
        }
    }

    private static boolean internet() {
        Socket s = new Socket();
        try {
            s.connect(new InetSocketAddress(InetAddress.getByName(CERCA), PTLS), 5000);
            return true;
        } catch (IOException e) {
            return false;
        } finally {
            try {
                s.close();
            } catch (IOException e) { }
        }
    }

    static String explicar(int c) {
        return c == 200 ? "" : c == 404 ? "La llave no coincide. Copia otra vez la dirección." : c == 502 || c == 530 ? "Cloudflare contesta, pero el túnel todavía no está listo." : c == -1 ? "No pude llegar a la dirección desde aquí. Revisa tu internet." : "Contestó algo raro (código " + c + ").";
    }

    static String buscar(int de, int a, String clave) {
        for (int i = de; i <= a; i++) {
            Socket s = new Socket();
            try {
                s.connect(new InetSocketAddress("127.0.0.1", i), 300);
                s.setSoTimeout(1500);
                s.getOutputStream().write(Puente.utf("GET /quicktunnel HTTP/1.1\r\nHost: localhost\r\nConnection: close\r\n\r\n"));
                Matcher m = RAPIDO.matcher(new String(todo(s.getInputStream(), 65536), "UTF-8"));
                if (m.find() && saludar("https://" + m.group(1), clave) == 200) return "https://" + m.group(1);
            } catch (Exception e) {
            } finally {
                try {
                    s.close();
                } catch (IOException e) { }
            }
        }
        return null;
    }
}
