package ec.edu.espe.saborcode.model;

import ec.edu.espe.saborcode.util.Money;
import java.math.BigDecimal;

/**
 * SaborCodeV1.4.0
 * @author Anghelo Suntaxi, Daniel Sangoquiza, Denis Paucar, Codex, @ESPE
 */
public class ExtraPortion {
    private final int id;
    private final String name;
    private final double price;
    private final int quantity;
    private final String selectedPieces;

    public ExtraPortion(int id, String name, double price) {
        this.id = id;
        this.name = name;
        this.price = price;
        this.quantity = 1;
        this.selectedPieces = "";
    }

    public ExtraPortion(ExtraPortion baseExtra, int quantity) {
        this(baseExtra, quantity, "");
    }

    public ExtraPortion(ExtraPortion baseExtra, int quantity, String selectedPieces) {
        this.id = baseExtra.getId();
        this.name = baseExtra.getName();
        this.price = baseExtra.getPrice();
        if (quantity < 1) {
            throw new IllegalArgumentException("La cantidad debe ser mayor que cero.");
        }
        this.quantity = quantity;
        this.selectedPieces = (selectedPieces != null) ? selectedPieces : "";
    }

    public int getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public double getPrice() {
        return price;
    }

    public int getQuantity() {
        return quantity;
    }

    public String getSelectedPieces() {
        return selectedPieces;
    }

    public double getSubtotal() {
        return subtotalDecimal().doubleValue();
    }

    public BigDecimal subtotalDecimal() {
        return Money.round(BigDecimal.valueOf(price).multiply(BigDecimal.valueOf(quantity)));
    }

    @Override
    public String toString() {
        String text = quantity  +  "x Porcion extra de "  +  name +
        " ($"  +  String.format("%.2f", price)  +  " c/u) - Subtotal: $" +
        String.format("%.2f", getSubtotal());
        if (selectedPieces != null && !selectedPieces.isEmpty()) {
            text += "\n      -> Presa(s) extra elegida(s): "  +  selectedPieces;
        }
        return text;
    }
}
