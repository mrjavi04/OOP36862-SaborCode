package ec.edu.espe.saborcode.util;

import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Date;

/**
 * SaborCodeV1.4.0
 * @author Anghelo Suntaxi, Daniel Sangoquiza, Denis Paucar, Codex, @ESPE
 */

public final class DateUtil {
    public static final ZoneId ZONE = ZoneId.of("America/Guayaquil");
    private static final DateTimeFormatter FORMAT = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm:ss").withZone(ZONE);
    public static String format(Object value) {
        return value instanceof Date d ? FORMAT.format(d.toInstant()):value == null ? "Sin registro" : value.toString();
    }

    public static LocalDate today() {
        return LocalDate.now(ZONE);
    }

    public static Date start(LocalDate day) {
        return Date.from(day.atStartOfDay(ZONE).toInstant());
    }
}
