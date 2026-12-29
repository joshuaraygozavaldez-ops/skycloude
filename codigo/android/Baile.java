package mx.vuelo.tres;

import android.accessibilityservice.AccessibilityService;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ResolveInfo;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.Shader;
import android.os.Build;
import android.os.Handler;
import android.os.SystemClock;
import android.view.View;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executor;

/** Mueve las apps y los iconos de inicio sin usar la lupa de Android, que pinta una linea naranja y su propio icono.
 *  Entre golpe y golpe toma una captura; en el golpe la pinta encima un instante, un poco mas grande y corrida, y la quita.
 *  Las capturas se quedan en la memoria, se reemplazan cada vez y se sueltan al parar: no se guardan ni salen del telefono. */
final class Baile extends View implements Runnable {
    private static final class Uno { Bitmap b; float x, y, l; int n, w; }

    private static final int DURA = 270, X = 18, Y = 32;
    private static Baile uno;
    static volatile String dice = "";

    private final Servicio s;
    private final Handler atras;
    private final Paint p = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.ANTI_ALIAS_FLAG);
    private final String inicio;
    private final int[] o = new int[2];
    private List<Uno> l = new ArrayList<Uno>();
    private String visto = "", puesto = "", casi = "";
    private volatile int cada = Build.VERSION.SDK_INT >= 31 ? 350 : 1030; // Android no deja tomar capturas mas seguido
    private boolean icos, dentro, usa;
    private volatile boolean pide;
    private float amp, fuerza, grave, lado = 1;
    private long golpe, foto, de, cambio, desde;
    private Bitmap copia;
    private long espia;
    // el marco y el visualizador quedan debajo de la copia: se vuelven a pintar encima para que sigan vivos
    private Luz luz;
    private Barras barras;
    private final int[] ob = new int[2];
    private int[] antes; // solo en el hilo de atras
    private final Runnable toma = new Runnable() { @Override public void run() { captura(); } };

    private Baile(Servicio s, Handler atras) {
        super(s);
        this.s = s;
        this.atras = atras;
        setWillNotDraw(false);
        ResolveInfo r = s.getPackageManager().resolveActivity(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), 0x10000);
        inicio = r == null ? "" : r.activityInfo.packageName;
    }

    static boolean puede() { return Build.VERSION.SDK_INT >= 30; } // las capturas necesitan Android 11

    static Baile pon(Servicio s, Handler atras, android.util.DisplayMetrics m) {
        Baile v = new Baile(s, atras);
        WindowManager.LayoutParams q = new WindowManager.LayoutParams(m.widthPixels, m.heightPixels, 2032, WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS | WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED, PixelFormat.TRANSLUCENT);
        q.setTitle("Skycloude baile");
        q.gravity = android.view.Gravity.TOP | android.view.Gravity.LEFT;
        Servicio.muesca(q);
        ((WindowManager) s.getSystemService(Context.WINDOW_SERVICE)).addView(v, q);
        v.dentro = true;
        uno = v;
        v.post(v);
        return v;
    }

    /** ico: que salten los iconos. e: cuanto crece la pantalla completa, o 0 para no moverla. */
    void modo(boolean ico, float e, Luz luz, Barras barras) { icos = ico; amp = e; this.luz = luz; this.barras = barras; if (e == 0) suelta(); }

    void quita() {
        dentro = false;
        if (uno == this) uno = null;
        dice = "";
        removeCallbacks(this);
        removeCallbacks(toma);
        l.clear();
        suelta();
        try { ((WindowManager) s.getSystemService(Context.WINDOW_SERVICE)).removeView(this); } catch (RuntimeException e) { }
    }

    private void suelta() { cambia(null); usa = false; }

    /** Cada copia pesa varios megas: la de antes se suelta en el momento, sin esperar a que Android limpie. */
    private void cambia(Bitmap n) { Bitmap v = copia; copia = n; if (v != null && v != n) v.recycle(); }

    /** Llega con cada cosa que cambia en la pantalla: si la persona desliza o cambia de app, la copia ya no sirve y se quita al instante. */
    static void evento(AccessibilityEvent e) {
        Baile b = uno;
        if (b == null || e == null) return;
        int t = e.getEventType();
        if (t != AccessibilityEvent.TYPE_VIEW_SCROLLED && t != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return;
        b.cambio = SystemClock.uptimeMillis();
        if (b.usa || !b.puesto.isEmpty()) { b.usa = false; b.golpe = 0; b.puesto = b.visto = ""; b.l = new ArrayList<Uno>(); b.invalidate(); }
    }

    @Override protected void onSizeChanged(int w, int h, int a, int b) { suelta(); l = new ArrayList<Uno>(); puesto = visto = ""; }

    void golpe(float f, float g) {
        long ya = SystemClock.uptimeMillis();
        if (ya - golpe < DURA) return;
        fuerza = f;
        grave = g;
        lado = -lado;
        usa = amp > 0 && copia != null && !pide && cambio < de && ya - de < 1900;
        android.util.Log.d("Baile", "golpe usa=" + usa + " pide=" + pide + " copia=" + (copia != null) + " cambio=" + (ya - cambio) + " de=" + (ya - de) + " cada=" + cada + " " + dice);
        espia = ya;
        if (!usa && l.isEmpty()) { if (!pide) siguiente(0); return; }
        golpe = ya;
        invalidate();
        siguiente(DURA + 45); // con la copia ya quitada
    }

    private void siguiente(long en) { removeCallbacks(toma); postDelayed(toma, Math.max(en, cada - (SystemClock.uptimeMillis() - foto))); }

    // ---------- donde estan los iconos
    @Override public void run() {
        if (!dentro) return;
        long ya = SystemClock.uptimeMillis();
        if (icos) {
            List<Uno> q = iconos();
            StringBuilder t = new StringBuilder();
            for (Uno u : q) t.append(u.x).append(',').append(u.y).append(';');
            String v = q.size() < 2 ? "" : t.toString();
            if (!v.equals(casi)) { casi = v; desde = ya; }
            visto = v.equals(casi) && ya - desde > 700 && ya - cambio > 900 ? v : v.equals(puesto) ? puesto : "";
            if (!visto.equals(puesto) && !puesto.isEmpty()) { l = new ArrayList<Uno>(); puesto = ""; invalidate(); } // cambio de pagina o de app
        } else if (!l.isEmpty()) { l = new ArrayList<Uno>(); puesto = visto = ""; }
        if (ya - golpe > DURA + 45 && !pide && (amp > 0 && ya - de > 1100 || !visto.equals(puesto))) siguiente(0);
        postDelayed(this, 420);
    }

    private List<Uno> iconos() {
        List<Uno> q = new ArrayList<Uno>(), r = new ArrayList<Uno>();
        try {
            AccessibilityNodeInfo n = s.getRootInActiveWindow();
            if (n != null && inicio.contentEquals(String.valueOf(n.getPackageName()))) busca(n, q, 0, new Rect());
        } catch (RuntimeException e) { return r; }
        for (Uno u : q) { int k = 0; for (Uno v : q) if (Math.abs(v.w - u.w) < 5) k++; if (k > 1) { u.n = r.size(); r.add(u); } } // los iconos miden lo mismo; un boton suelto no es un icono
        return r;
    }

    private void busca(AccessibilityNodeInfo n, List<Uno> q, int hondo, Rect r) {
        if (n == null || hondo > 40 || q.size() > 44) return;
        CharSequence t = n.getText();
        boolean nombre = t != null && t.length() > 0;
        CharSequence x = nombre ? t : n.getContentDescription();
        n.getBoundsInScreen(r);
        float w = getWidth(), h = getHeight(), dp = getResources().getDisplayMetrics().density;
        if (n.getChildCount() == 0 && n.isVisibleToUser() && (n.isClickable() || n.isLongClickable()) && x != null && x.length() > 0 && r.width() > 40 * dp && r.width() < Math.min(210 * dp, w * .34f) && r.height() > 40 * dp && r.height() < Math.min(230 * dp, h * .3f) && r.height() > r.width() * .5f) {
            Uno u = new Uno();
            nombre &= r.height() > r.width() * .9f;
            u.w = r.width();
            u.l = Math.min(r.width(), nombre ? r.height() * .76f : r.height());
            u.x = r.exactCenterX();
            u.y = r.top + (nombre ? r.height() * .4f : r.height() * .5f);
            q.add(u);
        }
        for (int i = 0; i < n.getChildCount(); i++) busca(n.getChild(i), q, hondo + 1, r);
    }

    // ---------- la captura
    private void captura() {
        if (!dentro || pide || amp == 0 && visto.equals(puesto)) return;
        final long ya = SystemClock.uptimeMillis();
        if (ya - golpe < DURA + 30 || ya - foto < cada - 5) { siguiente(DURA + 45 - Math.min(DURA, ya - golpe)); return; }
        foto = ya;
        pide = true;
        final List<Uno> q = visto.isEmpty() || visto.equals(puesto) ? null : iconos();
        final String cual = visto;
        try {
            Class<?> k = Class.forName("android.accessibilityservice.AccessibilityService$TakeScreenshotCallback");
            Object c = Proxy.newProxyInstance(k.getClassLoader(), new Class<?>[] { k }, new InvocationHandler() {
                @Override public Object invoke(Object x, Method m, Object[] a) {
                    if (m.getName().equals("onSuccess")) try { llega(a[0], q, cual, ya); } catch (Throwable e) { android.util.Log.d("Baile", "fallo " + e); pide = false; }
                    else if (m.getName().equals("onFailure") && Integer.valueOf(3).equals(a[0])) { android.util.Log.d("Baile", "muy seguido"); cada = 1030; pide = false; } // muy seguido: se sigue con la copia que ya hay
                    else if (m.getName().equals("onFailure")) { dice = Integer.valueOf(6).equals(a[0]) ? "protegida" : "codigo " + a[0]; pide = false; post(new Runnable() { @Override public void run() { suelta(); } }); }
                    return m.getName().equals("hashCode") ? 1 : m.getName().equals("equals") ? (Object) (x == a[0]) : null;
                }
            });
            AccessibilityService.class.getMethod("takeScreenshot", int.class, Executor.class, k).invoke(s, 0, new Executor() { @Override public void execute(Runnable r) { if (!atras.post(r)) pide = false; } }, c);
        } catch (Exception e) { pide = false; dice = "sin captura"; }
    }

    private void llega(Object r, final List<Uno> q, final String cual, final long ya) throws Exception {
        Object h = r.getClass().getMethod("getHardwareBuffer").invoke(r);
        final Bitmap d = (Bitmap) Bitmap.class.getMethod("wrapHardwareBuffer", h.getClass(), Class.forName("android.graphics.ColorSpace")).invoke(null, h, r.getClass().getMethod("getColorSpace").invoke(r));
        Bitmap b = d == null ? null : d.copy(Bitmap.Config.ARGB_8888, false);
        h.getClass().getMethod("close").invoke(h);
        if (b == null) { android.util.Log.d("Baile", "sin copia " + d); if (d != null) d.recycle(); pide = false; return; }
        // se compara con la anterior: si la pantalla se esta moviendo sola, como en un video, pintar una copia se veria trabado
        int[] m = new int[X * Y];
        int negro = 0, otro = 0;
        for (int i = 0; i < m.length; i++) {
            m[i] = b.getPixel((int) ((.1f + .8f * (i % X + .5f) / X) * b.getWidth()), (int) ((.11f + .8f * (i / X + .5f) / Y) * b.getHeight()));
            if ((m[i] & 0xFFFFFF) == 0) negro++;
            if (antes != null && Math.abs((m[i] >> 16 & 255) - (antes[i] >> 16 & 255)) + Math.abs((m[i] >> 8 & 255) - (antes[i] >> 8 & 255)) + Math.abs((m[i] & 255) - (antes[i] & 255)) > 60) otro++;
        }
        final String v = negro > m.length * .92f ? "negra" : antes == null || otro > m.length * .09f ? "se mueve sola" : "si";
        antes = m;
        if (q != null) for (Uno u : q) {
            int n = Math.round(u.l), x = Math.round(u.x - n / 2f), y = Math.round(u.y - n / 2f);
            u.b = Bitmap.createBitmap(n, n, Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(u.b);
            c.drawBitmap(b, -x, -y, null);
            Paint k = new Paint(Paint.ANTI_ALIAS_FLAG); // la orilla se desvanece, para que no se note el fondo que viene pegado
            k.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.DST_IN));
            k.setShader(new RadialGradient(n / 2f, n / 2f, n / 2f, new int[] { 0xFF000000, 0xFF000000, 0 }, new float[] { 0, .8f, 1 }, Shader.TileMode.CLAMP));
            c.drawRect(0, 0, n, n, k);
        }
        b.recycle();
        post(new Runnable() { @Override public void run() {
            pide = false;
            if (!dentro) { d.recycle(); return; }
            dice = v;
            android.util.Log.d("Baile", "captura " + v + " en " + (SystemClock.uptimeMillis() - ya));
            boolean sirve = amp > 0 && v.equals("si");
            cambia(sirve ? d : null);
            if (!sirve) d.recycle();
            de = ya;
            if (q != null && cual.equals(visto) && ya - cambio > 900 && (v.equals("si") || ya - cambio > 3000)) { l = q; puesto = cual; }
        } });
    }

    // ---------- moverse
    @Override protected void onDraw(Canvas c) {
        long t0 = SystemClock.uptimeMillis() - golpe;
        if (espia > 0) { android.util.Log.d("Baile", "primer cuadro a los " + (SystemClock.uptimeMillis() - espia) + " usa=" + usa); espia = 0; }
        if (t0 > DURA) return; // en reposo no se pinta nada: se ve la pantalla de verdad
        getLocationOnScreen(o);
        c.translate(-o[0], -o[1]);
        if (usa && copia != null && t0 < DURA) {
            float t = t0 / (float) DURA, k = (float) Math.sin(Math.PI * Math.sqrt(t)) * (.6f + .4f * fuerza), e = 1 + (amp - 1) * k, w = copia.getWidth() / 2f, h = copia.getHeight() / 2f, q = grave * grave * .35f;
            long z = SystemClock.uptimeMillis() % 100000;
            c.save();
            c.translate(w + w * (e - 1) * Math.max(-1, Math.min(1, lado * .75f * (float) Math.cos(Math.PI * 1.4 * t) + q * (float) Math.sin(z / 8.3))), h + h * (e - 1) * Math.max(-1, Math.min(1, -.55f + q * (float) Math.sin(z / 6.7 + 1))));
            c.scale(e, e);
            c.translate(-w, -h);
            c.drawBitmap(copia, 0, 0, p);
            if (barras != null) { barras.getLocationOnScreen(ob); c.translate(ob[0], ob[1]); barras.pinta(c, barras.getWidth(), barras.getHeight()); }
            c.restore();
            if (luz != null) luz.pinta(c, copia.getWidth(), copia.getHeight());
        }
        for (Uno u : l) {
            float t = (t0 - 50 * u.x / getWidth()) / 220f; // sale como ola, de izquierda a derecha
            if (t <= 0 || t >= 1 || u.b == null) continue;
            float k = (.6f * fuerza + .4f * grave) * (float) Math.sin(Math.PI * Math.sqrt(t)), e = 1 + .24f * k;
            c.save();
            c.translate(u.x, u.y - u.l * .1f * k);
            c.rotate((u.n % 2 == 0 ? 7 : -7) * k);
            c.scale(e, e);
            c.drawBitmap(u.b, -u.l / 2, -u.l / 2, p);
            c.restore();
        }
        postInvalidateOnAnimation();
    }
}
