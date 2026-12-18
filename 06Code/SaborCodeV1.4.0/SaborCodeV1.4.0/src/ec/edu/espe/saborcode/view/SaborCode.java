package ec.edu.espe.saborcode.view;

import ec.edu.espe.saborcode.controller.MenuController;
import ec.edu.espe.saborcode.dao.RestaurantDAO;
import ec.edu.espe.saborcode.model.Manager;
import ec.edu.espe.saborcode.util.UiMessages;
import java.awt.EventQueue;
import java.io.Console;
import java.io.IOException;
import java.util.Arrays;

/**
 * SaborCodeV1.4.0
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
        EventQueue.invokeLater(() -> {
            UiMessages.spanish();
            new FrmSplash().start();
        });
    }

    private static void prepareAdmin(String username) {
        Console console = System.console();
        if (console == null) {
            System.err.println("Ejecute el JAR desde PowerShell o CMD, no desde Run de NetBeans.");
            return;
        }
        char[] password = console.readPassword("Nueva contraseña del administrador (mínimo 12 caracteres): ");
        char[] confirmation = console.readPassword("Confirme la contraseña: ");
        try {
            if (password == null || confirmation == null || !Arrays.equals(password, confirmation)) {
                throw new IllegalArgumentException("Las contraseñas no coinciden.");
            }
            System.out.println("Documento para insertar en SaborCode.users desde Compass con una cuenta autorizada:");
            System.out.println(Manager.prepareAdminDocument(username, password).toJson());
        } catch (Exception ex) {
            System.err.println(ex.getMessage());
        } finally {
            if (password != null) {
                Arrays.fill(password, '\0');
            }
            if (confirmation != null) {
                Arrays.fill(confirmation, '\0');
            }
        }
    }

    static MenuController loadMenu() throws IOException {
        MenuController menuCtrl = new MenuController();
        RestaurantDAO.loadCloudMenu(menuCtrl);
        menuCtrl.loadStoredDrinks();
        return menuCtrl;
    }
}
