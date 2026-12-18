package ec.edu.espe.saborcode.util;

import java.math.BigDecimal;
import java.math.RoundingMode;
import org.bson.types.Decimal128;

/**
 * SaborCodeV1.4.0
 * @author Anghelo Suntaxi, Daniel Sangoquiza, Denis Paucar, Codex, @ESPE
 */
public final class Money {
    private Money() {}
    public static BigDecimal decimal(Object value) {
        if (value instanceof Decimal128 d) {
            return d.bigDecimalValue();
        }
        if (value instanceof Number n) {
            return new BigDecimal(n.toString());
        }
        throw new IllegalArgumentException("Importe no válido.");
    }
    public static BigDecimal round(BigDecimal value) {
        return value.setScale(2, RoundingMode.HALF_UP);
    }
    public static BigDecimal price(double value) {
        if (!Double.isFinite(value)) {
            throw new IllegalArgumentException("Precio no válido.");
        }
        BigDecimal result = BigDecimal.valueOf(value);
        if (result.signum() <= 0 || result.stripTrailingZeros().scale() > 2)
            {
            throw new IllegalArgumentException("Ingrese un precio positivo con máximo dos decimales.");
        }
        return round(result);
    }
    public static double parsePrice(String text) {
        String normalized = text.trim().replace(',', '.');
        if (!normalized.matches("[0-9]+(\\.[0-9]{1,2})?"))
            {
            throw new IllegalArgumentException("Ingrese un precio positivo con máximo dos decimales, sin notación científica.");
        }
        return price(new BigDecimal(normalized).doubleValue()).doubleValue();
    }
    public static Decimal128 stored(BigDecimal value) {
        return new Decimal128(round(value));
    }
    public static Decimal128 stored(double value) {
        return stored(decimal(value));
    }
}
