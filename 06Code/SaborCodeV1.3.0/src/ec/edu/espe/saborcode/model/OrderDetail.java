package ec.edu.espe.saborcode.model;

/**
 * SaborCodeV1.3.0
 * @author Anghelo Suntaxi, Daniel Sangoquiza, Denis Paucar, Codex, @ESPE
 */

public class OrderDetail {
    private Dish dish;
    private int quantity;
    private String selectedPieces;
    private String removedIngredients;
    private String unitSummary;

    public OrderDetail(Dish dish, int quantity) {
        this.dish = dish;
        if (quantity < 1) throw new IllegalArgumentException("La cantidad debe ser mayor que cero.");
        this.quantity = quantity;
        this.selectedPieces = "";
        this.removedIngredients = "";
        this.unitSummary = "";
    }

    public OrderDetail(Dish dish, int quantity, String selectedPieces) {
        this.dish = dish;
        if (quantity < 1) throw new IllegalArgumentException("La cantidad debe ser mayor que cero.");
        this.quantity = quantity;
        this.selectedPieces =(selectedPieces != null) ? selectedPieces : "";
        this.removedIngredients = "";
        this.unitSummary = "";
    }

    public OrderDetail(Dish dish, int quantity, String selectedPieces, String removedIngredients) {
        this.dish = dish;
        if (quantity < 1) throw new IllegalArgumentException("La cantidad debe ser mayor que cero.");
        this.quantity = quantity;
        this.selectedPieces =(selectedPieces != null) ? selectedPieces : "";
        this.removedIngredients =(removedIngredients != null) ? removedIngredients : "";
        this.unitSummary = "";
    }

    public OrderDetail(Dish dish, int quantity, String selectedPieces, String removedIngredients, String unitSummary) {
        this.dish = dish;
        if (quantity < 1) throw new IllegalArgumentException("La cantidad debe ser mayor que cero.");
        this.quantity = quantity;
        this.selectedPieces =(selectedPieces != null) ? selectedPieces : "";
        this.removedIngredients =(removedIngredients != null) ? removedIngredients : "";
        this.unitSummary =(unitSummary != null) ? unitSummary : "";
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

    public java.math.BigDecimal subtotalDecimal() {
        return ec.edu.espe.saborcode.util.Money.round(java.math.BigDecimal.valueOf(dish.getPrice()).multiply(java.math.BigDecimal.valueOf(quantity)));
    }

    @Override
    public String toString() {
        String text = quantity + "x " + dish.getName() +
        " ($" + String.format("%.2f", dish.getPrice()) + " c/u) - Subtotal: $" +
        String.format("%.2f", getSubtotal());
        if (unitSummary != null && !unitSummary.isEmpty()) {
            text += unitSummary;
        } else {
            if (selectedPieces != null && !selectedPieces.isEmpty()) {
                text += "\n      -> Presa(s) elegida(s): " + selectedPieces;
            }
            if (removedIngredients != null && !removedIngredients.isEmpty()) {
                text += "\n      -> Sin: " + removedIngredients;
            }
        }
        return text;
    }
}
