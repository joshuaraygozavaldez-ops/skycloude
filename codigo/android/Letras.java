package mx.vuelo.tres;

import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.media.session.MediaController;
import android.os.Handler;
import android.os.Looper;
import android.view.accessibility.AccessibilityNodeInfo;
import java.util.regex.Pattern;

/** Las letras que pega la persona para verlas en grande. La app no las baja de ningun lado ni las manda a nadie. */
final class Letras {
    private static final int LARGA = 14000, CUANTAS = 400;

    private Letras() {}

    private static SharedPreferences de(Context c) { return c.getSharedPreferences("letras", 0); }

    static String dame(Context c, String k) { return de(c).getString(k, ""); }

    static boolean cabe(String k, String t) { return !k.isEmpty() && k.length() <= 220 && t.length() <= LARGA; }

    static boolean pon(Context c, String k, String v) {
        String t = v.trim();
        SharedPreferences p = de(c);
        if (!cabe(k, t) || !p.contains(k) && p.getAll().size() >= CUANTAS) return false;
        SharedPreferences.Editor e = p.edit();
        if (t.isEmpty()) e.remove(k); else e.putString(k, t);
        e.apply();
        return true;
    }

    // ---------- la letra oficial, en la app de musica que esta sonando
    private static final Pattern LETRA = Pattern.compile("(?:ver |mostrar |abrir |show |view |open |see )?(?:la |the )?(?:letras?|lyrics)(?: de la cancion)?");

    /** Abre la cancion en su app (Spotify u otra) y toca donde dice «Letra». La letra se queda alla: aqui no se copia. */
    static String enLaApp(final Context c) {
        final MediaController m = Rola.permiso(c) ? Rola.cual(c) : null;
        if (m == null) return Rola.permiso(c) ? "Primero pon una canción en Spotify." : "Para abrir la letra necesito saber qué suena. Dame permiso aquí, en Música.";
        try {
            PendingIntent p = m.getSessionActivity();
            if (p != null) p.send();
            else c.startActivity(c.getPackageManager().getLaunchIntentForPackage(m.getPackageName()).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        } catch (Exception e) { return "No pude abrir la app de música."; }
        final Servicio s = Servicio.yo;
        if (s == null) return "";
        final Handler h = new Handler(Looper.getMainLooper());
        h.postDelayed(new Runnable() {
            int vez, baja;
            @Override public void run() {
                AccessibilityNodeInfo r = s.getRootInActiveWindow();
                boolean ahi = r != null && m.getPackageName().contentEquals(String.valueOf(r.getPackageName()));
                if (ahi && toca(r, 0)) return;
                if (ahi && vez > 1 && baja < 3 && desplaza(r, 0)) baja++;
                if (++vez < 11) h.postDelayed(this, 650);
                else s.nota("No encontré la letra de esta canción. Búscala más abajo en la pantalla.", "paso");
            }
        }, 1100);
        return "";
    }

    static boolean esLetra(CharSequence t) { return t != null && t.length() < 40 && LETRA.matcher(Nuevo.llano(t.toString())).matches(); }

    private static boolean toca(AccessibilityNodeInfo n, int hondo) {
        if (n == null || hondo > 50) return false;
        if (n.isVisibleToUser() && (esLetra(n.getText()) || esLetra(n.getContentDescription()))) {
            AccessibilityNodeInfo q = n;
            for (int i = 0; i < 5 && q != null; i++, q = q.getParent()) if (q.isClickable()) return q.performAction(AccessibilityNodeInfo.ACTION_CLICK);
        }
        for (int i = 0; i < n.getChildCount(); i++) if (toca(n.getChild(i), hondo + 1)) return true;
        return false;
    }

    private static boolean desplaza(AccessibilityNodeInfo n, int hondo) {
        if (n == null || hondo > 50) return false;
        if (n.isScrollable() && n.isVisibleToUser() && !String.valueOf(n.getClassName()).contains("Pager") && n.performAction(AccessibilityNodeInfo.ACTION_SCROLL_FORWARD)) return true;
        for (int i = 0; i < n.getChildCount(); i++) if (desplaza(n.getChild(i), hondo + 1)) return true;
        return false;
    }
}
