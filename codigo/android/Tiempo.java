package mx.vuelo.tres;

import java.util.HashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Entiende tiempos con palabras: «una hora y media para la tarea», «90 seconds», «la pizza en 12 minutos». */
final class Tiempo {
    private static final Map<String, Double> N = new HashMap<String, Double>();
    private static final Pattern TRAMO, UNE = Pattern.compile("^(?:,? y |,? and |, | con | )"), DENTRO = Pattern.compile("^(?:de|para|por|a|en|dentro de|for|of|in) "),
        ENLACE = Pattern.compile("^(?:,? ?(?:que diga|que se llame|llamado|de que|que|para|de|sobre|for|to|that|about|called|:) |, | )"), QUE_ES = Pattern.compile("^(?:que |de que |de |to |about |that )");

    static {
        String[] p = "un una uno dos tres cuatro cinco seis siete ocho nueve diez once doce quince veinte veinticinco treinta cuarenta cincuenta sesenta noventa a an one two three four five six seven eight nine ten eleven twelve fifteen twenty thirty forty fifty sixty ninety".split(" ");
        double[] v = {1, 1, 1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 15, 20, 25, 30, 40, 50, 60, 90, 1, 1, 1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 15, 20, 30, 40, 50, 60, 90};
        StringBuilder s = new StringBuilder();
        for (int i = 0; i < p.length; i++) { N.put(p[i], v[i]); s.append('|').append(p[i]); }
        N.put("cuarenta y cinco", 45d); N.put("forty five", 45d); N.put("forty-five", 45d);
        TRAMO = Pattern.compile("^(?:(\\d+(?:[.,]\\d+)?|media|half an?|(?:un )?cuarto de|a quarter of an|cuarenta y cinco|forty[ -]five" + s + ")[ -]?)?(horas?|hours?|hrs?|h|minut[eo]s?|mins?|m|segundos?|seconds?|secs?|segs?|s)\\b(?: (?:y (media|medio|cuarto)|and (a half|a quarter))\\b)?");
    }

    private Tiempo() {}

    /** Lee un tiempo al principio. Devuelve {segundos, letras que ocupo}, o {0, 0}. */
    static int[] duracion(String s) {
        double d = 0;
        int usa = 0;
        for (int i = 0; i < 3; i++) {
            String r = s.substring(usa);
            int salto = 0;
            if (i > 0) { Matcher u = UNE.matcher(r); if (!u.find()) break; salto = u.end(); }
            Matcher m = TRAMO.matcher(r.substring(salto));
            if (!m.find() || i > 0 && m.group(1) == null) break;
            String c = m.group(1), y = m.group(3) != null ? m.group(3) : m.group(4);
            double n = c == null ? 1 : c.equals("media") || c.startsWith("half") ? .5 : c.endsWith("cuarto de") || c.startsWith("a quarter") ? .25 : N.containsKey(c) ? N.get(c) : Double.parseDouble(c.replace(',', '.'));
            if (y != null) n += y.startsWith("med") || y.endsWith("half") ? .5 : .25;
            if (n > 100000) return new int[] {0, 0};
            char u = m.group(2).charAt(0);
            d += n * (u == 'h' ? 3600 : u == 'm' ? 60 : 1);
            usa += salto + m.end();
        }
        return new int[] {(int) Math.round(d), usa};
    }

    /** t es lo que va despues de «temporizador» o «avisame», en llano; s, la orden como se escribio. null si no hay un tiempo claro. */
    static Ordenes.Orden lee(String s, String t) {
        if (t == null || t.isEmpty()) return null;
        String e = DENTRO.matcher(t).replaceFirst(""), que = null;
        int[] d = duracion(e);
        if (d[1] > 0) {
            String r = e.substring(d[1]);
            Matcher m = ENLACE.matcher(r);
            if (r.isEmpty()) que = ""; else if (m.find()) que = r.substring(m.end());
        }
        for (int i = e.length() - 1; que == null && i > 0; i--) for (String k : new String[] {" en ", " in ", " de ", " for "}) if (que == null && e.startsWith(k, i)) { // el ultimo «en …» que sea un tiempo
            int[] f = duracion(e.substring(i + k.length()));
            if (f[1] == 0 || i + k.length() + f[1] != e.length()) continue;
            d = f;
            que = QUE_ES.matcher(e.substring(0, i).replaceAll(" dentro$", "")).replaceFirst("");
        }
        if (que == null || d[0] < 1 || d[0] > 86400) return null;
        que = que.trim();
        return new Ordenes.Orden("timer", que.isEmpty() ? "" : Reglas.corta(Nuevo.tal(s, que), 80)).n(d[0], 0);
    }

    static String dura(int s) {
        int h = s / 3600, m = s / 60 % 60;
        s %= 60;
        return ((h > 0 ? h + " h " : "") + (m > 0 ? m + " min " : "") + (s > 0 ? s + " s" : "")).trim();
    }
}
