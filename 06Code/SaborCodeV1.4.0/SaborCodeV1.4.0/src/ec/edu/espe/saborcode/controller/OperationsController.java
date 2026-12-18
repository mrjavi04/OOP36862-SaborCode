package ec.edu.espe.saborcode.controller;

import ec.edu.espe.saborcode.model.CatalogProduct;
import ec.edu.espe.saborcode.model.Manager;
import ec.edu.espe.saborcode.service.CatalogService;
import ec.edu.espe.saborcode.service.InventoryService;
import ec.edu.espe.saborcode.service.OrderService;
import ec.edu.espe.saborcode.service.WaiterCallService;
import java.io.IOException;
import java.util.List;
import java.util.Objects;
import org.bson.Document;

/**
 * SaborCodeV1.4.0
 * @author Anghelo Suntaxi, Daniel Sangoquiza, Denis Paucar, Codex, @ESPE
 */
public final class OperationsController {
    private final OrderService orderService;
    private final CatalogService catalogService;
    private final InventoryService inventoryService;
    private final WaiterCallService waiterCallService;

    private final Manager.Session session;
    private final String mode;
    public OperationsController(Manager.Session session, String mode) {
        this(session, mode, new OrderService(), new WaiterCallService(), new InventoryService(), new CatalogService());
    }

    public OperationsController(Manager.Session session, String mode, OrderService orderService, WaiterCallService waiterCallService, InventoryService inventoryService, CatalogService catalogService) {
        this.orderService = Objects.requireNonNull(orderService);
        this.waiterCallService = Objects.requireNonNull(waiterCallService);
        this.inventoryService = Objects.requireNonNull(inventoryService);
        this.catalogService = Objects.requireNonNull(catalogService);
        this.session = session;
        this.mode = mode;
    }

    public List<Document> fetch() throws IOException {
        return switch (mode) {
            case "KITCHEN" -> orderService.kitchen(session);
            case "CALLS" -> waiterCallService.list(session);
            case "RECIPES" -> inventoryService.recipes(session);
            case "MOVEMENTS" -> inventoryService.movements(session);
            default -> CatalogService.COLLECTIONS.contains(mode) ? catalogService.list(session, mode):inventoryService.ingredients(session);
        };
    }

    public void advanceOrder(int id, String state) throws IOException {
        orderService.advance(session, id, state);
    }

    public void advanceCall(String id, String state) throws IOException {
        waiterCallService.advance(session, id, state);
    }

    public List<Document> ingredients() throws IOException {
        return inventoryService.ingredients(session);
    }

    public List<Document> recipeProducts() throws IOException {
        return inventoryService.recipeProducts(session);
    }

    public void saveRecipe(String id, List<Document> components, boolean create) throws IOException {
        inventoryService.saveRecipe(session, id, components, create);
    }

    public void createIngredient(String name, String unit, long minimum) throws IOException {
        inventoryService.createIngredient(session, name, unit, minimum);
    }

    public void restock(String id, long qty) throws IOException {
        inventoryService.restock(session, id, qty);
    }

    public void editIngredient(String id, String name, String unit, long minimum) throws IOException {
        inventoryService.editIngredient(session, id, name, unit, minimum);
    }

    public void deleteIngredient(String id) throws IOException {
        inventoryService.deleteIngredient(session, id);
    }

    public void deleteRecipe(String id) throws IOException {
        inventoryService.deleteRecipe(session, id);
    }

    public void deleteProduct(int id) throws IOException {
        catalogService.deleteProduct(session, mode, id);
    }

    public void ingredientActive(String id, boolean active) throws IOException {
        inventoryService.setIngredientActive(session, id, active);
    }

    public void recipeActive(String id, boolean active) throws IOException {
        inventoryService.setRecipeActive(session, id, active);
    }

    public void createProduct(CatalogProduct product) throws IOException {
        catalogService.create(session, mode, product);
    }

    public void updateProduct(CatalogProduct product) throws IOException {
        catalogService.update(session, mode, product);
    }

    public void productActive(int id, boolean active) throws IOException {
        catalogService.setActive(session, mode, id, active);
    }
}
