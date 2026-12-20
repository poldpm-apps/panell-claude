package cat.poldpm.xaticlaut;

import java.text.Normalizer;
import java.util.Locale;
import java.util.regex.Pattern;

/** On va el que dius: les mateixes regles que la corona de l'app i el bot. */
final class Desti {
    static final String IDEA = "idea";
    static final String CONV = "conv";

    /** Frases que són un encàrrec per a les converses i no una idea per guardar. */
    static final Pattern CONVERSA = Pattern.compile("^(?:(?:xaticlaut|claude)\\s+)?(?:ves a|ves cap a|digues a|digues li a|pregunta a|pregunta li a|demana a|demana li a|obre la conversa|a la conversa|que tinc pendent|que hi ha pendent|quines converses|com van les converses)\\b");
    static final Pattern CANCELA = Pattern.compile("^(?:cancela|cancel la|esborra|res|deixa ho|no)$");
    static final Pattern DESFES = Pattern.compile("^(?:desfes|desfes ho|esborra ho|esborra la|esborra l ultima|esborra la darrera|treu ho)$");
    static final Pattern REPETEIX = Pattern.compile("^(?:repeteix|repeteix ho|torna ho a dir|que has dit|que han dit)$");

    private Desti() {}

    static String normalitza(String t) {
        String s = t == null ? "" : t.toLowerCase(Locale.ROOT);
        s = Normalizer.normalize(s, Normalizer.Form.NFD).replaceAll("\\p{M}", "");
        return s.replaceAll("[^\\w\\s]", " ").replaceAll("\\s+", " ").trim();
    }

    static boolean esConversa(String t) {
        return CONVERSA.matcher(normalitza(t)).find();
    }

    static boolean esCancela(String t) {
        return CANCELA.matcher(normalitza(t)).matches();
    }

    static boolean esDesfes(String t) {
        return DESFES.matcher(normalitza(t)).matches();
    }

    static boolean esRepeteix(String t) {
        return REPETEIX.matcher(normalitza(t)).matches();
    }

    /** Converses si ho demanes o si fa poc que parleu (seguit); si no, idea. */
    static String de(String t, boolean seguit) {
        return esConversa(t) || seguit ? CONV : IDEA;
    }
}
