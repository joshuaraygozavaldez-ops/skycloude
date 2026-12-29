package mx.vuelo.tres;

import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.Uri;
import org.json.JSONException;
import org.json.JSONObject;

/** La VPN: abre Orbot, que es gratis y sale por muchos paises, y dice de verdad si esta prendida y desde que pais sales.
 *  Skycloude no pasa tu internet por ningun lado. Creado por JOSHUARAY432 (@djjshf46) */
final class Viaje {
    static final String ORBOT = "org.torproject.android", PROTON = "ch.protonvpn.android";

    private Viaje() {}

    static boolean puesta(Context c) {
        try {
            ConnectivityManager m = (ConnectivityManager) c.getSystemService(Context.CONNECTIVITY_SERVICE);
            for (Network n : m.getAllNetworks()) { NetworkCapabilities q = m.getNetworkCapabilities(n); if (q != null && q.hasTransport(NetworkCapabilities.TRANSPORT_VPN)) return true; }
        } catch (RuntimeException e) { }
        return false;
    }

    private static boolean hay(Context c, String p) { return c.getPackageManager().getLaunchIntentForPackage(p) != null; }

    static JSONObject pide(Context c, String k) throws JSONException {
        JSONObject r = new JSONObject();
        if (k.equals("como")) return r.put("ok", true).put("puesta", puesta(c)).put("orbot", hay(c, ORBOT)).put("proton", hay(c, PROTON));
        if (k.equals("orbot") || k.equals("proton")) return r.put("ok", abre(c, k.equals("orbot") ? ORBOT : PROTON));
        if (k.equals("ajustes")) try { c.startActivity(new Intent("android.net.vpn.SETTINGS").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); return r.put("ok", true); } catch (RuntimeException e) { return r.put("ok", false); }
        return r.put("ok", false);
    }

    /** La abre si ya esta; si no, su pagina en la tienda, para que la persona la instale. */
    static boolean abre(Context c, String p) {
        Intent i = c.getPackageManager().getLaunchIntentForPackage(p);
        try {
            if (i == null) i = new Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=" + p));
            c.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            return true;
        } catch (ActivityNotFoundException e) {
            try { c.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse("https://play.google.com/store/apps/details?id=" + p)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); return true; } catch (RuntimeException f) { return false; }
        } catch (RuntimeException e) { return false; }
    }

    /** El pais desde el que te ve internet, en dos letras. Solo se pregunta cuando la persona lo pide. */
    static JSONObject pais(Context c) throws JSONException {
        JSONObject r = new JSONObject().put("puesta", puesta(c));
        try {
            Servidor.Res x = Servidor.http("GET", "https://www.cloudflare.com/cdn-cgi/trace", null, null);
            java.util.regex.Matcher m = java.util.regex.Pattern.compile("(?m)^loc=([A-Z0-9]{2})$").matcher(x.t);
            if (x.e == 200 && m.find()) return r.put("ok", true).put("pais", m.group(1));
        } catch (java.io.IOException e) { }
        return r.put("ok", false);
    }
}
