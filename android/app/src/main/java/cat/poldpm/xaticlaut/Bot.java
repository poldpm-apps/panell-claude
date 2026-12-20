package cat.poldpm.xaticlaut;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Parla amb l'Apps Script de XatiClaut, igual que l'app del mòbil.
 * Apps Script respon els POST amb un 302 cap a script.googleusercontent.com: es llegeix amb un GET.
 */
final class Bot implements Bustia {
    static final Pattern LINIA = Pattern.compile("^https://script\\.google\\.com/(a/macros/[^/]+|macros)/s/[^/?\\s]+/exec\\?clau=[\\w-]+$");

    private final String url;
    private final String clau;

    Bot(String url) {
        this.url = url;
        Matcher m = Pattern.compile("[?&]clau=([^&]+)").matcher(url);
        this.clau = m.find() ? m.group(1) : "";
    }

    static boolean valida(String u) {
        return u != null && LINIA.matcher(u).matches();
    }

    @Override public JSONObject guarda(String text) throws Exception {
        return post(new JSONObject().put("accio", "guarda").put("text", text).put("tipus", "idea"));
    }

    @Override public JSONObject converses(String text) throws Exception {
        return post(new JSONObject().put("veu", 1).put("text", text));
    }

    @Override public JSONObject respostes(long des) throws Exception {
        return new JSONObject(get(url + "&accio=respostes&des=" + des));
    }

    @Override public JSONObject desfes(String id) throws Exception {
        return post(new JSONObject().put("accio", "desfes").put("id", id));
    }

    private JSONObject post(JSONObject o) throws Exception {
        o.put("clau", clau);
        HttpURLConnection c = obre(url);
        c.setInstanceFollowRedirects(false);
        c.setRequestMethod("POST");
        c.setDoOutput(true);
        c.setRequestProperty("Content-Type", "text/plain;charset=utf-8");
        try (OutputStream out = c.getOutputStream()) {
            out.write(o.toString().getBytes(StandardCharsets.UTF_8));
        }
        int codi = c.getResponseCode();
        String cos;
        if (codi >= 300 && codi < 400) {
            String loc = c.getHeaderField("Location");
            c.disconnect();
            if (loc == null) throw new IOException("Redirecció sense destí");
            cos = get(loc);
        } else {
            cos = llegeix(c);
        }
        return new JSONObject(cos);
    }

    private static String get(String adreca) throws IOException {
        String u = adreca;
        for (int salts = 0; salts < 5; salts++) {
            HttpURLConnection c = obre(u);
            c.setInstanceFollowRedirects(false);
            int codi = c.getResponseCode();
            if (codi >= 300 && codi < 400 && c.getHeaderField("Location") != null) {
                u = new URL(new URL(u), c.getHeaderField("Location")).toString();
                c.disconnect();
                continue;
            }
            return llegeix(c);
        }
        throw new IOException("Massa redireccions");
    }

    private static HttpURLConnection obre(String u) throws IOException {
        HttpURLConnection c = (HttpURLConnection) new URL(u).openConnection();
        c.setConnectTimeout(15000);
        c.setReadTimeout(30000);
        return c;
    }

    private static String llegeix(HttpURLConnection c) throws IOException {
        int codi = c.getResponseCode();
        InputStream in = codi >= 400 ? c.getErrorStream() : c.getInputStream();
        if (in == null) throw new IOException("Resposta buida (" + codi + ")");
        ByteArrayOutputStream b = new ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        try (InputStream i = in) {
            for (int n; (n = i.read(buf)) > 0; ) b.write(buf, 0, n);
        } finally {
            c.disconnect();
        }
        if (codi >= 400) throw new IOException("Error " + codi);
        return b.toString(StandardCharsets.UTF_8.name());
    }
}
