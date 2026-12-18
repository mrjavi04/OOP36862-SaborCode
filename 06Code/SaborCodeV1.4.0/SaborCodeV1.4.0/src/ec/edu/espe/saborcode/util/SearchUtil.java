package ec.edu.espe.saborcode.util;

import java.text.Normalizer;
import java.util.Locale;

/**
 * SaborCodeV1.4.0
 * @author Anghelo Suntaxi, Daniel Sangoquiza, Denis Paucar, Codex, @ESPE
 */
public final class SearchUtil {
    public static String normalize(Object value) {
        return Normalizer.normalize(String.valueOf(value), Normalizer.Form.NFD).replaceAll("\\p{M}+", "").toLowerCase(Locale.ROOT);
    }

    public static boolean matches(String query, Object... values) {
        String q = normalize(query).trim();
        for (Object value : values) {
            if (value != null && normalize(value).contains(q)) {
                return true;
            }
        }
        return q.isEmpty();
    }
}
