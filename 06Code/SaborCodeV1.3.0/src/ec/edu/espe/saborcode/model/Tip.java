package ec.edu.espe.saborcode.model;

/**
 * SaborCodeV1.3.0
 * @author Anghelo Suntaxi, Daniel Sangoquiza, Denis Paucar, Codex, @ESPE
 */
public class Tip {
    private double percentage;

    public Tip(double percentage) {
        this.percentage = percentage;
    }

    public double getPercentage() {
        return percentage;
    }

    public double calculateTipAmount(double orderSubtotal) {
        return orderSubtotal *(percentage / 100.0);
    }
}
