package mx.vuelo.tres;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.PixelFormat;
import android.media.AudioManager;
import android.media.audiofx.Visualizer;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.Looper;
import android.os.PowerManager;
import android.os.SystemClock;
import android.os.Vibrator;
import android.util.DisplayMetrics;
import android.view.Choreographer;
import android.view.WindowManager;
import org.json.JSONException;
import org.json.JSONObject;

/** Sigue el ritmo de lo que suena en el telefono y mueve la pantalla con cada golpe. El sonido se mide aqui mismo y se olvida: no se graba ni sale. */
final class Ritmo implements Runnable, Choreographer.FrameCallback {
    private static Ritmo uno;
    private static volatile String como = "";
    private static volatile int bpm;
    // los BPM de cada cancion se miden una vez y se recuerdan: el widget los usa sin tener que escuchar todo el tiempo
    private static final java.util.Map<String, Integer> SABE = java.util.Collections.synchronizedMap(new java.util.HashMap<String, Integer>());

    static int de(String clave) { Integer n = SABE.get(clave); return n == null ? 0 : n; }

    private final Servicio s;
    private final Handler ui = new Handler(Looper.getMainLooper()), h;
    private final HandlerThread hilo = new HandlerThread("ritmo");
    private final AudioManager audio;
    private final PowerManager luzp;
    private final Lupa lupa;
    private volatile boolean vivo = true;
    private Visualizer v;
    private Golpe g = new Golpe();
    private long reintenta, desde, callado;
    private float nivel;
    private static volatile String detalle = "";
    private static volatile boolean lupaNo;
    private static volatile int fijo; // BPM que marco la persona con toques, si el telefono no deja oir
    private String cual = "";
    private volatile float grave;
    // solo en el hilo de la pantalla
    private Luz luz;
    private Baile baile;
    private Barras barras;
    private int ancho, alto;
    private boolean ligera;
    private volatile boolean cerca, mueve;
    private float fuerza, lado = 1, cx, cy, amp;
    private volatile long t0;

    private Ritmo(Servicio s) {
        this.s = s;
        audio = (AudioManager) s.getSystemService(Context.AUDIO_SERVICE);
        luzp = (PowerManager) s.getSystemService(Context.POWER_SERVICE);
        lupa = new Lupa(s);
        hilo.start();
        h = new Handler(hilo.getLooper());
        h.post(this);
    }

    private static boolean si(Context c, String k) { return Cfg.de(c).getBoolean(k, false); }

    /** Lo prende o lo apaga segun los ajustes. Se llama cada vez que algo cambia. */
    static void mira(final Servicio s) {
        if (s == null) return;
        new Handler(Looper.getMainLooper()).post(new Runnable() { @Override public void run() {
            boolean q = Servicio.yo == s && (si(s, "ritmo") || !si(s, "sinambiente") && (!si(s, "ritmo") && si(s, "orillas") || permiso(s) && Cartel.ids(s).length > 0));
            if (q && uno == null) uno = new Ritmo(s);
            else if (!q) para();
        } });
    }

    static void para() {
        if (uno == null) return;
        final Ritmo r = uno;
        uno = null;
        como = detalle = "";
        bpm = fijo = 0;
        r.vivo = false;
        r.h.post(new Runnable() { @Override public void run() { r.suelta(); r.hilo.quit(); } });
        r.quieta();
        r.apaga();
    }

    /** Marca el ritmo a mano: n golpes por minuto, o 0 para volver a escuchar. */
    static void fija(int n) { fijo = n < 40 || n > 240 ? 0 : n; }

    static boolean permiso(Context c) { return c.checkSelfPermission("android.permission.RECORD_AUDIO") == 0; }

    static JSONObject estado(Context c) throws JSONException {
        return new JSONObject().put("ok", true).put("oye", true).put("apps", true).put("vibra", true).put("permiso", permiso(c)).put("servicio", Servicio.yo != null).put("como", como).put("bpm", fijo > 0 ? fijo : bpm).put("copia", Baile.puede()).put("lupano", lupaNo).put("detalle", detalle);
    }

    // ---------- escuchar
    private void suelta() { if (v != null) { try { v.release(); } catch (RuntimeException e) { } v = null; } }

    private boolean abre(long ya) {
        if (v != null) return true;
        if (!permiso(s)) { como = "permiso"; return false; }
        if (ya < reintenta) return false;
        try {
            v = new Visualizer(0); // 0: todo lo que sale por la bocina o los audifonos
            v.setCaptureSize(Math.min(Golpe.VENTANA, Visualizer.getCaptureSizeRange()[1]));
            // con el volumen bajo, los 8 bits de Android no alcanzan: se pide la onda estirada y aparte que tan fuerte iba de verdad
            v.setScalingMode(Visualizer.SCALING_MODE_NORMALIZED);
            v.setMeasurementMode(Visualizer.MEASUREMENT_MODE_PEAK_RMS);
            nivel = 0;
            callado = ya;
            v.setEnabled(true);
            g = new Golpe();
            return true;
        } catch (RuntimeException e) {
            suelta();
            como = "no";
            reintenta = ya + 15000;
            return false;
        }
    }

    private boolean ocupado() { return s.piloto.ocupado || s.piloto.enPaso; }

    @Override public void run() {
        if (!vivo) return;
        long ya = SystemClock.uptimeMillis();
        int espera = 20;
        try {
            if (!si(s, "sinambiente")) Ambiente.mira(s, ya);
            if (si(s, "ritmo") && ya - desde > 2000) { desde = ya; String c = Rola.clave(s); if (!c.equals(cual)) { cual = c; g = new Golpe(); bpm = 0; } }
            // mientras Claude o una orden usan la pantalla, se queda quieta: si no, los toques caerian chuecos
            if (!audio.isMusicActive() || !luzp.isInteractive() || ocupado()) { suelta(); bpm = 0; como = "calla"; espera = 900; pon(false); }
            else if (!si(s, "ritmo") && !falta(ya)) { suelta(); espera = 900; pon(true); }
            else if (fijo > 0) {
                suelta();
                Barras.calla();
                pon(true);
                como = "fijo";
                espera = 60000 / fijo;
                ui.post(new Runnable() { @Override public void run() { golpe(.8f); } });
            }
            else if (abre(ya)) {
                pon(true);
                como = "oye";
                byte[] b = new byte[v.getCaptureSize()];
                if (v.getWaveForm(b) == Visualizer.SUCCESS) {
                    float[] x = new float[b.length];
                    Visualizer.MeasurementPeakRms m = new Visualizer.MeasurementPeakRms();
                    float pico = v.getMeasurementPeakRms(m) == Visualizer.SUCCESS ? (float) Math.pow(10, m.mPeak / 2000.0) : 1;
                    nivel = Math.max(pico, nivel * .9975f); // lo mas fuerte de los ultimos segundos: contra eso se mide todo
                    boolean hay = pico > .0004f;
                    if (hay) callado = ya;
                    if (ya - callado > 6000) como = "mudo"; // suena algo, pero este telefono no deja oirlo
                    float k = hay ? pico / Math.max(nivel, .0008f) / 128f : 0;
                    for (int i = 0; i < b.length; i++) x[i] = ((b[i] & 255) - 128) * k;
                    if (ya / 1000 % 2 == 0) detalle = "sonido " + Math.round(20 * Math.log10(Math.max(pico, .00001f))) + " dB, bajo " + Math.round(grave * 100) + ", pantalla " + (cerca ? "con zoom" : Baile.dice.isEmpty() ? "no" : Baile.dice);
                    byte[] q = new byte[b.length];
                    if (hay && barras != null && v.getFft(q) == Visualizer.SUCCESS) Barras.oye(q); else Barras.calla();
                    final float f = g.mira(Golpe.graves(x, v.getSamplingRate() / 1000f), ya);
                    grave = g.grave();
                    if (grave > .3f && cerca && !mueve && SystemClock.uptimeMillis() - t0 > 330) ui.post(new Runnable() { @Override public void run() { arranca(); } });
                    if (f > 0) { bpm = g.bpm(ya); if (bpm > 0 && g.cuantos() > 9 && !cual.isEmpty() && Math.abs(de(cual) - bpm) > 3) { if (SABE.size() > 80) SABE.clear(); SABE.put(cual, bpm); Cartel.mira(s); } ui.post(new Runnable() { @Override public void run() { golpe(f); } }); }
                    else if (bpm > 0 && g.bpm(ya) == 0) bpm = 0;
                }
            } else { espera = 900; pon(true); }
        } catch (RuntimeException e) { suelta(); espera = 2000; }
        if (vivo) h.postDelayed(this, espera);
    }

    /** Sin «Al ritmo» prendido solo se escucha un ratito por cancion, lo justo para que el widget sepa sus BPM. */
    private boolean falta(long ya) {
        String k = Rola.clave(s);
        if (!k.equals(cual)) { cual = k; desde = ya; }
        return !k.isEmpty() && de(k) == 0 && ya - desde < 25000 && !si(s, "sinambiente") && Cartel.ids(s).length > 0;
    }

    // ---------- moverse, en el hilo de la pantalla
    private volatile boolean puesto;

    private void pon(final boolean q) {
        final boolean cambia = q != puesto;
        puesto = q;
        if (!cambia && !q) return;
        if (!cambia && SystemClock.uptimeMillis() % 1000 > 30) return; // con la musica puesta, se revisa cada segundo
        ui.post(new Runnable() { @Override public void run() { if (!vivo) return; if (q) prende(); else { quieta(); apaga(); } } });
    }

    private void prende() {
        SharedPreferences c = Cfg.de(s);
        DisplayMetrics m = new DisplayMetrics();
        wm().getDefaultDisplay().getRealMetrics(m);
        boolean lig = Nuevo.ligero(s);
        if (m.widthPixels != ancho || m.heightPixels != alto || lig != ligera) { quieta(); apaga(); ancho = m.widthPixels; alto = m.heightPixels; ligera = lig; } // giro la pantalla
        boolean rit = c.getBoolean("ritmo", false), orillas = !c.getBoolean("sinambiente", false) && (rit ? !c.getBoolean("sinmarco", false) : c.getBoolean("orillas", false));
        boolean bar = rit && como.matches("oye|fijo") && !c.getBoolean("sinvisual", false) && !Estela.sinAnimaciones(s), izq = c.getBoolean("visualizq", false);
        if (orillas) {
            if (luz == null) try {
                sueltaBaile(); // la copia va siempre hasta arriba
                Luz l = new Luz(s);
                WindowManager.LayoutParams p = new WindowManager.LayoutParams(ancho, alto, 2032, WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS | WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED, PixelFormat.TRANSLUCENT);
                p.gravity = android.view.Gravity.TOP | android.view.Gravity.LEFT;
                p.setTitle("Skycloude ambiente");
                Servicio.muesca(p);
                wm().addView(l, p);
                luz = l;
            } catch (RuntimeException e) { }
            if (luz != null) luz.colores(Ambiente.col);
        } else apagaLuz();
        if (barras != null && (!bar || barras.izq != izq)) sueltaBarras();
        if (bar && barras == null) try { sueltaBaile(); barras = Barras.pon(s, izq); } catch (RuntimeException e) { }
        boolean lup = c.getBoolean("ritmo", false) && !c.getBoolean("ritmosolo", false) && como.matches("oye|fijo") && !Estela.sinAnimaciones(s);
        int f = c.getInt("ritmof", 0);
        float e = f == 1 ? 1.018f : f == 2 ? 1.05f : 1.032f;
        boolean copia = lup && Baile.puede() && !c.getBoolean("ritmolupa", false), ico = lup && Baile.puede() && !c.getBoolean("siniconos", false);
        if (!copia && !ico) sueltaBaile();
        else {
            if (baile == null) try { baile = Baile.pon(s, h, m); } catch (RuntimeException x) { Baile.dice = "sin permiso"; }
            if (baile != null) baile.modo(ico, copia && !lig ? 1 + (e - 1) * 1.35f : 0, luz, barras);
        }
        if (!lup || copia) { lejos(); lupaNo = false; }
        else if (!cerca || amp != e) {
            cx = m.widthPixels / 2f;
            cy = m.heightPixels / 2f;
            amp = e;
            cerca = lupa.pon(e);
            lupaNo = !cerca;
            if (cerca) lupa.mueve(cx, cy);
        }
    }

    private WindowManager wm() { return (WindowManager) s.getSystemService(Context.WINDOW_SERVICE); }

    private void sueltaBaile() { if (baile != null) { baile.quita(); baile = null; } }

    private void quieta() { sueltaBaile(); lejos(); }

    private void lejos() { if (cerca) { cerca = false; lupa.quita(); } }

    private void sueltaBarras() { if (barras != null) { try { wm().removeView(barras); } catch (RuntimeException e) { } barras = null; } }

    private void apaga() { sueltaBarras(); apagaLuz(); }

    private void apagaLuz() { if (luz != null) { try { wm().removeView(luz); } catch (RuntimeException e) { } luz = null; } }

    private void arranca() { if (cerca && !mueve) { mueve = true; Choreographer.getInstance().postFrameCallback(this); } }

    private void golpe(float f) {
        if (!vivo || !puesto) return;
        Ambiente.fuerza = f;
        Ambiente.golpe = SystemClock.uptimeMillis();
        if (luz != null) luz.golpe(f);
        if (barras != null && como.equals("fijo")) barras.golpe(f);
        if (baile != null) baile.golpe(f, grave);
        if (s.boton != null) s.boton.golpe(f);
        fuerza = f;
        lado = -lado;
        t0 = SystemClock.uptimeMillis();
        arranca();
        if (si(s, "ritmov")) try { ((Vibrator) s.getSystemService(Context.VIBRATOR_SERVICE)).vibrate((long) (10 + 14 * f + 22 * grave)); } catch (RuntimeException e) { }
        Servidor.avisa("ritmo", "{\"f\":" + Math.round(f * 100) / 100f + ",\"g\":" + Math.round(grave * 100) / 100f + ",\"bpm\":" + bpm + "}");
    }

    @Override public void doFrame(long nanos) {
        float t = SystemClock.uptimeMillis() - t0;
        float b = grave;
        if (!cerca || t > 330 && b < .25f) { mueve = false; if (cerca) lupa.mueve(cx, cy); return; }
        // en cada golpe, un empujon que rebota y se apaga. Mientras el bajo siga sonando, un temblor corto encima
        float k = t > 330 ? 0 : fuerza * (float) (Math.exp(-t / 95) * Math.sin(Math.PI * 2 * t / 165 + .5)), mx = cx * (1 - 1 / amp), my = cy * (1 - 1 / amp);
        float q = b * b * .34f, w = SystemClock.uptimeMillis() % 100000;
        float x = lado * .66f * k + q * (float) Math.sin(w / 8.3), y = -.5f * Math.abs(k) + q * .8f * (float) Math.sin(w / 6.7 + 1);
        lupa.mueve(cx + mx * Math.max(-1, Math.min(1, x)), cy + my * Math.max(-1, Math.min(1, y)));
        Choreographer.getInstance().postFrameCallback(this);
    }
}
