package ec.edu.espe.saborcode.view;

import ec.edu.espe.saborcode.controller.MenuController;
import ec.edu.espe.saborcode.model.ChickenPiece;
import ec.edu.espe.saborcode.model.Dish;
import ec.edu.espe.saborcode.model.Drink;
import ec.edu.espe.saborcode.model.ExtraPortion;
import ec.edu.espe.saborcode.dao.RestaurantDAO;
import ec.edu.espe.saborcode.model.Side;
import java.io.IOException;

/**
 *
 * @author Anghelo Suntaxi, Daniel Sangoquiza, Denis Paucar, Codex, @ESPE
 */
public class SaborCode {

    public static void main(String[] args) {
        if (args.length != 0) {
            if (args.length == 2 && "--preparar-admin".equals(args[0])) {
                prepareAdmin(args[1]);
            } else {
                System.err.println("Uso: --preparar-admin USUARIO");
            }
            return;
        }
        java.awt.EventQueue.invokeLater(() -> {ec.edu.espe.saborcode.util.UiMessages.spanish();new FrmSplash().start();});
    }

    private static void prepareAdmin(String username) {
        java.io.Console console = System.console();
        if (console == null) {
            System.err.println("Ejecute el JAR desde PowerShell o CMD, no desde Run de NetBeans.");
            return;
        }
        char[] password = console.readPassword("Nueva contraseña del administrador (mínimo 12 caracteres): ");
        char[] confirmation = console.readPassword("Confirme la contraseña: ");
        try {
            if (password == null || confirmation == null || !java.util.Arrays.equals(password, confirmation)) {
                throw new IllegalArgumentException("Las contraseñas no coinciden.");
            }
            System.out.println("Documento para insertar en SaborCode.users desde Compass con una cuenta autorizada:");
            System.out.println(ec.edu.espe.saborcode.model.Manager.prepareAdminDocument(username, password).toJson());
        } catch (Exception ex) {
            System.err.println(ex.getMessage());
        } finally {
            if (password != null) java.util.Arrays.fill(password, '\0');
            if (confirmation != null) java.util.Arrays.fill(confirmation, '\0');
        }
    }

    static MenuController loadMenu() throws IOException {
        MenuController menuCtrl = new MenuController();
        loadInitialData(menuCtrl);
        RestaurantDAO.loadCloudMenu(menuCtrl);
        menuCtrl.loadStoredDrinks();
        return menuCtrl;
    }

    private static void loadInitialData(MenuController menuCtrl) {
        menuCtrl.addDish(new Dish(1, "Parrillada Normal", 2.75, "Presa de pollo, papas chauchas, habas, tostado, ensalada"));
        menuCtrl.addDish(new Dish(2, "Parrillada Mixta de Mollejas", 3.50, "Presa de pollo, mollejas, papas chauchas, habas, tostado, ensalada"));
        menuCtrl.addDish(new Dish(3, "Parrillada Mixta de Embutido", 3.50, "Presa de pollo, chorizo, papas chauchas, habas, tostado, ensalada"));
        menuCtrl.addDish(new Dish(4, "Parrillada Mixta de Patitas", 3.50, "Presa de pollo, patitas, papas chauchas, habas, tostado, ensalada"));
        menuCtrl.addDish(new Dish(5, "Parrillada de Mollejas", 2.75, "Mollejas, papas chauchas, habas, tostado, ensalada"));
        menuCtrl.addDish(new Dish(6, "Parrillada Mixta de Mollejas y Patitas", 3.50, "Mollejas, patitas, papas chauchas, habas, tostado, ensalada"));
        menuCtrl.addDish(new Dish(7, "Parrillada de Patitas", 1.75, "Patitas, papas chauchas, habas, tostado, ensalada"));
        menuCtrl.addDish(new Dish(8, "Habas con Queso", 1.50, "Habas con queso"));
        menuCtrl.addDish(new Dish(9, "Choclo", 1.00, "Choclo con queso"));
        menuCtrl.addDish(new Dish(10, "Platano Asado", 1.00, "Platano asado con queso"));

        menuCtrl.addChickenPiece(new ChickenPiece(1, "Ala"));
        menuCtrl.addChickenPiece(new ChickenPiece(2, "Pierna"));
        menuCtrl.addChickenPiece(new ChickenPiece(3, "Pospierna"));
        menuCtrl.addChickenPiece(new ChickenPiece(4, "Pechuga"));
        menuCtrl.addChickenPiece(new ChickenPiece(5, "Rabadilla"));

        menuCtrl.addDrink(new Drink(1, "Coca-Cola", 1.50));
        menuCtrl.addDrink(new Drink(2, "Fanta", 1.50));
        menuCtrl.addDrink(new Drink(3, "Sprite", 1.50));
        menuCtrl.addDrink(new Drink(4, "Pepsi", 1.25));
        menuCtrl.addDrink(new Drink(5, "Gallito", 1.00));
        menuCtrl.addDrink(new Drink(6, "Fuze Tea", 1.50));
        menuCtrl.addDrink(new Drink(7, "Colada Morada", 2.50));

        menuCtrl.addSide(new Side(1, "Mayonesa"));
        menuCtrl.addSide(new Side(2, "Sal"));
        menuCtrl.addSide(new Side(3, "Aji"));
        menuCtrl.addSide(new Side(4, "Pimienta"));
        menuCtrl.addSide(new Side(5, "Mostaza"));
        menuCtrl.addSide(new Side(6, "Salsa de Tomate"));

        menuCtrl.addExtraPortion(new ExtraPortion(1, "Papas Chauchas", 1.00));
        menuCtrl.addExtraPortion(new ExtraPortion(2, "Habas", 1.00));
        menuCtrl.addExtraPortion(new ExtraPortion(3, "Tostado", 1.00));
        menuCtrl.addExtraPortion(new ExtraPortion(4, "Ensalada", 1.00));
        menuCtrl.addExtraPortion(new ExtraPortion(5, "Embutido", 1.00));
        menuCtrl.addExtraPortion(new ExtraPortion(6, "Patas de Pollo", 1.00));
        menuCtrl.addExtraPortion(new ExtraPortion(7, "Mollejas", 1.00));
        menuCtrl.addExtraPortion(new ExtraPortion(8, "Presa de Pollo", 2.50));
    }

}
