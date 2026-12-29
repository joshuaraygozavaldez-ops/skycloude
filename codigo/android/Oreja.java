package mx.vuelo.tres;

/** Android solo dice que cancion suena a las apps con este permiso. No lee ni guarda notificaciones. */
public final class Oreja extends android.service.notification.NotificationListenerService {
    @Override public void onListenerConnected() { Cartel.mira(this); }
}
