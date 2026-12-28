package mx.vuelo.tres;

import android.content.Context;
import android.content.SharedPreferences;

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
}
