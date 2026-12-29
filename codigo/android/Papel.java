package mx.vuelo.tres;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.os.Handler;
import android.os.SystemClock;
import android.service.wallpaper.WallpaperService;
import android.view.SurfaceHolder;

/** El fondo de pantalla con el ambiente de la cancion. Lo pone la persona desde Android. Se pinta en chiquito y se estira, para no gastar pila. */
public final class Papel extends WallpaperService {
    @Override public Engine onCreateEngine() { return new Cuadro(); }

    private final class Cuadro extends Engine implements Runnable {
        private final Handler h = new Handler();
        private final Paint p = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.DITHER_FLAG), g = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Rect r = new Rect();
        private Bitmap b;
        private Canvas k;
        private boolean ve;
        private float t;
        private long antes;
        private int[] col = Ambiente.NOCHE.clone();

        @Override public void onVisibilityChanged(boolean v) { ve = v; h.removeCallbacks(this); if (v) h.post(this); }

        @Override public void onSurfaceChanged(SurfaceHolder s, int f, int w, int a) {
            float e = 72f / Math.max(w, a);
            b = Bitmap.createBitmap(Math.max(20, Math.round(w * e)), Math.max(20, Math.round(a * e)), Bitmap.Config.ARGB_8888);
            k = new Canvas(b);
            r.set(0, 0, w, a);
            pinta();
        }

        @Override public void onSurfaceDestroyed(SurfaceHolder s) { ve = false; h.removeCallbacks(this); }

        @Override public void run() {
            if (!ve) return;
            long ya = SystemClock.uptimeMillis();
            boolean quieto = Ambiente.apagado(Papel.this) || Estela.sinAnimaciones(Papel.this);
            if (!Ambiente.apagado(Papel.this)) Ambiente.mira(Papel.this, ya);
            if (!quieto) t += Math.min(100, ya - antes) / 1000f;
            antes = ya;
            pinta();
            h.postDelayed(this, quieto ? 2000 : Nuevo.ligero(Papel.this) ? 140 : 50);
        }

        private int mezcla(int a, int c) { int o = 0xFF; for (int i = 16; i >= 0; i -= 8) { int x = a >> i & 255, y = c >> i & 255; o = o << 8 | x + (y > x ? Math.max(1, (y - x) / 14) : y < x ? Math.min(-1, (y - x) / 14) : 0); } return o; }

        private void mancha(float x, float y, float l, int c, int a) {
            g.setShader(new RadialGradient(x, y, l, a << 24 | c & 0xFFFFFF, c & 0xFFFFFF, Shader.TileMode.CLAMP));
            k.drawCircle(x, y, l, g);
        }

        private void pinta() {
            if (b == null) return;
            boolean no = Ambiente.apagado(Papel.this);
            int[] q = no ? Ambiente.NOCHE : Ambiente.col;
            for (int i = 0; i < 3; i++) col[i] = mezcla(col[i], q[i]);
            float d = (SystemClock.uptimeMillis() - Ambiente.golpe) / 380f, z = !no && d < 1 ? 1 + .16f * Ambiente.fuerza * (1 - d) * (1 - d) : 1, w = b.getWidth(), a = b.getHeight(), l = Math.max(w, a);
            k.drawColor(0xFF120C22);
            mancha(w * (.25f + .18f * (float) Math.sin(t * .23)), a * (.24f + .08f * (float) Math.cos(t * .31)), l * .5f * z, col[0], 220);
            mancha(w * (.8f + .16f * (float) Math.cos(t * .19)), a * (.52f + .1f * (float) Math.sin(t * .27)), l * .46f * z, col[1], 200);
            mancha(w * (.3f + .2f * (float) Math.cos(t * .17)), a * (.86f + .06f * (float) Math.sin(t * .21)), l * .5f * z, col[2], 200);
            k.drawColor(no ? 0x99120C22 : 0x33120C22);
            SurfaceHolder s = getSurfaceHolder();
            Canvas c = null;
            try { c = s.lockCanvas(); if (c != null) c.drawBitmap(b, null, r, p); } catch (RuntimeException e) { } finally { if (c != null) try { s.unlockCanvasAndPost(c); } catch (RuntimeException e) { } }
        }
    }
}
