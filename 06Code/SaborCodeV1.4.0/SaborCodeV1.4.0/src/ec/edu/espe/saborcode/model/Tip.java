package ec.edu.espe.saborcode.model;

import ec.edu.espe.saborcode.util.Money;
import java.math.BigDecimal;

/**
 * SaborCodeV1.4.0
 * @author Anghelo Suntaxi, Daniel Sangoquiza, Denis Paucar, Codex, @ESPE
 */
public class Tip {
    private double percentage;

    public Tip(double percentage) {
        if (!Double.isFinite(percentage) || percentage < 0 || percentage > 30) {
            throw new IllegalArgumentException("Propina entre 0 y 30 %.");
        }
        this.percentage = percentage;
    }

    public double getPercentage() {
        return percentage;
    }

    public BigDecimal amount(BigDecimal subtotal) {
        return Money.round(subtotal.multiply(BigDecimal.valueOf(percentage)).movePointLeft(2));
    }

    public double calculateTipAmount(double orderSubtotal) {
        return amount(BigDecimal.valueOf(orderSubtotal)).doubleValue();
    }
}
