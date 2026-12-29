package mx.vuelo.tres;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.widget.RemoteViews;
import org.json.JSONException;
import org.json.JSONObject;

/** El widget de la cancion: su portada, que salta con los BPM, sus colores moviendose atras, y los botones. */
public final class Cartel extends AppWidgetProvider {
    static final int FIJO = PendingIntent.FLAG_UPDATE_CURRENT | 0x04000000; // FLAG_IMMUTABLE
    private static final Handler H = new Handler(Looper.getMainLooper());
    private static Runnable toca;
    private static String dicho = "";

    /** Los recursos nuevos se buscan por nombre: su paquete es el de la app original. */
    static int id(Context c, String tipo, String nombre) { int i = c.getResources().getIdentifier(nombre, tipo, "mx.vuelo.tres"); return i != 0 ? i : c.getResources().getIdentifier(nombre, tipo, c.getPackageName()); }

    static String di(Context c, String t) { return Idioma.en(c) ? Idioma.v(t) : t; }

    static int[] ids(Context c) { return AppWidgetManager.getInstance(c).getAppWidgetIds(new ComponentName(c, Cartel.class)); }

    /** Android 8 o mas nuevo puede ofrecer el widget directo desde la app. */
    static boolean ofrece(Context c, String cual) {
        try {
            AppWidgetManager m = AppWidgetManager.getInstance(c);
            Class<?> q = AppWidgetManager.class;
            if (!Boolean.TRUE.equals(q.getMethod("isRequestPinAppWidgetSupported").invoke(m))) return false;
            return Boolean.TRUE.equals(q.getMethod("requestPinAppWidget", ComponentName.class, Bundle.class, PendingIntent.class).invoke(m, new ComponentName(c, cual.equals("pregunta") ? Pregunta.class : Cartel.class), null, null));
        } catch (Exception e) { return false; }
    }

    @Override public void onUpdate(Context c, AppWidgetManager m, int[] ids) { otra(c); Ritmo.mira(Servicio.yo); }

    @Override public void onAppWidgetOptionsChanged(Context c, AppWidgetManager m, int id, Bundle b) { otra(c); }

    @Override public void onReceive(final Context c, Intent i) {
        String a = String.valueOf(i.getAction());
        if (!a.matches("play|next|prev")) { super.onReceive(c, i); return; }
        Rola.control(c, a);
        H.postDelayed(new Runnable() { @Override public void run() { mira(c); } }, 450);
    }

    /** Hay que pintar todo otra vez. */
    static void otra(Context c) { dicho = ""; mira(c); }

    /** Pinta ahora y sigue mirando si cambia la cancion. Si no hay widget puesto, no hace nada. */
    static void mira(Context c0) {
        final Context c = c0.getApplicationContext() == null ? c0 : c0.getApplicationContext();
        H.post(new Runnable() { @Override public void run() {
            if (toca != null) H.removeCallbacks(toca);
            toca = new Runnable() { @Override public void run() {
                if (ids(c).length == 0) { toca = null; dicho = ""; return; }
                try { pinta(c); } catch (JSONException e) { } catch (RuntimeException e) { }
                H.postDelayed(this, 2500);
            } };
            toca.run();
        } });
    }

    private static PendingIntent boton(Context c, String a) { return PendingIntent.getBroadcast(c, a.hashCode(), new Intent(c, Cartel.class).setAction(a), FIJO); }

    private static void pinta(Context c) throws JSONException {
        if (!((PowerManager) c.getSystemService(Context.POWER_SERVICE)).isInteractive()) return;
        JSONObject r = Rola.suena(c), q = r.optJSONObject("rola");
        String k = q == null ? "" : Rola.clave(c);
        boolean suena = q != null && q.optBoolean("suena"), va = suena && !Ambiente.apagado(c) && !Estela.sinAnimaciones(c);
        int bpm = Ritmo.de(k);
        String todo = k + '\n' + suena + va + bpm + Idioma.en(c) + r.optBoolean("permiso");
        if (todo.equals(dicho)) return;
        dicho = todo;
        Bitmap b = q == null ? null : Rola.bitmap(c), t = b == null ? null : redonda(b, 260);
        int[] col = b == null ? Ambiente.NOCHE : Ambiente.saca(b);
        AppWidgetManager m = AppWidgetManager.getInstance(c);
        for (int w : ids(c)) {
            Bundle o = m.getAppWidgetOptions(w);
            float an = Math.max(180, o.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 300)), al = Math.max(80, o.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 130));
            RemoteViews v = new RemoteViews(c.getPackageName(), id(c, "layout", va ? "cartel_va" : "cartel"));
            if (va) {
                // el lanzador cambia de cuadro solo, al paso de los BPM: el widget no tiene que mandar nada en cada golpe
                int paso = bpm > 0 ? 60000 / bpm : 2600;
                v.setInt(id(c, "id", "c_olas"), "setFlipInterval", paso);
                v.setInt(id(c, "id", "c_salta"), "setFlipInterval", paso);
                for (int i = 0; i < 4; i++) v.setImageViewBitmap(id(c, "id", "c_ola" + i), ola(b, col, an, al, i));
                for (int i = 0; i < 2; i++) if (t != null) v.setImageViewBitmap(id(c, "id", "c_tapa" + i), t); else v.setImageViewResource(id(c, "id", "c_tapa" + i), id(c, "mipmap", "icono"));
            } else if (t != null) v.setImageViewBitmap(id(c, "id", "c_tapa"), t); else v.setImageViewResource(id(c, "id", "c_tapa"), id(c, "mipmap", "icono"));
            v.setImageViewBitmap(id(c, "id", "c_fondo"), Ambiente.apagado(c) ? liso(an, al) : ola(b, col, an, al, 0));
            v.setTextViewText(id(c, "id", "c_titulo"), q == null ? di(c, r.optBoolean("permiso") ? "Pon una canción y aquí la sigo." : "Toca para darme permiso de ver la música.") : q.optString("titulo"));
            v.setTextViewText(id(c, "id", "c_artista"), q == null ? "" : q.optString("artista"));
            v.setImageViewResource(id(c, "id", "c_play"), id(c, "drawable", suena ? "w_pausa" : "w_play"));
            v.setViewVisibility(id(c, "id", "c_botones"), q == null ? 8 : 0);
            v.setOnClickPendingIntent(id(c, "id", "c_caja"), PendingIntent.getActivity(c, 3, new Intent(c, Salto.class).setAction("musica").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), FIJO));
            for (String a : new String[] { "prev", "play", "next" }) v.setOnClickPendingIntent(id(c, "id", "c_" + a), boton(c, a));
            m.updateAppWidget(w, v);
        }
    }

    // ---------- dibujos
    private static final Paint P = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);

    private static Bitmap liso(float an, float al) {
        Bitmap r = Bitmap.createBitmap((int) an, (int) al, Bitmap.Config.ARGB_8888);
        P.setShader(null);
        P.setColor(0xFF221B33);
        new Canvas(r).drawRoundRect(new RectF(0, 0, an, al), 26, 26, P);
        return r;
    }

    /** La portada desenfocada con manchas de sus colores. Hay cuatro, cada una un poco movida, para que al pasar de una a otra se mueva. */
    private static Bitmap ola(Bitmap b, int[] col, float an, float al, int n) {
        int w = 40, h = Math.max(12, Math.round(40 * al / an));
        Bitmap m = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas k = new Canvas(m);
        Paint g = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        k.drawColor(col[0]);
        if (b != null) k.drawBitmap(Bitmap.createScaledBitmap(b, 5, 5, true), null, new RectF(-6, -w / 2f + h / 2f - 4, w + 6, w / 2f + h / 2f + 8), g);
        double a = n * Math.PI / 2;
        for (int i = 0; i < 3; i++) {
            float x = w * (.5f + .42f * (float) Math.cos(a + i * 2.1)), y = h * (.5f + .55f * (float) Math.sin(a + i * 2.1)), l = w * (.42f + .06f * (n + i & 1));
            g.setShader(new RadialGradient(x, y, l, 0xE0000000 | col[i] & 0xFFFFFF, col[i] & 0xFFFFFF, Shader.TileMode.CLAMP));
            k.drawCircle(x, y, l, g);
        }
        k.drawColor(0x66120C22); // para que las letras blancas se lean
        Bitmap r = Bitmap.createBitmap((int) an, (int) al, Bitmap.Config.ARGB_8888);
        BitmapShader s = new BitmapShader(m, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
        Matrix q = new Matrix();
        q.setScale(an / w, al / h);
        s.setLocalMatrix(q);
        P.setColor(0xFF000000);
        P.setShader(s);
        new Canvas(r).drawRoundRect(new RectF(0, 0, an, al), 26, 26, P);
        return r;
    }

    private static Bitmap redonda(Bitmap b, int n) {
        Bitmap r = Bitmap.createBitmap(n, n, Bitmap.Config.ARGB_8888);
        BitmapShader s = new BitmapShader(b, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
        float e = (float) n / Math.min(b.getWidth(), b.getHeight());
        Matrix m = new Matrix();
        m.setScale(e, e);
        m.postTranslate((n - b.getWidth() * e) / 2, (n - b.getHeight() * e) / 2);
        s.setLocalMatrix(m);
        P.setColor(0xFF000000);
        P.setShader(s);
        new Canvas(r).drawRoundRect(new RectF(0, 0, n, n), n * .14f, n * .14f, P);
        return r;
    }
}
