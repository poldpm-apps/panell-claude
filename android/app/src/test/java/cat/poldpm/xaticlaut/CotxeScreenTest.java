package cat.poldpm.xaticlaut;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

import android.os.Looper;

import androidx.car.app.model.PaneTemplate;
import androidx.car.app.model.Row;
import androidx.car.app.model.Template;
import androidx.lifecycle.Lifecycle;
import androidx.car.app.testing.ScreenController;
import androidx.car.app.testing.TestCarContext;
import androidx.test.core.app.ApplicationProvider;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

@RunWith(RobolectricTestRunner.class)
public class CotxeScreenTest {
    /** La bústia de proves: apunta el que li arriba i torna el que li diem. */
    static class BustiaFalsa implements Bustia {
        final List<String> idees = new ArrayList<>(), converses = new ArrayList<>(), desfets = new ArrayList<>();
        boolean escolta, senseXarxa;
        long ara = 1000;
        final JSONArray respostes = new JSONArray();

        @Override public JSONObject guarda(String t) throws Exception {
            if (senseXarxa) throw new java.io.IOException("sense xarxa");
            idees.add(t);
            return new JSONObject().put("ok", true).put("id", "id" + idees.size());
        }

        @Override public JSONObject converses(String t) throws Exception {
            if (senseXarxa) throw new java.io.IOException("sense xarxa");
            converses.add(t);
            return new JSONObject().put("ok", true).put("escolta", escolta);
        }

        @Override public JSONObject respostes(long des) throws Exception {
            if (senseXarxa) throw new java.io.IOException("sense xarxa");
            JSONArray r = new JSONArray();
            for (int i = 0; i < respostes.length(); i++) if (respostes.getJSONObject(i).getLong("h") > des) r.put(respostes.get(i));
            return new JSONObject().put("escolta", escolta).put("ara", ara).put("respostes", r);
        }

        @Override public JSONObject desfes(String id) throws Exception {
            desfets.add(id);
            return new JSONObject().put("ok", true);
        }

        void respon(String t) throws Exception {
            ara += 1000;
            respostes.put(new JSONObject().put("h", ara).put("t", t));
        }
    }

    static class VeuFalsa implements Parlador {
        final List<String> dit = new ArrayList<>();
        @Override public void diu(String t) { dit.add(t); }
        @Override public void afegeix(String t) { dit.add(t); }
        @Override public void calla() { }
        @Override public void tanca() { }
        String darrer() { return dit.isEmpty() ? "" : dit.get(dit.size() - 1); }
        boolean ha(String s) { for (String d : dit) if (d.contains(s)) return true; return false; }
    }

    static class OidaFalsa implements Escoltador {
        final List<String> frases = new ArrayList<>();
        @Override public void escolta(Resultat r) {
            String t = frases.isEmpty() ? "" : frases.remove(0);
            if (t.isEmpty()) r.error("No t'he sentit."); else r.text(t, Oida.MOBIL);
        }
        @Override public void atura() { }
    }

    private BustiaFalsa bustia;
    private VeuFalsa veu;
    private OidaFalsa oida;
    private CotxeScreen pantalla;
    private ScreenController controlador;

    @Before public void prepara() {
        bustia = new BustiaFalsa();
        veu = new VeuFalsa();
        oida = new OidaFalsa();
        TestCarContext cc = cotxe();
        pantalla = new CotxeScreen(cc, bustia, veu, oida, Runnable::run);
        controlador = new ScreenController(pantalla).moveToState(Lifecycle.State.RESUMED);
        espera(0);
    }

    /** El simulador de cotxe no diu quina versió de plantilles entén: fem com un cotxe d'ara (nivell 7). */
    static TestCarContext cotxe() {
        TestCarContext cc = TestCarContext.createCarContext(ApplicationProvider.getApplicationContext());
        try {
            java.lang.reflect.Field f = androidx.car.app.CarContext.class.getDeclaredField("mCarAppApiLevel");
            f.setAccessible(true);
            f.setInt(cc, 7);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
        return cc;
    }

    private void espera(long ms) {
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(ms));
    }

    static String fila(Template t, int i) {
        Row r = (Row) ((PaneTemplate) t).getPane().getRows().get(i);
        return r.getTexts().get(0).toString();
    }

    private String pantallaDiu() {
        return fila(pantalla.onGetTemplate(), 0);
    }

    private String converses() {
        return fila(pantalla.onGetTemplate(), 1);
    }

    private void digues(String t) {
        oida.frases.add(t);
        pantalla.parla();
        espera(0);
    }

    @Test public void unaIdeaVaAlSegonCervell() {
        assertTrue(converses().startsWith("Dormen"));
        digues("Portar fulles seques a classe");
        assertTrue(pantallaDiu().startsWith("Ho guardo com a idea: «Portar fulles seques a classe»"));
        assertEquals("Ho guardo com a idea.", veu.darrer());
        assertTrue(bustia.idees.isEmpty());
        espera(CotxeScreen.COMPTE_MS);
        assertEquals(List.of("Portar fulles seques a classe"), bustia.idees);
        assertTrue(bustia.converses.isEmpty());
        assertTrue(pantallaDiu().startsWith("Guardat al segon cervell"));
        assertEquals("Guardat.", veu.darrer());
    }

    @Test public void vesAVaALesConversesIAvisaSiDormen() {
        digues("Vés a Timbre i digues-li que pugi els canvis");
        assertTrue(pantallaDiu().startsWith("Ho envio a les converses"));
        espera(CotxeScreen.COMPTE_MS);
        assertEquals(List.of("Vés a Timbre i digues-li que pugi els canvis"), bustia.converses);
        assertTrue(bustia.idees.isEmpty());
        assertTrue(pantallaDiu().contains("Ho rebran quan les despertis"));
        assertTrue(veu.darrer().contains("dormen"));
    }

    @Test public void laRespostaEsLlegeixIElQueDiusDespresHiTorna() throws Exception {
        bustia.escolta = true;
        digues("Pregunta a Lluna com va");
        espera(CotxeScreen.COMPTE_MS);
        assertEquals("Enviat. Quan responguin, t'ho llegiré.", veu.darrer());
        bustia.respon("Lluna diu que va tot bé. Vols que faci la prova?");
        espera(CotxeScreen.CURT_MS + 10);
        assertEquals("Lluna diu que va tot bé. Vols que faci la prova?", veu.darrer());
        assertTrue(pantallaDiu().startsWith("Han respost"));
        assertTrue(converses().startsWith("Diuen: Lluna"));
        digues("Sí, endavant");
        assertTrue(pantallaDiu().startsWith("Ho envio a les converses"));
        espera(CotxeScreen.COMPTE_MS);
        assertEquals("Sí, endavant", bustia.converses.get(1));
        // Repeteix
        pantalla.repeteix();
        assertEquals("Lluna diu que va tot bé. Vols que faci la prova?", veu.darrer());
        digues("repeteix");
        assertEquals("Lluna diu que va tot bé. Vols que faci la prova?", veu.darrer());
        assertEquals(2, bustia.converses.size());
    }

    @Test public void canviaGiraElDesti() {
        digues("Comprar llet per a dilluns");
        pantalla.canvia();
        assertTrue(pantallaDiu().startsWith("Ho envio a les converses"));
        pantalla.canvia();
        assertTrue(pantallaDiu().startsWith("Ho guardo com a idea"));
        espera(CotxeScreen.COMPTE_MS);
        assertEquals(List.of("Comprar llet per a dilluns"), bustia.idees);
    }

    @Test public void parlaDuranElCompteHiAfegeix() {
        digues("Comprar llet");
        espera(1000);
        digues("i pa de motlle");
        espera(CotxeScreen.COMPTE_MS);
        assertEquals(List.of("Comprar llet i pa de motlle"), bustia.idees);
    }

    @Test public void cancelaPerVeuIDesfes() {
        digues("Una idea dolenta");
        digues("cancel·la");
        espera(CotxeScreen.COMPTE_MS);
        assertTrue(bustia.idees.isEmpty());
        assertEquals("D'acord.", veu.darrer());
        digues("Una idea bona");
        espera(CotxeScreen.COMPTE_MS);
        digues("Desfés");
        assertEquals(List.of("id1"), bustia.desfets);
        assertEquals("Esborrat.", veu.darrer());
        digues("esborra-ho");
        assertEquals("No hi ha res per desfer.", veu.darrer());
    }

    @Test public void senseXarxaHoGuardaIHoEnviaDespres() {
        bustia.senseXarxa = true;
        digues("Idea sense cobertura");
        espera(CotxeScreen.COMPTE_MS);
        assertTrue(bustia.idees.isEmpty());
        assertTrue(veu.darrer().startsWith("No hi ha connexió"));
        bustia.senseXarxa = false;
        espera(CotxeScreen.LLARG_MS + 10);
        assertEquals(List.of("Idea sense cobertura"), bustia.idees);
    }

    @Test public void avisaQuanLesConversesEsDesperten() {
        bustia.escolta = true;
        espera(CotxeScreen.LLARG_MS + 10);
        assertEquals("Les converses ja t'escolten.", veu.darrer());
        assertEquals(CotxeScreen.DESPERTES, converses());
    }

    /** L'Android Auto tanca l'app si li envies més de cinc pantalles noves: totes han de ser refrescos de la primera. */
    @Test public void totesLesPantallesSonRefrescos() throws Exception {
        bustia.escolta = true;
        digues("Una idea");
        espera(CotxeScreen.COMPTE_MS);
        digues("Vés a Timbre i digues-li hola");
        pantalla.canvia();
        pantalla.canvia();
        espera(CotxeScreen.COMPTE_MS);
        bustia.respon("Timbre diu hola.");
        espera(CotxeScreen.CURT_MS + 10);
        digues("repeteix");
        digues("desfés");
        pantalla.parla();
        espera(CotxeScreen.LLARG_MS);
        List<Template> totes = controlador.getTemplatesReturned();
        assertTrue("poques pantalles: " + totes.size(), totes.size() > 8);
        for (Template t : totes) {
            PaneTemplate p = (PaneTemplate) t;
            assertEquals("XatiClaut", p.getTitle().toString());
            assertEquals(2, p.getPane().getRows().size());
            assertEquals(CotxeScreen.FILA_ARA, ((Row) p.getPane().getRows().get(0)).getTitle().toString());
            assertEquals(CotxeScreen.FILA_CONV, ((Row) p.getPane().getRows().get(1)).getTitle().toString());
        }
    }

    @Test public void noLlegeixRespostesAntigues() throws Exception {
        bustia.respon("Una resposta d'abans");
        TestCarContext cc = cotxe();
        VeuFalsa v2 = new VeuFalsa();
        CotxeScreen p2 = new CotxeScreen(cc, bustia, v2, oida, Runnable::run);
        new ScreenController(p2).moveToState(Lifecycle.State.STARTED);
        espera(CotxeScreen.LLARG_MS * 2);
        assertFalse(v2.ha("Una resposta d'abans"));
        assertNull(p2.darreraResposta);
    }

    @Test public void senseConnectarHoDiu() {
        TestCarContext cc = cotxe();
        CotxeScreen p2 = new CotxeScreen(cc, null, veu, oida, Runnable::run);
        new ScreenController(p2).moveToState(Lifecycle.State.STARTED);
        espera(0);
        assertEquals(CotxeScreen.SENSE_LINIA, fila(p2.onGetTemplate(), 0));
        oida.frases.add("Hola");
        p2.parla();
        assertTrue(veu.darrer().startsWith("Primer cal connectar"));
    }

    @Test public void noHaSentitRes() {
        pantalla.parla();
        espera(0);
        assertEquals("No t'he sentit.", veu.darrer());
        assertTrue(pantallaDiu().startsWith("No t'he sentit."));
    }
}
