package mx.vuelo.tres;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.Context;
import android.content.Intent;
import android.widget.RemoteViews;

/** El widget «Preguntale a Skycloude»: tocar el texto abre la app para escribir; tocar el microfono, para hablar. */
public final class Pregunta extends AppWidgetProvider {
    @Override public void onUpdate(Context c, AppWidgetManager m, int[] ids) {
        RemoteViews v = new RemoteViews(c.getPackageName(), Cartel.id(c, "layout", "pregunta"));
        v.setTextViewText(Cartel.id(c, "id", "p_texto"), Cartel.di(c, "Pregúntale a Skycloude"));
        v.setOnClickPendingIntent(Cartel.id(c, "id", "p_caja"), PendingIntent.getActivity(c, 1, new Intent(c, Salto.class).setAction("escribe").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), Cartel.FIJO));
        v.setOnClickPendingIntent(Cartel.id(c, "id", "p_mic"), PendingIntent.getActivity(c, 2, new Intent(c, Voz.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), Cartel.FIJO));
        m.updateAppWidget(ids, v);
    }
}
