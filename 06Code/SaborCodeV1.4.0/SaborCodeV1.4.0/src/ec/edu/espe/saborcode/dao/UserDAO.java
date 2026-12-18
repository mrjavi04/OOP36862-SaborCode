package ec.edu.espe.saborcode.dao;

import com.mongodb.ErrorCategory;
import com.mongodb.MongoException;
import com.mongodb.MongoWriteException;
import com.mongodb.client.MongoCollection;
import com.mongodb.client.model.Filters;
import com.mongodb.client.model.FindOneAndUpdateOptions;
import com.mongodb.client.model.ReturnDocument;
import com.mongodb.client.model.Sorts;
import com.mongodb.client.model.UpdateOptions;
import com.mongodb.client.model.Updates;
import ec.edu.espe.saborcode.model.Role;
import ec.edu.espe.saborcode.model.StorageKeys;
import ec.edu.espe.saborcode.util.MongoDBConnection;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import org.bson.Document;

/**
 * SaborCodeV1.4.0
 * @author Anghelo Suntaxi, Daniel Sangoquiza, Denis Paucar, Codex, @ESPE
 */
public final class UserDAO {
    private static MongoCollection<Document> collection(String name) throws IOException {
        return MongoDBConnection.database().getCollection(name);
    }

    private static IOException mongoFailure() {
        return new IOException("No se pudo consultar usuarios en MongoDB.");
    }

    public static Document readAccountById(String id) throws IOException {
        try {
            return collection(StorageKeys.USERS).find(Filters.eq("_id", id)).first();
        } catch (MongoException ex) {
            throw mongoFailure();
        }
    }

    public static List<Document> readAccounts() throws IOException {
        try {
            return collection(StorageKeys.USERS).find().sort(Sorts.ascending("username")).into(new ArrayList<Document>());
        } catch (MongoException ex) {
            throw mongoFailure();
        }
    }

    public static boolean isEmpty() throws IOException {
        return collection(StorageKeys.USERS).countDocuments() == 0;
    }

    public static void bootstrap(Document account) throws IOException {
        new OperationsDAO().transaction(s -> {
            collection(StorageKeys.COUNTERS).updateOne(s, Filters.eq("_id", "first_admin_lock"), Updates.inc("revision", 1), new UpdateOptions().upsert(true));
            if (collection(StorageKeys.USERS).countDocuments(s) != 0) {
                throw new IOException("La base ya tiene usuarios. Inicie sesión.");
            }
            collection(StorageKeys.USERS).insertOne(s, account);
            return null;
        });
    }

    public static void recordLoginFailure(String id) throws IOException {
        Document account = collection(StorageKeys.USERS).findOneAndUpdate(Filters.eq("_id", id), Updates.inc("failedLogins", 1),
            new FindOneAndUpdateOptions().returnDocument(ReturnDocument.AFTER));
        if (account != null && account.getInteger("failedLogins", 0) >= 3) {
            collection(StorageKeys.USERS).updateOne(Filters.eq("_id", id), Updates.combine(Updates.set("lockedUntil", new Date(System.currentTimeMillis()  +  30_000)), Updates.set("failedLogins", 0)));
        }
    }

    public static void clearLoginFailures(String id) throws IOException {
        collection(StorageKeys.USERS).updateOne(Filters.eq("_id", id), Updates.combine(Updates.unset("lockedUntil"), Updates.set("failedLogins", 0)));
    }

    public static void insertAccount(Document account) throws IOException {
        try {
            collection(StorageKeys.USERS).insertOne(account);
        } catch (MongoWriteException ex) {
            if (ex.getError().getCategory() == ErrorCategory.DUPLICATE_KEY) {
                throw new IOException("Ya existe ese usuario.");
            }
            throw mongoFailure();
        } catch (MongoException ex) {
            throw mongoFailure();
        }
    }

    public static void deleteAccount(String actor, String id, String role) throws IOException {
        new OperationsDAO().prepareCollections();
        new OperationsDAO().transaction(s -> {
            collection(StorageKeys.COUNTERS).updateOne(s, Filters.eq("_id", "user_delete_lock"), Updates.inc("revision", 1), new UpdateOptions().upsert(true));
            Document a = collection(StorageKeys.USERS).find(s, Filters.eq("_id", actor)).first(), target = collection(StorageKeys.USERS).find(s, Filters.eq("_id", id)).first();
            if (a == null || Boolean.FALSE.equals(a.getBoolean("active")) || !role.equals(Role.fromStored(a.getString("role")).name()) || target == null || actor.equals(id)) {
                throw new IOException("Cuenta o permisos cambiaron.");
            }
            String targetRole = Role.fromStored(target.getString("role")).name();
            if (!"DEVELOPER".equals(role) && List.of("ADMIN", "DEVELOPER").contains(targetRole)) {
                throw new IOException("No tiene permiso para eliminar esta cuenta.");
            }
            if ("DEVELOPER".equals(targetRole) && collection(StorageKeys.USERS).countDocuments(s, Filters.and(Filters.eq("role", "DEVELOPER"), Filters.ne("active", false))) <= 1) {
                throw new IOException("Debe conservar al menos un desarrollador activo.");
            }
            collection(StorageKeys.USERS).updateOne(s, Filters.eq("_id", id), Updates.combine(Updates.set("active", false), Updates.set("deletedAt", new Date())));
            return null;
        });
    }

    public static void updateAccount(String id, Document fields) throws IOException {
        try {
            if (collection(StorageKeys.USERS).updateOne(Filters.eq("_id", id), new Document("$set", fields)).getMatchedCount() != 1) {
                throw new IOException("No existe ese usuario.");
            }
        } catch (MongoException ex) {
            throw mongoFailure();
        }
    }
}
