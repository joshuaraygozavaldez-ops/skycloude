package mx.vuelo.tres;

import android.app.Activity;
import android.app.KeyguardManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.media.AudioFormat;
import android.media.AudioManager;
import android.media.AudioRecord;
import android.media.MediaRecorder;
import android.os.BatteryManager;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.os.SystemClock;
import android.view.WindowManager;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** Lo llamas por su nombre y te escucha, sin abrir la app. El microfono se oye dentro del telefono: el audio no se guarda ni se manda,
 *  y solo cuando reconoce su nombre abre la voz de siempre. Si otra app usa el microfono, o hay una llamada, lo suelta.
 *  Creado por JOSHUARAY432 (@djjshf46) */
final class Llama extends Thread {
    static final String NOMBRE = "Skycloude";
    private static final int HZ = 16000;
    private static Llama uno;
    private static Oyente.Pesos pesos;
    private static Nombre.Base base;
    private static volatile String falla = "";
    private static volatile long desperto;
    private static volatile float ultimo = -9;
    private static final Handler UI = new Handler(Looper.getMainLooper());

    private final Context c;
    private volatile boolean vivo = true, oyendo;

    private Llama(Context c) { super("nombre"); this.c = c.getApplicationContext(); setDaemon(true); }

    // ---------- prender y apagar
    static boolean prendido(Context c) { return Cfg.de(c).getBoolean("llama", false); }

    static boolean permiso(Context c) { return c.checkCallingOrSelfPermission("android.permission.RECORD_AUDIO") == 0; }

    static String nombre(Context c) { String n = Cfg.de(c).getString("llama_n", "").trim(); return n.isEmpty() ? NOMBRE : n; }

    /** Lo revisa cada vez que cambia algo: arranca si hace falta y se detiene si ya no. */
    static void mira(Context c) { sola(c); Guardia.mira(c); }

    static synchronized void sola(Context c) {
        boolean q = prendido(c) && permiso(c) && (Tele.es(c) || Servicio.yo != null);
        if (q && (uno == null || !uno.isAlive())) { uno = new Llama(c); uno.start(); }
        else if (!q && uno != null) { uno.vivo = false; uno.interrupt(); uno = null; }
    }

    /** Para que tome el nombre, la voz o la sensibilidad nuevos. */
    private static void otraVez(Context c) { synchronized (Llama.class) { if (uno != null) { uno.vivo = false; uno.interrupt(); uno = null; } } mira(c); Guardia.refresca(c); }

    private static synchronized void carga(Context c) throws IOException {
        if (pesos == null) pesos = new Oyente.Pesos(c.getAssets().open("oido.bin"));
        if (base == null) base = new Nombre.Base(c.getAssets().open("nombre.bin"));
    }

    // ---------- el oido
    @Override public void run() {
        android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_DEFAULT);
        AudioRecord r = null;
        PowerManager.WakeLock luz = null;
        try {
            carga(c);
            Oyente o = new Oyente(pesos);
            SharedPreferences p = Cfg.de(c);
            Nombre n = new Nombre(base, Nombre.deFabrica(nombre(c)), Nombre.Mio.de(p.getString("llama_m", ""), base.W));
            float extra = new float[] { 1.1f, 0, -1.0f }[Math.max(0, Math.min(2, p.getInt("llama_s", 1)))];
            luz = ((PowerManager) c.getSystemService(Context.POWER_SERVICE)).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "skycloude:nombre");
            luz.setReferenceCounted(false);
            short[] b = new short[Oyente.PASO], cinta = new short[Oyente.PASO * 13]; // el ultimo segundo, por si apenas empieza a hablar
            int vueltas = 0, callado = 99, mal = 0, prisa = 0;
            long paso = 0;
            float piso = 80;
            long revisa = 0;
            while (vivo) {
                long ya = SystemClock.elapsedRealtime();
                if (ya > revisa) {
                    revisa = ya + 700;
                    boolean puede = puedo(r);
                    if (!puede && r != null) { suelta(r); r = null; luz.release(); }
                    oyendo = puede && r != null;
                    if (!puede) { Thread.sleep(600); revisa = 0; continue; }
                }
                if (r == null) {
                    r = abre();
                    if (r == null) { falla = "Otra app tiene el micrófono."; Thread.sleep(Math.min(8000, 800 * ++mal)); revisa = 0; continue; }
                    mal = 0; falla = ""; vueltas = 0; callado = 99; oyendo = true;
                    o.olvida(); n.olvida();
                    luz.acquire();
                }
                int hay = 0;
                while (hay < b.length && vivo) { int k = r.read(b, hay, b.length - hay); if (k <= 0) { hay = -1; break; } hay += k; }
                if (hay < b.length) { suelta(r); r = null; continue; }
                long t = SystemClock.elapsedRealtime();
                prisa = t - paso < 12 ? prisa + 1 : 0; // un microfono que contesta sin esperar gastaria todo el procesador
                paso = t;
                if (prisa > 25) Thread.sleep(70);
                System.arraycopy(cinta, b.length, cinta, 0, cinta.length - b.length);
                System.arraycopy(b, 0, cinta, cinta.length - b.length, b.length);
                vueltas++;
                double s = 0;
                for (short v : b) s += v * (double) v;
                float f = (float) Math.sqrt(s / b.length);
                piso = f < piso ? piso + (f - piso) * .3f : piso + (f - piso) * .012f;
                boolean suena = f > Math.max(70, piso * 1.9f);
                // en silencio no se calcula nada: asi casi no gasta
                if (!suena && ++callado > 22) { ultimo = -9; continue; }
                boolean vuelve = callado > 22 && suena;
                if (suena) callado = 0;
                if (vuelve) {
                    o.olvida(); n.olvida();
                    for (int i = Math.max(0, 13 - vueltas); i < 12; i++) { float[] e = o.paso(cinta, i * b.length); if (e != null) n.mira(e); }
                }
                float[] e = o.paso(b, 0);
                if (e == null) continue;
                float q = n.mira(e) - extra;
                ultimo = q;
                if (q > 0 && ya - desperto > 2500) {
                    desperto = ya;
                    suelta(r); r = null; luz.release(); oyendo = false;
                    despierta(c);
                    Thread.sleep(1500);
                    revisa = 0;
                }
            }
        } catch (InterruptedException e) { } catch (Throwable e) { falla = "No pude escuchar en este aparato."; android.util.Log.w("Skycloude", "nombre", e); }
        finally { oyendo = false; if (r != null) suelta(r); if (luz != null) luz.release(); }
    }

    private static AudioRecord abre() {
        int m = AudioRecord.getMinBufferSize(HZ, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT);
        if (m <= 0) return null;
        AudioRecord r = null;
        try {
            r = new AudioRecord(MediaRecorder.AudioSource.VOICE_RECOGNITION, HZ, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, Math.max(m, HZ * 2));
            if (r.getState() != AudioRecord.STATE_INITIALIZED) { r.release(); return null; }
            r.startRecording();
            if (r.getRecordingState() != AudioRecord.RECORDSTATE_RECORDING) { r.release(); return null; }
            return r;
        } catch (RuntimeException e) { if (r != null) r.release(); return null; }
    }

    private static void suelta(AudioRecord r) { try { r.stop(); } catch (RuntimeException e) { } r.release(); }

    /** Si ahora toca escuchar: ni en llamada, ni si otra app usa el microfono, ni mientras ya se le esta hablando. */
    private boolean puedo(AudioRecord r) {
        if (ocupado > SystemClock.elapsedRealtime()) return false;
        AudioManager a = (AudioManager) c.getSystemService(Context.AUDIO_SERVICE);
        if (a.getMode() != AudioManager.MODE_NORMAL || a.isMicrophoneMute()) return false;
        int cuando = Cfg.de(c).getInt("llama_c", 0);
        if (cuando > 0) {
            boolean luz = ((PowerManager) c.getSystemService(Context.POWER_SERVICE)).isInteractive();
            if (!luz && (cuando == 1 || !cargando())) return false;
        }
        return !otra(a, r);
    }

    private boolean cargando() {
        Intent i = c.registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        return i != null && i.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0;
    }

    /** Otra app esta grabando. Existe desde Android 7. */
    private static boolean otra(AudioManager a, AudioRecord r) {
        try {
            List<?> l = (List<?>) AudioManager.class.getMethod("getActiveRecordingConfigurations").invoke(a);
            int mio = r == null ? -1 : r.getAudioSessionId();
            for (Object o : l) if ((Integer) o.getClass().getMethod("getClientAudioSessionId").invoke(o) != mio) return true;
        } catch (Exception e) { }
        return false;
    }

    private static volatile long ocupado;

    /** La pantalla de voz avisa mientras usa el microfono. */
    static void ocupa(long ms) { ocupado = SystemClock.elapsedRealtime() + ms; }
    /** La llama Voz al cerrarse: sin números, porque ahí ese método no tiene dónde ponerlos. */
    static void suelta() { ocupa(800); }

    // ---------- cuando oye su nombre
    static void despierta(final Context c) {
        desperto = SystemClock.elapsedRealtime();
        ocupa(9000);
        PowerManager p = (PowerManager) c.getSystemService(Context.POWER_SERVICE);
        if (!p.isInteractive()) try { p.newWakeLock(PowerManager.SCREEN_BRIGHT_WAKE_LOCK | PowerManager.ACQUIRE_CAUSES_WAKEUP | PowerManager.ON_AFTER_RELEASE, "skycloude:luz").acquire(6000); } catch (RuntimeException e) { }
        UI.post(new Runnable() { @Override public void run() {
            if (Cfg.de(c).getBoolean("vibra", true)) try { ((android.os.Vibrator) c.getSystemService(Context.VIBRATOR_SERVICE)).vibrate(45); } catch (RuntimeException e) { }
            if (Tele.es(c)) { Tele.habla(c); return; }
            Servicio s = Servicio.yo;
            if (s == null) return;
            s.suena("pide");
            s.nota("Me llamaste. Te escucho.", "vuela");
            s.escuchar();
        } });
    }

    /** Si lo acaban de llamar, la pantalla de voz sale aunque el telefono este bloqueado. */
    static void vista(Activity a) {
        if (SystemClock.elapsedRealtime() - desperto > 6000 || desperto == 0) return;
        a.getWindow().addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED | WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON | WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        try { Activity.class.getMethod("setShowWhenLocked", boolean.class).invoke(a, true); Activity.class.getMethod("setTurnScreenOn", boolean.class).invoke(a, true); } catch (Exception e) { }
    }

    /** Quita su nombre del principio de la orden: «Jarvis, abre YouTube». */
    static String limpia(Context c, String t) {
        if (t == null) return "";
        String n = nombre(c);
        if (Nombre.deFabrica(n) || t.length() > 1500) return t;
        String q = t.replaceFirst("(?iu)^[\\s\u00BF\u00A1,.]*(?:(?:oye|hey|ok|hola)[, ]+)?" + Pattern.quote(n.replaceFirst("(?iu)^(?:oye|hey|ok|hola)[, ]+", "")) + "[\\s,.:!]+", "");
        return q.trim().isEmpty() ? t : q;
    }

    private static final Pattern SUAVES = Pattern.compile("di|moneda|azar|fecha|hora|bateria|linterna|timer|alarma|tele|tempo\\w*|hola");
    private static String guardada;
    private static BroadcastReceiver abre;

    /** Con el telefono bloqueado solo se hace lo que no enseña ni toca nada tuyo. Lo demas espera a que lo desbloquees. true si espera. */
    static boolean espera(final Servicio s, String t, boolean voz) {
        KeyguardManager k = (KeyguardManager) s.getSystemService(Context.KEYGUARD_SERVICE);
        if (!voz || k == null || !k.isKeyguardLocked() || Build.VERSION.SDK_INT >= 22 && !k.isDeviceLocked()) return false;
        List<Ordenes.Orden> l = Ordenes.leer(t);
        boolean suave = l != null && !l.isEmpty();
        if (l != null) for (Ordenes.Orden o : l) if (!SUAVES.matcher(o.k).matches() && !(o.k.equals("paso") && (o.a.startsWith("volume") || o.a.startsWith("media_")))) suave = false;
        if (suave) return false;
        guardada = t;
        s.nota(t, "orden");
        s.nota("Desbloquea el teléfono y lo hago.", "pausa");
        s.decir("Desbloquea el teléfono y lo hago", false);
        s.hablar("Desbloquea el teléfono y lo hago.");
        if (abre == null) {
            abre = new BroadcastReceiver() { @Override public void onReceive(Context c, Intent i) { termina(s, true); } };
            s.registerReceiver(abre, new IntentFilter(Intent.ACTION_USER_PRESENT));
        }
        UI.removeCallbacksAndMessages(abre);
        UI.postAtTime(new Runnable() { @Override public void run() { termina(s, false); } }, abre, SystemClock.uptimeMillis() + 45000);
        return true;
    }

    private static void termina(Servicio s, boolean hazla) {
        String t = guardada;
        guardada = null;
        if (abre != null) { try { s.unregisterReceiver(abre); } catch (RuntimeException e) { } UI.removeCallbacksAndMessages(abre); abre = null; }
        if (hazla && t != null) try { s.ordenar(t, true); } catch (Exception e) { }
    }

    // ---------- lo que pide la pantalla
    private static final List<short[]> TOMAS = new ArrayList<short[]>();
    private static String tomando = "";

    static JSONObject estado(Context c) throws JSONException {
        SharedPreferences p = Cfg.de(c);
        Llama l = uno;
        return new JSONObject().put("ok", true).put("va", prendido(c)).put("nombre", nombre(c)).put("fabrica", Nombre.deFabrica(nombre(c))).put("mia", !p.getString("llama_m", "").isEmpty()).put("sen", p.getInt("llama_s", 1)).put("cuando", p.getInt("llama_c", 0))
            .put("permiso", permiso(c)).put("oye", l != null && l.oyendo).put("nivel", ultimo).put("falla", Idioma.t(c, falla)).put("servicio", Servicio.yo != null || Tele.es(c)).put("bateria", ahorra(c)).put("tomas", TOMAS.size()).put("hace", desperto == 0 ? -1 : (SystemClock.elapsedRealtime() - desperto) / 1000);
    }

    /** true si Android puede dormir la app para ahorrar bateria. */
    private static boolean ahorra(Context c) { try { return !((PowerManager) c.getSystemService(Context.POWER_SERVICE)).isIgnoringBatteryOptimizations(c.getPackageName()); } catch (RuntimeException e) { return false; } }

    static JSONObject pide(Context c, String k, String v) throws JSONException {
        JSONObject r = new JSONObject();
        SharedPreferences.Editor e = Cfg.de(c).edit();
        if (k.equals("permiso")) { if (c instanceof Activity) ((Activity) c).requestPermissions(new String[] { "android.permission.RECORD_AUDIO" }, 22); return r.put("ok", true); }
        if (k.equals("prende")) {
            if (v.equals("true") && !Nombre.deFabrica(nombre(c)) && Cfg.de(c).getString("llama_m", "").isEmpty()) return estado(c).put("ok", false).put("t", "Primero dime cómo suena: toca «Enseñarle mi voz».");
            e.putBoolean("llama", v.equals("true")).apply();
            falla = "";
            mira(c);
            return estado(c);
        }
        if (k.equals("sen")) { e.putInt("llama_s", v.equals("0") ? 0 : v.equals("2") ? 2 : 1).apply(); otraVez(c); return estado(c); }
        if (k.equals("cuando")) { e.putInt("llama_c", v.equals("1") ? 1 : v.equals("2") ? 2 : 0).apply(); return estado(c); }
        if (k.equals("fabrica")) { e.remove("llama_n").remove("llama_m").apply(); otraVez(c); return estado(c).put("t", "Listo: ahora me llamo Skycloude."); }
        if (k.equals("bateria")) { try { c.startActivity(new Intent("android.settings.IGNORE_BATTERY_OPTIMIZATION_SETTINGS").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); return r.put("ok", true); } catch (RuntimeException x) { return r.put("ok", false); } }
        if (k.equals("empieza")) {
            String n = v.trim().replaceAll("\\s+", " ");
            String q = Reglas.norm(n).replaceAll("[^a-z]", "");
            if (q.length() < 4 || q.length() > 24) return r.put("ok", false).put("t", "Pon un nombre de 4 letras o más. Entre más largo, menos se confunde.");
            if (q.matches("(?:hey|oye|ok)?(?:google|siri|alexa|bixby|cortana)")) return r.put("ok", false).put("t", "Ese nombre ya lo usa otro asistente. Elige uno tuyo.");
            tomando = n;
            TOMAS.clear();
            ocupa(120000);
            return r.put("ok", true);
        }
        if (k.equals("deja")) { TOMAS.clear(); tomando = ""; ocupa(0); return estado(c); }
        return k.isEmpty() || k.equals("como") ? estado(c) : r;
    }

    /** Lo que tarda: grabar una vez el nombre, o aprenderlo. Se llama fuera de la pantalla. */
    static JSONObject tarda(Context c, String k) throws Exception {
        JSONObject r = new JSONObject();
        if (!permiso(c)) return r.put("ok", false).put("t", "Falta el permiso del micrófono.");
        carga(c);
        if (k.equals("graba")) {
            ocupa(120000);
            AudioRecord a = null;
            for (int i = 0; i < 12 && a == null; i++) { a = abre(); if (a == null) Thread.sleep(250); }
            if (a == null) return r.put("ok", false).put("t", "Otra app tiene el micrófono.");
            short[] m = new short[HZ * 5 / 2];
            try {
                a.read(new short[2400], 0, 2400); // el primer golpe del microfono no cuenta
                for (int i = 0; i < m.length; ) { int q = a.read(m, i, Math.min(1600, m.length - i)); if (q <= 0) break; i += q; }
            } finally { suelta(a); }
            int[] v = Nombre.voz(m);
            if (v == null) return r.put("ok", false).put("t", "No te oí. Acércate y dilo otra vez.");
            double seg = (v[1] - v[0]) / 16000.;
            if (v[0] < 800) return r.put("ok", false).put("t", "Empezaste muy pronto. Espera a que diga «Ahora».");
            if (seg > 1.9) return r.put("ok", false).put("t", "Se oyó muy largo. Di solo el nombre.");
            if (seg < .22) return r.put("ok", false).put("t", "Se oyó muy corto. Dilo completo.");
            TOMAS.add(m);
            return r.put("ok", true).put("n", TOMAS.size());
        }
        if (k.equals("aprende")) {
            if (TOMAS.size() < 4) return r.put("ok", false).put("t", "Faltan grabaciones.");
            Nombre.Mio m = Nombre.aprende(new Oyente(pesos), base, new ArrayList<short[]>(TOMAS));
            Cfg.de(c).edit().putString("llama_n", tomando).putString("llama_m", m.texto()).putBoolean("llama", true).commit();
            TOMAS.clear();
            ocupa(600);
            otraVez(c);
            return estado(c).put("t", "¡Listo! Ya puedes llamarme.");
        }
        return r;
    }
}
