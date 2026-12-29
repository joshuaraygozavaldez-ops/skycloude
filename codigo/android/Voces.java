package mx.vuelo.tres;

import android.content.Context;
import android.os.Bundle;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;
import android.util.Base64;
import java.io.File;
import java.io.FileInputStream;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** Las voces de los personajes: las hace el lector de voz del telefono, mas grave o mas agudo para cada uno.
 *  Y lo que contesta la IA en un live. Creado por JOSHUARAY432 (@djjshf46) */
final class Voces {
    private static TextToSpeech tts;
    private static boolean malo;
    private static int cuenta;

    private Voces() {}

    private static boolean prende(Context c) throws InterruptedException {
        if (tts != null) return true;
        if (malo) return false;
        final CountDownLatch ya = new CountDownLatch(1);
        final int[] como = { -1 };
        TextToSpeech t = new TextToSpeech(c.getApplicationContext(), new TextToSpeech.OnInitListener() { @Override public void onInit(int s) { como[0] = s; ya.countDown(); } });
        ya.await(9, TimeUnit.SECONDS);
        if (como[0] != TextToSpeech.SUCCESS) { malo = ya.getCount() == 0; t.shutdown(); return false; }
        tts = t;
        return true;
    }

    /** Lo que dice un personaje, en un WAV escrito en base64. "" si este telefono no tiene voces: la pantalla usa entonces la de muneco. */
    static synchronized String graba(Context c, String q) throws Exception {
        JSONObject o = new JSONObject(q);
        String t = Reglas.corta(o.optString("t").trim(), 260);
        if (t.isEmpty() || !prende(c)) return "";
        Idioma.tono(tts, c);
        tts.setPitch((float) Math.max(.4, Math.min(2, o.optDouble("tono", 1))));
        tts.setSpeechRate((float) Math.max(.6, Math.min(1.8, o.optDouble("ritmo", 1))));
        final String id = "voz" + ++cuenta;
        final CountDownLatch ya = new CountDownLatch(1);
        final boolean[] bien = { false };
        tts.setOnUtteranceProgressListener(new UtteranceProgressListener() {
            @Override public void onStart(String u) { }
            @Override public void onDone(String u) { if (id.equals(u)) { bien[0] = true; ya.countDown(); } }
            @Override public void onError(String u) { if (id.equals(u)) ya.countDown(); }
        });
        File f = new File(c.getCacheDir(), id + ".wav");
        try {
            if (tts.synthesizeToFile(t, new Bundle(), f, id) != TextToSpeech.SUCCESS || !ya.await(20, TimeUnit.SECONDS) || !bien[0] || f.length() < 100 || f.length() > 9000000) return "";
            byte[] b = new byte[(int) f.length()];
            FileInputStream s = new FileInputStream(f);
            try { for (int i = 0, n; i < b.length && (n = s.read(b, i, b.length - i)) > 0; i += n) { } } finally { s.close(); }
            return Base64.encodeToString(b, Base64.NO_WRAP);
        } finally { f.delete(); }
    }

    /** Una pregunta corta a la IA que la persona eligio, sin herramientas: no puede tocar el telefono. */
    static JSONObject piensa(Context c, String q) throws JSONException {
        JSONObject r = new JSONObject(), o = new JSONObject(q);
        Servicio s = Servicio.yo;
        String clave = Director.clave(c);
        if (s == null || clave == null || clave.isEmpty()) return r.put("mal", "Falta tu clave de IA, en Ajustes.");
        if (o.optString("sistema").length() > 4000 || o.optString("texto").length() > 4000) return r.put("mal", "Es demasiado texto.");
        try {
            JSONObject a = new JSONObject().put("model", Cfg.de(c).getString("modelo", "")).put("max_tokens", 1500).put("rapido", true).put("tools", new JSONArray()).put("system", o.optString("sistema"))
                .put("messages", new JSONArray().put(new JSONObject().put("role", "user").put("content", new JSONArray().put(new JSONObject().put("type", "text").put("text", o.optString("texto"))))));
            JSONObject x = new JSONObject(Cerebro.pedir(clave, a, s.piloto, s.piloto.vuelo)), u = x.optJSONObject("usage");
            StringBuilder t = new StringBuilder();
            JSONArray l = x.optJSONArray("content");
            for (int i = 0; l != null && i < l.length(); i++) if (l.getJSONObject(i).optString("type").equals("text")) t.append(l.getJSONObject(i).optString("text"));
            r.put("dato", t.toString());
            if (u != null) s.gasto(u.optLong("input_tokens") + u.optLong("output_tokens") + u.optLong("cache_creation_input_tokens"));
            return r;
        } catch (Exception e) { return r.put("mal", e.getMessage() == null ? "La IA no contestó." : Idioma.t(c, e.getMessage())); }
    }
}
