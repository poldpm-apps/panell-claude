package cat.poldpm.xaticlaut;

import android.os.Handler;
import android.os.Looper;

import androidx.annotation.NonNull;
import androidx.annotation.VisibleForTesting;
import androidx.car.app.CarContext;
import androidx.car.app.Screen;
import androidx.car.app.model.Action;
import androidx.car.app.model.ActionStrip;
import androidx.car.app.model.CarIcon;
import androidx.car.app.model.Pane;
import androidx.car.app.model.PaneTemplate;
import androidx.car.app.model.Row;
import androidx.car.app.model.Template;
import androidx.car.app.versioning.CarAppApiLevels;
import androidx.core.graphics.drawable.IconCompat;
import androidx.lifecycle.DefaultLifecycleObserver;
import androidx.lifecycle.LifecycleOwner;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executor;
import java.util.concurrent.Executors;

/**
 * La pantalla de XatiClaut al cotxe: «Parla» i el que dius va al segon cervell (idea) o a les converses
 * («vés a…», o si fa poc que t'han respost). Les respostes de les converses te les llegeix en veu alta.
 */
public final class CotxeScreen extends Screen implements DefaultLifecycleObserver {
    static final String PISTA = "Toca «Parla» i digues la idea: la guardo al teu segon cervell.";
    static final String SENSE_LINIA = "Encara no estic connectat al teu Drive. Amb el cotxe aturat, obre al mòbil la pàgina «XatiClaut al cotxe» i toca «Connecta l'app».";
    static final String DORMEN = "Dormen. Per parlar-hi, desperta-les des del mòbil abans de sortir (Converses → corona). Les idees es guarden igualment.";
    static final String DESPERTES = "Despertes. Per parlar-hi, comença per «vés a…».";
    static final String COM = "Per parlar-hi, comença per «vés a…».";
    /** Les dues files fixes: l'Android Auto només deixa canviar el text, no els títols, sense comptar-ho com a pantalla nova. */
    static final String FILA_ARA = "Ara";
    static final String FILA_CONV = "Converses";
    static final long COMPTE_MS = 4000;
    static final long SEGUIT_MS = 5 * 60_000L;
    static final long RAPID_MS = 6 * 60_000L;
    static final long CURT_MS = 4000;
    static final long LLARG_MS = 20_000;

    private final Handler h = new Handler(Looper.getMainLooper());
    private final Executor xarxa;
    private final Bustia bustia;
    private final Parlador veu;
    private final Escoltador oida;
    private final List<String[]> cua = new ArrayList<>();

    @VisibleForTesting String missatge;
    @VisibleForTesting boolean escoltant;
    @VisibleForTesting String pendentText;
    @VisibleForTesting String pendentDesti;
    @VisibleForTesting String darreraIdea;
    @VisibleForTesting String darreraResposta;
    @VisibleForTesting long convFins;
    @VisibleForTesting long des = -1;
    @VisibleForTesting Boolean escolta;
    private String perLlegir;
    private long rapidFins;
    private boolean consultant;
    private final Runnable envia = this::enviaPendent;
    private final Runnable consulta = this::consulta;

    public CotxeScreen(@NonNull CarContext cc) {
        this(cc, new Prefs(cc).bustia(), new Veu(cc), new Oida(cc, cc), Executors.newSingleThreadExecutor());
    }

    @VisibleForTesting
    CotxeScreen(@NonNull CarContext cc, Bustia bustia, Parlador veu, Escoltador oida, Executor xarxa) {
        super(cc);
        this.bustia = bustia;
        this.veu = veu;
        this.oida = oida;
        this.xarxa = xarxa;
        this.missatge = bustia == null ? SENSE_LINIA : PISTA;
        getLifecycle().addObserver(this);
    }

    @Override public void onCreate(@NonNull LifecycleOwner o) {
        h.post(consulta);
    }

    @Override public void onDestroy(@NonNull LifecycleOwner o) {
        h.removeCallbacksAndMessages(null);
        oida.atura();
        veu.tanca();
    }

    @NonNull @Override public Template onGetTemplate() {
        CarContext cc = getCarContext();
        Action.Builder parla = new Action.Builder()
                .setTitle("Parla")
                .setIcon(new CarIcon.Builder(IconCompat.createWithResource(cc, R.drawable.ic_mic)).build())
                .setOnClickListener(this::parla);
        if (nivell(cc) >= CarAppApiLevels.LEVEL_4) parla.setFlags(Action.FLAG_PRIMARY);
        Action repeteix = new Action.Builder().setTitle("Repeteix").setOnClickListener(this::repeteix).build();
        // La barra de dalt només admet un botó amb text. «Desfés» es diu de paraula.
        ActionStrip tira = new ActionStrip.Builder()
                .addAction(new Action.Builder().setTitle("Canvia").setOnClickListener(this::canvia).build())
                .build();
        // Una pantalla fixa (títol i files sempre iguals): així cada canvi és un «refresc» i l'Android Auto
        // no el compta dins el límit de cinc pantalles seguides.
        Pane pane = new Pane.Builder()
                .addRow(new Row.Builder().setTitle(FILA_ARA).addText(missatge).build())
                .addRow(new Row.Builder().setTitle(FILA_CONV).addText(estatConverses()).build())
                .addAction(parla.build())
                .addAction(repeteix)
                .build();
        return new PaneTemplate.Builder(pane)
                .setTitle("XatiClaut")
                .setHeaderAction(Action.APP_ICON)
                .setActionStrip(tira)
                .build();
    }

    @VisibleForTesting String estatConverses() {
        if (darreraResposta != null) return "Diuen: " + darreraResposta;
        if (escolta == null) return COM;
        return escolta ? DESPERTES : DORMEN;
    }

    // ---------- Parlar ----------

    @VisibleForTesting void parla() {
        if (bustia == null) {
            mostra(SENSE_LINIA);
            veu.diu("Primer cal connectar XatiClaut des del mòbil.");
            return;
        }
        if (escoltant) return;
        h.removeCallbacks(envia); // si estaves dient-ne més, el compte enrere s'espera
        veu.calla();
        escoltant = true;
        mostra(pendentText == null ? "T'escolto…" : "T'escolto… «" + pendentText + "»");
        oida.escolta(new Escoltador.Resultat() {
            @Override public void text(String text, String via) {
                escoltant = false;
                decideix(text);
                llegeixPendent();
            }

            @Override public void error(String avis) {
                escoltant = false;
                if (pendentText != null) {
                    compte(pendentText, pendentDesti);
                } else {
                    mostra(avis + " Toca «Parla» i torna-ho a provar.");
                    veu.diu(avis);
                }
                llegeixPendent();
            }

            @Override public void tornaHoADir() {
                mostra("Torna-ho a dir, si us plau: ara t'escolto pel micròfon del mòbil.");
            }
        });
    }

    @VisibleForTesting void decideix(String t) {
        if (Desti.esCancela(t)) {
            cancela();
            return;
        }
        if (Desti.esDesfes(t)) {
            desfes();
            return;
        }
        if (Desti.esRepeteix(t)) {
            pendentText = null;
            pendentDesti = null;
            repeteix();
            return;
        }
        String text = pendentText == null ? t.trim() : pendentText + " " + t.trim();
        String d = pendentDesti != null ? pendentDesti : Desti.de(t, ara() < convFins);
        compte(text, d);
    }

    private void compte(String text, String d) {
        pendentText = text;
        pendentDesti = d;
        boolean conv = Desti.CONV.equals(d);
        mostra((conv ? "Ho envio a les converses:" : "Ho guardo com a idea:") + " «" + text + "»\n"
                + (conv ? "Si és una idea, toca «Canvia»." : "Si és per a les converses, toca «Canvia».")
                + " «Parla» per afegir-hi més.");
        veu.diu(conv ? "Ho envio a les converses." : "Ho guardo com a idea.");
        h.removeCallbacks(envia);
        h.postDelayed(envia, COMPTE_MS);
    }

    @VisibleForTesting void canvia() {
        if (pendentText == null) {
            mostra("«Canvia» tria on va el que acabes de dir: una idea o les converses.");
            return;
        }
        compte(pendentText, Desti.CONV.equals(pendentDesti) ? Desti.IDEA : Desti.CONV);
    }

    private void cancela() {
        h.removeCallbacks(envia);
        pendentText = null;
        pendentDesti = null;
        mostra("D'acord, no ho envio.");
        veu.diu("D'acord.");
        llegeixPendent();
    }

    private void enviaPendent() {
        String text = pendentText, d = pendentDesti;
        pendentText = null;
        pendentDesti = null;
        if (text == null || text.isEmpty()) return;
        envia(text, d);
        llegeixPendent();
    }

    private void envia(String text, String d) {
        boolean conv = Desti.CONV.equals(d);
        if (conv) {
            convFins = ara() + SEGUIT_MS;
            rapidFins = ara() + RAPID_MS;
        }
        xarxa.execute(() -> {
            try {
                JSONObject r = conv ? bustia.converses(text) : bustia.guarda(text);
                h.post(() -> enviat(text, conv, r));
            } catch (Exception e) {
                h.post(() -> {
                    cua.add(new String[]{d, text});
                    mostra("No hi ha connexió. Ho tinc guardat al mòbil i ho envio quan n'hi hagi: «" + text + "»");
                    veu.afegeix("No hi ha connexió. Ho envio quan n'hi hagi.");
                });
            }
        });
    }

    private void enviat(String text, boolean conv, JSONObject r) {
        if (!r.optBoolean("ok", false)) {
            mostra("No ho he pogut guardar (" + r.optString("error", "error") + "). Torna-ho a provar.");
            veu.afegeix("No ho he pogut guardar.");
            return;
        }
        if (!conv) {
            darreraIdea = r.optString("id", null);
            mostra("Guardat al segon cervell: «" + text + "».");
            veu.afegeix("Guardat.");
            return;
        }
        darreraIdea = null;
        escolta = r.optBoolean("escolta", false);
        if (escolta) {
            mostra("Enviat a les converses: «" + text + "». Quan responguin, t'ho llegiré.");
            veu.afegeix("Enviat. Quan responguin, t'ho llegiré.");
        } else {
            mostra("Enviat a les converses: «" + text + "». Ho rebran quan les despertis.");
            veu.afegeix("Enviat, però les converses dormen. Ho rebran quan les despertis.");
        }
        h.removeCallbacks(consulta);
        h.postDelayed(consulta, CURT_MS);
    }

    @VisibleForTesting void repeteix() {
        if (darreraResposta == null) {
            mostra("Encara no tinc cap resposta de les converses.");
            veu.diu("Encara no tinc cap resposta de les converses.");
            return;
        }
        mostra("T'ho torno a llegir.");
        veu.diu(darreraResposta);
    }

    @VisibleForTesting void desfes() {
        if (pendentText != null) {
            cancela();
            return;
        }
        if (darreraIdea == null) {
            mostra("No hi ha res per desfer.");
            veu.diu("No hi ha res per desfer.");
            return;
        }
        final String id = darreraIdea;
        darreraIdea = null;
        xarxa.execute(() -> {
            boolean ok;
            try {
                ok = bustia.desfes(id).optBoolean("ok", false);
            } catch (Exception e) {
                ok = false;
            }
            final boolean fet = ok;
            h.post(() -> {
                mostra(fet ? "Esborrat." : "No l'he pogut esborrar: ja ho faràs des del mòbil.");
                veu.afegeix(fet ? "Esborrat." : "No l'he pogut esborrar.");
            });
        });
    }

    // ---------- Respostes de les converses ----------

    @VisibleForTesting void consulta() {
        h.removeCallbacks(consulta);
        h.postDelayed(consulta, ara() < rapidFins ? CURT_MS : LLARG_MS);
        if (bustia == null || consultant) return;
        consultant = true;
        final List<String[]> envia = new ArrayList<>(cua);
        cua.clear();
        final long desde = des < 0 ? Long.MAX_VALUE / 2 : des;
        xarxa.execute(() -> {
            List<String[]> falten = new ArrayList<>();
            for (String[] m : envia) {
                try {
                    if (Desti.CONV.equals(m[0])) bustia.converses(m[1]); else bustia.guarda(m[1]);
                } catch (Exception e) {
                    falten.add(m);
                }
            }
            JSONObject r = null;
            try {
                r = bustia.respostes(desde);
            } catch (Exception ignored) {
                // Sense connexió: ja hi tornarem.
            }
            final JSONObject res = r;
            h.post(() -> {
                consultant = false;
                cua.addAll(0, falten);
                if (!envia.isEmpty() && falten.isEmpty() && pendentText == null && !escoltant) {
                    mostra("Ja hi ha connexió: he enviat el que tenia guardat.");
                }
                if (res != null) rebut(res);
            });
        });
    }

    @VisibleForTesting void rebut(JSONObject r) {
        Boolean abans = escolta;
        escolta = r.optBoolean("escolta", false);
        if (des < 0) {
            // Primera consulta: només interessa el que arribi des d'ara.
            des = r.optLong("ara", ara());
            invalidate();
            return;
        }
        JSONArray a = r.optJSONArray("respostes");
        StringBuilder noves = new StringBuilder();
        if (a != null) {
            for (int i = 0; i < a.length(); i++) {
                JSONObject x = a.optJSONObject(i);
                if (x == null || x.optLong("h") <= des) continue;
                des = x.optLong("h");
                if (noves.length() > 0) noves.append("\n\n");
                noves.append(x.optString("t"));
            }
        }
        if (noves.length() > 0) {
            darreraResposta = noves.toString();
            convFins = ara() + SEGUIT_MS;
            rapidFins = ara() + RAPID_MS;
            if (pendentText == null && !escoltant) mostra("Han respost. «Repeteix» per tornar-ho a sentir.");
            else invalidate();
            if (escoltant) perLlegir = darreraResposta; else veu.diu(darreraResposta);
            return;
        }
        if (Boolean.FALSE.equals(abans) && escolta && pendentText == null && !escoltant) {
            mostra("Les converses ja t'escolten.");
            veu.afegeix("Les converses ja t'escolten.");
        } else if (abans == null || abans != escolta) {
            invalidate();
        }
    }

    private void llegeixPendent() {
        if (perLlegir == null || pendentText != null) return;
        String t = perLlegir;
        perLlegir = null;
        mostra("Han respost. «Repeteix» per tornar-ho a sentir.");
        veu.diu(t);
    }

    private void mostra(String text) {
        missatge = text;
        invalidate();
    }

    /** La versió de les plantilles que entén el cotxe (1 si encara no se sap). */
    static int nivell(CarContext cc) {
        try {
            return cc.getCarAppApiLevel();
        } catch (IllegalStateException e) {
            return CarAppApiLevels.LEVEL_1;
        }
    }

    private static long ara() {
        return System.currentTimeMillis();
    }
}
