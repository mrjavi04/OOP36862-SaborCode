package ec.edu.espe.saborcode.model;


/**
 *
 * @author Anghelo Suntaxi, Daniel Sangoquiza, Denis Paucar, Codex, @ESPE
 */
public enum Role { DEVELOPER, ADMIN, CHEF, WAITER, DINER;
    public static Role fromStored(String value) {
        if (value == null || value.equals("EMPLOYEE")) return WAITER;
        return value.equals("CUSTOMER") ? DINER : valueOf(value);
    }
}
