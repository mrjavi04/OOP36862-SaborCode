package ec.edu.espe.saborcode.service;

import com.mongodb.client.*;
import ec.edu.espe.saborcode.dao.OperationsDAO;
import ec.edu.espe.saborcode.model.*;
import java.io.IOException;
import java.math.BigDecimal;
import java.util.*;
import org.bson.Document;
import static com.mongodb.client.model.Filters.*;
import static com.mongodb.client.model.Sorts.*;
import static com.mongodb.client.model.Updates.*;
import static ec.edu.espe.saborcode.dao.OperationsDAO.*;
import static ec.edu.espe.saborcode.util.QuantityUtil.*;

/**
 * SaborCodeV1.3.0
 * @author Anghelo Suntaxi, Daniel Sangoquiza, Denis Paucar, Codex, @ESPE
 */
public final class InventoryService {
    public static String defaultUnit(String name) {
        String k = key(name);
        if (k.startsWith("presa:") || List.of("coca-cola", "fanta", "sprite", "pepsi", "gallito", "fuze tea", "colada morada", "choclo").contains(k)) {
            return "unidad";
        }
        return "porción";
    }

    public static String key(String name) {
        return name.trim().replaceAll("\\s+", " ").toLowerCase(Locale.ROOT);
    }

    public static long amount(String text) {
        long n = new BigDecimal(text.trim().replace(',', '.')).movePointRight(3).longValueExact();
        if (n<0 || n>1_000_000_000_000L) {
            throw new IllegalArgumentException("Cantidad fuera de rango.");
        }
        return n;
    }

    public static String format(long n) {
        return BigDecimal.valueOf(n, 3).stripTrailingZeros().toPlainString();
    }

    public static void setup(Manager.Session user) throws IOException {
        AuthorizationService.require(user, Permission.INVENTORY_EDIT);
        OperationsDAO.prepareCollections();
        transaction(session -> {
            for (Document piece : OperationsDAO.list("chickenPieces", session, ne("active", false), ascending("_id"))) {
                String name = "Presa: " + piece.getString("name");
                String ingredientId = piece.getString("ingredientId");
                if (ingredientId == null) {
                    Document existing = first("ingredients", session, eq("nameKey", key(name)));
                    if (existing == null) existing = first("ingredients", session, eq("_id", key(name)));
                    ingredientId = existing == null ? UUID.randomUUID().toString() : existing.getString("_id");
                    update("chickenPieces", session, eq("_id", piece.get("_id")), set("ingredientId", ingredientId));
                }
                CatalogService.ensureIngredient(session, ingredientId, name);
            }
            for (String kind : List.of("dishes", "drinks", "extraPortions", "sides")) {
                for (Document item : OperationsDAO.list(kind, session, ne("active", false), ascending("_id"))) {
                    int id = item.getInteger("_id");
                    if (first("recipes", session, eq("_id", CatalogService.recipeId(kind, id))) == null) {
                        CatalogService.createRecipeDraft(session, kind, id, item.getString("name"), item.getString("description"));
                    }
                }
            }
            return null;
        });
    }

    public static List<Document> ingredients(Manager.Session user) throws IOException {
        AuthorizationService.require(user, Permission.INVENTORY_VIEW);
        return OperationsDAO.list("ingredients", new Document(), ascending("name"));
    }

    public static List<Document> recipes(Manager.Session user) throws IOException {
        AuthorizationService.require(user, Permission.INVENTORY_EDIT);
        return OperationsDAO.list("recipes", new Document(), ascending("name"));
    }

    public static List<Document> movements(Manager.Session user) throws IOException {
        AuthorizationService.require(user, Permission.INVENTORY_EDIT);
        return OperationsDAO.list("inventoryMovements", new Document(), descending("date"));
    }

    public static List<Document> recipeProducts(Manager.Session user) throws IOException {
        AuthorizationService.require(user, Permission.INVENTORY_EDIT);
        List<Document> result = new ArrayList<>();
        for (String kind:List.of("dishes", "drinks", "extraPortions", "sides")) {
            for (Document d:OperationsDAO.list(kind, ne("active", false), ascending("name"))) {
                result.add(new Document("_id", CatalogService.recipeId(kind, d.getInteger("_id"))).append("name", d.getString("name")).append("description", d.getString("description")).append("components", List.of()));
            }
        }
        return result;
    }

    public static void createIngredient(Manager.Session user, String name, String unit, long minimum) throws IOException {
        AuthorizationService.require(user, Permission.INVENTORY_EDIT);
        if (name.isBlank() || unit.isBlank() || minimum<0) {
            throw new IOException("Datos inválidos.");
        }
        prepareCollections();
        if (first("ingredients", eq("nameKey", key(name))) != null) throw new IOException("Ya existe un ingrediente con ese nombre.");
        insert("ingredients", new Document("_id", UUID.randomUUID().toString()).append("nameKey", key(name)).append("name", name.trim()).append("unit", unit.trim()).append("stock", stored(0)).append("minimum", stored(minimum)).append("active", true));
    }

    public static void editIngredient(Manager.Session user, String id, String name, String unit, long minimum) throws IOException {
        AuthorizationService.require(user, Permission.INVENTORY_EDIT);
        if (name.isBlank() || unit.isBlank() || minimum<0) {
            throw new IOException("Datos inválidos.");
        }
        OperationsDAO.transaction(s -> {
            Document d = first("ingredients", s, eq("_id", id));
            if (d == null) {
                throw new IOException("Ingrediente no existe.");
            }
            if (first("ingredients", s, and(ne("_id", id), eq("nameKey", key(name)))) != null) throw new IOException("Ya existe un ingrediente con ese nombre.");
            boolean changed = !unit.equals(d.getString("unit"));
            boolean equivalent = changed && "porción".equals(d.getString("unit")) && "unidad".equals(unit) && "unidad".equals(defaultUnit(d.getString("name")));
            if (changed && !equivalent &&(stock(d) != 0 || first("inventoryMovements", s, eq("ingredient", id)) != null)) {
                throw new IOException("La unidad tiene existencias o movimientos. No se puede convertir sin una equivalencia real.");
            }
            if (changed && !equivalent) {
                updateMany("recipes", s, eq("components.ingredient", id), set("needsReview", true));
            }
            update("ingredients", s, eq("_id", id), combine(set("name", name.trim()), set("nameKey", key(name)), set("unit", unit), set("minimum", stored(minimum))));
            return null;
        });
    }

    public static void restock(Manager.Session user, String id, long qty) throws IOException {
        AuthorizationService.require(user, Permission.INVENTORY_EDIT);
        if (qty <= 0) {
            throw new IOException("Cantidad debe ser positiva.");
        }
        OperationsDAO.transaction(s -> {
            change(s, id, qty, "ENTRADA", null, user.getUsername());
            return null;
        });
    }

    public static void deleteIngredient(Manager.Session user, String id) throws IOException {
        AuthorizationService.require(user, Permission.INVENTORY_EDIT);
        prepareCollections();
        transaction(s -> {
            Document d = first("ingredients", s, eq("_id", id));
            if (d == null) {
                throw new IOException("Ingrediente no existe.");
            }
            update("ingredients", s, eq("_id", id), inc("deleteRevision", 1));
            if (stock(d) != 0 || first("inventoryMovements", s, eq("ingredient", id)) != null) {
                throw new IOException("El ingrediente tiene existencias o historial de movimientos.");
            }
            if (first("recipes", s, eq("components.ingredient", id)) != null || first("chickenPieces", s, or(eq("ingredientId", id), and(eq("ingredientId", null), eq("name", d.getString("name").replaceFirst("(?i)^presa: ", ""))))) != null || first("kitchenOrders", s, eq("reserved.ingredient", id)) != null) {
                throw new IOException("Ingrediente utilizado por recetas, presas u órdenes.");
            }
            delete("ingredients", s, eq("_id", id));
            return null;
        });
    }

    public static void deleteRecipe(Manager.Session user, String id) throws IOException {
        AuthorizationService.require(user, Permission.INVENTORY_EDIT);
        prepareCollections();
        transaction(s -> {
            if (first("recipes", s, eq("_id", id)) == null) {
                throw new IOException("Receta no existe.");
            }
            update("recipes", s, eq("_id", id), inc("deleteRevision", 1));
            String[] parts = id.split(":", 2);
            if (parts.length != 2) throw new IOException("Receta inválida.");
            String path = "details".equals(parts[0]) ? "details.dish._id" : parts[0] + "._id";
            int productId = Integer.parseInt(parts[1]);
            if (first("orders", s, and(eq("active", true), eq(path, productId))) != null)
                throw new IOException("Hay cuentas abiertas relacionadas con esta receta.");
            delete("recipes", s, eq("_id", id));
            return null;
        });
    }

    public static void setIngredientActive(Manager.Session user, String id, boolean active) throws IOException {
        AuthorizationService.require(user, Permission.INVENTORY_EDIT);
        OperationsDAO.prepareCollections();
        transaction(s -> {
            Document d = first("ingredients", s, eq("_id", id));
            if (d == null) {
                throw new IOException("Ingrediente no existe.");
            }
            if (!active) {
                if (stock(d) != 0) {
                    throw new IOException("No puede desactivar un ingrediente con existencias.");
                }
                if (first("recipes", s, and(ne("active", false), eq("components.ingredient", id))) != null) {
                    throw new IOException("Ingrediente utilizado por una receta activa.");
                }
                if (id.startsWith("presa: ") && first("recipes", s, and(ne("active", false), eq("components.ingredient", "@piece"))) != null) {
                    throw new IOException("Presa utilizada por recetas activas; desactive la presa del catálogo.");
                }
                if (first("kitchenOrders", s, and(eq("state", "PENDING"), eq("reserved.ingredient", id))) != null) {
                    throw new IOException("Ingrediente reservado en una orden pendiente.");
                }
            }
            update("ingredients", s, eq("_id", id), set("active", active));
            return null;
        });
    }

    private static Document product(ClientSession s, String id) throws IOException {
        String[] parts = id.split(":", -1);
        if (parts.length != 2) {
            throw new IOException("Código de producto inválido.");
        }
        String kind = parts[0].equals("details")?"dishes":parts[0];
        if (!List.of("dishes", "drinks", "extraPortions", "sides").contains(kind)) {
            throw new IOException("Tipo de producto inválido.");
        }
        Document d = first(kind, s, eq("_id", Integer.parseInt(parts[1])));
        if (d == null) {
            throw new IOException("Producto no existe.");
        }
        return d;
    }

    public static void saveRecipe(Manager.Session user, String id, List<Document> components, boolean create) throws IOException {
        AuthorizationService.require(user, Permission.INVENTORY_EDIT);
        OperationsDAO.prepareCollections();
        if (components.isEmpty()) {
            throw new IOException("La receta debe tener componentes.");
        }
        transaction(s -> {
            Document p = product(s, id);
            Document existing = first("recipes", s, eq("_id", id));
            if (create && existing != null) {
                throw new IOException("La receta ya existe. Seleccione Editar receta.");
            }
            if (!create && existing == null) {
                throw new IOException("Receta no existe.");
            }
            for (Document d:components) {
                if (scaled(d.get("amount")) <= 0) {
                    throw new IOException("Cantidad inválida.");
                }
                String ingredient = d.getString("ingredient");
                if (!"@piece".equals(ingredient) && update("ingredients", s, and(eq("_id", ingredient), ne("active", false)), inc("recipeRevision", 1)).getMatchedCount() != 1) {
                    throw new IOException("Ingrediente no disponible: "+ingredient);
                }
            }
            Document r = first("recipes", s, eq("_id", id));
            if (r == null) {
                insert("recipes", s, new Document("_id", id).append("name", p.getString("name")).append("components", components).append("active", true).append("needsReview", false));
            } else {
                update("recipes", s, eq("_id", id), combine(set("components", components), set("needsReview", false)));
            }
            return null;
        });
    }

    public static void setRecipeActive(Manager.Session user, String id, boolean active) throws IOException {
        AuthorizationService.require(user, Permission.INVENTORY_EDIT);
        OperationsDAO.prepareCollections();
        transaction(s -> {
            Document r = first("recipes", s, eq("_id", id));
            if (r == null) {
                throw new IOException("Receta no existe.");
            }
            if (active) {
                product(s, id);
                if (Boolean.TRUE.equals(r.getBoolean("needsReview")) || r.getList("components", Document.class).isEmpty()) {
                    throw new IOException("Revise la receta antes de activarla.");
                }
                for (Document d:r.getList("components", Document.class)) {
                    String ingredient = d.getString("ingredient");
                    if (!"@piece".equals(ingredient) && update("ingredients", s, and(eq("_id", ingredient), ne("active", false)), inc("recipeRevision", 1)).getMatchedCount() != 1) {
                        throw new IOException("Ingrediente no disponible: "+ingredient);
                    }
                }
            }
            update("recipes", s, eq("_id", id), set("active", active));
            return null;
        });
    }

    public static long stock(Document d) {
        return Ingredient.from(d).stock();
    }

    static void change(ClientSession s, String id, long delta, String type, Integer ticket, String actor) throws IOException {
        Document old = first("ingredients", s, eq("_id", id));
        if (old == null || Boolean.FALSE.equals(old.getBoolean("active"))) {
            throw new IOException("Ingrediente no disponible: "+id);
        }
        long before = stock(old), after = Math.addExact(before, delta);
        if (after<0) {
            throw new IOException("Existencias insuficientes: "+old.getString("name")+". Disponible: "+format(before)+", requerido: "+format(-delta));
        }
        if (update("ingredients", s, and(eq("_id", id), eq("stock", old.get("stock"))), set("stock", stored(after))).getMatchedCount() != 1) {
            throw new IOException("Existencias cambiaron. Vuelva a consultar.");
        }
        insert("inventoryMovements", s, new Document("ingredient", id).append("type", type).append("quantity", stored(delta)).append("before", stored(before)).append("after", stored(after)).append("ticket", ticket).append("actor", actor).append("date", new Date()));
    }

    public static Map<String, Long> calculate(List<Document> components, List<UnitSelection> units) throws IOException {
        Map<String, Long> result = new TreeMap<>();
        for (UnitSelection unit:units) {
            for (Document document:components) {
                Recipe.Component comp = new Recipe.Component(document.getString("ingredient"), scaled(document.get("amount")), document.getString("removable"));
                String removable = comp.removable();
                if (removable != null && !removable.isBlank() && unit.removed().stream().anyMatch(x -> key(x).equals(key(removable)))) {
                    continue;
                }
                String ingredient = comp.ingredient();
                if (ingredient.equals("@piece")) {
                    if (unit.piece() == null || unit.piece().isBlank()) {
                        throw new IOException("Seleccione una presa.");
                    }
                    ingredient = key("Presa: "+unit.piece());
                }
                long qty = comp.amount();
                if (qty <= 0) {
                    throw new IOException("Receta inválida.");
                }
                result.merge(ingredient, qty, Math::addExact);
            }
            for (var entry:unit.sides().entrySet()) {
                if (entry.getValue()>0) {
                    result.merge(key(entry.getKey()), Math.multiplyExact(1000L, entry.getValue()), Math::addExact);
                }
            }
        }
        return result;
    }

    private static boolean readyRecipe(Document recipe) {
        return recipe != null
                && !Boolean.FALSE.equals(recipe.getBoolean("active"))
                && !Boolean.TRUE.equals(recipe.getBoolean("needsReview"))
                && !recipe.getList("components", Document.class, List.of()).isEmpty();
    }

    static Map<String, Long> requirements(ClientSession s, String product, List<UnitSelection> units) throws IOException {
        Document recipe = first("recipes", s, eq("_id", product));
        if (!readyRecipe(recipe)) {
            throw new IOException("Receta no configurada o pendiente de revisión. Solicite al administrador configurar inventario para este producto.");
        }
        update("recipes", s, eq("_id", product), inc("orderRevision", 1));
        List<UnitSelection> baseUnits = units.stream().map(u -> new UnitSelection(u.piece(), u.removed(), Map.of())).toList();
        Map<String, Long> result = new TreeMap<>();
        for (UnitSelection unit:baseUnits) {
            Map<String, Long> perUnit = calculate(recipe.getList("components", Document.class), List.of(unit));
            String alias = unit.piece() == null?"":key("Presa: "+unit.piece());
            if (unit.piece() != null && !unit.piece().isBlank() && perUnit.containsKey(alias)) {
                Document piece = first("chickenPieces", s, and(eq("name", unit.piece()), ne("active", false)));
                if (piece == null) {
                    throw new IOException("Presa no disponible.");
                }
                String mapped = piece.getString("ingredientId");
                if (mapped != null && !mapped.equals(alias)) {
                    perUnit.merge(mapped, perUnit.remove(alias), Math::addExact);
                }
            }
            perUnit.forEach((k, v) -> result.merge(k, v, Math::addExact));
        }
        for (UnitSelection unit:units) {
            for (var side:unit.sides().entrySet()) {
                if (side.getValue()>0) {
                    Document catalogSide = first("sides", s, eq("name", side.getKey()));
                    if (catalogSide == null) {
                        throw new IOException("Condimento no encontrado: "+side.getKey());
                    }
                    Document sideRecipe = first("recipes", s, eq("_id", "sides:"+catalogSide.getInteger("_id")));
                    if (!readyRecipe(sideRecipe)) {
                        throw new IOException("Receta de condimento no configurada: "+side.getKey());
                    }
                    update("recipes", s, eq("_id", sideRecipe.getString("_id")), inc("orderRevision", 1));
                    var amounts = calculate(sideRecipe.getList("components", Document.class), Collections.nCopies(side.getValue(), new UnitSelection("", List.of(), Map.of())));
                    amounts.forEach((k, v) -> result.merge(k, v, Math::addExact));
                }
            }
        }
        return result;
    }
}
