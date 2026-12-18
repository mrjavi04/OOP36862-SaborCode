package ec.edu.espe.saborcode.model;

/**
 * SaborCodeV1.4.0
 * @author Anghelo Suntaxi, Daniel Sangoquiza, Denis Paucar, Codex, @ESPE
 */
public class Table {
    private int tableNumber;
    private int capacity;
    private TableStatus status;
    private Order currentOrder;

    public Table(int tableNumber, int capacity) {
        this.tableNumber = tableNumber;
        this.capacity = capacity;
        this.status = TableStatus.FREE;
        this.currentOrder = null;
    }

    public int getTableNumber() {
        return tableNumber;
    }

    public int getCapacity() {
        return capacity;
    }

    public String getStatus() {
        return status.label();
    }

    public void setStatus(String status) {
        this.status = TableStatus.fromLabel(status);
    }

    public Order getCurrentOrder() {
        return currentOrder;
    }

    public void occupyTable(Order order) {
        if (currentOrder != null || status != TableStatus.FREE) {
            throw new IllegalStateException("Mesa ocupada.");
        }
        if (order == null || order.getTableNumber() != tableNumber) {
            throw new IllegalArgumentException("Pedido no corresponde a la mesa.");
        }
        this.status = TableStatus.OCCUPIED;
        this.currentOrder = order;
    }

    public void releaseTable() {
        this.status = TableStatus.FREE;
        this.currentOrder = null;
    }

    @Override
    public String toString() {
        return "Mesa "  +  tableNumber  +  " - Capacidad: "  +  capacity  +  " | Estado: "  +  status.label();
    }
}
