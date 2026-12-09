package ec.edu.espe.saborcode.service;

import ec.edu.espe.saborcode.model.*;
import java.io.IOException;
import java.util.EnumSet;
/**
 *
 * @author Anghelo Suntaxi, Daniel Sangoquiza, Denis Paucar, Codex, @ESPE
 */
public final class AuthorizationService {
    public static boolean has(Manager.Session session, Permission permission) {
        if (session == null || session.isClosed()) return false;
        return has(Role.fromStored(session.getRole()),permission);
    }
    public static boolean has(Role role, Permission permission) {
        return switch (role) {
            case DEVELOPER -> true;
            case ADMIN -> permission != Permission.SYSTEM && permission != Permission.CALL_CREATE;
            case CHEF -> EnumSet.of(Permission.MENU, Permission.KITCHEN_VIEW, Permission.PREPARE, Permission.INVENTORY_VIEW).contains(permission);
            case WAITER -> EnumSet.of(Permission.MENU, Permission.TABLE_VIEW, Permission.TABLE_MANAGE, Permission.ORDER_ADD, Permission.ORDER_VIEW, Permission.ORDER_CANCEL, Permission.PAY, Permission.KITCHEN_VIEW, Permission.DELIVER, Permission.CALL_ATTEND).contains(permission);
            case DINER -> EnumSet.of(Permission.MENU, Permission.ORDER_ADD, Permission.ORDER_VIEW, Permission.CALL_CREATE).contains(permission);
        };
    }
    public static void require(Manager.Session session, Permission permission) throws IOException {
        Manager.requireSession(session);
        if (!has(session, permission)) throw new IOException("No tiene permiso para esta operación.");
    }
    public static void requireOrder(Manager.Session session, int id) throws IOException {
        if (session.getCustomerOrder() != null && session.getCustomerOrder() != id) throw new IOException("Solo puede acceder a su propia mesa.");
    }
}
