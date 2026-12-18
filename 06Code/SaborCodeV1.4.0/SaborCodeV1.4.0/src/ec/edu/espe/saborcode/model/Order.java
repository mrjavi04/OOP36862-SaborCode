package ec.edu.espe.saborcode.model;

import ec.edu.espe.saborcode.util.Money;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;

/**
 * SaborCodeV1.4.0
 * @author Anghelo Suntaxi, Daniel Sangoquiza, Denis Paucar, Codex, @ESPE
 */
public class Order {
    private final int id;
    private final int tableNumber;
    private final List<OrderDetail> details;
    private final List<Drink> drinks;
    private final List<Side> sides;
    private final List<ExtraPortion> extraPortions;
    private Tip tip;
    private boolean paid;

    public Order(int id, int tableNumber) {
        this.id = id;
        this.tableNumber = tableNumber;
        this.details = new ArrayList<>();
        this.drinks = new ArrayList<>();
        this.sides = new ArrayList<>();
        this.extraPortions = new ArrayList<>();
        this.tip = new Tip(0);
    }

    public void addDetail(OrderDetail detail) {
        requireOpen();
        if (detail != null) {
            details.add(copyDetail(detail));
        }
    }

    public void addDrink(Drink drink) {
        requireOpen();
        if (drink != null) {
            drinks.add(drink);
        }
    }

    public void addSide(Side side) {
        requireOpen();
        if (side != null) {
            sides.add(side);
        }
    }

    public void addExtraPortion(ExtraPortion extra) {
        requireOpen();
        if (extra != null) {
            extraPortions.add(extra);
        }
    }

    public void setTip(Tip tip) {
        requireOpen();
        this.tip = (tip != null) ? tip : new Tip(0);
    }

    private void requireOpen() {
        if (paid) {
            throw new IllegalStateException("El pedido ya fue pagado.");
        }
    }

    public BigDecimal subtotalDecimal() {
        BigDecimal subtotal = BigDecimal.ZERO;
        for (OrderDetail d : details) {
            subtotal = subtotal.add(d.subtotalDecimal());
        }
        for (Drink d : drinks) {
            subtotal = subtotal.add(d.subtotalDecimal());
        }
        for (ExtraPortion e : extraPortions) {
            subtotal = subtotal.add(e.subtotalDecimal());
        }
        return Money.round(subtotal);
    }

    public static final BigDecimal VAT_RATE = new BigDecimal("0.15");

    public BigDecimal taxBaseDecimal() {
        return subtotalDecimal().divide(BigDecimal.ONE.add(VAT_RATE), 2, RoundingMode.HALF_UP);
    }

    public BigDecimal vatDecimal() {
        return subtotalDecimal().subtract(taxBaseDecimal());
    }

    public BigDecimal tipDecimal() {
        return tip.amount(subtotalDecimal());
    }

    public BigDecimal totalDecimal() {
        return subtotalDecimal().add(tipDecimal());
    }

    public double calculateSubtotal() {
        return subtotalDecimal().doubleValue();
    }

    public double calculateTotal() {
        return totalDecimal().doubleValue();
    }

    public boolean isPaid() {
        return paid;
    }

    public void setPaid(boolean paid) {
        if (this.paid && !paid) {
            throw new IllegalStateException("El pedido ya fue pagado.");
        }
        this.paid = paid;
    }

    private static OrderDetail copyDetail(OrderDetail item) {
        Dish d = item.getDish();
        return new OrderDetail(new Dish(d.getId(), d.getName(), d.getPrice(), d.getDescription()),
            item.getQuantity(), item.getSelectedPieces(), item.getRemovedIngredients(), item.getUnitSummary());
    }

    public int getId() {
        return id;
    }

    public int getTableNumber() {
        return tableNumber;
    }

    public List<OrderDetail> getDetails() {
        return details.stream().map(Order::copyDetail).toList();
    }

    public List<Drink> getDrinks() {
        return List.copyOf(drinks);
    }

    public List<Side> getSides() {
        return List.copyOf(sides);
    }

    public List<ExtraPortion> getExtraPortions() {
        return List.copyOf(extraPortions);
    }

    public void removeItem(String kind, int index) {
        requireOpen();
        switch (kind) {
            case StorageKeys.DETAILS -> details.remove(index);
            case StorageKeys.DRINKS -> drinks.remove(index);
            case StorageKeys.SIDES -> sides.remove(index);
            case StorageKeys.EXTRA_PORTIONS -> extraPortions.remove(index);
            default -> throw new IllegalArgumentException("Categoría inválida.");
        }
    }

    public boolean isEmpty() {
        return details.isEmpty() && drinks.isEmpty() && sides.isEmpty() && extraPortions.isEmpty();
    }

    public Tip getTip() {
        return tip;
    }
}
