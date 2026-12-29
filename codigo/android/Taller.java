package mx.vuelo.tres;

import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Matrix;
import android.graphics.SurfaceTexture;
import android.media.MediaCodec;
import android.media.MediaCodecInfo;
import android.media.MediaExtractor;
import android.media.MediaFormat;
import android.media.MediaMuxer;
import android.media.MediaScannerConnection;
import android.net.Uri;
import android.opengl.EGL14;
import android.opengl.EGLConfig;
import android.opengl.EGLContext;
import android.opengl.EGLDisplay;
import android.opengl.EGLExt;
import android.opengl.EGLSurface;
import android.opengl.GLES11Ext;
import android.opengl.GLES20;
import android.opengl.GLUtils;
import android.os.Build;
import android.os.Environment;
import android.os.Handler;
import android.os.HandlerThread;
import android.util.Base64;
import android.view.Surface;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;
import java.nio.ShortBuffer;
import java.util.ArrayList;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** Hace el video de un edit dentro del telefono. La pantalla ya decidio cada cuadro: que foto o que instante de que video,
 *  y con que efectos. Aqui solo se dibuja, se le pone la cancion y se guarda en la galeria. Nada sale del telefono.
 *  Creado por JOSHUARAY432 (@djjshf46) */
final class Taller implements Runnable {
    private static final int K = 24;
    private static volatile Taller uno;
    private static volatile Uri hecho;
    private final Context c;
    private final JSONObject g;
    private final File casa;
    volatile float va;
    volatile String mal = "";
    volatile boolean listo;
    private int w, h, fps, n;
    private FloatBuffer cuadros;
    private MediaCodec enc;
    private MediaMuxer mux;
    private int pv = -1, pa = -1, deAudio;
    private List<byte[]> audio = new ArrayList<byte[]>();
    private List<Long> audioT = new ArrayList<Long>();
    private MediaFormat audioF;
    private final MediaCodec.BufferInfo bi = new MediaCodec.BufferInfo();
    private EGLDisplay dis;
    private EGLContext con;
    private EGLSurface sup;
    private final HandlerThread hilo = new HandlerThread("cuadros");
    private Bitmap cara;

    private Taller(Context c, JSONObject g) { this.c = c.getApplicationContext(); this.g = g; casa = casa(c); tira = g.optBoolean("tira"); }

    // ---------- las historias: la pantalla dibuja cada cuadro y lo manda ya hecho
    private final boolean tira;
    private final java.util.concurrent.ArrayBlockingQueue<byte[]> llegan = new java.util.concurrent.ArrayBlockingQueue<byte[]>(6);

    private JSONObject recibe(String v) throws JSONException {
        JSONObject r = new JSONObject();
        if (!tira || !v.startsWith("data:image/jpeg;base64,")) return r.put("ok", false);
        try {
            if (llegan.remainingCapacity() == 0) { Thread.sleep(6); if (llegan.remainingCapacity() == 0) return r.put("ok", false).put("lleno", true); }
            boolean b = llegan.offer(Base64.decode(v.substring(23), Base64.DEFAULT));
            return r.put("ok", b).put("lleno", !b);
        } catch (InterruptedException e) { return r.put("ok", false).put("lleno", true); } catch (IllegalArgumentException e) { return r.put("ok", false); }
    }

    private static final String VERT = "attribute vec2 p;varying vec2 v;void main(){v=vec2(p.x*.5+.5,.5-p.y*.5);gl_Position=vec4(p,0.,1.);}", FRAG = "precision mediump float;varying vec2 v;uniform sampler2D s;void main(){gl_FragColor=texture2D(s,v);}";

    private void calca() throws Exception {
        Pincel z = new Pincel(VERT, FRAG, false);
        FloatBuffer cuadro = ByteBuffer.allocateDirect(32).order(ByteOrder.nativeOrder()).asFloatBuffer();
        cuadro.put(new float[] { -1, -1, 1, -1, -1, 1, 1, 1 }).position(0);
        int t = textura(GLES20.GL_TEXTURE_2D);
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inMutable = true;
        o.inSampleSize = 1;
        long dicho = 0;
        GLES20.glViewport(0, 0, w, h);
        for (int i = 0; i < n; i++) {
            byte[] b = llegan.poll(45, java.util.concurrent.TimeUnit.SECONDS);
            if (b == null) throw new IOException("la pantalla dejo de mandar cuadros");
            Bitmap m = BitmapFactory.decodeByteArray(b, 0, b.length, o);
            if (m == null) throw new IOException("cuadro " + i);
            o.inBitmap = m; // el mismo lugar en memoria para todos
            GLES20.glUseProgram(z.p);
            GLES20.glActiveTexture(GLES20.GL_TEXTURE0);
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, t);
            if (i == 0) GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, m, 0); else GLUtils.texSubImage2D(GLES20.GL_TEXTURE_2D, 0, 0, 0, m);
            GLES20.glUniform1i(z.s, 0);
            GLES20.glEnableVertexAttribArray(0);
            GLES20.glVertexAttribPointer(0, 2, GLES20.GL_FLOAT, false, 0, cuadro);
            GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4);
            if (i == n / 3) cara();
            int e = GLES20.glGetError();
            if (e != 0) throw new IOException("gl " + e + " cuadro " + i);
            EGLExt.eglPresentationTimeANDROID(dis, sup, i * 1000000000L / fps);
            if (!EGL14.eglSwapBuffers(dis, sup)) throw new IOException("egl cambio");
            saca(false);
            va = .06f + .92f * (i + 1) / n;
            if (System.currentTimeMillis() - dicho > 700) { dicho = System.currentTimeMillis(); Logro.aviso(c, va > .88f ? "Ya casi termina tu video" : "Haciendo tu video", Math.round(va * 100) + "%", Math.round(va * 100)); }
        }
        saca(true);
    }

    /** La portada: una foto en Imagenes/Skycloude. */
    private static boolean portada(Context c, String v) {
        if (!v.startsWith("data:image/jpeg;base64,") || v.length() > 9000000) return false;
        try {
            byte[] b = Base64.decode(v.substring(23), Base64.DEFAULT);
            String nombre = "Skycloude portada " + new java.text.SimpleDateFormat("yyyy-MM-dd HH.mm.ss", java.util.Locale.US).format(new java.util.Date()) + ".jpg";
            ContentValues q = new ContentValues();
            q.put("_display_name", nombre);
            q.put("mime_type", "image/jpeg");
            if (Build.VERSION.SDK_INT >= 29) {
                q.put("relative_path", "Pictures/Skycloude");
                Uri u = c.getContentResolver().insert(android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI, q);
                OutputStream s = c.getContentResolver().openOutputStream(u);
                try { s.write(b); } finally { s.close(); }
                return true;
            }
            File d = new File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES), "Skycloude");
            d.mkdirs();
            File f = new File(d, nombre);
            FileOutputStream s = new FileOutputStream(f);
            try { s.write(b); } finally { s.close(); }
            MediaScannerConnection.scanFile(c, new String[] { f.getPath() }, null, null);
            return true;
        } catch (Exception e) { return false; }
    }

    private static File casa(Context c) { return new File(c.getCacheDir(), "taller"); }

    // ---------- lo que pide la pantalla
    static JSONObject pide(Context c, String k, String v) throws JSONException {
        JSONObject r = new JSONObject();
        Taller t = uno;
        if (k.equals("como")) return t == null ? r.put("mal", "Ese video ya no está. Hazlo otra vez.") : r.put("va", t.va).put("mal", t.mal).put("listo", t.listo);
        if (k.equals("tira")) return t == null ? r.put("ok", false).put("t", "Ese video ya no está. Hazlo otra vez.") : t.mal.isEmpty() ? t.recibe(v) : r.put("ok", false).put("t", t.mal);
        if (k.equals("portada")) return r.put("ok", portada(c, v));
        if (k.equals("comparte") || k.equals("mira")) {
            if (hecho == null) return r.put("ok", false);
            if (v.matches("com\\.google\\.android\\.youtube|com\\.zhiliaoapp\\.musically")) for (String p : v.startsWith("com.z") ? new String[] { v, "com.ss.android.ugc.trill" } : new String[] { v })
                try { c.startActivity(manda().setPackage(p).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); return r.put("ok", true); } catch (RuntimeException e) { }
            try { c.startActivity(abre(k.equals("mira")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); } catch (RuntimeException e) { return r.put("ok", false); }
            return r.put("ok", true);
        }
        if (t != null && !t.listo && t.mal.isEmpty()) return r.put("ok", false).put("t", "Ya estoy haciendo otro video. Espera a que termine.");
        File d = casa(c);
        if (k.equals("nuevo")) {
            if (c instanceof android.app.Activity) {
                android.app.Activity a = (android.app.Activity) c;
                if (Build.VERSION.SDK_INT >= 33 && c.getApplicationInfo().targetSdkVersion >= 33 && c.checkSelfPermission("android.permission.POST_NOTIFICATIONS") != 0) a.requestPermissions(new String[] { "android.permission.POST_NOTIFICATIONS" }, 23);
                if (Build.VERSION.SDK_INT < 29 && c.checkSelfPermission("android.permission.WRITE_EXTERNAL_STORAGE") != 0) { a.requestPermissions(new String[] { "android.permission.WRITE_EXTERNAL_STORAGE" }, 22); return r.put("ok", false).put("t", "Dame permiso para guardar en tu galería y toca Guardar otra vez."); }
            }
            File[] l = d.listFiles();
            if (l != null) for (File f : l) f.delete();
            d.mkdirs();
            uno = null;
            return r.put("ok", d.isDirectory());
        }
        if (k.equals("sonido")) {
            File f = new File(d, "voces.wav");
            try {
                FileOutputStream s = new FileOutputStream(f);
                try { s.write(Base64.decode(v, Base64.DEFAULT)); } finally { s.close(); }
                return r.put("ok", true).put("id", Fotos.recuerda(Uri.fromFile(f)));
            } catch (IOException e) { return r.put("ok", false).put("t", "No hay espacio en el teléfono."); } catch (IllegalArgumentException e) { return r.put("ok", false); }
        }
        if (k.matches("foto\\d{1,2}|calca\\d")) {
            int i = v.indexOf(",");
            try {
                FileOutputStream s = new FileOutputStream(new File(d, k));
                try { s.write(Base64.decode(v.substring(i + 1), Base64.DEFAULT)); } finally { s.close(); }
                return r.put("ok", i > 0);
            } catch (IOException e) { return r.put("ok", false).put("t", "No hay espacio en el teléfono."); } catch (IllegalArgumentException e) { return r.put("ok", false); }
        }
        if (!k.equals("haz")) return r.put("ok", false);
        uno = new Taller(c, new JSONObject(v));
        Thread h = new Thread(uno, "taller");
        h.setPriority(Thread.NORM_PRIORITY + 1);
        h.start();
        return r.put("ok", true);
    }

    static Intent abre(boolean mira) {
        if (mira) return new Intent(Intent.ACTION_VIEW).setDataAndType(hecho, "video/mp4").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        return Intent.createChooser(manda(), "Skycloude");
    }

    private static Intent manda() {
        Intent i = new Intent(Intent.ACTION_SEND).setType("video/mp4").putExtra(Intent.EXTRA_STREAM, hecho).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        i.setClipData(android.content.ClipData.newRawUri("", hecho));
        return i;
    }

    @Override public void run() {
        File f = new File(casa, "edit.mp4");
        long ya = 0;
        Logro.aviso(c, "Haciendo tu video", "0%", 0);
        try {
            w = g.getInt("w"); h = g.getInt("h"); fps = g.getInt("fps"); n = g.getInt("n");
            if (w < 64 || h < 64 || w > 1920 || h > 1920 || w % 2 + h % 2 != 0 || n < 1 || n > 60 * 130 || fps < 10 || fps > 60) throw new IOException("medidas");
            byte[] b = tira ? new byte[0] : Base64.decode(g.getString("cuadros"), Base64.DEFAULT);
            if (!tira && b.length != n * K * 4) throw new IOException("cuadros");
            cuadros = ByteBuffer.wrap(b).order(ByteOrder.LITTLE_ENDIAN).asFloatBuffer();
            JSONObject s = g.optJSONObject("cancion");
            if (s != null) try { audio(Fotos.de(s.optString("id")), s.getDouble("ini"), (double) n / fps, s.optDouble("vel", 1)); } catch (Exception e) { audio.clear(); audioF = null; android.util.Log.w("Taller", "sin sonido", e); if (g.optBoolean("estricto")) throw e; }
            va = .06f;
            boolean bien = false;
            for (int lado = 0; lado < 3 && !bien; lado++) { // si el telefono no puede con ese tamano, se intenta mas chico
                if (lado > 0) { w = Math.round(w * .667f / 2) * 2; h = Math.round(h * .667f / 2) * 2; }
                try { prende(f); bien = true; } catch (Exception e) { apaga(); if (lado == 2) throw e; }
            }
            if (tira) calca(); else dibuja();
            va = .985f;
            apaga();
            hecho = guarda(f);
            va = 1;
            listo = true;
            Logro.listo(c, "¡Video terminado!", audioF == null && s != null ? "Quedó sin sonido: no pude leer la canción." : "Está en tu galería. Toca para verlo.", cara);
        } catch (Throwable e) {
            android.util.Log.w("Taller", "no se pudo", e);
            apaga();
            mal = e instanceof OutOfMemoryError ? "Al teléfono le faltó memoria. Prueba con 720p y menos clips." : String.valueOf(e.getMessage()).contains("ENOSPC") ? "No hay espacio en el teléfono." : "No pude hacer el video en este teléfono. Prueba con 720p.";
            if (PRUEBAS) mal += " " + e;
            Logro.aviso(c, "No pude hacer tu video", mal, -2);
        } finally { f.delete(); hilo.quit(); }
    }

    static boolean PRUEBAS;

    // ---------- la cancion: se saca el pedazo, se acelera o se frena y se vuelve a guardar
    private void audio(Uri u, double ini, double dura, double vel) throws Exception {
        if (u == null) throw new IOException("cancion");
        vel = Math.max(.5, Math.min(2, vel));
        MediaExtractor x = new MediaExtractor();
        MediaCodec d = null;
        short[] pcm = null;
        int sr = 44100, ch = 2, lleva = 0;
        try {
            x.setDataSource(c, u, null);
            MediaFormat f = pista(x, "audio/");
            if (f == null) throw new IOException("sin pista");
            sr = f.getInteger(MediaFormat.KEY_SAMPLE_RATE); ch = f.getInteger(MediaFormat.KEY_CHANNEL_COUNT);
            x.seekTo((long) (ini * 1e6), MediaExtractor.SEEK_TO_PREVIOUS_SYNC);
            d = MediaCodec.createDecoderByType(f.getString(MediaFormat.KEY_MIME));
            d.configure(f, null, null, 0);
            d.start();
            MediaCodec.BufferInfo q = new MediaCodec.BufferInfo();
            boolean dentro = false;
            long quieto = System.currentTimeMillis();
            for (boolean fin = false; !fin; ) {
                if (System.currentTimeMillis() - quieto > 8000) throw new IOException("atorado");
                if (!dentro) {
                    int i = d.dequeueInputBuffer(5000);
                    if (i >= 0) {
                        int t = x.readSampleData(d.getInputBuffer(i), 0);
                        if (t < 0) { d.queueInputBuffer(i, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM); dentro = true; }
                        else { d.queueInputBuffer(i, 0, t, x.getSampleTime(), 0); x.advance(); }
                    }
                }
                int o = d.dequeueOutputBuffer(q, 5000);
                if (o == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) { MediaFormat m = d.getOutputFormat(); sr = m.getInteger(MediaFormat.KEY_SAMPLE_RATE); ch = m.getInteger(MediaFormat.KEY_CHANNEL_COUNT); }
                if (o < 0) continue;
                quieto = System.currentTimeMillis();
                if (pcm == null) pcm = new short[(int) Math.ceil(dura * vel * sr + sr) * ch];
                ShortBuffer s = d.getOutputBuffer(o).order(ByteOrder.nativeOrder()).asShortBuffer();
                s.limit(q.size / 2);
                int sobra = (int) Math.max(0, Math.round((ini * 1e6 - q.presentationTimeUs) / 1e6 * sr)) * ch; // lo de antes del punto elegido
                if (lleva == 0 && sobra > 0) s.position(Math.min(s.limit(), sobra));
                int t = Math.min(s.remaining(), pcm.length - lleva);
                s.get(pcm, lleva, t);
                lleva += t;
                d.releaseOutputBuffer(o, false);
                fin = (q.flags & MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0 || lleva >= pcm.length;
            }
        } finally { x.release(); if (d != null) { try { d.stop(); } catch (RuntimeException e) { } d.release(); } }
        if (pcm == null || lleva < sr / 4) throw new IOException("vacia");
        int sal = Math.min(ch, 2), total = (int) (dura * sr), hay = lleva / ch;
        MediaFormat f = MediaFormat.createAudioFormat("audio/mp4a-latm", sr, sal);
        f.setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC);
        f.setInteger(MediaFormat.KEY_BIT_RATE, 96000 * sal);
        f.setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, 16384);
        MediaCodec e = MediaCodec.createEncoderByType("audio/mp4a-latm");
        try {
            e.configure(f, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE);
            e.start();
            MediaCodec.BufferInfo q = new MediaCodec.BufferInfo();
            boolean dentro = false;
            long quieto = System.currentTimeMillis();
            for (int i = 0; ; ) {
                if (System.currentTimeMillis() - quieto > 8000) throw new IOException("atorado");
                if (!dentro) {
                    int k = e.dequeueInputBuffer(5000);
                    if (k >= 0) {
                        ByteBuffer b = e.getInputBuffer(k);
                        b.clear();
                        ShortBuffer s = b.order(ByteOrder.nativeOrder()).asShortBuffer();
                        int cabe = Math.min(Math.min(1024, s.capacity() / sal), total - i);
                        for (int j = 0; j < cabe; j++) {
                            double p = (i + j + sr * .025) * vel; // leer mas rapido tambien sube el tono: asi suenan los edits acelerados. El AAC sale un pelito tarde y aqui se compensa
                            int z = (int) p;
                            float r = (float) (p - z), vol = Math.min(1, Math.min((i + j) / (sr * .012f), (total - i - j) / (sr * .35f)));
                            for (int a = 0; a < sal; a++) {
                                float m = z + 1 < hay ? pcm[z * ch + a] * (1 - r) + pcm[(z + 1) * ch + a] * r : 0;
                                s.put((short) Math.max(-32768, Math.min(32767, Math.round(m * vol))));
                            }
                        }
                        dentro = i + cabe >= total;
                        e.queueInputBuffer(k, 0, cabe * sal * 2, i * 1000000L / sr, dentro ? MediaCodec.BUFFER_FLAG_END_OF_STREAM : 0);
                        i += cabe;
                    }
                }
                int o = e.dequeueOutputBuffer(q, 5000);
                if (o == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) audioF = e.getOutputFormat();
                if (o < 0) continue;
                quieto = System.currentTimeMillis();
                if (q.size > 0 && (q.flags & MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0) {
                    ByteBuffer b = e.getOutputBuffer(o);
                    byte[] y = new byte[q.size];
                    b.position(q.offset);
                    b.get(y);
                    audio.add(y);
                    audioT.add(Math.max(q.presentationTimeUs, audioT.isEmpty() ? 0 : audioT.get(audioT.size() - 1) + 1));
                }
                e.releaseOutputBuffer(o, false);
                if ((q.flags & MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) break;
            }
        } finally { try { e.stop(); } catch (RuntimeException z) { } e.release(); }
    }

    private static MediaFormat pista(MediaExtractor x, String tipo) {
        for (int i = 0; i < x.getTrackCount(); i++) if (String.valueOf(x.getTrackFormat(i).getString(MediaFormat.KEY_MIME)).startsWith(tipo)) { x.selectTrack(i); return x.getTrackFormat(i); }
        return null;
    }

    // ---------- el que guarda los cuadros, y donde se dibujan
    private void prende(File f) throws Exception {
        MediaFormat m = MediaFormat.createVideoFormat("video/avc", w, h);
        m.setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface);
        m.setInteger(MediaFormat.KEY_BIT_RATE, (int) Math.min(18e6, Math.max(3e6, w * h * fps * .27)));
        m.setInteger(MediaFormat.KEY_FRAME_RATE, fps);
        m.setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1);
        enc = MediaCodec.createEncoderByType("video/avc");
        enc.configure(m, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE);
        Surface s = enc.createInputSurface();
        dis = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY);
        int[] v = new int[2], cuantas = new int[1];
        if (!EGL14.eglInitialize(dis, v, 0, v, 1)) throw new IOException("egl");
        EGLConfig[] l = new EGLConfig[1];
        EGL14.eglChooseConfig(dis, new int[] { EGL14.EGL_RED_SIZE, 8, EGL14.EGL_GREEN_SIZE, 8, EGL14.EGL_BLUE_SIZE, 8, EGL14.EGL_ALPHA_SIZE, 8, EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT, 0x3142, 1, EGL14.EGL_NONE }, 0, l, 0, 1, cuantas, 0);
        if (cuantas[0] < 1) throw new IOException("egl config");
        con = EGL14.eglCreateContext(dis, l[0], EGL14.EGL_NO_CONTEXT, new int[] { EGL14.EGL_CONTEXT_CLIENT_VERSION, 2, EGL14.EGL_NONE }, 0);
        sup = EGL14.eglCreateWindowSurface(dis, l[0], s, new int[] { EGL14.EGL_NONE }, 0);
        if (sup == null || sup == EGL14.EGL_NO_SURFACE || !EGL14.eglMakeCurrent(dis, sup, sup, con)) throw new IOException("egl superficie");
        mux = new MediaMuxer(f.getPath(), MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4);
        enc.start();
    }

    private void apaga() {
        if (dis != null) {
            EGL14.eglMakeCurrent(dis, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT);
            if (sup != null) EGL14.eglDestroySurface(dis, sup);
            if (con != null) EGL14.eglDestroyContext(dis, con);
            EGL14.eglTerminate(dis);
            dis = null; sup = null; con = null;
        }
        if (enc != null) { try { enc.stop(); } catch (RuntimeException e) { } enc.release(); enc = null; }
        if (mux != null) { try { if (pv >= 0) mux.stop(); } catch (RuntimeException e) { } try { mux.release(); } catch (RuntimeException e) { } mux = null; }
        pv = pa = -1;
        deAudio = 0;
    }

    /** Pasa al archivo lo que ya esta comprimido, con el sonido intercalado. */
    private void saca(boolean fin) throws IOException {
        if (fin) enc.signalEndOfInputStream();
        long tope = System.currentTimeMillis() + 15000;
        while (true) {
            int i = enc.dequeueOutputBuffer(bi, fin ? 10000 : 0);
            if (i == MediaCodec.INFO_TRY_AGAIN_LATER) { if (!fin) return; if (System.currentTimeMillis() > tope) throw new IOException("no termina"); continue; }
            if (i == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) { pv = mux.addTrack(enc.getOutputFormat()); if (audioF != null) pa = mux.addTrack(audioF); mux.start(); continue; }
            if (i < 0) continue;
            if (bi.size > 0 && (bi.flags & MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0) { sonido(bi.presentationTimeUs); mux.writeSampleData(pv, enc.getOutputBuffer(i), bi); }
            boolean ultimo = (bi.flags & MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0;
            enc.releaseOutputBuffer(i, false);
            if (ultimo) { sonido(Long.MAX_VALUE); return; }
        }
    }

    private void sonido(long hasta) {
        MediaCodec.BufferInfo q = new MediaCodec.BufferInfo();
        for (; pa >= 0 && deAudio < audio.size() && audioT.get(deAudio) <= hasta; deAudio++) { byte[] b = audio.get(deAudio); q.set(0, b.length, audioT.get(deAudio), MediaCodec.BUFFER_FLAG_KEY_FRAME); mux.writeSampleData(pa, ByteBuffer.wrap(b), q); }
    }

    // ---------- dibujar
    private final class Pincel {
        final int p, s, ant, txt, m, asp;
        final int[] u = new int[5];

        Pincel(String vert, String frag, boolean video) throws IOException {
            p = GLES20.glCreateProgram();
            GLES20.glAttachShader(p, sombra(GLES20.GL_VERTEX_SHADER, vert));
            GLES20.glAttachShader(p, sombra(GLES20.GL_FRAGMENT_SHADER, (video ? "#extension GL_OES_EGL_image_external : require\n" : "") + frag.replace("FUENTE", video ? "samplerExternalOES" : "sampler2D")));
            GLES20.glBindAttribLocation(p, 0, "p");
            GLES20.glLinkProgram(p);
            int[] r = new int[1];
            GLES20.glGetProgramiv(p, GLES20.GL_LINK_STATUS, r, 0);
            if (r[0] == 0) throw new IOException("programa " + GLES20.glGetProgramInfoLog(p));
            s = GLES20.glGetUniformLocation(p, "s"); ant = GLES20.glGetUniformLocation(p, "ant"); txt = GLES20.glGetUniformLocation(p, "txt"); m = GLES20.glGetUniformLocation(p, "m"); asp = GLES20.glGetUniformLocation(p, "asp");
            for (int i = 0; i < 5; i++) u[i] = GLES20.glGetUniformLocation(p, "abcde".substring(i, i + 1));
        }

        private int sombra(int t, String x) throws IOException {
            int o = GLES20.glCreateShader(t);
            GLES20.glShaderSource(o, x);
            GLES20.glCompileShader(o);
            int[] r = new int[1];
            GLES20.glGetShaderiv(o, GLES20.GL_COMPILE_STATUS, r, 0);
            if (r[0] == 0) throw new IOException("sombra " + GLES20.glGetShaderInfoLog(o));
            return o;
        }
    }

    private static int textura(int tipo) {
        int[] t = new int[1];
        GLES20.glGenTextures(1, t, 0);
        GLES20.glBindTexture(tipo, t[0]);
        GLES20.glTexParameteri(tipo, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR);
        GLES20.glTexParameteri(tipo, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR);
        GLES20.glTexParameteri(tipo, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE);
        GLES20.glTexParameteri(tipo, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE);
        return t[0];
    }

    /** Una imagen guardada como textura, de cabeza como la quiere OpenGL. */
    private int imagen(String k) throws IOException {
        Bitmap b = BitmapFactory.decodeFile(new File(casa, k).getPath());
        if (b == null) throw new IOException("imagen " + k);
        Matrix m = new Matrix();
        m.setScale(1, -1);
        Bitmap v = Bitmap.createBitmap(b, 0, 0, b.getWidth(), b.getHeight(), m, false);
        int t = textura(GLES20.GL_TEXTURE_2D);
        GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, v, 0);
        if (v != b) v.recycle();
        b.recycle();
        return t;
    }

    private void dibuja() throws Exception {
        String vert = g.getString("vert"), frag = g.getString("frag");
        Pincel deFoto = new Pincel(vert, frag, false), deVideo = null;
        FloatBuffer cuadro = ByteBuffer.allocateDirect(32).order(ByteOrder.nativeOrder()).asFloatBuffer();
        cuadro.put(new float[] { -1, -1, 1, -1, -1, 1, 1, 1 }).position(0);
        JSONArray fu = g.getJSONArray("fuentes");
        int[] fotos = new int[fu.length()];
        int ant = textura(GLES20.GL_TEXTURE_2D), nada = textura(GLES20.GL_TEXTURE_2D), calcas = g.optInt("calcas");
        GLES20.glTexImage2D(GLES20.GL_TEXTURE_2D, 0, GLES20.GL_RGBA, 1, 1, 0, GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, ByteBuffer.allocateDirect(4));
        int[] tx = new int[Math.max(1, calcas)];
        tx[0] = nada;
        for (int i = 0; i < calcas; i++) tx[i] = imagen("calca" + i);
        float[] q = new float[K], id = { 1, 0, 0, 0, 0, 1, 0, 0, 0, 0, 1, 0, 0, 0, 0, 1 };
        List<Lector> abiertos = new ArrayList<Lector>();
        hilo.start();
        GLES20.glViewport(0, 0, w, h);
        long dicho = 0;
        int corte = -1;
        try {
            for (int i = 0; i < n; i++) {
                cuadros.position(i * K);
                cuadros.get(q);
                int f = Math.round(q[0]);
                boolean video = f >= 0 && fu.getJSONObject(f).optBoolean("vid");
                float[] m = id;
                int tex = 0, tipo = GLES20.GL_TEXTURE_2D;
                if (video) {
                    if (deVideo == null) deVideo = new Pincel(vert, frag, true);
                    Lector l = null;
                    for (Lector x : abiertos) if (x.cual == f) l = x;
                    if (l == null) { while (abiertos.size() >= 2) abiertos.remove(0).cierra(); l = new Lector(f, Fotos.de(fu.getJSONObject(f).optString("id"))); }
                    else abiertos.remove(l);
                    abiertos.add(l);
                    l.ve((long) (q[1] * 1e6));
                    m = l.m; tex = l.tex; tipo = GLES11Ext.GL_TEXTURE_EXTERNAL_OES;
                } else if (f >= 0) { if (fotos[f] == 0) fotos[f] = imagen("foto" + fu.getJSONObject(f).getInt("foto")); tex = fotos[f]; }
                else tex = nada;
                Pincel z = video ? deVideo : deFoto;
                GLES20.glUseProgram(z.p);
                GLES20.glActiveTexture(GLES20.GL_TEXTURE1); GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, ant);
                GLES20.glActiveTexture(GLES20.GL_TEXTURE2); GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, tx[Math.max(0, Math.min(tx.length - 1, Math.round(q[3])))]);
                GLES20.glActiveTexture(GLES20.GL_TEXTURE0); GLES20.glBindTexture(tipo, tex);
                GLES20.glUniform1i(z.s, 0); GLES20.glUniform1i(z.ant, 1); GLES20.glUniform1i(z.txt, 2);
                GLES20.glUniformMatrix4fv(z.m, 1, false, m, 0);
                GLES20.glUniform1f(z.asp, (float) w / h);
                for (int j = 0; j < 5; j++) GLES20.glUniform4f(z.u[j], q[4 + j * 4], q[5 + j * 4], q[6 + j * 4], q[7 + j * 4]);
                GLES20.glEnableVertexAttribArray(0);
                GLES20.glVertexAttribPointer(0, 2, GLES20.GL_FLOAT, false, 0, cuadro);
                GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4);
                if (q[2] > .5f) { GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, ant); GLES20.glCopyTexImage2D(GLES20.GL_TEXTURE_2D, 0, GLES20.GL_RGB, 0, 0, w, h, 0); } // el cuadro que se va a desvanecer sobre la toma que sigue
                if (i == n / 3) cara();
                int e = GLES20.glGetError();
                if (e != 0) throw new IOException("gl " + e + " cuadro " + i);
                EGLExt.eglPresentationTimeANDROID(dis, sup, i * 1000000000L / fps);
                if (!EGL14.eglSwapBuffers(dis, sup)) throw new IOException("egl cambio");
                saca(false);
                va = .06f + .92f * (i + 1) / n;
                if (System.currentTimeMillis() - dicho > 700) { dicho = System.currentTimeMillis(); Logro.aviso(c, va > .88f ? "Ya casi termina tu video" : "Haciendo tu video", Math.round(va * 100) + "%", Math.round(va * 100)); }
            }
            saca(true);
        } finally { for (Lector l : abiertos) l.cierra(); }
    }

    /** Una foto chiquita del video, para la notificacion. */
    private void cara() {
        try {
            ByteBuffer b = ByteBuffer.allocateDirect(w * h * 4).order(ByteOrder.LITTLE_ENDIAN);
            GLES20.glReadPixels(0, 0, w, h, GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, b);
            Bitmap m = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
            m.copyPixelsFromBuffer(b);
            Matrix t = new Matrix();
            float k = 360f / Math.max(w, h);
            t.setScale(k, -k);
            cara = Bitmap.createBitmap(m, 0, 0, w, h, t, true);
            m.recycle();
        } catch (Throwable e) { cara = null; }
    }

    /** Abre un video y le pide el cuadro de un instante. */
    private final class Lector implements SurfaceTexture.OnFrameAvailableListener {
        final int cual, tex;
        final float[] m = new float[16];
        private final MediaExtractor x = new MediaExtractor();
        private final SurfaceTexture st;
        private final Surface s;
        private MediaCodec d;
        private final MediaCodec.BufferInfo q = new MediaCodec.BufferInfo();
        private long puesto = -1;
        private boolean dentro, hay;

        Lector(int cual, Uri u) throws Exception {
            this.cual = cual;
            tex = textura(GLES11Ext.GL_TEXTURE_EXTERNAL_OES);
            st = new SurfaceTexture(tex);
            st.setOnFrameAvailableListener(this, new Handler(hilo.getLooper()));
            s = new Surface(st);
            if (u == null) throw new IOException("video");
            x.setDataSource(c, u, null);
            MediaFormat f = pista(x, "video/");
            if (f == null) throw new IOException("sin video");
            d = MediaCodec.createDecoderByType(f.getString(MediaFormat.KEY_MIME));
            d.configure(f, s, null, 0);
            d.start();
        }

        @Override public void onFrameAvailable(SurfaceTexture t) { synchronized (this) { hay = true; notifyAll(); } }

        void ve(long us) throws Exception {
            if (puesto >= 0 && us >= puesto - 1000 && us < puesto + 12000) return;
            if (puesto < 0 && us > 200000 || puesto >= 0 && (us < puesto - 1000 || us > puesto + 1500000)) {
                x.seekTo(Math.max(0, us), MediaExtractor.SEEK_TO_PREVIOUS_SYNC);
                d.flush();
                dentro = false;
            }
            long tope = System.currentTimeMillis() + 6000;
            while (true) {
                if (System.currentTimeMillis() > tope) throw new IOException("video atorado");
                if (!dentro) {
                    int i = d.dequeueInputBuffer(0);
                    if (i >= 0) {
                        int t = x.readSampleData(d.getInputBuffer(i), 0);
                        if (t < 0) { d.queueInputBuffer(i, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM); dentro = true; }
                        else { d.queueInputBuffer(i, 0, t, x.getSampleTime(), 0); x.advance(); }
                    }
                }
                int o = d.dequeueOutputBuffer(q, 4000);
                if (o < 0) continue;
                boolean ultimo = (q.flags & MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0, este = q.size > 0 && q.presentationTimeUs >= us - 12000;
                hay = false;
                d.releaseOutputBuffer(o, este || ultimo && q.size > 0);
                if (este || ultimo && q.size > 0) {
                    synchronized (this) { for (long t = System.currentTimeMillis() + 2500; !hay; ) { long r = t - System.currentTimeMillis(); if (r <= 0) throw new IOException("cuadro perdido"); wait(r); } }
                    st.updateTexImage();
                    st.getTransformMatrix(m);
                    puesto = q.presentationTimeUs;
                    return;
                }
                if (ultimo) { if (puesto < 0) throw new IOException("video vacio"); puesto = us; return; } // se acabo: se queda el ultimo cuadro
            }
        }

        void cierra() {
            try { d.stop(); } catch (RuntimeException e) { }
            d.release();
            x.release();
            s.release();
            st.release();
            GLES20.glDeleteTextures(1, new int[] { tex }, 0);
        }
    }

    // ---------- a la galeria
    private Uri guarda(File f) throws IOException {
        String n = "Skycloude-" + new java.text.SimpleDateFormat("yyyyMMdd-HHmmss", java.util.Locale.US).format(new java.util.Date()) + ".mp4";
        if (Build.VERSION.SDK_INT >= 29) {
            ContentValues v = new ContentValues();
            v.put("_display_name", n);
            v.put("mime_type", "video/mp4");
            v.put("relative_path", "Movies/Skycloude");
            v.put("is_pending", 1);
            Uri u = c.getContentResolver().insert(Uri.parse("content://media/external_primary/video/media"), v);
            if (u == null) throw new IOException("galeria");
            copia(f, c.getContentResolver().openOutputStream(u));
            v = new ContentValues();
            v.put("is_pending", 0);
            c.getContentResolver().update(u, v, null, null);
            return u;
        }
        File d = new File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES), "Skycloude"), q = new File(d, n);
        d.mkdirs();
        copia(f, new FileOutputStream(q));
        final Uri[] r = new Uri[1];
        final Object t = new Object();
        MediaScannerConnection.scanFile(c, new String[] { q.getPath() }, new String[] { "video/mp4" }, new MediaScannerConnection.OnScanCompletedListener() { @Override public void onScanCompleted(String p, Uri u) { synchronized (t) { r[0] = u; t.notifyAll(); } } });
        synchronized (t) { try { if (r[0] == null) t.wait(8000); } catch (InterruptedException e) { } }
        return r[0];
    }

    private static void copia(File f, OutputStream o) throws IOException {
        if (o == null) throw new IOException("galeria");
        InputStream i = new FileInputStream(f);
        try { byte[] b = new byte[65536]; for (int k; (k = i.read(b)) > 0; ) o.write(b, 0, k); } finally { i.close(); o.close(); }
    }
}
