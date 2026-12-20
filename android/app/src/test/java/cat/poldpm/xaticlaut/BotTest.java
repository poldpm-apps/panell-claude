package cat.poldpm.xaticlaut;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assume.assumeTrue;

import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/** Contra el simulador de l'Apps Script (gsserver.js), que respon els POST amb un 302 com Google. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class BotTest {
    @Test public void parlaAmbLaBustia() throws Exception {
        String linia = System.getenv("XC_GS");
        assumeTrue("Sense simulador (XC_GS)", linia != null && !linia.isEmpty());
        Bot b = new Bot(linia);
        JSONObject g = b.guarda("Idea des del cotxe");
        assertTrue(g.toString(), g.getBoolean("ok"));
        String id = g.getString("id");
        JSONObject c = b.converses("Vés a Timbre i digues-li hola");
        assertTrue(c.getBoolean("ok"));
        JSONObject r = b.respostes(0);
        assertTrue(r.has("escolta") && r.has("ara"));
        assertEquals(true, b.desfes(id).getBoolean("ok"));
    }
}
