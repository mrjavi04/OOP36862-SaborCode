package ec.edu.espe.saborcode.dao;
import ec.edu.espe.saborcode.model.*;
import static ec.edu.espe.saborcode.util.MongoDBConnection.database;

import com.mongodb.ConnectionString;
import com.mongodb.MongoClientSettings;
import com.mongodb.MongoException;
import com.mongodb.MongoWriteException;
import com.mongodb.ErrorCategory;
import com.mongodb.WriteConcern;
import com.mongodb.client.MongoClient;
import com.mongodb.client.MongoClients;
import com.mongodb.client.MongoCollection;
import com.mongodb.client.MongoDatabase;
import com.mongodb.client.model.Filters;
import com.mongodb.client.model.Sorts;
import com.mongodb.client.model.Updates;
import com.mongodb.client.model.UpdateOptions;
import com.mongodb.client.model.FindOneAndUpdateOptions;
import com.mongodb.client.model.ReturnDocument;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Date;
import java.util.UUID;
import org.bson.Document;
import java.util.concurrent.TimeUnit;
import java.util.ArrayList;
import ec.edu.espe.saborcode.controller.MenuController;
import java.io.IOException;
import java.util.List;

/**
 *
 * @author Anghelo Suntaxi, Daniel Sangoquiza, Denis Paucar, Codex, @ESPE
 */
public class RestaurantDAO {

    private static MongoCollection<Document> drinksCollection() throws IOException {
        return database().getCollection("drinks");
    }

    private static Document drinkDocument(Drink drink) {
        return new Document("_id", drink.getId())
                .append("name", drink.getName())
                .append("price", drink.getPrice());
    }

    private static Drink toDrink(Document doc) {
        return new Drink(doc.getInteger("_id"), doc.getString("name"), ((Number) doc.get("price")).doubleValue());
    }

    private static IOException mongoFailure() {
        return new IOException("No se pudo completar la operacion con MongoDB. Revise la conexion, permisos e IP autorizada en Atlas; consulte Mostrar todo antes de reintentar.");
    }

    public static void initializeCloudDrinks(List<Drink> defaults) throws IOException {
        try {
            MongoCollection<Document> drinks = drinksCollection();
            MongoCollection<Document> metadata = database().getCollection("settings");
            if (metadata.find(Filters.eq("_id", "drinks_initialized")).first() == null) {
                if (!database().listCollectionNames().into(new ArrayList<String>()).contains("drinks")) {
                    List<Drink> initial = defaults;
                    if (initial.isEmpty()) {
                        database().createCollection("drinks");
                    } else {
                        List<Document> documents = new ArrayList<>();
                        for (Drink drink : initial) documents.add(drinkDocument(drink));
                        drinks.insertMany(documents);
                    }
                }
                metadata.updateOne(Filters.eq("_id", "drinks_initialized"),
                        Updates.set("initialized", true), new UpdateOptions().upsert(true));
            }
        } catch (MongoException ex) {
            throw mongoFailure();
        }
    }

    public static boolean insertCloudDrink(Drink drink) throws IOException {
        try {
            drinksCollection().insertOne(drinkDocument(drink));
            return true;
        } catch (MongoWriteException ex) {
            if (ex.getError().getCategory() == ErrorCategory.DUPLICATE_KEY) return false;
            throw mongoFailure();
        } catch (MongoException ex) {
            throw mongoFailure();
        }
    }

    public static List<Drink> readCloudDrinks() throws IOException {
        try {
            List<Drink> drinks = new ArrayList<>();
            for (Document doc : drinksCollection().find(Filters.ne("active",false)).sort(Sorts.ascending("_id"))) {
                drinks.add(toDrink(doc));
            }
            return drinks;
        } catch (MongoException | ClassCastException | NullPointerException ex) {
            throw mongoFailure();
        }
    }

    public static Drink findCloudDrink(int id) throws IOException {
        try {
            Document doc = drinksCollection().find(Filters.and(Filters.eq("_id", id),Filters.ne("active",false))).first();
            return doc == null ? null : toDrink(doc);
        } catch (MongoException | ClassCastException | NullPointerException ex) {
            throw mongoFailure();
        }
    }

    public static boolean updateCloudDrink(Drink drink) throws IOException {
        try {
            return drinksCollection().updateOne(Filters.eq("_id", drink.getId()),
                    Updates.combine(Updates.set("name", drink.getName()),
                            Updates.set("price", drink.getPrice()))).getMatchedCount() > 0;
        } catch (MongoException ex) {
            throw mongoFailure();
        }
    }

    public static boolean deleteCloudDrink(int id) throws IOException {
        try {
            return drinksCollection().updateOne(Filters.eq("_id", id),Updates.set("active",false)).getModifiedCount() > 0;
        } catch (MongoException ex) {
            throw mongoFailure();
        }
    }


    private static MongoCollection<Document> collection(String name) throws IOException {
        return database().getCollection(name);
    }

    private static void seedCatalog(String name, List<Document> defaults) throws IOException {
        MongoCollection<Document> metadata = collection("settings");
        String marker = name + "_initialized";
        if (metadata.find(Filters.eq("_id", marker)).first() != null) return;
        MongoCollection<Document> target = collection(name);
        for (Document doc : defaults) {
            Document fields = new Document(doc);
            Object id = fields.remove("_id");
            target.updateOne(Filters.eq("_id", id), new Document("$setOnInsert", fields), new UpdateOptions().upsert(true));
        }
        metadata.updateOne(Filters.eq("_id", marker), Updates.set("initialized", true), new UpdateOptions().upsert(true));
    }

    private static List<Document> readCatalog(String name) throws IOException {
        return collection(name).find(Filters.ne("active",false)).sort(Sorts.ascending("_id")).into(new ArrayList<Document>());
    }

    private static Document dishDocument(Dish d) {
        return new Document("_id", d.getId()).append("name", d.getName())
                .append("price", d.getPrice()).append("description", d.getDescription());
    }

    private static Dish toDish(Document d) {
        return new Dish(d.getInteger("_id"), d.getString("name"), number(d, "price"), d.getString("description"));
    }

    private static double number(Document d, String key) {
        return d.get(key) instanceof Number n ? n.doubleValue() : 0.0;
    }

    public static void loadCloudMenu(MenuController menu) throws IOException {
        try {
            List<Document> dishes = new ArrayList<>();
            for (Dish d : menu.getMenu()) dishes.add(dishDocument(d));
            List<Document> pieces = new ArrayList<>();
            for (ChickenPiece d : menu.getChickenPiecesMenu()) pieces.add(new Document("_id", d.getId()).append("name", d.getName()));
            List<Document> sides = new ArrayList<>();
            for (Side d : menu.getSidesMenu()) sides.add(new Document("_id", d.getId()).append("name", d.getName()));
            List<Document> extras = new ArrayList<>();
            for (ExtraPortion d : menu.getExtraPortionsMenu()) extras.add(new Document("_id", d.getId()).append("name", d.getName()).append("price", d.getPrice()));
            seedCatalog("dishes", dishes);
            seedCatalog("chickenPieces", pieces);
            seedCatalog("sides", sides);
            seedCatalog("extraPortions", extras);
            menu.getMenu().clear();
            for (Document d : readCatalog("dishes")) menu.addDish(toDish(d));
            menu.getChickenPiecesMenu().clear();
            for (Document d : readCatalog("chickenPieces")) menu.addChickenPiece(new ChickenPiece(d.getInteger("_id"), d.getString("name")));
            menu.getSidesMenu().clear();
            for (Document d : readCatalog("sides")) menu.addSide(new Side(d.getInteger("_id"), d.getString("name")));
            menu.getExtraPortionsMenu().clear();
            for (Document d : readCatalog("extraPortions")) menu.addExtraPortion(new ExtraPortion(d.getInteger("_id"), d.getString("name"), number(d, "price")));
        } catch (MongoException | ClassCastException | NullPointerException ex) {
            throw mongoFailure();
        }
    }

    public static List<Table> loadCloudTables() throws IOException {
        try {
            List<Document> defaults = new ArrayList<>();
            for (int i = 1; i <= 6; i++) defaults.add(new Document("_id", i).append("capacity", i <= 4 ? 4 : 6));
            seedCatalog("tables", defaults);
            List<Table> tables = new ArrayList<>();
            for (Document d : readCatalog("tables")) tables.add(new Table(d.getInteger("_id"), d.getInteger("capacity")));
            for (Document d : collection("orders").find(Filters.eq("active", true))) {
                Order order = toOrder(d);
                Table table = tables.stream().filter(t -> t.getTableNumber() == order.getTableNumber()).findFirst()
                        .orElseThrow(() -> new IOException("Hay una orden activa sin mesa."));
                if (table.getCurrentOrder() != null) throw new IOException("Hay mas de una orden activa en la misma mesa.");
                table.occupyTable(order);
                if(order.isPaid())table.setStatus("En limpieza");else if(Boolean.TRUE.equals(d.getBoolean("paymentRequested")))table.setStatus("Pendiente de pago");
            }
            return tables;
        } catch (MongoException | ClassCastException | NullPointerException ex) {
            throw mongoFailure();
        }
    }

    public static List<Table> loadCustomerTable(int orderId) throws IOException {
        try {
            Document d=collection("orders").find(Filters.and(Filters.eq("_id",orderId),Filters.eq("active",true),Filters.eq("paid",false))).first();
            if(d==null)return List.of();
            Order order=toOrder(d);
            Document table=collection("tables").find(Filters.eq("_id",order.getTableNumber())).first();
            if(table==null)throw new IOException("Mesa no existe.");
            Table result=new Table(table.getInteger("_id"),table.getInteger("capacity"));result.occupyTable(order);return List.of(result);
        } catch(MongoException ex){throw mongoFailure();}
    }

    public static Document orderDocument(Order order) {
        List<Document> details = new ArrayList<>();
        for (OrderDetail item : order.getDetails()) details.add(new Document("dish", dishDocument(item.getDish()))
                .append("quantity", item.getQuantity()).append("selectedPieces", item.getSelectedPieces())
                .append("removedIngredients", item.getRemovedIngredients()).append("unitSummary", item.getUnitSummary()));
        List<Document> drinks = new ArrayList<>();
        for (Drink item : order.getDrinks()) drinks.add(drinkDocument(item).append("quantity", item.getQuantity()));
        List<Document> extras = new ArrayList<>();
        for (ExtraPortion item : order.getExtraPortions()) extras.add(new Document("_id", item.getId())
                .append("name", item.getName()).append("price", item.getPrice()).append("quantity", item.getQuantity())
                .append("selectedPieces", item.getSelectedPieces()));
        List<Document> sides = new ArrayList<>();
        for (Side item : order.getSides()) sides.add(new Document("_id", item.getId()).append("name", item.getName()).append("quantity", item.getQuantity()));
        return new Document("tableNumber", order.getTableNumber()).append("details", details).append("drinks", drinks)
                .append("extraPortions", extras).append("sides", sides)
                .append("subtotal", order.calculateSubtotal()).append("total", order.calculateTotal());
    }

    public static Order toOrder(Document doc) {
        Order order = new Order(doc.getInteger("_id"), doc.getInteger("tableNumber"));
        for (Document d : doc.getList("details", Document.class)) order.addDetail(new OrderDetail(toDish(d.get("dish", Document.class)),
                d.getInteger("quantity"), d.getString("selectedPieces"), d.getString("removedIngredients"), d.getString("unitSummary")));
        for (Document d : doc.getList("drinks", Document.class)) order.addDrink(new Drink(toDrink(d), d.getInteger("quantity")));
        for (Document d : doc.getList("extraPortions", Document.class)) order.addExtraPortion(new ExtraPortion(
                new ExtraPortion(d.getInteger("_id"), d.getString("name"), number(d, "price")), d.getInteger("quantity"), d.getString("selectedPieces")));
        for (Document d : doc.getList("sides", Document.class)) order.addSide(new Side(new Side(d.getInteger("_id"), d.getString("name")), d.getInteger("quantity")));
        order.setTip(new Tip(number(doc, "tipPercentage")));
        order.setPaid(Boolean.TRUE.equals(doc.getBoolean("paid")));
        return order;
    }

    public static String today() {
        return ec.edu.espe.saborcode.util.DateUtil.today().toString();
    }

    public static List<Order> readPaidOrdersToday() throws IOException {
        try {
            List<Order> orders = new ArrayList<>();
            for (Document d : collection("orders").find(Filters.and(Filters.eq("paid", true), Filters.eq("paidDate", today())))) orders.add(toOrder(d));
            return orders;
        } catch (MongoException | ClassCastException | NullPointerException ex) {
            throw mongoFailure();
        }
    }

    public static String saveSalesReport(List<Order> orders) throws IOException {
        try {
            String id = UUID.randomUUID().toString();
            List<Document> entries = new ArrayList<>();
            double subtotal = 0;
            double total = 0;
            for (Order o : orders) {
                subtotal += o.calculateSubtotal();
                total += o.calculateTotal();
                entries.add(orderDocument(o).append("orderId", o.getId()).append("paid", o.isPaid()));
            }
            collection("salesReports").insertOne(new Document("_id", id).append("date", today()).append("createdAt", new Date())
                    .append("orders", entries).append("subtotal", subtotal).append("total", total));
            return id;
        } catch (MongoException ex) {
            throw mongoFailure();
        }
    }
}
