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

public class Credentials {
    private final Path path;
    private static final int ITERATIONS = 600000;

    public Credentials(Path path) {
        this.path = path;
    }

    public boolean exists() {
        return Files.exists(path);
    }

    public void register(String username, char[] password) throws IOException, GeneralSecurityException {
        if (username.isBlank() || password.length < 8) {
            throw new IllegalArgumentException("Usuario requerido y clave de al menos 8 caracteres.");
        }
        byte[] salt = new byte[16];
        new SecureRandom().nextBytes(salt);
        Properties data = new Properties();
        data.setProperty("username", username);
        data.setProperty("salt", Base64.getEncoder().encodeToString(salt));
        data.setProperty("hash", Base64.getEncoder().encodeToString(hash(password, salt)));
        try (var out = Files.newOutputStream(path, java.nio.file.StandardOpenOption.CREATE_NEW)) {
            data.store(out, null);
        }
    }

    public boolean authenticate(String username, char[] password) throws IOException, GeneralSecurityException {
        Properties data = new Properties();
        try (var in = Files.newInputStream(path)) {
            data.load(in);
        }
        byte[] salt = Base64.getDecoder().decode(data.getProperty("salt"));
        byte[] expected = Base64.getDecoder().decode(data.getProperty("hash"));
        boolean matches = MessageDigest.isEqual(expected, hash(password, salt));
        return username.equals(data.getProperty("username")) && matches;
    }

    private byte[] hash(char[] password, byte[] salt) throws GeneralSecurityException {
        PBEKeySpec spec = new PBEKeySpec(password, salt, ITERATIONS, 256);
        try {
            return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded();
        } finally {
            spec.clearPassword();
        }
    }
}
