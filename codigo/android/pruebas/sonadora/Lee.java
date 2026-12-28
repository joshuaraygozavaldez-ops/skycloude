package mx.skycloude.sonadora;

import android.accessibilityservice.AccessibilityServiceInfo;
import android.app.Instrumentation;
import android.app.UiAutomation;
import android.graphics.Rect;
import android.os.Bundle;
import android.util.Base64;
import android.view.accessibility.AccessibilityNodeInfo;

/** Lee los textos de la pantalla sin apagar los demas permisos de accesibilidad: «uiautomator dump» si los apaga, y con ellos a Skycloude. */
public class Lee extends Instrumentation {
    private final StringBuilder s = new StringBuilder();

    @Override public void onCreate(Bundle b) { super.onCreate(b); start(); }

    @Override public void onStart() {
        Bundle r = new Bundle();
        try {
            UiAutomation u = (UiAutomation) Instrumentation.class.getMethod("getUiAutomation", int.class).invoke(this, 1);
            AccessibilityServiceInfo i = u.getServiceInfo();
            i.flags |= AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS;
            u.setServiceInfo(i);
            AccessibilityNodeInfo n = null;
            for (int k = 0; k < 12 && (n = u.getRootInActiveWindow()) == null; k++) Thread.sleep(250);
            for (int k = 0; k < 4 && s.length() == 0; k++) { if (k > 0) Thread.sleep(400); n = u.getRootInActiveWindow(); anda(n, 0); }
        } catch (Exception e) { r.putString("falla", e.toString()); }
        r.putString("textos", Base64.encodeToString(s.toString().getBytes(), Base64.NO_WRAP));
        finish(0, r);
    }

    private void anda(AccessibilityNodeInfo n, int hondo) {
        if (n == null || hondo > 60) return;
        CharSequence t = n.getText(), d = n.getContentDescription();
        String q = t != null && t.toString().trim().length() > 0 ? t.toString() : d == null ? "" : d.toString();
        if (n.isEditable()) q = "CAMPO " + q;
        Rect b = new Rect();
        n.getBoundsInScreen(b);
        if (q.trim().length() > 0 && n.isVisibleToUser()) s.append(b.left).append(' ').append(b.top).append(' ').append(b.right).append(' ').append(b.bottom).append(' ').append(q.replace('\n', ' ').trim()).append('\n');
        for (int i = 0; i < n.getChildCount(); i++) anda(n.getChild(i), hondo + 1);
    }
}
