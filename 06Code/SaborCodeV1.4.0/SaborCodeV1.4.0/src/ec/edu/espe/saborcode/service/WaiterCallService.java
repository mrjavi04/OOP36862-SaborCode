package ec.edu.espe.saborcode.service;

import ec.edu.espe.saborcode.dao.OperationsDAO;
import ec.edu.espe.saborcode.dao.OperationsRepository;
import ec.edu.espe.saborcode.model.Manager;
import ec.edu.espe.saborcode.model.Permission;
import ec.edu.espe.saborcode.model.StorageKeys;
import ec.edu.espe.saborcode.model.WorkflowStates;
import java.io.IOException;
import java.util.Date;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import org.bson.Document;
import static com.mongodb.client.model.Filters.and;
import static com.mongodb.client.model.Filters.eq;
import static com.mongodb.client.model.Filters.ne;
import static com.mongodb.client.model.Sorts.ascending;
import static com.mongodb.client.model.Updates.combine;
import static com.mongodb.client.model.Updates.inc;
import static com.mongodb.client.model.Updates.set;


/**
 * SaborCodeV1.4.0
 * @author Anghelo Suntaxi, Daniel Sangoquiza, Denis Paucar, Codex, @ESPE
 */
public final class WaiterCallService {
    private final OperationsRepository repository;

    public WaiterCallService() {
        this(new OperationsDAO());
    }

    public WaiterCallService(OperationsRepository repository) {
        this.repository = Objects.requireNonNull(repository);
    }

    public void call(Manager.Session user, int orderId, String reason) throws IOException {
        AuthorizationService.require(user, Permission.CALL_CREATE);
        AuthorizationService.requireOrder(user, orderId);
        repository.prepareCollections();
        repository.transaction(s -> {
            Document order = repository.first(StorageKeys.ORDERS, s, and(eq("_id", orderId), eq("active", true), eq("paid", false)));
            if (order == null) {
                throw new IOException("Mesa cerrada.");
            }
            repository.update(StorageKeys.ORDERS, s, eq("_id", orderId), inc("operationRevision", 1));
            if (repository.first(StorageKeys.WAITER_CALLS, s, and(eq("orderId", orderId), ne("state", WorkflowStates.DONE))) != null) {
                throw new IOException("Ya tiene una solicitud de atención pendiente.");
            }
            if ("Solicitar cuenta".equals(reason)) {
                repository.update(StorageKeys.ORDERS, s, eq("_id", orderId), set("paymentRequested", true));
            }
            repository.insert(StorageKeys.WAITER_CALLS, s, new Document("_id", UUID.randomUUID().toString()).append("orderId", orderId).append("tableNumber", order.getInteger("tableNumber")).append("reason", reason).append("state", WorkflowStates.PENDING).append("createdAt", new Date()));
            return null;
        });
    }

    public List<Document> list(Manager.Session user) throws IOException {
        AuthorizationService.require(user, Permission.CALL_ATTEND);
        return repository.list(StorageKeys.WAITER_CALLS, new Document(), ascending("createdAt"));
    }

    public List<Document> mine(Manager.Session user) throws IOException {
        AuthorizationService.require(user, Permission.CALL_CREATE);
        if (user.getCustomerOrder() == null) {
            throw new IOException("Ingrese como cliente para consultar llamadas.");
        }
        return repository.list(StorageKeys.WAITER_CALLS, eq("orderId", user.getCustomerOrder()), ascending("createdAt"));
    }

    public void advance(Manager.Session user, String id, String expected) throws IOException {
        AuthorizationService.require(user, Permission.CALL_ATTEND);
        String next = switch (expected) {
            case WorkflowStates.PENDING -> WorkflowStates.ATTENDING;
            case WorkflowStates.ATTENDING -> WorkflowStates.DONE;
            default -> throw new IOException("Solicitud finalizada.");
        };
        if (repository.update(StorageKeys.WAITER_CALLS, and(eq("_id", id), eq("state", expected)), combine(set("state", next), set("actor", user.getUsername()), set("updatedAt", new Date()))).getMatchedCount() != 1) {
            throw new IOException("La solicitud cambió. Actualice.");
        }
    }
}
