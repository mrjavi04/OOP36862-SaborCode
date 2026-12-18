package ec.edu.espe.saborcode.model;

/**
 * SaborCodeV1.3.0
 * @author Anghelo Suntaxi, Daniel Sangoquiza, Denis Paucar, Codex, @ESPE
 */
public class Tip {
    private double percentage;

    public Tip(double percentage) {
        if (!Double.isFinite(percentage) || percentage < 0 || percentage > 30) throw new IllegalArgumentException("Propina entre 0 y 30 %.");
        this.percentage = percentage;
    }

    public double getPercentage() {
        return percentage;
    }

    public java.math.BigDecimal amount(java.math.BigDecimal subtotal) {
        return ec.edu.espe.saborcode.util.Money.round(subtotal.multiply(java.math.BigDecimal.valueOf(percentage)).movePointLeft(2));
    }

    public double calculateTipAmount(double orderSubtotal) {
        return amount(java.math.BigDecimal.valueOf(orderSubtotal)).doubleValue();
    }
}
