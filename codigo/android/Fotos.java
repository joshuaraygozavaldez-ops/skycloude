package mx.vuelo.tres;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebView;

/** Deja elegir una foto para los adelantos del panel de admin. No necesita ningun permiso: la persona elige la foto. */
final class Fotos extends WebChromeClient {
    private static final int PIDE = 4433;
    private static ValueCallback<Uri[]> espera;
    private final Activity a;

    Fotos(Activity a) { this.a = a; }

    @Override public boolean onShowFileChooser(WebView w, ValueCallback<Uri[]> r, FileChooserParams p) {
        if (espera != null) { ValueCallback<Uri[]> v = espera; espera = null; v.onReceiveValue(null); }
        try {
            a.startActivityForResult(new Intent(Intent.ACTION_GET_CONTENT).addCategory(Intent.CATEGORY_OPENABLE).setType("image/*"), PIDE);
            espera = r;
            return true;
        } catch (RuntimeException e) { return false; }
    }

    /** Lo llama Principal cuando la persona ya eligio, o cuando se arrepintio. */
    static void resultado(int pide, int como, Intent d) {
        if (pide != PIDE || espera == null) return;
        ValueCallback<Uri[]> r = espera;
        espera = null;
        Uri u = como == Activity.RESULT_OK && d != null ? d.getData() : null;
        r.onReceiveValue(u == null ? null : new Uri[] {u});
    }
}
