package mx.vuelo.tres;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffColorFilter;
import android.graphics.RectF;
import android.util.Base64;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;

/** La flecha con la imagen de la persona. La pantalla la manda ya recortada; se guarda solo en este telefono. */
final class Tuya {
    private static final float MARGEN = .06f; // igual que en comun.js: la punta esta a este tanto de la esquina
    private static volatile Bitmap b;
    private static volatile int puesta;
    private static final Paint P = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.ANTI_ALIAS_FLAG);
    private static final RectF R = new RectF();
    private static final PorterDuffColorFilter SOMBRA = new PorterDuffColorFilter(0xFF0C0817, PorterDuff.Mode.SRC_IN), LUZ = new PorterDuffColorFilter(0xFFFFFFFF, PorterDuff.Mode.SRC_IN);

    private Tuya() {}

    private static File archivo(Context c) { return new File(c.getFilesDir(), "flecha.png"); }

    /** Se llama seguido: solo vuelve a leer la imagen cuando cambio. */
    static void mira(Context c) {
        if (c == null) return;
        SharedPreferences p = Cfg.de(c);
        int n = p.getBoolean("mia", false) ? p.getInt("flecha", 0) : 0;
        if (n == puesta) return;
        b = n == 0 ? null : BitmapFactory.decodeFile(archivo(c).getPath());
        puesta = n;
    }

    static boolean guarda(Context c, String dato) {
        if (!aDisco(c, dato, "flecha")) return false;
        SharedPreferences p = Cfg.de(c);
        p.edit().putInt("flecha", p.getInt("flecha_n", 0) + 1).putInt("flecha_n", p.getInt("flecha_n", 0) + 1).putBoolean("mia", true).apply();
        return true;
    }

    /** Revisa que de verdad sea una imagen cuadrada y chica, y la guarda con ese nombre. */
    static boolean aDisco(Context c, String dato, String nombre) {
        String pre = "data:image/png;base64,";
        if (!dato.startsWith(pre) || dato.length() > 700000) return false;
        try {
            byte[] v = Base64.decode(dato.substring(pre.length()), Base64.DEFAULT);
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inJustDecodeBounds = true; // primero el tamano, antes de abrirla entera
            BitmapFactory.decodeByteArray(v, 0, v.length, o);
            if (o.outWidth != o.outHeight || o.outWidth < 32 || o.outWidth > 512) return false;
            Bitmap m = BitmapFactory.decodeByteArray(v, 0, v.length);
            if (m == null) return false;
            File f = new File(c.getFilesDir(), nombre + ".png"), t = new File(c.getFilesDir(), nombre + ".tmp");
            FileOutputStream s = new FileOutputStream(t);
            boolean ok;
            try { ok = m.compress(Bitmap.CompressFormat.PNG, 100, s); } finally { s.close(); }
            return ok && t.renameTo(f);
        } catch (IOException e) { return false; } catch (IllegalArgumentException e) { return false; }
    }

    static void borra(Context c) {
        archivo(c).delete();
        Cfg.de(c).edit().remove("flecha").putBoolean("mia", false).apply();
    }

    /** La imagen para la pantalla de la app, o "". */
    static String dato(Context c) { return leeDisco(archivo(c)); }

    static String leeDisco(File f) {
        try {
            InputStream s = new FileInputStream(f);
            try {
                ByteArrayOutputStream o = new ByteArrayOutputStream();
                byte[] v = new byte[8192];
                for (int n; (n = s.read(v)) > 0 && o.size() < 700000; ) o.write(v, 0, n);
                return "data:image/png;base64," + Base64.encodeToString(o.toByteArray(), Base64.NO_WRAP);
            } finally { s.close(); }
        } catch (IOException e) { return ""; }
    }

    /** Dibuja la flecha con la punta en 0,0. Devuelve false si toca pintar la de siempre. Solo se llama al dibujar. */
    static boolean pinta(Canvas c, float s, float alfa, float luz, boolean sombra) {
        Bitmap m = b;
        if (m == null) return false;
        float q = s / (1 - 2 * MARGEN), d = -q * MARGEN;
        if (sombra) for (int i = 3; i > 0; i--) uno(c, m, d - .012f * s * i, d + .02f * s * i, q * (1 + .012f * i), .13f * alfa, SOMBRA);
        uno(c, m, d, d, q, alfa, null);
        if (luz > .01f) uno(c, m, d, d, q, luz * alfa, LUZ);
        return true;
    }

    private static void uno(Canvas c, Bitmap m, float x, float y, float q, float alfa, PorterDuffColorFilter f) {
        R.set(x, y, x + q, y + q);
        P.setColorFilter(f);
        P.setAlpha(Math.max(0, Math.min(255, (int) (255 * alfa))));
        c.drawBitmap(m, null, R, P);
    }
}
