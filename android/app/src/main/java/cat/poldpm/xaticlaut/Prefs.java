package cat.poldpm.xaticlaut;

import android.content.Context;
import android.content.SharedPreferences;

/** El que l'app recorda al mòbil: la línia del teu Drive i l'última diagnosi del micròfon. */
final class Prefs {
    private final SharedPreferences p;

    Prefs(Context c) {
        p = c.getSharedPreferences("xaticlaut", Context.MODE_PRIVATE);
    }

    String linia() {
        return p.getString("bot", null);
    }

    Bustia bustia() {
        String u = linia();
        return Bot.valida(u) ? new Bot(u) : null;
    }

    boolean desa(String u) {
        if (!Bot.valida(u)) return false;
        p.edit().putString("bot", u).apply();
        return true;
    }

    String diagnosi() {
        return p.getString("diag", "");
    }

    void diagnosi(String d) {
        p.edit().putString("diag", d).apply();
    }

    /** El micro del cotxe ha fallat: la propera vegada s'escolta pel del mòbil. */
    boolean microCotxeFalla() {
        return p.getBoolean("microCotxeFalla", false);
    }

    void microCotxeFalla(boolean v) {
        p.edit().putBoolean("microCotxeFalla", v).apply();
    }
}
