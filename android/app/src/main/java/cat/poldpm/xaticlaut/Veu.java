package cat.poldpm.xaticlaut;

import android.content.Context;
import android.media.AudioAttributes;
import android.media.AudioFocusRequest;
import android.media.AudioManager;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** La veu de XatiClaut: en català si el mòbil la té, i baixant la música mentre parla. */
final class Veu implements Parlador, TextToSpeech.OnInitListener {
    private static final AudioAttributes ATRIBUTS = new AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ASSISTANT)
            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
            .build();

    private final TextToSpeech tts;
    private final AudioManager am;
    private final AudioFocusRequest focus;
    private final List<String> pendents = new ArrayList<>();
    private boolean llest;
    private boolean catala;
    private int n;
    private final Runnable llesta;

    Veu(Context c) {
        this(c, null);
    }

    /** «llesta» s'executa quan el motor de veu ja sap si té el català. */
    Veu(Context c, Runnable llesta) {
        this.llesta = llesta;
        am = c.getSystemService(AudioManager.class);
        focus = new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
                .setAudioAttributes(ATRIBUTS)
                .build();
        tts = new TextToSpeech(c, this);
    }

    @Override public void onInit(int estat) {
        if (estat != TextToSpeech.SUCCESS) return;
        int r = tts.setLanguage(new Locale("ca", "ES"));
        catala = r != TextToSpeech.LANG_MISSING_DATA && r != TextToSpeech.LANG_NOT_SUPPORTED;
        tts.setAudioAttributes(ATRIBUTS);
        tts.setOnUtteranceProgressListener(new UtteranceProgressListener() {
            @Override public void onStart(String id) {}
            @Override public void onDone(String id) { if (!tts.isSpeaking()) am.abandonAudioFocusRequest(focus); }
            @Override public void onError(String id) { am.abandonAudioFocusRequest(focus); }
        });
        this.llest = true;
        for (String t : pendents) afegeix(t);
        pendents.clear();
        if (llesta != null) llesta.run();
    }

    boolean catala() {
        return catala;
    }

    @Override public void diu(String text) {
        parla(text, true);
    }

    @Override public void afegeix(String text) {
        parla(text, false);
    }

    private void parla(String text, boolean talla) {
        if (text == null || text.trim().isEmpty()) return;
        if (!llest) {
            pendents.add(text);
            return;
        }
        am.requestAudioFocus(focus);
        // Frase a frase: els textos llargs se senten millor i no passen del màxim del motor de veu.
        String[] trossos = text.split("(?<=[.!?…])\\s+|\\n+");
        boolean primer = talla;
        for (String t : trossos) {
            if (t.trim().isEmpty()) continue;
            String tros = t.length() > 3000 ? t.substring(0, 3000) : t;
            tts.speak(tros, primer ? TextToSpeech.QUEUE_FLUSH : TextToSpeech.QUEUE_ADD, null, "xc" + (n++));
            primer = false;
        }
    }

    @Override public void calla() {
        pendents.clear();
        if (llest) tts.stop();
        am.abandonAudioFocusRequest(focus);
    }

    @Override public void tanca() {
        calla();
        tts.shutdown();
    }
}
