package android.util;

/** Para las pruebas en la computadora: ahí Android no está. */
public class Base64 {
    public static final int DEFAULT = 0, NO_PADDING = 1, NO_WRAP = 2, URL_SAFE = 8;
    public static String encodeToString(byte[] b, int f) { java.util.Base64.Encoder e = (f & URL_SAFE) != 0 ? java.util.Base64.getUrlEncoder() : java.util.Base64.getEncoder(); return ((f & NO_PADDING) != 0 ? e.withoutPadding() : e).encodeToString(b); }
    public static byte[] encode(byte[] b, int f) { return encodeToString(b, f).getBytes(java.nio.charset.StandardCharsets.US_ASCII); }
    public static byte[] decode(String s, int f) { return ((f & URL_SAFE) != 0 ? java.util.Base64.getUrlDecoder() : java.util.Base64.getMimeDecoder()).decode(s); }
    public static byte[] decode(byte[] s, int f) { return decode(new String(s, java.nio.charset.StandardCharsets.US_ASCII), f); }
}
