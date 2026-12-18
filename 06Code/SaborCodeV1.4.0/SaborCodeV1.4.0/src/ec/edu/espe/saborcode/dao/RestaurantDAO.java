package ec.edu.espe.saborcode.dao;

import com.mongodb.MongoException;
import com.mongodb.client.MongoCollection;
import com.mongodb.client.model.Filters;
import com.mongodb.client.model.Sorts;
import ec.edu.espe.saborcode.controller.MenuController;
import ec.edu.espe.saborcode.model.ChickenPiece;
import ec.edu.espe.saborcode.model.Dish;
import ec.edu.espe.saborcode.model.Drink;
import ec.edu.espe.saborcode.model.ExtraPortion;
import ec.edu.espe.saborcode.model.Order;
import ec.edu.espe.saborcode.model.OrderDetail;
import ec.edu.espe.saborcode.model.Side;
import ec.edu.espe.saborcode.model.StorageKeys;
import ec.edu.espe.saborcode.model.Table;
import ec.edu.espe.saborcode.model.Tip;
import ec.edu.espe.saborcode.util.DateUtil;
import ec.edu.espe.saborcode.util.Money;
import java.io.IOException;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.UUID;
import org.bson.Document;
import org.bson.types.Decimal128;
import static ec.edu.espe.saborcode.util.MongoDBConnection.database;

/**
 * SaborCodeV1.4.0
 * @author Anghelo Suntaxi, Daniel Sangoquiza, Denis Paucar, Codex, @ESPE
 */
public class RestaurantDAO {
    private static MongoCollection<Document> drinksCollection() throws IOException {
        return database().getCollection(StorageKeys.DRINKS);
    }

    private static Document drinkDocument(Drink drink) {
        return new Document("_id", drink.getId())
                .append("name", drink.getName())
                .append("price", Money.stored(Money.decimal(drink.getPrice())));
    }

    private static Drink toDrink(Document doc) {
        return new Drink(doc.getInteger("_id"), doc.getString("name"),Money.decimal(doc.get("price")).doubleValue());
    }

    private static IOException mongoFailure() {
        return new IOException("No se pudo completar la operacion con MongoDB. Revise la conexion, permisos e IP autorizada en Atlas; consulte Mostrar todo antes de reintentar.");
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

    private static MongoCollection<Document> collection(String name) throws IOException {
        return database().getCollection(name);
    }

    private static List<Document> readCatalog(String name) throws IOException {
        return collection(name).find(Filters.ne("active", false)).sort(Sorts.ascending("_id")).into(new ArrayList<Document>());
    }

    private static Document dishDocument(Dish d) {
        return new Document("_id", d.getId()).append("name", d.getName())
        .append("price", new Decimal128(Money.decimal(d.getPrice()))).append("description", d.getDescription());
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
            for (Document d : readCatalog(StorageKeys.DISHES)) {
                menu.addDish(toDish(d));
            }
            menu.getChickenPiecesMenu().clear();
            for (Document d : readCatalog(StorageKeys.CHICKEN_PIECES)) {
                menu.addChickenPiece(new ChickenPiece(d.getInteger("_id"), d.getString("name")));
            }
            menu.getSidesMenu().clear();
            for (Document d : readCatalog(StorageKeys.SIDES)) {
                menu.addSide(new Side(d.getInteger("_id"), d.getString("name")));
            }
            menu.getExtraPortionsMenu().clear();
            for (Document d : readCatalog(StorageKeys.EXTRA_PORTIONS)) {
                menu.addExtraPortion(new ExtraPortion(d.getInteger("_id"), d.getString("name"), number(d, "price")));
            }
        } catch (MongoException | ClassCastException | NullPointerException ex) {
            throw mongoFailure();
        }
    }

    public static List<Table> loadCloudTables() throws IOException {
        try {
            List<Table> tables = new ArrayList<>();
            for (Document d : readCatalog(StorageKeys.TABLES)) {
                tables.add(new Table(d.getInteger("_id"), d.getInteger("capacity")));
            }
            for (Document d : collection(StorageKeys.ORDERS).find(Filters.eq("active", true))) {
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
            Document d = collection(StorageKeys.ORDERS).find(Filters.and(Filters.eq("_id", orderId), Filters.eq("active", true), Filters.eq("paid", false))).first();
            if (d == null) {
                return List.of();
            }
            Order order = toOrder(d);
            Document table = collection(StorageKeys.TABLES).find(Filters.eq("_id", order.getTableNumber())).first();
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
            .append("name", item.getName()).append("price", new Decimal128(Money.decimal(item.getPrice()))).append("quantity", item.getQuantity())
            .append("selectedPieces", item.getSelectedPieces()));
        }
        List<Document> sides = new ArrayList<>();
        for (Side item : order.getSides()) {
            sides.add(new Document("_id", item.getId()).append("name", item.getName()).append("quantity", item.getQuantity()));
        }
        return new Document("tableNumber", order.getTableNumber()).append(StorageKeys.DETAILS, details).append(StorageKeys.DRINKS, drinks)
        .append(StorageKeys.EXTRA_PORTIONS, extras).append(StorageKeys.SIDES, sides)
        .append("subtotal", Money.stored(order.subtotalDecimal())).append("total", Money.stored(order.totalDecimal()))
        .append("taxBase", Money.stored(order.taxBaseDecimal())).append("vatRate", new Decimal128(Order.VAT_RATE))
        .append("vat", Money.stored(order.vatDecimal())).append("tipPercentage", new Decimal128(BigDecimal.valueOf(order.getTip().getPercentage())))
        .append("tipAmount", Money.stored(order.tipDecimal()));
    }

    public static Order toOrder(Document doc) {
        Order order = new Order(doc.getInteger("_id"), doc.getInteger("tableNumber"));
        for (Document d : doc.getList(StorageKeys.DETAILS, Document.class)) {
            order.addDetail(new OrderDetail(toDish(d.get("dish", Document.class)),
            d.getInteger("quantity"), d.getString("selectedPieces"), d.getString("removedIngredients"), d.getString("unitSummary")));
        }
        for (Document d : doc.getList(StorageKeys.DRINKS, Document.class)) {
            order.addDrink(new Drink(toDrink(d), d.getInteger("quantity")));
        }
        for (Document d : doc.getList(StorageKeys.EXTRA_PORTIONS, Document.class)) {
            order.addExtraPortion(new ExtraPortion(
            new ExtraPortion(d.getInteger("_id"), d.getString("name"), number(d, "price")), d.getInteger("quantity"), d.getString("selectedPieces")));
        }
        for (Document d : doc.getList(StorageKeys.SIDES, Document.class)) {
            order.addSide(new Side(new Side(d.getInteger("_id"), d.getString("name")), d.getInteger("quantity")));
        }
        order.setTip(new Tip(number(doc, "tipPercentage")));
        order.setPaid(Boolean.TRUE.equals(doc.getBoolean("paid")));
        return order;
    }

    public static String today() {
        return DateUtil.today().toString();
    }

    public static List<Order> readPaidOrdersToday() throws IOException {
        try {
            List<Order> orders = new ArrayList<>();
            for (Document d : collection(StorageKeys.ORDERS).find(Filters.and(Filters.eq("paid", true), Filters.gte("paidAt", DateUtil.start(DateUtil.today())), Filters.lt("paidAt", DateUtil.start(DateUtil.today().plusDays(1)))))) {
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
            BigDecimal total = BigDecimal.ZERO;
            for (Order o : orders) {
                rows.add(List.of(String.valueOf(o.getId()), String.valueOf(o.getTableNumber()), "$"  +  o.totalDecimal()));
                total = total.add(o.totalDecimal());
            }
            collection(StorageKeys.SALES_REPORTS).insertOne(new Document("_id", id).append("reportType", "Ventas").append("period", today())
            .append("generated", DateUtil.format(new Date())).append("columns", List.of("Pedido", "Mesa", "Total cobrado"))
            .append("rows", rows).append("summary", "Total cobrado: $"  +  total).append("createdAt", new Date()));
            return id;
        } catch (MongoException ex) {
            throw mongoFailure();
        }
    }
}
