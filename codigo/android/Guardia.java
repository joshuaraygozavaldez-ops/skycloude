package mx.vuelo.tres;

import android.app.Notification;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.IBinder;

/** Mantiene despierta a la app mientras escucha su nombre, o mientras la tele espera ordenes del telefono. Android pide que se vea
 *  un aviso fijo cuando algo usa el microfono con la app cerrada, y esta bien: asi siempre sabes que esta escuchando, y de ahi se apaga.
 *  Creado por JOSHUARAY432 (@djjshf46) */
public final class Guardia extends Service {
    private static volatile boolean viva;
    private static final int ID = 363;
    private static final String CANAL = "guardia";

    /** Al prender la tele, vuelve a esperar ordenes sola. */
    public static final class Arranque extends BroadcastReceiver {
        @Override public void onReceive(Context c, Intent i) { if (Intent.ACTION_BOOT_COMPLETED.equals(i.getAction()) || Intent.ACTION_MY_PACKAGE_REPLACED.equals(i.getAction())) try { mira(c); } catch (RuntimeException e) { } }
    }

    static boolean hace(Context c) { return Llama.prendido(c) && Llama.permiso(c) && (Tele.es(c) || Servicio.yo != null) || Tele.es(c) && Canal.prendido(c); }

    static void mira(Context c) {
        boolean q = hace(c);
        if (q == viva && !q) return;
        Intent i = new Intent(c, Guardia.class);
        try {
            if (!q) c.stopService(i);
            else if (Build.VERSION.SDK_INT >= 26) Context.class.getMethod("startForegroundService", Intent.class).invoke(c, i);
            else c.startService(i);
        } catch (Exception e) { } // Android no la dejo salir desde atras: se intenta otra vez al abrir la app
    }

    @Override public IBinder onBind(Intent i) { return null; }

    @Override public int onStartCommand(Intent i, int f, int n) {
        if (i != null && "apaga".equals(i.getAction())) { Cfg.de(this).edit().putBoolean("llama", false).apply(); Principal.avisar(); }
        try { startForeground(ID, aviso()); } catch (RuntimeException e) { stopSelf(); return START_NOT_STICKY; }
        viva = true;
        if (!hace(this)) { stopForeground(true); stopSelf(); viva = false; Llama.mira(this); return START_NOT_STICKY; }
        if (Tele.es(this)) { Canal.mira(this); Llama.sola(this); }
        return START_STICKY;
    }

    @Override public void onDestroy() { viva = false; super.onDestroy(); }

    private Notification aviso() {
        NotificationManager m = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        boolean oye = Llama.prendido(this) && Llama.permiso(this);
        String t = oye ? Idioma.en(this) ? "Say “" + Llama.nombre(this) + "”" : "Di «" + Llama.nombre(this) + "»" : Idioma.t(this, "Esperando órdenes de tu teléfono");
        Notification.Builder b = new Notification.Builder(this).setSmallIcon(Cartel.id(this, "drawable", "mosaico")).setColor(0xFF7B4DFF).setContentTitle(t).setContentText(Idioma.t(this, oye ? "El micrófono se queda en este aparato: nada se guarda ni se manda." : "Skycloude está listo en esta tele.")).setOngoing(true).setShowWhen(false)
            .setContentIntent(PendingIntent.getActivity(this, 5, new Intent(this, Tele.es(this) ? Tele.class : Principal.class), PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= 23 ? 0x4000000 : 0)));
        if (oye) b.addAction(0, Idioma.t(this, "Dejar de escuchar"), PendingIntent.getService(this, 6, new Intent(this, Guardia.class).setAction("apaga"), PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= 23 ? 0x4000000 : 0)));
        if (Build.VERSION.SDK_INT >= 26) try {
            Class<?> q = Class.forName("android.app.NotificationChannel");
            Object h = q.getConstructor(String.class, CharSequence.class, int.class).newInstance(CANAL, Idioma.t(this, "Escuchar su nombre"), 2);
            q.getMethod("setShowBadge", boolean.class).invoke(h, false);
            NotificationManager.class.getMethod("createNotificationChannel", q).invoke(m, h);
            Notification.Builder.class.getMethod("setChannelId", String.class).invoke(b, CANAL);
        } catch (Exception e) { } else b.setPriority(Notification.PRIORITY_LOW);
        return b.build();
    }

    static void refresca(Context c) { if (viva) mira(c); }
}
