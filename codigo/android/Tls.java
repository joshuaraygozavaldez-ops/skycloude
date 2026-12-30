package mx.vuelo.tres;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigInteger;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.security.KeyFactory;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.KeyStore;
import java.security.MessageDigest;
import java.security.PrivateKey;
import java.security.SecureRandom;
import java.security.Signature;
import java.security.cert.CertificateException;
import java.security.cert.CertificateFactory;
import java.security.cert.X509Certificate;
import java.security.spec.PKCS8EncodedKeySpec;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;
import javax.net.ssl.KeyManager;
import javax.net.ssl.KeyManagerFactory;
import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLSocket;
import javax.net.ssl.TrustManager;
import javax.net.ssl.X509TrustManager;
import org.json.JSONObject;

/** Conexiones con llave hacia las teles de la casa. Una tele hace su propio certificado, asi que no hay a quien preguntarle si es bueno:
 *  se recuerda su huella al juntarla, y si despues contesta otro aparato con otra huella, no se le habla.
 *  Creado por JOSHUARAY432 (@djjshf46) */
final class Tls {
    private Tls() {}

    static String huella(X509Certificate c) throws java.security.GeneralSecurityException {
        StringBuilder s = new StringBuilder();
        for (byte b : MessageDigest.getInstance("SHA-256").digest(c.getEncoded())) s.append(String.format(Locale.ROOT, "%02x", b));
        return s.toString();
    }

    /** esperada: la huella que se guardo al juntarlas; vacia la primera vez. */
    static SSLSocket abre(String ip, int puerto, JSONObject yo, final String esperada, int ms) throws IOException {
        if (!Dial.casa(ip)) throw new IOException("fuera de la casa");
        Socket q = new Socket();
        try {
            q.connect(new InetSocketAddress(ip, puerto), 4000);
            q.setTcpNoDelay(true);
            SSLContext c = SSLContext.getInstance("TLS");
            c.init(yo == null ? null : llavero(yo), new TrustManager[] { new X509TrustManager() {
                @Override public void checkClientTrusted(X509Certificate[] l, String t) { }
                @Override public void checkServerTrusted(X509Certificate[] l, String t) throws CertificateException {
                    try { if (l == null || l.length == 0 || !esperada.isEmpty() && !huella(l[0]).equals(esperada)) throw new CertificateException("otra tele"); } catch (java.security.GeneralSecurityException e) { throw new CertificateException("otra tele"); }
                }
                @Override public X509Certificate[] getAcceptedIssuers() { return new X509Certificate[0]; }
            } }, new SecureRandom());
            SSLSocket t = (SSLSocket) c.getSocketFactory().createSocket(q, ip, puerto, true);
            t.setSoTimeout(ms);
            t.startHandshake();
            return t;
        } catch (Exception e) { q.close(); throw e instanceof IOException ? (IOException) e : new IOException("sin TLS"); }
    }

    static X509Certificate suyo(SSLSocket s) throws IOException { return (X509Certificate) s.getSession().getPeerCertificates()[0]; }

    // ---------- la credencial del telefono: una llave y un certificado hechos aqui mismo
    private static byte[] tlv(int t, byte[]... p) throws IOException {
        ByteArrayOutputStream b = new ByteArrayOutputStream(), o = new ByteArrayOutputStream();
        for (byte[] x : p) b.write(x);
        o.write(t);
        int n = b.size();
        if (n < 128) o.write(n); else if (n < 256) { o.write(0x81); o.write(n); } else { o.write(0x82); o.write(n >> 8); o.write(n & 255); }
        o.write(b.toByteArray());
        return o.toByteArray();
    }

    private static byte[] hex(String h) { byte[] b = new byte[h.length() / 2]; for (int i = 0; i < b.length; i++) b[i] = (byte) Integer.parseInt(h.substring(i * 2, i * 2 + 2), 16); return b; }

    static JSONObject credencial() throws Exception {
        KeyPairGenerator g = KeyPairGenerator.getInstance("RSA");
        g.initialize(2048);
        KeyPair k = g.generateKeyPair();
        byte[] alg = tlv(0x30, hex("06092a864886f70d01010b"), hex("0500")), nombre = tlv(0x30, tlv(0x31, tlv(0x30, hex("0603550403"), tlv(0x0c, "Skycloude".getBytes("UTF-8"))))); // sha256WithRSA y CN=Skycloude
        SimpleDateFormat f = new SimpleDateFormat("yyMMddHHmmss'Z'", Locale.ROOT);
        f.setTimeZone(TimeZone.getTimeZone("UTC"));
        long ya = System.currentTimeMillis();
        byte[] vale = tlv(0x30, tlv(0x17, f.format(new Date(ya - 86400000L * 30)).getBytes("US-ASCII")), tlv(0x17, f.format(new Date(Math.min(ya + 86400000L * 365 * 15, 2493072000000L))).getBytes("US-ASCII")));
        byte[] tbs = tlv(0x30, hex("a003020102"), tlv(2, new BigInteger(63, new SecureRandom()).add(BigInteger.ONE).toByteArray()), alg, nombre, vale, nombre, k.getPublic().getEncoded());
        Signature s = Signature.getInstance("SHA256withRSA");
        s.initSign(k.getPrivate());
        s.update(tbs);
        byte[] cert = tlv(0x30, tbs, alg, tlv(3, new byte[1], s.sign()));
        return new JSONObject().put("k", Lazo.b64(k.getPrivate().getEncoded())).put("c", Lazo.b64(cert));
    }

    static X509Certificate certificado(JSONObject yo) throws Exception { return (X509Certificate) CertificateFactory.getInstance("X.509").generateCertificate(new java.io.ByteArrayInputStream(Lazo.de64(yo.getString("c")))); }

    private static KeyManager[] llavero(JSONObject yo) throws Exception {
        PrivateKey p = KeyFactory.getInstance("RSA").generatePrivate(new PKCS8EncodedKeySpec(Lazo.de64(yo.getString("k"))));
        KeyStore s = KeyStore.getInstance(KeyStore.getDefaultType());
        s.load(null, null);
        s.setKeyEntry("yo", p, new char[0], new java.security.cert.Certificate[] { certificado(yo) });
        KeyManagerFactory f = KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm());
        f.init(s, new char[0]);
        return f.getKeyManagers();
    }
}
