package ec.edu.espe.saborcode.model;

/**
 * SaborCodeV1.4.0
 * @author Anghelo Suntaxi, Daniel Sangoquiza, Denis Paucar, Codex, @ESPE
 */
public enum TableStatus {
    FREE("Libre"), OCCUPIED("Ocupada"), AWAITING_PAYMENT("Pendiente de pago"), CLEANING("En limpieza");
    private final String label;
    TableStatus(String label) { this.label = label; }
    public String label() { return label; }
    public static TableStatus fromLabel(String label) {
        for (TableStatus status : values()) if (status.label.equals(label)) {
            return status;
        }
        throw new IllegalArgumentException("Estado de mesa inválido.");
    }
}
