package ec.edu.espe.saborcode.model;

import ec.edu.espe.saborcode.util.Money;
import java.math.BigDecimal;

/**
 * SaborCodeV1.4.0
 * @author Anghelo Suntaxi, Daniel Sangoquiza, Denis Paucar, Codex, @ESPE
 */

public class OrderDetail {
    private final Dish dish;
    private final int quantity;
    private final String selectedPieces;
    private final String removedIngredients;
    private final String unitSummary;

    public OrderDetail(Dish dish, int quantity) {
        this(dish, quantity, "", "", "");
    }

    public OrderDetail(Dish dish, int quantity, String selectedPieces) {
        this(dish, quantity, selectedPieces, "", "");
    }

    public OrderDetail(Dish dish, int quantity, String selectedPieces, String removedIngredients) {
        this(dish, quantity, selectedPieces, removedIngredients, "");
    }

    public OrderDetail(Dish dish, int quantity, String selectedPieces, String removedIngredients, String unitSummary) {
        this.dish = dish;
        if (quantity < 1) {
            throw new IllegalArgumentException("La cantidad debe ser mayor que cero.");
        }
        this.quantity = quantity;
        this.selectedPieces = (selectedPieces != null) ? selectedPieces : "";
        this.removedIngredients = (removedIngredients != null) ? removedIngredients : "";
        this.unitSummary = (unitSummary != null) ? unitSummary : "";
    }

    public Dish getDish() {
        return dish;
    }

    public int getQuantity() {
        return quantity;
    }

    public String getSelectedPieces() {
        return selectedPieces;
    }

    public String getRemovedIngredients() {
        return removedIngredients;
    }

    public String getUnitSummary() {
        return unitSummary;
    }

    public double getSubtotal() {
        return subtotalDecimal().doubleValue();
    }

    public BigDecimal subtotalDecimal() {
        return Money.round(BigDecimal.valueOf(dish.getPrice()).multiply(BigDecimal.valueOf(quantity)));
    }

    @Override
    public String toString() {
        String text = quantity  +  "x "  +  dish.getName() +
        " ($"  +  String.format("%.2f", dish.getPrice())  +  " c/u) - Subtotal: $" +
        String.format("%.2f", getSubtotal());
        if (unitSummary != null && !unitSummary.isEmpty()) {
            text += unitSummary;
        } else {
            if (selectedPieces != null && !selectedPieces.isEmpty()) {
                text += "\n      -> Presa(s) elegida(s): "  +  selectedPieces;
            }
            if (removedIngredients != null && !removedIngredients.isEmpty()) {
                text += "\n      -> Sin: "  +  removedIngredients;
            }
        }
        return text;
    }
}
