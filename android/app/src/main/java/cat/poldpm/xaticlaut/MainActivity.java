package cat.poldpm.xaticlaut;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.speech.SpeechRecognizer;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Al mòbil: connectar XatiClaut al teu Drive, donar el micròfon i comprovar que tot està a punt per al cotxe. */
public final class MainActivity extends Activity {
    private static final int FONS = 0xFF121211, TEXT = 0xFFF3F1EA, SUAU = 0xFFA3A199, VORA = 0xFF3A3936, BE = 0xFFB5D69A, MAL = 0xFFF2A88F;
    private static final String PAGINA = "https://poldpm-apps.github.io/panell-claude/cotxe/";

    private final Handler h = new Handler(Looper.getMainLooper());
    private final ExecutorService xarxa = Executors.newSingleThreadExecutor();
    private Prefs prefs;
    private Veu veu;
    private Oida oida;
    private LinearLayout llista;
    private TextView prova;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        prefs = new Prefs(this);
        veu = new Veu(this, () -> h.post(this::pinta));
        oida = new Oida(this, null);
        getWindow().setStatusBarColor(FONS);
        getWindow().setNavigationBarColor(FONS);
        rep(getIntent());
        pinta();
    }

    @Override protected void onNewIntent(Intent i) {
        super.onNewIntent(i);
        setIntent(i);
        rep(i);
        pinta();
    }

    @Override protected void onResume() {
        super.onResume();
        pinta();
    }

    @Override protected void onDestroy() {
        oida.atura();
        veu.tanca();
        xarxa.shutdownNow();
        super.onDestroy();
    }

    /** xaticlaut://connecta?bot=… arriba de la pàgina «XatiClaut al cotxe». */
    private void rep(Intent i) {
        Uri u = i == null ? null : i.getData();
        if (u == null || !"xaticlaut".equals(u.getScheme())) return;
        String linia = u.getQueryParameter("bot");
        if (prefs.desa(linia)) {
            avis("Connectat al teu Drive. Ja pots fer servir XatiClaut al cotxe.", BE);
        } else {
            avis("Aquest enllaç no porta la línia bona. Torna a la pàgina «XatiClaut al cotxe» i toca «Connecta l'app».", MAL);
        }
    }

    private String avisText;
    private int avisColor;

    private void avis(String t, int color) {
        avisText = t;
        avisColor = color;
    }

    private void pinta() {
        ScrollView sv = new ScrollView(this);
        sv.setBackgroundColor(FONS);
        sv.setFillViewport(true);
        llista = new LinearLayout(this);
        llista.setOrientation(LinearLayout.VERTICAL);
        int m = dp(24);
        llista.setPadding(m, dp(40), m, dp(40));
        sv.addView(llista);

        titol("XatiClaut al cotxe", 28);
        text("Toca «Parla» a la pantalla del cotxe: el que diguis va al teu segon cervell o, si comences per «vés a…», a les converses. Les respostes te les llegeix.", SUAU, 16);
        if (avisText != null) text(avisText, avisColor, 16);
        espai(16);

        boolean linia = prefs.bustia() != null;
        boolean micro = checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED;
        boolean reco = SpeechRecognizer.isRecognitionAvailable(this);

        pas(linia, "Connectat al teu Drive",
                linia ? null : "Obre la pàgina «XatiClaut al cotxe» al Chrome i toca «Connecta l'app».",
                linia ? null : "Obre la pàgina", v -> startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(PAGINA))));
        pas(micro, "Micròfon",
                micro ? null : "XatiClaut necessita el micròfon per escoltar-te.",
                micro ? null : "Permet el micròfon", v -> requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, 1));
        pas(reco, "Reconeixement de veu de Google",
                reco ? null : "Instal·la o activa l'app de Google: és qui passa la teva veu a text.", null, null);
        pas(veu.catala(), "Veu en català",
                veu.catala() ? null : "Si et parla amb accent castellà: Configuració → Sistema → Idiomes → Sortida de text a veu → Google → Català.", null, null);

        espai(24);
        titol("Prova-ho aquí", 20);
        text("Toca el botó i digues una frase. No s'envia enlloc: només serveix per veure si t'entén.", SUAU, 15);
        boto("Escolta'm", v -> provaVeu());
        prova = text(prefs.diagnosi().isEmpty() ? "" : "Última prova: " + prefs.diagnosi(), SUAU, 14);

        espai(24);
        titol("Perquè surti a la pantalla del cotxe", 20);
        text("Només cal fer-ho un cop, amb el cotxe aturat:\n"
                + "1. Obre la configuració d'Android Auto (Configuració del mòbil → Dispositius connectats → Preferències de connexió → Android Auto).\n"
                + "2. Baixa fins a baix de tot i toca 10 vegades «Versió». Digues que sí al missatge.\n"
                + "3. Toca els tres punts de dalt a la dreta → «Configuració per a desenvolupadors».\n"
                + "4. Marca «Fonts desconegudes» (Unknown sources).\n"
                + "5. Desconnecta i torna a connectar el mòbil al cotxe. XatiClaut surt amb les altres apps.", TEXT, 15);
        boto("Obre la configuració", v -> obreAndroidAuto());

        if (prefs.microCotxeFalla()) {
            espai(16);
            text("Al cotxe t'escolto pel micròfon del mòbil, perquè el del cotxe no ha funcionat.", SUAU, 14);
            boto("Torna a provar el micro del cotxe", v -> {
                prefs.microCotxeFalla(false);
                pinta();
            });
        }
        setContentView(sv);
    }

    private void provaVeu() {
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, 1);
            return;
        }
        veu.calla();
        prova.setTextColor(TEXT);
        prova.setText("T'escolto…");
        oida.escolta(new Escoltador.Resultat() {
            @Override public void text(String t, String via) {
                prova.setText("He entès: «" + t + "»");
                veu.diu("He entès: " + t);
                comprovaDrive();
            }

            @Override public void error(String avis) {
                prova.setTextColor(MAL);
                prova.setText(avis);
                veu.diu(avis);
            }
        });
    }

    private void comprovaDrive() {
        Bustia b = prefs.bustia();
        if (b == null) return;
        xarxa.execute(() -> {
            String r;
            try {
                boolean escolta = b.respostes(System.currentTimeMillis()).optBoolean("escolta", false);
                r = "Connexió amb el teu Drive: bé. Les converses " + (escolta ? "estan despertes." : "dormen ara mateix.");
            } catch (Exception e) {
                r = "No arribo al teu Drive: comprova que tens internet.";
            }
            final String fi = r;
            h.post(() -> prova.setText(prova.getText() + "\n" + fi));
        });
    }

    private void obreAndroidAuto() {
        Intent i = getPackageManager().getLaunchIntentForPackage("com.google.android.projection.gearhead");
        if (i == null) i = new Intent(Settings.ACTION_SETTINGS);
        try {
            startActivity(i);
        } catch (Exception e) {
            startActivity(new Intent(Settings.ACTION_SETTINGS));
        }
    }

    @Override public void onRequestPermissionsResult(int codi, String[] permisos, int[] resultats) {
        super.onRequestPermissionsResult(codi, permisos, resultats);
        pinta();
    }

    // ---------- peces de la pantalla ----------

    private void pas(boolean fet, String nom, String ajuda, String boto, View.OnClickListener accio) {
        LinearLayout fila = new LinearLayout(this);
        fila.setOrientation(LinearLayout.HORIZONTAL);
        fila.setGravity(Gravity.CENTER_VERTICAL);
        fila.setPadding(0, dp(10), 0, dp(4));
        TextView marca = new TextView(this);
        marca.setText(fet ? "✓" : "•");
        marca.setTextColor(fet ? BE : MAL);
        marca.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20);
        marca.setWidth(dp(32));
        TextView t = new TextView(this);
        t.setText(nom);
        t.setTextColor(TEXT);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17);
        fila.addView(marca);
        fila.addView(t);
        llista.addView(fila);
        if (ajuda != null) {
            TextView a = text(ajuda, SUAU, 14);
            a.setPadding(dp(32), 0, 0, 0);
        }
        if (boto != null) boto(boto, accio);
    }

    private TextView titol(String s, int sp) {
        TextView t = text(s, TEXT, sp);
        t.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        t.setPadding(0, dp(8), 0, dp(4));
        return t;
    }

    private TextView text(String s, int color, int sp) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextColor(color);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        t.setLineSpacing(0, 1.35f);
        t.setPadding(0, dp(4), 0, dp(4));
        llista.addView(t);
        return t;
    }

    private void boto(String s, View.OnClickListener accio) {
        Button b = new Button(this);
        b.setText(s);
        b.setAllCaps(false);
        b.setTextColor(TEXT);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        b.setMinHeight(dp(48));
        GradientDrawable fons = new GradientDrawable();
        fons.setColor(Color.TRANSPARENT);
        fons.setCornerRadius(dp(24));
        fons.setStroke(dp(1), VORA);
        b.setBackground(fons);
        b.setPadding(dp(20), 0, dp(20), 0);
        b.setOnClickListener(accio);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(8);
        lp.bottomMargin = dp(4);
        llista.addView(b, lp);
    }

    private void espai(int d) {
        View v = new View(this);
        llista.addView(v, new LinearLayout.LayoutParams(1, dp(d)));
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }
}
