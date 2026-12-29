package mx.vuelo.tres;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.os.SystemClock;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;

/** El visualizador de la esquina de arriba: siete barras con los colores de la cancion. No se puede tocar: los toques pasan de largo. */
final class Barras extends View {
    static final int N = 7;
    private static final int[] CORTE = {1, 3, 5, 9, 17, 33, 65, 150};
    // lo que mide el hilo que escucha, de 0 a 1
    static volatile float[] van = new float[N];
    private static final float[] tope = new float[N];

    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float dp;
    private final float[] y = new float[N];
    final boolean izq, ligera;
    private long antes, golpe;
    private float fuerza;

    private Barras(Context c, boolean izq) {
        super(c);
        this.izq = izq;
        ligera = Nuevo.ligero(c);
        dp = getResources().getDisplayMetrics().density;
        setWillNotDraw(false);
    }

    static Barras pon(Context c, boolean izq) {
        Barras b = new Barras(c, izq);
        int i = c.getResources().getIdentifier("status_bar_height", "dimen", "android"), alto = i == 0 ? 0 : c.getResources().getDimensionPixelSize(i);
        WindowManager.LayoutParams q = new WindowManager.LayoutParams((int) (62 * b.dp), (int) (28 * b.dp), 2032, WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS | WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED, PixelFormat.TRANSLUCENT);
        q.gravity = Gravity.TOP | (izq ? Gravity.LEFT : Gravity.RIGHT);
        q.x = (int) (12 * b.dp);
        q.y = alto + (int) (4 * b.dp);
        q.setTitle("Skycloude visualizador");
        Servicio.muesca(q);
        ((WindowManager) c.getSystemService(Context.WINDOW_SERVICE)).addView(b, q);
        return b;
    }

    /** Reparte el sonido en siete barras, del bajo al agudo. Cada una se mide contra lo mas fuerte que ha sonado en ella. */
    static float[] mide(byte[] f, float[] tope) {
        float[] r = new float[N];
        for (int b = 0; b < N; b++) {
            float m = 0;
            for (int i = CORTE[b]; i < CORTE[b + 1] && 2 * i + 1 < f.length; i++) m = Math.max(m, (float) Math.hypot(f[2 * i], f[2 * i + 1]));
            tope[b] = Math.max(Math.max(m, 6), tope[b] * .996f);
            r[b] = (float) Math.pow(m / tope[b], 1.4);
        }
        return r;
    }

    static void oye(byte[] fft) { van = mide(fft, tope); }

    static void calla() { van = new float[N]; }

    /** Cuando el ritmo se marca a mano no hay sonido que medir: las barras saltan con el golpe. */
    void golpe(float f) { fuerza = f; golpe = SystemClock.uptimeMillis(); }

    @Override protected void onDraw(Canvas c) { pinta(c, getWidth(), getHeight()); if (ligera) postInvalidateDelayed(66); else postInvalidateOnAnimation(); }

    void pinta(Canvas c, float w, float h) {
        long ya = SystemClock.uptimeMillis();
        float d = Math.min(60, ya - antes) / 1000f, t = (ya - golpe) / 380f, e = t < 1 ? fuerza * (1 - t) * (1 - t) : 0;
        antes = ya;
        float[] v = van;
        int[] k = Ambiente.col;
        p.setColor(0xE6120D1E);
        c.drawRoundRect(0, 0, w, h, h / 2, h / 2, p);
        float a = 3.6f * dp, paso = (w - 22 * dp - a) / (N - 1), alto = h - 10 * dp;
        for (int i = 0; i < N; i++) {
            float q = Math.max(v[i], e * (.45f + .5f * Math.abs((float) Math.sin(golpe % 997 + i * 2.3))));
            y[i] += (q - y[i]) * Math.min(1, d * (q > y[i] ? 34 : 9)); // sube rapido y baja suave
            float l = Math.max(a, alto * Math.min(1, y[i])), x = 11 * dp + i * paso;
            p.setColor(mezcla(k[0], k[1], i / (N - 1f)));
            c.drawRoundRect(x, (h - l) / 2, x + a, (h + l) / 2, a / 2, a / 2, p);
        }
    }

    private static int mezcla(int a, int b, float t) {
        int r = 0xFF000000;
        for (int i = 0; i < 24; i += 8) r |= Math.min(255, Math.round((a >> i & 255) * (1 - t) + (b >> i & 255) * t) + 24) << i;
        return r;
    }
}
