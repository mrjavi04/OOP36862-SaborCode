package ec.edu.espe.saborcode.model;

/**
 * SaborCodeV1.4.0
 * @author Anghelo Suntaxi, Daniel Sangoquiza, Denis Paucar, Codex, @ESPE
 */
public class Side {
    private final int id;
    private final String name;
    private final int quantity;

    public Side(int id, String name) {
        this.id = id;
        this.name = name;
        this.quantity = 1;
    }

    public Side(Side baseSide, int quantity) {
        this.id = baseSide.getId();
        this.name = baseSide.getName();
        if (quantity < 1) {
            throw new IllegalArgumentException("La cantidad debe ser mayor que cero.");
        }
        this.quantity = quantity;
    }

    public int getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public int getQuantity() {
        return quantity;
    }

    @Override
    public String toString() {
        return quantity  +  "x "  +  name  +  " (Cortesia)";
    }
}
