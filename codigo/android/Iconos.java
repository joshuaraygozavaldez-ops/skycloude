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
import android.os.SystemClock;
import android.view.View;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityNodeInfo;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executor;

/** Hace saltar los iconos de la pantalla de inicio. Los iconos son de Android y no se pueden mover, asi que se pinta encima una copia
 *  de cada uno solo mientras dura el golpe. La copia sale de una captura que se queda en la memoria y se borra al salir de inicio. */
final class Iconos extends View implements Runnable {
    private static final class Uno { Bitmap b; float x, y, l; int n; }

    private final Servicio s;
    private final Paint p = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.ANTI_ALIAS_FLAG);
    private List<Uno> l = new ArrayList<Uno>();
    private String inicio, visto = "", puesto = "";
    private float fuerza, grave;
    private long golpe, foto;
    private boolean dentro, pide;

    Iconos(Servicio s) {
        super(s);
        this.s = s;
        setWillNotDraw(false);
        ResolveInfo r = s.getPackageManager().resolveActivity(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), 0x10000);
        inicio = r == null ? "" : r.activityInfo.packageName;
        post(this);
    }

    static Iconos pon(Servicio s) {
        if (Build.VERSION.SDK_INT < 30) return null; // las capturas necesitan Android 11
        Iconos v = new Iconos(s);
        WindowManager.LayoutParams q = new WindowManager.LayoutParams(-1, -1, 2032, WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS | WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED, PixelFormat.TRANSLUCENT);
        q.setTitle("Skycloude iconos");
        Servicio.muesca(q);
        ((WindowManager) s.getSystemService(Context.WINDOW_SERVICE)).addView(v, q);
        v.dentro = true;
        return v;
    }

    void quita() { dentro = false; removeCallbacks(this); l.clear(); try { ((WindowManager) s.getSystemService(Context.WINDOW_SERVICE)).removeView(this); } catch (RuntimeException e) { } }

    void golpe(float f, float g) { if (l.isEmpty()) return; fuerza = f; grave = g; golpe = SystemClock.uptimeMillis(); invalidate(); }

    // ---------- donde estan los iconos
    @Override public void run() {
        if (!dentro) return;
        List<Uno> q = new ArrayList<Uno>();
        StringBuilder t = new StringBuilder();
        try {
            AccessibilityNodeInfo r = s.getRootInActiveWindow();
            if (r != null && inicio.contentEquals(String.valueOf(r.getPackageName()))) busca(r, q, t, 0, new Rect());
        } catch (RuntimeException e) { q.clear(); }
        String ya = q.size() < 2 ? "" : t.toString();
        if (!ya.equals(puesto)) { l = new ArrayList<Uno>(); puesto = ""; invalidate(); } // cambio de pagina o de app: las copias viejas ya no sirven
        long a = SystemClock.uptimeMillis();
        if (!ya.isEmpty() && ya.equals(visto) && puesto.isEmpty() && !pide && a - foto > 1300) captura(q, ya);
        visto = ya;
        postDelayed(this, 420);
    }

    private void busca(AccessibilityNodeInfo n, List<Uno> q, StringBuilder t, int hondo, Rect r) {
        if (n == null || hondo > 40 || q.size() > 44) return;
        CharSequence x = n.getText() != null && n.getText().length() > 0 ? n.getText() : n.getContentDescription();
        n.getBoundsInScreen(r);
        float w = getWidth(), h = getHeight();
        if (n.getChildCount() == 0 && n.isVisibleToUser() && (n.isClickable() || n.isLongClickable()) && x != null && x.length() > 0 && r.width() > w * .1f && r.width() < w * .34f && r.height() > w * .1f && r.height() < h * .2f && r.height() > r.width() * .55f) {
            Uno u = new Uno();
            boolean nombre = n.getText() != null && n.getText().length() > 0 && r.height() > r.width() * .9f;
            u.l = Math.min(r.width(), nombre ? r.height() * .76f : r.height());
            u.x = r.exactCenterX();
            u.y = r.top + (nombre ? r.height() * .4f : r.height() * .5f);
            u.n = q.size();
            q.add(u);
            t.append(r.left).append(',').append(r.top).append(x).append(';');
        }
        for (int i = 0; i < n.getChildCount(); i++) busca(n.getChild(i), q, t, hondo + 1, r);
    }

    private void captura(final List<Uno> q, final String de) {
        pide = true;
        foto = SystemClock.uptimeMillis();
        try {
            Class<?> k = Class.forName("android.accessibilityservice.AccessibilityService$TakeScreenshotCallback");
            Object c = Proxy.newProxyInstance(k.getClassLoader(), new Class<?>[] { k }, new InvocationHandler() {
                @Override public Object invoke(Object o, Method m, Object[] a) {
                    if (m.getName().equals("onSuccess")) try { recorta(a[0], q, de); } catch (Exception e) { }
                    if (m.getName().startsWith("on")) pide = false;
                    return m.getName().equals("hashCode") ? 1 : m.getName().equals("equals") ? (Object) (o == a[0]) : null;
                }
            });
            AccessibilityService.class.getMethod("takeScreenshot", int.class, Executor.class, k).invoke(s, 0, new Executor() { @Override public void execute(Runnable r) { post(r); } }, c);
        } catch (Exception e) { pide = false; }
    }

    private void recorta(Object r, List<Uno> q, String de) throws Exception {
        Object h = r.getClass().getMethod("getHardwareBuffer").invoke(r);
        Bitmap d = (Bitmap) Bitmap.class.getMethod("wrapHardwareBuffer", h.getClass(), Class.forName("android.graphics.ColorSpace")).invoke(null, h, r.getClass().getMethod("getColorSpace").invoke(r));
        Bitmap b = d == null ? null : d.copy(Bitmap.Config.ARGB_8888, false);
        h.getClass().getMethod("close").invoke(h);
        if (b == null || !de.equals(visto) || !dentro) return;
        for (Uno u : q) {
            int n = Math.round(u.l), x = Math.round(u.x - n / 2f), y = Math.round(u.y - n / 2f);
            u.b = Bitmap.createBitmap(n, n, Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(u.b);
            c.drawBitmap(b, -x, -y, null);
            Paint m = new Paint(Paint.ANTI_ALIAS_FLAG); // la orilla se desvanece, para que no se note el fondo que viene pegado
            m.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.DST_IN));
            m.setShader(new RadialGradient(n / 2f, n / 2f, n / 2f, new int[] { 0xFF000000, 0xFF000000, 0 }, new float[] { 0, .8f, 1 }, Shader.TileMode.CLAMP));
            c.drawRect(0, 0, n, n, m);
        }
        b.recycle();
        l = q;
        puesto = de;
    }

    // ---------- saltar
    @Override protected void onDraw(Canvas c) {
        long t0 = SystemClock.uptimeMillis() - golpe;
        if (t0 > 620 || l.isEmpty()) return;
        int[] o = new int[2];
        getLocationOnScreen(o);
        for (Uno u : l) {
            float t = (t0 - 90 * u.x / getWidth()) / 420f; // sale como ola, de izquierda a derecha
            if (t <= 0 || t >= 1 || u.b == null) continue;
            float k = (.6f * fuerza + .4f * grave) * (float) (Math.sin(Math.PI * Math.sqrt(t)));
            c.save();
            c.translate(u.x - o[0], u.y - o[1] - u.l * .1f * k);
            c.rotate((u.n % 2 == 0 ? 7 : -7) * k);
            float e = 1 + .24f * k;
            c.scale(e, e);
            c.drawBitmap(u.b, -u.l / 2, -u.l / 2, p);
            c.restore();
        }
        postInvalidateOnAnimation();
    }
}
