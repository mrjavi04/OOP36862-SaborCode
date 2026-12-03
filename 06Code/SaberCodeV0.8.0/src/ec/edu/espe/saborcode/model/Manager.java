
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

    public static boolean credentialsExist() throws IOException {
        return FileManager.readAccount() != null;
    }

    public static void register(String username, char[] password) throws IOException, GeneralSecurityException {
        if (username.isBlank() || password.length < 8) {
            throw new IllegalArgumentException("Usuario requerido y clave de al menos 8 caracteres.");
        }
        byte[] salt = new byte[16];
        new SecureRandom().nextBytes(salt);
        Document account = new Document("_id", "main").append("username", username)
                .append("algorithm", "PBKDF2WithHmacSHA256").append("iterations", ITERATIONS)
                .append("salt", Base64.getEncoder().encodeToString(salt))
                .append("hash", Base64.getEncoder().encodeToString(hash(password, salt)));
        FileManager.insertAccount(account);
    }

    public static boolean authenticate(String username, char[] password) throws IOException, GeneralSecurityException {
        Document data = FileManager.readAccount();
        if (data == null) return false;
        byte[] salt = Base64.getDecoder().decode(data.getString("salt"));
        byte[] expected = Base64.getDecoder().decode(data.getString("hash"));
        if (!"PBKDF2WithHmacSHA256".equals(data.getString("algorithm")) || !Integer.valueOf(ITERATIONS).equals(data.getInteger("iterations"))) {
            throw new IOException("Configuracion de credenciales no compatible.");
        }
        boolean matches = MessageDigest.isEqual(expected, hash(password, salt));
        return username.equals(data.getString("username")) && matches;
    }

    private static byte[] hash(char[] password, byte[] salt) throws GeneralSecurityException {
        PBEKeySpec spec = new PBEKeySpec(password, salt, ITERATIONS, 256);
        try {
            return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded();
        } finally {
            spec.clearPassword();
        }
    }

}
