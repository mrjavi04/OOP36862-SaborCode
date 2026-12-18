package ec.edu.espe.saborcode.view;

import java.io.IOException;

/**
 * SaborCodeV1.4.0
 * @author Anghelo Suntaxi, Daniel Sangoquiza, Denis Paucar, Codex, @ESPE
 */
@FunctionalInterface
interface UiAction {
    void run() throws IOException;
}
