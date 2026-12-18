package ec.edu.espe.saborcode.util;

import com.mongodb.ConnectionString;
import com.mongodb.MongoClientSettings;
import com.mongodb.WriteConcern;
import com.mongodb.client.ClientSession;
import com.mongodb.client.MongoClient;
import com.mongodb.client.MongoClients;
import com.mongodb.client.MongoDatabase;
import java.io.IOException;
import java.util.concurrent.TimeUnit;

/**
 * SaborCodeV1.4.0
 * @author Anghelo Suntaxi, Daniel Sangoquiza, Denis Paucar, Codex, @ESPE
 */
public final class MongoDBConnection {
    private static MongoClient mongoClient;

    public static synchronized MongoDatabase database() throws IOException {
        if (mongoClient == null) {
            String uri = System.getenv("MONGODB_URI");
            if (uri == null || uri.isBlank()) {
                throw new IOException("Configure la variable de entorno MONGODB_URI y reinicie NetBeans.");
            }
            try {
                MongoClientSettings settings = MongoClientSettings.builder()
                .applyConnectionString(new ConnectionString(uri))
                .applyToClusterSettings(b -> b.serverSelectionTimeout(8, TimeUnit.SECONDS))
                .applyToSocketSettings(b -> b.connectTimeout(8, TimeUnit.SECONDS).readTimeout(10, TimeUnit.SECONDS))
                .writeConcern(WriteConcern.MAJORITY)
                .build();
                mongoClient = MongoClients.create(settings);
                Runtime.getRuntime().addShutdownHook(new Thread(mongoClient::close));
            } catch (RuntimeException ex) {
                throw new IOException("URI de MongoDB invalida o configuracion incorrecta.");
            }
        }
        return mongoClient.getDatabase("SaborCode");
    }

    public static ClientSession session() throws IOException {
        database();
        return mongoClient.startSession();
    }
}
