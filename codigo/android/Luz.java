package mx.vuelo.tres;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.SweepGradient;
import android.os.Build;
import android.os.SystemClock;
import android.view.Display;
import android.view.View;
import android.view.WindowManager;

/** El ambiente de la cancion en el marco de la pantalla, en todas las apps. Va encima de todo y no se puede tocar: los toques pasan de largo. */
final class Luz extends View {
    private final Paint p = new Paint(), m = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Matrix gira = new Matrix();
    private final RectF r = new RectF();
    private int[] col = {0, 0, 0};
    private int w, h;
    private float redondo, dp, fuerza, vuelta;
    private final Shader[] s = new Shader[4];
    private Shader marco;
    private long golpe, antes;
    private final boolean ligera;

    Luz(Context c) {
        super(c);
        setWillNotDraw(false);
        ligera = Nuevo.ligero(c);
        dp = getResources().getDisplayMetrics().density;
        m.setStyle(Paint.Style.STROKE);
        redondo = 24 * dp;
        if (Build.VERSION.SDK_INT >= 31) try { // la curva de las esquinas de este telefono
            Display d = ((WindowManager) c.getSystemService(Context.WINDOW_SERVICE)).getDefaultDisplay();
            Object e = Display.class.getMethod("getRoundedCorner", int.class).invoke(d, 0);
            redondo = e == null ? 4 * dp : (Integer) e.getClass().getMethod("getRadius").invoke(e);
        } catch (Exception e) { }
    }

    void colores(int[] c) { if (c != col) { col = c; w = 0; postInvalidate(); } }

    void golpe(float f) { fuerza = f; golpe = SystemClock.uptimeMillis(); postInvalidate(); }

    @Override protected void onDraw(Canvas c) { if (pinta(c, getWidth(), getHeight())) postInvalidateOnAnimation(); }

    boolean pinta(Canvas c, int an, int al) { return pinta(c, an, al, true); }

    /** brillo: false cuando debajo va una captura que ya trae el resplandor; si no, se pintaria doble y las orillas darian un chispazo. */
    boolean pinta(Canvas c, int an, int al, boolean brillo) {
        if (an != w || al != h) {
            w = an;
            h = al;
            float a = Math.min(w, h) * .075f;
            int x = col[0], y = col[1], nx = x & 0xFFFFFF, ny = y & 0xFFFFFF;
            s[0] = new LinearGradient(0, 0, a, 0, x, nx, Shader.TileMode.CLAMP);
            s[1] = new LinearGradient(w, 0, w - a, 0, y, ny, Shader.TileMode.CLAMP);
            s[2] = new LinearGradient(0, 0, 0, a, y, ny, Shader.TileMode.CLAMP);
            s[3] = new LinearGradient(0, h, 0, h - a, x, nx, Shader.TileMode.CLAMP);
            marco = new SweepGradient(w / 2f, h / 2f, new int[] { x, y, col[2], x }, null);
        }
        long ya = SystemClock.uptimeMillis();
        float t = (ya - golpe) / 420f, k = t < 1 ? fuerza * (1 - t) * (1 - t) : 0;
        p.setAlpha((int) (55 + 95 * k)); // sube y baja suave: nunca parpadea de apagado a prendido
        if (!ligera && brillo) for (Shader q : s) { p.setShader(q); c.drawRect(0, 0, w, h, p); }
        vuelta = (vuelta + Math.min(40, ya - antes) * (.03f + .16f * k)) % 360; // los colores le dan la vuelta al marco
        antes = ya;
        gira.setRotate(vuelta, w / 2f, h / 2f);
        marco.setLocalMatrix(gira);
        m.setShader(marco);
        float g = (3 + 4.5f * k) * dp;
        m.setStrokeWidth(g);
        m.setAlpha((int) (200 + 55 * k));
        r.set(g / 2, g / 2, w - g / 2, h - g / 2);
        c.drawRoundRect(r, redondo, redondo, m);
        return t < 1;
    }
}
