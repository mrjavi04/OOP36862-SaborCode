import ec.edu.espe.saborcode.model.Manager;
import ec.edu.espe.saborcode.service.CatalogService;
import ec.edu.espe.saborcode.service.OrderService;
import ec.edu.espe.saborcode.dao.RestaurantDAO;
import java.util.Date;

/**
 * SaborCodeV1.4.0
 * @author Anghelo Suntaxi, Daniel Sangoquiza, Denis Paucar, Codex, @ESPE
 */
public class TableCodeChecks extends CrudBusinessChecks {
    public static void main(String[] args) throws Exception {
        setup();
        var admin = staff("code-admin", "DEVELOPER");
        var waiter = staff("code-waiter", "WAITER");
        new ec.edu.espe.saborcode.service.CatalogService().create(admin, "tables", new ec.edu.espe.saborcode.model.CatalogProduct(1, "", 0, "", 4));
        new ec.edu.espe.saborcode.service.CatalogService().create(admin, "tables", new ec.edu.espe.saborcode.model.CatalogProduct(2, "", 0, "", 4));
        String code = new ec.edu.espe.saborcode.service.OrderService().open(waiter, 1);
        check(code.matches("[0-9]{6}"), "six digit code");
        var diner = Manager.loginDiner(1, code);
        int order = diner.getCustomerOrder();
        String token = get("orders", order).getString("customerToken");
        check(!token.equals(code) && token.length() > 6, "separate internal session token");
        check(new ec.edu.espe.saborcode.service.OrderService().tableCode(waiter, order).equals(code), "consultation keeps code");
        String otherCode = new ec.edu.espe.saborcode.service.OrderService().open(waiter, 2);
        rejects(() -> Manager.loginDiner(2, code), "code scoped to table");
        check(!otherCode.equals(code), "different active tables");
        String incorrect = code.equals("111111") ? "222222" : "111111";
        for (int i = 0; i < 3; i++) rejects(() -> Manager.loginDiner(1, incorrect), "incorrect numeric attempt " + i);
        rejects(() -> Manager.loginDiner(1, code), "lock persists outside login window");
        get("orders", order).put("customerCodeLockedUntil", new Date(System.currentTimeMillis() - 1000));
        check(Manager.loginDiner(1, code).getCustomerOrder() == order, "correct code after lock expires");
        get("orders", order).remove("customerCode");
        String migrated = new ec.edu.espe.saborcode.service.OrderService().tableCode(waiter, order);
        check(migrated.matches("[0-9]{6}"), "legacy open order gets short code");
        check(get("orders", order).getString("customerToken").equals(token), "legacy token preserved");
        Manager.requireSession(diner);
        check(Manager.loginDiner(1, migrated).getCustomerOrder() == order, "same legacy order accessible");
        check(new ec.edu.espe.saborcode.service.OrderService().tableCode(waiter, order).equals(migrated), "converted code remains stable");
        rejects(() -> Manager.loginDiner(1, token), "internal token not accepted as public code");
        new ec.edu.espe.saborcode.service.OrderService().release(waiter, RestaurantDAO.toOrder(get("orders", order)));
        rejects(() -> Manager.loginDiner(1, migrated), "released table rejects old code");
        String next = new ec.edu.espe.saborcode.service.OrderService().open(waiter, 1);
        check(!next.equals(migrated), "new table account receives different code");
        check(Manager.loginDiner(1, next).getCustomerOrder() != order, "new account accessible");
        System.out.println("TOTAL PASS " + passed);
    }
}
