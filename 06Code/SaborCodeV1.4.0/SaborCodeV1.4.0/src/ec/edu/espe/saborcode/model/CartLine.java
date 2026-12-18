package ec.edu.espe.saborcode.model;

import java.util.List;

/**
 * SaborCodeV1.4.0
 * @author Anghelo Suntaxi, Daniel Sangoquiza, Denis Paucar, Codex, @ESPE
 */
public record CartLine(Object item, List<UnitSelection> units) {
    public CartLine {
        units = List.copyOf(units);
        if (item == null || units.isEmpty() || units.size()>100) {
            throw new IllegalArgumentException("Cantidad inválida.");
        }
    }

    public String kind() {
        return switch (item) {
            case OrderDetail d -> StorageKeys.DETAILS;
            case Drink d -> StorageKeys.DRINKS;
            case ExtraPortion e -> StorageKeys.EXTRA_PORTIONS;
            case Side s -> StorageKeys.SIDES;
            default -> throw new IllegalArgumentException("Producto inválido.");
        };
    }

    public int productId() {
        return switch (item) {
            case OrderDetail d -> d.getDish().getId();
            case Drink d -> d.getId();
            case ExtraPortion e -> e.getId();
            case Side s -> s.getId();
            default -> throw new IllegalArgumentException("Producto inválido.");
        };
    }

    public int quantity() {
        return units.size();
    }

    public double subtotal() {
        return switch (item) {
            case OrderDetail d -> d.getSubtotal();
            case Drink d -> d.getSubtotal();
            case ExtraPortion e -> e.getSubtotal();
            case Side s -> 0;
            default -> throw new IllegalArgumentException("Producto inválido.");
        };
    }

    public String label() {
        return item.toString();
    }

    public void append(Order order) {
        switch (item) {
            case OrderDetail d -> order.addDetail(d);
            case Drink d -> order.addDrink(d);
            case ExtraPortion e -> order.addExtraPortion(e);
            case Side s -> order.addSide(s);
            default -> throw new IllegalArgumentException("Producto inválido.");
        }
    }
}
