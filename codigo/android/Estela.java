package mx.vuelo.tres;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.provider.Settings;
import java.lang.ref.WeakReference;
import org.json.JSONException;
import org.json.JSONObject;

/** Lo que deja la flecha que flota sobre el telefono: arcoiris, fuego, estrellas, corazones, burbujas, galaxia, rayos o hielo.
 *  Se elige en Estilo. Los puntitos de siempre los sigue pintando CapaView. */
final class Estela {
    private static final int[] ARCO = {0xFFFF6B7A, 0xFFFFB454, 0xFFFFDD4A, 0xFF9BE35A, 0xFF5AB0FF};
    private static final int[] AMOR = {0xFFFF7EB6, 0xFFFF5C8A, 0xFFFFB3D1, 0xFFFF6B7A};
    private static final int[] NEBULA = {0xFF7A5CFF, 0xFFC86BFF, 0xFF4F9DFF, 0xFFFF6BD6}, ASTRO = {0xFFFFFFFF, 0xFFBFE3FF, 0xFFFFD0F2, 0xFFFFF3B8}, NIEVE = {0xFFFFFFFF, 0xFFCDEBFF, 0xFF8FD6FF, 0xFFE6F7FF};
    private static final float[] BRAZO = {.14f, -.09f, .46f, -.08f, .64f, -.3f, .76f, -.22f, .66f, -.08f, 1, -.07f, 1, .07f, .66f, .08f, .76f, .22f, .64f, .3f, .46f, .08f, .14f, .09f};
    private static final RadialGradient[] VAHO = new RadialGradient[4];
    private static final int MAX = 280, CINTA = 120;
    private static final float VIDA = .95f;

    private static WeakReference<CapaView> duena = new WeakReference<CapaView>(null);
    private static Estela una;
    private static String crudo = null, cual = "puntos";
    private static long reviso;

    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path q = new Path();
    // cinta del arcoiris, de la punta vieja a la nueva
    private final float[] cx = new float[CINTA + 1], cy = new float[CINTA + 1], cu = new float[CINTA], cv = new float[CINTA], ct = new float[CINTA], cg = new float[CINTA + 1], nx = new float[CINTA + 1], ny = new float[CINTA + 1];
    private final int[] cn = new int[CINTA];
    private int nc, cuenta;
    // particulas sueltas
    private final float[] x = new float[MAX], y = new float[MAX], vx = new float[MAX], vy = new float[MAX], t = new float[MAX], m = new float[MAX], s = new float[MAX], r = new float[MAX], w = new float[MAX];
    private final int[] k = new int[MAX];
    private int np;
    private long ult;
    private String era = "";
    private float px, py, tx, ty, resto;

    private Estela() {}

    /** Lee la estela del mismo ajuste que guarda la pantalla de Estilo. */
    static String elegida(String ui) {
        if (!ui.equals(crudo)) {
            crudo = ui;
            try { cual = new JSONObject(ui).optString("estela", "puntos"); } catch (JSONException e) { cual = "puntos"; }
            if (!cual.matches("arcoiris|fuego|estrellas|corazones|burbujas|galaxia|rayos|hielo")) cual = "puntos";
        }
        return cual;
    }

    private static String de(CapaView v) { return elegida(Cfg.de(v.getContext()).getString("ui", "")); }

    static boolean sinAnimaciones(Context c) { return Settings.Global.getFloat(c.getContentResolver(), "animator_duration_scale", 1f) == 0f; }

    /** true si no hay que pintar los puntitos de siempre: o no hay animaciones, o ya hay otra estela. */
    static boolean tapa(CapaView v) { return v.quieto || !de(v).equals("puntos"); }

    /** Al arrastrar, los puntitos guian; solo se quitan si otra estela ya marca el camino. */
    static boolean arrastra(boolean liga, CapaView v) { return liga && (v.quieto || de(v).equals("puntos")); }

    /** Se llama en cada cuadro, justo antes de pintar la flecha. */
    static void paso(CapaView v, Canvas c) {
        // si la persona prende o apaga las animaciones del telefono, se nota sin reiniciar nada
        long ya = v.reloj();
        if (ya - reviso > 1500 || ya < reviso) { reviso = ya; v.quieto = sinAnimaciones(v.getContext()); }
        String e = de(v);
        if (v.quieto || e.equals("puntos")) return;
        if (una == null || duena.get() != v) { una = new Estela(); duena = new WeakReference<CapaView>(v); }
        una.anda(v, c, e);
    }

    private static float al() { return Reglas.AZAR.nextFloat(); }

    private static float lim(float a, float b, float c) { return a < b ? b : a > c ? c : a; }

    private void anda(CapaView v, Canvas c, String e) {
        long ahora = v.reloj();
        float dt = lim((ahora - ult) / 1000f, .001f, .04f), d = v.d, lado = 38 * d * v.tam;
        boolean nueva = ahora - ult > 320 || !e.equals(era);
        ult = ahora;
        era = e;
        double a = Math.toRadians(v.rot + 45);
        float ux = (float) Math.cos(a), uy = (float) Math.sin(a), rapido = (float) Math.hypot(v.x - px, v.y - py) / d / dt;
        float vaiven = rapido < 25 ? (float) Math.sin(ahora / 420.0) * 1.6f * d : 0;
        float colx = v.x + ux * lado * .6f, coly = v.y + uy * lado * .6f + vaiven;
        // si la flecha brinca de lugar o acaba de despertar, la estela empieza de cero
        if (nueva || Math.hypot(v.x - px, v.y - py) > 300 * d) { nc = np = 0; resto = 0; tx = colx; ty = coly; rapido = 0; }
        px = v.x;
        py = v.y;
        boolean viva = v.alfa > .22f;
        float largo = (float) Math.hypot(colx - tx, coly - ty) / d;
        if (e.equals("arcoiris")) arcoiris(c, v, dt, d, ux, uy, colx, coly, largo, viva, ahora);
        else if (e.equals("rayos")) rayos(c, v, dt, d, ux, uy, colx, coly, largo, viva, ahora);
        else {
            float quieta = e.equals("fuego") ? 70 : e.equals("galaxia") ? 18 : e.equals("estrellas") || e.equals("hielo") ? 7 : e.equals("corazones") ? 4.5f : 5.5f, cada = e.equals("fuego") ? 3.2f : e.equals("galaxia") ? 4.6f : e.equals("hielo") ? 12 : e.equals("estrellas") ? 13 : e.equals("corazones") ? 18 : 15;
            if (viva) resto += dt * quieta + largo / cada;
            boolean arde = e.equals("fuego");
            for (int i = 0; resto >= 1 && i < 18; i++) {
                resto--;
                float u = al(), atras = arde ? (al() * .5f - .3f) * lado : 0, lados = arde ? (al() - .5f) * lado * .34f : 0;
                nace(e, tx + (colx - tx) * u + ux * atras - uy * lados, ty + (coly - ty) * u + uy * atras + ux * lados, ux, uy, d, v.tam);
                if (arde && largo > 2) t[np - 1] = al() * .4f * m[np - 1];
            }
            if (resto > 1) resto = 0;
            sueltas(c, v, e, dt, d, lado, colx, coly, viva, ahora);
        }
        tx = colx;
        ty = coly;
    }

    // ---------- arcoiris: una cinta que sale de la cola, se queda por donde paso la flecha y se adelgaza
    private void arcoiris(Canvas c, CapaView v, float dt, float d, float ux, float uy, float colx, float coly, float largo, boolean viva, long ahora) {
        int j = 0;
        for (int i = 0; i < nc; i++) {
            float n = ct[i] + dt;
            if (n >= VIDA) continue;
            float f = 1 - Math.min(1, dt * 1.4f);
            cx[j] = cx[i] + cu[i] * dt; cy[j] = cy[i] + cv[i] * dt; cu[j] = cu[i] * f; cv[j] = cv[i] * f; ct[j] = n; cn[j] = cn[i];
            j++;
        }
        nc = j;
        if (viva) {
            // en tramos muy rapidos se agregan puntos intermedios para que la curva salga suave
            int tramos = (int) lim(largo / 9, 1, 6);
            for (int i = 1; i <= tramos; i++) {
                if (nc == CINTA) { nc--; mueve(); }
                float u = i / (float) tramos;
                cx[nc] = tx + (colx - tx) * u; cy[nc] = ty + (coly - ty) * u; cu[nc] = ux * 78 * d; cv[nc] = uy * 78 * d; ct[nc] = (1 - u) * dt; cn[nc] = cuenta++;
                nc++;
            }
        }
        if (nc < 3) return;
        float ancho = 3.5f * d * v.tam;
        float[] sx = new float[nc], sy = new float[nc], ox = new float[nc], oy = new float[nc];
        // cuando la flecha llega y gira, la cola da una vuelta corta: se suaviza para que no haga picos
        for (int i = 0; i < nc; i++) {
            float a = 0, b = 0, h = 0;
            for (int g = -4; g <= 4; g++) { int z = i + g; if (z < 0 || z >= nc || Math.abs(g) > Math.min(i, nc - 1 - i)) continue; float f = 5 - Math.abs(g); a += cx[z] * f; b += cy[z] * f; h += f; }
            sx[i] = a / h; sy[i] = b / h;
        }
        for (int i = 0; i < nc; i++) {
            int a = Math.max(0, i - 2), b = Math.min(nc - 1, i + 2);
            float dx = sx[b] - sx[a], dy = sy[b] - sy[a], h = (float) Math.hypot(dx, dy);
            if (h < .01f) { dx = -ux; dy = -uy; h = 1; }
            nx[i] = -dy / h; ny[i] = dx / h;
            float edad = ct[i] / VIDA;
            cg[i] = ancho * (float) Math.pow(1 - edad, .72);
            float onda = (float) Math.sin(cn[i] * .16 - ahora / 95.0) * 3.4f * d * Math.min(1, edad * 2.6f);
            ox[i] = sx[i] + nx[i] * onda; oy[i] = sy[i] + ny[i] * onda;
        }
        p.setStyle(Paint.Style.FILL);
        p.setShader(null);
        for (int f = 0; f < 5; f++) {
            float A = f - 2.5f, B = f - 1.42f;
            q.reset();
            q.moveTo(ox[0] + nx[0] * A * cg[0], oy[0] + ny[0] * A * cg[0]);
            for (int i = 1; i < nc; i++) q.lineTo(ox[i] + nx[i] * A * cg[i], oy[i] + ny[i] * A * cg[i]);
            for (int i = nc - 1; i >= 0; i--) q.lineTo(ox[i] + nx[i] * B * cg[i], oy[i] + ny[i] * B * cg[i]);
            q.close();
            p.setColor(ARCO[f]);
            p.setAlpha(245);
            c.drawPath(q, p);
        }
    }

    private void mueve() {
        System.arraycopy(cx, 1, cx, 0, nc); System.arraycopy(cy, 1, cy, 0, nc); System.arraycopy(cu, 1, cu, 0, nc); System.arraycopy(cv, 1, cv, 0, nc); System.arraycopy(ct, 1, ct, 0, nc); System.arraycopy(cn, 1, cn, 0, nc);
    }

    // ---------- rayos: dos hilos electricos que tiemblan por donde paso la flecha
    private static float tiembla(int n, int t, int s) {
        double v = Math.sin(n * 127.1 + t * 311.7 + s * 74.7) * 43758.5453;
        return (float) ((v - Math.floor(v)) * 2 - 1);
    }

    private void rayos(Canvas c, CapaView v, float dt, float d, float ux, float uy, float colx, float coly, float largo, boolean viva, long ahora) {
        int j = 0;
        for (int i = 0; i < nc; i++) {
            float n = ct[i] + dt;
            if (n >= .5f) continue;
            float f = 1 - Math.min(1, dt * 1.4f);
            cx[j] = cx[i] + cu[i] * dt; cy[j] = cy[i] + cv[i] * dt; cu[j] = cu[i] * f; cv[j] = cv[i] * f; ct[j] = n; cn[j] = cn[i];
            j++;
        }
        nc = j;
        if (viva) {
            resto = Math.min(24, resto + (dt * 120 + largo) / 9);
            int nuevos = (int) resto;
            resto -= nuevos;
            for (int i = 1; i <= nuevos; i++) {
                if (nc == CINTA) { nc--; mueve(); }
                float u = i / (float) nuevos;
                cx[nc] = tx + (colx - tx) * u; cy[nc] = ty + (coly - ty) * u; cu[nc] = ux * 118 * d; cv[nc] = uy * 118 * d; ct[nc] = (1 - u) * dt; cn[nc] = cuenta++;
                nc++;
            }
        }
        if (nc < 2) return;
        int tic = (int) (ahora / 45 % 100000), m = viva ? nc + 1 : nc;
        float g = (float) Math.sqrt(v.tam);
        float[] ax = new float[m], ay = new float[m], z = new float[m];
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setShader(null);
        for (int hilo = 1; hilo >= 0; hilo--) {
            for (int i = 0; i < nc; i++) {
                float k = ct[i] / .5f, a = 9 * d * g * Math.min(1, k * 4.5f);
                ax[i] = cx[i] + tiembla(cn[i], tic, hilo) * a; ay[i] = cy[i] + tiembla(cn[i], tic, hilo + 5) * a; z[i] = 1 - k;
            }
            if (viva) { ax[nc] = colx; ay[nc] = coly; z[nc] = 1; }
            for (int capa = 0; capa < 2; capa++) for (int i = 1; i < m; i++) {
                float q1 = z[i];
                p.setColor(capa == 1 ? (hilo == 1 ? 0xFFD9F1FF : 0xFFFFFFFF) : hilo == 1 ? 0xFF5AB0FF : Dibujo.COLOR[v.col]);
                p.setAlpha((int) (capa == 1 ? 245 * Math.min(1, q1 * 1.8f) : 82 * Math.min(1, q1 * 1.6f)));
                p.setStrokeWidth((capa == 1 ? .7f + 1.5f * q1 : 2 + 6 * q1) * d * g);
                c.drawLine(ax[i - 1], ay[i - 1], ax[i], ay[i], p);
                int n = i < nc ? cn[i] : cuenta;
                if (capa == 1 && tiembla(n, tic, 9) > .62f) {
                    double w1 = tiembla(n, tic, 11) * Math.PI;
                    float l = (8 + 8 * q1) * d * g, co = (float) Math.cos(w1) * l, si = (float) Math.sin(w1) * l, mx = ax[i - 1] + co * .5f + tiembla(n, tic, 13) * 3 * d, my = ay[i - 1] + si * .5f;
                    p.setStrokeWidth((.6f + .7f * q1) * d * g);
                    c.drawLine(ax[i - 1], ay[i - 1], mx, my, p);
                    c.drawLine(mx, my, ax[i - 1] + co, ay[i - 1] + si, p);
                }
            }
        }
        p.setStyle(Paint.Style.FILL);
    }

    // ---------- lo demas son particulas
    private void nace(String e, float ax, float ay, float ux, float uy, float d, float tam) {
        if (np == MAX) return;
        int i = np++;
        float g = (float) Math.sqrt(tam);
        t[i] = 0;
        r[i] = al() * 360;
        k[i] = Reglas.AZAR.nextInt(4);
        x[i] = ax + (al() - .5f) * 6 * d;
        y[i] = ay + (al() - .5f) * 6 * d;
        if (e.equals("fuego")) {
            float f = 46 + al() * 74;
            vx[i] = (ux * f + (al() - .5f) * 40) * d; vy[i] = (uy * f + (al() - .5f) * 40 - 14) * d;
            m[i] = .36f + al() * .36f; s[i] = (5.2f + al() * 5.6f) * d * g; w[i] = 0;
        } else if (e.equals("estrellas")) {
            vx[i] = (ux * 26 + (al() - .5f) * 56) * d; vy[i] = (uy * 26 + (al() - .5f) * 56) * d;
            m[i] = .75f + al() * .5f; s[i] = (4.6f + al() * 5) * d * g; w[i] = (al() - .5f) * 260;
        } else if (e.equals("corazones")) {
            vx[i] = (al() - .5f) * 34 * d; vy[i] = -(34 + al() * 40) * d;
            m[i] = .95f + al() * .5f; s[i] = (6.5f + al() * 5.5f) * d * g; w[i] = al() * 6;
        } else if (e.equals("galaxia")) {
            boolean nube = al() < .42f; // las nubecitas llevan 10 mas en k
            float a = nube ? 14 : 20, b = nube ? 16 : 34;
            vx[i] = (ux * a + (al() - .5f) * b) * d; vy[i] = (uy * a + (al() - .5f) * b) * d;
            if (nube) { k[i] += 10; m[i] = .8f + al() * .5f; s[i] = (7 + al() * 6) * d * g; w[i] = 0; }
            else { m[i] = .7f + al() * .6f; s[i] = (4 + al() * 5) * d * g; w[i] = al() * 6; }
        } else if (e.equals("hielo")) {
            vx[i] = (ux * 10 + (al() - .5f) * 30) * d; vy[i] = (14 + al() * 34) * d;
            m[i] = .9f + al() * .55f; s[i] = (6 + al() * 5.4f) * d * g; w[i] = (al() - .5f) * 195;
        } else {
            vx[i] = (al() - .5f) * 30 * d; vy[i] = -(24 + al() * 42) * d;
            m[i] = .95f + al() * .55f; s[i] = (3.6f + al() * 6.4f) * d * g; w[i] = al() * 6;
        }
    }

    private void sueltas(Canvas c, CapaView v, String e, float dt, float d, float lado, float colx, float coly, boolean viva, long ahora) {
        int j = 0;
        for (int i = 0; i < np; i++) {
            float n = t[i] + dt;
            if (n >= m[i]) continue;
            x[j] = x[i] + vx[i] * dt; y[j] = y[i] + vy[i] * dt; vx[j] = vx[i]; vy[j] = vy[i]; t[j] = n; m[j] = m[i]; s[j] = s[i]; r[j] = r[i]; w[j] = w[i]; k[j] = k[i];
            if (e.equals("fuego")) vy[j] -= 95 * d * dt;
            j++;
        }
        np = j;
        p.setShader(null);
        p.setStyle(Paint.Style.FILL);
        if (e.equals("fuego")) { fuego(c, v, lado, colx, coly, viva, ahora); return; }
        if (e.equals("galaxia")) { galaxia(c, d); return; }
        for (int i = 0; i < np; i++) {
            float z = 1 - t[i] / m[i], sale = Math.min(1, t[i] / .12f);
            c.save();
            if (e.equals("estrellas")) {
                c.translate(x[i], y[i]);
                c.rotate(r[i] + w[i] * t[i]);
                float n = s[i] * sale * (.45f + .55f * z);
                estrella(n);
                p.setColor(k[i] == 0 ? 0xFFFFDD4A : k[i] == 1 ? 0xFFFFF3B8 : k[i] == 2 ? Dibujo.BRILLO[v.col] : Dibujo.COLOR[v.col]);
                p.setAlpha((int) (250 * Math.min(1, z * 2)));
                c.drawPath(q, p);
            } else if (e.equals("hielo")) {
                c.translate(x[i] + (float) Math.sin(t[i] * 3 + r[i]) * 5 * d, y[i]);
                c.rotate(r[i] + w[i] * t[i]);
                float n = s[i] * sale * (.62f + .38f * z);
                if (k[i] == 2) cristal(n); else copo(n);
                // orilla azul: sin ella, la nieve no se ve sobre las apps de fondo blanco
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(1.9f * d);
                p.setColor(0xFF3F9AE0);
                p.setAlpha((int) (165 * Math.min(1, z * 2.1f)));
                c.drawPath(q, p);
                p.setStyle(Paint.Style.FILL);
                p.setColor(NIEVE[k[i]]);
                p.setAlpha((int) (252 * Math.min(1, z * 2.1f)));
                c.drawPath(q, p);
            } else if (e.equals("corazones")) {
                c.translate(x[i] + (float) Math.sin(t[i] * 5 + w[i]) * 4 * d, y[i]);
                c.rotate((float) Math.sin(t[i] * 4 + w[i]) * 14);
                corazon(s[i] * sale * (.7f + .3f * z));
                p.setColor(AMOR[k[i]]);
                p.setAlpha((int) (250 * Math.min(1, z * 2.2f)));
                c.drawPath(q, p);
            } else {
                float f = z < .14f ? 1 + (.14f - z) * 3.4f : 1, n = s[i] * sale * f, alfa = z < .14f ? z / .14f : 1;
                c.translate(x[i] + (float) Math.sin(t[i] * 4 + w[i]) * 5 * d, y[i]);
                p.setColor(Dibujo.BRILLO[v.col]);
                p.setAlpha((int) (64 * alfa));
                c.drawCircle(0, 0, n, p);
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(1.6f * d);
                p.setColor(k[i] % 2 == 0 ? Dibujo.BRILLO[v.col] : 0xFFCDE6FF);
                p.setAlpha((int) (235 * alfa));
                c.drawCircle(0, 0, n, p);
                p.setStyle(Paint.Style.FILL);
                p.setColor(0xFFFFFFFF);
                p.setAlpha((int) (220 * alfa));
                c.drawCircle(-n * .36f, -n * .38f, n * .2f, p);
            }
            c.restore();
        }
    }

    private void fuego(Canvas c, CapaView v, float lado, float colx, float coly, boolean viva, long ahora) {
        if (viva) {
            float late = 1 + .12f * (float) Math.sin(ahora / 47.0) + .08f * (float) Math.sin(ahora / 29.0);
            for (int i = 3; i > 0; i--) { p.setColor(0xFFFF8A2A); p.setAlpha((int) (20 * v.alfa)); c.drawCircle(colx, coly, lado * .2f * i * late, p); }
        }
        // primero lo rojo y naranja de todas las llamas, y encima los centros amarillos
        for (int capa = 0; capa < 2; capa++) for (int i = 0; i < np; i++) {
            float z = 1 - t[i] / m[i], n = s[i] * (.32f + .68f * z) * Math.min(1, .45f + t[i] / .07f);
            c.save();
            c.translate(x[i], y[i]);
            c.rotate((float) Math.toDegrees(Math.atan2(vy[i], vx[i])));
            llama(capa == 0 ? n : n * .54f);
            p.setColor(capa == 1 ? (z > .52f ? 0xFFFFF6C4 : 0xFFFFD447) : z > .66f ? 0xFFFFC23C : z > .34f ? 0xFFFF7A29 : 0xFFE23B2E);
            p.setAlpha((int) (capa == 0 ? 225 * Math.min(1, z * 2.4f) : 240 * Math.min(1, z * 1.5f)));
            c.drawPath(q, p);
            c.restore();
        }
    }

    // primero las nubecitas de color, y encima las estrellas que dan vueltas y parpadean
    private void galaxia(Canvas c, float d) {
        for (int i = 0; i < np; i++) {
            if (k[i] < 10) continue;
            float z = 1 - t[i] / m[i], n = s[i] * (1 + 1.1f * (1 - z));
            c.save();
            c.translate(x[i], y[i]);
            c.scale(n, n);
            p.setColor(0xFFFFFFFF);
            p.setShader(vaho(k[i] - 10));
            p.setAlpha((int) (255 * Math.min(1, z * 1.7f) * Math.min(1, t[i] / .1f)));
            c.drawCircle(0, 0, 1, p);
            c.restore();
        }
        p.setShader(null);
        for (int i = 0; i < np; i++) {
            if (k[i] >= 10) continue;
            float z = 1 - t[i] / m[i], l = 6 * d * (1 - z), g = t[i] * 5 + w[i];
            c.save();
            c.translate(x[i] + (float) Math.cos(g) * l, y[i] + (float) Math.sin(g) * l);
            c.rotate(r[i] + t[i] * 57);
            chispa(s[i] * Math.min(1, t[i] / .12f) * (.5f + .5f * z));
            p.setColor(ASTRO[k[i]]);
            p.setAlpha((int) (255 * (.45f + .55f * Math.abs((float) Math.sin(t[i] * 8 + w[i]))) * Math.min(1, z * 2.2f)));
            c.drawPath(q, p);
            c.restore();
        }
    }

    private static RadialGradient vaho(int i) {
        if (VAHO[i] == null) { int b = NEBULA[i] & 0xFFFFFF; VAHO[i] = new RadialGradient(0, 0, 1, new int[] {0x9E000000 | b, 0x4D000000 | b, b}, new float[] {0, .45f, 1}, Shader.TileMode.CLAMP); }
        return VAHO[i];
    }

    private void chispa(float n) {
        q.reset();
        for (int i = 0; i < 8; i++) {
            double a = Math.PI * i / 4;
            float h = i % 2 == 0 ? n : n * .24f;
            if (i == 0) q.moveTo(h, 0); else q.lineTo((float) Math.cos(a) * h, (float) Math.sin(a) * h);
        }
        q.close();
    }

    private void cristal(float n) {
        q.reset();
        q.moveTo(0, -n);
        q.lineTo(n * .42f, -n * .1f);
        q.lineTo(0, n);
        q.lineTo(-n * .42f, -n * .1f);
        q.close();
    }

    private void copo(float n) {
        q.reset();
        for (int i = 0; i < 6; i++) {
            float se = (float) Math.sin(i * Math.PI / 3) * n, co = (float) Math.cos(i * Math.PI / 3) * n;
            for (int j = 0; j < BRAZO.length; j += 2) {
                float a = BRAZO[j] * co - BRAZO[j + 1] * se, b = BRAZO[j] * se + BRAZO[j + 1] * co;
                if (i == 0 && j == 0) q.moveTo(a, b); else q.lineTo(a, b);
            }
        }
        q.close();
    }

    private void llama(float n) {
        q.reset();
        q.moveTo(n * 2.5f, 0);
        q.cubicTo(n * 1.35f, n * .28f, n * .8f, n, 0, n);
        q.cubicTo(-n * .5523f, n, -n, n * .5523f, -n, 0);
        q.cubicTo(-n, -n * .5523f, -n * .5523f, -n, 0, -n);
        q.cubicTo(n * .8f, -n, n * 1.35f, -n * .28f, n * 2.5f, 0);
        q.close();
    }

    private void estrella(float n) {
        q.reset();
        for (int i = 0; i < 10; i++) {
            double a = Math.PI * i / 5 - Math.PI / 2;
            float h = i % 2 == 0 ? n : n * .47f;
            if (i == 0) q.moveTo((float) Math.cos(a) * h, (float) Math.sin(a) * h); else q.lineTo((float) Math.cos(a) * h, (float) Math.sin(a) * h);
        }
        q.close();
    }

    private void corazon(float n) {
        q.reset();
        q.moveTo(0, n * .95f);
        q.cubicTo(-n * 1.5f, -n * .1f, -n * .85f, -n * 1.15f, 0, -n * .42f);
        q.cubicTo(n * .85f, -n * 1.15f, n * 1.5f, -n * .1f, 0, n * .95f);
        q.close();
    }
}
