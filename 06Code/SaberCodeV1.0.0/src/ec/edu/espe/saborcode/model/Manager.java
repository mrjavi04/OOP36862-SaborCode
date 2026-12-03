
package ec.edu.espe.saborcode.model;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.Properties;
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
                if (t.getCurrentOrder() != null && !combined.contains(t.getCurrentOrder())) {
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

    public String generateDailySalesCSV(List<Order> orders) {
        return FileManager.exportDailySalesToCSV(orders);
    }

    private static final Path CREDENTIALS_PATH = Path.of("credentials.properties");
    private static final int ITERATIONS = 600000;

    public static boolean credentialsExist() {
        return Files.exists(CREDENTIALS_PATH);
    }

    public static void register(String username, char[] password) throws IOException, GeneralSecurityException {
        if (username.isBlank() || password.length < 8) {
            throw new IllegalArgumentException("Usuario requerido y clave de al menos 8 caracteres.");
        }
        byte[] salt = new byte[16];
        new SecureRandom().nextBytes(salt);
        Properties data = new Properties();
        data.setProperty("username", username);
        data.setProperty("salt", Base64.getEncoder().encodeToString(salt));
        data.setProperty("hash", Base64.getEncoder().encodeToString(hash(password, salt)));
        try (var out = Files.newOutputStream(CREDENTIALS_PATH, java.nio.file.StandardOpenOption.CREATE_NEW)) {
            data.store(out, null);
        }
    }

    public static boolean authenticate(String username, char[] password) throws IOException, GeneralSecurityException {
        Properties data = new Properties();
        try (var in = Files.newInputStream(CREDENTIALS_PATH)) {
            data.load(in);
        }
        byte[] salt = Base64.getDecoder().decode(data.getProperty("salt"));
        byte[] expected = Base64.getDecoder().decode(data.getProperty("hash"));
        boolean matches = MessageDigest.isEqual(expected, hash(password, salt));
        return username.equals(data.getProperty("username")) && matches;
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
