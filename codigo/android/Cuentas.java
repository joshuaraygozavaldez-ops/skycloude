package mx.vuelo.tres;

import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Locale;
import java.util.regex.Pattern;

/** Cuentas sin internet y sin IA: «cuanto es 15% de 340», «25 times 4», «raiz cuadrada de 81».
 *  Lee la operacion con un analizador propio; nunca ejecuta texto. Da lo mismo que en la compu y en el iPhone:
 *  los casos de prueba son los mismos, en codigo/pruebas/cuentas.json. */
final class Cuentas {
    private static final String[][] CAMBIA = {
        {"^(?:cuanto (?:es|son|da|sale|vale)|calcula|calculame|resuelve|a cuanto equivale|what(?:'s| is)|how much is|calculate|compute|solve)(?: el| la| the)? ", ""},
        {"(\\d) ?(?:por ?ciento|percent|%) (?:de(?:l)?|of) ", "$1%*"}, {"(?:la )?mitad de |half of ", "0.5*"}, {"(?:el )?doble de |(?:twice|double) ", "2*"}, {"(?:el )?triple de |triple ", "3*"},
        {"raiz (?:cuadrada )?de |square root of ", "\u221A"}, {" al cuadrado| squared", "^2"}, {" al cubo| cubed", "^3"}, {" elevado al? (?:la )?| to the (?:power of )?", "^"},
        {" dividido (?:entre |por )?| divided by | entre | over ", "/"}, {" por ciento| percent", "%"}, {" multiplicado por | multiplied by | times | por ", "*"}, {" mas | plus ", "+"}, {" menos | minus ", "-"},
        {"[\u00D7\u00B7]", "*"}, {"\u00F7", "/"}, {"\u2212", "-"}, {"\\$", ""}};
    private static final Pattern[] RE = new Pattern[CAMBIA.length];
    private static final Pattern MIL = Pattern.compile("(\\d),(\\d{3})(?!\\d)"), SOLO = Pattern.compile("[\\d.+*/^()%\u221A -]+"), OPERA = Pattern.compile("[\\d)%] *[+*/^-] *[\\d(\u221A-]|\u221A|%"), NO = Pattern.compile("\\d+(?:-\\d+){2,}|\\d+(?:/\\d+){2,}");
    static { for (int i = 0; i < RE.length; i++) RE[i] = Pattern.compile(CAMBIA[i][0]); }

    /** No es una cuenta, o esta a medias. */
    private static final class Rara extends RuntimeException { Rara() { super("rara"); } }
    /** Si es una cuenta, pero no tiene resultado: el mensaje es para la persona. */
    private static final class Mal extends RuntimeException { Mal(String m) { super(m); } }

    private final String s;
    private int i, hondo;
    private boolean solo; // lo ultimo que leyo fue un porcentaje solo, como el de «340 + 15%»

    private Cuentas(String s) { this.s = s; }

    /** Devuelve la frase con el resultado, o null si el texto (en llano, sin acentos) no es una cuenta. */
    static String resuelve(String t) {
        if (t == null || t.length() > 200 || NO.matcher(t).matches()) return null; // un telefono o una fecha
        for (int k = 0; k < RE.length; k++) t = RE[k].matcher(t).replaceAll(CAMBIA[k][1]);
        while (MIL.matcher(t).find()) t = MIL.matcher(t).replaceAll("$1$2"); // 1,200,000: aqui la coma separa miles
        t = t.replaceAll("(\\d),(\\d)", "$1.$2").replaceAll("([\\d)%]) ?x ?(?=[\\d(])", "$1*");
        if (!SOLO.matcher(t).matches() || !OPERA.matcher(t).find()) return null;
        try {
            Cuentas c = new Cuentas(t.replace(" ", ""));
            double v = c.suma();
            if (c.i < c.s.length()) return null;
            if (Double.isNaN(v) || Double.isInfinite(v)) return "Ese resultado no lo puedo escribir.";
            return "Da " + numero(v) + ".";
        } catch (Mal e) { return e.getMessage(); } catch (Rara e) { return null; }
    }

    static String numero(double v) {
        if (v == 0) return "0";
        double a = Math.abs(v);
        if (a >= 1e15 || a < 1e-9) return String.format(Locale.US, "%.9e", v).replaceAll("\\.?0+e", "e");
        DecimalFormat f = new DecimalFormat("#,##0", DecimalFormatSymbols.getInstance(Locale.US));
        f.setMaximumFractionDigits(Math.max(0, Math.min(10, 14 - (int) Math.floor(Math.log10(a)))));
        return f.format(v);
    }

    private char ve() { return i < s.length() ? s.charAt(i) : 0; }
    private void baja() { if (++hondo > 40) throw new Rara(); }

    private double suma() {
        double a = producto();
        while (ve() == '+' || ve() == '-') {
            boolean resta = s.charAt(i++) == '-';
            double b = producto();
            if (solo) b *= a; // 340 + 15% es 340 mas el 15% de 340
            a = resta ? a - b : a + b;
            solo = false;
        }
        return a;
    }

    private double producto() {
        double a = potencia();
        while (ve() == '*' || ve() == '/') {
            boolean divide = s.charAt(i++) == '/';
            double b = potencia();
            solo = false;
            if (divide && b == 0) throw new Mal("No se puede dividir entre cero.");
            a = divide ? a / b : a * b;
        }
        return a;
    }

    private double potencia() {
        double a = signo();
        if (ve() != '^') return a;
        i++; baja();
        double b = potencia(); // 2^3^2 es 2^(3^2)
        hondo--; solo = false;
        return Math.pow(a, b);
    }

    private double signo() {
        solo = false;
        char c = ve();
        double v;
        if (c == '-' || c == '+') { i++; baja(); v = potencia(); hondo--; return c == '-' ? -v : v; }
        if (c == '\u221A') {
            i++; baja(); v = signo(); hondo--;
            if (v < 0) throw new Mal("Un n\u00FAmero negativo no tiene ra\u00EDz cuadrada real.");
            return Math.sqrt(v);
        }
        if (c == '(') {
            i++; baja(); v = suma(); hondo--;
            if (ve() != ')') throw new Rara();
            i++;
        } else {
            int j = i;
            while (j < s.length() && (Character.isDigit(s.charAt(j)) || s.charAt(j) == '.')) j++;
            if (j == i) throw new Rara();
            try { v = Double.parseDouble(s.substring(i, j)); } catch (NumberFormatException e) { throw new Rara(); }
            i = j;
        }
        solo = false;
        if (ve() == '%') { i++; v /= 100; solo = true; }
        return v;
    }
}
