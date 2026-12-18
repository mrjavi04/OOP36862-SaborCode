package ec.edu.espe.saborcode.util;

import com.mongodb.MongoException;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.swing.UIManager;

/**
 * SaborCodeV1.4.0
 * @author Anghelo Suntaxi, Daniel Sangoquiza, Denis Paucar, Codex, @ESPE
 */
public final class UiMessages {
    public static void spanish() {
        UIManager.put("OptionPane.okButtonText", "Aceptar");
        UIManager.put("OptionPane.cancelButtonText", "Cancelar");
        UIManager.put("OptionPane.yesButtonText", "Sí");
        UIManager.put("OptionPane.noButtonText", "No");
        UIManager.put("OptionPane.titleText", "Mensaje");
    }

    public static String error(Throwable ex) {
        if (ex instanceof NumberFormatException || ex instanceof ArithmeticException) {
            return "Ingrese una cantidad válida. Se admiten hasta tres decimales.";
        }
        if (ex instanceof MongoException || ex.getCause() instanceof MongoException) {
            return "No se pudo completar la operación en MongoDB. Revise la conexión y vuelva a intentar.";
        }
        if (ex instanceof NullPointerException || ex instanceof ClassCastException) {
            Logger.getLogger(UiMessages.class.getName()).log(Level.WARNING, "Error de datos", ex);
            return "No se pudo leer el registro. Revise sus datos o contacte al administrador.";
        }
        String message = ex.getMessage();
        return message == null || message.isBlank() ? "No se pudo completar la operación." : message;
    }
}
