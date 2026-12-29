package mx.skycloude.sonadora;

import android.app.Activity;
import android.appwidget.AppWidgetHost;
import android.appwidget.AppWidgetHostView;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProviderInfo;
import android.os.Bundle;
import android.widget.LinearLayout;

/** Una pantalla de inicio de mentira: pone los widgets de Skycloude para poder verlos. */
public class Muestra extends Activity {
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        float d = getResources().getDisplayMetrics().density;
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setBackgroundColor(0xFF7A8CA5);
        l.setPadding((int) (16 * d), (int) (60 * d), (int) (16 * d), 0);
        AppWidgetManager m = AppWidgetManager.getInstance(this);
        AppWidgetHost h = new AppWidgetHost(this, 5);
        h.deleteHost();
        h.startListening();
        for (AppWidgetProviderInfo i : m.getInstalledProviders()) if (i.provider.getPackageName().equals("mx.skycloude")) {
            int id = h.allocateAppWidgetId();
            if (!m.bindAppWidgetIdIfAllowed(id, i.provider)) continue;
            AppWidgetHostView v = h.createView(this, id, i);
            int al = i.provider.getClassName().endsWith("Pregunta") ? 72 : 140;
            v.updateAppWidgetSize(null, 340, al, 340, al);
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, (int) (al * d));
            p.bottomMargin = (int) (18 * d);
            l.addView(v, p);
        }
        setContentView(l);
    }
}
