package ec.edu.espe.saborcode.dao;

import com.mongodb.*;
import com.mongodb.client.*;
import com.mongodb.client.model.*;
import ec.edu.espe.saborcode.util.MongoDBConnection;
import java.io.*;
import java.util.*;
import org.bson.Document;
import org.bson.conversions.Bson;
import static com.mongodb.client.model.Filters.*;
import static com.mongodb.client.model.Updates.*;

/**
 * SaborCodeV1.3.0
 * @author Anghelo Suntaxi, Daniel Sangoquiza, Denis Paucar, Codex, @ESPE
 */
public final class OperationsDAO {
    private static MongoCollection<Document> collection(String name) throws IOException {
        if (!prepared && List.of("ingredients", "recipes", "inventoryMovements", "kitchenOrders").contains(name)) {
            prepareCollections();
        }
        return MongoDBConnection.database().getCollection(name);
    }

    public static Document first(String name, Bson filter) throws IOException {
        return collection(name).find(filter).first();
    }

    public static Document first(String name, ClientSession s, Bson filter) throws IOException {
        return collection(name).find(s, filter).first();
    }

    public static com.mongodb.client.result.UpdateResult update(String name, Bson filter, Bson change) throws IOException {
        return collection(name).updateOne(filter, change);
    }

    public static com.mongodb.client.result.UpdateResult update(String name, Bson filter, Bson change, UpdateOptions options) throws IOException {
        return collection(name).updateOne(filter, change, options);
    }

    public static com.mongodb.client.result.UpdateResult update(String name, ClientSession s, Bson filter, Bson change) throws IOException {
        return collection(name).updateOne(s, filter, change);
    }

    public static com.mongodb.client.result.UpdateResult updateMany(String name, ClientSession s, Bson filter, Bson change) throws IOException {
        return collection(name).updateMany(s, filter, change);
    }

    public static void delete(String name, ClientSession s, Bson filter) throws IOException {
        collection(name).deleteOne(s, filter);
    }

    public static void insert(String name, Document doc) throws IOException {
        collection(name).insertOne(doc);
    }

    public static void insert(String name, ClientSession s, Document doc) throws IOException {
        collection(name).insertOne(s, doc);
    }

    @FunctionalInterface
    public interface Work<T> {
        T run(ClientSession session) throws IOException;
    }

    public static <T> T transaction(Work<T> work) throws IOException {
        try (ClientSession session = MongoDBConnection.session()) {
            return session.withTransaction(() -> {
                try {
                    return work.run(session);
                } catch (IOException ex) {
                    throw new UncheckedIOException(ex);
                }
            }, TransactionOptions.builder().readConcern(ReadConcern.SNAPSHOT).writeConcern(WriteConcern.MAJORITY).build());
        } catch (UncheckedIOException ex) {
            throw ex.getCause();
        } catch (MongoException ex) {
            throw new IOException("No se completó la transacción de MongoDB: " + ex.getMessage(), ex);
        }
    }

    public static List<Document> list(String name, Bson filter, Bson sort) throws IOException {
        return collection(name).find(filter).sort(sort).into(new ArrayList<>());
    }

    public static List<Document> list(String name, ClientSession s, Bson filter, Bson sort) throws IOException {
        return collection(name).find(s, filter).sort(sort).into(new ArrayList<>());
    }

    public static Document customerOrder(int table, String token) throws IOException {
        if (token == null || token.isBlank()) {
            return null;
        }
        return collection("orders").find(and(eq("tableNumber", table), eq("active", true), eq("paid", false), eq("customerToken", token))).first();
    }

    public static boolean validCustomer(int id, String token) throws IOException {
        return collection("orders").find(and(eq("_id", id), eq("active", true), eq("paid", false), eq("customerToken", token))).first() != null;
    }

    public static int sequence(ClientSession s, String key) throws IOException {
        return collection("counters").findOneAndUpdate(s, eq("_id", key), inc("value", 1), new FindOneAndUpdateOptions().upsert(true).returnDocument(ReturnDocument.AFTER)).getInteger("value");
    }

    public static int nextCatalogId(ClientSession s, String kind) throws IOException {
        MongoCollection<Document> c = collection(kind);
        Document last = c.find(s).sort(Sorts.descending("_id")).first();
        int maximum = last == null ? 0 : last.getInteger("_id");
        collection("counters").updateOne(s, eq("_id", "catalog:" + kind), max("value", maximum), new UpdateOptions().upsert(true));
        return sequence(s, "catalog:" + kind);
    }

    private static volatile boolean prepared;
    public static synchronized void prepareCollections() throws IOException {
        if (prepared) {
            return;
        }
        MongoDatabase db = MongoDBConnection.database();
        ensureCollections(db);
        migrateLegacy(db);
        ensureIndexes(db);
        prepared = true;
    }

    private static void ensureCollections(MongoDatabase db) {
        Set<String> existing = new HashSet<>(db.listCollectionNames().into(new ArrayList<>()));
        for (String name:List.of("ingredients", "recipes", "inventoryMovements", "kitchenOrders", "waiterCalls", "counters", "orders", "tables", "users", "dishes", "drinks", "chickenPieces", "extraPortions", "sides", "salesReports")) {
            if (!existing.contains(name)) {
                try {
                    db.createCollection(name);
                } catch (MongoCommandException ex) {
                    if (ex.getErrorCode() != 48) {
                        throw ex;
                    }
                }
            }
        }
    }

    private static void ensureIndexes(MongoDatabase db) {
        db.getCollection("orders").createIndex(Indexes.ascending("tableNumber", "active", "paid", "customerToken"));
        db.getCollection("orders").createIndex(Indexes.ascending("paid", "paidAt"));
        db.getCollection("kitchenOrders").createIndex(Indexes.ascending("orderId", "state"));
        db.getCollection("inventoryMovements").createIndex(Indexes.ascending("ingredient", "date"));
        db.getCollection("inventoryMovements").createIndex(Indexes.ascending("date"));
        db.getCollection("waiterCalls").createIndex(Indexes.ascending("orderId", "state"));
        db.getCollection("salesReports").createIndex(Indexes.descending("createdAt"));
        for (String kind : List.of("dishes", "drinks", "chickenPieces", "extraPortions", "sides", "ingredients")) {
            db.getCollection(kind).createIndex(Indexes.ascending("nameKey"),
                new IndexOptions().unique(true).partialFilterExpression(exists("nameKey", true)));
        }
    }

    private static void migrateLegacy(MongoDatabase db) throws IOException {
        MongoCollection<Document> counters = db.getCollection("counters");
        if (counters.find(eq("_id", "schema_inspection_202612")).first() != null) return;
        if (db.listCollectionNames().into(new ArrayList<>()).contains("settings")) {
            for (Document old : db.getCollection("settings").find()) {
                if (old.get("value") instanceof Number n) {
                    counters.updateOne(eq("_id", old.get("_id")), max("value", n.intValue()), new UpdateOptions().upsert(true));
                }
            }
        }
        for (String name : List.of("ingredients", "recipes", "inventoryMovements", "kitchenOrders")) {
            MongoCollection<Document> c = db.getCollection(name);
            for (Document d : c.find()) {
                Document changes = ec.edu.espe.saborcode.util.QuantityUtil.migrate(name, d);
                if (!changes.isEmpty() && name.equals("ingredients") && "porción".equals(d.getString("unit")) && d.getString("name") != null && "unidad".equals(ec.edu.espe.saborcode.service.InventoryService.defaultUnit(d.getString("name")))) {
                    changes.put("unit", "unidad");
                }
                if (!changes.isEmpty()) c.updateOne(eq("_id", d.get("_id")), new Document("$set", changes));
            }
        }
        for (String name : List.of("dishes", "drinks", "chickenPieces", "extraPortions", "sides", "ingredients")) {
            MongoCollection<Document> catalog = db.getCollection(name);
            Map<String,Object> names = new HashMap<>();
            for (Document d : catalog.find()) {
                if (d.getString("name") == null) continue;
                String key = ec.edu.espe.saborcode.service.InventoryService.key(d.getString("name"));
                if (names.putIfAbsent(key, d.get("_id")) != null)
                    throw new IOException("Nombres duplicados en " + name + ": " + d.getString("name") + ". Revise los registros en una copia de la base antes de migrar.");
            }
            for (Document d : catalog.find()) {
                Document fields = new Document("nameKey", ec.edu.espe.saborcode.service.InventoryService.key(d.getString("name")));
                if (d.get("price") != null) fields.put("price", new org.bson.types.Decimal128(ec.edu.espe.saborcode.util.Money.decimal(d.get("price"))));
                catalog.updateOne(eq("_id", d.get("_id")), new Document("$set", fields));
            }
        }
        MongoCollection<Document> orders = db.getCollection("orders");
        for (Document d : orders.find()) {
            Document fields = new Document();
            for (String key : List.of("subtotal", "total", "tipAmount")) if (d.get(key) != null)
                fields.put(key, ec.edu.espe.saborcode.util.Money.stored(ec.edu.espe.saborcode.util.Money.decimal(d.get(key))));
            for (String kind : List.of("details", "drinks", "extraPortions")) {
                if (!(d.get(kind) instanceof List<?>)) continue;
                List<Document> items = new ArrayList<>();
                for (Document item : d.getList(kind, Document.class)) {
                    Document copy = new Document(item);
                    if ("details".equals(kind)) {
                        Document dish = new Document(item.get("dish", Document.class));
                        if (dish.get("price") != null) dish.put("price", new org.bson.types.Decimal128(ec.edu.espe.saborcode.util.Money.decimal(dish.get("price"))));
                        copy.put("dish", dish);
                    } else if (item.get("price") != null) copy.put("price", new org.bson.types.Decimal128(ec.edu.espe.saborcode.util.Money.decimal(item.get("price"))));
                    items.add(copy);
                }
                fields.put(kind, items);
            }
            if (d.get("paidAt") == null && d.get("paidDate") instanceof String date) {
                try { fields.put("paidAt", ec.edu.espe.saborcode.util.DateUtil.start(java.time.LocalDate.parse(date))); }
                catch (java.time.format.DateTimeParseException ex) { throw new IOException("Fecha histórica inválida en pedido " + d.get("_id")); }
            }
            if (!fields.isEmpty()) orders.updateOne(eq("_id", d.get("_id")), new Document("$set", fields));
            if (d.get("paidAt") != null || fields.containsKey("paidAt")) orders.updateOne(eq("_id", d.get("_id")), unset("paidDate"));
        }
        for (String kind : List.of("orders", "kitchenOrders")) {
            Document last = db.getCollection(kind).find().sort(Sorts.descending("_id")).first();
            if (last != null) counters.updateOne(eq("_id", kind.equals("orders") ? "orders_sequence" : "kitchen_sequence"),
                max("value", last.getInteger("_id")), new UpdateOptions().upsert(true));
        }
        counters.updateOne(eq("_id", "schema_inspection_202612"), set("completedAt", new Date()), new UpdateOptions().upsert(true));
    }
}
