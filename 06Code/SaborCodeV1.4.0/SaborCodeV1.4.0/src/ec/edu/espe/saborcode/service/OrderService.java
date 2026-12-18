package ec.edu.espe.saborcode.service;

import com.mongodb.client.ClientSession;
import ec.edu.espe.saborcode.dao.OperationsDAO;
import ec.edu.espe.saborcode.dao.OperationsRepository;
import ec.edu.espe.saborcode.dao.RestaurantDAO;
import ec.edu.espe.saborcode.model.CartLine;
import ec.edu.espe.saborcode.model.Manager;
import ec.edu.espe.saborcode.model.Order;
import ec.edu.espe.saborcode.model.Permission;
import ec.edu.espe.saborcode.model.StorageKeys;
import ec.edu.espe.saborcode.model.UnitSelection;
import ec.edu.espe.saborcode.model.WorkflowStates;
import ec.edu.espe.saborcode.util.Money;
import java.io.IOException;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;
import java.util.UUID;
import org.bson.Document;
import static com.mongodb.client.model.Filters.and;
import static com.mongodb.client.model.Filters.eq;
import static com.mongodb.client.model.Filters.ne;
import static com.mongodb.client.model.Filters.nin;
import static com.mongodb.client.model.Filters.or;
import static com.mongodb.client.model.Sorts.ascending;
import static com.mongodb.client.model.Updates.combine;
import static com.mongodb.client.model.Updates.inc;
import static com.mongodb.client.model.Updates.set;
import static com.mongodb.client.model.Updates.unset;
import static ec.edu.espe.saborcode.util.QuantityUtil.scaled;
import static ec.edu.espe.saborcode.util.QuantityUtil.stored;

/**
 * SaborCodeV1.4.0
 * @author Anghelo Suntaxi, Daniel Sangoquiza, Denis Paucar, Codex, @ESPE
 */
public final class OrderService {
    private final OperationsRepository repository;
    private final CatalogService catalogService;
    private final InventoryService inventoryService;

    public OrderService() {
        this(new OperationsDAO());
    }

    public OrderService(OperationsRepository repository) {
        this.repository = Objects.requireNonNull(repository);
        this.catalogService = new CatalogService(repository);
        this.inventoryService = new InventoryService(repository);
    }

    private static final SecureRandom CODE_RANDOM = new SecureRandom();
    private static final List<String> KINDS = List.of(StorageKeys.DETAILS, StorageKeys.EXTRA_PORTIONS, StorageKeys.DRINKS, StorageKeys.SIDES);
    private Document current(ClientSession s, int id) throws IOException {
        Document d = repository.first(StorageKeys.ORDERS, s, and(eq("_id", id), eq("active", true), eq("paid", false)));
        if (d == null) {
            throw new IOException("La cuenta ya no está abierta.");
        }
        return d;
    }

    private void touch(ClientSession s, int id) throws IOException {
        if (repository.update(StorageKeys.ORDERS, s, and(eq("_id", id), eq("active", true), eq("paid", false)), combine(inc("operationRevision", 1), set("updatedAt", new Date()))).getMatchedCount() != 1) {
            throw new IOException("Cuenta cerrada.");
        }
    }

    private static List<Document> items(Document d, String kind) {
        return new ArrayList<>(d.getList(kind, Document.class));
    }

    private static List<Document> normalizeItems(List<Document> values) {
        return values.stream().map(value -> {
            Document copy = new Document(value);
            if (copy.get("price") != null) {
                copy.put("price", Money.stored(Money.decimal(copy.get("price"))));
            }
            if (copy.get("dish") instanceof Document dish) {
                Document normalized = new Document(dish);
                if (dish.get("price") != null) {
                    normalized.put("price", Money.stored(Money.decimal(dish.get("price"))));
                }
                copy.put("dish", normalized);
            }
            return copy;
        }).toList();
    }

    private static void compare(Document current, Document next, String kind, int index, boolean adding) throws IOException {
        for (String k : KINDS) {
            List<Document> a = items(current, k), b = items(next, k);
            if (k.equals(kind)) {
                if (adding) {
                    if (index != b.size()-1) {
                        throw new IOException("Artículo inválido.");
                    }
                    b.remove(index);
                } else {
                    if (index<0 || index >= a.size()) {
                        throw new IOException("Artículo no encontrado.");
                    }
                    a.remove(index);
                }
            }
            if (!normalizeItems(a).equals(normalizeItems(b))) {
                throw new IOException("La cuenta cambió en otra computadora. Vuelva a consultar.");
            }
        }
    }

    public String open(Manager.Session user, int table) throws IOException {
        AuthorizationService.require(user, Permission.TABLE_MANAGE);
        return openDiner(table).getString("customerCode");
    }

    private Document openDiner(int table) throws IOException {
        RestaurantDAO.loadCloudTables();
        repository.prepareCollections();
        String token = UUID.randomUUID().toString().replace("-", "");
        return repository.transaction(s -> {
            if (repository.update(StorageKeys.TABLES, s, and(eq("_id", table), ne("active", false)), inc("operationRevision", 1)).getMatchedCount() != 1) {
                throw new IOException("Mesa no existe.");
            }
            if (repository.first(StorageKeys.ORDERS, s, and(eq("tableNumber", table), eq("active", true))) != null) {
                throw new IOException("Mesa ocupada.");
            }
            int id = repository.sequence(s, "orders_sequence");
            Order o = new Order(id, table);
            String code = newCustomerCode(s, table);
            Document account = RestaurantDAO.orderDocument(o).append("_id", id).append("active", true).append("paid", false).append("customerToken", token).append("customerCode", code).append("createdAt", new Date()).append("updatedAt", new Date());
            repository.insert(StorageKeys.ORDERS, s, account);
            return account;
        });
    }

    private String newCustomerCode(ClientSession session, int table) throws IOException {
        for (int attempt = 0; attempt < 100; attempt++) {
            String code = Integer.toString(100_000  +  CODE_RANDOM.nextInt(900_000));
            if (repository.first(StorageKeys.ORDERS, session, and(eq("customerCode", code),
                    or(eq("tableNumber", table), and(eq("active", true), eq("paid", false))))) == null) {
                return code;
            }
        }
        throw new IOException("No se pudo generar un código de mesa. Intente nuevamente.");
    }

    public String tableCode(Manager.Session user, int id) throws IOException {
        AuthorizationService.require(user, Permission.TABLE_MANAGE);
        repository.prepareCollections();
        return repository.transaction(s -> {
            Document d = current(s, id);
            String code = d.getString("customerCode");
            if (code == null || !code.matches("[0-9]{6}")) {
                code = newCustomerCode(s, d.getInteger("tableNumber"));
                repository.update(StorageKeys.ORDERS, s, eq("_id", id), combine(set("customerCode", code),
                        set("customerCodeFailures", 0), unset("customerCodeLockedUntil")));
            }
            if (d.getString("customerToken") == null || d.getString("customerToken").isBlank()) {
                repository.update(StorageKeys.ORDERS, s, eq("_id", id), set("customerToken", UUID.randomUUID().toString().replace("-", "")));
            }
            return code;
        });
    }

    public int submit(Manager.Session user, int accountId, List<CartLine> cart) throws IOException {
        AuthorizationService.require(user, Permission.ORDER_ADD);
        AuthorizationService.requireOrder(user, accountId);
        repository.prepareCollections();
        List<CartLine> lines = List.copyOf(cart);
        if (lines.isEmpty()) {
            throw new IOException("Agregue productos antes de confirmar.");
        }
        return repository.transaction(s -> {
            Document old = current(s, accountId);
            if (!user.matchesAccount(old)) {
                throw new IOException("La sesión de mesa finalizó.");
            }
            Order order = RestaurantDAO.toOrder(old);
            List<Document> entries = new ArrayList<>();
            Map<String, Long> total = new TreeMap<>();
            for (CartLine line : lines) {
                String kind = line.kind();
                line.append(order);
                Document snapshot = RestaurantDAO.orderDocument(order);
                List<Document> values = items(snapshot, kind);
                int index = values.size()-1;
                Document item = values.get(index);
                if (!Objects.equals(item.getInteger("quantity"), line.quantity())) {
                    throw new IOException("Cantidad de producto inválida.");
                }
                catalogService.requireAvailable(s, kind, line.productId(), line.units(), item);
                Map<String, Long> amounts = inventoryService.requirements(s, kind + ":" + line.productId(), line.units());
                amounts.forEach((k, v) -> total.merge(k, v, Math::addExact));
                List<String> selectedPieces = line.units().stream().map(UnitSelection::piece).filter(Objects::nonNull).filter(v -> !v.isBlank()).distinct().toList();
                List<String> selectedSides = line.units().stream().flatMap(u -> u.sides().keySet().stream()).distinct().toList();
                entries.add(new Document("kind", kind).append("index", index).append("description", line.label()).append("reserved", reservation(amounts))
                    .append("selectedPieces", selectedPieces).append("selectedSides", selectedSides));
            }
            int ticket = repository.sequence(s, "kitchen_sequence");
            for (var e : total.entrySet()) {
                inventoryService.change(s, e.getKey(), -e.getValue(), "RESERVA", ticket, user.getUsername());
            }
            repository.update(StorageKeys.ORDERS, s, eq("_id", accountId), combine(new Document("$set", RestaurantDAO.orderDocument(order)), set("updatedAt", new Date()), inc("operationRevision", 1)));
            repository.insert(StorageKeys.KITCHEN_ORDERS, s, new Document("_id", ticket).append("orderId", accountId).append("tableNumber", order.getTableNumber()).append("lines", entries).append("description", description(entries)).append("state", WorkflowStates.PENDING).append("reserved", reservation(total)).append("createdAt", new Date()).append("actor", user.getUsername()));
            return ticket;
        });
    }

    private static List<Document> reservation(Map<String, Long> amounts) {
        return amounts.entrySet().stream().map(e -> new Document("ingredient", e.getKey()).append("quantity", stored(e.getValue()))).toList();
    }

    private static String description(List<Document> entries) {
        return String.join("\n", entries.stream().map(d -> d.getString("description")).toList());
    }

    private static Map<String, Long> sumReservations(List<Document> entries) {
        Map<String, Long> result = new TreeMap<>();
        for (Document entry : entries) {
            for (Document r : entry.getList("reserved", Document.class, List.of())) {
                result.merge(r.getString("ingredient"), scaled(r.get("quantity")), Math::addExact);
            }
        }
        return result;
    }

    public void remove(Manager.Session user, Order order, String kind, int index) throws IOException {
        AuthorizationService.require(user, Permission.ORDER_CANCEL);
        AuthorizationService.requireOrder(user, order.getId());
        repository.prepareCollections();
        Document next = RestaurantDAO.orderDocument(order);
        repository.transaction(s -> {
            Document old = current(s, order.getId());
            compare(old, next, kind, index, false);
            List<Document> tickets = repository.list(StorageKeys.KITCHEN_ORDERS, s, and(eq("orderId", order.getId()), ne("state", WorkflowStates.CANCELLED)), ascending("_id"));
            Document target = null, removed = null;
            for (Document ticket : tickets) {
                List<Document> lines = ticket.getList("lines", Document.class);
                if (lines == null) {
                    if (kind.equals(ticket.getString("kind")) && Objects.equals(index, ticket.getInteger("index"))) {
                        target = ticket;
                        removed = ticket;
                        break;
                    }
                } else {
                    for (Document line : lines) {
                        if (kind.equals(line.getString("kind")) && Objects.equals(index, line.getInteger("index"))) {
                            target = ticket;
                            removed = line;
                            break;
                        }
                    }
                }
                if (target != null) {
                    break;
                }
            }
            if (target == null) {
                throw new IOException("Artículo sin reserva asociada.");
            }
            if (!WorkflowStates.PENDING.equals(target.getString("state"))) {
                throw new IOException("Solo se cancela un artículo antes de iniciar la preparación de su orden.");
            }
            int id = target.getInteger("_id");
            for (Document r : removed.getList("reserved", Document.class, List.of())) {
                inventoryService.change(s, r.getString("ingredient"), scaled(r.get("quantity")), "DEVOLUCION", id, user.getUsername());
            }
            for (Document ticket : tickets) {
                boolean same = Objects.equals(ticket.getInteger("_id"), id);
                List<Document> lines = ticket.getList("lines", Document.class);
                if (lines == null) {
                    if (same) {
                        repository.update(StorageKeys.KITCHEN_ORDERS, s, eq("_id", id), combine(set("state", WorkflowStates.CANCELLED), set("updatedAt", new Date())));
                    } else if (kind.equals(ticket.getString("kind")) && ticket.getInteger("index")>index) {
                        repository.update(StorageKeys.KITCHEN_ORDERS, s, eq("_id", ticket.getInteger("_id")), inc("index", -1));
                    }
                    continue;
                }
                List<Document> revised = new ArrayList<>();
                boolean changed = false;
                for (Document line : lines) {
                    Document copy = new Document(line);
                    if (kind.equals(copy.getString("kind"))) {
                        int i = copy.getInteger("index");
                        if (same && i == index) {
                            changed = true;
                            continue;
                        }
                        if (i>index) {
                            copy.put("index", i-1);
                            changed = true;
                        }
                    }
                    revised.add(copy);
                }
                if (changed) {
                    Document fields = new Document("lines", revised).append("updatedAt", new Date());
                    if (same) {
                        if (revised.isEmpty()) {
                            fields.append("state", WorkflowStates.CANCELLED);
                        } else {
                            fields.append("description", description(revised)).append("reserved", reservation(sumReservations(revised)));
                        }
                    }
                    repository.update(StorageKeys.KITCHEN_ORDERS, s, eq("_id", ticket.getInteger("_id")), new Document("$set", fields));
                }
            }
            repository.update(StorageKeys.ORDERS, s, eq("_id", order.getId()), combine(new Document("$set", next), set("updatedAt", new Date()), inc("operationRevision", 1)));
            return null;
        });
    }

    public List<Document> kitchen(Manager.Session user) throws IOException {
        AuthorizationService.require(user, Permission.KITCHEN_VIEW);
        return repository.list(StorageKeys.KITCHEN_ORDERS, new Document(), ascending("_id"));
    }

    public void advance(Manager.Session user, int ticket, String expected) throws IOException {
        String next = switch (expected) {
            case WorkflowStates.PENDING -> WorkflowStates.PREPARING;
            case WorkflowStates.PREPARING -> WorkflowStates.READY;
            case WorkflowStates.READY -> WorkflowStates.DELIVERED;
            default -> throw new IOException("Estado no permite avanzar.");
        };
        AuthorizationService.require(user, WorkflowStates.READY.equals(expected) ? Permission.DELIVER : Permission.PREPARE);
        repository.transaction(s -> {
            Document d = repository.first(StorageKeys.KITCHEN_ORDERS, s, and(eq("_id", ticket), eq("state", expected)));
            if (d == null) {
                throw new IOException("La orden cambió. Actualice.");
            }
            touch(s, d.getInteger("orderId"));
            repository.update(StorageKeys.KITCHEN_ORDERS, s, eq("_id", ticket), combine(set("state", next), set("updatedAt", new Date()), set("lastActor", user.getUsername())));
            return null;
        });
    }

    public void pay(Manager.Session user, Order order) throws IOException {
        AuthorizationService.require(user, Permission.PAY);
        repository.prepareCollections();
        Document next = RestaurantDAO.orderDocument(order);
        repository.transaction(s -> {
            Document old = current(s, order.getId());
            compare(old, next, "", 0, false);
            if (KINDS.stream().allMatch(k -> items(old, k).isEmpty())) {
                throw new IOException("No se puede cobrar una cuenta vacía.");
            }
            if (repository.first(StorageKeys.KITCHEN_ORDERS, s, and(eq("orderId", order.getId()), nin("state", WorkflowStates.DELIVERED, WorkflowStates.CANCELLED))) != null) {
                throw new IOException("Existen órdenes que aún no se entregaron.");
            }
            repository.update(StorageKeys.ORDERS, s, eq("_id", order.getId()), combine(new Document("$set", next), unset("paidDate"), set("paid", true), set("paidAt", new Date()), set("updatedAt", new Date()), inc("operationRevision", 1)));
            repository.updateMany(StorageKeys.WAITER_CALLS, s, and(eq("orderId", order.getId()), ne("state", WorkflowStates.DONE)), set("state", WorkflowStates.DONE));
            return null;
        });
        order.setPaid(true);
    }

    public void release(Manager.Session user, Order order) throws IOException {
        AuthorizationService.require(user, Permission.TABLE_MANAGE);
        repository.prepareCollections();
        repository.transaction(s -> {
            Document d = repository.first(StorageKeys.ORDERS, s, and(eq("_id", order.getId()), eq("active", true)));
            if (d == null) {
                throw new IOException("Mesa cerrada.");
            }
            if (!Boolean.TRUE.equals(d.getBoolean("paid")) && KINDS.stream().anyMatch(k -> !items(d, k).isEmpty())) {
                throw new IOException("La mesa tiene productos pendientes de cobro.");
            }
            repository.update(StorageKeys.ORDERS, s, eq("_id", order.getId()), combine(set("active", false), set("releasedAt", new Date()), inc("operationRevision", 1)));
            repository.updateMany(StorageKeys.WAITER_CALLS, s, and(eq("orderId", order.getId()), ne("state", WorkflowStates.DONE)), set("state", WorkflowStates.DONE));
            return null;
        });
    }
}
