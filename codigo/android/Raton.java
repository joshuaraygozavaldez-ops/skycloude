package mx.vuelo.tres;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.os.Handler;
import android.os.Looper;
import android.util.DisplayMetrics;
import android.view.View;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityNodeInfo;

/** El cursor en la tele: lo mueves desde tu telefono como un mouse, encima de cualquier app. Tambien mueve la seleccion con flechas
 *  en teles viejas que no traen ese permiso. Creado por JOSHUARAY432 (@djjshf46) */
final class Raton {
    private static final Handler UI = new Handler(Looper.getMainLooper());
    private static float x = -1, y;
    private static Flecha v;
    private static WindowManager wm;
    private static WindowManager.LayoutParams p;

    private Raton() {}

    /** La flecha, dibujada: la misma en el telefono virtual. */
    static final class Flecha extends View {
        private final Paint a = new Paint(Paint.ANTI_ALIAS_FLAG), b = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path f = new Path();
        float pica;
        Flecha(Context c) {
            super(c);
            float d = c.getResources().getDisplayMetrics().density;
            f.moveTo(2 * d, 2 * d); f.lineTo(2 * d, 25 * d); f.lineTo(8 * d, 19.5f * d); f.lineTo(12 * d, 28 * d); f.lineTo(16 * d, 26 * d); f.lineTo(12.2f * d, 17.8f * d); f.lineTo(20 * d, 17.5f * d); f.close();
            a.setColor(Motor.COLOR[Math.max(0, Math.min(Motor.COLOR.length - 1, Cfg.de(c).getInt("color", 0)))]);
            b.setColor(0xFFFFFFFF); b.setStyle(Paint.Style.STROKE); b.setStrokeWidth(2 * d); b.setStrokeJoin(Paint.Join.ROUND);
        }
        static int lado(Context c) { return (int) (30 * c.getResources().getDisplayMetrics().density); }
        @Override protected void onDraw(Canvas c) { c.save(); c.scale(1 - pica * .2f, 1 - pica * .2f); c.drawPath(f, a); c.drawPath(f, b); c.restore(); }
        void toca() { pica = 1; invalidate(); postDelayed(new Runnable() { @Override public void run() { pica = 0; invalidate(); } }, 110); }
    }

    private static final Runnable ADIOS = new Runnable() { @Override public void run() { quita(); } };

    static void quita() { UI.removeCallbacks(ADIOS); if (v != null) try { wm.removeView(v); } catch (RuntimeException e) { } v = null; }

    private static Servicio s() throws Exception { Servicio s = Servicio.yo; if (s == null) throw new Exception(Mando.FALTA); return s; }

    private static DisplayMetrics mide(Context c) { DisplayMetrics m = new DisplayMetrics(); ((WindowManager) c.getSystemService(Context.WINDOW_SERVICE)).getDefaultDisplay().getRealMetrics(m); return m; }

    static void mueve(final int dx, final int dy) throws Exception {
        if (Movil.enfrente()) { Movil.mueve(dx, dy); return; }
        final Servicio s = s();
        UI.post(new Runnable() { @Override public void run() {
            DisplayMetrics m = mide(s);
            if (x < 0) { x = m.widthPixels / 2f; y = m.heightPixels / 2f; }
            x = Math.max(0, Math.min(m.widthPixels - 2, x + dx * m.density / 2));
            y = Math.max(0, Math.min(m.heightPixels - 2, y + dy * m.density / 2));
            try {
                if (v == null) {
                    wm = (WindowManager) s.getSystemService(Context.WINDOW_SERVICE);
                    v = new Flecha(s);
                    p = new WindowManager.LayoutParams(Flecha.lado(s), Flecha.lado(s), Servicio.CAPA, WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS, PixelFormat.TRANSLUCENT);
                    p.gravity = android.view.Gravity.TOP | android.view.Gravity.LEFT;
                    p.x = (int) x; p.y = (int) y;
                    wm.addView(v, p);
                } else { p.x = (int) x; p.y = (int) y; wm.updateViewLayout(v, p); }
            } catch (RuntimeException e) { v = null; }
            UI.removeCallbacks(ADIOS);
            UI.postDelayed(ADIOS, 6000);
        } });
    }

    /** 1 clic, 2 doble clic, 0 dejar presionado. */
    static void clic(int n) throws Exception {
        if (Movil.enfrente()) { Movil.clic(n); return; }
        Servicio s = s();
        if (x < 0) { mueve(0, 0); return; }
        UI.post(new Runnable() { @Override public void run() { if (v != null) v.toca(); UI.removeCallbacks(ADIOS); UI.postDelayed(ADIOS, 6000); } });
        if (n == 2) s.doble((int) x, (int) y); else s.gesto((int) x, (int) y, (int) x, (int) y, n == 0 ? 700 : 60);
    }

    static void rueda(int n) throws Exception {
        if (Movil.enfrente()) { Movil.rueda(n); return; }
        Servicio s = s();
        DisplayMetrics m = mide(s);
        if (x < 0) { x = m.widthPixels / 2f; y = m.heightPixels / 2f; }
        float d = Math.max(-m.heightPixels * .45f, Math.min(m.heightPixels * .45f, n * m.density)), a = Math.max(20, Math.min(m.heightPixels - 20, y + d / 2)), b = Math.max(20, Math.min(m.heightPixels - 20, y - d / 2));
        s.gesto((int) x, (int) a, (int) x, (int) b, 160);
    }

    // ---------- flechas sin cursor
    private static AccessibilityNodeInfo primero(AccessibilityNodeInfo n, int hondo) {
        if (n == null || hondo > 25) return null;
        if (n.isFocusable() && n.isVisibleToUser() && n.isEnabled()) return n;
        for (int i = 0; i < n.getChildCount(); i++) { AccessibilityNodeInfo r = primero(n.getChild(i), hondo + 1); if (r != null) return r; }
        return null;
    }

    static boolean flecha(String k) throws Exception {
        AccessibilityNodeInfo r = s().getRootInActiveWindow();
        if (r == null) return false;
        AccessibilityNodeInfo f = r.findFocus(AccessibilityNodeInfo.FOCUS_INPUT);
        if (f == null) { f = primero(r, 0); return f != null && f.performAction(AccessibilityNodeInfo.ACTION_FOCUS); }
        if (k.equals("ok")) { for (; f != null; f = f.getParent()) if (f.isClickable() && f.performAction(AccessibilityNodeInfo.ACTION_CLICK)) return true; return false; }
        AccessibilityNodeInfo n = f.focusSearch(k.equals("arriba") ? View.FOCUS_UP : k.equals("abajo") ? View.FOCUS_DOWN : k.equals("izquierda") ? View.FOCUS_LEFT : View.FOCUS_RIGHT);
        if (n != null && n.performAction(AccessibilityNodeInfo.ACTION_FOCUS)) return true;
        for (AccessibilityNodeInfo q = f; q != null; q = q.getParent()) if (q.isScrollable() && q.performAction(k.equals("arriba") || k.equals("izquierda") ? AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD : AccessibilityNodeInfo.ACTION_SCROLL_FORWARD)) return true;
        return false;
    }

    static void escribe(String t) throws Exception {
        if (Movil.enfrente()) { Movil.escribe(t); return; }
        AccessibilityNodeInfo r = s().getRootInActiveWindow(), f = r == null ? null : r.findFocus(AccessibilityNodeInfo.FOCUS_INPUT);
        if (f == null || !f.isEditable()) throw new Exception("Primero elige en la tele dónde quieres escribir.");
        CharSequence a = f.getText();
        android.os.Bundle b = new android.os.Bundle();
        b.putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, (a == null || android.os.Build.VERSION.SDK_INT >= 26 && muestra(f) ? "" : a) + t);
        if (!f.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, b)) throw new Exception("Esa app no deja escribir desde aquí.");
    }

    private static boolean muestra(AccessibilityNodeInfo f) { try { return (Boolean) AccessibilityNodeInfo.class.getMethod("isShowingHintText").invoke(f); } catch (Exception e) { return false; } }
}
