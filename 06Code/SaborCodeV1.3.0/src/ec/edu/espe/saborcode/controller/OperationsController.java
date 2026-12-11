package ec.edu.espe.saborcode.controller;

import ec.edu.espe.saborcode.model.*;
import ec.edu.espe.saborcode.service.*;
import java.io.IOException;
import java.util.List;
import org.bson.Document;

/**
 * SaborCodeV1.3.0
 * @author Anghelo Suntaxi, Daniel Sangoquiza, Denis Paucar, Codex, @ESPE
 */
public final class OperationsController {
    private final Manager.Session session;
    private final String mode;
    public OperationsController(Manager.Session session, String mode) {
        this.session = session;
        this.mode = mode;
    }

    public List<Document> fetch() throws IOException {
        return switch (mode) {
            case "KITCHEN" -> OrderService.kitchen(session);
            case "CALLS" -> WaiterCallService.list(session);
            case "RECIPES" -> InventoryService.recipes(session);
            case "MOVEMENTS" -> InventoryService.movements(session);
            default -> CatalogService.COLLECTIONS.contains(mode)?CatalogService.list(session, mode):InventoryService.ingredients(session);
        };
    }

    public void advanceOrder(int id, String state) throws IOException {
        OrderService.advance(session, id, state);
    }

    public void advanceCall(String id, String state) throws IOException {
        WaiterCallService.advance(session, id, state);
    }

    public List<Document> ingredients() throws IOException {
        return InventoryService.ingredients(session);
    }

    public List<Document> recipeProducts() throws IOException {
        return InventoryService.recipeProducts(session);
    }

    public void saveRecipe(String id, List<Document> components, boolean create) throws IOException {
        InventoryService.saveRecipe(session, id, components, create);
    }

    public void createIngredient(String name, String unit, long minimum) throws IOException {
        InventoryService.createIngredient(session, name, unit, minimum);
    }

    public void restock(String id, long qty) throws IOException {
        InventoryService.restock(session, id, qty);
    }

    public void editIngredient(String id, String name, String unit, long minimum) throws IOException {
        InventoryService.editIngredient(session, id, name, unit, minimum);
    }

    public void deleteIngredient(String id) throws IOException {
        InventoryService.deleteIngredient(session, id);
    }

    public void deleteRecipe(String id) throws IOException {
        InventoryService.deleteRecipe(session, id);
    }

    public void deleteProduct(int id) throws IOException {
        CatalogService.deleteProduct(session, mode, id);
    }

    public void ingredientActive(String id, boolean active) throws IOException {
        InventoryService.setIngredientActive(session, id, active);
    }

    public void recipeActive(String id, boolean active) throws IOException {
        InventoryService.setRecipeActive(session, id, active);
    }

    public void saveProduct(int id, String name, double price, String description, int capacity, boolean create) throws IOException {
        CatalogService.save(session, mode, id, name, price, description, capacity, create);
    }

    public void productActive(int id, boolean active) throws IOException {
        CatalogService.setActive(session, mode, id, active);
    }
}
