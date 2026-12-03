
package ec.edu.espe.saborcode.model;

import java.io.IOException;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;
import org.bson.Document;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import java.util.ArrayList;
import java.util.List;
/**
 *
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
        double sum = 0.0;
        if (orders == null) {
            return sum;
        }
        for (Order o : orders) {
            sum += o.calculateSubtotal();
        }
        return sum;
    }

    public double calculateTotalSum(List<Order> orders) {
        double sum = 0.0;
        if (orders == null) {
            return sum;
        }
        for (Order o : orders) {
            sum += o.calculateTotal();
        }
        return sum;
    }

    public String generateDailySalesReport(List<Order> orders) throws IOException {
        return FileManager.saveSalesReport(orders);
    }

    private static final int ITERATIONS = 600000;
    private static final String ALGORITHM = "PBKDF2WithHmacSHA256";
    public static final String ADMIN = "ADMIN";
    public static final String EMPLOYEE = "EMPLOYEE";

    public static final class Session {
        private final String id;
        private final String username;
        private final String role;
        private boolean closed;

        private Session(String id, String username, String role) {
            this.id = id;
            this.username = username;
            this.role = role;
        }

        public String getUsername() { return username; }
        public String getRole() { return role; }
        public void close() { closed = true; }
    }

    private static String key(String username) {
        if (username == null) throw new IllegalArgumentException("Ingrese un usuario.");
        String value = username.trim().toLowerCase(java.util.Locale.ROOT);
        if (!value.matches("[a-z0-9._-]{3,40}") || value.equals("main")) {
            throw new IllegalArgumentException("Usuario: 3 a 40 letras sin tildes, números, puntos, guiones o guiones bajos. No use main.");
        }
        return value;
    }

    private static Document lookup(String username) throws IOException {
        if (username == null || username.isBlank()) return null;
        String normalized = username.trim().toLowerCase(java.util.Locale.ROOT);
        Document legacy = FileManager.readAccountById("main");
        if (legacy != null && username.trim().equalsIgnoreCase(legacy.getString("username"))) return legacy;
        if (!normalized.matches("[a-z0-9._-]{3,40}") || normalized.equals("main")) return null;
        return FileManager.readAccountById(normalized);
    }

    private static String roleOf(Document account) {
        return ADMIN.equals(account.getString("role")) ? ADMIN : EMPLOYEE;
    }

    private static boolean active(Document account) {
        return !Boolean.FALSE.equals(account.get("active"));
    }

    private static String validRole(String role) {
        if (!ADMIN.equals(role) && !EMPLOYEE.equals(role)) throw new IllegalArgumentException("Rol válido: ADMIN o EMPLOYEE.");
        return role;
    }

    private static Document passwordFields(char[] password) throws GeneralSecurityException {
        if (password == null || password.length < 12 || password.length > 256) {
            throw new IllegalArgumentException("La contraseña debe tener entre 12 y 256 caracteres.");
        }
        byte[] salt = new byte[16];
        new SecureRandom().nextBytes(salt);
        return new Document("algorithm", ALGORITHM).append("iterations", ITERATIONS)
                .append("salt", Base64.getEncoder().encodeToString(salt))
                .append("hash", Base64.getEncoder().encodeToString(hash(password, salt)));
    }

    private static Document newAccount(String username, char[] password, String role) throws GeneralSecurityException {
        Document account = new Document("_id", key(username)).append("username", username.trim())
                .append("role", validRole(role)).append("active", true);
        account.putAll(passwordFields(password));
        return account;
    }

    public static Document prepareAdminDocument(String username, char[] password) throws GeneralSecurityException {
        return newAccount(username, password, ADMIN);
    }

    public static Session login(String username, char[] password) throws IOException, GeneralSecurityException {
        Document data = lookup(username);
        if (data == null || !active(data) || password == null || password.length > 256) return null;
        if (!ALGORITHM.equals(data.getString("algorithm")) || !Integer.valueOf(ITERATIONS).equals(data.getInteger("iterations"))) {
            throw new IOException("Configuración de credenciales no compatible.");
        }
        byte[] salt = Base64.getDecoder().decode(data.getString("salt"));
        byte[] expected = Base64.getDecoder().decode(data.getString("hash"));
        if (!MessageDigest.isEqual(expected, hash(password, salt))) return null;
        return new Session(data.getString("_id"), data.getString("username"), roleOf(data));
    }

    public static void requireSession(Session session) throws IOException {
        if (session == null || session.closed) throw new IOException("Inicie sesión.");
        Document current = FileManager.readAccountById(session.id);
        if (current == null || !active(current) || !session.role.equals(roleOf(current))) {
            session.close();
            throw new IOException("La cuenta cambió o está desactivada. Cierre sesión e ingrese nuevamente.");
        }
    }

    public static void requireAdmin(Session session) throws IOException {
        requireSession(session);
        if (!ADMIN.equals(session.role)) throw new IOException("Operación exclusiva del administrador.");
    }

    public static List<Document> listUsers(Session session) throws IOException {
        requireAdmin(session);
        List<Document> result = new ArrayList<>();
        for (Document account : FileManager.readAccounts()) {
            result.add(new Document("username", account.getString("username"))
                    .append("role", roleOf(account)).append("active", active(account)));
        }
        return result;
    }

    public static void createUser(Session session, String username, char[] password, String role) throws IOException, GeneralSecurityException {
        requireAdmin(session);
        if (lookup(username) != null) throw new IOException("Ya existe ese usuario.");
        FileManager.insertAccount(newAccount(username, password, role));
    }

    private static Document targetUser(String username) throws IOException {
        Document target = lookup(username);
        if (target == null) throw new IOException("No existe ese usuario.");
        return target;
    }

    public static void changeUserRole(Session session, String username, String role) throws IOException {
        requireAdmin(session);
        Document target = targetUser(username);
        String id = target.getString("_id");
        if (session.id.equals(id) && !ADMIN.equals(role)) throw new IOException("No puede quitarse su propio rol de administrador.");
        FileManager.updateAccount(id, new Document("role", validRole(role)));
    }

    public static void resetUserPassword(Session session, String username, char[] password) throws IOException, GeneralSecurityException {
        requireAdmin(session);
        Document target = targetUser(username);
        FileManager.updateAccount(target.getString("_id"), passwordFields(password));
    }

    public static void setUserActive(Session session, String username, boolean enabled) throws IOException {
        requireAdmin(session);
        Document target = targetUser(username);
        String id = target.getString("_id");
        if (session.id.equals(id) && !enabled) throw new IOException("No puede desactivar su propia cuenta.");
        FileManager.updateAccount(id, new Document("active", enabled));
    }

    private static byte[] hash(char[] password, byte[] salt) throws GeneralSecurityException {
        PBEKeySpec spec = new PBEKeySpec(password, salt, ITERATIONS, 256);
        try {
            return SecretKeyFactory.getInstance(ALGORITHM).generateSecret(spec).getEncoded();
        } finally {
            spec.clearPassword();
        }
    }
}
