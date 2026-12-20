package cat.poldpm.xaticlaut;

import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.net.Uri;
import android.view.View;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

import java.io.FileOutputStream;

/** Fa una captura de la pantalla del mòbil per revisar-ne el disseny (només si XC_CAPTURES diu on). */
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class CapturaTest {
    private static void desa(View v, String fitxer) throws Exception {
        v.measure(View.MeasureSpec.makeMeasureSpec(v.getWidth(), View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        v.layout(0, 0, v.getMeasuredWidth(), v.getMeasuredHeight());
        Bitmap b = Bitmap.createBitmap(v.getMeasuredWidth(), v.getMeasuredHeight(), Bitmap.Config.ARGB_8888);
        v.draw(new Canvas(b));
        try (FileOutputStream o = new FileOutputStream(fitxer)) {
            b.compress(Bitmap.CompressFormat.PNG, 100, o);
        }
    }

    @Test @Config(qualifiers = "w360dp-h800dp-xxhdpi")
    public void mobil() throws Exception {
        String dir = System.getenv("XC_CAPTURES");
        if (dir == null || dir.isEmpty()) return;
        MainActivity a = Robolectric.buildActivity(MainActivity.class).setup().get();
        desa(((android.view.ViewGroup) a.findViewById(android.R.id.content)).getChildAt(0), dir + "/app-mobil-sense.png");
        Intent i = new Intent(Intent.ACTION_VIEW, Uri.parse("xaticlaut://connecta?bot=" + Uri.encode("https://script.google.com/macros/s/AKfy_prova-1/exec?clau=abc-123")));
        MainActivity b = Robolectric.buildActivity(MainActivity.class, i).setup().get();
        desa(((android.view.ViewGroup) b.findViewById(android.R.id.content)).getChildAt(0), dir + "/app-mobil-connectat.png");
    }
}
