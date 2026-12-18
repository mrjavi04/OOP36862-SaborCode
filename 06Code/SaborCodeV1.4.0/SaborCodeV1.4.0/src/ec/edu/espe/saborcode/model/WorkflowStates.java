package ec.edu.espe.saborcode.model;

/**
 * SaborCodeV1.4.0
 * @author Anghelo Suntaxi, Daniel Sangoquiza, Denis Paucar, Codex, @ESPE
 */
public final class WorkflowStates {
    public static final String PENDING = "PENDING";
    public static final String PREPARING = "PREPARING";
    public static final String READY = "READY";
    public static final String DELIVERED = "DELIVERED";
    public static final String CANCELLED = "CANCELLED";
    public static final String ATTENDING = "ATTENDING";
    public static final String DONE = "DONE";

    private WorkflowStates() {
    }
}
