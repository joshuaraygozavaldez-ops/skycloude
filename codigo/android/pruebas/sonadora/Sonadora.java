package mx.skycloude.sonadora;

import android.app.Activity;
import android.graphics.Bitmap;
import android.media.MediaMetadata;
import android.media.session.MediaSession;
import android.media.session.PlaybackState;
import android.os.Bundle;

/** Una app de musica de mentira para las pruebas: dice que suena una cancion, con su portada, y obedece los botones. No suena nada. */
public class Sonadora extends Activity {
    private static final String[][] LISTA = {{"Hasta la Raíz", "Natalia Lafourcade"}, {"Bohemian Rhapsody", "Queen"}};
    private MediaSession s;
    private int cual;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        s = new MediaSession(this, "prueba");
        s.setFlags(MediaSession.FLAG_HANDLES_MEDIA_BUTTONS | MediaSession.FLAG_HANDLES_TRANSPORT_CONTROLS);
        s.setCallback(new MediaSession.Callback() {
            @Override public void onPlay() { estado(PlaybackState.STATE_PLAYING, 40000); }
            @Override public void onPause() { estado(PlaybackState.STATE_PAUSED, 40000); }
            @Override public void onSkipToNext() { cual = 1; pon(); }
            @Override public void onSkipToPrevious() { cual = 0; pon(); }
        });
        pon();
        s.setActive(true);
        moveTaskToBack(true);
    }

    private void pon() {
        Bitmap b = Bitmap.createBitmap(400, 400, Bitmap.Config.ARGB_8888);
        b.eraseColor(cual == 0 ? 0xFF00FF00 : 0xFFFF0000);
        s.setMetadata(new MediaMetadata.Builder().putString(MediaMetadata.METADATA_KEY_TITLE, LISTA[cual][0]).putString(MediaMetadata.METADATA_KEY_ARTIST, LISTA[cual][1]).putLong(MediaMetadata.METADATA_KEY_DURATION, 221000).putBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART, b).build());
        estado(PlaybackState.STATE_PLAYING, 40000);
    }

    private void estado(int e, long pos) { s.setPlaybackState(new PlaybackState.Builder().setState(e, pos, 1f).setActions(PlaybackState.ACTION_PLAY | PlaybackState.ACTION_PAUSE | PlaybackState.ACTION_SKIP_TO_NEXT | PlaybackState.ACTION_SKIP_TO_PREVIOUS).build()); }
}
