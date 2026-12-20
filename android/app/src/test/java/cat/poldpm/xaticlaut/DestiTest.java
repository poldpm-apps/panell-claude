package cat.poldpm.xaticlaut;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class DestiTest {
    @Test public void normalitzaComLaWeb() {
        assertEquals("ves a timbre i digues li que pugi", Desti.normalitza("Vés a Timbre, i digues-li que pugi!"));
        assertEquals("cancel la", Desti.normalitza("Cancel·la"));
    }

    @Test public void encarrecsVanALesConverses() {
        assertTrue(Desti.esConversa("Vés a Timbre i digues-li que pugi els canvis"));
        assertTrue(Desti.esConversa("XatiClaut, pregunta a Lluna com va"));
        assertTrue(Desti.esConversa("Què tinc pendent?"));
        assertTrue(Desti.esConversa("Digues-li a Timbre que ja està"));
        assertFalse(Desti.esConversa("Portar fulles seques a classe"));
        assertFalse(Desti.esConversa("Aves a la cuina"));
    }

    @Test public void seguitVaALesConverses() {
        assertEquals(Desti.IDEA, Desti.de("Comprar llet", false));
        assertEquals(Desti.CONV, Desti.de("Sí, endavant", true));
        assertEquals(Desti.CONV, Desti.de("Vés a Timbre", false));
    }

    @Test public void cancelaIRepeteix() {
        assertTrue(Desti.esCancela("Cancel·la"));
        assertTrue(Desti.esCancela("deixa-ho"));
        assertFalse(Desti.esCancela("no ho sé si cal comprar pa"));
        assertTrue(Desti.esDesfes("Desfés"));
        assertTrue(Desti.esDesfes("Esborra-ho"));
        assertFalse(Desti.esDesfes("Esborra la pissarra abans de classe"));
        assertTrue(Desti.esRepeteix("Repeteix"));
        assertTrue(Desti.esRepeteix("Què has dit?"));
    }

    @Test public void liniaDelBot() {
        assertTrue(Bot.valida("https://script.google.com/macros/s/AKfy_abc-123/exec?clau=a1b2-c3"));
        assertFalse(Bot.valida("https://script.google.com/macros/s/AKfy/exec"));
        assertFalse(Bot.valida("https://exemple.com/macros/s/AKfy/exec?clau=x"));
        assertFalse(Bot.valida(null));
    }
}
