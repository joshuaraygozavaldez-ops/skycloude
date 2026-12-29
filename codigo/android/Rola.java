package mx.vuelo.tres;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.media.MediaMetadata;
import android.media.session.MediaController;
import android.media.session.MediaSessionManager;
import android.media.session.PlaybackState;
import android.os.SystemClock;
import android.provider.Settings;
import android.util.Base64;
import java.io.ByteArrayOutputStream;
import java.util.List;
import org.json.JSONException;
import org.json.JSONObject;

/** Que cancion suena en este telefono. La historia la busca la pantalla de la app, en cancion.js. */
final class Rola {
    private static volatile String q = "";
    private static volatile long n;

    private Rola() {}

    static boolean permiso(Context c) {
        String s = Settings.Secure.getString(c.getContentResolver(), "enabled_notification_listeners");
        return s != null && (":" + s).contains(":" + c.getPackageName() + "/");
    }

    static void pidePermiso(Context c) { c.startActivity(new Intent("android.settings.ACTION_NOTIFICATION_LISTENER_SETTINGS").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); }

    static JSONObject suena(Context c) throws JSONException {
        JSONObject r = new JSONObject().put("ok", true).put("permiso", permiso(c));
        MediaController m = r.getBoolean("permiso") ? cual(c) : null;
        MediaMetadata d = m == null ? null : m.getMetadata();
        PlaybackState p = m == null ? null : m.getPlaybackState();
        if (d == null || p == null) return r;
        long dur = d.getLong(MediaMetadata.METADATA_KEY_DURATION);
        return r.put("rola", new JSONObject().put("titulo", titulo(d)).put("artista", uno(d, MediaMetadata.METADATA_KEY_ARTIST, MediaMetadata.METADATA_KEY_ALBUM_ARTIST, MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE)).put("de", app(c, m.getPackageName()))
            .put("suena", toca(p)).put("dur", Math.max(0, dur)).put("pos", va(p.getPosition(), p.getLastPositionUpdateTime(), SystemClock.elapsedRealtime(), p.getPlaybackSpeed(), dur, toca(p))).put("arte", tapa(d) != null));
    }

    /** Por donde va, en milisegundos: la app de musica avisa de vez en cuando y aqui se cuenta lo que paso desde entonces. -1 si no se sabe. */
    static long va(long pos, long visto, long ya, float ritmo, long dur, boolean toca) {
        if (pos < 0) return -1;
        if (toca && visto > 0 && ya > visto) pos += (long) ((ya - visto) * (ritmo > 0 ? ritmo : 1));
        return dur > 0 ? Math.min(pos, dur) : pos;
    }

    private static boolean toca(PlaybackState p) { return p.getState() == PlaybackState.STATE_PLAYING || p.getState() == PlaybackState.STATE_BUFFERING; }

    private static String titulo(MediaMetadata d) { return uno(d, MediaMetadata.METADATA_KEY_TITLE, MediaMetadata.METADATA_KEY_DISPLAY_TITLE); }

    /** La que suena o, si no hay, la que esta en pausa. */
    static MediaController cual(Context c) {
        List<MediaController> l;
        try { l = ((MediaSessionManager) c.getSystemService(Context.MEDIA_SESSION_SERVICE)).getActiveSessions(new ComponentName(c, Oreja.class)); } catch (RuntimeException e) { return null; }
        MediaController pausa = null;
        for (MediaController m : l) {
            PlaybackState p = m.getPlaybackState();
            MediaMetadata d = m.getMetadata();
            if (p == null || d == null || titulo(d).isEmpty()) continue;
            if (toca(p)) return m;
            if (pausa == null && p.getState() == PlaybackState.STATE_PAUSED) pausa = m;
        }
        return pausa;
    }

    private static Bitmap tapa(MediaMetadata d) {
        for (String k : new String[] { MediaMetadata.METADATA_KEY_ALBUM_ART, MediaMetadata.METADATA_KEY_ART, MediaMetadata.METADATA_KEY_DISPLAY_ICON }) {
            Bitmap b = d.getBitmap(k);
            if (b != null && b.getWidth() > 40 && b.getHeight() > 40) return b;
        }
        return null;
    }

    /** «artista|titulo» de lo que suena, o "" si no se sabe. */
    static String clave(Context c) {
        MediaController m = permiso(c) ? cual(c) : null;
        MediaMetadata d = m == null ? null : m.getMetadata();
        return d == null ? "" : uno(d, MediaMetadata.METADATA_KEY_ARTIST, MediaMetadata.METADATA_KEY_ALBUM_ARTIST, MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE) + "|" + titulo(d);
    }

    static Bitmap bitmap(Context c) {
        MediaController m = permiso(c) ? cual(c) : null;
        MediaMetadata d = m == null ? null : m.getMetadata();
        return d == null ? null : tapa(d);
    }

    /** La portada que ya tiene la app de musica, para verla en grande. No sale del telefono. */
    static String arte(Context c) {
        MediaController m = permiso(c) ? cual(c) : null;
        MediaMetadata d = m == null ? null : m.getMetadata();
        Bitmap b = d == null ? null : tapa(d);
        if (b == null) return "";
        int l = Math.min(b.getWidth(), b.getHeight());
        b = Bitmap.createBitmap(b, (b.getWidth() - l) / 2, (b.getHeight() - l) / 2, l, l); // los videos la traen acostada
        if (l > 640) b = Bitmap.createScaledBitmap(b, 640, 640, true);
        ByteArrayOutputStream o = new ByteArrayOutputStream();
        return b.compress(Bitmap.CompressFormat.JPEG, 86, o) ? "data:image/jpeg;base64," + Base64.encodeToString(o.toByteArray(), Base64.NO_WRAP) : "";
    }

    static boolean control(Context c, String k) {
        MediaController m = permiso(c) ? cual(c) : null;
        if (m == null) return false;
        MediaController.TransportControls t = m.getTransportControls();
        PlaybackState p = m.getPlaybackState();
        if (k.equals("next")) t.skipToNext();
        else if (k.equals("prev")) t.skipToPrevious();
        else if (!k.equals("play")) return false;
        else if (p != null && toca(p)) t.pause();
        else t.play();
        return true;
    }

    private static String uno(MediaMetadata d, String... ks) {
        for (String k : ks) {
            CharSequence v = d.getText(k);
            if (v != null && v.toString().trim().length() > 0) return Reglas.corta(v.toString(), 160);
        }
        return "";
    }

    private static String app(Context c, String p) {
        try {
            PackageManager m = c.getPackageManager();
            return m.getApplicationLabel(m.getApplicationInfo(p, 0)).toString();
        } catch (PackageManager.NameNotFoundException e) { return ""; }
    }

    /** Alguien pidio una historia hablando o con el boton flotante: se abre la app en Musica. que es "" si es la que suena. */
    static void pide(Context c, String que) {
        q = que;
        n = System.currentTimeMillis();
        Principal.avisar();
        c.startActivity(new Intent(c, Principal.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
    }

    static Object pedida() throws JSONException {
        return System.currentTimeMillis() - n > 30000 ? JSONObject.NULL : new JSONObject().put("n", n).put("q", q);
    }
}
