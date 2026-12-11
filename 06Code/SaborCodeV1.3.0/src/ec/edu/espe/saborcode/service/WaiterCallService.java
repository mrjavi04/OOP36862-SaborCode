package ec.edu.espe.saborcode.service;

import ec.edu.espe.saborcode.dao.OperationsDAO;
import ec.edu.espe.saborcode.model.*;
import java.io.IOException;
import java.util.*;
import org.bson.Document;
import static com.mongodb.client.model.Filters.*;
import static com.mongodb.client.model.Sorts.*;
import static com.mongodb.client.model.Updates.*;
import static ec.edu.espe.saborcode.dao.OperationsDAO.*;

/**
 * SaborCodeV1.3.0
 * @author Anghelo Suntaxi, Daniel Sangoquiza, Denis Paucar, Codex, @ESPE
 */
public final class WaiterCallService {
    public static void call(Manager.Session user, int orderId, String reason) throws IOException {
        AuthorizationService.require(user, Permission.CALL_CREATE);
        AuthorizationService.requireOrder(user, orderId);
        OperationsDAO.prepareCollections();
        OperationsDAO.transaction(s -> {
            Document order = first("orders", s, and(eq("_id", orderId), eq("active", true), eq("paid", false)));
            if (order == null) {
                throw new IOException("Mesa cerrada.");
            }
            update("orders", s, eq("_id", orderId), inc("operationRevision", 1));
            if (first("waiterCalls", s, and(eq("orderId", orderId), ne("state", "DONE"))) != null) {
                throw new IOException("Ya tiene una solicitud de atención pendiente.");
            }
            if ("Solicitar cuenta".equals(reason)) {
                update("orders", s, eq("_id", orderId), set("paymentRequested", true));
            }
            insert("waiterCalls", s, new Document("_id", UUID.randomUUID().toString()).append("orderId", orderId).append("tableNumber", order.getInteger("tableNumber")).append("reason", reason).append("state", "PENDING").append("createdAt", new Date()));
            return null;
        });
    }

    public static List<Document> list(Manager.Session user) throws IOException {
        AuthorizationService.require(user, Permission.CALL_ATTEND);
        return OperationsDAO.list("waiterCalls", new Document(), ascending("createdAt"));
    }

    public static List<Document> mine(Manager.Session user) throws IOException {
        AuthorizationService.require(user, Permission.CALL_CREATE);
        if (user.getCustomerOrder() == null) {
            throw new IOException("Ingrese como cliente para consultar llamadas.");
        }
        return OperationsDAO.list("waiterCalls", eq("orderId", user.getCustomerOrder()), ascending("createdAt"));
    }

    public static void advance(Manager.Session user, String id, String expected) throws IOException {
        AuthorizationService.require(user, Permission.CALL_ATTEND);
        String next = switch (expected) {
            case "PENDING" -> "ATTENDING";
            case "ATTENDING" -> "DONE";
            default -> throw new IOException("Solicitud finalizada.");
        };
        if (update("waiterCalls", and(eq("_id", id), eq("state", expected)), combine(set("state", next), set("actor", user.getUsername()), set("updatedAt", new Date()))).getMatchedCount() != 1) {
            throw new IOException("La solicitud cambió. Actualice.");
        }
    }
}
