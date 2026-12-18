import ec.edu.espe.saborcode.model.CartLine;
import ec.edu.espe.saborcode.model.Dish;
import ec.edu.espe.saborcode.model.Manager;
import ec.edu.espe.saborcode.model.OrderDetail;
import ec.edu.espe.saborcode.model.UnitSelection;
import ec.edu.espe.saborcode.service.CatalogService;
import ec.edu.espe.saborcode.service.InventoryService;
import ec.edu.espe.saborcode.service.OrderService;
import java.util.List;
import java.util.Map;
import org.bson.Document;

/**
 * SaborCodeV1.4.0
 * @author Anghelo Suntaxi, Daniel Sangoquiza, Denis Paucar, Codex, @ESPE
 */
public final class RecipeIdChecks extends CrudBusinessChecks {
    private static List<Document> components(String recipeId) {
        return get("recipes", recipeId).getList("components", Document.class);
    }

    private static void pending(String recipeId) {
        check(Boolean.TRUE.equals(get("recipes", recipeId).getBoolean("needsReview")), recipeId + " pending review");
    }

    private static void draftTests(Manager.Session admin) throws Exception {
        new ec.edu.espe.saborcode.service.CatalogService().create(admin, "dishes", new ec.edu.espe.saborcode.model.CatalogProduct(1, "Ensalada", 2, "Lechuga, tomate", 0));
        new ec.edu.espe.saborcode.service.CatalogService().create(admin, "dishes", new ec.edu.espe.saborcode.model.CatalogProduct(99, "Ensalada especial", 2, "Lechuga, tomate", 0));
        check(components("details:1").equals(components("details:99")), "same description, different IDs");
        check(!new ec.edu.espe.saborcode.service.CatalogService().needsPiece("dishes", 1), "dish 1 has no implicit chicken");
        pending("details:1");
        new ec.edu.espe.saborcode.service.CatalogService().create(admin, "extraPortions", new ec.edu.espe.saborcode.model.CatalogProduct(8, "Arroz", 1, "", 0));
        check(components("extraPortions:8").getFirst().getString("ingredient").equals(ingredientId("Arroz")), "extra 8 is rice");
        pending("extraPortions:8");
        new ec.edu.espe.saborcode.service.CatalogService().create(admin, "extraPortions", new ec.edu.espe.saborcode.model.CatalogProduct(91, "Presa de Pollo", 1, "", 0));
        check(new ec.edu.espe.saborcode.service.CatalogService().needsPiece("extraPortions", 91), "explicit chicken extra at arbitrary ID");
        new ec.edu.espe.saborcode.service.CatalogService().create(admin, "dishes", new ec.edu.espe.saborcode.model.CatalogProduct(92, "Pollo especial", 3, "Presa de pollo, arroz", 0));
        check(new ec.edu.espe.saborcode.service.CatalogService().needsPiece("dishes", 92), "explicit chicken dish at arbitrary ID");
    }

    private static void setupTests(Manager.Session admin) throws Exception {
        records("dishes").add(new Document("_id", 2).append("name", "Tortilla").append("description", "Huevo, queso").append("active", true));
        records("dishes").add(new Document("_id", 8).append("name", "Habas").append("description", "Habas con queso").append("active", true));
        records("dishes").add(new Document("_id", 98).append("name", "Habas especiales").append("description", "Habas con queso").append("active", true));
        records("extraPortions").add(new Document("_id", 5).append("name", "Yuca").append("active", true));
        records("extraPortions").add(new Document("_id", 6).append("name", "Maíz").append("active", true));
        records("extraPortions").add(new Document("_id", 7).append("name", "Inactivo").append("active", false));
        records("chickenPieces").add(new Document("_id", 27).append("name", "Ala").append("ingredientId", "custom-wing").append("active", true));
        new ec.edu.espe.saborcode.service.InventoryService().createIngredient(admin, "Ingrediente real", "kg", 1000);
        new ec.edu.espe.saborcode.service.InventoryService().saveRecipe(admin, "details:1", List.of(component(ingredientId("Ingrediente real"), 250)), false);
        new ec.edu.espe.saborcode.service.InventoryService().restock(admin, ingredientId("Ingrediente real"), 5000);
        Document before = copy(get("recipes", "details:1"));
        Document stock = copy(get("ingredients", ingredientId("Ingrediente real")));
        new ec.edu.espe.saborcode.service.InventoryService().setup(admin);
        check(before.equals(get("recipes", "details:1")), "existing approved recipe unchanged");
        check(stock.equals(get("ingredients", ingredientId("Ingrediente real"))), "existing stock unchanged");
        check(!new ec.edu.espe.saborcode.service.CatalogService().needsPiece("dishes", 2), "setup dish 2 has no implicit chicken");
        check(components("details:8").equals(components("details:98")), "setup no range-based cheese rule");
        check(components("extraPortions:5").getFirst().getString("ingredient").equals(ingredientId("Yuca")), "setup extra 5 is yuca");
        check(components("extraPortions:6").getFirst().getString("ingredient").equals(ingredientId("Maíz")), "setup extra 6 is maize");
        check(get("recipes", "extraPortions:7") == null, "inactive product not initialized");
        check(get("ingredients", "custom-wing") != null, "existing piece mapping preserved");
        pending("details:2");
        pending("extraPortions:5");
        var recipes = records("recipes").stream().map(CrudBusinessChecks::copy).toList();
        var ingredients = records("ingredients").stream().map(CrudBusinessChecks::copy).toList();
        new ec.edu.espe.saborcode.service.InventoryService().setup(admin);
        check(recipes.equals(records("recipes")) && ingredients.equals(records("ingredients")), "setup idempotent");
    }

    private static void orderTests(Manager.Session admin) throws Exception {
        new ec.edu.espe.saborcode.service.CatalogService().create(admin, "tables", new ec.edu.espe.saborcode.model.CatalogProduct(111, "", 0, "", 4));
        var diner = Manager.loginDiner(111, new ec.edu.espe.saborcode.service.OrderService().open(admin,111));
        var unit = new UnitSelection("", List.of(), Map.of());
        var pendingDish = new CartLine(new OrderDetail(new Dish(99, "Ensalada especial", 2, "Lechuga, tomate"), 1), List.of(unit));
        rejects(() -> new ec.edu.espe.saborcode.service.OrderService().submit(diner, diner.getCustomerOrder(), List.of(pendingDish)), "pending recipe blocks order");
        var approved = new CartLine(new OrderDetail(new Dish(1, "Ensalada", 2, "Lechuga, tomate"), 2), List.of(unit, unit));
        new ec.edu.espe.saborcode.service.OrderService().submit(diner, diner.getCustomerOrder(), List.of(approved));
        check(InventoryService.stock(get("ingredients", ingredientId("Ingrediente real"))) == 4500, "deduct only saved recipe amount");
        check(InventoryService.stock(get("ingredients", ingredientId("Lechuga"))) == 0, "draft suggestion not deducted");
        get("recipes", "details:99").put("needsReview", false);
        get("recipes", "details:99").put("components", List.of());
        rejects(() -> new ec.edu.espe.saborcode.service.OrderService().submit(diner, diner.getCustomerOrder(), List.of(pendingDish)), "empty legacy recipe blocks order");
    }

    public static void main(String[] args) throws Exception {
        setup();
        var admin = staff("recipe-admin", "DEVELOPER");
        draftTests(admin);
        setupTests(admin);
        orderTests(admin);
        System.out.println("TOTAL PASS " + passed);
    }
}
