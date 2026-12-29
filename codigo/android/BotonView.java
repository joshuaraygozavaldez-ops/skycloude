package mx.vuelo.tres;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.os.SystemClock;
import android.view.View;

/** El boton que flota sobre las apps: la flecha o la imagen de la persona, que gira como ella quiera. */
class BotonView extends View {
    static final int TIERRA = 0, AIRE = 1, TRABAJA = 2;
    final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    final RectF r = new RectF();
    private final Dibujo dib = new Dibujo();
    private final boolean quieta, ligera;
    boolean apretado, avion = true;
    int col, estado;
    float carga, enc, giro, sal = 1;
    private float ang, meta, brinco, vuelta;
    private long ult;

    BotonView(Context c) {
        super(c);
        quieta = Estela.sinAnimaciones(c);
        ligera = Nuevo.ligero(c);
        Traje.mira(c);
        poner(TIERRA);
    }

    long reloj() { return SystemClock.uptimeMillis(); }

    void poner(int e) {
        estado = e;
        setContentDescription(Idioma.v(e == TIERRA ? "Activar Skycloude" : e == AIRE ? "Pausar Skycloude" : "Frenar"));
        invalidate();
    }

    /** Un golpe de la cancion: brinca y, si la persona lo eligio, da un cuarto de vuelta. */
    void golpe(float f) {
        if (quieta || estado == TRABAJA || Traje.gira == Traje.QUIETO) return;
        brinco = Math.max(brinco, .12f + .1f * f);
        if (Traje.gira == Traje.RITMO) meta += f > .85f ? 180 : 90;
        postInvalidateOnAnimation();
    }

    @Override protected void onDraw(Canvas c) {
        long ya = reloj();
        float d = Math.min(.05f, Math.max(.001f, (ya - ult) / 1000f)), m = getWidth() / 2f, u = getWidth() / 76f, R = 27 * u;
        ult = ya;
        boolean prendido = estado != TIERRA, trabaja = estado == TRABAJA;
        int modo = quieta ? Traje.QUIETO : Traje.gira;
        Traje.vive();
        giro = (giro + (trabaja ? 300 * d : 0)) % 360;
        if (!trabaja) giro += ((((180 - giro) % 360) + 360) % 360 - 180) * Math.min(1, 7 * d);
        enc += ((prendido ? 1 : 0) - enc) * Math.min(1, 9 * d);
        sal += ((apretado ? .86f : 1) - sal) * Math.min(1, 18 * d);
        carga = apretado ? Math.min(1, carga + d / .5f) : 0;
        brinco *= Math.max(0, 1 - 8 * d);
        // como gira cuando no esta trabajando
        if (modo == Traje.DESPACIO || modo == Traje.RAPIDO) ang += (modo == Traje.RAPIDO ? 230 : 40) * d;
        else if (modo == Traje.PAPEL) ang += 62 * d;
        else if (modo == Traje.RITMO) ang += (meta - ang) * Math.min(1, 11 * d);
        else ang += ((((180 - ang) % 360) + 360) % 360 - 180) * Math.min(1, 7 * d);
        if (modo != Traje.RITMO) { ang %= 360; meta = ang; }
        else if (ang > 3600) { ang -= 3600; meta -= 3600; }
        vuelta = modo == Traje.MONEDA && !trabaja ? vuelta + 2.4f * d : vuelta * Math.max(0, 1 - 7 * d);
        float seno = (float) Math.sin(ya / 620.0), k = sal * (1 + brinco);
        int color = Dibujo.COLOR[col];
        c.save();
        c.translate(m, m);
        c.scale(k, k);
        p.setShader(null);
        p.setStyle(Paint.Style.FILL);
        for (int i = 4; i > 0; i--) { p.setColor(0xFF0A0616); p.setAlpha(22); c.drawCircle(0, i * 1.1f * u, R + i * 1.2f * u, p); }
        if (enc > .02f && !trabaja) { p.setColor(color); p.setAlpha((int) (enc * (46 + 26 * seno))); c.drawCircle(0, 0, R + (5.5f + 1.6f * seno) * u, p); }
        p.setColor(0xFF221B33);
        p.setAlpha(255);
        c.drawCircle(0, 0, R, p);
        // la imagen o la flecha
        float plano = (float) Math.cos(vuelta);
        if (Math.abs(plano) < .05f) plano = plano < 0 ? -.05f : .05f;
        c.save();
        c.scale(plano, 1);
        c.rotate(ang + (trabaja ? giro : 0));
        boolean foto = Traje.redonda(c, R, .86f + .14f * enc), papel = false;
        if (!foto && modo == Traje.PAPEL) { c.rotate(-ang - (trabaja ? giro : 0)); papel = Traje.avion(c, R * 1.18f, ang + (trabaja ? giro : 0)); if (!papel) c.rotate(ang + (trabaja ? giro : 0)); }
        if (!foto && !papel) {
            c.rotate(90 + (prendido && !trabaja && modo == Traje.QUIETO ? 8 * seno : 0));
            float s = 31 * u;
            c.translate(-(avion ? .5f : .45f) * s, -(avion ? .55f : .45f) * s);
            dib.dibuja(c, s, col, avion, .45f * enc + .55f, 0, false);
        }
        c.restore();
        // la orilla
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(3 * u);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setColor(0xFF44386A);
        c.drawCircle(0, 0, R, p);
        p.setColor(color);
        if (trabaja) { r.set(-R, -R, R, R); for (int i = 0; i < 3; i++) c.drawArc(r, i * 120 + giro, 74, false, p); }
        else if (enc > .02f || foto || col == Traje.MIO) { p.setAlpha((int) (255 * Math.max(enc, foto || col == Traje.MIO ? .75f : 0))); c.drawCircle(0, 0, R, p); }
        if (carga > .35f) { p.setColor(-1); p.setAlpha(255); r.set(-R, -R, R, R); c.drawArc(r, -90, 360 * (carga - .35f) / .65f, false, p); }
        c.restore();
        boolean pronto = trabaja || apretado || Math.abs(sal - 1) > .01f || brinco > .004f || enc > .02f && enc < .98f || Math.abs(giro) > 1 && !trabaja || modo == Traje.RITMO && Math.abs(meta - ang) > .5f || modo == Traje.QUIETO && Math.abs(ang % 360) > .5f && Math.abs(ang % 360) < 359.5f;
        if (pronto) postInvalidateOnAnimation();
        else if (modo == Traje.DESPACIO || modo == Traje.MONEDA || modo == Traje.RAPIDO || modo == Traje.PAPEL) postInvalidateDelayed(ligera ? 66 : modo == Traje.PAPEL ? 33 : modo == Traje.DESPACIO ? 33 : 16);
        else if (prendido || Traje.vivo(col)) postInvalidateDelayed(50);
    }
}
