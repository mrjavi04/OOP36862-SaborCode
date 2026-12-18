package ec.edu.espe.saborcode.dao;

import com.mongodb.client.ClientSession;
import com.mongodb.client.model.UpdateOptions;
import com.mongodb.client.result.UpdateResult;
import java.io.IOException;
import java.util.List;
import org.bson.Document;
import org.bson.conversions.Bson;

/**
 * SaborCodeV1.4.0
 * @author Anghelo Suntaxi, Daniel Sangoquiza, Denis Paucar, Codex, @ESPE
 */
public interface OperationsRepository {
    Document first(String name, Bson filter) throws IOException;

    Document first(String name, ClientSession s, Bson filter) throws IOException;

    UpdateResult update(String name, Bson filter, Bson change) throws IOException;

    UpdateResult update(String name, Bson filter, Bson change, UpdateOptions options) throws IOException;

    UpdateResult update(String name, ClientSession s, Bson filter, Bson change) throws IOException;

    UpdateResult updateMany(String name, ClientSession s, Bson filter, Bson change) throws IOException;

    void delete(String name, ClientSession s, Bson filter) throws IOException;

    void insert(String name, Document doc) throws IOException;

    void insert(String name, ClientSession s, Document doc) throws IOException;

    @FunctionalInterface
    interface Work<T> {
        T run(ClientSession session) throws IOException;
    }

    <T> T transaction(Work<T> work) throws IOException;

    List<Document> list(String name, Bson filter, Bson sort) throws IOException;

    List<Document> list(String name, ClientSession s, Bson filter, Bson sort) throws IOException;

    Document customerOrder(int table, String code) throws IOException;

    boolean validCustomer(int id, String token) throws IOException;

    int sequence(ClientSession s, String key) throws IOException;

    int nextCatalogId(ClientSession s, String kind) throws IOException;

    void prepareCollections() throws IOException;

}
