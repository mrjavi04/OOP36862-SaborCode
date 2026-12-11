package ec.edu.espe.saborcode.model;

import java.util.ArrayList;
import java.util.List;

/**
 * SaborCodeV1.3.0
 * @author Anghelo Suntaxi, Daniel Sangoquiza, Denis Paucar, Codex, @ESPE
 */
public class Chef {
    private String name;

    public Chef(String name) {
        this.name =(name != null && !name.trim().isEmpty()) ? name : "Cocina";
    }

    public String getName() {
        return name;
    }

    public List<Order> getActiveOrders(List<Table> restaurantTables) {
        List<Order> activeOrders = new ArrayList<>();
        if (restaurantTables == null) {
            return activeOrders;
        }
        for (Table t : restaurantTables) {
            if ("Ocupada".equals(t.getStatus()) && t.getCurrentOrder() != null) {
                activeOrders.add(t.getCurrentOrder());
            }
        }
        return activeOrders;
    }

    public List<Table> getOccupiedTables(List<Table> restaurantTables) {
        List<Table> occupied = new ArrayList<>();
        if (restaurantTables == null) {
            return occupied;
        }
        for (Table t : restaurantTables) {
            if ("Ocupada".equals(t.getStatus())) {
                occupied.add(t);
            }
        }
        return occupied;
    }

    public boolean releaseTableByNumber(List<Table> restaurantTables, int tableNumber) {
        if (restaurantTables == null || tableNumber < 1 || tableNumber > restaurantTables.size()) {
            return false;
        }
        Table target = restaurantTables.get(tableNumber - 1);
        if ("Ocupada".equals(target.getStatus())) {
            target.releaseTable();
            return true;
        }
        return false;
    }
}
