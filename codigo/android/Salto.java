package mx.vuelo.tres;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;

/** Abre la app donde pidio un widget: para escribir una orden o en Musica. No se ve. */
public final class Salto extends Activity {
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        String a = String.valueOf(getIntent().getAction());
        Nuevo.pidio(a.equals("musica") ? "musica" : "escribe");
        startActivity(new Intent(this, Principal.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        finish();
    }
}
