package ec.edu.espe.saborcode.model;

import java.util.ArrayList;
import java.math.BigDecimal;
import java.math.RoundingMode;
import ec.edu.espe.saborcode.util.Money;
import java.util.List;

/**
 * SaborCodeV1.3.0
 * @author Anghelo Suntaxi, Daniel Sangoquiza, Denis Paucar, Codex, @ESPE
 */
public class Order {
    private int id;
    private int tableNumber;
    private List<OrderDetail> details;
    private List<Drink> drinks;
    private List<Side> sides;
    private List<ExtraPortion> extraPortions;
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
            details.add(detail);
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
        this.tip =(tip != null) ? tip : new Tip(0);
    }

    private void requireOpen() {
        if (paid) throw new IllegalStateException("El pedido ya fue pagado.");
    }

    public BigDecimal subtotalDecimal() {
        BigDecimal subtotal = BigDecimal.ZERO;
        for (OrderDetail d : details) subtotal = subtotal.add(d.subtotalDecimal());
        for (Drink d : drinks) subtotal = subtotal.add(d.subtotalDecimal());
        for (ExtraPortion e : extraPortions) subtotal = subtotal.add(e.subtotalDecimal());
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
        if (this.paid && !paid) throw new IllegalStateException("El pedido ya fue pagado.");
        if (paid && !this.paid) {
            details = new ArrayList<>(details.stream().map(Order::copyDetail).toList());
            drinks = new ArrayList<>(drinks);
            sides = new ArrayList<>(sides);
            extraPortions = new ArrayList<>(extraPortions);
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
        return paid ? details.stream().map(Order::copyDetail).toList() : details;
    }

    public List<Drink> getDrinks() {
        return paid ? java.util.Collections.unmodifiableList(drinks) : drinks;
    }

    public List<Side> getSides() {
        return paid ? java.util.Collections.unmodifiableList(sides) : sides;
    }

    public List<ExtraPortion> getExtraPortions() {
        return paid ? java.util.Collections.unmodifiableList(extraPortions) : extraPortions;
    }

    public Tip getTip() {
        return tip;
    }
}
