package ec.edu.espe.saborcode.model;

import org.bson.Document;

/**
 * SaborCodeV1.3.0
 * @author Anghelo Suntaxi, Daniel Sangoquiza, Denis Paucar, Codex, @ESPE
 */
public record Ingredient(String id, String name, String unit, long stock, long minimum) {
    public static Ingredient from(Document d) {
        return new Ingredient(d.getString("_id"), d.getString("name"), d.getString("unit"), ec.edu.espe.saborcode.util.QuantityUtil.scaled(d.get("stock")), ec.edu.espe.saborcode.util.QuantityUtil.scaled(d.get("minimum")));
    }
}
