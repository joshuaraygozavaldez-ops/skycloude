package mx.vuelo.tres;

import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;

/** Convierte lo que oye el microfono en 96 numeros cada 80 milisegundos que dicen como suena, para reconocer un nombre.
 *  Todo pasa dentro del telefono: no guarda audio ni lo manda. Es la red «speech embedding» de Google (Apache 2.0), escrita aqui
 *  en Java y calculando en cada paso solo lo nuevo, para gastar poca bateria. Creado por JOSHUARAY432 (@djjshf46) */
final class Oyente {
    static final int PASO = 1280, DIM = 96; // 80 ms a 16 000 muestras por segundo
    private static final int[] JUNTA_T = new int[20], JUNTA_F = new int[20];
    static { int[][] j = {{2, 2, 2}, {6, 1, 2}, {10, 2, 2}, {14, 1, 2}, {18, 2, 2}}; for (int[] x : j) { JUNTA_T[x[0]] = x[1]; JUNTA_F[x[0]] = x[2]; } }

    /** Los pesos: se leen una vez y los comparten todos. */
    static final class Pesos {
        final int[] ini = new int[32];
        final float[][] mel = new float[32][];
        final int[][] f = new int[20][]; // entra, sale, alto, ancho
        final float[][] w = new float[20][], b = new float[20][];

        Pesos(InputStream s) throws IOException {
            DataInputStream e = new DataInputStream(new java.io.BufferedInputStream(s, 1 << 16));
            if (e.readInt() != 0x534B4F31) throw new IOException("oido.bin");
            for (int i = 0; i < 32; i++) { ini[i] = e.readUnsignedShort(); mel[i] = new float[e.readUnsignedByte()]; for (int k = 0; k < mel[i].length; k++) mel[i][k] = e.readFloat(); }
            for (int i = 0; i < 20; i++) {
                f[i] = new int[] { e.readUnsignedByte(), e.readUnsignedByte(), e.readUnsignedByte(), e.readUnsignedByte() };
                w[i] = new float[f[i][0] * f[i][1] * f[i][2] * f[i][3]];
                for (int k = 0; k < w[i].length; k++) w[i][k] = mitad(e.readUnsignedShort()); // en orden alto, ancho, entra, sale
                b[i] = new float[f[i][1]];
                for (int k = 0; k < b[i].length; k++) b[i][k] = mitad(e.readUnsignedShort());
            }
        }

        static float mitad(int h) {
            int s = h >> 15, x = h >> 10 & 31, m = h & 1023;
            float v = x == 0 ? m * 5.9604645e-8f : Float.intBitsToFloat(x + 112 << 23 | m << 13);
            return s == 0 ? v : -v;
        }
    }

    private final Pesos p;
    private final float[] audio = new float[512 + PASO], re = new float[512], im = new float[512];
    private static final float[] VENT = new float[512], COS = new float[256], SEN = new float[256];
    static {
        for (int i = 0; i < 400; i++) VENT[56 + i] = (float) (.5 - .5 * Math.cos(2 * Math.PI * i / 400));
        for (int i = 0; i < 256; i++) { COS[i] = (float) Math.cos(2 * Math.PI * i / 512); SEN[i] = (float) Math.sin(2 * Math.PI * i / 512); }
    }
    private final float[][] cola = new float[20][]; // los dos renglones anteriores de cada capa que mira hacia atras
    private final float[] sale = new float[DIM];
    private int vistos; // pasos desde que empezo

    Oyente(Pesos p) { this.p = p; }

    void olvida() { vistos = 0; java.util.Arrays.fill(audio, 0); for (float[] c : cola) if (c != null) java.util.Arrays.fill(c, 0); }

    /** Le das 1280 muestras (de -32768 a 32767) y devuelve los 96 numeros, o null mientras todavia no junta 0.8 segundos. */
    float[] paso(short[] m, int de) {
        System.arraycopy(audio, PASO, audio, 0, 512);
        for (int i = 0; i < PASO; i++) audio[512 + i] = m[de + i];
        float[] x = new float[8 * 32];
        float max = -1e9f;
        for (int t = 0; t < 8; t++) {
            espectro(160 * (t + 1));
            for (int k = 0; k < 32; k++) {
                float s = 0;
                float[] q = p.mel[k];
                for (int i = 0, j = p.ini[k]; i < q.length; i++, j++) s += q[i] * (re[j] * re[j] + im[j] * im[j]);
                float v = (float) (10 * Math.log10(Math.max(1e-10f, s)));
                x[t * 32 + k] = v;
                if (v > max) max = v;
            }
        }
        for (int i = 0; i < x.length; i++) x[i] = Math.max(x[i], max - 80) / 10 + 2;
        float[] y = red(x);
        System.arraycopy(y, 0, sale, 0, DIM);
        return ++vistos < 10 ? null : sale; // con 76 cuadros ya vio todo lo que necesita
    }

    private void espectro(int de) {
        for (int i = 0, j = 0; i < 512; i++) {
            re[j] = audio[de + i] * VENT[i];
            im[j] = 0;
            int b = 256;
            while (b > 0 && (j & b) != 0) { j ^= b; b >>= 1; }
            j |= b;
        }
        for (int n = 2; n <= 512; n <<= 1) {
            int h = n >> 1, s = 512 / n;
            for (int i = 0; i < 512; i += n) for (int k = 0, q = 0; k < h; k++, q += s) {
                int a = i + k, b = a + h;
                float c = COS[q], d = SEN[q], r = re[b] * c + im[b] * d, u = im[b] * c - re[b] * d;
                re[b] = re[a] - r; im[b] = im[a] - u; re[a] += r; im[a] += u;
            }
        }
    }

    /** x viene por renglones de tiempo; cada renglon son frecuencias, y cada frecuencia sus canales juntos. */
    private float[] red(float[] x) {
        int T = 8, F = 32;
        for (int l = 0; l < 20; l++) {
            int[] f = p.f[l];
            int C = f[0], S = f[1], A = f[2], L = f[3], ren = F * C, M = L / 2;
            float[] w = p.w[l], b = p.b[l], in = x;
            if (A == 3) { // se le pegan los dos renglones de antes
                if (cola[l] == null) cola[l] = new float[2 * ren];
                in = new float[(T + 2) * ren];
                System.arraycopy(cola[l], 0, in, 0, 2 * ren);
                System.arraycopy(x, 0, in, 2 * ren, T * ren);
                System.arraycopy(in, T * ren, cola[l], 0, 2 * ren);
            }
            float[] o = new float[T * F * S];
            for (int t = 0; t < T; t++) for (int q = 0; q < F; q++) {
                int d = (t * F + q) * S;
                for (int i = 0; i < S; i++) o[d + i] = b[i];
                for (int a = 0; a < A; a++) for (int c = 0; c < L; c++) {
                    int g = q + c - M;
                    if (g < 0 || g >= F) continue;
                    int e = ((t + a) * F + g) * C, k = (a * L + c) * C * S;
                    for (int j = 0; j < C; j++, k += S) suma(o, d, w, k, in[e + j], S);
                }
                if (l < 19) for (int i = 0; i < S; i++) { float v = o[d + i]; if (v < 0) v *= .2f; o[d + i] = v < -.4f ? -.4f : v; }
            }
            x = o;
            if (JUNTA_T[l] > 0) {
                int jt = JUNTA_T[l], jf = JUNTA_F[l], T2 = T / jt, F2 = F / jf;
                float[] r = new float[T2 * F2 * S];
                for (int t = 0; t < T2; t++) for (int q = 0; q < F2; q++) for (int i = 0; i < S; i++) {
                    float v = -1e9f;
                    for (int a = 0; a < jt; a++) for (int c = 0; c < jf; c++) v = Math.max(v, o[((t * jt + a) * F + q * jf + c) * S + i]);
                    r[(t * F2 + q) * S + i] = v;
                }
                x = r; T = T2; F = F2;
            }
        }
        return x;
    }

    private static void suma(float[] o, int d, float[] w, int k, float v, int n) { for (int i = 0; i < n; i++) o[d + i] += w[k + i] * v; }
}
