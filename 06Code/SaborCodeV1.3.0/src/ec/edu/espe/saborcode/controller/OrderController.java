package ec.edu.espe.saborcode.controller;

import ec.edu.espe.saborcode.dao.RestaurantDAO;
import ec.edu.espe.saborcode.model.*;
import ec.edu.espe.saborcode.service.*;
import java.io.IOException;
import java.util.List;
import org.bson.Document;

/**
 * SaborCodeV1.3.0
 * @author Anghelo Suntaxi, Daniel Sangoquiza, Denis Paucar, Codex, @ESPE
 */
public final class OrderController {
    private final Manager.Session session;
    public OrderController(Manager.Session session) {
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
        return OrderService.open(session, table);
    }

    public String tableCode(int id) throws IOException {
        return OrderService.tableCode(session, id);
    }

    public int submit(int accountId, List<CartLine> cart) throws IOException {
        return OrderService.submit(session, accountId, cart);
    }

    public void remove(Order order, String kind, int index) throws IOException {
        OrderService.remove(session, order, kind, index);
    }

    public void pay(Order order) throws IOException {
        OrderService.pay(session, order);
    }

    public void release(Order order) throws IOException {
        OrderService.release(session, order);
    }

    public void call(int order, String reason) throws IOException {
        WaiterCallService.call(session, order, reason);
    }

    public List<Document> calls() throws IOException {
        return session.getCustomerOrder() == null?WaiterCallService.list(session):WaiterCallService.mine(session);
    }
}
