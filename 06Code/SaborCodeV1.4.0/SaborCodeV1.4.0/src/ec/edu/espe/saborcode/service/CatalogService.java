package ec.edu.espe.saborcode.service;

import com.mongodb.client.ClientSession;
import ec.edu.espe.saborcode.dao.OperationsDAO;
import ec.edu.espe.saborcode.dao.OperationsRepository;
import ec.edu.espe.saborcode.model.CatalogProduct;
import ec.edu.espe.saborcode.model.Manager;
import ec.edu.espe.saborcode.model.Permission;
import ec.edu.espe.saborcode.model.StorageKeys;
import ec.edu.espe.saborcode.model.UnitSelection;
import ec.edu.espe.saborcode.model.WorkflowStates;
import ec.edu.espe.saborcode.util.Money;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import org.bson.Document;
import static com.mongodb.client.model.Filters.and;
import static com.mongodb.client.model.Filters.eq;
import static com.mongodb.client.model.Filters.ne;
import static com.mongodb.client.model.Filters.nin;
import static com.mongodb.client.model.Filters.or;
import static com.mongodb.client.model.Sorts.ascending;
import static com.mongodb.client.model.Updates.combine;
import static com.mongodb.client.model.Updates.inc;
import static com.mongodb.client.model.Updates.set;
import static ec.edu.espe.saborcode.util.QuantityUtil.stored;

/**
 * SaborCodeV1.4.0
 * @author Anghelo Suntaxi, Daniel Sangoquiza, Denis Paucar, Codex, @ESPE
 */
public final class CatalogService {
    private final OperationsRepository repository;

    public CatalogService() {
        this(new OperationsDAO());
    }

    public CatalogService(OperationsRepository repository) {
        this.repository = Objects.requireNonNull(repository);
    }

    public static final List<String> COLLECTIONS = List.of(StorageKeys.DISHES, StorageKeys.DRINKS, StorageKeys.CHICKEN_PIECES, StorageKeys.EXTRA_PORTIONS, StorageKeys.SIDES, StorageKeys.TABLES);
    public static String recipeId(String kind, int id) {
        return(kind.equals(StorageKeys.DISHES) ? StorageKeys.DETAILS : kind) + ":" + id;
    }

    public static boolean priced(String kind) {
        return List.of(StorageKeys.DISHES, StorageKeys.DRINKS, StorageKeys.EXTRA_PORTIONS).contains(kind);
    }

    private static void authorize(Manager.Session user, String kind) throws IOException {
        if (!COLLECTIONS.contains(kind)) {
            throw new IOException("Catálogo inválido.");
        }
        AuthorizationService.require(user, kind.equals(StorageKeys.TABLES) ? Permission.TABLE_CATALOG : Permission.PRODUCTS);
    }

    public List<Document> list(Manager.Session user, String kind) throws IOException {
        authorize(user, kind);
        return repository.list(kind, eq("deletedAt", null), ascending("_id"));
    }

    public void create(Manager.Session user, String kind, CatalogProduct product) throws IOException {
        validateProduct(user, kind, product);
        repository.transaction(session -> {
            int id = product.id() <= 0 ? repository.nextCatalogId(session, kind) : product.id();
            if (repository.first(kind, session, eq("_id", id)) != null) {
                throw new IOException("ID existente; seleccione el registro para editar o reactivar.");
            }
            Document fields = productFields(session, kind, id, product, null);
            repository.insert(kind, session, fields.append("_id", id).append("active", true));
            synchronizeRecipe(session, kind, id, product, null);
            return null;
        });
    }

    public void update(Manager.Session user, String kind, CatalogProduct product) throws IOException {
        validateProduct(user, kind, product);
        if (product.id() <= 0) {
            throw new IOException("Datos inválidos.");
        }
        repository.transaction(session -> {
            int id = product.id();
            Document old = repository.first(kind, session, eq("_id", id));
            if (old == null || old.get("deletedAt") != null) {
                throw new IOException("Registro no existe.");
            }
            if (StorageKeys.TABLES.equals(kind) && repository.first(StorageKeys.ORDERS, session,
                    and(eq("tableNumber", id), eq("active", true))) != null) {
                throw new IOException("No se modifica una mesa ocupada.");
            }
            Document fields = productFields(session, kind, id, product, old);
            repository.update(kind, session, eq("_id", id), new Document("$set", fields));
            synchronizeRecipe(session, kind, id, product, old);
            return null;
        });
    }

    private void validateProduct(Manager.Session user, String kind, CatalogProduct product) throws IOException {
        authorize(user, kind);
        boolean table = StorageKeys.TABLES.equals(kind);
        if ((!table && product.name().isBlank()) || (table && product.capacity() <= 0)) {
            throw new IOException("Datos inválidos.");
        }
        if (priced(kind)) {
            Money.price(product.price());
        }
        repository.prepareCollections();
    }

    private Document productFields(ClientSession session, String kind, int id, CatalogProduct product, Document old) throws IOException {
        if (StorageKeys.TABLES.equals(kind)) {
            return new Document("capacity", product.capacity());
        }
        String name = product.name().trim();
        String nameKey = InventoryService.key(name);
        if (repository.first(kind, session, and(ne("_id", id), eq("nameKey", nameKey))) != null) {
            throw new IOException("Ya existe un registro con ese nombre.");
        }
        Document fields = new Document("name", name).append("nameKey", nameKey);
        if (priced(kind)) {
            fields.append("price", Money.stored(Money.price(product.price())));
        }
        if (StorageKeys.DISHES.equals(kind)) {
            fields.append("description", product.description().trim());
        }
        if (StorageKeys.CHICKEN_PIECES.equals(kind)) {
            fields.append("ingredientId", synchronizePiece(session, name, old));
        }
        return fields;
    }

    private String synchronizePiece(ClientSession session, String name, Document old) throws IOException {
        String ingredientName = "Presa: "  +  name;
        String ingredient;
        if (old == null) {
            Document existing = repository.first(StorageKeys.INGREDIENTS, session,
                    eq("nameKey", InventoryService.key(ingredientName)));
            ingredient = existing == null ? UUID.randomUUID().toString() : existing.getString("_id");
        } else {
            ingredient = old.getString("ingredientId");
            if (ingredient == null) {
                ingredient = InventoryService.key("Presa: "  +  old.getString("name"));
            }
        }
        ensureIngredient(session, ingredient, ingredientName);
        if (old != null && !Objects.equals(old.getString("name"), name)) {
            repository.update(StorageKeys.INGREDIENTS, session, eq("_id", ingredient),
                    combine(set("name", ingredientName), set("nameKey", InventoryService.key(ingredientName))));
        }
        return ingredient;
    }

    private void synchronizeRecipe(ClientSession session, String kind, int id, CatalogProduct product, Document old) throws IOException {
        if (StorageKeys.TABLES.equals(kind) || StorageKeys.CHICKEN_PIECES.equals(kind)) {
            return;
        }
        String recipeId = recipeId(kind, id);
        String name = product.name().trim();
        Document recipe = repository.first(StorageKeys.RECIPES, session, eq("_id", recipeId));
        if (recipe == null) {
            createRecipeDraft(session, kind, id, name, product.description());
            return;
        }
        Document changes = new Document("name", name);
        String previousDescription = old == null ? null : old.getString("description");
        if (StorageKeys.DISHES.equals(kind) && !Objects.equals(previousDescription, product.description().trim())) {
            changes.append("needsReview", true);
        }
        repository.update(StorageKeys.RECIPES, session, eq("_id", recipeId), new Document("$set", changes));
    }

    void createRecipeDraft(ClientSession session, String kind, int id, String name, String description) throws IOException {
        List<Document> components = new ArrayList<>();
        if (kind.equals(StorageKeys.DISHES)) {
            if (description != null) {
                for (String part : description.split(",")) {
                    String ingredient = part.trim();
                    if (!ingredient.isEmpty()) {
                        addSuggestedComponent(session, components, ingredient, ingredient, true);
                    }
                }
            }
        } else {
            addSuggestedComponent(session, components, name, "", kind.equals(StorageKeys.EXTRA_PORTIONS));
        }
        repository.insert(StorageKeys.RECIPES, session, new Document("_id", recipeId(kind, id))
                .append("name", name)
                .append("components", components)
                .append("active", true)
                .append("needsReview", true));
    }

    private void addSuggestedComponent(ClientSession session, List<Document> components,
            String name, String removable, boolean allowsPiece) throws IOException {
        String ingredient = InventoryService.key(name);
        if (allowsPiece && ingredient.equals("presa de pollo")) {
            ingredient = "@piece";
        } else {
            Document existing = repository.first(StorageKeys.INGREDIENTS, session, eq("nameKey", InventoryService.key(name)));
            if (existing != null) {
                ingredient = existing.getString("_id");
            }
            else { ingredient = UUID.randomUUID().toString();
                ensureIngredient(session, ingredient, name); }
        }
        components.add(new Document("ingredient", ingredient)
                .append("amount", stored(1000))
                .append("removable", removable));
    }

    void ensureIngredient(ClientSession s, String id, String name) throws IOException {
        if (repository.first(StorageKeys.INGREDIENTS, s, eq("_id", id)) == null) {
            repository.insert(StorageKeys.INGREDIENTS, s, new Document("_id", id).append("name", name).append("nameKey", InventoryService.key(name)).append("unit", InventoryService.defaultUnit(name)).append("stock", stored(0)).append("minimum", stored(1000)).append("active", true));
        }
    }

    public void deleteProduct(Manager.Session user, String kind, int id) throws IOException {
        authorize(user, kind);
        repository.prepareCollections();
        repository.transaction(s -> {
            Document item = repository.first(kind, s, eq("_id", id));
            if (item == null || item.get("deletedAt") != null) {
                throw new IOException("Registro no existe.");
            }
            if (repository.update(kind, s, eq("_id", id), inc("deleteRevision", 1)).getMatchedCount() != 1) {
                throw new IOException("Registro cambió.");
            }
            String path = switch (kind) {
                case StorageKeys.DISHES -> "details.dish._id";
                case StorageKeys.DRINKS -> "drinks._id";
                case StorageKeys.EXTRA_PORTIONS -> "extraPortions._id";
                case StorageKeys.SIDES -> "sides._id";
                case StorageKeys.TABLES -> "tableNumber";
                default -> null;
            };
            if (repository.first(StorageKeys.ORDERS, s, path == null ? and(eq("active", true), or(eq("details.selectedPieces", item.getString("name")), eq("extraPortions.selectedPieces", item.getString("name")))) : and(eq("active", true), eq(path, id))) != null) {
                throw new IOException("Hay cuentas abiertas relacionadas; cierre las cuentas antes de eliminar.");
            }
            if (kind.equals(StorageKeys.SIDES) && repository.first(StorageKeys.KITCHEN_ORDERS, s, and(nin("state", WorkflowStates.DELIVERED, WorkflowStates.CANCELLED), eq("lines.selectedSides", item.getString("name")))) != null)
                {
                throw new IOException("Acompañamiento reservado en una orden pendiente.");
            }
            if (kind.equals(StorageKeys.CHICKEN_PIECES)) {
                String ingredient = item.getString("ingredientId");
                if (ingredient == null) {
                    ingredient = InventoryService.key("Presa: "  +  item.getString("name"));
                }
                if (repository.first(StorageKeys.KITCHEN_ORDERS, s, and(nin("state", WorkflowStates.DELIVERED, WorkflowStates.CANCELLED), eq("reserved.ingredient", ingredient))) != null)
                    {
                    throw new IOException("Presa reservada en una orden pendiente.");
                }
                if (repository.first(StorageKeys.RECIPES, s, and(ne("active", false), eq("components.ingredient", ingredient))) != null)
                    {
                    throw new IOException("Ingrediente utilizado en una receta activa.");
                }
                repository.update(StorageKeys.INGREDIENTS, s, eq("_id", ingredient), set("active", false));
            }
            if (!kind.equals(StorageKeys.TABLES) && !kind.equals(StorageKeys.CHICKEN_PIECES)) {
                repository.update(StorageKeys.RECIPES, s, eq("_id", recipeId(kind, id)), set("active", false));
            }
            repository.update(kind, s, eq("_id", id), combine(set("active", false), set("deletedAt", new Date())));
            return null;
        });
    }

    public void setActive(Manager.Session user, String kind, int id, boolean active) throws IOException {
        authorize(user, kind);
        repository.prepareCollections();
        repository.transaction(s -> {
            if (repository.first(kind, s, eq("_id", id)) == null) {
                throw new IOException("Registro no existe.");
            }
            if (kind.equals(StorageKeys.TABLES) && repository.first(StorageKeys.ORDERS, s, and(eq("tableNumber", id), eq("active", true))) != null) {
                throw new IOException("Mesa ocupada.");
            }
            repository.update(kind, s, eq("_id", id), set("active", active));
            return null;
        });
    }

    public void requireAvailable(ClientSession s, String kind, int id, List<UnitSelection> units, Document item) throws IOException {
        String collection = kind.equals(StorageKeys.DETAILS) ? StorageKeys.DISHES : kind;
        if (!COLLECTIONS.contains(collection) || collection.equals(StorageKeys.TABLES) || collection.equals(StorageKeys.CHICKEN_PIECES)) {
            throw new IOException("Producto inválido.");
        }
        if (repository.update(collection, s, and(eq("_id", id), ne("active", false)), inc("orderRevision", 1)).getMatchedCount() != 1) {
            throw new IOException("Producto no disponible.");
        }
        Document actual = repository.first(collection, s, eq("_id", id));
        Document chosen = kind.equals(StorageKeys.DETAILS) ? item.get("dish", Document.class):item;
        if (!Objects.equals(actual.get("name"), chosen.get("name")) || (priced(collection) && Money.decimal(actual.get("price")).compareTo(Money.decimal(chosen.get("price"))) != 0) || (kind.equals(StorageKeys.DETAILS) && !Objects.equals(actual.get("description"), chosen.get("description")))) {
            throw new IOException("El producto cambió. Vuelva a seleccionarlo.");
        }
        for (UnitSelection u : units) {
            if (u.piece() != null && !u.piece().isBlank() && repository.update(StorageKeys.CHICKEN_PIECES, s, and(eq("name", u.piece()), ne("active", false)), inc("orderRevision", 1)).getMatchedCount() != 1) {
                throw new IOException("Presa no disponible: " + u.piece());
            }
            for (String side : u.sides().keySet()) {
                if (repository.update(StorageKeys.SIDES, s, and(eq("name", side), ne("active", false)), inc("orderRevision", 1)).getMatchedCount() != 1) {
                    throw new IOException("Acompañamiento no disponible: " + side);
                }
            }
        }
    }

    public boolean needsPiece(String kind, int id) throws IOException {
        Document r = repository.first(StorageKeys.RECIPES, eq("_id", recipeId(kind, id)));
        return r != null && r.getList("components", Document.class).stream().anyMatch(c -> "@piece".equals(c.getString("ingredient")));
    }
}
