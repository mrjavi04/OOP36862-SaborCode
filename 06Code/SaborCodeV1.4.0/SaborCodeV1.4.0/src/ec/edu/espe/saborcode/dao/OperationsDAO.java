package ec.edu.espe.saborcode.dao;

import com.mongodb.MongoCommandException;
import com.mongodb.MongoException;
import com.mongodb.ReadConcern;
import com.mongodb.TransactionOptions;
import com.mongodb.WriteConcern;
import com.mongodb.client.ClientSession;
import com.mongodb.client.MongoCollection;
import com.mongodb.client.MongoDatabase;
import com.mongodb.client.model.FindOneAndUpdateOptions;
import com.mongodb.client.model.IndexOptions;
import com.mongodb.client.model.Indexes;
import com.mongodb.client.model.ReturnDocument;
import com.mongodb.client.model.Sorts;
import com.mongodb.client.model.UpdateOptions;
import com.mongodb.client.result.UpdateResult;
import ec.edu.espe.saborcode.model.StorageKeys;
import ec.edu.espe.saborcode.service.InventoryService;
import ec.edu.espe.saborcode.util.DateUtil;
import ec.edu.espe.saborcode.util.Money;
import ec.edu.espe.saborcode.util.MongoDBConnection;
import ec.edu.espe.saborcode.util.QuantityUtil;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.bson.Document;
import org.bson.conversions.Bson;
import org.bson.types.Decimal128;
import static com.mongodb.client.model.Filters.and;
import static com.mongodb.client.model.Filters.eq;
import static com.mongodb.client.model.Filters.exists;
import static com.mongodb.client.model.Updates.combine;
import static com.mongodb.client.model.Updates.inc;
import static com.mongodb.client.model.Updates.max;
import static com.mongodb.client.model.Updates.set;
import static com.mongodb.client.model.Updates.unset;

/**
 * SaborCodeV1.4.0
 * @author Anghelo Suntaxi, Daniel Sangoquiza, Denis Paucar, Codex, @ESPE
 */
public final class OperationsDAO implements OperationsRepository {
    private MongoCollection<Document> collection(String name) throws IOException {
        if (!prepared && List.of(StorageKeys.INGREDIENTS, StorageKeys.RECIPES, StorageKeys.INVENTORY_MOVEMENTS, StorageKeys.KITCHEN_ORDERS).contains(name)) {
            prepareCollections();
        }
        return MongoDBConnection.database().getCollection(name);
    }

    @Override
    public Document first(String name, Bson filter) throws IOException {
        return collection(name).find(filter).first();
    }

    @Override
    public Document first(String name, ClientSession s, Bson filter) throws IOException {
        return collection(name).find(s, filter).first();
    }

    @Override
    public UpdateResult update(String name, Bson filter, Bson change) throws IOException {
        return collection(name).updateOne(filter, change);
    }

    @Override
    public UpdateResult update(String name, Bson filter, Bson change, UpdateOptions options) throws IOException {
        return collection(name).updateOne(filter, change, options);
    }

    @Override
    public UpdateResult update(String name, ClientSession s, Bson filter, Bson change) throws IOException {
        return collection(name).updateOne(s, filter, change);
    }

    @Override
    public UpdateResult updateMany(String name, ClientSession s, Bson filter, Bson change) throws IOException {
        return collection(name).updateMany(s, filter, change);
    }

    @Override
    public void delete(String name, ClientSession s, Bson filter) throws IOException {
        collection(name).deleteOne(s, filter);
    }

    @Override
    public void insert(String name, Document doc) throws IOException {
        collection(name).insertOne(doc);
    }

    @Override
    public void insert(String name, ClientSession s, Document doc) throws IOException {
        collection(name).insertOne(s, doc);
    }

    @Override
    public <T> T transaction(Work<T> work) throws IOException {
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
            throw new IOException("No se completó la transacción de MongoDB: "  +  ex.getMessage(), ex);
        }
    }

    @Override
    public List<Document> list(String name, Bson filter, Bson sort) throws IOException {
        return collection(name).find(filter).sort(sort).into(new ArrayList<>());
    }

    @Override
    public List<Document> list(String name, ClientSession s, Bson filter, Bson sort) throws IOException {
        return collection(name).find(s, filter).sort(sort).into(new ArrayList<>());
    }

    @Override
    public Document customerOrder(int table, String code) throws IOException {
        if (code == null || !code.matches("[0-9]{6}")) {
            return null;
        }
        return transaction(session -> {
            Document account = first(StorageKeys.ORDERS, session, and(eq("tableNumber", table), eq("active", true), eq("paid", false)));
            if (account == null || account.getString("customerCode") == null || account.getString("customerToken") == null) {
                return null;
            }
            Date now = new Date();
            Date lockedUntil = account.getDate("customerCodeLockedUntil");
            if (lockedUntil != null && lockedUntil.after(now)) {
                throw new IOException("Demasiados intentos. Espere 30 segundos antes de reintentar.");
            }
            Bson id = eq("_id", account.getInteger("_id"));
            if (!code.equals(account.getString("customerCode"))) {
                int failures = account.getInteger("customerCodeFailures", 0)  +  1;
                if (failures >= 3) {
                    update(StorageKeys.ORDERS, session, id, combine(set("customerCodeFailures", 0),
                            set("customerCodeLockedUntil", new Date(now.getTime()  +  30_000L))));
                } else {
                    update(StorageKeys.ORDERS, session, id, set("customerCodeFailures", failures));
                }
                return null;
            }
            update(StorageKeys.ORDERS, session, id, combine(set("customerCodeFailures", 0), unset("customerCodeLockedUntil")));
            return account;
        });
    }

    @Override
    public boolean validCustomer(int id, String token) throws IOException {
        return collection(StorageKeys.ORDERS).find(and(eq("_id", id), eq("active", true), eq("paid", false), eq("customerToken", token))).first() != null;
    }

    @Override
    public int sequence(ClientSession s, String key) throws IOException {
        return collection(StorageKeys.COUNTERS).findOneAndUpdate(s, eq("_id", key), inc("value", 1), new FindOneAndUpdateOptions().upsert(true).returnDocument(ReturnDocument.AFTER)).getInteger("value");
    }

    @Override
    public int nextCatalogId(ClientSession s, String kind) throws IOException {
        MongoCollection<Document> c = collection(kind);
        Document last = c.find(s).sort(Sorts.descending("_id")).first();
        int maximum = last == null ? 0 : last.getInteger("_id");
        collection(StorageKeys.COUNTERS).updateOne(s, eq("_id", "catalog:"  +  kind), max("value", maximum), new UpdateOptions().upsert(true));
        return sequence(s, "catalog:"  +  kind);
    }

    private static volatile boolean prepared;
    @Override
    public void prepareCollections() throws IOException {
        synchronized (OperationsDAO.class) {
            if (prepared) {
                return;
            }
            MongoDatabase db = MongoDBConnection.database();
            ensureCollections(db);
            migrateLegacy(db);
            ensureIndexes(db);
            prepared = true;
        }
    }

    private static void ensureCollections(MongoDatabase db) {
        Set<String> existing = new HashSet<>(db.listCollectionNames().into(new ArrayList<>()));
        for (String name : List.of(StorageKeys.INGREDIENTS, StorageKeys.RECIPES, StorageKeys.INVENTORY_MOVEMENTS, StorageKeys.KITCHEN_ORDERS, StorageKeys.WAITER_CALLS, StorageKeys.COUNTERS, StorageKeys.ORDERS, StorageKeys.TABLES, StorageKeys.USERS, StorageKeys.DISHES, StorageKeys.DRINKS, StorageKeys.CHICKEN_PIECES, StorageKeys.EXTRA_PORTIONS, StorageKeys.SIDES, StorageKeys.SALES_REPORTS)) {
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
        db.getCollection(StorageKeys.ORDERS).createIndex(Indexes.ascending("tableNumber", "active", "paid", "customerToken"));
        db.getCollection(StorageKeys.ORDERS).createIndex(Indexes.ascending("paid", "paidAt"));
        db.getCollection(StorageKeys.KITCHEN_ORDERS).createIndex(Indexes.ascending("orderId", "state"));
        db.getCollection(StorageKeys.INVENTORY_MOVEMENTS).createIndex(Indexes.ascending("ingredient", "date"));
        db.getCollection(StorageKeys.INVENTORY_MOVEMENTS).createIndex(Indexes.ascending("date"));
        db.getCollection(StorageKeys.WAITER_CALLS).createIndex(Indexes.ascending("orderId", "state"));
        db.getCollection(StorageKeys.SALES_REPORTS).createIndex(Indexes.descending("createdAt"));
        for (String kind : List.of(StorageKeys.DISHES, StorageKeys.DRINKS, StorageKeys.CHICKEN_PIECES, StorageKeys.EXTRA_PORTIONS, StorageKeys.SIDES, StorageKeys.INGREDIENTS)) {
            db.getCollection(kind).createIndex(Indexes.ascending("nameKey"),
                new IndexOptions().unique(true).partialFilterExpression(exists("nameKey", true)));
        }
    }

    private static void migrateLegacy(MongoDatabase db) throws IOException {
        MongoCollection<Document> counters = db.getCollection(StorageKeys.COUNTERS);
        if (counters.find(eq("_id", "schema_inspection_202612")).first() != null) {
            return;
        }
        if (db.listCollectionNames().into(new ArrayList<>()).contains("settings")) {
            for (Document old : db.getCollection("settings").find()) {
                if (old.get("value") instanceof Number n) {
                    counters.updateOne(eq("_id", old.get("_id")), max("value", n.intValue()), new UpdateOptions().upsert(true));
                }
            }
        }
        for (String name : List.of(StorageKeys.INGREDIENTS, StorageKeys.RECIPES, StorageKeys.INVENTORY_MOVEMENTS, StorageKeys.KITCHEN_ORDERS)) {
            MongoCollection<Document> c = db.getCollection(name);
            for (Document d : c.find()) {
                Document changes = QuantityUtil.migrate(name, d);
                if (!changes.isEmpty() && name.equals(StorageKeys.INGREDIENTS) && "porción".equals(d.getString("unit")) && d.getString("name") != null && "unidad".equals(InventoryService.defaultUnit(d.getString("name")))) {
                    changes.put("unit", "unidad");
                }
                if (!changes.isEmpty()) {
                    c.updateOne(eq("_id", d.get("_id")), new Document("$set", changes));
                }
            }
        }
        for (String name : List.of(StorageKeys.DISHES, StorageKeys.DRINKS, StorageKeys.CHICKEN_PIECES, StorageKeys.EXTRA_PORTIONS, StorageKeys.SIDES, StorageKeys.INGREDIENTS)) {
            MongoCollection<Document> catalog = db.getCollection(name);
            Map<String, Object> names = new HashMap<>();
            for (Document d : catalog.find()) {
                if (d.getString("name") == null) {
                    continue;
                }
                String key = InventoryService.key(d.getString("name"));
                if (names.putIfAbsent(key, d.get("_id")) != null)
                    {
                    throw new IOException("Nombres duplicados en "  +  name  +  ": "  +  d.getString("name")  +  ". Revise los registros en una copia de la base antes de migrar.");
                }
            }
            for (Document d : catalog.find()) {
                Document fields = new Document("nameKey", InventoryService.key(d.getString("name")));
                if (d.get("price") != null) {
                    fields.put("price", new Decimal128(Money.decimal(d.get("price"))));
                }
                catalog.updateOne(eq("_id", d.get("_id")), new Document("$set", fields));
            }
        }
        MongoCollection<Document> orders = db.getCollection(StorageKeys.ORDERS);
        for (Document d : orders.find()) {
            Document fields = new Document();
            for (String key : List.of("subtotal", "total", "tipAmount")) if (d.get(key) != null)
                {
                fields.put(key, Money.stored(Money.decimal(d.get(key))));
            }
            for (String kind : List.of(StorageKeys.DETAILS, StorageKeys.DRINKS, StorageKeys.EXTRA_PORTIONS)) {
                if (!(d.get(kind) instanceof List<?>)) {
                    continue;
                }
                List<Document> items = new ArrayList<>();
                for (Document item : d.getList(kind, Document.class)) {
                    Document copy = new Document(item);
                    if (StorageKeys.DETAILS.equals(kind)) {
                        Document dish = new Document(item.get("dish", Document.class));
                        if (dish.get("price") != null) {
                            dish.put("price", new Decimal128(Money.decimal(dish.get("price"))));
                        }
                        copy.put("dish", dish);
                    } else if (item.get("price") != null) {
                        copy.put("price", new Decimal128(Money.decimal(item.get("price"))));
                    }
                    items.add(copy);
                }
                fields.put(kind, items);
            }
            if (d.get("paidAt") == null && d.get("paidDate") instanceof String date) {
                try { fields.put("paidAt", DateUtil.start(LocalDate.parse(date))); }
                catch (DateTimeParseException ex) { throw new IOException("Fecha histórica inválida en pedido "  +  d.get("_id")); }
            }
            if (!fields.isEmpty()) {
                orders.updateOne(eq("_id", d.get("_id")), new Document("$set", fields));
            }
            if (d.get("paidAt") != null || fields.containsKey("paidAt")) {
                orders.updateOne(eq("_id", d.get("_id")), unset("paidDate"));
            }
        }
        for (String kind : List.of(StorageKeys.ORDERS, StorageKeys.KITCHEN_ORDERS)) {
            Document last = db.getCollection(kind).find().sort(Sorts.descending("_id")).first();
            if (last != null) counters.updateOne(eq("_id", kind.equals(StorageKeys.ORDERS) ? "orders_sequence" : "kitchen_sequence"),
                max("value", last.getInteger("_id")), new UpdateOptions().upsert(true));
        }
        counters.updateOne(eq("_id", "schema_inspection_202612"), set("completedAt", new Date()), new UpdateOptions().upsert(true));
    }
}
