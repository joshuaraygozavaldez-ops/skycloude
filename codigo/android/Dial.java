package mx.vuelo.tres;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.net.URI;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.json.JSONException;
import org.json.JSONObject;

/** Las teles que no son de Google (Samsung, LG, Roku y parecidas): las encuentra en la red de la casa, les abre YouTube con DIAL
 *  y les cambia el volumen con UPnP. Son dos caminos abiertos que la tele ya trae. Creado por JOSHUARAY432 (@djjshf46) */
final class Dial {
    static final String ST_DIAL = "urn:dial-multiscreen-org:service:dial:1", ST_SON = "urn:schemas-upnp-org:device:MediaRenderer:1", RC = "urn:schemas-upnp-org:service:RenderingControl:1", AV = "urn:schemas-upnp-org:service:AVTransport:1";
    static String GRUPO = "239.255.255.250";
    static int PUERTO = 1900;

    private Dial() {}

    static final class Res { int e; String t = ""; final Map<String, String> h = new LinkedHashMap<String, String>(); }

    /** Solo se habla con aparatos de la misma casa: nada de lo que conteste la red puede mandar a la app a internet. */
    static boolean casa(String ip) {
        try { InetAddress a = InetAddress.getByName(ip); return ip.matches("[\\d.]+|[0-9a-fA-F:]+(%\\w+)?") && (a.isSiteLocalAddress() || a.isLinkLocalAddress() || a.isLoopbackAddress()); } catch (IOException e) { return false; }
    }

    static Res http(String metodo, String url, String[] cab, String cuerpo) throws IOException {
        URI u;
        try { u = new URI(url); } catch (Exception e) { throw new IOException("dirección rara"); }
        String host = u.getHost(), via = u.getRawPath() == null || u.getRawPath().isEmpty() ? "/" : u.getRawPath();
        if (!"http".equals(u.getScheme()) || host == null || !casa(host.replaceAll("[\\[\\]]", ""))) throw new IOException("fuera de la casa");
        if (u.getRawQuery() != null) via += "?" + u.getRawQuery();
        byte[] b = cuerpo == null ? new byte[0] : cuerpo.getBytes("UTF-8");
        StringBuilder q = new StringBuilder(metodo).append(' ').append(via).append(" HTTP/1.1\r\nHost: ").append(host).append(u.getPort() > 0 ? ":" + u.getPort() : "").append("\r\nConnection: close\r\nUser-Agent: Skycloude\r\n");
        for (int i = 0; cab != null && i + 1 < cab.length; i += 2) q.append(cab[i]).append(": ").append(cab[i + 1]).append("\r\n");
        if (!metodo.equals("GET")) q.append("Content-Length: ").append(b.length).append("\r\n");
        Socket s = new Socket();
        try {
            s.connect(new InetSocketAddress(host.replaceAll("[\\[\\]]", ""), u.getPort() > 0 ? u.getPort() : 80), 3500);
            s.setSoTimeout(5000);
            s.getOutputStream().write(q.append("\r\n").toString().getBytes("UTF-8"));
            s.getOutputStream().write(b);
            s.getOutputStream().flush();
            InputStream e = s.getInputStream();
            ByteArrayOutputStream o = new ByteArrayOutputStream();
            byte[] x = new byte[8192];
            Res r = new Res();
            int fin = -1, largo = -1;
            try {
                for (int n; (n = e.read(x)) > 0 && o.size() < 600000; ) {
                    o.write(x, 0, n);
                    if (fin < 0) {
                        String t = o.toString("ISO-8859-1");
                        int i = t.indexOf("\r\n\r\n");
                        if (i < 0) continue;
                        fin = i + 4;
                        String[] l = t.substring(0, i).split("\r\n");
                        String[] p = l[0].split(" ");
                        r.e = p.length > 1 && p[1].matches("\\d{3}") ? Integer.parseInt(p[1]) : 0;
                        for (int j = 1; j < l.length; j++) { int c = l[j].indexOf(':'); if (c > 0) r.h.put(l[j].substring(0, c).trim().toLowerCase(Locale.ROOT), l[j].substring(c + 1).trim()); }
                        String cl = r.h.get("content-length");
                        largo = cl != null && cl.matches("\\d{1,8}") ? Integer.parseInt(cl) : -1;
                    }
                    if (largo >= 0 && o.size() >= fin + largo) break;
                }
            } catch (SocketTimeoutException y) { if (fin < 0) throw y; }
            if (fin < 0) throw new IOException("no contestó");
            r.t = new String(o.toByteArray(), fin, o.size() - fin, "UTF-8");
            if ("chunked".equalsIgnoreCase(r.h.get("transfer-encoding"))) r.t = pedazos(r.t);
            return r;
        } finally { s.close(); }
    }

    private static String pedazos(String t) {
        StringBuilder o = new StringBuilder();
        for (int i = 0; i < t.length(); ) {
            int j = t.indexOf("\r\n", i);
            if (j < 0) break;
            int n;
            try { n = Integer.parseInt(t.substring(i, j).split(";")[0].trim(), 16); } catch (NumberFormatException e) { break; }
            if (n <= 0) break;
            o.append(t, j + 2, Math.min(t.length(), j + 2 + n));
            i = j + 4 + n;
        }
        return o.toString();
    }

    /** Pregunta quien hay en la red. Devuelve las direcciones de las descripciones. */
    static List<String> pregunta(String[] tipos, int ms) {
        List<String> l = new ArrayList<String>();
        DatagramSocket s = null;
        try {
            s = new DatagramSocket();
            s.setSoTimeout(400);
            InetAddress g = InetAddress.getByName(GRUPO);
            for (int k = 0; k < 2; k++) for (String t : tipos) {
                byte[] b = ("M-SEARCH * HTTP/1.1\r\nHOST: 239.255.255.250:1900\r\nMAN: \"ssdp:discover\"\r\nMX: 2\r\nST: " + t + "\r\n\r\n").getBytes("UTF-8");
                s.send(new DatagramPacket(b, b.length, g, PUERTO));
            }
            byte[] x = new byte[4096];
            for (long fin = System.currentTimeMillis() + ms; System.currentTimeMillis() < fin; ) {
                DatagramPacket p = new DatagramPacket(x, x.length);
                try { s.receive(p); } catch (SocketTimeoutException e) { continue; }
                Matcher m = Pattern.compile("(?im)^location:\\s*(http://\\S+)").matcher(new String(x, 0, p.getLength(), "UTF-8"));
                if (m.find() && !l.contains(m.group(1)) && l.size() < 30) l.add(m.group(1));
            }
        } catch (IOException e) { } finally { if (s != null) s.close(); }
        return l;
    }

    private static String dato(String x, String k) {
        Matcher m = Pattern.compile("<" + k + ">\\s*([^<]*?)\\s*</" + k + ">").matcher(x);
        return m.find() ? m.group(1).replace("&amp;", "&").replace("&lt;", "<").replace("&gt;", ">").replace("&quot;", "\"").replace("&apos;", "'") : "";
    }

    private static String pega(String base, String via) {
        if (via.startsWith("http://")) return via;
        Matcher m = Pattern.compile("^(http://[^/]+)").matcher(base);
        return m.find() ? m.group(1) + (via.startsWith("/") ? "" : "/") + via : "";
    }

    /** Lee la descripcion de un aparato. null si no sirve para esto. */
    static JSONObject lee(String url) {
        try {
            Res r = http("GET", url, null, null);
            if (r.e != 200) return null;
            JSONObject o = new JSONObject().put("t", "dial").put("n", Reglas.corta(dato(r.t, "friendlyName"), 40)).put("marca", Reglas.corta(dato(r.t, "manufacturer"), 40)).put("h", new URI(url).getHost());
            String apps = r.h.get("application-url");
            if (apps != null && apps.startsWith("http://")) o.put("apps", apps.endsWith("/") ? apps : apps + "/");
            Matcher m = Pattern.compile("(?s)<service>(.*?)</service>").matcher(r.t);
            while (m.find()) {
                String t = dato(m.group(1), "serviceType"), c = pega(url, dato(m.group(1), "controlURL"));
                if (t.equals(RC)) o.put("son", c); else if (t.equals(AV)) o.put("av", c);
            }
            return o.has("apps") || o.has("son") ? o : null;
        } catch (Exception e) { return null; }
    }

    /** Junta en uno solo lo que se encontro del mismo aparato. */
    static List<JSONObject> busca(int ms) throws JSONException {
        Map<String, JSONObject> m = new LinkedHashMap<String, JSONObject>();
        for (String u : pregunta(new String[] { ST_DIAL, ST_SON }, ms)) {
            JSONObject o = lee(u);
            if (o == null) continue;
            JSONObject a = m.get(o.getString("h"));
            if (a == null) m.put(o.getString("h"), o);
            else for (String k : new String[] { "apps", "son", "av" }) if (!a.has(k) && o.has(k)) a.put(k, o.getString(k));
        }
        List<JSONObject> l = new ArrayList<JSONObject>();
        for (JSONObject o : m.values()) if (o.has("apps")) l.add(o); // sin DIAL suele ser una bocina o un disco duro, no una tele
        return l;
    }

    static void youtube(JSONObject t, String video) throws Exception {
        String c = java.util.UUID.randomUUID().toString();
        Res r = http("POST", t.getString("apps") + "YouTube", new String[] { "Content-Type", "text/plain; charset=utf-8", "Origin", "https://www.youtube.com" }, video.isEmpty() ? "" : "pairingCode=" + c + "&theme=cl&v=" + video + "&t=0.0");
        if (r.e == 404) throw new Exception("Esa tele no tiene YouTube.");
        if (r.e < 200 || r.e > 299) throw new Exception("La tele no dejó abrir YouTube. Acepta el aviso que sale en la tele e inténtalo otra vez.");
    }

    static void cierra(JSONObject t) throws Exception {
        String b = t.getString("apps") + "YouTube";
        Res r = http("GET", b, null, null);
        Matcher m = Pattern.compile("rel=\"run\"[^>]*href=\"([^\"]+)\"|href=\"([^\"]+)\"[^>]*rel=\"run\"").matcher(r.t);
        String v = m.find() ? m.group(1) == null ? m.group(2) : m.group(1) : "run";
        http("DELETE", v.startsWith("http") ? v : b + "/" + v, null, null);
    }

    private static Res jabon(String u, String serv, String accion, String args) throws IOException {
        return http("POST", u, new String[] { "Content-Type", "text/xml; charset=\"utf-8\"", "SOAPACTION", "\"" + serv + "#" + accion + "\"" },
            "<?xml version=\"1.0\" encoding=\"utf-8\"?><s:Envelope xmlns:s=\"http://schemas.xmlsoap.org/soap/envelope/\" s:encodingStyle=\"http://schemas.xmlsoap.org/soap/encoding/\"><s:Body><u:" + accion + " xmlns:u=\"" + serv + "\"><InstanceID>0</InstanceID>" + args + "</u:" + accion + "></s:Body></s:Envelope>");
    }

    private static String son(JSONObject t) throws Exception { String u = t.optString("son"); if (u.isEmpty()) throw new Exception("Esa tele no deja cambiar el volumen por la red."); return u; }

    static int volumen(JSONObject t) throws Exception {
        String v = dato(jabon(son(t), RC, "GetVolume", "<Channel>Master</Channel>").t, "CurrentVolume");
        return v.matches("\\d{1,3}") ? Integer.parseInt(v) : 20;
    }

    static void volumen(JSONObject t, int n) throws Exception {
        if (jabon(son(t), RC, "SetVolume", "<Channel>Master</Channel><DesiredVolume>" + Math.max(0, Math.min(100, n)) + "</DesiredVolume>").e != 200) throw new Exception("La tele no aceptó el volumen.");
    }

    static void silencio(JSONObject t, boolean si) throws Exception {
        if (jabon(son(t), RC, "SetMute", "<Channel>Master</Channel><DesiredMute>" + (si ? 1 : 0) + "</DesiredMute>").e != 200) throw new Exception("La tele no aceptó el silencio.");
    }
}
