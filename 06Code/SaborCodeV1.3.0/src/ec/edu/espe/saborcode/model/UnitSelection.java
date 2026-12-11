package ec.edu.espe.saborcode.model;

import java.util.*;

/**
 * SaborCodeV1.3.0
 * @author Anghelo Suntaxi, Daniel Sangoquiza, Denis Paucar, Codex, @ESPE
 */
public record UnitSelection(String piece, List<String> removed, Map<String, Integer> sides) {
}
