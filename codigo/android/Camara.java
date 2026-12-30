package mx.vuelo.tres;

import android.app.Activity;
import android.content.Context;
import android.util.Base64;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import org.json.JSONException;
import org.json.JSONObject;

/** Guarda en el telefono las fotos de la Camara 3D. No salen de aqui. Creado por JOSHUARAY432 (@djjshf46) */
final class Camara {
    private Camara() {}

    static boolean permiso(Context c) { return c.checkCallingOrSelfPermission("android.permission.CAMERA") == 0; }

    private static File casa(Context c) { return new File(c.getFilesDir(), "camara"); }

    static JSONObject pide(Context c, String k, String v) throws JSONException {
        JSONObject r = new JSONObject();
        if (k.equals("permiso")) { if (!permiso(c) && c instanceof Activity) ((Activity) c).requestPermissions(new String[] { "android.permission.CAMERA" }, 23); return r.put("ok", permiso(c)); }
        if (k.equals("como")) return r.put("ok", permiso(c));
        File d = casa(c);
        if (k.equals("borra")) { File[] l = d.listFiles(); if (l != null) for (File f : l) f.delete(); return r.put("ok", true); }
        if (!k.matches("datos|foto\\d{1,2}")) return r.put("ok", false);
        File f = new File(d, k);
        try {
            if (v.isEmpty()) {
                if (!f.isFile() || f.length() > 4000000) return r.put("ok", false);
                FileInputStream e = new FileInputStream(f);
                try { ByteArrayOutputStream o = new ByteArrayOutputStream(); byte[] b = new byte[16384]; for (int n; (n = e.read(b)) > 0; ) o.write(b, 0, n); return r.put("ok", true).put("dato", k.equals("datos") ? o.toString("UTF-8") : "data:image/jpeg;base64," + Base64.encodeToString(o.toByteArray(), Base64.NO_WRAP)); } finally { e.close(); }
            }
            d.mkdirs();
            FileOutputStream s = new FileOutputStream(f);
            try { s.write(k.equals("datos") ? v.getBytes("UTF-8") : Base64.decode(v.substring(v.indexOf(',') + 1), Base64.DEFAULT)); } finally { s.close(); }
            return r.put("ok", true);
        } catch (IOException e) { return r.put("ok", false).put("t", "No hay espacio en el teléfono."); } catch (IllegalArgumentException e) { return r.put("ok", false); }
    }
}
