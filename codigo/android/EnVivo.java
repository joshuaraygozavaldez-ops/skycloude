package mx.vuelo.tres;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.accessibility.AccessibilityWindowInfo;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** El live: mientras el escenario esta abierto lee los comentarios que TikTok ensena en la pantalla, y nada mas.
 *  Creado por JOSHUARAY432 (@djjshf46) */
final class EnVivo {
    private static final Pattern JUNTO = Pattern.compile("^\\s*(?:\\d{1,3}\\s+)?([^:：\\n]{1,30}?)\\s*(?:[:：]\\s*|\\n+)(\\S[\\s\\S]{0,200})$");
    private static final Pattern AVISO = Pattern.compile("(?i).*\\b(?:se unio|se ha unido|joined|te siguio|followed|compartio|shared|le dio me gusta|liked|envio|sent|likes?|me gusta|viewers?|espectadores|seguir|follow|responder|reply)\\b.*");
    private static volatile boolean abierto, lee;
    private static final Map<String, Long> VISTO = new LinkedHashMap<String, Long>();

    private EnVivo() {}

    static boolean esTikTok(CharSequence p) { return p != null && p.toString().matches("com\\.zhiliaoapp\\.musically(?:\\.go)?|com\\.ss\\.android\\.ugc\\.(?:trill|aweme)(?:\\.go|\\.lite)?"); }

    static JSONObject pide(final Context c, String k, String v) throws JSONException {
        JSONObject r = new JSONObject();
        if (k.equals("empieza") || k.equals("para")) {
            abierto = k.equals("empieza");
            lee = abierto && v.equals("1");
            synchronized (VISTO) { VISTO.clear(); }
            if (c instanceof Activity) ((Activity) c).runOnUiThread(new Runnable() { @Override public void run() {
                android.view.Window w = ((Activity) c).getWindow();
                if (abierto) w.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON); else w.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
            } });
            return r.put("ok", true).put("t", lee && Servicio.yo == null ? "Para leer los comentarios activa el permiso, en Volar." : "");
        }
        if (k.equals("nuevos")) {
            JSONArray l = new JSONArray();
            if (abierto && lee && Servicio.yo != null) for (String[] q : nuevos(Servicio.yo)) l.put(new JSONObject().put("n", q[0]).put("t", q[1]));
            return r.put("ok", true).put("l", l);
        }
        if (k.equals("tiktok")) {
            for (String p : new String[] { "com.zhiliaoapp.musically", "com.ss.android.ugc.trill", "com.zhiliaoapp.musically.go" }) {
                Intent i = c.getPackageManager().getLaunchIntentForPackage(p);
                if (i != null) { c.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); return r.put("ok", true); }
            }
            return r.put("ok", false).put("t", "No encontré TikTok en este teléfono.");
        }
        return r.put("ok", false);
    }

    /** Los comentarios que no estaban la ultima vez que se vio la pantalla. */
    private static List<String[]> nuevos(Servicio s) {
        List<String[]> hay = new ArrayList<String[]>(), r = new ArrayList<String[]>();
        try {
            for (AccessibilityWindowInfo w : s.getWindows()) {
                AccessibilityNodeInfo n = w.getRoot();
                if (n != null && esTikTok(n.getPackageName())) junta(n, hay, 0);
            }
        } catch (RuntimeException e) { return r; }
        return filtra(hay, System.currentTimeMillis());
    }

    static List<String[]> filtra(List<String[]> hay, long ya) {
        List<String[]> r = new ArrayList<String[]>();
        synchronized (VISTO) {
            for (String[] q : hay) {
                String k = q[0] + "\n" + q[1];
                Long t = VISTO.remove(k);
                VISTO.put(k, ya); // mientras siga en la pantalla es el mismo
                if (t == null || ya - t > 20000) r.add(q);
            }
            for (Iterator<Long> i = VISTO.values().iterator(); VISTO.size() > 300 && i.hasNext(); ) { i.next(); i.remove(); }
        }
        return r;
    }

    private static void junta(AccessibilityNodeInfo n, List<String[]> r, int hondo) {
        if (n == null || hondo > 45 || r.size() > 60) return;
        String k = String.valueOf(n.getClassName());
        boolean lista = k.contains("RecyclerView") || k.contains("ListView");
        for (int i = 0; i < n.getChildCount(); i++) {
            AccessibilityNodeInfo h = n.getChild(i);
            if (h == null) continue;
            if (lista && h.isVisibleToUser()) {
                List<String> t = new ArrayList<String>();
                textos(h, t, 0);
                String[] q = lee(t);
                if (q != null) { r.add(q); continue; }
            }
            junta(h, r, hondo + 1);
        }
    }

    private static void textos(AccessibilityNodeInfo n, List<String> t, int hondo) {
        if (n == null || hondo > 12 || t.size() > 12) return;
        CharSequence x = n.getText();
        if (x == null || x.length() == 0) x = n.getChildCount() == 0 ? null : n.getContentDescription();
        if (x != null && x.toString().trim().length() > 0) t.add(x.toString().trim());
        for (int i = 0; i < n.getChildCount(); i++) textos(n.getChild(i), t, hondo + 1);
    }

    /** De lo escrito en un renglon saca quien y que. null si no es un comentario. */
    static String[] lee(List<String> t) {
        List<String> l = new ArrayList<String>();
        for (String x : t) if (!x.matches("(?i)[\\d.,kKmM%+x×\\s]+|(?:nv|lv|nivel|level)\\.?\\s*\\d+|no\\.?\\s*\\d+|top\\s*\\d+|.")) l.add(x);
        String n, c;
        if (l.isEmpty() || l.size() > 5) return null;
        Matcher m = JUNTO.matcher(l.get(0));
        if (m.matches()) { n = m.group(1); c = m.group(2); }
        else if (l.size() >= 2 && l.get(0).length() <= 30) { n = l.get(0); c = l.get(l.size() - 1); }
        else return null;
        n = n.replaceAll("^@|\\s*:$", "").trim();
        c = c.replaceAll("\\s+", " ").trim();
        if (n.isEmpty() || c.isEmpty() || n.equals(c)) return null;
        String p = Nuevo.llano(c);
        return p.length() < 46 && AVISO.matcher(p).matches() ? null : new String[] { n, c };
    }
}
