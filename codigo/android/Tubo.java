package mx.vuelo.tres;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.json.JSONException;
import org.json.JSONObject;

/** YouTube en la tele: busca un video por su nombre y se lo pone a un Chromecast, igual que cuando transmites desde YouTube.
 *  Creado por JOSHUARAY432 (@djjshf46) */
final class Tubo {
    static String SITIO = "https://www.youtube.com/";
    private static final Pattern VIDEO = Pattern.compile("\"videoRenderer\":\\{\"videoId\":\"([\\w-]{11})\""), TITULO = Pattern.compile("\"title\":\\{\"runs\":\\[\\{\"text\":\"((?:[^\"\\\\]|\\\\.)*)\"");

    private Tubo() {}

    private static String va(String metodo, String u, String cuerpo, String ficha) throws IOException {
        HttpURLConnection h = (HttpURLConnection) new URL(u).openConnection();
        try {
            h.setConnectTimeout(9000);
            h.setReadTimeout(12000);
            h.setRequestMethod(metodo);
            h.setRequestProperty("User-Agent", "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/140.0 Safari/537.36");
            h.setRequestProperty("Accept-Language", "es-MX,es;q=0.9,en;q=0.7");
            if (cuerpo != null) {
                h.setDoOutput(true);
                h.setRequestProperty("Origin", SITIO);
                h.setRequestProperty("Content-Type", "application/x-www-form-urlencoded");
                if (ficha != null) h.setRequestProperty("X-YouTube-LoungeId-Token", ficha);
                h.getOutputStream().write(cuerpo.getBytes("UTF-8"));
            }
            if (h.getResponseCode() != 200) throw new IOException("YouTube contestó " + h.getResponseCode());
            InputStream e = h.getInputStream();
            ByteArrayOutputStream o = new ByteArrayOutputStream();
            byte[] b = new byte[16384];
            for (int n; (n = e.read(b)) > 0 && o.size() < 4000000; ) o.write(b, 0, n);
            return o.toString("UTF-8");
        } finally { h.disconnect(); }
    }

    /** El primer video que sale al buscar eso: su numero y su titulo. */
    static String[] busca(String q) throws Exception {
        Matcher m = Pattern.compile("(?:v=|youtu\\.be/|shorts/)([\\w-]{11})").matcher(q);
        if (m.find()) return new String[] { m.group(1), "" };
        return primero(va("GET", SITIO + "results?search_query=" + URLEncoder.encode(q, "UTF-8"), null, null));
    }

    static String[] primero(String t) throws Exception {
        Matcher m = VIDEO.matcher(t);
        if (!m.find()) throw new Exception("No encontré ese video en YouTube.");
        Matcher n = TITULO.matcher(t);
        String titulo = "";
        if (n.find(m.end())) try { titulo = new JSONObject("{\"t\":\"" + n.group(1) + "\"}").getString("t"); } catch (JSONException e) { }
        return new String[] { m.group(1), titulo };
    }

    private static String junta(Map<String, String> m) throws IOException {
        StringBuilder s = new StringBuilder();
        for (Map.Entry<String, String> e : m.entrySet()) s.append(s.length() > 0 ? "&" : "").append(URLEncoder.encode(e.getKey(), "UTF-8")).append('=').append(URLEncoder.encode(e.getValue(), "UTF-8"));
        return s.toString();
    }

    /** Pone un video en la pantalla que dijo el Chromecast. */
    static void pon(String pantalla, String video) throws Exception {
        JSONObject j = new JSONObject(va("POST", SITIO + "api/lounge/pairing/get_lounge_token_batch", "screen_ids=" + URLEncoder.encode(pantalla, "UTF-8"), null));
        String ficha = j.getJSONArray("screens").getJSONObject(0).getString("loungeToken");
        Map<String, String> d = new LinkedHashMap<String, String>();
        d.put("device", "REMOTE_CONTROL"); d.put("id", "skycloude" + Long.toString(System.currentTimeMillis(), 36)); d.put("name", "Skycloude"); d.put("mdx-version", "3"); d.put("pairing_type", "cast"); d.put("app", "android-phone-13.14.55");
        String r = va("POST", SITIO + "api/lounge/bc/bind?RID=0&VER=8&CVER=1", junta(d), ficha);
        Matcher s = Pattern.compile("\"c\",\"(.*?)\",\"").matcher(r), g = Pattern.compile("\"S\",\"(.*?)\"\\]").matcher(r);
        if (!s.find() || !g.find()) throw new Exception("YouTube no se conectó con la tele.");
        d.clear();
        d.put("req0_listId", ""); d.put("req0__sc", "setPlaylist"); d.put("req0_currentTime", "0"); d.put("req0_currentIndex", "-1"); d.put("req0_audioOnly", "false"); d.put("req0_videoId", video); d.put("count", "1");
        va("POST", SITIO + "api/lounge/bc/bind?SID=" + URLEncoder.encode(s.group(1), "UTF-8") + "&gsessionid=" + URLEncoder.encode(g.group(1), "UTF-8") + "&RID=1&VER=8&CVER=1", junta(d), ficha);
    }
}
