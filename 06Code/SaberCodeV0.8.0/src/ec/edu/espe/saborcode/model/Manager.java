
package ec.edu.espe.saborcode.model;

import java.util.ArrayList;
import java.util.List;
/**
 *
 * @author USUARIO
 */
public class Manager {
    private String name;

    public Manager(String name) {
        this.name = (name != null && !name.trim().isEmpty()) ? name : "Manager";
    }

    public String getName() {
        return name;
    }

    public List<Order> collectAllOrders(List<Order> completedOrdersToday, List<Table> restaurantTables) {
        List<Order> combined = new ArrayList<>();
        if (completedOrdersToday != null) {
            combined.addAll(completedOrdersToday);
        }
        if (restaurantTables != null) {
            for (Table t : restaurantTables) {
                if (t.getCurrentOrder() != null && !combined.contains(t.getCurrentOrder())) {
                    combined.add(t.getCurrentOrder());
                }
            }
        }
        return combined;
    }

    public double calculateSubtotalSum(List<Order> orders) {
        double sum = 0.0;
        if (orders == null) {
            return sum;
        }
        for (Order o : orders) {
            sum += o.calculateSubtotal();
        }
        return sum;
    }

    public double calculateTotalSum(List<Order> orders) {
        double sum = 0.0;
        if (orders == null) {
            return sum;
        }
        for (Order o : orders) {
            sum += o.calculateTotal();
        }
        return sum;
    }

    public String generateDailySalesCSV(List<Order> orders) {
        return FileManager.exportDailySalesToCSV(orders);
    }
}
