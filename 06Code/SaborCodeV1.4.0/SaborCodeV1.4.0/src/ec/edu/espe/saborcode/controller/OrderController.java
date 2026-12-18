package ec.edu.espe.saborcode.controller;

import ec.edu.espe.saborcode.dao.RestaurantDAO;
import ec.edu.espe.saborcode.model.CartLine;
import ec.edu.espe.saborcode.model.Manager;
import ec.edu.espe.saborcode.model.Order;
import ec.edu.espe.saborcode.model.Permission;
import ec.edu.espe.saborcode.model.Table;
import ec.edu.espe.saborcode.service.AuthorizationService;
import ec.edu.espe.saborcode.service.OrderService;
import ec.edu.espe.saborcode.service.WaiterCallService;
import java.io.IOException;
import java.util.List;
import java.util.Objects;
import org.bson.Document;

/**
 * SaborCodeV1.4.0
 * @author Anghelo Suntaxi, Daniel Sangoquiza, Denis Paucar, Codex, @ESPE
 */
public final class OrderController {
    private final OrderService orderService;
    private final WaiterCallService waiterCallService;

    private final Manager.Session session;
    public OrderController(Manager.Session session) {
        this(session, new OrderService(), new WaiterCallService());
    }

    public OrderController(Manager.Session session, OrderService orderService, WaiterCallService waiterCallService) {
        this.orderService = Objects.requireNonNull(orderService);
        this.waiterCallService = Objects.requireNonNull(waiterCallService);
        this.session = session;
    }

    public List<Table> tables() throws IOException {
        if (session != null && session.getCustomerOrder() != null) {
            AuthorizationService.require(session, Permission.ORDER_VIEW);
            return RestaurantDAO.loadCustomerTable(session.getCustomerOrder());
        }
        AuthorizationService.require(session, Permission.TABLE_VIEW);
        return RestaurantDAO.loadCloudTables();
    }

    public String open(int table) throws IOException {
        return orderService.open(session, table);
    }

    public String tableCode(int id) throws IOException {
        return orderService.tableCode(session, id);
    }

    public int submit(int accountId, List<CartLine> cart) throws IOException {
        return orderService.submit(session, accountId, cart);
    }

    public void remove(Order order, String kind, int index) throws IOException {
        orderService.remove(session, order, kind, index);
    }

    public void pay(Order order) throws IOException {
        orderService.pay(session, order);
    }

    public void release(Order order) throws IOException {
        orderService.release(session, order);
    }

    public void call(int order, String reason) throws IOException {
        waiterCallService.call(session, order, reason);
    }

    public List<Document> calls() throws IOException {
        return session.getCustomerOrder() == null ? waiterCallService.list(session):waiterCallService.mine(session);
    }
}
