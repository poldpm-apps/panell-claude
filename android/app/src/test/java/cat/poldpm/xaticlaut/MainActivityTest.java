package cat.poldpm.xaticlaut;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.content.Intent;
import android.net.Uri;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;

@RunWith(RobolectricTestRunner.class)
public class MainActivityTest {
    private static final String LINIA = "https://script.google.com/macros/s/AKfy_prova-1/exec?clau=abc-123";

    private static String tot(View v) {
        if (v instanceof TextView) return ((TextView) v).getText() + "\n";
        StringBuilder b = new StringBuilder();
        if (v instanceof ViewGroup) for (int i = 0; i < ((ViewGroup) v).getChildCount(); i++) b.append(tot(((ViewGroup) v).getChildAt(i)));
        return b.toString();
    }

    @Test public void senseConnectarDiuComFerHo() {
        MainActivity a = Robolectric.buildActivity(MainActivity.class).setup().get();
        String t = tot(a.getWindow().getDecorView());
        assertTrue(t, t.contains("XatiClaut al cotxe"));
        assertTrue(t, t.contains("Connecta l'app"));
        assertNull(new Prefs(a).bustia());
    }

    @Test public void lEnllacLaConnecta() {
        Intent i = new Intent(Intent.ACTION_VIEW, Uri.parse("xaticlaut://connecta?bot=" + Uri.encode(LINIA)));
        MainActivity a = Robolectric.buildActivity(MainActivity.class, i).setup().get();
        assertEquals(LINIA, new Prefs(a).linia());
        String t = tot(a.getWindow().getDecorView());
        assertTrue(t, t.contains("Connectat al teu Drive. Ja pots"));
    }

    @Test public void unEnllacDolentNoEsDesa() {
        Intent i = new Intent(Intent.ACTION_VIEW, Uri.parse("xaticlaut://connecta?bot=" + Uri.encode("https://dolent.example/exec?clau=x")));
        MainActivity a = Robolectric.buildActivity(MainActivity.class, i).setup().get();
        assertNull(new Prefs(a).linia());
        assertTrue(tot(a.getWindow().getDecorView()).contains("no porta la línia bona"));
    }
}
