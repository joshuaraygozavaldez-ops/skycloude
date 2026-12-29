package mx.vuelo.tres;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Shader;
import android.os.SystemClock;
import android.view.View;

/** El ambiente de la cancion en las orillas de la pantalla. Va encima de todo y no se puede tocar: los toques pasan de largo. */
final class Luz extends View {
    private final Paint p = new Paint();
    private int[] col = {0, 0};
    private int w, h;
    private final Shader[] s = new Shader[4];
    private float fuerza;
    private long golpe;

    Luz(Context c) { super(c); setWillNotDraw(false); }

    void colores(int[] c) { if (c[0] != col[0] || c[1] != col[1]) { col = c; w = 0; postInvalidate(); } }

    void golpe(float f) { fuerza = f; golpe = SystemClock.uptimeMillis(); postInvalidate(); }

    @Override protected void onDraw(Canvas c) {
        if (getWidth() != w || getHeight() != h) {
            w = getWidth();
            h = getHeight();
            float a = Math.min(w, h) * .2f;
            int x = col[0], y = col[1], nx = x & 0xFFFFFF, ny = y & 0xFFFFFF;
            s[0] = new LinearGradient(0, 0, a, 0, x, nx, Shader.TileMode.CLAMP);
            s[1] = new LinearGradient(w, 0, w - a, 0, y, ny, Shader.TileMode.CLAMP);
            s[2] = new LinearGradient(0, 0, 0, a, y, ny, Shader.TileMode.CLAMP);
            s[3] = new LinearGradient(0, h, 0, h - a, x, nx, Shader.TileMode.CLAMP);
        }
        float t = (SystemClock.uptimeMillis() - golpe) / 420f, k = t < 1 ? fuerza * (1 - t) * (1 - t) : 0;
        p.setAlpha((int) (70 + 110 * k)); // sube y baja suave: nunca parpadea de apagado a prendido
        for (Shader q : s) { p.setShader(q); c.drawRect(0, 0, w, h, p); }
        if (t < 1) postInvalidateOnAnimation();
    }
}
