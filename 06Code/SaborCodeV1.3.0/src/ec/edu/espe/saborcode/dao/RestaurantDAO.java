package ec.edu.espe.saborcode.dao;

import com.mongodb.ErrorCategory;
import com.mongodb.MongoException;
import com.mongodb.MongoWriteException;
import com.mongodb.client.MongoCollection;
import com.mongodb.client.model.Filters;
import com.mongodb.client.model.Sorts;
import com.mongodb.client.model.Updates;
import ec.edu.espe.saborcode.controller.MenuController;
import ec.edu.espe.saborcode.model.*;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.UUID;
import org.bson.Document;
import ec.edu.espe.saborcode.util.Money;
import static ec.edu.espe.saborcode.util.MongoDBConnection.database;

/**
 * SaborCodeV1.3.0
 * @author Anghelo Suntaxi, Daniel Sangoquiza, Denis Paucar, Codex, @ESPE
 */
public class RestaurantDAO {
    private static MongoCollection<Document> drinksCollection() throws IOException {
        return database().getCollection("drinks");
    }

    private static Document drinkDocument(Drink drink) {
        return new Document("_id", drink.getId())
        .append("name", drink.getName())
        .append("price", new org.bson.types.Decimal128(Money.decimal(drink.getPrice())));
    }

    private static Drink toDrink(Document doc) {
        return new Drink(doc.getInteger("_id"), doc.getString("name"),Money.decimal(doc.get("price")).doubleValue());
    }

    private static IOException mongoFailure() {
        return new IOException("No se pudo completar la operacion con MongoDB. Revise la conexion, permisos e IP autorizada en Atlas; consulte Mostrar todo antes de reintentar.");
    }

    public static boolean insertCloudDrink(Drink drink) throws IOException {
        try {
            drinksCollection().insertOne(drinkDocument(drink));
            return true;
        } catch (MongoWriteException ex) {
            if (ex.getError().getCategory() == ErrorCategory.DUPLICATE_KEY) {
                return false;
            }
            throw mongoFailure();
        } catch (MongoException ex) {
            throw mongoFailure();
        }
    }

    public static List<Drink> readCloudDrinks() throws IOException {
        try {
            List<Drink> drinks = new ArrayList<>();
            for (Document doc : drinksCollection().find(Filters.ne("active", false)).sort(Sorts.ascending("_id"))) {
                drinks.add(toDrink(doc));
            }
            return drinks;
        } catch (MongoException | ClassCastException | NullPointerException ex) {
            throw mongoFailure();
        }
    }

    public static Drink findCloudDrink(int id) throws IOException {
        try {
            Document doc = drinksCollection().find(Filters.and(Filters.eq("_id", id), Filters.ne("active", false))).first();
            return doc == null ? null : toDrink(doc);
        } catch (MongoException | ClassCastException | NullPointerException ex) {
            throw mongoFailure();
        }
    }

    public static boolean updateCloudDrink(Drink drink) throws IOException {
        try {
            return drinksCollection().updateOne(Filters.eq("_id", drink.getId()),
            Updates.combine(Updates.set("name", drink.getName()),
            Updates.set("price", new org.bson.types.Decimal128(Money.decimal(drink.getPrice()))))).getMatchedCount() > 0;
        } catch (MongoException ex) {
            throw mongoFailure();
        }
    }

    public static boolean deleteCloudDrink(int id) throws IOException {
        try {
            return drinksCollection().updateOne(Filters.eq("_id", id), Updates.set("active", false)).getModifiedCount() > 0;
        } catch (MongoException ex) {
            throw mongoFailure();
        }
    }

    private static MongoCollection<Document> collection(String name) throws IOException {
        return database().getCollection(name);
    }

    private static List<Document> readCatalog(String name) throws IOException {
        return collection(name).find(Filters.ne("active", false)).sort(Sorts.ascending("_id")).into(new ArrayList<Document>());
    }

    private static Document dishDocument(Dish d) {
        return new Document("_id", d.getId()).append("name", d.getName())
        .append("price", new org.bson.types.Decimal128(Money.decimal(d.getPrice()))).append("description", d.getDescription());
    }

    private static Dish toDish(Document d) {
        return new Dish(d.getInteger("_id"), d.getString("name"), number(d, "price"), d.getString("description"));
    }

    private static double number(Document d, String key) {
        return d.get(key) == null ? 0.0 : Money.decimal(d.get(key)).doubleValue();
    }

    public static void loadCloudMenu(MenuController menu) throws IOException {
        try {
            menu.getMenu().clear();
            for (Document d : readCatalog("dishes")) {
                menu.addDish(toDish(d));
            }
            menu.getChickenPiecesMenu().clear();
            for (Document d : readCatalog("chickenPieces")) {
                menu.addChickenPiece(new ChickenPiece(d.getInteger("_id"), d.getString("name")));
            }
            menu.getSidesMenu().clear();
            for (Document d : readCatalog("sides")) {
                menu.addSide(new Side(d.getInteger("_id"), d.getString("name")));
            }
            menu.getExtraPortionsMenu().clear();
            for (Document d : readCatalog("extraPortions")) {
                menu.addExtraPortion(new ExtraPortion(d.getInteger("_id"), d.getString("name"), number(d, "price")));
            }
        } catch (MongoException | ClassCastException | NullPointerException ex) {
            throw mongoFailure();
        }
    }

    public static List<Table> loadCloudTables() throws IOException {
        try {
            List<Table> tables = new ArrayList<>();
            for (Document d : readCatalog("tables")) {
                tables.add(new Table(d.getInteger("_id"), d.getInteger("capacity")));
            }
            for (Document d : collection("orders").find(Filters.eq("active", true))) {
                Order order = toOrder(d);
                Table table = tables.stream().filter(t -> t.getTableNumber() == order.getTableNumber()).findFirst()
                .orElseThrow(() -> new IOException("Hay una orden activa sin mesa."));
                if (table.getCurrentOrder() != null) {
                    throw new IOException("Hay mas de una orden activa en la misma mesa.");
                }
                table.occupyTable(order);
                if (order.isPaid()) {
                    table.setStatus("En limpieza");
                } else if (Boolean.TRUE.equals(d.getBoolean("paymentRequested"))) {
                    table.setStatus("Pendiente de pago");
                }
            }
            return tables;
        } catch (MongoException | ClassCastException | NullPointerException ex) {
            throw mongoFailure();
        }
    }

    public static List<Table> loadCustomerTable(int orderId) throws IOException {
        try {
            Document d = collection("orders").find(Filters.and(Filters.eq("_id", orderId), Filters.eq("active", true), Filters.eq("paid", false))).first();
            if (d == null) {
                return List.of();
            }
            Order order = toOrder(d);
            Document table = collection("tables").find(Filters.eq("_id", order.getTableNumber())).first();
            if (table == null) {
                throw new IOException("Mesa no existe.");
            }
            Table result = new Table(table.getInteger("_id"), table.getInteger("capacity"));
            result.occupyTable(order);
            return List.of(result);
        } catch (MongoException ex) {
            throw mongoFailure();
        }
    }

    public static Document orderDocument(Order order) {
        List<Document> details = new ArrayList<>();
        for (OrderDetail item : order.getDetails()) {
            details.add(new Document("dish", dishDocument(item.getDish()))
            .append("quantity", item.getQuantity()).append("selectedPieces", item.getSelectedPieces())
            .append("removedIngredients", item.getRemovedIngredients()).append("unitSummary", item.getUnitSummary()));
        }
        List<Document> drinks = new ArrayList<>();
        for (Drink item : order.getDrinks()) {
            drinks.add(drinkDocument(item).append("quantity", item.getQuantity()));
        }
        List<Document> extras = new ArrayList<>();
        for (ExtraPortion item : order.getExtraPortions()) {
            extras.add(new Document("_id", item.getId())
            .append("name", item.getName()).append("price", new org.bson.types.Decimal128(Money.decimal(item.getPrice()))).append("quantity", item.getQuantity())
            .append("selectedPieces", item.getSelectedPieces()));
        }
        List<Document> sides = new ArrayList<>();
        for (Side item : order.getSides()) {
            sides.add(new Document("_id", item.getId()).append("name", item.getName()).append("quantity", item.getQuantity()));
        }
        return new Document("tableNumber", order.getTableNumber()).append("details", details).append("drinks", drinks)
        .append("extraPortions", extras).append("sides", sides)
        .append("subtotal", Money.stored(order.subtotalDecimal())).append("total", Money.stored(order.totalDecimal()))
        .append("taxBase", Money.stored(order.taxBaseDecimal())).append("vatRate", new org.bson.types.Decimal128(Order.VAT_RATE))
        .append("vat", Money.stored(order.vatDecimal())).append("tipPercentage", new org.bson.types.Decimal128(java.math.BigDecimal.valueOf(order.getTip().getPercentage())))
        .append("tipAmount", Money.stored(order.tipDecimal()));
    }

    public static Order toOrder(Document doc) {
        Order order = new Order(doc.getInteger("_id"), doc.getInteger("tableNumber"));
        for (Document d : doc.getList("details", Document.class)) {
            order.addDetail(new OrderDetail(toDish(d.get("dish", Document.class)),
            d.getInteger("quantity"), d.getString("selectedPieces"), d.getString("removedIngredients"), d.getString("unitSummary")));
        }
        for (Document d : doc.getList("drinks", Document.class)) {
            order.addDrink(new Drink(toDrink(d), d.getInteger("quantity")));
        }
        for (Document d : doc.getList("extraPortions", Document.class)) {
            order.addExtraPortion(new ExtraPortion(
            new ExtraPortion(d.getInteger("_id"), d.getString("name"), number(d, "price")), d.getInteger("quantity"), d.getString("selectedPieces")));
        }
        for (Document d : doc.getList("sides", Document.class)) {
            order.addSide(new Side(new Side(d.getInteger("_id"), d.getString("name")), d.getInteger("quantity")));
        }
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
            for (Document d : collection("orders").find(Filters.and(Filters.eq("paid", true), Filters.gte("paidAt", ec.edu.espe.saborcode.util.DateUtil.start(ec.edu.espe.saborcode.util.DateUtil.today())), Filters.lt("paidAt", ec.edu.espe.saborcode.util.DateUtil.start(ec.edu.espe.saborcode.util.DateUtil.today().plusDays(1)))))) {
                orders.add(toOrder(d));
            }
            return orders;
        } catch (MongoException | ClassCastException | NullPointerException ex) {
            throw mongoFailure();
        }
    }

    public static String saveSalesReport(List<Order> orders) throws IOException {
        try {
            String id = UUID.randomUUID().toString();
            List<List<String>> rows = new ArrayList<>();
            java.math.BigDecimal total = java.math.BigDecimal.ZERO;
            for (Order o : orders) {
                rows.add(List.of(String.valueOf(o.getId()), String.valueOf(o.getTableNumber()), "$" + o.totalDecimal()));
                total = total.add(o.totalDecimal());
            }
            collection("salesReports").insertOne(new Document("_id", id).append("reportType", "Ventas").append("period", today())
            .append("generated", ec.edu.espe.saborcode.util.DateUtil.format(new Date())).append("columns", List.of("Pedido", "Mesa", "Total cobrado"))
            .append("rows", rows).append("summary", "Total cobrado: $" + total).append("createdAt", new Date()));
            return id;
        } catch (MongoException ex) {
            throw mongoFailure();
        }
    }
}
