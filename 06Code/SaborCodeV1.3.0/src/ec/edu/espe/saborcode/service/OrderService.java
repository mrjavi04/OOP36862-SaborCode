package ec.edu.espe.saborcode.service;

import com.mongodb.client.*;
import ec.edu.espe.saborcode.dao.*;
import ec.edu.espe.saborcode.model.*;
import java.io.IOException;
import java.util.*;
import org.bson.Document;
import static com.mongodb.client.model.Filters.*;
import static com.mongodb.client.model.Sorts.*;
import static com.mongodb.client.model.Updates.*;
import static ec.edu.espe.saborcode.dao.OperationsDAO.*;
import static ec.edu.espe.saborcode.util.QuantityUtil.*;

/**
 * SaborCodeV1.3.0
 * @author Anghelo Suntaxi, Daniel Sangoquiza, Denis Paucar, Codex, @ESPE
 */
public final class OrderService {
    private static final List<String> KINDS = List.of("details", "extraPortions", "drinks", "sides");
    private static Document current(ClientSession s, int id) throws IOException {
        Document d = first("orders", s, and(eq("_id", id), eq("active", true), eq("paid", false)));
        if (d == null) {
            throw new IOException("La cuenta ya no está abierta.");
        }
        return d;
    }

    private static void touch(ClientSession s, int id) throws IOException {
        if (update("orders", s, and(eq("_id", id), eq("active", true), eq("paid", false)), combine(inc("operationRevision", 1), set("updatedAt", new Date()))).getMatchedCount() != 1) {
            throw new IOException("Cuenta cerrada.");
        }
    }

    private static List<Document> items(Document d, String kind) {
        return new ArrayList<>(d.getList(kind, Document.class));
    }

    private static List<Document> normalizeItems(List<Document> values) {
        return values.stream().map(value -> {
            Document copy = new Document(value);
            if (copy.get("price") != null) copy.put("price", ec.edu.espe.saborcode.util.Money.stored(ec.edu.espe.saborcode.util.Money.decimal(copy.get("price"))));
            if (copy.get("dish") instanceof Document dish) {
                Document normalized = new Document(dish);
                if (dish.get("price") != null) normalized.put("price", ec.edu.espe.saborcode.util.Money.stored(ec.edu.espe.saborcode.util.Money.decimal(dish.get("price"))));
                copy.put("dish", normalized);
            }
            return copy;
        }).toList();
    }

    private static void compare(Document current, Document next, String kind, int index, boolean adding) throws IOException {
        for (String k:KINDS) {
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

    public static String open(Manager.Session user, int table) throws IOException {
        AuthorizationService.require(user, Permission.TABLE_MANAGE);
        return openDiner(table).getString("customerToken");
    }

    private static Document openDiner(int table) throws IOException {
        RestaurantDAO.loadCloudTables();
        OperationsDAO.prepareCollections();
        String token = UUID.randomUUID().toString().replace("-", "").substring(0, 12).toUpperCase(java.util.Locale.ROOT);
        return OperationsDAO.transaction(s -> {
            if (update("tables", s, and(eq("_id", table), ne("active", false)), inc("operationRevision", 1)).getMatchedCount() != 1) {
                throw new IOException("Mesa no existe.");
            }
            if (first("orders", s, and(eq("tableNumber", table), eq("active", true))) != null) {
                throw new IOException("Mesa ocupada.");
            }
            int id = OperationsDAO.sequence(s, "orders_sequence");
            Order o = new Order(id, table);
            Document account = RestaurantDAO.orderDocument(o).append("_id", id).append("active", true).append("paid", false).append("customerToken", token).append("createdAt", new Date()).append("updatedAt", new Date());
            insert("orders", s, account);
            return account;
        });
    }

    public static String tableCode(Manager.Session user, int id) throws IOException {
        AuthorizationService.require(user, Permission.TABLE_MANAGE);
        OperationsDAO.prepareCollections();
        return OperationsDAO.transaction(s -> {
            Document d = current(s, id);
            String code = d.getString("customerToken");
            if (code == null) {
                code = UUID.randomUUID().toString().replace("-", "").substring(0, 12).toUpperCase(java.util.Locale.ROOT);
                update("orders", s, eq("_id", id), set("customerToken", code));
            }
            return code;
        });
    }

    public static int submit(Manager.Session user, int accountId, List<CartLine> cart) throws IOException {
        AuthorizationService.require(user, Permission.ORDER_ADD);
        AuthorizationService.requireOrder(user, accountId);
        OperationsDAO.prepareCollections();
        List<CartLine> lines = List.copyOf(cart);
        if (lines.isEmpty()) {
            throw new IOException("Agregue productos antes de confirmar.");
        }
        return OperationsDAO.transaction(s -> {
            Document old = current(s, accountId);
            if (!user.matchesAccount(old)) {
                throw new IOException("La sesión de mesa finalizó.");
            }
            Order order = RestaurantDAO.toOrder(old);
            List<Document> entries = new ArrayList<>();
            Map<String, Long> total = new TreeMap<>();
            for (CartLine line:lines) {
                String kind = line.kind();
                line.append(order);
                Document snapshot = RestaurantDAO.orderDocument(order);
                List<Document> values = items(snapshot, kind);
                int index = values.size()-1;
                Document item = values.get(index);
                if (!Objects.equals(item.getInteger("quantity"), line.quantity())) {
                    throw new IOException("Cantidad de producto inválida.");
                }
                CatalogService.requireAvailable(s, kind, line.productId(), line.units(), item);
                Map<String, Long> amounts = InventoryService.requirements(s, kind+":"+line.productId(), line.units());
                amounts.forEach((k, v) -> total.merge(k, v, Math::addExact));
                List<String> selectedPieces = line.units().stream().map(UnitSelection::piece).filter(Objects::nonNull).filter(v -> !v.isBlank()).distinct().toList();
                List<String> selectedSides = line.units().stream().flatMap(u -> u.sides().keySet().stream()).distinct().toList();
                entries.add(new Document("kind", kind).append("index", index).append("description", line.label()).append("reserved", reservation(amounts))
                    .append("selectedPieces", selectedPieces).append("selectedSides", selectedSides));
            }
            int ticket = OperationsDAO.sequence(s, "kitchen_sequence");
            for (var e:total.entrySet()) {
                InventoryService.change(s, e.getKey(), -e.getValue(), "RESERVA", ticket, user.getUsername());
            }
            update("orders", s, eq("_id", accountId), combine(new Document("$set", RestaurantDAO.orderDocument(order)), set("updatedAt", new Date()), inc("operationRevision", 1)));
            insert("kitchenOrders", s, new Document("_id", ticket).append("orderId", accountId).append("tableNumber", order.getTableNumber()).append("lines", entries).append("description", description(entries)).append("state", "PENDING").append("reserved", reservation(total)).append("createdAt", new Date()).append("actor", user.getUsername()));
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
        for (Document entry:entries) {
            for (Document r:entry.getList("reserved", Document.class, List.of())) {
                result.merge(r.getString("ingredient"), scaled(r.get("quantity")), Math::addExact);
            }
        }
        return result;
    }

    public static void remove(Manager.Session user, Order order, String kind, int index) throws IOException {
        AuthorizationService.require(user, Permission.ORDER_CANCEL);
        AuthorizationService.requireOrder(user, order.getId());
        OperationsDAO.prepareCollections();
        Document next = RestaurantDAO.orderDocument(order);
        OperationsDAO.transaction(s -> {
            Document old = current(s, order.getId());
            compare(old, next, kind, index, false);
            List<Document> tickets = OperationsDAO.list("kitchenOrders", s, and(eq("orderId", order.getId()), ne("state", "CANCELLED")), ascending("_id"));
            Document target = null, removed = null;
            for (Document ticket:tickets) {
                List<Document> lines = ticket.getList("lines", Document.class);
                if (lines == null) {
                    if (kind.equals(ticket.getString("kind")) && Objects.equals(index, ticket.getInteger("index"))) {
                        target = ticket;
                        removed = ticket;
                        break;
                    }
                } else {
                    for (Document line:lines) {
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
            if (!"PENDING".equals(target.getString("state"))) {
                throw new IOException("Solo se cancela un artículo antes de iniciar la preparación de su orden.");
            }
            int id = target.getInteger("_id");
            for (Document r:removed.getList("reserved", Document.class, List.of())) {
                InventoryService.change(s, r.getString("ingredient"), scaled(r.get("quantity")), "DEVOLUCION", id, user.getUsername());
            }
            for (Document ticket:tickets) {
                boolean same = Objects.equals(ticket.getInteger("_id"), id);
                List<Document> lines = ticket.getList("lines", Document.class);
                if (lines == null) {
                    if (same) {
                        update("kitchenOrders", s, eq("_id", id), combine(set("state", "CANCELLED"), set("updatedAt", new Date())));
                    } else if (kind.equals(ticket.getString("kind")) && ticket.getInteger("index")>index) {
                        update("kitchenOrders", s, eq("_id", ticket.getInteger("_id")), inc("index", -1));
                    }
                    continue;
                }
                List<Document> revised = new ArrayList<>();
                boolean changed = false;
                for (Document line:lines) {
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
                            fields.append("state", "CANCELLED");
                        } else {
                            fields.append("description", description(revised)).append("reserved", reservation(sumReservations(revised)));
                        }
                    }
                    update("kitchenOrders", s, eq("_id", ticket.getInteger("_id")), new Document("$set", fields));
                }
            }
            update("orders", s, eq("_id", order.getId()), combine(new Document("$set", next), set("updatedAt", new Date()), inc("operationRevision", 1)));
            return null;
        });
    }

    public static List<Document> kitchen(Manager.Session user) throws IOException {
        AuthorizationService.require(user, Permission.KITCHEN_VIEW);
        return OperationsDAO.list("kitchenOrders", new Document(), ascending("_id"));
    }

    public static void advance(Manager.Session user, int ticket, String expected) throws IOException {
        String next = switch (expected) {
            case "PENDING" -> "PREPARING";
            case "PREPARING" -> "READY";
            case "READY" -> "DELIVERED";
            default -> throw new IOException("Estado no permite avanzar.");
        };
        AuthorizationService.require(user, "READY".equals(expected)?Permission.DELIVER:Permission.PREPARE);
        OperationsDAO.transaction(s -> {
            Document d = first("kitchenOrders", s, and(eq("_id", ticket), eq("state", expected)));
            if (d == null) {
                throw new IOException("La orden cambió. Actualice.");
            }
            touch(s, d.getInteger("orderId"));
            update("kitchenOrders", s, eq("_id", ticket), combine(set("state", next), set("updatedAt", new Date()), set("lastActor", user.getUsername())));
            return null;
        });
    }

    public static void pay(Manager.Session user, Order order) throws IOException {
        AuthorizationService.require(user, Permission.PAY);
        OperationsDAO.prepareCollections();
        Document next = RestaurantDAO.orderDocument(order);
        OperationsDAO.transaction(s -> {
            Document old = current(s, order.getId());
            compare(old, next, "", 0, false);
            if (KINDS.stream().allMatch(k -> items(old, k).isEmpty())) throw new IOException("No se puede cobrar una cuenta vacía.");
            if (first("kitchenOrders", s, and(eq("orderId", order.getId()), nin("state", "DELIVERED", "CANCELLED"))) != null) {
                throw new IOException("Existen órdenes que aún no se entregaron.");
            }
            update("orders", s, eq("_id", order.getId()), combine(new Document("$set", next), unset("paidDate"), set("paid", true), set("paidAt", new Date()), set("updatedAt", new Date()), inc("operationRevision", 1)));
            updateMany("waiterCalls", s, and(eq("orderId", order.getId()), ne("state", "DONE")), set("state", "DONE"));
            return null;
        });
        order.setPaid(true);
    }

    public static void release(Manager.Session user, Order order) throws IOException {
        AuthorizationService.require(user, Permission.TABLE_MANAGE);
        OperationsDAO.prepareCollections();
        OperationsDAO.transaction(s -> {
            Document d = first("orders", s, and(eq("_id", order.getId()), eq("active", true)));
            if (d == null) {
                throw new IOException("Mesa cerrada.");
            }
            if (!Boolean.TRUE.equals(d.getBoolean("paid")) && KINDS.stream().anyMatch(k -> !items(d, k).isEmpty())) {
                throw new IOException("La mesa tiene productos pendientes de cobro.");
            }
            update("orders", s, eq("_id", order.getId()), combine(set("active", false), set("releasedAt", new Date()), inc("operationRevision", 1)));
            updateMany("waiterCalls", s, and(eq("orderId", order.getId()), ne("state", "DONE")), set("state", "DONE"));
            return null;
        });
    }
}
