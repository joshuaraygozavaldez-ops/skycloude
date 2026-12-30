package mx.vuelo.tres;

import java.io.File;
import java.net.Socket;
import java.nio.file.Files;
import java.util.Arrays;
import org.json.JSONObject;

/** El control de la tele contra las teles de mentira de teles.py, con el codigo ya armado del APK. */
public final class PruebaTeles {
    static int bien, mal;
    static void igual(String q, Object a, Object b) { if (String.valueOf(a).equals(String.valueOf(b))) bien++; else { mal++; System.out.println("MAL " + q + "\n  dio    " + a + "\n  quería " + b); } }
    static String apunte;
    static void llego(String t) throws Exception { for (int i = 0; i < 30; i++) { if (new String(Files.readAllBytes(new File(apunte).toPath()), "UTF-8").contains(t + "\n")) { bien++; return; } Thread.sleep(50); } mal++; System.out.println("MAL no llegó: " + t); }
    interface Cosa { void va() throws Exception; }
    static String falla(Cosa c) { try { c.va(); return "nada"; } catch (Exception e) { return e.getMessage(); } }

    public static void main(String[] a) throws Exception {
        apunte = a[0];
        // ---------- Google TV
        JSONObject yo = Tls.credencial();
        Tls.certificado(yo).verify(Tls.certificado(yo).getPublicKey());
        Tls.certificado(yo).checkValidity();
        igual("certificado", Tls.certificado(yo).getSubjectX500Principal().getName(), "CN=Skycloude");
        Gtv.JUNTAR = 16467;
        Gtv.Junta j = new Gtv.Junta("127.0.0.1", yo, "Skycloude");
        String c = new String(Files.readAllBytes(new File(apunte + ".codigo").toPath()), "UTF-8");
        final Gtv.Junta jf = j;
        igual("código corto", falla(() -> jf.codigo("12")), "Son 6 letras o números, de la A a la F.");
        String otro = (c.charAt(0) == 'A' ? "B" : "A") + c.substring(1);
        igual("código malo", falla(() -> jf.codigo(otro)), "Ese no es el código. Revísalo: lleva letras de la A a la F.");
        String h = j.codigo(c.toLowerCase().substring(0, 3) + " " + c.substring(3));
        igual("huella", h.length(), 64);
        llego("gtv pide atvremote Skycloude");
        llego("gtv juntos ");
        JSONObject t = new JSONObject().put("h", "127.0.0.1").put("p", 16466).put("huella", h);
        Gtv g = new Gtv(t, yo);
        igual("apagada", g.prendida, false);
        for (String k : "arriba abajo izquierda derecha ok atras inicio menu apaga sube baja calla alterna atrasa adelanta prev next canalmas canalmenos entrada".split(" ")) g.tecla(k);
        g.texto("Hola ñ 😀");
        g.video("dQw4w9WgXcQ");
        igual("app", g.app("disney plus"), "Disney+");
        igual("app rara", falla(() -> g.app("mi banco")), "No sé abrir «mi banco» desde aquí. Búscala con las flechas del control.");
        for (String k : new String[] { "puede 614", "activo 614", "latido 77", "tecla KEYCODE_DPAD_UP 3", "tecla KEYCODE_DPAD_CENTER 3", "tecla KEYCODE_POWER 3", "tecla KEYCODE_VOLUME_MUTE 3", "tecla KEYCODE_TV_INPUT 3", "escribe 5 9 1 9 Hola ñ 😀", "abre https://www.youtube.com/watch?v=dQw4w9WgXcQ", "abre market://launch?id=com.disney.disneyplus" }) llego("gtv " + k);
        igual("enfrente", g.enfrente, "com.netflix.ninja");
        g.cierra();
        igual("cerrada", g.abierta(), false);
        igual("otra tele con la misma dirección", falla(() -> new Gtv(new JSONObject(t.toString()).put("p", 16468), yo)), "Tu tele ya no reconoce este teléfono. Quítala de la lista y júntala otra vez.");
        igual("un teléfono que no conoce", falla(() -> new Gtv(t, Tls.credencial())), "Tu tele ya no reconoce este teléfono. Quítala de la lista y júntala otra vez.");

        // ---------- buscar y saber la marca
        Dial.GRUPO = "127.0.0.1"; Dial.PUERTO = 11900; Marcas.ROKU = 18060; Marcas.S_DATOS = 18001; Marcas.S_LLAVE = 18002; Marcas.LG_LLAVE = 13001; Marcas.LG = 13000;
java.util.List<JSONObject> hay = Dial.busca(900);
        igual("busca una, y no le hace caso a la de internet", hay.size(), 1);
        JSONObject u = hay.get(0);
        igual("busca", u.getString("n") + "|" + u.getString("marca") + "|" + u.getString("h") + "|" + u.getString("apps") + "|" + u.getString("son"), "Tele Vieja|Marca X|127.0.0.1|http://127.0.0.1:18100/apps/|http://127.0.0.1:18100/son");
        JSONObject r = new JSONObject().put("h", "127.0.0.1").put("t", "dial").put("n", "TV").put("marca", "Roku"), s = new JSONObject().put("h", "127.0.0.1").put("t", "dial").put("marca", "Samsung Electronics").put("n", "[TV] Sala"), l = new JSONObject().put("h", "127.0.0.1").put("t", "dial").put("marca", "LG Electronics.").put("n", "[LG] webOS TV");
        Marcas.mira(r); Marcas.mira(s); Marcas.mira(l);
        igual("es roku", r.getString("t") + r.getString("n"), "rokuRoku de la sala");
        igual("es samsung", s.getString("t") + s.getString("mac"), "samsungaa:bb:cc:dd:ee:ff");
        igual("es lg", l.getString("t"), "lg");

        // ---------- Roku
        Linea q = new Marcas.Roku(r);
        q.tecla("ok"); q.tecla("sube"); q.texto("a ñ");
        igual("app roku", q.app("disney"), "Disney Plus");
        q.video("dQw4w9WgXcQ");
        for (String k : new String[] { "/keypress/Select ", "/keypress/VolumeUp ", "/keypress/Lit_a ", "/keypress/Lit_%20 ", "/keypress/Lit_%C3%B1 ", "/launch/291097 ", "/launch/837?contentId=dQw4w9WgXcQ&mediaType=movie " }) llego("http 18060 " + k);

        // ---------- Samsung
        s.put("apps", "http://127.0.0.1:18100/apps/");
        Linea m = new Marcas.Samsung(s, 3000);
        igual("llave samsung", s.getString("k"), "12345678");
        m.tecla("izquierda"); m.texto("hola"); m.clic(2); m.mueve(3, -4);
        igual("netflix samsung", m.app("netflix"), "Netflix");
        igual("app por nombre", m.app("mi app rara"), "Mi App Rara");
        igual("app que no hay", falla(() -> m.app("zoologico")), "No encontré «zoologico» en la tele.");
        m.video("dQw4w9WgXcQ");
        llego("samsung entra /api/v2/channels/samsung.remote.control?name=U2t5Y2xvdWRl");
        llego("samsung ms.remote.control {\"Cmd\": \"Click\", \"DataOfCmd\": \"KEY_LEFT\", \"Option\": \"false\", \"TypeOfRemote\": \"SendRemoteKey\"}");
        llego("samsung ms.remote.control {\"Cmd\": \"aG9sYQ==\", \"DataOfCmd\": \"base64\", \"TypeOfRemote\": \"SendInputString\"}");
        llego("http 18001 /api/v2/applications/3201907018807 ");
        m.cierra();
        new Marcas.Samsung(s, 3000).cierra();
        llego("samsung entra /api/v2/channels/samsung.remote.control?name=U2t5Y2xvdWRl&token=12345678");
        igual("samsung dice que no", falla(() -> new Marcas.Samsung(new JSONObject(s.toString()).put("k", "mala"), 3000)).startsWith("La tele no dejó entrar"), true);
        igual("samsung con otra huella", falla(() -> new Marcas.Samsung(new JSONObject(s.toString()).put("huella", "00"), 3000)) != "nada", true);

        // ---------- LG
        Marcas.Lg w = new Marcas.Lg(l, 3000);
        igual("llave lg", l.getString("k"), "llave-lg");
        w.direccion();
        igual("mac lg", l.getString("mac"), "11:22:33:44:55:66");
        w.tecla("arriba"); w.tecla("sube"); w.mueve(12, -7); w.clic(2); w.rueda(30); w.texto("hola");
        igual("app lg", w.app("disney"), "Disney+");
        w.video("dQw4w9WgXcQ");
        for (String k : new String[] { "lg boton type:button name:UP", "lg boton type:move dx:12 dy:-7 down:0", "lg boton type:click", "lg boton type:scroll dx:0 dy:-30", "lg request ssap://audio/volumeUp ", "lg request ssap://com.webos.service.ime/insertText {\"replace\": 0, \"text\": \"hola\"}", "lg request ssap://system.launcher/launch {\"id\": \"com.disney.disneyplus-prod\"}", "lg request ssap://system.launcher/launch {\"id\": \"youtube.leanback.v4\", \"params\": {\"contentTarget\": \"https://www.youtube.com/tv?v=dQw4w9WgXcQ\"}}" }) llego(k);
        w.cierra();
        new Marcas.Lg(l, 3000).cierra();
        llego("lg register  llave-lg");

        // ---------- Chromecast
        JSONObject cc = new JSONObject().put("h", "127.0.0.1").put("p", 18009);
        Linea x = new Otras.Cast(cc);
        x.tecla("sube");
        llego("cast receiver-0 PONG {}");
        llego("cast receiver-0 SET_VOLUME {\"volume\": {\"level\": 0.45}}");
        igual("sin nada puesto", falla(() -> x.tecla("ok")), "La tele no tiene nada puesto.");
        Cromo y = new Cromo("127.0.0.1", 18009, 8000);
        igual("pantalla", y.pantalla(), "pantalla-de-prueba");
        y.media("alterna", 0); y.media("alterna", 0); y.media("salta", -30);
        y.cierra();
        llego("cast app-1 PAUSE {\"mediaSessionId\": 3}"); llego("cast app-1 PLAY {\"mediaSessionId\": 3}"); llego("cast app-1 SEEK {\"currentTime\": 70, \"mediaSessionId\": 3}");

        // ---------- una que solo tiene DIAL y volumen
        JSONObject d = Dial.busca(900).get(0);
        Linea z = new Otras.Simple(d);
        z.tecla("sube"); z.video("dQw4w9WgXcQ"); z.tecla("inicio");
        llego("http 18100 /son SetVolume Master</Channel><DesiredVolume>34</DesiredVolume>");
        llego("http borra /apps/YouTube/run");
        igual("sin flechas", falla(() -> z.tecla("ok")), "Esa tele solo me deja poner YouTube y mover el volumen.");
        igual("nada fuera de la casa", falla(() -> Dial.http("GET", "http://8.8.8.8/", null, null)), "fuera de la casa");
        igual("ni con llave", falla(() -> Tls.abre("8.8.8.8", 443, null, "", 1000)), "fuera de la casa");
        System.out.println("\nteles: " + bien + " bien, " + mal + " mal");
        System.exit(mal > 0 ? 1 : 0);
    }
}
