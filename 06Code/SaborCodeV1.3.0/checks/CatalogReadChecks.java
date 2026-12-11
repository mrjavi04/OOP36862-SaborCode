import com.mongodb.MongoClientSettings;
import com.mongodb.client.FindIterable;
import com.mongodb.client.MongoClient;
import com.mongodb.client.MongoCollection;
import com.mongodb.client.MongoCursor;
import com.mongodb.client.MongoDatabase;
import ec.edu.espe.saborcode.controller.MenuController;
import ec.edu.espe.saborcode.dao.RestaurantDAO;
import ec.edu.espe.saborcode.util.MongoDBConnection;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import org.bson.BsonDocument;
import org.bson.Document;
import org.bson.conversions.Bson;

/**
 * SaborCodeV1.3.0
 * @author Anghelo Suntaxi, Daniel Sangoquiza, Denis Paucar, Codex, @ESPE
 */
@SuppressWarnings("unchecked")
public class CatalogReadChecks {
    private static int passed;
    private static final Map<String, List<Document>> records = new HashMap<>();
    private static final List<String> reads = new ArrayList<>();

    private static void check(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
        passed++;
    }

    private static <T> T proxy(Class<T> type, InvocationHandler handler) {
        return type.cast(Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[]{type}, handler));
    }

    private static BsonDocument bson(Object filter) {
        return ((Bson) filter).toBsonDocument(Document.class, MongoClientSettings.getDefaultCodecRegistry());
    }

    private static Object unexpected(Method method) {
        throw new AssertionError("Operación no permitida durante consulta: " + method.getName());
    }

    private static MongoCursor<Document> cursor(List<Document> values) {
        Iterator<Document> iterator = values.iterator();
        return proxy(MongoCursor.class, (p, m, a) -> switch (m.getName()) {
            case "hasNext" -> iterator.hasNext();
            case "next" -> iterator.next();
            case "close" -> null;
            default -> unexpected(m);
        });
    }

    private static FindIterable<Document> find(String name, BsonDocument filter) {
        List<Document> values = new ArrayList<>(records.getOrDefault(name, List.of()));
        if (name.equals("orders")) {
            check(filter.equals(BsonDocument.parse("{\"active\": true}")), "Filtro de cuentas activas");
            values.removeIf(d -> !Boolean.TRUE.equals(d.getBoolean("active")));
        } else {
            check(filter.equals(BsonDocument.parse("{\"active\": {\"$ne\": false}}")), "Filtro activo de " + name);
            values.removeIf(d -> Boolean.FALSE.equals(d.getBoolean("active")));
        }
        return proxy(FindIterable.class, (p, m, a) -> switch (m.getName()) {
            case "sort" -> {
                check(bson(a[0]).equals(BsonDocument.parse("{\"_id\": 1}")), "Orden por ID");
                values.sort(Comparator.comparingInt(d -> d.getInteger("_id")));
                yield p;
            }
            case "iterator" -> cursor(values);
            case "into" -> {
                ((List<Document>) a[0]).addAll(values);
                yield a[0];
            }
            default -> unexpected(m);
        });
    }

    private static MongoCollection<Document> collection(String name) {
        return proxy(MongoCollection.class, (p, m, a) -> {
            if (m.getName().equals("find")) {
                reads.add(name);
                return find(name, bson(a[0]));
            }
            return unexpected(m);
        });
    }

    private static MongoClient client() {
        MongoDatabase db = proxy(MongoDatabase.class, (p, m, a) -> {
            if (m.getName().equals("getCollection")) {
                return collection((String) a[0]);
            }
            return unexpected(m);
        });
        return proxy(MongoClient.class, (p, m, a) -> {
            if (m.getName().equals("getDatabase")) {
                check(a[0].equals("SaborCode"), "Nombre de base conservado");
                return db;
            }
            return unexpected(m);
        });
    }

    private static MenuController loadMenu() throws Exception {
        Method method = Class.forName("ec.edu.espe.saborcode.view.SaborCode").getDeclaredMethod("loadMenu");
        method.setAccessible(true);
        return (MenuController) method.invoke(null);
    }

    private static void verifyEmpty() throws Exception {
        records.clear();
        reads.clear();
        MenuController menu = loadMenu();
        check(menu.getMenu().isEmpty() && menu.getDrinksMenu().isEmpty()
                && menu.getChickenPiecesMenu().isEmpty() && menu.getExtraPortionsMenu().isEmpty()
                && menu.getSidesMenu().isEmpty(), "No se recuperan productos predeterminados");
        check(RestaurantDAO.loadCloudTables().isEmpty(), "No se recuperan mesas predeterminadas");
        check(reads.equals(List.of("dishes", "chickenPieces", "sides", "extraPortions", "drinks", "tables", "orders")), "Solo consultas a colecciones esperadas");
    }

    private static void verifyCatalog() throws Exception {
        records.put("dishes", List.of(new Document("_id", 42).append("name", "Plato personalizado").append("price", 8.25).append("description", "Arroz"), new Document("_id", 1).append("name", "Inactivo").append("active", false)));
        records.put("drinks", List.of(new Document("_id", 90).append("name", "Jugo").append("price", 3.75), new Document("_id", 2).append("name", "Inactivo").append("active", false)));
        records.put("chickenPieces", List.of(new Document("_id", 32).append("name", "Corte especial")));
        records.put("sides", List.of(new Document("_id", 31).append("name", "Salsa especial")));
        records.put("extraPortions", List.of(new Document("_id", 35).append("name", "Extra especial").append("price", 5.5)));
        records.put("tables", List.of(new Document("_id", 55).append("capacity", 9), new Document("_id", 1).append("capacity", 4).append("active", false)));
        MenuController menu = loadMenu();
        check(menu.getMenu().size() == 1 && menu.getMenu().getFirst().getId() == 42 && menu.getMenu().getFirst().getPrice() == 8.25, "Plato real y precio conservados");
        check(menu.getDrinksMenu().size() == 1 && menu.getDrinksMenu().getFirst().getId() == 90 && menu.getDrinksMenu().getFirst().getPrice() == 3.75, "Bebida real y precio conservados");
        check(menu.getChickenPiecesMenu().getFirst().getId() == 32, "Presas del catálogo");
        check(menu.getSidesMenu().getFirst().getId() == 31, "Acompañamientos del catálogo");
        check(menu.getExtraPortionsMenu().getFirst().getId() == 35, "Extras del catálogo");
        var tables = RestaurantDAO.loadCloudTables();
        check(tables.size() == 1 && tables.getFirst().getTableNumber() == 55 && tables.getFirst().getCapacity() == 9, "Mesa real sin mesas predeterminadas");
        records.remove("dishes");
        RestaurantDAO.loadCloudMenu(menu);
        check(menu.getMenu().isEmpty(), "La recarga no restaura platos eliminados");
    }

    public static void main(String[] args) throws Exception {
        Field field = MongoDBConnection.class.getDeclaredField("mongoClient");
        field.setAccessible(true);
        Object previous = field.get(null);
        field.set(null, client());
        try {
            verifyEmpty();
            verifyCatalog();
            verifyEmpty();
        } finally {
            field.set(null, previous);
        }
        System.out.println("Comprobaciones de catálogos correctas: " + passed);
    }
}
