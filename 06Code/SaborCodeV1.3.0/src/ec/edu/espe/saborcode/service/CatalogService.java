package ec.edu.espe.saborcode.service;

import com.mongodb.client.ClientSession;
import ec.edu.espe.saborcode.dao.OperationsDAO;
import ec.edu.espe.saborcode.model.*;
import java.io.IOException;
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
public final class CatalogService {
    public static final List<String> COLLECTIONS = List.of("dishes", "drinks", "chickenPieces", "extraPortions", "sides", "tables");
    public static String recipeId(String kind, int id) {
        return(kind.equals("dishes")?"details":kind)+":"+id;
    }

    public static boolean priced(String kind) {
        return List.of("dishes", "drinks", "extraPortions").contains(kind);
    }

    private static void authorize(Manager.Session user, String kind) throws IOException {
        if (!COLLECTIONS.contains(kind)) {
            throw new IOException("Catálogo inválido.");
        }
        AuthorizationService.require(user, kind.equals("tables")?Permission.TABLE_CATALOG:Permission.PRODUCTS);
    }

    public static List<Document> list(Manager.Session user, String kind) throws IOException {
        authorize(user, kind);
        return OperationsDAO.list(kind, new Document(), ascending("_id"));
    }

    public static void save(Manager.Session user, String kind, int id, String name, double price, String description, int capacity, boolean create) throws IOException {
        authorize(user, kind);
        if (id <= 0 ||(!kind.equals("tables") && name.isBlank()) ||(priced(kind) &&(!Double.isFinite(price) || price<0)) ||(kind.equals("tables") && capacity <= 0)) {
            throw new IOException("Datos inválidos.");
        }
        prepareCollections();
        transaction(s -> {
            Document old = first(kind, s, eq("_id", id));
            if (create && old != null) {
                throw new IOException("ID existente; seleccione el registro para editar o reactivar.");
            }
            if (!create && old == null) {
                throw new IOException("Registro no existe.");
            }
            if (kind.equals("tables") && old != null && first("orders", s, and(eq("tableNumber", id), eq("active", true))) != null) {
                throw new IOException("No se modifica una mesa ocupada.");
            }
            if (!kind.equals("tables") && first(kind, s, and(ne("_id", id), eq("name", name.trim()))) != null) {
                throw new IOException("Ya existe un registro con ese nombre.");
            }
            Document fields = new Document();
            if (kind.equals("tables")) {
                fields.append("capacity", capacity);
            } else {
                fields.append("name", name.trim());
            }
            if (priced(kind)) {
                fields.append("price", price);
            }
            if (kind.equals("dishes")) {
                fields.append("description", description.trim());
            }
            if (kind.equals("chickenPieces")) {
                String ingredient = old == null?"presa: #"+id:old.getString("ingredientId");
                if (ingredient == null) {
                    ingredient = InventoryService.key("Presa: "+old.getString("name"));
                }
                fields.append("ingredientId", ingredient);
                ensureIngredient(s, ingredient, "Presa: "+name.trim());
                if (old != null && !Objects.equals(old.getString("name"), name.trim())) {
                    update("ingredients", s, eq("_id", ingredient), set("name", "Presa: "+name.trim()));
                }
            }
            if (create) {
                insert(kind, s, new Document(fields).append("_id", id).append("active", true));
            } else {
                update(kind, s, eq("_id", id), new Document("$set", fields));
            }
            if (kind.equals("tables")) {
                return null;
            }
            if (kind.equals("chickenPieces")) {
                return null;
            }
            String rid = recipeId(kind, id);
            Document recipe = first("recipes", s, eq("_id", rid));
            if (recipe == null) {
                createRecipeDraft(s, kind, id, name.trim(), description);
            } else {
                Document changes = new Document("name", name.trim());
                if (kind.equals("dishes") && !Objects.equals(old == null?null:old.getString("description"), description.trim())) {
                    changes.append("needsReview", true);
                }
                update("recipes", s, eq("_id", rid), new Document("$set", changes));
            }
            return null;
        });
    }

    static void createRecipeDraft(ClientSession session, String kind, int id, String name, String description) throws IOException {
        List<Document> components = new ArrayList<>();
        if (kind.equals("dishes")) {
            if (description != null) {
                for (String part : description.split(",")) {
                    String ingredient = part.trim();
                    if (!ingredient.isEmpty()) {
                        addSuggestedComponent(session, components, ingredient, ingredient, true);
                    }
                }
            }
        } else {
            addSuggestedComponent(session, components, name, "", kind.equals("extraPortions"));
        }
        insert("recipes", session, new Document("_id", recipeId(kind, id))
                .append("name", name)
                .append("components", components)
                .append("active", true)
                .append("needsReview", true));
    }

    private static void addSuggestedComponent(ClientSession session, List<Document> components,
            String name, String removable, boolean allowsPiece) throws IOException {
        String ingredient = InventoryService.key(name);
        if (allowsPiece && ingredient.equals("presa de pollo")) {
            ingredient = "@piece";
        } else {
            ensureIngredient(session, ingredient, name);
        }
        components.add(new Document("ingredient", ingredient)
                .append("amount", stored(1000))
                .append("removable", removable));
    }

    static void ensureIngredient(ClientSession s, String id, String name) throws IOException {
        if (first("ingredients", s, eq("_id", id)) == null) {
            insert("ingredients", s, new Document("_id", id).append("name", name).append("unit", InventoryService.defaultUnit(name)).append("stock", stored(0)).append("minimum", stored(1000)).append("active", true));
        }
    }

    public static void deleteProduct(Manager.Session user, String kind, int id) throws IOException {
        authorize(user, kind);
        prepareCollections();
        transaction(s -> {
            Document item = first(kind, s, eq("_id", id));
            if (item == null) {
                throw new IOException("Registro no existe.");
            }
            if (update(kind, s, eq("_id", id), inc("deleteRevision", 1)).getMatchedCount() != 1) {
                throw new IOException("Registro cambió.");
            }
            String path = switch (kind) {
                case "dishes" -> "details.dish._id";
                case "drinks" -> "drinks._id";
                case "extraPortions" -> "extraPortions._id";
                case "sides" -> "sides._id";
                case "tables" -> "tableNumber";
                default -> null;
            };
            if (first("orders", s, path == null || kind.equals("sides")?eq("active", true):and(eq("active", true), eq(path, id))) != null) {
                throw new IOException("Hay cuentas abiertas relacionadas; cierre las cuentas antes de eliminar.");
            }
            if (!kind.equals("tables") && !kind.equals("chickenPieces")) {
                delete("recipes", s, eq("_id", recipeId(kind, id)));
            }
            delete(kind, s, eq("_id", id));
            return null;
        });
    }

    public static void setActive(Manager.Session user, String kind, int id, boolean active) throws IOException {
        authorize(user, kind);
        prepareCollections();
        transaction(s -> {
            if (first(kind, s, eq("_id", id)) == null) {
                throw new IOException("Registro no existe.");
            }
            if (kind.equals("tables") && first("orders", s, and(eq("tableNumber", id), eq("active", true))) != null) {
                throw new IOException("Mesa ocupada.");
            }
            update(kind, s, eq("_id", id), set("active", active));
            return null;
        });
    }

    public static void requireAvailable(ClientSession s, String kind, int id, List<UnitSelection> units, Document item) throws IOException {
        String collection = kind.equals("details")?"dishes":kind;
        if (!COLLECTIONS.contains(collection) || collection.equals("tables") || collection.equals("chickenPieces")) {
            throw new IOException("Producto inválido.");
        }
        if (update(collection, s, and(eq("_id", id), ne("active", false)), inc("orderRevision", 1)).getMatchedCount() != 1) {
            throw new IOException("Producto no disponible.");
        }
        Document actual = first(collection, s, eq("_id", id));
        Document chosen = kind.equals("details")?item.get("dish", Document.class):item;
        if (!Objects.equals(actual.get("name"), chosen.get("name")) ||(priced(collection) && Double.compare(((Number) actual.get("price")).doubleValue(),((Number) chosen.get("price")).doubleValue()) != 0) ||(kind.equals("details") && !Objects.equals(actual.get("description"), chosen.get("description")))) {
            throw new IOException("El producto cambió. Vuelva a seleccionarlo.");
        }
        for (UnitSelection u:units) {
            if (u.piece() != null && !u.piece().isBlank() && update("chickenPieces", s, and(eq("name", u.piece()), ne("active", false)), inc("orderRevision", 1)).getMatchedCount() != 1) {
                throw new IOException("Presa no disponible: "+u.piece());
            }
            for (String side:u.sides().keySet()) {
                if (update("sides", s, and(eq("name", side), ne("active", false)), inc("orderRevision", 1)).getMatchedCount() != 1) {
                    throw new IOException("Acompañamiento no disponible: "+side);
                }
            }
        }
    }

    public static boolean needsPiece(String kind, int id) throws IOException {
        Document r = first("recipes", eq("_id", recipeId(kind, id)));
        return r != null && r.getList("components", Document.class).stream().anyMatch(c -> "@piece".equals(c.getString("ingredient")));
    }
}
