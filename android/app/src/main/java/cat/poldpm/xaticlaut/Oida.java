package cat.poldpm.xaticlaut;

import android.Manifest;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.media.AudioAttributes;
import android.media.AudioFocusRequest;
import android.media.AudioFormat;
import android.media.AudioManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.ParcelFileDescriptor;
import android.speech.RecognitionListener;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;

import androidx.annotation.Nullable;
import androidx.car.app.CarContext;
import androidx.car.app.media.CarAudioRecord;
import androidx.car.app.versioning.CarAppApiLevels;

import java.io.IOException;
import java.io.OutputStream;
import java.util.ArrayList;

/**
 * L'oïda de XatiClaut. Al cotxe prova primer el micròfon del cotxe (Car App Library + reconeixement de Google
 * en català); si el mòbil no ho permet, escolta pel micròfon del mòbil. Al mòbil, sempre pel del mòbil.
 */
final class Oida implements Escoltador {
    static final String COTXE = "micro del cotxe";
    static final String MOBIL = "micro del mòbil";

    private final Context ctx;
    @Nullable private final CarContext cotxe;
    private final Prefs prefs;
    private final Handler h = new Handler(Looper.getMainLooper());
    private final AudioManager am;
    private SpeechRecognizer sr;
    private volatile boolean grava;
    private CarAudioRecord rec;
    private AudioFocusRequest focus;
    private ParcelFileDescriptor[] tub;

    Oida(Context ctx, @Nullable CarContext cotxe) {
        this.ctx = ctx;
        this.cotxe = cotxe;
        this.prefs = new Prefs(ctx);
        this.am = ctx.getSystemService(AudioManager.class);
    }

    @Override public void escolta(Resultat r) {
        atura();
        if (ctx.checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            r.error("Falta el permís del micròfon. Obre XatiClaut al mòbil, amb el cotxe aturat.");
            return;
        }
        if (!SpeechRecognizer.isRecognitionAvailable(ctx)) {
            r.error("Aquest mòbil no té el reconeixement de veu de Google.");
            return;
        }
        if (cotxe != null && Build.VERSION.SDK_INT >= 33 && !prefs.microCotxeFalla()
                && CotxeScreen.nivell(cotxe) >= CarAppApiLevels.LEVEL_5) {
            try {
                delCotxe(r);
                return;
            } catch (Throwable e) {
                anota("No he pogut obrir el micro del cotxe: " + e.getClass().getSimpleName() + " " + e.getMessage());
                prefs.microCotxeFalla(true);
                tancaCotxe();
            }
        }
        reconeix(intencio(), MOBIL, r, false);
    }

    private void delCotxe(Resultat r) throws IOException {
        rec = CarAudioRecord.create(cotxe);
        focus = new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_EXCLUSIVE)
                .setAudioAttributes(new AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ASSISTANT)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build())
                .setOnAudioFocusChangeListener(canvi -> {
                    if (canvi == AudioManager.AUDIOFOCUS_LOSS) grava = false;
                })
                .build();
        if (am.requestAudioFocus(focus) != AudioManager.AUDIOFOCUS_REQUEST_GRANTED) throw new IOException("sense focus d'àudio");
        tub = ParcelFileDescriptor.createPipe();
        final OutputStream sortida = new ParcelFileDescriptor.AutoCloseOutputStream(tub[1]);
        final CarAudioRecord gravadora = rec;
        gravadora.startRecording();
        grava = true;
        Thread fil = new Thread(() -> {
            byte[] b = new byte[CarAudioRecord.AUDIO_CONTENT_BUFFER_SIZE];
            long fi = System.currentTimeMillis() + 20000;
            try {
                while (grava && System.currentTimeMillis() < fi) {
                    int n = gravadora.read(b, 0, b.length);
                    if (n < 0) break;
                    if (n > 0) sortida.write(b, 0, n);
                }
            } catch (IOException ignored) {
                // El reconeixement ja ha acabat i ha tancat el tub.
            } finally {
                try { sortida.close(); } catch (IOException ignored) { }
                try { gravadora.stopRecording(); } catch (Throwable ignored) { }
            }
        }, "xc-micro-cotxe");
        fil.start();
        Intent i = intencio();
        i.putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE, tub[0]);
        i.putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE_CHANNEL_COUNT, 1);
        i.putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE_ENCODING, AudioFormat.ENCODING_PCM_16BIT);
        i.putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE_SAMPLING_RATE, 16000);
        reconeix(i, COTXE, r, true);
    }

    private Intent intencio() {
        Intent i = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
        i.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
        i.putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ca-ES");
        i.putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "ca-ES");
        i.putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1);
        i.putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, ctx.getPackageName());
        return i;
    }

    private void reconeix(Intent i, String via, Resultat r, boolean ambRecanvi) {
        sr = SpeechRecognizer.createSpeechRecognizer(ctx);
        final SpeechRecognizer aquest = sr;
        aquest.setRecognitionListener(new RecognitionListener() {
            private boolean fet;

            @Override public void onResults(Bundle b) {
                if (fet) return;
                fet = true;
                ArrayList<String> l = b == null ? null : b.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
                String t = l == null || l.isEmpty() ? "" : l.get(0).trim();
                acaba(aquest);
                if (t.isEmpty()) {
                    r.error("No t'he sentit.");
                } else {
                    anota("Bé: t'he sentit pel " + via + ".");
                    r.text(t, via);
                }
            }

            @Override public void onError(int e) {
                if (fet) return;
                fet = true;
                acaba(aquest);
                boolean silenci = e == SpeechRecognizer.ERROR_NO_MATCH || e == SpeechRecognizer.ERROR_SPEECH_TIMEOUT;
                anota("Error del " + via + ": " + nomError(e) + ".");
                if (ambRecanvi && !silenci) {
                    // El micro del cotxe no ha anat: des d'ara, pel del mòbil.
                    prefs.microCotxeFalla(true);
                    r.tornaHoADir();
                    h.post(() -> reconeix(intencio(), MOBIL, r, false));
                    return;
                }
                r.error(silenci ? "No t'he sentit." : "El reconeixement de veu ha fallat (" + nomError(e) + ").");
            }

            @Override public void onEndOfSpeech() {
                grava = false;
            }

            @Override public void onReadyForSpeech(Bundle b) {}
            @Override public void onBeginningOfSpeech() {}
            @Override public void onRmsChanged(float v) {}
            @Override public void onBufferReceived(byte[] b) {}
            @Override public void onPartialResults(Bundle b) {}
            @Override public void onEvent(int t, Bundle b) {}
        });
        aquest.startListening(i);
    }

    private void acaba(SpeechRecognizer aquest) {
        grava = false;
        h.post(() -> {
            aquest.destroy();
            if (sr == aquest) sr = null;
            tancaCotxe();
        });
    }

    private void tancaCotxe() {
        grava = false;
        if (tub != null) {
            try { tub[0].close(); } catch (IOException ignored) { }
            tub = null;
        }
        if (focus != null) {
            am.abandonAudioFocusRequest(focus);
            focus = null;
        }
        rec = null;
    }

    @Override public void atura() {
        grava = false;
        if (sr != null) {
            sr.cancel();
            sr.destroy();
            sr = null;
        }
        tancaCotxe();
    }

    private void anota(String s) {
        prefs.diagnosi(s);
    }

    static String nomError(int e) {
        switch (e) {
            case SpeechRecognizer.ERROR_AUDIO: return "àudio";
            case SpeechRecognizer.ERROR_CLIENT: return "client";
            case SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS: return "permisos";
            case SpeechRecognizer.ERROR_NETWORK: return "xarxa";
            case SpeechRecognizer.ERROR_NETWORK_TIMEOUT: return "xarxa lenta";
            case SpeechRecognizer.ERROR_NO_MATCH: return "no t'ha entès";
            case SpeechRecognizer.ERROR_RECOGNIZER_BUSY: return "ocupat";
            case SpeechRecognizer.ERROR_SERVER: return "servidor";
            case SpeechRecognizer.ERROR_SPEECH_TIMEOUT: return "silenci";
            case 12: return "idioma no disponible";
            case 13: return "idioma no suportat";
            default: return "codi " + e;
        }
    }
}
