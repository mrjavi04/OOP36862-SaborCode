package ec.edu.espe.saborcode.service;

import ec.edu.espe.saborcode.model.*;
import ec.edu.espe.saborcode.controller.MenuController;
import ec.edu.espe.saborcode.dao.OperationsDAO;
import static ec.edu.espe.saborcode.dao.OperationsDAO.*;
import com.mongodb.client.*;
import com.mongodb.client.model.*;
import static com.mongodb.client.model.Filters.*;
import static com.mongodb.client.model.Updates.*;
import static com.mongodb.client.model.Sorts.*;
import org.bson.Document;
import java.io.IOException;
import java.math.BigDecimal;
import java.util.*;
import static ec.edu.espe.saborcode.util.QuantityUtil.*;
/**
 *
 * @author Anghelo Suntaxi, Daniel Sangoquiza, Denis Paucar, Codex, @ESPE
 */
public final class InventoryService {
    public static String defaultUnit(String name){String k=key(name);if(k.startsWith("presa:")||List.of("coca-cola","fanta","sprite","pepsi","gallito","fuze tea","colada morada","choclo").contains(k))return "unidad";return "porción";}
    public static String key(String name) { return name.trim().toLowerCase(Locale.ROOT); }
    public static long amount(String text) { long n = new BigDecimal(text.trim().replace(',', '.')).movePointRight(3).longValueExact(); if(n<0 || n>1_000_000_000_000L) throw new IllegalArgumentException("Cantidad fuera de rango."); return n; }
    public static String format(long n) { return BigDecimal.valueOf(n,3).stripTrailingZeros().toPlainString(); }
    public static void setup(Manager.Session user, MenuController catalog) throws IOException {
        AuthorizationService.require(user,Permission.INVENTORY_EDIT); OperationsDAO.prepareCollections();
        for(ChickenPiece piece:catalog.getChickenPiecesMenu()){Document d=first("chickenPieces",eq("_id",piece.getId()));if(d==null||d.getString("ingredientId")==null)seedIngredient("Presa: "+piece.getName());}
        for(Side side:catalog.getSidesMenu()) seedIngredient(side.getName());
        for(Dish dish:catalog.getMenu()) {
            List<Document> components=new ArrayList<>();
            for(String item:dish.getDescription().split(",")) {
                String name=item.trim(); if(name.isEmpty() || key(name).equals("presa de pollo")) continue;
                if(dish.getId()>=8&&dish.getId()<=10&&key(name).contains(" con queso")) {
                    String base=name.substring(0,key(name).indexOf(" con queso"));seedIngredient(base);seedIngredient("Queso");components.add(component(key(base),1000,name));components.add(component(key("Queso"),1000,name));
                } else {seedIngredient(name); components.add(component(key(name),1000,name));}
            }
            if((dish.getId()>=1&&dish.getId()<=4)||key(dish.getDescription()).contains("presa de pollo")) components.add(component("@piece",1000,"Presa de pollo"));
            seedRecipe("details:"+dish.getId(),dish.getName(),components);
        }
        for(Drink drink:catalog.getDrinksMenu()) {seedIngredient(drink.getName()); seedRecipe("drinks:"+drink.getId(),drink.getName(),List.of(component(key(drink.getName()),1000,"")));}
        for(ExtraPortion extra:catalog.getExtraPortionsMenu()) {
            String name=extra.getName(); String stockName=switch(extra.getId()){case 5->"chorizo";case 6->"patitas";default->name;}; String ingredient=extra.getId()==8?"@piece":key(stockName);
            if(extra.getId()!=8) seedIngredient(stockName);
            seedRecipe("extraPortions:"+extra.getId(),name,List.of(component(ingredient,1000,"")));
        }
        for(Side side:catalog.getSidesMenu()) seedRecipe("sides:"+side.getId(),side.getName(),List.of(component(key(side.getName()),1000,"")));
    }
    private static void seedIngredient(String name) throws IOException {
        update("ingredients",eq("_id",key(name)),new Document("$setOnInsert",new Document("name",name).append("unit",defaultUnit(name)).append("stock",stored(0)).append("minimum",stored(1000)).append("active",true)),new UpdateOptions().upsert(true));
    }
    private static void seedRecipe(String id,String name,List<Document> components) throws IOException {
        update("recipes",eq("_id",id),new Document("$setOnInsert",new Document("name",name).append("components",components).append("active",true).append("needsReview",false)),new UpdateOptions().upsert(true));
    }
    private static Document component(String ingredient,long amount,String removable) {return new Document("ingredient",ingredient).append("amount",stored(amount)).append("removable",removable);}
    public static List<Document> ingredients(Manager.Session user) throws IOException {AuthorizationService.require(user,Permission.INVENTORY_VIEW); return OperationsDAO.list("ingredients",new Document(),ascending("name"));}
    public static List<Document> recipes(Manager.Session user) throws IOException {AuthorizationService.require(user,Permission.INVENTORY_EDIT);return OperationsDAO.list("recipes",new Document(),ascending("name"));}
    public static List<Document> movements(Manager.Session user) throws IOException {AuthorizationService.require(user,Permission.INVENTORY_EDIT);return OperationsDAO.list("inventoryMovements",new Document(),descending("date"));}
    public static List<Document> recipeProducts(Manager.Session user)throws IOException {
        AuthorizationService.require(user,Permission.INVENTORY_EDIT);List<Document> result=new ArrayList<>();
        for(String kind:List.of("dishes","drinks","extraPortions","sides"))for(Document d:OperationsDAO.list(kind,ne("active",false),ascending("name")))result.add(new Document("_id",CatalogService.recipeId(kind,d.getInteger("_id"))).append("name",d.getString("name")).append("description",d.getString("description")).append("components",List.of()));
        return result;
    }
    public static void createIngredient(Manager.Session user,String name,String unit,long minimum) throws IOException {
        AuthorizationService.require(user,Permission.INVENTORY_EDIT); if(name.isBlank()||unit.isBlank()||minimum<0) throw new IOException("Datos inválidos.");
        insert("ingredients",new Document("_id",key(name)).append("name",name.trim()).append("unit",unit.trim()).append("stock",stored(0)).append("minimum",stored(minimum)).append("active",true));
    }
    public static void editIngredient(Manager.Session user,String id,String name,String unit,long minimum) throws IOException {
        AuthorizationService.require(user,Permission.INVENTORY_EDIT); if(name.isBlank()||unit.isBlank()||minimum<0) throw new IOException("Datos inválidos.");
        OperationsDAO.transaction(s->{Document d=first("ingredients",s,eq("_id",id)); if(d==null) throw new IOException("Ingrediente no existe.");
            boolean changed=!unit.equals(d.getString("unit"));boolean equivalent=changed&&"porción".equals(d.getString("unit"))&&"unidad".equals(unit)&&"unidad".equals(defaultUnit(d.getString("name")));
            if(changed&&!equivalent&&(stock(d)!=0||first("inventoryMovements",s,eq("ingredient",id))!=null))throw new IOException("La unidad tiene existencias o movimientos. No se puede convertir sin una equivalencia real.");
            if(changed&&!equivalent)updateMany("recipes",s,eq("components.ingredient",id),set("needsReview",true));
            update("ingredients",s,eq("_id",id),combine(set("name",name.trim()),set("unit",unit),set("minimum",stored(minimum))));return null;});
    }
    public static void restock(Manager.Session user,String id,long qty) throws IOException {
        AuthorizationService.require(user,Permission.INVENTORY_EDIT);if(qty<=0) throw new IOException("Cantidad debe ser positiva.");
        OperationsDAO.transaction(s->{change(s,id,qty,"ENTRADA",null,user.getUsername());return null;});
    }
    public static void deleteIngredient(Manager.Session user,String id)throws IOException {
        AuthorizationService.require(user,Permission.INVENTORY_EDIT);prepareCollections();transaction(s->{Document d=first("ingredients",s,eq("_id",id));if(d==null)throw new IOException("Ingrediente no existe.");
            update("ingredients",s,eq("_id",id),inc("deleteRevision",1));
            if(stock(d)!=0||first("inventoryMovements",s,eq("ingredient",id))!=null)throw new IOException("El ingrediente tiene existencias o historial de movimientos.");
            if(first("recipes",s,eq("components.ingredient",id))!=null||first("chickenPieces",s,or(eq("ingredientId",id),and(eq("ingredientId",null),eq("name",d.getString("name").replaceFirst("(?i)^presa: ","")))))!=null||first("kitchenOrders",s,eq("reserved.ingredient",id))!=null)throw new IOException("Ingrediente utilizado por recetas, presas u órdenes.");
            delete("ingredients",s,eq("_id",id));return null;});
    }
    public static void deleteRecipe(Manager.Session user,String id)throws IOException {
        AuthorizationService.require(user,Permission.INVENTORY_EDIT);prepareCollections();transaction(s->{if(first("recipes",s,eq("_id",id))==null)throw new IOException("Receta no existe.");update("recipes",s,eq("_id",id),inc("deleteRevision",1));if(first("orders",s,eq("active",true))!=null)throw new IOException("Cierre las cuentas abiertas antes de eliminar recetas.");delete("recipes",s,eq("_id",id));return null;});
    }
    public static void setIngredientActive(Manager.Session user,String id,boolean active)throws IOException {
        AuthorizationService.require(user,Permission.INVENTORY_EDIT);OperationsDAO.prepareCollections();transaction(s->{Document d=first("ingredients",s,eq("_id",id));if(d==null)throw new IOException("Ingrediente no existe.");if(!active){if(stock(d)!=0)throw new IOException("No puede desactivar un ingrediente con existencias.");if(first("recipes",s,and(ne("active",false),eq("components.ingredient",id)))!=null)throw new IOException("Ingrediente utilizado por una receta activa.");if(id.startsWith("presa: ")&&first("recipes",s,and(ne("active",false),eq("components.ingredient","@piece")))!=null)throw new IOException("Presa utilizada por recetas activas; desactive la presa del catálogo.");if(first("kitchenOrders",s,and(eq("state","PENDING"),eq("reserved.ingredient",id)))!=null)throw new IOException("Ingrediente reservado en una orden pendiente.");}update("ingredients",s,eq("_id",id),set("active",active));return null;});
    }
    private static Document product(ClientSession s,String id)throws IOException {
        String[] parts=id.split(":",-1);if(parts.length!=2)throw new IOException("Código de producto inválido.");String kind=parts[0].equals("details")?"dishes":parts[0];if(!List.of("dishes","drinks","extraPortions","sides").contains(kind))throw new IOException("Tipo de producto inválido.");Document d=first(kind,s,eq("_id",Integer.parseInt(parts[1])));if(d==null)throw new IOException("Producto no existe.");return d;
    }
    public static void saveRecipe(Manager.Session user,String id,List<Document> components,boolean create)throws IOException {
        AuthorizationService.require(user,Permission.INVENTORY_EDIT);OperationsDAO.prepareCollections();if(components.isEmpty())throw new IOException("La receta debe tener componentes.");
        transaction(s->{Document p=product(s,id);Document existing=first("recipes",s,eq("_id",id));if(create&&existing!=null)throw new IOException("La receta ya existe. Seleccione Editar receta.");if(!create&&existing==null)throw new IOException("Receta no existe.");for(Document d:components){if(scaled(d.get("amount"))<=0)throw new IOException("Cantidad inválida.");String ingredient=d.getString("ingredient");if(!"@piece".equals(ingredient)&&update("ingredients",s,and(eq("_id",ingredient),ne("active",false)),inc("recipeRevision",1)).getMatchedCount()!=1)throw new IOException("Ingrediente no disponible: "+ingredient);}
            Document r=first("recipes",s,eq("_id",id));if(r==null)insert("recipes",s,new Document("_id",id).append("name",p.getString("name")).append("components",components).append("active",true).append("needsReview",false));else update("recipes",s,eq("_id",id),combine(set("components",components),set("needsReview",false)));return null;});
    }
    public static void setRecipeActive(Manager.Session user,String id,boolean active)throws IOException {
        AuthorizationService.require(user,Permission.INVENTORY_EDIT);OperationsDAO.prepareCollections();transaction(s->{Document r=first("recipes",s,eq("_id",id));if(r==null)throw new IOException("Receta no existe.");if(active){product(s,id);if(Boolean.TRUE.equals(r.getBoolean("needsReview"))||r.getList("components",Document.class).isEmpty())throw new IOException("Revise la receta antes de activarla.");for(Document d:r.getList("components",Document.class)){String ingredient=d.getString("ingredient");if(!"@piece".equals(ingredient)&&update("ingredients",s,and(eq("_id",ingredient),ne("active",false)),inc("recipeRevision",1)).getMatchedCount()!=1)throw new IOException("Ingrediente no disponible: "+ingredient);}}update("recipes",s,eq("_id",id),set("active",active));return null;});
    }
    public static long stock(Document d) {return Ingredient.from(d).stock();}
    static void change(ClientSession s,String id,long delta,String type,Integer ticket,String actor) throws IOException {
        Document old=first("ingredients",s,eq("_id",id));
        if(old==null||Boolean.FALSE.equals(old.getBoolean("active"))) throw new IOException("Ingrediente no disponible: "+id);
        long before=stock(old), after=Math.addExact(before,delta);if(after<0) throw new IOException("Existencias insuficientes: "+old.getString("name")+". Disponible: "+format(before)+", requerido: "+format(-delta));
        if(update("ingredients",s,and(eq("_id",id),eq("stock",old.get("stock"))),set("stock",stored(after))).getMatchedCount()!=1) throw new IOException("Existencias cambiaron. Vuelva a consultar.");
        insert("inventoryMovements",s,new Document("ingredient",id).append("type",type).append("quantity",stored(delta)).append("before",stored(before)).append("after",stored(after)).append("ticket",ticket).append("actor",actor).append("date",new Date()));
    }
    public static Map<String,Long> calculate(List<Document> components,List<UnitSelection> units) throws IOException {
        Map<String,Long> result=new TreeMap<>();
        for(UnitSelection unit:units) {
            for(Document document:components) {
                Recipe.Component comp=new Recipe.Component(document.getString("ingredient"),scaled(document.get("amount")),document.getString("removable"));
                String removable=comp.removable(); if(removable!=null&&!removable.isBlank()&&unit.removed().stream().anyMatch(x->key(x).equals(key(removable)))) continue;
                String ingredient=comp.ingredient();
                if(ingredient.equals("@piece")) {if(unit.piece()==null||unit.piece().isBlank()) throw new IOException("Seleccione una presa."); ingredient=key("Presa: "+unit.piece());}
                long qty=comp.amount();if(qty<=0)throw new IOException("Receta inválida.");result.merge(ingredient,qty,Math::addExact);
            }
            for(var entry:unit.sides().entrySet()) if(entry.getValue()>0)result.merge(key(entry.getKey()),Math.multiplyExact(1000L,entry.getValue()),Math::addExact);
        }
        return result;
    }
    static Map<String,Long> requirements(ClientSession s,String product,List<UnitSelection> units) throws IOException {
        Document recipe=first("recipes",s,eq("_id",product));if(recipe==null||Boolean.FALSE.equals(recipe.getBoolean("active"))||Boolean.TRUE.equals(recipe.getBoolean("needsReview")))throw new IOException("Receta no configurada o pendiente de revisión. Solicite al administrador configurar inventario para este producto.");
        update("recipes",s,eq("_id",product),inc("orderRevision",1));
        List<UnitSelection> baseUnits=units.stream().map(u->new UnitSelection(u.piece(),u.removed(),Map.of())).toList();
        Map<String,Long> result=new TreeMap<>();
        for(UnitSelection unit:baseUnits){Map<String,Long> perUnit=calculate(recipe.getList("components",Document.class),List.of(unit));String alias=unit.piece()==null?"":key("Presa: "+unit.piece());if(unit.piece()!=null&&!unit.piece().isBlank()&&perUnit.containsKey(alias)){Document piece=first("chickenPieces",s,and(eq("name",unit.piece()),ne("active",false)));if(piece==null)throw new IOException("Presa no disponible.");String mapped=piece.getString("ingredientId");if(mapped!=null&&!mapped.equals(alias))perUnit.merge(mapped,perUnit.remove(alias),Math::addExact);}perUnit.forEach((k,v)->result.merge(k,v,Math::addExact));}
        for(UnitSelection unit:units) for(var side:unit.sides().entrySet()) if(side.getValue()>0) {
            Document catalogSide=first("sides",s,eq("name",side.getKey()));if(catalogSide==null)throw new IOException("Condimento no encontrado: "+side.getKey());
            Document sideRecipe=first("recipes",s,eq("_id","sides:"+catalogSide.getInteger("_id")));if(sideRecipe==null||Boolean.FALSE.equals(sideRecipe.getBoolean("active"))||Boolean.TRUE.equals(sideRecipe.getBoolean("needsReview")))throw new IOException("Receta de condimento no configurada: "+side.getKey());
            update("recipes",s,eq("_id",sideRecipe.getString("_id")),inc("orderRevision",1));
            var amounts=calculate(sideRecipe.getList("components",Document.class),Collections.nCopies(side.getValue(),new UnitSelection("",List.of(),Map.of())));
            amounts.forEach((k,v)->result.merge(k,v,Math::addExact));
        }
        return result;
    }
}
