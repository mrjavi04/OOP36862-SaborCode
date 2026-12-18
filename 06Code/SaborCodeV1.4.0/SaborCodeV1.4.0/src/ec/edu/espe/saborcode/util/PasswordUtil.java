package ec.edu.espe.saborcode.util;

import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Base64;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import org.bson.Document;

/**
 * SaborCodeV1.4.0
 * @author Anghelo Suntaxi, Daniel Sangoquiza, Denis Paucar, Codex, @ESPE
 */
public final class PasswordUtil {
    private static final int ITERATIONS = 600000;
    private static final String ALGORITHM = "PBKDF2WithHmacSHA256";
    public static Document passwordFields(char[] password) throws GeneralSecurityException {
        if (password == null || password.length < 12 || password.length > 256) {
            throw new IllegalArgumentException("La contraseña debe tener entre 12 y 256 caracteres.");
        }
        byte[] salt = new byte[16];
        new SecureRandom().nextBytes(salt);
        return new Document("algorithm", ALGORITHM).append("iterations", ITERATIONS)
        .append("salt", Base64.getEncoder().encodeToString(salt))
        .append("hash", Base64.getEncoder().encodeToString(hash(password, salt)));
    }

    public static byte[] hash(char[] password, byte[] salt) throws GeneralSecurityException {
        PBEKeySpec spec = new PBEKeySpec(password, salt, ITERATIONS, 256);
        try {
            return SecretKeyFactory.getInstance(ALGORITHM).generateSecret(spec).getEncoded();
        } finally {
            spec.clearPassword();
        }
    }
}
