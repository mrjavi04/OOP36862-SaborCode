package ec.edu.espe.saborcode.model;

import java.util.List;

/**
 * SaborCodeV1.3.0
 * @author Anghelo Suntaxi, Daniel Sangoquiza, Denis Paucar, Codex, @ESPE
 */
public record Recipe(String product, List<Component> components) {
    public record Component(String ingredient, long amount, String removable) {
    }
}
