<<<<<<< HEAD:06Code/SaberCodeV0.8.0/src/ec/edu/espe/saborcode/model/Order.java
package ec.edu.espe.saborcode.model;

import java.util.ArrayList;
import java.util.List;

/**
 *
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
        if (detail != null) {
            details.add(detail);
        }
    }

    public void addDrink(Drink drink) {
        if (drink != null) {
            drinks.add(drink);
        }
    }

    public void addSide(Side side) {
        if (side != null) {
            sides.add(side);
        }
    }

    public void addExtraPortion(ExtraPortion extra) {
        if (extra != null) {
            extraPortions.add(extra);
        }
    }

    public void setTip(Tip tip) {
        this.tip = (tip != null) ? tip : new Tip(0);
    }

    public double calculateSubtotal() {
        double subtotal = 0;
        for (OrderDetail d : details) {
            subtotal += d.getSubtotal();
        }
        for (Drink dr : drinks) {
            subtotal += dr.getSubtotal();
        }
        for (ExtraPortion ep : extraPortions) {
            subtotal += ep.getSubtotal();
        }
        return subtotal;
    }

    public double calculateTotal() {
        double subtotal = calculateSubtotal();
        double tipAmount = (tip != null) ? tip.calculateTipAmount(subtotal) : 0.0;
        return subtotal + tipAmount;
    }

    public boolean isPaid() { return paid; }
    public void setPaid(boolean paid) { this.paid = paid; }

    public int getId() { return id; }
    public int getTableNumber() { return tableNumber; }
    public List<OrderDetail> getDetails() { return details; }
    public List<Drink> getDrinks() { return drinks; }
    public List<Side> getSides() { return sides; }
    public List<ExtraPortion> getExtraPortions() { return extraPortions; }
    public Tip getTip() { return tip; }
=======
package ec.edu.espe.saborcode.model;

import java.util.ArrayList;
import java.util.List;

/**
 *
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
        if (detail != null) {
            details.add(detail);
        }
    }

    public void addDrink(Drink drink) {
        if (drink != null) {
            drinks.add(drink);
        }
    }

    public void addSide(Side side) {
        if (side != null) {
            sides.add(side);
        }
    }

    public void addExtraPortion(ExtraPortion extra) {
        if (extra != null) {
            extraPortions.add(extra);
        }
    }

    public void setTip(Tip tip) {
        this.tip = (tip != null) ? tip : new Tip(0);
    }

    public double calculateSubtotal() {
        double subtotal = 0;
        for (OrderDetail d : details) {
            subtotal += d.getSubtotal();
        }
        for (Drink dr : drinks) {
            subtotal += dr.getSubtotal();
        }
        for (ExtraPortion ep : extraPortions) {
            subtotal += ep.getSubtotal();
        }
        return subtotal;
    }

    public double calculateTotal() {
        double subtotal = calculateSubtotal();
        double tipAmount = (tip != null) ? tip.calculateTipAmount(subtotal) : 0.0;
        return subtotal + tipAmount;
    }

    public int getId() { return id; }
    public int getTableNumber() { return tableNumber; }
    public List<OrderDetail> getDetails() { return details; }
    public List<Drink> getDrinks() { return drinks; }
    public List<Side> getSides() { return sides; }
    public List<ExtraPortion> getExtraPortions() { return extraPortions; }
    public Tip getTip() { return tip; }
>>>>>>> 1cdf3b44236706646c844ddf1d0d5c7dfae87974:06Code/SaberCodeV1.0.0/src/ec/edu/espe/saborcode/model/Order.java
}