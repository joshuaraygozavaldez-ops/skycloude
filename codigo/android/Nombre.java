package mx.vuelo.tres;

import android.util.Base64;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import org.json.JSONException;
import org.json.JSONObject;

/** Reconoce un nombre en lo que va diciendo Oyente. Trae hecho el de «Skycloude» y aprende cualquier otro con oirlo unas veces,
 *  comparandolo con un banco de platica normal. Todo pasa en el telefono. Creado por JOSHUARAY432 (@djjshf46) */
final class Nombre {
    static final int DIM = Oyente.DIM;

    /** Lo que trae la app: como centrar los numeros, el modelo de «Skycloude» y el banco de platica normal. */
    static final class Base {
        final int W; // cuantos pasos de 80 ms mira a la vez
        final float[] mu = new float[DIM], sd = new float[DIM];
        final int H;
        final float[] w1, b1, w2;
        final float b2;
        final byte[] banco; // pasos seguidos, cada numero en 1/28

        Base(InputStream s) throws IOException {
            DataInputStream e = new DataInputStream(new java.io.BufferedInputStream(s, 1 << 16));
            if (e.readInt() != 0x534B4E31) throw new IOException("nombre.bin");
            W = e.readUnsignedByte();
            H = e.readUnsignedByte();
            for (int i = 0; i < DIM; i++) mu[i] = e.readFloat();
            for (int i = 0; i < DIM; i++) sd[i] = e.readFloat();
            w1 = new float[W * DIM * H]; b1 = new float[H]; w2 = new float[H];
            for (int i = 0; i < w1.length; i++) w1[i] = Oyente.Pesos.mitad(e.readUnsignedShort());
            for (int i = 0; i < H; i++) b1[i] = e.readFloat();
            for (int i = 0; i < H; i++) w2[i] = e.readFloat();
            b2 = e.readFloat();
            banco = new byte[e.readInt() * DIM];
            e.readFully(banco);
        }

        float general(float[] x, int de) {
            float s = b2;
            for (int h = 0; h < H; h++) { // en orden: primero todo lo de una neurona
                float v = b1[h];
                int k = h * W * DIM;
                for (int i = 0, n = W * DIM; i < n; i++) v += w1[k + i] * x[de + i];
                if (v > 0) s += v * w2[h];
            }
            return s;
        }
    }

    /** Lo que se aprendio de la voz de la persona. */
    static final class Mio {
        final float[] w;
        final float b, u; // u: a partir de cuanto se activa con la sensibilidad normal
        Mio(float[] w, float b, float u) { this.w = w; this.b = b; this.u = u; }

        float puntos(float[] x, int de) { float s = b; for (int i = 0; i < w.length; i++) s += w[i] * x[de + i]; return s - u; }

        String texto() throws JSONException {
            byte[] q = new byte[w.length * 4];
            java.nio.ByteBuffer.wrap(q).asFloatBuffer().put(w);
            return new JSONObject().put("w", Base64.encodeToString(q, Base64.NO_WRAP)).put("b", b).put("u", u).toString();
        }

        static Mio de(String t, int W) {
            try {
                JSONObject o = new JSONObject(t);
                byte[] q = Base64.decode(o.getString("w"), Base64.NO_WRAP);
                float[] w = new float[q.length / 4];
                java.nio.ByteBuffer.wrap(q).asFloatBuffer().get(w);
                return w.length == W * DIM ? new Mio(w, (float) o.getDouble("b"), (float) o.getDouble("u")) : null;
            } catch (Exception e) { return null; }
        }
    }

    static boolean deFabrica(String n) { return Reglas.norm(n).replaceAll("[^a-z]", "").matches("(?:oye|hey|hola|ok)?sky?cloud[ey]?"); }

    private final Base base;
    private final boolean general;
    private final Mio mio;
    private final float[] x;
    private int hay;
    private float antes = -9;

    /** general: usa tambien el modelo de «Skycloude» que trae la app. */
    Nombre(Base base, boolean general, Mio mio) { this.base = base; this.general = general; this.mio = mio; x = new float[base.W * DIM]; }

    void olvida() { hay = 0; antes = -9; }

    /** Cuanto se parece a su nombre lo que acaba de sonar: mas de 0 es que si, con la sensibilidad normal. */
    float mira(float[] e) {
        System.arraycopy(x, DIM, x, 0, x.length - DIM);
        for (int i = 0; i < DIM; i++) x[x.length - DIM + i] = (e[i] - base.mu[i]) / base.sd[i];
        if (++hay < base.W) return -9;
        float s = -9;
        if (general) s = base.general(x, 0) - UMBRAL;
        if (mio == null) return s;
        float p = mio.puntos(x, 0), m = Math.min(p, antes); // el nombre dura varios pasos; un parecido casual, casi siempre uno solo
        antes = p;
        return Math.max(s, m);
    }

    static final float UMBRAL = 4.0f;

    // ---------- aprender
    /** Donde empieza y donde termina la voz en una grabacion, en muestras; null si casi no se oyo. */
    static int[] voz(short[] m) {
        int n = m.length / 160;
        double[] e = new double[n];
        double max = 0;
        for (int i = 0; i < n; i++) { for (int k = 0; k < 160; k++) { double v = m[i * 160 + k]; e[i] += v * v; } e[i] = Math.sqrt(e[i] / 160); }
        double[] s = new double[n];
        for (int i = 0; i < n; i++) { int c = 0; for (int k = Math.max(0, i - 2); k <= Math.min(n - 1, i + 2); k++, c++) s[i] += e[k]; s[i] /= c; max = Math.max(max, s[i]); }
        double[] o = s.clone();
        java.util.Arrays.sort(o);
        double piso = o[n / 6], corte = Math.max(piso * 2.4, piso + (max - piso) * .12);
        if (max < 260 || max < piso * 3.2) return null;
        int top = 0;
        while (s[top] < max) top++;
        int a = top, b = top;
        for (int h = 0; a > 0 && h < 26; a--) h = s[a - 1] < corte ? h + 1 : 0; // una pausa corta en medio del nombre no lo corta
        for (int h = 0; b < n - 1 && h < 26; b++) h = s[b + 1] < corte ? h + 1 : 0;
        while (a < top && s[a] < corte) a++;
        while (b > top && s[b] < corte) b--;
        return new int[] { a * 160, (b + 1) * 160 };
    }

    /** La misma grabacion mas rapida, mas lenta, mas bajita y con ruido, para que reconozca el nombre aunque cambie. */
    private static void varias(Oyente o, Base base, short[] m, int[] v, List<float[]> sale, java.util.Random az) {
        int antes = 12 * Oyente.PASO;
        for (int c = 0; c < 9; c++) {
            double vel = new double[] { 1, .93, 1.08 }[c % 3], ruido = new double[] { 0, .035, .10 }[c / 3], fuerza = new double[] { 1, .5, .3 }[c / 3];
            int fin = (int) (v[1] / vel), ini = (int) (v[0] / vel), largo = antes + fin - ini + 6400;
            double max = 1;
            for (int i = v[0]; i < v[1]; i++) max = Math.max(max, Math.abs(m[i]));
            double g = 16000 / max, col = 0;
            short[] y = new short[(largo / Oyente.PASO + 1) * Oyente.PASO];
            for (int i = 0; i < y.length; i++) {
                double p = (ini + i - antes) * vel, q = 0;
                int k = (int) Math.floor(p);
                if (k >= v[0] - 1600 && k >= 0 && k + 1 < m.length && k < v[1] + 3200) q = m[k] * (1 - (p - k)) + m[k + 1] * (p - k);
                col = col * .85 + az.nextGaussian();
                y[i] = (short) Math.max(-32000, Math.min(32000, (q * g + col * ruido * 4200) * fuerza + az.nextGaussian() * 6));
            }
            o.olvida();
            List<float[]> t = new ArrayList<float[]>();
            int acaba = antes + fin - ini;
            for (int i = 0; i * Oyente.PASO < y.length; i++) {
                float[] e = o.paso(y, i * Oyente.PASO);
                if (e == null) { t.add(null); continue; }
                float[] z = new float[DIM];
                for (int k = 0; k < DIM; k++) z[k] = (e[k] - base.mu[k]) / base.sd[k];
                t.add(z);
                int hasta = (i + 1) * Oyente.PASO;
                if (hasta < acaba || hasta > acaba + 4800 || t.size() < base.W || t.get(t.size() - base.W) == null) continue;
                float[] w = new float[base.W * DIM];
                for (int k = 0; k < base.W; k++) System.arraycopy(t.get(t.size() - base.W + k), 0, w, k * DIM, DIM);
                sale.add(w);
            }
        }
    }

    /** Aprende un nombre con varias grabaciones de la persona diciendolo. */
    static Mio aprende(Oyente o, Base base, List<short[]> gs) throws Exception {
        List<float[]> si = new ArrayList<float[]>();
        java.util.Random az = new java.util.Random(7);
        for (short[] m : gs) { int[] v = voz(m); if (v != null) varias(o, base, m, v, si, az); }
        if (si.size() < 12) throw new Exception("No te oí bien. Inténtalo otra vez, más cerca del teléfono.");
        int D = base.W * DIM, P = si.size(), T = base.banco.length / DIM, N = T - base.W + 1, corta = N * 2 / 3;
        // regresion logistica: el banco dice como suena todo lo demas
        float[] w = new float[D], gw = new float[D], vw = new float[D], x = new float[D];
        float b = -2, vb = 0;
        double cp = .5 / P, cn = .5 / corta;
        float[] ls = new float[N];
        for (int it = 0; it < 90; it++) {
            for (int i = 0; i < D; i++) gw[i] = LAMBDA * w[i];
            float gb = 0;
            for (float[] q : si) {
                float f = b;
                for (int i = 0; i < D; i++) f += w[i] * q[i];
                float g = (float) (-cp / (1 + Math.exp(f)));
                gb += g;
                for (int i = 0; i < D; i++) gw[i] += g * q[i];
            }
            for (int n = 0; n < corta; n++) {
                int k = n * DIM;
                float f = 0;
                for (int i = 0; i < D; i++) f += w[i] * base.banco[k + i];
                f = f * ESC + b;
                if (f < -7) continue; // ya se sabe que no es
                float g = (float) (cn / (1 + Math.exp(-f)));
                gb += g;
                g *= ESC;
                for (int i = 0; i < D; i++) gw[i] += g * base.banco[k + i];
            }
            float paso = PASO, mom = Math.min(.9f, it / (it + 3f));
            for (int i = 0; i < D; i++) { vw[i] = mom * vw[i] - paso * gw[i]; w[i] += vw[i]; }
            vb = mom * vb - paso * gb * 20;
            b += vb;
        }
        // el umbral sale del pedazo del banco que no se uso para aprender: se mira que tan rapido se acaban los puntajes altos
        // y se calcula desde cual seria raro equivocarse mas de una vez en una hora de platica
        for (int n = 0; n < N; n++) { float f = 0; int k = n * DIM; for (int i = 0; i < D; i++) f += w[i] * base.banco[k + i]; ls[n] = f * ESC + b; }
        float[] f2 = java.util.Arrays.copyOfRange(ls, corta + base.W, N);
        java.util.Arrays.sort(f2);
        int c = f2.length - Math.max(20, f2.length / 33);
        float q = f2[c], sobra = 0;
        for (int n = c; n < f2.length; n++) sobra += f2[n] - q;
        sobra /= f2.length - c;
        float malo = (float) (q + sobra * Math.log(.03 / RARO)), bueno;
        float[] bs = new float[P];
        for (int n = 0; n < P; n++) { float f = b; float[] v = si.get(n); for (int i = 0; i < D; i++) f += w[i] * v[i]; bs[n] = f; }
        java.util.Arrays.sort(bs);
        bueno = bs[P / 2];
        float u = Math.min(malo, .8f * bueno);
        if (malo > 1.25f * bueno) throw new Exception("Ese nombre se parece mucho a otras palabras. Prueba uno más largo o con «Oye» antes.");
        return new Mio(w, b, u);
    }

    static final float LAMBDA = .1f, PASO = .012f, RARO = 3e-5f, ESC = 1 / 28f;
}
