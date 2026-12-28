package mx.vuelo.tres;

import android.service.notification.NotificationListenerService;

/** Android solo deja preguntar que cancion suena a quien tiene el permiso de notificaciones. Este servicio existe
 *  para eso y nada mas: no lee, no guarda y no manda ninguna notificacion, y en el manifiesto le pide a Android 12
 *  y posteriores que ni se las entregue. Quien no da el permiso puede escribir el nombre de la cancion. */
public final class Oreja extends NotificationListenerService { }
