package ec.edu.espe.saborcode.model;

import ec.edu.espe.saborcode.dao.OperationsDAO;
import ec.edu.espe.saborcode.dao.RestaurantDAO;
import ec.edu.espe.saborcode.dao.UserDAO;
import ec.edu.espe.saborcode.util.PasswordUtil;
import java.io.IOException;
import java.math.BigDecimal;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import org.bson.Document;

/**
 * SaborCodeV1.4.0
 * @author Anghelo Suntaxi, Daniel Sangoquiza, Denis Paucar, Codex, @ESPE
 */
public class Manager {
    private String name;

    public Manager(String name) {
        this.name = (name != null && !name.trim().isEmpty()) ? name : "Manager";
    }

    public String getName() {
        return name;
    }

    public List<Order> collectAllOrders(List<Order> completedOrdersToday, List<Table> restaurantTables) {
        List<Order> combined = new ArrayList<>();
        if (completedOrdersToday != null) {
            combined.addAll(completedOrdersToday);
        }
        if (restaurantTables != null) {
            for (Table t : restaurantTables) {
                if (t.getCurrentOrder() != null && combined.stream().noneMatch(o -> o.getId() == t.getCurrentOrder().getId())) {
                    combined.add(t.getCurrentOrder());
                }
            }
        }
        return combined;
    }

    public double calculateSubtotalSum(List<Order> orders) {
        BigDecimal sum = BigDecimal.ZERO;
        if (orders == null) {
            return sum.doubleValue();
        }
        for (Order o : orders) {
            sum = sum.add(o.subtotalDecimal());
        }
        return sum.doubleValue();
    }

    public double calculateTotalSum(List<Order> orders) {
        BigDecimal sum = BigDecimal.ZERO;
        if (orders == null) {
            return sum.doubleValue();
        }
        for (Order o : orders) {
            sum = sum.add(o.totalDecimal());
        }
        return sum.doubleValue();
    }

    public String generateDailySalesReport(List<Order> orders) throws IOException {
        return RestaurantDAO.saveSalesReport(orders);
    }

    private static final int ITERATIONS = 600000;
    private static final String ALGORITHM = "PBKDF2WithHmacSHA256";

    public static final class Session {
        private final String id;
        private final String username;
        private final String role;
        private volatile boolean closed;
        private volatile long lastActivity = System.currentTimeMillis();
        public void touchActivity() { if (!expired()) {
            lastActivity = System.currentTimeMillis();
        } }
        public boolean expired() { return customerOrder == null && System.currentTimeMillis() - lastActivity >= 15 * 60_000L; }
        private Integer customerOrder;
        private String tableToken;
        private String accountFingerprint;
        public boolean isClosed() {
            return closed;
        }
        public Integer getCustomerOrder() {
            return customerOrder;
        }
        public boolean matchesAccount(Document account) {
            return customerOrder == null || (customerOrder.equals(account.getInteger("_id")) && Objects.equals(tableToken, account.getString("customerToken")));
        }

        private Session(String id, String username, String role) {
            this.id = id;
            this.username = username;
            this.role = role;
        }

        public String getUsername() {
            return username;
        }
        public String getRole() {
            return role;
        }
        public void close() {
            closed = true;
        }
    }

    private static String key(String username) {
        if (username == null) {
            throw new IllegalArgumentException("Ingrese un usuario.");
        }
        String value = username.trim().toLowerCase(Locale.ROOT);
        if (!value.matches("[a-z0-9._-]{3,40}") || value.equals("main")) {
            throw new IllegalArgumentException("Usuario: 3 a 40 letras sin tildes, números, puntos, guiones o guiones bajos. No use main.");
        }
        return value;
    }

    private static Document lookup(String username) throws IOException {
        if (username == null || username.isBlank()) {
            return null;
        }
        String normalized = username.trim().toLowerCase(Locale.ROOT);
        Document legacy = UserDAO.readAccountById("main");
        if (legacy != null && username.trim().equalsIgnoreCase(legacy.getString("username"))) {
            return legacy;
        }
        if (!normalized.matches("[a-z0-9._-]{3,40}") || normalized.equals("main")) {
            return null;
        }
        return UserDAO.readAccountById(normalized);
    }

    private static String roleOf(Document account) {
        return Role.fromStored(account.getString("role")).name();
    }

    private static boolean active(Document account) {
        return !Boolean.FALSE.equals(account.get("active"));
    }

    private static String validRole(String role) {
        if (role == null || Role.valueOf(role) == Role.DINER) {
            throw new IllegalArgumentException("Cliente usa sesión de mesa.");
        }
        return role;
    }

    private static Document newAccount(String username, char[] password, String role) throws GeneralSecurityException {
        Document account = new Document("_id", key(username)).append("username", username.trim())
        .append("role", validRole(role)).append("active", true);
        account.putAll(PasswordUtil.passwordFields(password));
        return account;
    }

    public static Document prepareAdminDocument(String username, char[] password) throws GeneralSecurityException {
        return newAccount(username, password, Role.ADMIN.name());
    }

    public static Session login(String username, char[] password) throws IOException, GeneralSecurityException {
        Document data = lookup(username);
        if (data == null || !active(data) || password == null || password.length > 256 || Role.fromStored(data.getString("role")) == Role.DINER) {
            return null;
        }
        if (data.get("lockedUntil") instanceof Date until && until.getTime() > System.currentTimeMillis()) {
            return null;
        }
        if (!ALGORITHM.equals(data.getString("algorithm")) || !Integer.valueOf(ITERATIONS).equals(data.getInteger("iterations"))) {
            throw new IOException("Configuración de credenciales no compatible.");
        }
        byte[] salt = Base64.getDecoder().decode(data.getString("salt"));
        byte[] expected = Base64.getDecoder().decode(data.getString("hash"));
        if (!MessageDigest.isEqual(expected, PasswordUtil.hash(password, salt))) {
            UserDAO.recordLoginFailure(data.getString("_id"));
            return null;
        }
        UserDAO.clearLoginFailures(data.getString("_id"));
        Session result = new Session(data.getString("_id"), data.getString("username"), roleOf(data));
        result.accountFingerprint = data.getString("hash");
        return result;
    }

    public static void requireSession(Session session) throws IOException {
        if (session == null || session.closed || session.expired()) {
            if (session != null) {
                session.close();
            }
            throw new IOException("Inicie sesión.");
        }
        if (session.customerOrder != null) {
            if (!new OperationsDAO().validCustomer(session.customerOrder, session.tableToken)) {
                session.close();
                throw new IOException("Sesión de mesa finalizada.");
            }
            return;
        }
        Document current = UserDAO.readAccountById(session.id);
        if (current == null || !active(current) || Role.fromStored(current.getString("role")) == Role.DINER || !session.role.equals(roleOf(current)) || (session.accountFingerprint != null && !session.accountFingerprint.equals(current.getString("hash")))) {
            session.close();
            throw new IOException("La cuenta cambió o está desactivada. Cierre sesión e ingrese nuevamente.");
        }
    }

    public static void requireAdmin(Session session) throws IOException {
        requireSession(session);
        if (!Role.ADMIN.name().equals(session.role) && !Role.DEVELOPER.name().equals(session.role)) {
            throw new IOException("Operación exclusiva del administrador.");
        }
    }

    public static List<Document> listUsers(Session session) throws IOException {
        requireAdmin(session);
        List<Document> result = new ArrayList<>();
        for (Document account : UserDAO.readAccounts()) {
            if (account.get("deletedAt") != null) {
                continue;
            }
            if (!Role.DEVELOPER.name().equals(session.role) && (Role.DEVELOPER.name().equals(roleOf(account)) || Role.ADMIN.name().equals(roleOf(account)))) {
                continue;
            }
            result.add(new Document("_id", account.getString("_id")).append("username", account.getString("username"))
            .append("role", roleOf(account)).append("active", active(account)));
        }
        return result;
    }

    public static void createUser(Session session, String username, char[] password, String role) throws IOException, GeneralSecurityException {
        requireAdmin(session);
        allowedRole(session, role);
        if (lookup(username) != null) {
            throw new IOException("Ya existe ese usuario.");
        }
        UserDAO.insertAccount(newAccount(username, password, role));
    }

    private static Document targetUser(String username) throws IOException {
        Document target = lookup(username);
        if (target == null) {
            throw new IOException("No existe ese usuario.");
        }
        return target;
    }

    public static void changeUserRole(Session session, String username, String role) throws IOException {
        requireAdmin(session);
        Document target = targetUser(username);
        allowedRole(session, roleOf(target));
        String id = target.getString("_id");
        allowedRole(session, role);
        if (session.id.equals(id) && !session.role.equals(role)) {
            throw new IOException("No puede quitarse su propio rol de administrador.");
        }
        UserDAO.updateAccount(id, new Document("role", validRole(role)));
    }

    public static void resetUserPassword(Session session, String username, char[] password) throws IOException, GeneralSecurityException {
        requireAdmin(session);
        Document target = targetUser(username);
        allowedRole(session, roleOf(target));
        UserDAO.updateAccount(target.getString("_id"), PasswordUtil.passwordFields(password));
    }

    public static void deleteUser(Session session, String username) throws IOException {
        requireAdmin(session);
        Document target = targetUser(username);
        allowedRole(session, roleOf(target));
        String id = target.getString("_id");
        if (session.id.equals(id)) {
            throw new IOException("No puede eliminar su propia cuenta.");
        }
        UserDAO.deleteAccount(session.id, id, session.role);
    }

    public static void setUserActive(Session session, String username, boolean enabled) throws IOException {
        requireAdmin(session);
        Document target = targetUser(username);
        allowedRole(session, roleOf(target));
        String id = target.getString("_id");
        if (session.id.equals(id) && !enabled) {
            throw new IOException("No puede desactivar su propia cuenta.");
        }
        UserDAO.updateAccount(id, new Document("active", enabled));
    }

    private static void allowedRole(Session session, String role) throws IOException {
        validRole(role);
        if (!Role.DEVELOPER.name().equals(session.role) && (Role.ADMIN.name().equals(role) || Role.DEVELOPER.name().equals(role))) {
            throw new IOException("Solo DEVELOPER puede gestionar administradores o desarrolladores.");
        }
    }

    public static Session loginDiner(int table, String code) throws IOException {
        Document order = new OperationsDAO().customerOrder(table, code == null ? "" : code.trim());
        if (order == null) {
            throw new IOException("Mesa o código inválido. Solicite el código al mesero.");
        }
        Session result = new Session("diner", "Mesa "  +  table, "DINER");
        result.customerOrder = order.getInteger("_id");
        result.tableToken = order.getString("customerToken");
        return result;
    }
}
