package mx.vuelo.tres;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Shader;
import android.os.SystemClock;
import java.io.File;

/** Como se viste lo que flota sobre el telefono: el color que elige la persona, su imagen en el boton y como gira.
 *  Creado por JOSHUARAY432 (@djjshf46) */
final class Traje {
    static final int MIO = 10; // el lugar del color propio en las listas de Motor
    static final int QUIETO = 0, DESPACIO = 1, RITMO = 2, MONEDA = 3, RAPIDO = 4, PAPEL = 5;
    private static final int CUADROS = 60, COLS = 10;
    static volatile String de = ""; // de que color son los cuadritos del avion de papel
    private static volatile Bitmap tira;
    private static final android.graphics.Rect DE = new android.graphics.Rect();
    private static final android.graphics.RectF A = new android.graphics.RectF();
    static volatile int gira;
    private static volatile boolean arco;
    private static volatile Bitmap foto;
    private static volatile int puesta;
    private static String color = "";
    private static final Paint P = new Paint(Paint.ANTI_ALIAS_FLAG), F = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private static final Path H = new Path();
    private static final Matrix M = new Matrix();
    private static final float[] AVION = {0, 0, 1, .5f, .62f, .6f, .66f, .92f, .5f, .72f, .44f, 1}, ALA = {0, 0, 1, .5f, .62f, .6f}, ALA2 = {0, 0, .5f, .72f, .44f, 1}, PLIEGUE = {0, 0, .62f, .6f, .5f, .72f}, FLECHA = {0, 0, 1, .42f, .53f, .56f, .36f, 1};
    private static BitmapShader tela;

    private Traje() {}

    private static File archivo(Context c) { return new File(c.getFilesDir(), "boton.png"); }

    static void mira(Context c) {
        if (c == null) return;
        SharedPreferences p = Cfg.de(c);
        String t = p.getString("tirade", "");
        gira = Math.max(0, Math.min(PAPEL, p.getInt("gira", Nuevo.ligero(c) ? QUIETO : t.isEmpty() ? DESPACIO : PAPEL)));
        if (!t.equals(de) || gira == PAPEL && tira == null && !t.isEmpty()) {
            tira = t.isEmpty() || gira != PAPEL ? null : BitmapFactory.decodeFile(new File(c.getFilesDir(), "tira.png").getPath());
            de = t;
        }
        if (gira != PAPEL) tira = null;
        String k = p.getString("colorp", "");
        if (!k.equals(color)) {
            color = k;
            arco = k.equals("arco");
            if (k.matches("#[0-9A-Fa-f]{6}")) tine(Color.parseColor(k));
        }
        int n = p.getInt("botimg", 0);
        if (n == puesta) return;
        foto = n == 0 ? null : BitmapFactory.decodeFile(archivo(c).getPath());
        tela = null;
        puesta = n;
    }

    private static int mezcla(int a, int b, float t) {
        int r = 0xFF000000;
        for (int i = 0; i < 24; i += 8) r |= Math.round((a >> i & 255) * (1 - t) + (b >> i & 255) * t) << i;
        return r;
    }

    private static void tine(int k) { Motor.COLOR[MIO] = k; Motor.SOMBRA[MIO] = mezcla(k, 0xFF120818, .38f); Motor.BRILLO[MIO] = mezcla(k, 0xFFFFFFFF, .7f); }

    /** Con arcoiris el color camina solo: se pone al dia cada vez que algo se pinta. */
    static void vive() { if (arco) tine(Color.HSVToColor(new float[] { SystemClock.uptimeMillis() / 40f % 360, .58f, 1 })); }

    static boolean vivo(int col) { return arco && col == MIO; }

    // ---------- lo que pide la pantalla
    static String pon(Context c, String k, String v) {
        SharedPreferences p = Cfg.de(c);
        if (k.equals("gira") && v.matches("[0-5]")) p.edit().putInt("gira", v.charAt(0) - '0').apply();
        else if (k.equals("color") && v.matches("arco|#[0-9A-Fa-f]{6}")) p.edit().putString("colorp", v).putInt("color", MIO).apply();
        else if (k.matches("tira[\\w#]{1,8}")) {
            if (!guardaTira(c, v)) return "Esa imagen no la pude leer.";
            tira = null;
            de = "";
            p.edit().putString("tirade", k.substring(4)).apply();
        }
        else if (k.equals("foto") && v.isEmpty()) { archivo(c).delete(); p.edit().putInt("botimg", 0).apply(); }
        else if (k.equals("foto")) {
            if (!Tuya.aDisco(c, v, "boton")) return "Esa imagen no la pude leer.";
            int n = p.getInt("botimg_n", 0) + 1;
            p.edit().putInt("botimg", n).putInt("botimg_n", n).apply();
        } else return "Eso no lo conozco.";
        return "";
    }

    static String dato(Context c) { return Tuya.leeDisco(archivo(c)); }

    private static boolean guardaTira(Context c, String v) {
        String pre = "data:image/png;base64,";
        if (!v.startsWith(pre) || v.length() > 9000000) return false;
        try {
            byte[] b = android.util.Base64.decode(v.substring(pre.length()), android.util.Base64.DEFAULT);
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inJustDecodeBounds = true;
            BitmapFactory.decodeByteArray(b, 0, b.length, o);
            if (o.outWidth != COLS * 144 || o.outHeight != CUADROS / COLS * 144) return false;
            File t = new File(c.getFilesDir(), "tira.tmp");
            java.io.FileOutputStream s = new java.io.FileOutputStream(t);
            try { s.write(b); } finally { s.close(); }
            return t.renameTo(new File(c.getFilesDir(), "tira.png"));
        } catch (java.io.IOException e) { return false; } catch (IllegalArgumentException e) { return false; }
    }

    // ---------- pintar
    /** El avion de papel de verdad, dando la vuelta. ang: hacia donde va, en grados. false si todavia no hay cuadritos. */
    static boolean avion(Canvas c, float r, float ang) {
        Bitmap b = tira;
        if (b == null) return false;
        float q = ((ang % 360) + 360) % 360 / 360 * CUADROS;
        int i = (int) q % CUADROS;
        cuadrito(c, b, i, r, 255);
        cuadrito(c, b, (i + 1) % CUADROS, r, (int) (255 * (q - (int) q)));
        return true;
    }

    private static void cuadrito(Canvas c, Bitmap b, int i, float r, int alfa) {
        int l = b.getWidth() / COLS;
        DE.set(i % COLS * l, i / COLS * l, (i % COLS + 1) * l, (i / COLS + 1) * l);
        A.set(-r, -r, r, r);
        F.setShader(null);
        F.setAlpha(alfa);
        c.drawBitmap(b, DE, A, F);
    }

    private static void traza(Canvas c, float[] f, float s) {
        H.reset();
        H.moveTo(f[0] * s, f[1] * s);
        for (int i = 2; i < f.length; i += 2) H.lineTo(f[i] * s, f[i + 1] * s);
        H.close();
        c.drawPath(H, P);
    }

    private static void lleno(int k, float alfa) { P.setStyle(Paint.Style.FILL); P.setShader(null); P.setColor(k); P.setAlpha((int) (255 * alfa)); }

    /** La flecha con la punta en 0,0. false si toca pintar la de siempre. Solo se llama al dibujar. */
    static boolean pinta(Canvas c, float s, int col, boolean avion, float alfa, float luz, boolean sombra) {
        if (Tuya.pinta(c, s, alfa, luz, sombra)) return true;
        if (col != MIO) return false; // el dibujo de siempre guarda sus colores y no se entera cuando este cambia
        vive();
        int k = Motor.COLOR[MIO], o = Motor.SOMBRA[MIO];
        Shader b = new LinearGradient(0, 0, s, s, new int[] { Motor.BRILLO[MIO], k, o }, new float[] { 0, .35f, 1 }, Shader.TileMode.CLAMP);
        P.setStrokeJoin(Paint.Join.ROUND);
        if (sombra) for (int i = 5; i > 0; i--) {
            c.save();
            c.translate(0, .022f * s * i);
            P.setStyle(Paint.Style.STROKE); P.setShader(null); P.setColor(0xFF0C0817); P.setAlpha((int) (17 * alfa)); P.setStrokeWidth(.055f * s * i);
            traza(c, avion ? AVION : FLECHA, s);
            c.restore();
        }
        if (avion) {
            lleno(o, alfa); traza(c, AVION, s);
            lleno(0xFF000000, alfa); P.setShader(b); traza(c, ALA, s);
            lleno(k, alfa); traza(c, ALA2, s);
            lleno(o, alfa); traza(c, PLIEGUE, s);
            P.setStyle(Paint.Style.STROKE); P.setColor(0xFF15111F); P.setAlpha((int) (150 * alfa)); P.setStrokeWidth(Math.max(1, .035f * s));
            traza(c, AVION, s);
        } else {
            lleno(0xFF000000, alfa); P.setShader(b); traza(c, FLECHA, s);
            P.setShader(null); P.setStyle(Paint.Style.STROKE); P.setColor(-1); P.setAlpha((int) (255 * alfa)); P.setStrokeWidth(Math.max(1.5f, .07f * s));
            traza(c, FLECHA, s);
        }
        if (luz > .01f) { lleno(-1, luz * alfa); traza(c, avion ? AVION : FLECHA, s); }
        return true;
    }

    /** La imagen del boton, redonda, con el centro en 0,0. false si no hay. */
    static boolean redonda(Canvas c, float r, float alfa) {
        Bitmap b = foto;
        if (b == null) return false;
        if (tela == null) tela = new BitmapShader(b, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
        float k = 2 * r / Math.min(b.getWidth(), b.getHeight());
        M.setScale(k, k);
        M.postTranslate(-b.getWidth() * k / 2, -b.getHeight() * k / 2);
        tela.setLocalMatrix(M);
        F.setShader(tela);
        F.setAlpha((int) (255 * alfa));
        c.drawCircle(0, 0, r, F);
        return true;
    }
}
