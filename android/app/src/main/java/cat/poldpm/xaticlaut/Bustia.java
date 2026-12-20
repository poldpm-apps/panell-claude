package cat.poldpm.xaticlaut;

import org.json.JSONObject;

/** La bústia del teu Drive (l'Apps Script de XatiClaut). */
interface Bustia {
    /** Guarda una idea al segon cervell. Torna {ok, id}. */
    JSONObject guarda(String text) throws Exception;

    /** Ho deixa a les converses. Torna {ok, escolta}. */
    JSONObject converses(String text) throws Exception;

    /** Respostes de les converses posteriors a «des» (ms). Torna {escolta, ara, respostes:[{h,t}]}. */
    JSONObject respostes(long des) throws Exception;

    /** Esborra una idea que acabes de guardar. */
    JSONObject desfes(String id) throws Exception;
}
