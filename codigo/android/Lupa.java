package mx.vuelo.tres;

import android.accessibilityservice.AccessibilityService;
import java.lang.reflect.Method;

/** Mueve la pantalla completa, con todas las apps, usando la lupa de accesibilidad de Android: la acerca apenas y mueve su centro. */
final class Lupa {
    private final Object c;
    private Method escala, centro, regresa;
    private boolean puesta;

    Lupa(AccessibilityService s) {
        Object o = null;
        try {
            o = AccessibilityService.class.getMethod("getMagnificationController").invoke(s);
            escala = o.getClass().getMethod("setScale", float.class, boolean.class);
            centro = o.getClass().getMethod("setCenter", float.class, float.class, boolean.class);
            regresa = o.getClass().getMethod("reset", boolean.class);
        } catch (Exception e) { o = null; }
        c = o;
    }

    private boolean pide(Method m, Object... a) { try { return c != null && Boolean.TRUE.equals(m.invoke(c, a)); } catch (Exception e) { return false; } }

    boolean pon(float e) { return puesta = pide(escala, e, false); }

    void mueve(float x, float y) { if (puesta) pide(centro, x, y, false); }

    void quita() { if (puesta) { puesta = false; pide(regresa, true); } }
}
