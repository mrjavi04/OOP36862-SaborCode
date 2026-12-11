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
        return collection("settings").findOneAndUpdate(s, eq("_id", key), inc("value", 1), new FindOneAndUpdateOptions().upsert(true).returnDocument(ReturnDocument.AFTER)).getInteger("value");
    }

    private static volatile boolean prepared;
    public static synchronized void prepareCollections() throws IOException {
        if (prepared) {
            return;
        }
        MongoDatabase db = MongoDBConnection.database();
        ensureCollections(db);
        migrateQuantities(db);
        prepared = true;
    }

    private static void ensureCollections(MongoDatabase db) {
        Set<String> existing = new HashSet<>(db.listCollectionNames().into(new ArrayList<>()));
        for (String name:List.of("ingredients", "recipes", "inventoryMovements", "kitchenOrders", "waiterCalls", "settings", "orders", "tables")) {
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

    private static void migrateQuantities(MongoDatabase db) throws IOException {
        transaction(s -> {
            for (String name:List.of("ingredients", "recipes", "inventoryMovements", "kitchenOrders")) {
                MongoCollection<Document> c = db.getCollection(name);
                try (MongoCursor<Document> cursor = c.find(s).iterator()) {
                    while (cursor.hasNext()) {
                        Document d = cursor.next();
                        Document changes = ec.edu.espe.saborcode.util.QuantityUtil.migrate(name, d);
                        if (!changes.isEmpty() && name.equals("ingredients") && "porción".equals(d.getString("unit")) && d.getString("name") != null && "unidad".equals(ec.edu.espe.saborcode.service.InventoryService.defaultUnit(d.getString("name")))) {
                            changes.put("unit", "unidad");
                        }
                        if (!changes.isEmpty()) {
                            c.updateOne(s, eq("_id", d.get("_id")), new Document("$set", changes));
                        }
                    }
                }
            }
            return null;
        });
    }
}
