package mx.vuelo.tres;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.media.MediaMetadata;
import android.media.session.MediaController;
import android.media.session.MediaSessionManager;
import android.media.session.PlaybackState;
import android.provider.Settings;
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
        if (!r.getBoolean("permiso")) return r;
        List<MediaController> l;
        try { l = ((MediaSessionManager) c.getSystemService(Context.MEDIA_SESSION_SERVICE)).getActiveSessions(new ComponentName(c, Oreja.class)); } catch (RuntimeException e) { return r; }
        for (MediaController m : l) {
            PlaybackState p = m.getPlaybackState();
            MediaMetadata d = m.getMetadata();
            if (p == null || d == null || p.getState() != PlaybackState.STATE_PLAYING && p.getState() != PlaybackState.STATE_BUFFERING) continue;
            String t = uno(d, MediaMetadata.METADATA_KEY_TITLE, MediaMetadata.METADATA_KEY_DISPLAY_TITLE);
            if (t.isEmpty()) continue;
            return r.put("rola", new JSONObject().put("titulo", t).put("artista", uno(d, MediaMetadata.METADATA_KEY_ARTIST, MediaMetadata.METADATA_KEY_ALBUM_ARTIST, MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE)).put("de", app(c, m.getPackageName())));
        }
        return r;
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
