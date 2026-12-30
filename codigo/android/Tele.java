package mx.vuelo.tres;

import android.app.Activity;
import android.app.UiModeManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ResolveInfo;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.speech.RecognitionListener;
import android.speech.SpeechRecognizer;
import android.speech.tts.TextToSpeech;
import android.util.Base64;
import android.view.KeyEvent;
import android.view.WindowManager;
import android.webkit.JavascriptInterface;
import android.webkit.WebView;
import java.io.ByteArrayOutputStream;
import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.Iterator;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** Skycloude en la tele: se maneja con el control, le hablas por el microfono del control y le mandas ordenes desde el telefono.
 *  Creado por JOSHUARAY432 (@djjshf46) */
public final class Tele extends Activity implements RecognitionListener {
    private static WeakReference<Tele> viva = new WeakReference<Tele>(null);
    private static final Handler UI = new Handler(Looper.getMainLooper());
    private static Boolean tele;
    private static volatile String dijo = "", contesto = "";
    private static volatile boolean aprende;

    private WebView w;
    private boolean lista, delante, oyendo, sistema;
    private SpeechRecognizer sr;
    private TextToSpeech tts;
    private boolean voz;

    static boolean es(Context c) {
        if (tele == null) try {
            tele = ((UiModeManager) c.getSystemService(Context.UI_MODE_SERVICE)).getCurrentModeType() == 4 || c.getPackageManager().hasSystemFeature("android.software.leanback") || c.getPackageManager().hasSystemFeature("amazon.hardware.fire_tv");
        } catch (RuntimeException e) { tele = false; }
        return tele;
    }

    static boolean enfrente() { Tele t = viva.get(); return t != null && t.delante; }

    /** En una tele, el icono de siempre tambien abre esta pantalla. */
    static void cambia(Activity a) { if (es(a) && !a.isFinishing()) { a.startActivity(new Intent(a, Tele.class)); a.finish(); } }

    /** Una flecha, OK o regresar que llego desde el telefono, cuando esta pantalla esta enfrente. */
    static boolean boton(final String k) {
        if (viva.get() == null) return false;
        UI.post(new Runnable() { @Override public void run() {
            Tele t = viva.get();
            if (t == null) return;
            if (k.equals("atras")) t.onBackPressed(); else t.js("boton_(" + JSONObject.quote(k) + ")");
        } });
        return true;
    }

    static void avisa(Context c) { UI.post(new Runnable() { @Override public void run() { Tele t = viva.get(); if (t != null && t.lista) t.js("oye(" + t.estado() + ")"); } }); }

    /** Alguien se quiere juntar: el codigo sale en grande, aunque se este viendo otra cosa. */
    static void codigo(final Context c) { UI.post(new Runnable() { @Override public void run() { if (!enfrente() && Mando.puedeAbrir(c)) abre(c, ""); avisa(c); } }); }

    private static void abre(Context c, String que) { try { c.startActivity(new Intent(c, Tele.class).putExtra("que", que).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP)); } catch (RuntimeException e) { } }

    /** Con la tele apagada: esta pantalla la despierta al abrirse. */
    static void prende(Context c) { if (Mando.puedeAbrir(c)) abre(c, "luz"); }

    static void habla(Context c) { Tele t = viva.get(); if (t != null && t.delante) t.oir(); else abre(c, "habla"); }

    /** El boton del control que la persona eligio para hablar. Solo funciona con el permiso de accesibilidad. */
    static boolean tecla(Servicio s, KeyEvent e) {
        if (!es(s) || aprende || e.getKeyCode() != Cfg.de(s).getInt("tele_b", -1)) return false;
        if (e.getAction() == KeyEvent.ACTION_DOWN && e.getRepeatCount() == 0) habla(s);
        return true;
    }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        viva = new WeakReference<Tele>(this);
        Nuevo.prueba(this);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON | WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON | WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED);
        try { Activity.class.getMethod("setTurnScreenOn", boolean.class).invoke(this, true); Activity.class.getMethod("setShowWhenLocked", boolean.class).invoke(this, true); } catch (Exception e) { } // desde Android 8.1
        SharedPreferences p = Cfg.de(this);
        if (!p.contains("boton")) p.edit().putBoolean("boton", false).apply(); // en la tele no hace falta el boton que flota
        try {
            w = new WebView(this);
            w.setBackgroundColor(0xFF120A24);
            Local.preparar(w);
            w.addJavascriptInterface(new Puerta(), "T");
            setContentView(w);
            w.loadUrl("https://vuelo.local/tele.html");
            w.requestFocus();
        } catch (RuntimeException e) { // hay teles sin navegador por dentro: aun asi obedece al telefono
            android.widget.TextView t = new android.widget.TextView(this);
            t.setTextSize(24);
            t.setPadding(80, 80, 80, 80);
            t.setTextColor(0xFFFFFFFF);
            t.setBackgroundColor(0xFF120A24);
            t.setText(Idioma.t(this, "Skycloude está listo en esta tele.") + "\n\n" + Canal.nombre(this) + "\n" + Canal.codigo());
            setContentView(t);
            w = null;
        }
        Guardia.mira(this);
        if (getIntent() != null && "habla".equals(getIntent().getStringExtra("que"))) UI.postDelayed(new Runnable() { @Override public void run() { oir(); } }, 700);
    }

    @Override protected void onNewIntent(Intent i) { super.onNewIntent(i); if ("habla".equals(i.getStringExtra("que"))) oir(); avisa(this); }

    @Override protected void onResume() { super.onResume(); viva = new WeakReference<Tele>(this); delante = true; if (w != null) w.onResume(); Guardia.mira(this); Llama.mira(this); avisa(this); }

    @Override protected void onPause() { super.onPause(); delante = false; if (w != null) w.onPause(); }

    @Override protected void onStop() { super.onStop(); if (oyendo && !sistema) calla(); }

    @Override protected void onDestroy() { calla(); if (tts != null) tts.shutdown(); if (w != null) w.destroy(); w = null; super.onDestroy(); }

    @Override public boolean dispatchKeyEvent(KeyEvent e) {
        int k = e.getKeyCode();
        if (aprende && e.getAction() == KeyEvent.ACTION_DOWN) {
            if (k == KeyEvent.KEYCODE_BACK) { aprende = false; avisa(this); return true; }
            if (k >= KeyEvent.KEYCODE_DPAD_UP && k <= KeyEvent.KEYCODE_DPAD_CENTER || k == KeyEvent.KEYCODE_ENTER || k == KeyEvent.KEYCODE_HOME || k == KeyEvent.KEYCODE_VOLUME_UP || k == KeyEvent.KEYCODE_VOLUME_DOWN || k == KeyEvent.KEYCODE_POWER) return true;
            aprende = false;
            Cfg.de(this).edit().putInt("tele_b", k).apply();
            avisa(this);
            return true;
        }
        if (e.getAction() == KeyEvent.ACTION_DOWN && e.getRepeatCount() == 0 && (k == KeyEvent.KEYCODE_SEARCH || k == 219 || k == 231)) { oir(); return true; }
        return super.dispatchKeyEvent(e);
    }

    @Override public void onBackPressed() { if (oyendo) { calla(); return; } if (w != null && lista) w.evaluateJavascript("atras()", new android.webkit.ValueCallback<String>() { @Override public void onReceiveValue(String v) { if (!"true".equals(v)) moveTaskToBack(true); } }); else moveTaskToBack(true); }

    private void js(String s) { if (w != null) w.evaluateJavascript(s.replace("\u2028", " ").replace("\u2029", " "), null); }

    // ---------- oir por el control
    private Intent pedido() {
        return new Intent("android.speech.action.RECOGNIZE_SPEECH").putExtra("android.speech.extra.LANGUAGE_MODEL", "free_form").putExtra("android.speech.extra.LANGUAGE", Idioma.oido(this)).putExtra("android.speech.extra.PARTIAL_RESULTS", true).putExtra("android.speech.extra.MAX_RESULTS", 3).putExtra("calling_package", getPackageName()).putExtra("android.speech.extra.PROMPT", Idioma.v("¿A dónde volamos?"));
    }

    private void oir() {
        if (oyendo) { if (sr != null) sr.stopListening(); return; }
        if (!Llama.permiso(this)) { requestPermissions(new String[] { "android.permission.RECORD_AUDIO" }, 31); return; }
        if (tts != null) tts.stop();
        Llama.ocupa(12000);
        if (!SpeechRecognizer.isRecognitionAvailable(this)) { deSistema(); return; }
        try {
            if (sr != null) sr.destroy();
            sr = SpeechRecognizer.createSpeechRecognizer(this);
            sr.setRecognitionListener(this);
            oyendo = true;
            js("escucha(1,'')");
            sr.startListening(pedido());
        } catch (RuntimeException e) { deSistema(); }
    }

    private void deSistema() {
        oyendo = false;
        sistema = true;
        try { startActivityForResult(pedido(), 7); } catch (RuntimeException e) { sistema = false; js("escucha(0,'')"); dice(false, Idioma.t(this, "Esta tele no tiene reconocimiento de voz. Háblale desde tu teléfono.")); }
    }

    private void calla() { oyendo = false; if (sr != null) { try { sr.destroy(); } catch (RuntimeException e) { } sr = null; } js("escucha(0,'')"); Llama.ocupa(500); }

    @Override public void onRequestPermissionsResult(int n, String[] p, int[] r) { if (n == 31 && r.length > 0 && r[0] == 0) oir(); else if (n == 31) deSistema(); Llama.mira(this); avisa(this); }

    @Override protected void onActivityResult(int n, int m, Intent i) {
        super.onActivityResult(n, m, i);
        if (n != 7) return;
        sistema = false;
        ArrayList<String> l = m != RESULT_OK || i == null ? null : i.getStringArrayListExtra("android.speech.extra.RESULTS");
        calla();
        if (l != null && !l.isEmpty()) manda(l.get(0), true);
    }

    @Override public void onResults(Bundle b) { String t = Voz.mejor(b.getStringArrayList("results_recognition")); calla(); if (t == null || t.trim().isEmpty()) dice(false, Idioma.t(this, "No te oí.")); else manda(t.trim(), true); }
    @Override public void onPartialResults(Bundle b) { ArrayList<String> l = b.getStringArrayList("results_recognition"); if (l != null && !l.isEmpty()) js("escucha(1," + JSONObject.quote(l.get(0)) + ")"); }
    @Override public void onError(int e) { boolean o = oyendo; calla(); if (!o) return; if (e == 6 || e == 7) dice(false, Idioma.t(this, "No te oí.")); else if (e == 1 || e == 2) dice(false, Idioma.t(this, "Sin internet para la voz")); else deSistema(); }
    @Override public void onRmsChanged(float f) { js("nivel(" + Math.max(0, Math.min(1, (f + 2) / 11)) + ")"); }
    @Override public void onReadyForSpeech(Bundle b) { }
    @Override public void onBeginningOfSpeech() { }
    @Override public void onBufferReceived(byte[] b) { }
    @Override public void onEndOfSpeech() { js("nivel(0)"); }
    @Override public void onEvent(int e, Bundle b) { }

    // ---------- ordenes
    private void manda(final String t, final boolean hablada) {
        dijo = t;
        js("va(" + JSONObject.quote(t) + ")");
        new Thread(new Runnable() { @Override public void run() {
            String r;
            boolean ok = true;
            try { r = Mando.libre(Tele.this, t); } catch (Exception e) { ok = false; r = e.getMessage() == null ? "La tele no pudo." : e.getMessage(); }
            final String s = Idioma.t(Tele.this, r);
            final boolean q = ok;
            UI.post(new Runnable() { @Override public void run() { dice(q, s); if (hablada) di(s); } });
        } }, "tele").start();
    }

    private void dice(boolean ok, String t) { contesto = t; js("dice(" + ok + "," + JSONObject.quote(t) + ")"); }

    private void di(final String t) {
        if (!Cfg.de(this).getBoolean("habla", true)) return;
        if (tts == null) tts = new TextToSpeech(getApplicationContext(), new TextToSpeech.OnInitListener() { @Override public void onInit(int s) { voz = s == TextToSpeech.SUCCESS; if (voz) di(t); } });
        else if (voz) { Idioma.tono(tts, this); try { tts.speak(t, TextToSpeech.QUEUE_FLUSH, null, "tele"); } catch (RuntimeException e) { } }
    }

    private JSONObject estado() {
        JSONObject o = new JSONObject();
        try {
            JSONArray a = new JSONArray();
            JSONObject l = Canal.amigos(this);
            for (Iterator<String> i = l.keys(); i.hasNext(); ) { String k = i.next(); a.put(new JSONObject().put("id", k).put("n", l.getJSONObject(k).optString("n"))); }
            SharedPreferences p = Cfg.de(this);
            String c = Canal.codigo();
            o.put("n", Canal.nombre(this)).put("ip", Canal.ip()).put("codigo", c).put("amigos", a).put("acc", Servicio.yo != null).put("abre", Build.VERSION.SDK_INT < 29 || Servicio.yo != null || Build.VERSION.SDK_INT >= 23 && android.provider.Settings.canDrawOverlays(this)).put("mic", Llama.permiso(this))
                .put("en", Idioma.en(this)).put("boton", p.getInt("tele_b", -1)).put("bn", p.getInt("tele_b", -1) < 0 ? "" : KeyEvent.keyCodeToString(p.getInt("tele_b", -1)).replace("KEYCODE_", "")).put("aprende", aprende).put("llama", Llama.estado(this)).put("hablando", oyendo)
                .put("micro", getPackageManager().hasSystemFeature("android.hardware.microphone")).put("habla", p.getBoolean("habla", true)).put("dijo", dijo).put("contesto", contesto).put("hacker", p.getString("cajon_hacker", "").equals("si")).put("cod", Servidor.CODIGO);
        } catch (JSONException e) { }
        return o;
    }

    /** El icono de una app de esta tele, o su letrero ancho. */
    static String cara(Context c, String p, boolean letrero) {
        try {
            Drawable d = null;
            for (ResolveInfo r : Mando.apps(c)) if (r.activityInfo.packageName.equals(p)) { if (letrero) d = r.activityInfo.loadBanner(c.getPackageManager()); if (letrero && d == null) d = r.activityInfo.applicationInfo.loadBanner(c.getPackageManager()); if (d == null) d = r.loadIcon(c.getPackageManager()); }
            if (d == null) return "";
            boolean ancha = letrero && d.getIntrinsicWidth() > d.getIntrinsicHeight() * 1.3;
            return icono(d, ancha ? 288 : 120, ancha ? 162 : 120);
        } catch (RuntimeException e) { return ""; }
    }

    static String icono(Drawable d, int x, int y) {
        try {
            Bitmap b = Bitmap.createBitmap(x, y, Bitmap.Config.ARGB_8888);
            d.setBounds(0, 0, x, y);
            d.draw(new Canvas(b));
            ByteArrayOutputStream o = new ByteArrayOutputStream();
            b.compress(Bitmap.CompressFormat.PNG, 100, o);
            b.recycle();
            return "data:image/png;base64," + Base64.encodeToString(o.toByteArray(), Base64.NO_WRAP);
        } catch (RuntimeException e) { return ""; }
    }

    final class Puerta {
        @JavascriptInterface public String estado() { UI.post(new Runnable() { @Override public void run() { lista = true; } }); return Tele.this.estado().toString(); }
        @JavascriptInterface public void habla() { UI.post(new Runnable() { @Override public void run() { oir(); } }); }
        @JavascriptInterface public void calla_() { UI.post(new Runnable() { @Override public void run() { calla(); } }); }
        @JavascriptInterface public void orden(final String t) { UI.post(new Runnable() { @Override public void run() { manda(Reglas.corta(t, 500), false); } }); }
        @JavascriptInterface public void movil() { UI.post(new Runnable() { @Override public void run() { Movil.abre(Tele.this); } }); }
        @JavascriptInterface public String apps() { try { return Mando.lista(Tele.this).toString(); } catch (JSONException e) { return "[]"; } }
        @JavascriptInterface public String cara(String p) { return Tele.cara(Tele.this, p, true); }
        @JavascriptInterface public void hacker(boolean v) { Cfg.de(Tele.this).edit().putString("cajon_hacker", v ? "si" : "").apply(); avisa(Tele.this); }
        @JavascriptInterface public void nombre(String n) { Cfg.de(Tele.this).edit().putString("tele_n", Reglas.corta(n.trim(), 30)).apply(); avisa(Tele.this); }
        @JavascriptInterface public void olvida(String id) { Canal.olvida(Tele.this, id); avisa(Tele.this); }
        @JavascriptInterface public void aprende(boolean si) { aprende = si; avisa(Tele.this); }
        @JavascriptInterface public void sinboton() { Cfg.de(Tele.this).edit().remove("tele_b").apply(); avisa(Tele.this); }
        @JavascriptInterface public void idioma(String l) { Cfg.de(Tele.this).edit().putString("idioma", l.equals("en") ? "en" : "es").apply(); avisa(Tele.this); }
        @JavascriptInterface public void voz(boolean si) { Cfg.de(Tele.this).edit().putBoolean("habla", si).apply(); avisa(Tele.this); }
        @JavascriptInterface public String llama(String k, String v) { try { return Llama.pide(Tele.this, k, v).toString(); } catch (JSONException e) { return "{}"; } }
        @JavascriptInterface public void permiso(final String k) { UI.post(new Runnable() { @Override public void run() {
            if (k.equals("mic")) { requestPermissions(new String[] { "android.permission.RECORD_AUDIO" }, 32); return; }
            Intent[] l = k.equals("abre") ? new Intent[] { new Intent("android.settings.action.MANAGE_OVERLAY_PERMISSION", Uri.parse("package:" + getPackageName())), new Intent("android.settings.action.MANAGE_OVERLAY_PERMISSION"), new Intent("android.settings.SETTINGS") } : new Intent[] { new Intent("android.settings.ACCESSIBILITY_SETTINGS"), new Intent("android.settings.SETTINGS") };
            for (Intent i : l) try { startActivity(i); return; } catch (RuntimeException e) { }
        } }); }
    }
}
