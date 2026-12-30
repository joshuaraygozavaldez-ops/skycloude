package mx.vuelo.tres;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Outline;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.Gravity;
import android.view.InputDevice;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewOutlineProvider;
import android.view.WindowManager;
import android.webkit.JavascriptInterface;
import android.webkit.WebChromeClient;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import java.lang.ref.WeakReference;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** Un telefono virtual en la tele: paginas en su version de celular y las apps de telefono que tenga instaladas la tele, con un cursor que se
 *  mueve con las flechas del control o desde el telefono de verdad. No es un Android adentro de otro: eso no corre en una tele.
 *  Creado por JOSHUARAY432 (@djjshf46) */
public final class Movil extends Activity {
    private static WeakReference<Movil> viva = new WeakReference<Movil>(null);
    private static final Handler UI = new Handler(Looper.getMainLooper());
    private static final int ANCHO = 384, ALTO = 800, BORDE = 11; // en puntos, antes de achicarlo

    private FrameLayout todo, tel;
    private WebView casa, web;
    private Raton.Flecha flecha;
    private float dp, x, y, vx, vy;
    private boolean delante, echado, cargo;
    private int dx, dy;

    static boolean enfrente() { Movil m = viva.get(); return m != null && m.delante; }

    static void abre(Context c) { try { c.startActivity(new Intent(c, Movil.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); } catch (RuntimeException e) { } }

    // ---------- lo que se dibuja: el aparato, con su orilla y sus botones
    private static final class Marco extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF r = new RectF();
        private final float d;
        Marco(Context c, float d) { super(c); this.d = d; }
        @Override protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight(), o = BORDE * d;
            p.setShader(new LinearGradient(0, 0, w, h, new int[] { 0xFF6b6480, 0xFFd9d3ea, 0xFF4a4460, 0xFFa9a1c4 }, new float[] { 0, .35f, .6f, 1 }, Shader.TileMode.CLAMP));
            r.set(0, 0, w, h);
            c.drawRoundRect(r, 56 * d, 56 * d, p);
            p.setShader(null);
            p.setColor(0xFF07050d);
            r.inset(3 * d, 3 * d);
            c.drawRoundRect(r, 53 * d, 53 * d, p);
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        viva = new WeakReference<Movil>(this);
        dp = getResources().getDisplayMetrics().density;
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON | WindowManager.LayoutParams.FLAG_FULLSCREEN);
        todo = new FrameLayout(this);
        todo.setBackgroundDrawable(new android.graphics.drawable.GradientDrawable(android.graphics.drawable.GradientDrawable.Orientation.TL_BR, new int[] { 0xFF120A24, 0xFF2A1C55, 0xFF5A3B9A }));
        tel = new FrameLayout(this);
        tel.addView(new Marco(this, dp), new FrameLayout.LayoutParams(-1, -1));
        FrameLayout dentro = new FrameLayout(this);
        final float curva = 44 * dp;
        dentro.setOutlineProvider(new ViewOutlineProvider() { @Override public void getOutline(View v, Outline o) { o.setRoundRect(0, 0, v.getWidth(), v.getHeight(), curva); } });
        dentro.setClipToOutline(true);
        dentro.setBackgroundColor(0xFF120A24);
        int o = (int) (BORDE * dp);
        FrameLayout.LayoutParams q = new FrameLayout.LayoutParams(-1, -1);
        q.setMargins(o, o, o, o);
        tel.addView(dentro, q);
        try {
            // el inicio es de la app; las paginas van en otro navegador, que no puede llamar a nada de Skycloude
            casa = new WebView(this);
            Local.preparar(casa);
            casa.addJavascriptInterface(new Puerta(), "M");
            casa.setBackgroundColor(0xFF120A24);
            web = new WebView(this);
            WebSettings s = web.getSettings();
            s.setJavaScriptEnabled(true);
            s.setDomStorageEnabled(true);
            s.setAllowFileAccess(false);
            s.setAllowContentAccess(false);
            s.setGeolocationEnabled(false);
            s.setSaveFormData(false);
            s.setUseWideViewPort(true);
            s.setLoadWithOverviewMode(true);
            s.setMediaPlaybackRequiresUserGesture(false);
            s.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
            String ua = s.getUserAgentString();
            if (!ua.contains(" Mobile ")) s.setUserAgentString(ua.replaceFirst(" Safari/", " Mobile Safari/")); // para que las paginas manden su version de celular
            android.webkit.WebIconDatabase.getInstance().open(getDir("iconos", 0).getPath());
            web.setWebChromeClient(new WebChromeClient() { @Override public void onReceivedIcon(WebView w, android.graphics.Bitmap b) {
                String n = sitio(w.getUrl());
                if (n == null || b == null || b.getWidth() < 48) return; // mas chico se veria borroso
                Cfg.de(Movil.this).edit().putString("cara_" + n, Tele.icono(new android.graphics.drawable.BitmapDrawable(getResources(), b), 112, 112)).apply();
            } });
            web.setWebViewClient(new WebViewClient() {
                @Override public boolean shouldOverrideUrlLoading(WebView w, String u) { return !u.startsWith("https://") && !u.startsWith("http://"); } // «abrir en la app» no lleva a ningun lado aqui
                @Override public void onPageFinished(WebView w, String u) { if (cargo) return; cargo = true; w.clearHistory(); }
            });
            web.setVisibility(View.GONE);
            FrameLayout.LayoutParams lw = new FrameLayout.LayoutParams(-1, -1);
            lw.topMargin = (int) (34 * dp);
            lw.bottomMargin = (int) (44 * dp);
            dentro.addView(casa, new FrameLayout.LayoutParams(-1, -1));
            dentro.addView(web, lw);
            casa.loadUrl("https://vuelo.local/movil.html");
        } catch (RuntimeException e) { finish(); return; } // hay teles sin navegador por dentro
        todo.addView(tel, new FrameLayout.LayoutParams((int) (ANCHO * dp), (int) (ALTO * dp), Gravity.CENTER));
        flecha = new Raton.Flecha(this);
        todo.addView(flecha, new FrameLayout.LayoutParams(Raton.Flecha.lado(this), Raton.Flecha.lado(this)));
        setContentView(todo);
        todo.addOnLayoutChangeListener(new View.OnLayoutChangeListener() { @Override public void onLayoutChange(View v, int l, int t, int r, int b, int a, int e, int i, int u) { if (r - l != i - a || b - t != u - e) { x = (r - l) / 2f; y = (b - t) * .55f; acomoda(false); pon(); } } });
    }

    /** Parado o acostado: el aparato se achica para que quepa completo en la tele. */
    private void acomoda(boolean anima) {
        FrameLayout.LayoutParams l = (FrameLayout.LayoutParams) tel.getLayoutParams();
        int w = (int) ((echado ? ALTO : ANCHO) * dp), h = (int) ((echado ? ANCHO : ALTO) * dp);
        if (l.width != w) { l.width = w; l.height = h; tel.setLayoutParams(l); }
        float e = Math.min(todo.getWidth() * .96f / w, todo.getHeight() * .95f / h);
        if (anima) { tel.setRotation(echado ? -90 : 90); tel.setScaleX(e * .6f); tel.setScaleY(e * .6f); tel.animate().rotation(0).scaleX(e).scaleY(e).setDuration(420).start(); }
        else { tel.setScaleX(e); tel.setScaleY(e); }
    }

    private void pon() { flecha.setTranslationX(x); flecha.setTranslationY(y); }

    // ---------- el cursor
    /** Al llegar a la orilla del telefono, la pagina es la que se mueve. */
    private void corre(float a, float b) {
        float s = tel.getScaleX(), w = tel.getWidth() * s / 2, h = tel.getHeight() * s / 2, cx = todo.getWidth() / 2f, cy = todo.getHeight() / 2f, m = 26 * dp;
        float ny = y + b;
        if (web.getVisibility() == View.VISIBLE && (ny < cy - h + m || ny > cy + h - m * 1.6f)) gira(b * 2.2f);
        x = Math.max(cx - w, Math.min(cx + w - 4, x + a));
        y = Math.max(cy - h, Math.min(cy + h - 4, ny));
        pon();
    }

    private void gira(float n) {
        MotionEvent.PointerProperties q = new MotionEvent.PointerProperties();
        q.toolType = MotionEvent.TOOL_TYPE_MOUSE;
        MotionEvent.PointerCoords c = new MotionEvent.PointerCoords();
        c.x = x; c.y = Math.max(todo.getHeight() * .2f, Math.min(todo.getHeight() * .8f, y));
        c.setAxisValue(MotionEvent.AXIS_VSCROLL, -n / (64 * dp));
        long t = SystemClock.uptimeMillis();
        MotionEvent e = MotionEvent.obtain(t, t, MotionEvent.ACTION_SCROLL, 1, new MotionEvent.PointerProperties[] { q }, new MotionEvent.PointerCoords[] { c }, 0, 0, 1, 1, 0, 0, InputDevice.SOURCE_MOUSE, 0);
        todo.dispatchGenericMotionEvent(e);
        e.recycle();
    }

    private void toque(final long nace, int que) {
        MotionEvent e = MotionEvent.obtain(nace, SystemClock.uptimeMillis(), que, x, y, 0);
        e.setSource(InputDevice.SOURCE_TOUCHSCREEN);
        flecha.setVisibility(View.GONE);
        todo.dispatchTouchEvent(e);
        flecha.setVisibility(View.VISIBLE);
        e.recycle();
    }

    private void pica(final int n) {
        flecha.toca();
        final long t = SystemClock.uptimeMillis();
        toque(t, MotionEvent.ACTION_DOWN);
        UI.postDelayed(new Runnable() { @Override public void run() { toque(t, MotionEvent.ACTION_UP); if (n == 2) UI.postDelayed(new Runnable() { @Override public void run() { pica(1); } }, 90); } }, n == 0 ? 750 : 50);
    }

    private final Runnable anda = new Runnable() { @Override public void run() {
        if (dx == 0 && dy == 0) { vx = vy = 0; return; }
        float tope = 13 * dp, sube = .55f * dp; // despacio al principio, para atinarle; rapido si se deja presionado
        vx = dx == 0 ? 0 : Math.max(-tope, Math.min(tope, vx + dx * sube));
        vy = dy == 0 ? 0 : Math.max(-tope, Math.min(tope, vy + dy * sube));
        corre(vx, vy);
        todo.postOnAnimation(this);
    } };

    @Override public boolean dispatchKeyEvent(KeyEvent e) {
        int k = e.getKeyCode();
        boolean baja = e.getAction() == KeyEvent.ACTION_DOWN;
        int hx = k == KeyEvent.KEYCODE_DPAD_LEFT ? -1 : k == KeyEvent.KEYCODE_DPAD_RIGHT ? 1 : 0, hy = k == KeyEvent.KEYCODE_DPAD_UP ? -1 : k == KeyEvent.KEYCODE_DPAD_DOWN ? 1 : 0;
        if (hx != 0 || hy != 0) {
            boolean quieto = dx == 0 && dy == 0;
            if (hx != 0) dx = baja ? hx : 0; else dy = baja ? hy : 0;
            if (baja && quieto) { vx = hx * 2.2f * dp; vy = hy * 2.2f * dp; todo.postOnAnimation(anda); }
            return true;
        }
        if (k == KeyEvent.KEYCODE_DPAD_CENTER || k == KeyEvent.KEYCODE_ENTER && e.getDeviceId() >= 0) {
            if (baja && e.getRepeatCount() == 0) { nace = SystemClock.uptimeMillis(); flecha.toca(); toque(nace, MotionEvent.ACTION_DOWN); } else if (!baja && nace > 0) { toque(nace, MotionEvent.ACTION_UP); nace = 0; }
            return true;
        }
        if (k == KeyEvent.KEYCODE_MENU || k == KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE && web.getVisibility() != View.VISIBLE) { if (baja && e.getRepeatCount() == 0) voltea(); return true; }
        return super.dispatchKeyEvent(e);
    }

    private long nace;

    private void voltea() { echado = !echado; acomoda(true); avisa(); }

    private void inicio() { web.setVisibility(View.GONE); web.stopLoading(); web.loadUrl("about:blank"); cargo = false; casa.requestFocus(); avisa(); }

    private void regresa() { if (web.getVisibility() != View.VISIBLE) return; if (web.canGoBack() && !"about:blank".equals(web.copyBackForwardList().getItemAtIndex(web.copyBackForwardList().getCurrentIndex() - 1).getUrl())) web.goBack(); else inicio(); }

    @Override public void onBackPressed() { if (web != null && web.getVisibility() == View.VISIBLE) regresa(); else finish(); }

    private void avisa() { casa.evaluateJavascript("estado(" + (web.getVisibility() == View.VISIBLE) + "," + echado + ")", null); }

    @Override protected void onResume() { super.onResume(); viva = new WeakReference<Movil>(this); delante = true; if (web != null) { web.onResume(); casa.onResume(); } }
    @Override protected void onPause() { super.onPause(); delante = false; dx = dy = 0; if (web != null) { web.onPause(); casa.onPause(); } }
    @Override protected void onDestroy() { if (web != null) { web.destroy(); casa.destroy(); } super.onDestroy(); }

    // ---------- lo que llega desde el telefono de verdad
    private interface Algo { void haz(Movil m); }
    private static void ve(final Algo a) { UI.post(new Runnable() { @Override public void run() { Movil m = viva.get(); if (m != null && m.delante) a.haz(m); } }); }

    static void mueve(final int a, final int b) { ve(new Algo() { @Override public void haz(Movil m) { m.corre(a * m.dp / 2, b * m.dp / 2); } }); }
    static void clic(final int n) { ve(new Algo() { @Override public void haz(Movil m) { m.pica(n); } }); }
    static void rueda(final int n) { ve(new Algo() { @Override public void haz(Movil m) { m.gira(n * m.dp); } }); }
    static void escribe(final String t) { ve(new Algo() { @Override public void haz(Movil m) { (m.web.getVisibility() == View.VISIBLE ? m.web : m.casa).evaluateJavascript("document.execCommand('insertText',false," + JSONObject.quote(t).replace("\u2028", " ").replace("\u2029", " ") + ")", null); } }); }

    static boolean tecla(final String k) {
        ve(new Algo() { @Override public void haz(Movil m) {
            float n = 26 * m.dp;
            if (k.equals("ok")) m.pica(1); else if (k.equals("atras")) m.onBackPressed();
            else m.corre(k.equals("izquierda") ? -n : k.equals("derecha") ? n : 0, k.equals("arriba") ? -n : k.equals("abajo") ? n : 0);
        } });
        return true;
    }

    /** De que pagina es, como se llama en el inicio, y las apps de donde se puede tomar su icono si estan instaladas. */
    private static final String[][] SITIOS = {{"tiktok.com", "TikTok", "com.zhiliaoapp.musically", "com.ss.android.ugc.trill", "com.tiktok.tv"}, {"youtube.com", "YouTube", "com.google.android.youtube", "com.google.android.youtube.tv"}, {"instagram.com", "Instagram", "com.instagram.android"}, {"facebook.com", "Facebook", "com.facebook.katana"}, {"x.com", "X", "com.twitter.android"}, {"google.com", "Google", "com.google.android.googlequicksearchbox"}, {"twitch.tv", "Twitch", "tv.twitch.android.app"}, {"reddit.com", "Reddit", "com.reddit.frontpage"}, {"pinterest.com", "Pinterest", "com.pinterest"}, {"wikipedia.org", "Wikipedia", "org.wikipedia"}};

    private static String sitio(String u) {
        String h = u == null ? null : Uri.parse(u).getHost();
        if (h == null || !u.startsWith("https://")) return null;
        for (String[] s : SITIOS) if (h.equals(s[0]) || h.equals("www." + s[0]) || h.equals("m." + s[0]) || s[0].equals("wikipedia.org") && h.endsWith(".wikipedia.org")) return s[1];
        return null;
    }

    // ---------- lo que pide la pantalla de inicio
    final class Puerta {
        @JavascriptInterface public String datos() {
            JSONObject o = new JSONObject();
            try {
                JSONArray a = new JSONArray();
                PackageManager p = getPackageManager();
                // las que son de telefono: tienen icono normal pero no salen en el inicio de la tele
                for (ResolveInfo r : p.queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)) if (a.length() < 24 && !r.activityInfo.packageName.equals(getPackageName()) && p.queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory("android.intent.category.LEANBACK_LAUNCHER").setPackage(r.activityInfo.packageName), 0).isEmpty()) a.put(new JSONObject().put("n", r.loadLabel(p).toString()).put("p", r.activityInfo.packageName).put("i", Tele.icono(r.loadIcon(p), 96, 96)));
                JSONObject v = new JSONObject();
                for (String[] s : SITIOS) { String i = Cfg.de(Movil.this).getString("cara_" + s[1], ""); for (int k = 2; k < s.length; k++) try { i = Tele.icono(p.getApplicationIcon(s[k]), 112, 112); break; } catch (PackageManager.NameNotFoundException e) { } if (!i.isEmpty()) v.put(s[1], i); }
                o.put("en", Idioma.en(Movil.this)).put("apps", a).put("caras", v).put("hacker", Cfg.de(Movil.this).getString("cajon_hacker", "").equals("si")).put("color", Cfg.de(Movil.this).getInt("color", 0));
            } catch (JSONException e) { }
            return o.toString();
        }
        @JavascriptInterface public void ve(final String u) { if (u.startsWith("https://")) UI.post(new Runnable() { @Override public void run() { cargo = false; web.setVisibility(View.VISIBLE); web.loadUrl(u); web.requestFocus(); avisa(); } }); }
        @JavascriptInterface public void app(final String p) { UI.post(new Runnable() { @Override public void run() { Intent i = getPackageManager().getLaunchIntentForPackage(p); if (i != null) try { startActivity(i); } catch (RuntimeException e) { } } }); }
        @JavascriptInterface public void atras() { UI.post(new Runnable() { @Override public void run() { regresa(); } }); }
        @JavascriptInterface public void inicio() { UI.post(new Runnable() { @Override public void run() { Movil.this.inicio(); } }); }
        @JavascriptInterface public void voltea() { UI.post(new Runnable() { @Override public void run() { Movil.this.voltea(); } }); }
        @JavascriptInterface public void sal() { UI.post(new Runnable() { @Override public void run() { finish(); } }); }
        @JavascriptInterface public void borra() { UI.post(new Runnable() { @Override public void run() { android.webkit.CookieManager.getInstance().removeAllCookies(null); android.webkit.WebStorage.getInstance().deleteAllData(); web.clearCache(true); web.clearFormData(); } }); }
    }
}
