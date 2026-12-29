package mx.vuelo.tres;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Color;

/** Los colores de la cancion que suena, sacados de su portada. Los usan las orillas y el fondo de pantalla. */
final class Ambiente {
    static final int[] NOCHE = {0xFF6E55D6, 0xFFFF7EB6, 0xFF4FD8B8};
    static volatile int[] col = NOCHE;
    static volatile float fuerza;
    static volatile long golpe;
    private static volatile String de = "";
    private static volatile long visto;

    private Ambiente() {}

    static boolean apagado(Context c) { return Cfg.de(c).getBoolean("sinambiente", false); }

    /** Se llama seguido; solo mira la portada si cambio la cancion. */
    static void mira(Context c, long ya) {
        if (ya - visto < 2000) return;
        visto = ya;
        String t = Rola.clave(c);
        if (t.equals(de)) return;
        de = t;
        Bitmap b = t.isEmpty() ? null : Rola.bitmap(c);
        col = b == null ? NOCHE : saca(b);
    }

    static int[] saca(Bitmap b) {
        Bitmap m = Bitmap.createScaledBitmap(b, 8, 8, true);
        int[] p = new int[64];
        m.getPixels(p, 0, 8, 0, 0, 8, 8);
        return elige(p);
    }

    /** Los tres colores mas vivos que no se parezcan entre si; si la portada es gris, tonos de ese gris con algo de color. */
    static int[] elige(int[] p) {
        int[] r = new int[3];
        float[] h = new float[3], q = new float[3];
        for (int n = 0; n < 3; n++) {
            float mejor = -1;
            for (int x : p) {
                Color.colorToHSV(x, q);
                float lejos = 1;
                for (int i = 0; i < n; i++) { float d = Math.abs(q[0] - h[i]); lejos = Math.min(lejos, Math.min(d, 360 - d) / 70); }
                float v = (.15f + q[1]) * (.25f + q[2]) * (.12f + lejos);
                if (v > mejor) { mejor = v; r[n] = x; h[n] = q[0]; }
            }
            Color.colorToHSV(r[n], q);
            q[1] = Math.min(1, Math.max(.35f, q[1] * 1.15f));
            q[2] = Math.max(.6f, q[2]);
            r[n] = 0xFF000000 | Color.HSVToColor(q);
        }
        return r;
    }
}
