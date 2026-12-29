package mx.vuelo.tres;

import android.app.Notification;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.RectF;
import android.media.AudioFormat;
import android.media.AudioManager;
import android.media.AudioTrack;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.text.TextPaint;
import android.text.TextUtils;
import android.util.DisplayMetrics;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.RemoteViews;
import java.util.Arrays;
import java.util.Comparator;

/** El logro: cuando algo largo termina sale un diamante girando, se abre una barra y lo cuenta, encima de cualquier app.
 *  Tambien queda en las notificaciones. El dibujo y el sonido son propios de Skycloude. Creado por JOSHUARAY432 (@djjshf46) */
final class Logro extends View {
    private static final int VIVE = 5200, N = 8;
    private static Logro puesto;
    private final String titulo, sub;
    private final Intent toca;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final TextPaint t = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final RectF r = new RectF();
    private final float dp;
    private final int color, brillo;
    private long nace;

    private Logro(Context c, String titulo, String sub, Intent toca) {
        super(c);
        this.titulo = titulo;
        this.sub = sub;
        this.toca = toca;
        dp = getResources().getDisplayMetrics().density;
        Traje.vive();
        int k = Math.max(0, Math.min(Motor.COLOR.length - 1, Cfg.de(c).getInt("color", 0)));
        color = Motor.COLOR[k];
        brillo = Motor.BRILLO[k];
        setWillNotDraw(false);
        setContentDescription(titulo + ". " + sub);
    }

    // ---------- el diamante: una piedra tallada de ocho lados que gira de verdad
    private static final Path CARA = new Path();
    private static final float[][] V = new float[2 * N + 1][];
    private static final int[][] F = new int[3 * N + 1][];
    static {
        for (int i = 0; i < N; i++) { double a = 2 * Math.PI * i / N; V[i] = new float[] { (float) Math.cos(a + .39) * .58f, -.56f, (float) Math.sin(a + .39) * .58f }; V[N + i] = new float[] { (float) Math.cos(a), -.18f, (float) Math.sin(a) }; }
        V[2 * N] = new float[] { 0, .98f, 0 };
        int[] mesa = new int[N];
        for (int i = 0; i < N; i++) { int j = (i + 1) % N; mesa[i] = i; F[i] = new int[] { i, N + j, N + i }; F[N + i] = new int[] { i, j, N + j }; F[2 * N + i] = new int[] { N + i, N + j, 2 * N }; }
        F[3 * N] = mesa;
    }

    private static int mezcla(int a, int b, float t) {
        t = Math.max(0, Math.min(1, t));
        int q = 0xFF000000;
        for (int i = 0; i < 24; i += 8) q |= Math.round((a >> i & 255) * (1 - t) + (b >> i & 255) * t) << i;
        return q;
    }

    /** Con el centro en 0,0 y ese radio. giro en radianes. */
    static void gema(Canvas c, Paint p, float radio, float giro, int color, int brillo) {
        final float[][] v = new float[V.length][];
        double cg = Math.cos(giro), sg = Math.sin(giro), ci = Math.cos(.34), si = Math.sin(.34);
        for (int i = 0; i < V.length; i++) { double x = V[i][0] * cg + V[i][2] * sg, z = -V[i][0] * sg + V[i][2] * cg, y = V[i][1] * ci - z * si; v[i] = new float[] { (float) x, (float) y, (float) (V[i][1] * si + z * ci) }; }
        Integer[] o = new Integer[F.length];
        final float[] hondo = new float[F.length];
        for (int i = 0; i < F.length; i++) { o[i] = i; for (int k : F[i]) hondo[i] += v[k][2] / F[i].length; }
        Arrays.sort(o, new Comparator<Integer>() { @Override public int compare(Integer a, Integer b) { return Float.compare(hondo[a], hondo[b]); } });
        int negro = mezcla(color, 0xFF0B0616, .55f);
        p.setShader(null);
        for (int i : o) {
            int[] f = F[i];
            float[] a = v[f[0]], b = v[f[1]], d = v[f[2]];
            float ux = b[0] - a[0], uy = b[1] - a[1], uz = b[2] - a[2], wx = d[0] - a[0], wy = d[1] - a[1], wz = d[2] - a[2];
            float nx = uy * wz - uz * wy, ny = uz * wx - ux * wz, nz = ux * wy - uy * wx, l = (float) Math.sqrt(nx * nx + ny * ny + nz * nz) + 1e-6f;
            if (nz < 0) { nx = -nx; ny = -ny; nz = -nz; }
            float luz = Math.max(0, (-nx * .5f - ny * .66f + nz * .56f) / l), chispa = (float) Math.pow(luz, 14);
            CARA.reset();
            for (int k = 0; k < f.length; k++) { float x = v[f[k]][0] * radio, y = v[f[k]][1] * radio; if (k == 0) CARA.moveTo(x, y); else CARA.lineTo(x, y); }
            CARA.close();
            p.setStyle(Paint.Style.FILL);
            p.setColor(luz < .5f ? mezcla(negro, color, luz * 2) : mezcla(color, brillo, luz * 2 - 1));
            p.setAlpha(hondo[i] < 0 ? 150 : 235);
            c.drawPath(CARA, p);
            if (chispa > .02f) { p.setColor(-1); p.setAlpha((int) (220 * chispa)); c.drawPath(CARA, p); }
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(Math.max(.6f, radio * .022f));
            p.setColor(-1);
            p.setAlpha(hondo[i] < 0 ? 40 : 120);
            c.drawPath(CARA, p);
        }
        p.setStyle(Paint.Style.FILL);
        p.setAlpha(255);
    }

    // ---------- la barra
    private static float suave(float x) { x = Math.max(0, Math.min(1, x)); return x * x * (3 - 2 * x); }

    private static float rebota(float x) { x = Math.max(0, Math.min(1, x)); float k = x - 1; return 1 + 2.7f * k * k * k + 1.7f * k * k; }

    @Override protected void onDraw(Canvas c) {
        long ya = SystemClock.uptimeMillis();
        if (nace == 0) nace = ya;
        float s = (ya - nace) / 1000f, fin = VIVE / 1000f, W = getWidth(), R = 34 * dp, cy = getHeight() - R - 8 * dp;
        float sale = rebota(s / .34f) * (1 - suave((s - fin + .3f) / .28f)), abre = suave((s - .75f) / .45f) * (1 - suave((s - fin + .85f) / .4f)), largo = R + abre * (W / 2 - R - 6 * dp);
        if (sale <= .001f && s > 1) { quita(); return; }
        c.save();
        c.translate(W / 2, cy);
        c.scale(sale, sale);
        p.setShader(null);
        for (int i = 5; i > 0; i--) { p.setColor(0xFF05030A); p.setAlpha(18); r.set(-largo - i * dp, -R - i * dp + 2 * dp, largo + i * dp, R + i * dp + 3 * dp); c.drawRoundRect(r, R, R, p); }
        r.set(-largo, -R, largo, R);
        p.setColor(0xFF1B1429);
        p.setAlpha(250);
        c.drawRoundRect(r, R, R, p);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(2 * dp);
        p.setColor(color);
        r.inset(dp, dp);
        c.drawRoundRect(r, R, R, p);
        p.setStyle(Paint.Style.FILL);
        // el diamante salta, da vueltas rapido y luego se queda girando despacio
        float gx = -largo + R, sube = s < .3f ? 0 : (float) (Math.sin(Math.PI * Math.min(1, (s - .3f) / .62f)) * 58 * dp), giro = s * 1.5f + 9 * suave((s - .25f) / .8f), z = R * .62f * (1 + .45f * sube / (58 * dp));
        p.setColor(color);
        p.setAlpha(60);
        c.drawCircle(gx, 0, R - 5 * dp, p);
        for (int i = 0; i < 14; i++) { // chispas
            float q = (s - .34f - (i % 3) * .07f) / .95f;
            if (q <= 0 || q >= 1) continue;
            double a = i * 2.4 + 1;
            float d = (float) Math.sqrt(q) * (46 + i * 3) * dp;
            p.setColor(i % 2 == 0 ? brillo : -1);
            p.setAlpha((int) (255 * (1 - q)));
            c.save();
            c.translate(gx + (float) Math.cos(a) * d, -sube * .8f + (float) Math.sin(a) * d * .8f);
            c.rotate(45 + 200 * q);
            float k = 3.4f * dp * (1 - q * .6f);
            c.drawRect(-k, -k, k, k, p);
            c.restore();
        }
        c.save();
        c.translate(gx, -sube - .06f * z);
        gema(c, p, z, giro, color, brillo);
        c.restore();
        if (abre > .35f) {
            float a = suave((abre - .35f) / .6f), x = gx + R + 4 * dp, cabe = largo - x - 18 * dp;
            t.setColor(-1);
            t.setAlpha((int) (255 * a));
            t.setTextSize(17 * dp);
            t.setFakeBoldText(true);
            c.save();
            c.clipRect(-largo, -R, largo - 10 * dp, R);
            c.drawText(TextUtils.ellipsize(titulo, t, Math.max(10 * dp, cabe), TextUtils.TruncateAt.END).toString(), x + (1 - a) * 14 * dp, sub.isEmpty() ? 6 * dp : -3 * dp, t);
            t.setFakeBoldText(false);
            t.setColor(0xFFC3B9DD);
            t.setAlpha((int) (255 * a));
            t.setTextSize(13.5f * dp);
            c.drawText(TextUtils.ellipsize(sub, t, Math.max(10 * dp, cabe), TextUtils.TruncateAt.END).toString(), x + (1 - a) * 22 * dp, 17 * dp, t);
            c.restore();
        }
        c.restore();
        postInvalidateOnAnimation();
    }

    @Override public boolean onTouchEvent(MotionEvent e) {
        if (e.getAction() == MotionEvent.ACTION_UP) { Context c = getContext(); quita(); if (toca != null) try { c.startActivity(toca.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); } catch (RuntimeException x) { } }
        return true;
    }

    private void quita() {
        if (puesto == this) puesto = null;
        try { ((WindowManager) getContext().getSystemService(Context.WINDOW_SERVICE)).removeView(this); } catch (RuntimeException e) { }
    }

    /** Lo saca encima de lo que haya. Si la persona no ha dado el permiso, solo queda la notificacion. */
    static void sale(final String titulo, final String sub, final Intent toca) {
        final Servicio s = Servicio.yo;
        if (s == null) return;
        new Handler(Looper.getMainLooper()).post(new Runnable() { @Override public void run() {
            if (puesto != null) puesto.quita();
            Logro l = new Logro(s, Idioma.t(s, titulo), Idioma.t(s, sub), toca);
            DisplayMetrics m = s.getResources().getDisplayMetrics();
            int tapa = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN | WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED | (toca == null ? WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE : 0);
            WindowManager.LayoutParams q = new WindowManager.LayoutParams((int) Math.min(m.widthPixels - 20 * m.density, 380 * m.density), (int) (170 * m.density), 2032, tapa, PixelFormat.TRANSLUCENT);
            q.gravity = Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL;
            q.y = (int) (84 * m.density);
            q.setTitle("Skycloude logro");
            try { ((WindowManager) s.getSystemService(Context.WINDOW_SERVICE)).addView(l, q); puesto = l; } catch (RuntimeException e) { return; }
            if (Cfg.de(s).getBoolean("sonido", true)) suena();
            if (Cfg.de(s).getBoolean("vibra", true)) try { ((android.os.Vibrator) s.getSystemService(Context.VIBRATOR_SERVICE)).vibrate(new long[] { 0, 18, 330, 30 }, -1); } catch (RuntimeException e) { }
        } });
    }

    /** Campanitas propias, hechas al momento. */
    private static void suena() {
        new Thread(new Runnable() { @Override public void run() {
            try {
                int sr = 32000;
                short[] b = new short[(int) (sr * 1.5)];
                double[][] notas = { { .02, 587.3 }, { .34, 880 }, { .44, 1174.7 }, { .54, 1480 }, { .7, 1760 } };
                for (double[] k : notas) for (int i = (int) (k[0] * sr); i < b.length; i++) { double x = i / (double) sr - k[0], v = Math.exp(-x * 5.5) * Math.min(1, x * 400) * .17; b[i] += (short) (32767 * v * (Math.sin(2 * Math.PI * k[1] * x) + .35 * Math.sin(2 * Math.PI * k[1] * 2.76 * x) * Math.exp(-x * 9))); }
                AudioTrack a = new AudioTrack(AudioManager.STREAM_NOTIFICATION, sr, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT, b.length * 2, AudioTrack.MODE_STATIC);
                a.write(b, 0, b.length);
                a.play();
                Thread.sleep(1700);
                a.release();
            } catch (Exception e) { }
        } }).start();
    }

    // ---------- las notificaciones: el diamante gira ahi tambien, cuadro por cuadro
    private static final int CUADROS = 10;
    private static Bitmap[] fotos;
    private static int fotosDe;
    private static volatile boolean casi;

    /** va: 0 a 100 mientras se hace, -1 al terminar, -2 si fallo. */
    static void aviso(Context c, String titulo, String sub, int va) {
        if (va >= 88 && !casi) { casi = true; sale("Ya casi termina tu video", "Le falta muy poquito.", null); }
        if (va < 88) casi = false;
        pon(c, titulo, sub, va, null);
    }

    static void listo(Context c, String titulo, String sub, Bitmap cara) {
        sale(titulo, sub, Taller.abre(true));
        pon(c, titulo, sub, -1, cara);
    }

    private static void pon(Context c, String titulo, String sub, int va, Bitmap cara) {
        try {
            NotificationManager m = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
            Traje.vive();
            int k = Math.max(0, Math.min(Motor.COLOR.length - 1, Cfg.de(c).getInt("color", 0))), col = Motor.COLOR[k], sc = (int) (56 * c.getResources().getDisplayMetrics().density);
            if (fotos == null || fotosDe != col) {
                Bitmap[] f = new Bitmap[CUADROS];
                for (int i = 0; i < CUADROS; i++) { f[i] = Bitmap.createBitmap(sc, sc, Bitmap.Config.ARGB_8888); Canvas q = new Canvas(f[i]); q.translate(sc / 2f, sc * .46f); gema(q, new Paint(Paint.ANTI_ALIAS_FLAG), sc * .44f, (float) (2 * Math.PI / N * i / CUADROS), col, Motor.BRILLO[k]); } // con un octavo de vuelta ya se ve igual: da la vuelta sin brincos
                fotos = f;
                fotosDe = col;
            }
            RemoteViews v = new RemoteViews(c.getPackageName(), Cartel.id(c, "layout", "logro"));
            for (int i = 0; i < CUADROS; i++) v.setImageViewBitmap(Cartel.id(c, "id", "gema" + i), fotos[i]);
            v.setTextViewText(Cartel.id(c, "id", "logro_t"), Idioma.t(c, titulo));
            v.setTextViewText(Cartel.id(c, "id", "logro_s"), Idioma.t(c, sub));
            v.setViewVisibility(Cartel.id(c, "id", "logro_b"), va >= 0 ? VISIBLE : GONE);
            if (va >= 0) v.setProgressBar(Cartel.id(c, "id", "logro_b"), 100, va, false);
            Notification.Builder b = new Notification.Builder(c).setSmallIcon(Cartel.id(c, "drawable", "gema")).setColor(col).setContentTitle(Idioma.t(c, titulo)).setContentText(Idioma.t(c, sub)).setOngoing(va >= 0).setOnlyAlertOnce(true).setAutoCancel(va < 0);
            int tapa = PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= 23 ? 0x04000000 : 0);
            if (va == -1) b.setContentIntent(PendingIntent.getActivity(c, 71, Taller.abre(true), tapa)).addAction(0, Idioma.v("Compartir"), PendingIntent.getActivity(c, 72, Taller.abre(false), tapa));
            else b.setContentIntent(PendingIntent.getActivity(c, 70, new Intent(c, Principal.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), tapa));
            if (Build.VERSION.SDK_INT >= 24) try { // estas partes no estan en la version con la que se arma
                Notification.Builder.class.getMethod("setCustomContentView", RemoteViews.class).invoke(b, v);
                if (va != -1 || cara == null) Notification.Builder.class.getMethod("setStyle", Notification.Style.class).invoke(b, Class.forName("android.app.Notification$DecoratedCustomViewStyle").getConstructor().newInstance());
            } catch (Exception e) { }
            if (va == -1 && cara != null) b.setStyle(new Notification.BigPictureStyle().bigPicture(cara).bigLargeIcon((Bitmap) null).setSummaryText(Idioma.t(c, sub)));
            String canal = va >= 0 ? "haciendo" : "logros";
            if (Build.VERSION.SDK_INT >= 26) {
                Class<?> q = Class.forName("android.app.NotificationChannel");
                Object h = q.getConstructor(String.class, CharSequence.class, int.class).newInstance(canal, Idioma.v(va >= 0 ? "Haciendo tu video" : "Logros"), va >= 0 ? 2 : 4);
                if (va < 0) q.getMethod("setSound", android.net.Uri.class, android.media.AudioAttributes.class).invoke(h, null, null); // el logro ya trae su sonido
                NotificationManager.class.getMethod("createNotificationChannel", q).invoke(m, h);
                Notification.Builder.class.getMethod("setChannelId", String.class).invoke(b, canal);
            } else if (va < 0) b.setPriority(Notification.PRIORITY_HIGH);
            if (va < 0) m.cancel(70);
            m.notify(va >= 0 ? 70 : 71, b.build());
        } catch (Exception e) { android.util.Log.w("Logro", "sin aviso", e); }
    }
}
