package mx.vuelo.tres;

/** Encuentra los golpes de una cancion a partir de lo fuerte que suenan sus graves. Hace lo mismo que golpe.go en la compu. */
final class Golpe {
    static final int VENTANA = 1024;
    private float media, lento, pico;
    private long antes, ultimo;
    private final int[] huecos = new int[12];
    private int n;
    private float grave;

    /** Que tan fuertes estan los graves (de 40 a 170 Hz) en una ventana de sonido. */
    static float graves(float[] x, float hz) {
        double s = 0;
        int k0 = Math.max(1, Math.round(40 * x.length / hz)), k1 = Math.max(k0, Math.round(170 * x.length / hz));
        for (int k = k0; k <= k1; k++) {
            double w = 2 * Math.PI * k / x.length, c = 2 * Math.cos(w), a = 0, b = 0;
            for (int i = 0; i < x.length; i++) {
                double q = x[i] * (.5 - .5 * Math.cos(2 * Math.PI * i / (x.length - 1))) + c * a - b;
                b = a;
                a = q;
            }
            s += a * a + b * b - c * a * b;
        }
        return (float) (Math.sqrt(s) * 4 / x.length);
    }

    /** Se llama seguido, con los graves de ese momento. Contesta 0, o de .35 a 1 si ahi cayo un golpe. */
    float mira(float e, long ya) {
        if (antes == 0) { antes = ya; media = lento = pico = e; return 0; }
        float dt = Math.min(120, Math.max(1, ya - antes));
        antes = ya;
        float sube = e - lento;
        media += (e - media) * (1 - (float) Math.exp(-dt / 900));
        lento += (e - lento) * (1 - (float) Math.exp(-dt / 55));
        pico = Math.max(e, pico * (float) Math.exp(-dt / 2600));
        grave = e < .02f || pico <= 0 ? 0 : Math.max(0, Math.min(1, (e / pico - .3f) / .7f));
        if (e < .012f || e < media * 1.22f || e < pico * .5f || sube < pico * .2f || ya - ultimo < 240) return 0;
        long h = ya - ultimo;
        if (h < 1600) huecos[n++ % huecos.length] = (int) h; else n = 0;
        ultimo = ya;
        return Math.max(.35f, Math.min(1, e / pico));
    }

    /** Que tanto bajo hay en este momento, de 0 a 1: sigue alto mientras el grave siga sonando, aunque no haya golpe. */
    float grave() { return grave; }

    int cuantos() { return n; }

    /** Golpes por minuto, o 0 si todavia no se sabe. */
    int bpm(long ya) {
        int c = Math.min(n, huecos.length);
        if (c < 4 || ya - ultimo > 3000) return 0;
        int[] o = java.util.Arrays.copyOf(huecos, c);
        java.util.Arrays.sort(o);
        float b = 60000f / o[c / 2];
        while (b > 185) b /= 2;
        while (b < 62) b *= 2;
        return Math.round(b);
    }
}
