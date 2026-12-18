package ec.edu.espe.saborcode.model;

import java.util.List;
import java.util.Map;

/**
 * SaborCodeV1.4.0
 * @author Anghelo Suntaxi, Daniel Sangoquiza, Denis Paucar, Codex, @ESPE
 */
public record UnitSelection(String piece, List<String> removed, Map<String, Integer> sides) {
}
