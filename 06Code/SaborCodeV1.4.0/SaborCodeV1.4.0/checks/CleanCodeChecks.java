import ec.edu.espe.saborcode.dao.OperationsRepository;
import ec.edu.espe.saborcode.dao.ReportDAO;
import ec.edu.espe.saborcode.model.CartLine;
import ec.edu.espe.saborcode.model.Dish;
import ec.edu.espe.saborcode.model.Drink;
import ec.edu.espe.saborcode.model.Order;
import ec.edu.espe.saborcode.model.OrderCart;
import ec.edu.espe.saborcode.model.OrderDetail;
import ec.edu.espe.saborcode.model.StorageKeys;
import ec.edu.espe.saborcode.model.UnitSelection;
import ec.edu.espe.saborcode.service.CatalogService;
import java.lang.reflect.Proxy;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import org.bson.Document;

/**
 * SaborCodeV1.4.0
 * @author Anghelo Suntaxi, Daniel Sangoquiza, Denis Paucar, Codex, @ESPE
 */
public class CleanCodeChecks {
    private static int passed;

    private static void check(boolean result, String label) {
        if (!result) {
            throw new AssertionError(label);
        }
        passed++;
        System.out.println("PASS " + label);
    }

    private static void rejects(Runnable action, String label) {
        try {
            action.run();
        } catch (UnsupportedOperationException | IllegalStateException ex) {
            check(true, label);
            return;
        }
        throw new AssertionError(label);
    }

    public static void main(String[] args) throws Exception {
        Dish dish = new Dish(1, "Plato", 3.50, "Arroz");
        OrderDetail simple = new OrderDetail(dish, 2);
        OrderDetail custom = new OrderDetail(dish, 2, "Pechuga", "Arroz");
        check(simple.getSelectedPieces().isEmpty() && simple.getRemovedIngredients().isEmpty()
                && simple.getUnitSummary().isEmpty(), "constructor defaults");
        check(custom.getSelectedPieces().equals("Pechuga") && custom.getRemovedIngredients().equals("Arroz"),
                "chained constructor preserves selections");

        Order order = new Order(1, 1);
        order.addDetail(simple);
        order.addDrink(new Drink(1, "Jugo", 1.10));
        rejects(() -> order.getDetails().clear(), "open order details immutable");
        rejects(() -> order.getDrinks().clear(), "open order drinks immutable");
        rejects(() -> order.getExtraPortions().clear(), "open order extras immutable");
        rejects(() -> order.getSides().clear(), "open order sides immutable");
        dish.setPrice(99);
        check(order.calculateSubtotal() == 8.10, "catalog mutation does not alter order");
        order.getDetails().getFirst().getDish().setPrice(99);
        check(order.calculateSubtotal() == 8.10, "returned dish cannot alter order");
        order.removeItem(StorageKeys.DRINKS, 0);
        check(order.getDrinks().isEmpty() && order.calculateSubtotal() == 7, "named removal");
        order.setPaid(true);
        rejects(() -> order.removeItem(StorageKeys.DETAILS, 0), "paid order removal forbidden");

        OrderCart cart = new OrderCart();
        check(cart.isEmpty(), "new cart empty");
        CartLine drink = new CartLine(new Drink(new Drink(1, "Jugo", 1.10), 3),
                List.of(new UnitSelection("", List.of(), Map.of()), new UnitSelection("", List.of(), Map.of()),
                        new UnitSelection("", List.of(), Map.of())));
        cart.add(drink);
        check(cart.subtotal().compareTo(new BigDecimal("3.30")) == 0, "cart subtotal exact");
        rejects(() -> cart.lines().clear(), "cart snapshot immutable");
        cart.replace(0, drink);
        check(cart.get(0) == drink, "cart line replacement");
        cart.remove(0);
        check(cart.isEmpty(), "cart removal");

        AtomicInteger calls = new AtomicInteger();
        OperationsRepository repository = (OperationsRepository) Proxy.newProxyInstance(
                OperationsRepository.class.getClassLoader(), new Class<?>[]{OperationsRepository.class},
                (proxy, method, arguments) -> {
                    calls.incrementAndGet();
                    return switch (method.getName()) {
                        case "first" -> {
                            check(StorageKeys.RECIPES.equals(arguments[0]), "catalog selects injected recipe store");
                            yield new Document("components", List.of(new Document("ingredient", "@piece")));
                        }
                        case "list" -> {
                            check(StorageKeys.ORDERS.equals(arguments[0]), "report uses injected order store");
                            yield List.of(new Document("_id", 5));
                        }
                        default -> throw new AssertionError(method.getName());
                    };
                });
        check(new CatalogService(repository).needsPiece(StorageKeys.DISHES, 1), "catalog repository substitution");
        check(new ReportDAO(repository).paid(LocalDate.of(2026, 1, 1), LocalDate.of(2026, 1, 2)).size() == 1,
                "report repository substitution");
        check(calls.get() == 2, "no real database needed for injected repository tests");
        System.out.println("TOTAL PASS " + passed);
    }
}
