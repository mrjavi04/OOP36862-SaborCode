import ec.edu.espe.saborcode.model.*;
import ec.edu.espe.saborcode.dao.RestaurantDAO;
import ec.edu.espe.saborcode.service.*;
import ec.edu.espe.saborcode.util.Money;
import java.math.BigDecimal;
import org.bson.types.Decimal128;
import org.bson.Document;

/**
 * SaborCodeV1.4.0
 * @author Anghelo Suntaxi, Daniel Sangoquiza, Denis Paucar, Codex, @ESPE
 */
public class InspectionChecks extends CrudBusinessChecks {
    static void throwsValidation(Runnable r, String label) {
        try {r.run();} catch (IllegalArgumentException | IllegalStateException | UnsupportedOperationException ex) {check(true,label);return;}
        throw new AssertionError(label);
    }
    public static void main(String[] args) throws Exception {
        Order o = new Order(1,1);
        o.addDrink(new Drink(new Drink(1,"Jugo",1.10),3));
        check(o.subtotalDecimal().equals(new BigDecimal("3.30")), "exact 3 x 1.10");
        check(o.taxBaseDecimal().equals(new BigDecimal("2.87")) && o.vatDecimal().equals(new BigDecimal("0.43")), "VAT included, no surcharge");
        check(o.totalDecimal().equals(new BigDecimal("3.30")), "no extra VAT charge");
        o.setTip(new Tip(10));
        check(o.totalDecimal().equals(new BigDecimal("3.63")), "optional tip exact");
        Document doc = RestaurantDAO.orderDocument(o).append("_id",1).append("paid",true);
        check(doc.get("subtotal") instanceof Decimal128 && doc.get("total") instanceof Decimal128, "money stored as Decimal128");
        Order paid = RestaurantDAO.toOrder(doc);
        check(paid.totalDecimal().equals(new BigDecimal("3.63")), "payment round trip");
        throwsValidation(()->paid.addDrink(new Drink(2,"Jugo",1)),"paid order cannot add product");
        throwsValidation(()->paid.getDrinks().clear(),"paid order list locked");
        throwsValidation(()->paid.setTip(new Tip(0)),"paid order tip locked");
        throwsValidation(()->paid.setPaid(false),"paid order cannot reopen");
        throwsValidation(()->new Tip(-50),"negative tip rejected");
        throwsValidation(()->new Tip(500),"excessive tip rejected");
        throwsValidation(()->new OrderDetail(new Dish(1,"Plato",5,""),-2),"negative quantity rejected");
        throwsValidation(()->new Drink(new Drink(1,"Jugo",1),0),"zero drink quantity rejected");
        Table table = new Table(1,4);
        table.occupyTable(o);
        throwsValidation(()->table.occupyTable(new Order(2,1)),"double occupancy rejected");
        throwsValidation(()->table.setStatus("Banana"),"invalid table state rejected");
        throwsValidation(()->Money.parsePrice("0.00"),"zero product price rejected");
        throwsValidation(()->Money.parsePrice("1.23456"),"invalid price precision");
        throwsValidation(()->Money.parsePrice("1e3"),"scientific notation rejected");
        check(Money.parsePrice("1,10")==1.1,"decimal comma accepted");
        setup();
        var admin=staff("check-admin","DEVELOPER");
        new ec.edu.espe.saborcode.service.CatalogService().create(admin, "drinks", new ec.edu.espe.saborcode.model.CatalogProduct(0,"Jugo fresco",1.10,"",0));
        int id=records("drinks").getFirst().getInteger("_id");
        check(id==1,"generated catalog ID");
        rejects(()->new ec.edu.espe.saborcode.service.CatalogService().create(admin, "drinks", new ec.edu.espe.saborcode.model.CatalogProduct(0," JUGO  fresco ",1.10,"",0)),"normalized duplicate name rejected");
        new ec.edu.espe.saborcode.service.InventoryService().createIngredient(admin,"Harina","kg",1000);
        String oldId=ingredientId("Harina");
        new ec.edu.espe.saborcode.service.InventoryService().editIngredient(admin,oldId,"Harina integral","kg",1000);
        new ec.edu.espe.saborcode.service.InventoryService().createIngredient(admin,"Harina","kg",1000);
        check(!oldId.equals(ingredientId("Harina")) && oldId.equals(ingredientId("Harina integral")),"ingredient rename preserves ID; old name reusable");
        System.out.println("TOTAL PASS " + passed);
    }
}
