package mx.vuelo.tres;

import android.app.Activity;
import android.content.ClipData;
import android.content.Context;
import android.content.Intent;
import android.database.Cursor;
import android.net.Uri;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebView;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** Deja elegir fotos, videos y canciones. No necesita ningun permiso: la persona elige y Android presta solo eso.
 *  La pantalla ve los archivos por su cuenta; aqui se recuerda cual es cual para poder hacer el video. */
final class Fotos extends WebChromeClient {
    private static final int PIDE = 4433;
    private static ValueCallback<Uri[]> espera;
    private static final ConcurrentHashMap<String, Uri> SABE = new ConcurrentHashMap<String, Uri>();
    private static volatile List<String> ultimos = new ArrayList<String>();
    private static int cuenta;
    private final Activity a;

    Fotos(Activity a) { this.a = a; }

    /** La camara, solo para la pantalla de la propia app y solo si la persona ya dio el permiso. El microfono no se da por aqui. */
    @Override public void onPermissionRequest(android.webkit.PermissionRequest p) {
        String[] r = p.getResources();
        if (r.length == 1 && r[0].equals("android.webkit.resource.VIDEO_CAPTURE") && "vuelo.local".equals(p.getOrigin().getHost()) && Camara.permiso(a)) p.grant(r); else p.deny();
    }

    @Override public boolean onShowFileChooser(WebView w, ValueCallback<Uri[]> r, FileChooserParams p) {
        if (espera != null) { ValueCallback<Uri[]> v = espera; espera = null; v.onReceiveValue(null); }
        try {
            List<String> t = new ArrayList<String>();
            for (String x : p.getAcceptTypes()) for (String y : x.split(",")) if (y.trim().matches("(image|video|audio)/\\*")) t.add(y.trim());
            if (t.isEmpty()) t.add("image/*");
            Intent i = new Intent(Intent.ACTION_GET_CONTENT).addCategory(Intent.CATEGORY_OPENABLE).setType(t.size() == 1 ? t.get(0) : "*/*").putExtra(Intent.EXTRA_ALLOW_MULTIPLE, p.getMode() == FileChooserParams.MODE_OPEN_MULTIPLE);
            if (t.size() > 1) i.putExtra(Intent.EXTRA_MIME_TYPES, t.toArray(new String[0]));
            a.startActivityForResult(i, PIDE);
            espera = r;
            return true;
        } catch (RuntimeException e) { return false; }
    }

    /** Lo llama Principal cuando la persona ya eligio, o cuando se arrepintio. */
    static void resultado(int pide, int como, Intent d) {
        if (pide != PIDE || espera == null) return;
        ValueCallback<Uri[]> r = espera;
        espera = null;
        List<Uri> l = new ArrayList<Uri>();
        if (como == Activity.RESULT_OK && d != null) {
            ClipData c = d.getClipData();
            if (c != null) for (int i = 0; i < c.getItemCount() && i < 40; i++) { Uri u = c.getItemAt(i).getUri(); if (u != null) l.add(u); }
            if (l.isEmpty() && d.getData() != null) l.add(d.getData());
        }
        List<String> n = new ArrayList<String>();
        for (Uri u : l) n.add(recuerda(u));
        ultimos = n;
        r.onReceiveValue(l.isEmpty() ? null : l.toArray(new Uri[0]));
    }

    static String recuerda(Uri u) { String k = "a" + ++cuenta; SABE.put(k, u); return k; }

    static Uri de(String id) { return id == null ? null : SABE.get(id); }

    /** Los que se acaban de elegir, en el mismo orden en que los recibe la pantalla. */
    static JSONArray elegidos(Context c) throws JSONException {
        JSONArray l = new JSONArray();
        for (String k : ultimos) {
            String n = "";
            try { Cursor q = c.getContentResolver().query(SABE.get(k), new String[] { "_display_name" }, null, null, null); if (q != null) { if (q.moveToFirst() && q.getString(0) != null) n = q.getString(0); q.close(); } } catch (RuntimeException e) { }
            l.put(new JSONObject().put("id", k).put("n", n));
        }
        return l;
    }
}
