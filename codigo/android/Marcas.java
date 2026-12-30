package mx.vuelo.tres;

import java.io.IOException;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.net.URI;
import java.net.URLEncoder;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** El control de las teles Samsung, LG y Roku, por los caminos que ellas mismas abren en la red de la casa para apps de control.
 *  Samsung y LG preguntan en la tele si dejan entrar a Skycloude la primera vez. Creado por JOSHUARAY432 (@djjshf46) */
final class Marcas {
    private Marcas() {}

    static int S_DATOS = 8001, S_LLAVE = 8002, LG = 3000, LG_LLAVE = 3001, ROKU = 8060;

    /** De que marca es, segun lo que contesta. Le pone a t lo que haga falta para hablarle. */
    static void mira(JSONObject t) throws JSONException {
        String ip = t.getString("h"), m = Reglas.norm(t.optString("marca") + " " + t.optString("n"));
        if (m.contains("roku") || !m.contains("samsung") && !m.contains("lg")) try {
            Dial.Res r = Dial.http("GET", "http://" + ip + ":" + ROKU + "/query/device-info", null, null);
            if (r.e == 200 && r.t.contains("<device-info>")) { String n = dato(r.t, "user-device-name"); t.put("t", "roku"); if (!n.isEmpty()) t.put("n", Reglas.corta(n, 40)); t.put("tele", dato(r.t, "is-tv").equals("true")); return; }
        } catch (IOException e) { }
        if (m.contains("samsung")) try {
            JSONObject d = new JSONObject(Dial.http("GET", "http://" + ip + ":" + S_DATOS + "/api/v2/", null, null).t).optJSONObject("device");
            if (d != null) { t.put("t", "samsung").put("mac", d.optString("wifiMac")).put("token", d.optString("TokenAuthSupport").equals("true")); return; }
        } catch (Exception e) { }
        if (Pattern.compile("\\blg\\b|webos").matcher(m).find()) t.put("t", "lg");
    }

    static String dato(String x, String k) { Matcher m = Pattern.compile("<" + k + ">([^<]*)</" + k + ">").matcher(x); return m.find() ? m.group(1).replace("&amp;", "&").trim() : ""; }

    /** Despierta por la red una tele apagada, si ella lo tiene permitido. */
    static void despierta(String mac) throws IOException {
        String h = mac.replaceAll("[^0-9a-fA-F]", "");
        if (h.length() != 12) throw new IOException("sin dirección");
        byte[] b = new byte[102];
        for (int i = 0; i < 6; i++) b[i] = (byte) 255;
        for (int i = 6; i < 102; i++) b[i] = (byte) Integer.parseInt(h.substring(i % 6 * 2, i % 6 * 2 + 2), 16);
        DatagramSocket s = new DatagramSocket();
        try { s.setBroadcast(true); for (int i = 0; i < 3; i++) s.send(new DatagramPacket(b, b.length, InetAddress.getByName("255.255.255.255"), 9)); } finally { s.close(); }
    }

    private static String busca(String k, String[][] l) throws Exception { for (String[] x : l) if (x[0].equals(k)) return x[1]; throw new Exception("Ese botón no lo tiene esa tele."); }

    /** El que mas se parece de una lista de apps: arreglos de nombre y numero. */
    static String[] parecida(java.util.List<String[]> l, String q) {
        String n = Reglas.norm(q).replaceAll("[^a-z0-9]", "");
        String[] m = null;
        int p = 0;
        for (String[] a : l) { String x = Reglas.norm(a[0]).replaceAll("[^a-z0-9]", ""); int s = x.equals(n) ? 9 : x.startsWith(n) ? 6 : n.length() > 3 && x.contains(n) ? 4 : x.length() > 3 && n.contains(x) ? 3 : 0; if (s > p) { p = s; m = a; } }
        return m;
    }

    // ---------- Samsung con Tizen, de 2016 en adelante
    static final class Samsung extends Linea {
        private final Enchufe w;
        private final JSONObject t;

        /** ms: cuanto se le espera a que la persona acepte en la tele. */
        Samsung(JSONObject t, long ms) throws Exception {
            this.t = t;
            boolean llave = t.optBoolean("token", true);
            String k = t.optString("k");
            w = new Enchufe(t.getString("h"), llave ? S_LLAVE : S_DATOS, llave, t.optString("huella"), "/api/v2/channels/samsung.remote.control?name=" + URLEncoder.encode(Lazo.b64("Skycloude".getBytes("UTF-8")), "UTF-8") + (k.isEmpty() ? "" : "&token=" + URLEncoder.encode(k, "UTF-8")));
            try {
                for (long fin = System.currentTimeMillis() + ms; ; ) {
                    String x = w.espera(fin - System.currentTimeMillis());
                    if (x == null) throw new Exception("La tele no contestó. Acepta a Skycloude en el aviso que sale en ella.");
                    JSONObject j = new JSONObject(x);
                    String v = j.optString("event");
                    if (v.equals("ms.channel.connect")) { JSONObject d = j.optJSONObject("data"); if (d != null && d.has("token")) t.put("k", String.valueOf(d.get("token"))); break; }
                    if (v.equals("ms.channel.unauthorized") || v.equals("ms.channel.timeOut")) throw new Exception("La tele no dejó entrar a Skycloude. En la tele: Ajustes, General, Administrador de dispositivos externos, y permítelo.");
                }
                t.put("huella", w.huella);
            } catch (Exception e) { w.cierra(); throw e; }
        }

        private void control(JSONObject p) throws Exception { w.manda(new JSONObject().put("method", "ms.remote.control").put("params", p).toString()); }

        private static final String[][] K = {{"arriba", "UP"}, {"abajo", "DOWN"}, {"izquierda", "LEFT"}, {"derecha", "RIGHT"}, {"ok", "ENTER"}, {"atras", "RETURN"}, {"inicio", "HOME"}, {"menu", "MENU"}, {"apaga", "POWER"}, {"sube", "VOLUP"}, {"baja", "VOLDOWN"}, {"calla", "MUTE"}, {"alterna", "PLAY_BACK"}, {"pausa", "PAUSE"}, {"sigue", "PLAY"}, {"atrasa", "REWIND"}, {"adelanta", "FF"}, {"canalmas", "CHUP"}, {"canalmenos", "CHDOWN"}, {"entrada", "SOURCE"}, {"prev", "REWIND_"}, {"next", "FF_"}};

        @Override void tecla(String k) throws Exception { control(new JSONObject().put("Cmd", "Click").put("DataOfCmd", "KEY_" + busca(k, K)).put("Option", "false").put("TypeOfRemote", "SendRemoteKey")); }
        @Override void texto(String x) throws Exception { control(new JSONObject().put("Cmd", Lazo.b64(x.getBytes("UTF-8"))).put("DataOfCmd", "base64").put("TypeOfRemote", "SendInputString")); }

        // Samsung solo tiene cursor en su navegador
        @Override void mueve(int x, int y) throws Exception { control(new JSONObject().put("Cmd", "Move").put("Position", new JSONObject().put("x", x).put("y", y).put("Time", "0")).put("TypeOfRemote", "ProcessMouseDevice")); }
        @Override void clic(int n) throws Exception { for (int i = 0; i < Math.max(1, n); i++) { if (i > 0) Thread.sleep(90); control(new JSONObject().put("Cmd", "LeftClick").put("TypeOfRemote", "ProcessMouseDevice")); } }

        @Override String app(String q) throws Exception {
            String[] f = famosa(q);
            if (f != null) for (String id : f[3].split(",")) if (!id.isEmpty() && lanza(id)) return f[0];
            while (w.espera(1) != null) { }
            w.manda("{\"method\":\"ms.channel.emit\",\"params\":{\"event\":\"ed.installedApp.get\",\"to\":\"host\"}}");
            for (long fin = System.currentTimeMillis() + 3000; ; ) {
                String x = w.espera(fin - System.currentTimeMillis());
                if (x == null) break;
                JSONObject j = new JSONObject(x);
                if (!j.optString("event").equals("ed.installedApp.get")) continue;
                JSONArray a = j.getJSONObject("data").getJSONArray("data");
                java.util.List<String[]> l = new java.util.ArrayList<String[]>();
                for (int i = 0; i < a.length(); i++) l.add(new String[] { a.getJSONObject(i).optString("name"), a.getJSONObject(i).optString("appId") });
                String[] m = parecida(l, q);
                if (m != null && lanza(m[1])) return m[0];
                break;
            }
            throw new Exception("No encontré «" + Reglas.corta(q, 30) + "» en la tele.");
        }

        private boolean lanza(String id) throws Exception { return id.matches("[\\w.-]{3,80}") && Dial.http("POST", "http://" + t.getString("h") + ":" + S_DATOS + "/api/v2/applications/" + id, null, "").e == 200; }
        @Override void video(String id) throws Exception { if (!t.has("apps")) throw new Exception("Esa tele no deja poner videos desde aquí. Abre YouTube con el control."); Dial.youtube(t, id); }
        @Override boolean abierta() { return w.abierto(); }
        @Override void cierra() { w.cierra(); }
    }

    // ---------- LG con webOS
    static final class Lg extends Linea {
        private Enchufe w, boton;
        private int num;
        private final JSONObject t;

        Lg(JSONObject t, long ms) throws Exception {
            this.t = t;
            String ip = t.getString("h");
            boolean llave = !t.optString("huella").isEmpty() || !t.optBoolean("vieja");
            if (llave) try { w = new Enchufe(ip, LG_LLAVE, true, t.optString("huella"), "/"); t.put("huella", w.huella); } catch (IOException e) { if (!t.optString("huella").isEmpty()) throw e; }
            if (w == null) { w = new Enchufe(ip, LG, false, "", "/"); t.put("vieja", true); }
            try {
                JSONArray p = new JSONArray();
                for (String x : "LAUNCH LAUNCH_WEBAPP APP_TO_APP CLOSE CONTROL_AUDIO CONTROL_INPUT_JOYSTICK CONTROL_INPUT_MEDIA_PLAYBACK CONTROL_INPUT_TV CONTROL_INPUT_TEXT CONTROL_MOUSE_AND_KEYBOARD CONTROL_POWER READ_APP_STATUS READ_INSTALLED_APPS READ_NETWORK_STATE READ_RUNNING_APPS READ_POWER_STATE".split(" ")) p.put(x);
                JSONObject r = new JSONObject().put("forcePairing", false).put("pairingType", "PROMPT").put("manifest", new JSONObject().put("manifestVersion", 1).put("permissions", p));
                if (!t.optString("k").isEmpty()) r.put("client-key", t.getString("k"));
                w.manda(new JSONObject().put("type", "register").put("id", "entra").put("payload", r).toString());
                for (long fin = System.currentTimeMillis() + ms; ; ) {
                    String x = w.espera(fin - System.currentTimeMillis());
                    if (x == null) throw new Exception("La tele no contestó. Acepta a Skycloude en el aviso que sale en ella.");
                    JSONObject j = new JSONObject(x);
                    if (j.optString("type").equals("registered")) { t.put("k", j.getJSONObject("payload").getString("client-key")); break; }
                    if (j.optString("type").equals("error")) throw new Exception("La tele no dejó entrar a Skycloude. Inténtalo otra vez y acepta en la tele.");
                }
            } catch (Exception e) { w.cierra(); throw e; }
        }

        JSONObject pide(String uri, JSONObject d) throws Exception {
            String id = "s" + ++num;
            JSONObject q = new JSONObject().put("type", "request").put("id", id).put("uri", "ssap://" + uri);
            if (d != null) q.put("payload", d);
            w.manda(q.toString());
            for (long fin = System.currentTimeMillis() + 5000; ; ) {
                String x = w.espera(fin - System.currentTimeMillis());
                if (x == null) throw new IOException("no contestó");
                JSONObject j = new JSONObject(x);
                if (!j.optString("id").equals(id)) continue;
                JSONObject p = j.optJSONObject("payload");
                if (j.optString("type").equals("error") || p != null && p.has("returnValue") && !p.optBoolean("returnValue")) throw new Exception("La tele no quiso hacer eso.");
                return p == null ? new JSONObject() : p;
            }
        }

        /** Para encenderla despues por la red hace falta su direccion. */
        void direccion() { try { JSONObject r = pide("com.webos.service.connectionmanager/getinfo", null); for (String k : new String[] { "wiredInfo", "wifiInfo" }) { JSONObject o = r.optJSONObject(k); if (o != null && !o.optString("macAddress").isEmpty()) t.put("mac", o.getString("macAddress")); } } catch (Exception e) { } }

        private static final String[][] K = {{"arriba", "UP"}, {"abajo", "DOWN"}, {"izquierda", "LEFT"}, {"derecha", "RIGHT"}, {"ok", "ENTER"}, {"atras", "BACK"}, {"inicio", "HOME"}, {"menu", "MENU"}, {"calla", "MUTE"}, {"pausa", "PAUSE"}, {"sigue", "PLAY"}, {"atrasa", "REWIND"}, {"adelanta", "FASTFORWARD"}, {"canalmas", "CHANNELUP"}, {"canalmenos", "CHANNELDOWN"}, {"entrada", "INPUT_HUB"}};
        private boolean pausado;

        @Override void tecla(String k) throws Exception {
            if (k.equals("sube")) { pide("audio/volumeUp", null); return; }
            if (k.equals("baja")) { pide("audio/volumeDown", null); return; }
            if (k.equals("apaga")) { pide("system/turnOff", null); return; }
            if (k.equals("alterna")) { pausado = !pausado; k = pausado ? "pausa" : "sigue"; }
            raton().manda("type:button\nname:" + busca(k, K) + "\n\n");
        }

        private Enchufe raton() throws Exception {
            if (boton == null || !boton.abierto()) {
                URI u = new URI(pide("com.webos.service.networkinput/getPointerInputSocket", null).getString("socketPath"));
                boolean s = "wss".equals(u.getScheme()); // siempre a la misma tele, diga lo que diga
                boton = new Enchufe(t.getString("h"), u.getPort() > 0 ? u.getPort() : s ? LG_LLAVE : LG, s, s ? t.optString("huella") : "", u.getRawPath() + (u.getRawQuery() == null ? "" : "?" + u.getRawQuery()));
            }
            return boton;
        }

        @Override void mueve(int x, int y) throws Exception { raton().manda("type:move\ndx:" + x + "\ndy:" + y + "\ndown:0\n\n"); }
        @Override void clic(int n) throws Exception { for (int i = 0; i < Math.max(1, n); i++) { if (i > 0) Thread.sleep(90); raton().manda("type:click\n\n"); } }
        @Override void rueda(int y) throws Exception { raton().manda("type:scroll\ndx:0\ndy:" + -y + "\n\n"); }

        @Override void texto(String x) throws Exception { pide("com.webos.service.ime/insertText", new JSONObject().put("text", x).put("replace", 0)); }

        @Override String app(String q) throws Exception {
            JSONArray a = pide("com.webos.applicationManager/listLaunchPoints", null).getJSONArray("launchPoints");
            java.util.List<String[]> l = new java.util.ArrayList<String[]>();
            for (int i = 0; i < a.length(); i++) l.add(new String[] { a.getJSONObject(i).optString("title"), a.getJSONObject(i).optString("id") });
            String[] f = famosa(q), m = parecida(l, f == null ? q : f[0]);
            if (m == null) throw new Exception("No encontré «" + Reglas.corta(q, 30) + "» en la tele.");
            pide("system.launcher/launch", new JSONObject().put("id", m[1]));
            return m[0];
        }

        @Override void video(String id) throws Exception { pide("system.launcher/launch", new JSONObject().put("id", "youtube.leanback.v4").put("params", new JSONObject().put("contentTarget", "https://www.youtube.com/tv?v=" + id))); }
        @Override boolean abierta() { return w.abierto(); }
        @Override void cierra() { w.cierra(); if (boton != null) boton.cierra(); }
    }

    // ---------- Roku, y las teles que lo traen (TCL, Hisense, Philips...)
    static final class Roku extends Linea {
        private final String u;
        Roku(JSONObject t) throws JSONException { u = "http://" + t.getString("h") + ":" + ROKU; }

        private void post(String v) throws Exception {
            Dial.Res r = Dial.http("POST", u + v, null, "");
            if (r.e == 401 || r.e == 403) throw new Exception("Tu Roku no deja controles por la red. En la tele: Configuración, Sistema, Configuración avanzada, Control por aplicaciones móviles, y elige Habilitado.");
            if (r.e < 200 || r.e > 299) throw new Exception("La tele no quiso hacer eso.");
        }

        private static final String[][] K = {{"arriba", "Up"}, {"abajo", "Down"}, {"izquierda", "Left"}, {"derecha", "Right"}, {"ok", "Select"}, {"atras", "Back"}, {"inicio", "Home"}, {"menu", "Info"}, {"apaga", "Power"}, {"duerme", "PowerOff"}, {"despierta", "PowerOn"}, {"sube", "VolumeUp"}, {"baja", "VolumeDown"}, {"calla", "VolumeMute"}, {"alterna", "Play"}, {"pausa", "Play"}, {"sigue", "Play"}, {"atrasa", "Rev"}, {"adelanta", "Fwd"}, {"canalmas", "ChannelUp"}, {"canalmenos", "ChannelDown"}, {"borra", "Backspace"}, {"intro", "Enter"}, {"entrada", "InputHDMI1"}};

        @Override void tecla(String k) throws Exception { post("/keypress/" + busca(k, K)); }
        @Override void texto(String t) throws Exception { for (int i = 0; i < t.length(); ) { int c = t.codePointAt(i); post("/keypress/Lit_" + URLEncoder.encode(new String(Character.toChars(c)), "UTF-8").replace("+", "%20")); i += Character.charCount(c); } }

        @Override String app(String q) throws Exception {
            java.util.List<String[]> l = new java.util.ArrayList<String[]>();
            Matcher m = Pattern.compile("<app id=\"([\\w.-]+)\"[^>]*>([^<]+)</app>").matcher(Dial.http("GET", u + "/query/apps", null, null).t);
            while (m.find()) l.add(new String[] { m.group(2).replace("&amp;", "&"), m.group(1) });
            String[] f = famosa(q), a = parecida(l, f == null ? q : f[0]);
            if (a == null) throw new Exception("No encontré «" + Reglas.corta(q, 30) + "» en la tele.");
            post("/launch/" + a[1]);
            return a[0];
        }

        @Override void video(String id) throws Exception { post("/launch/837?contentId=" + id + "&mediaType=movie"); }
        @Override boolean abierta() { return true; }
        @Override void cierra() { }
    }
}
