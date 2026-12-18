package ec.edu.espe.saborcode.model;

import ec.edu.espe.saborcode.util.QuantityUtil;
import org.bson.Document;

/**
 * SaborCodeV1.4.0
 * @author Anghelo Suntaxi, Daniel Sangoquiza, Denis Paucar, Codex, @ESPE
 */
public record Ingredient(String id, String name, String unit, long stock, long minimum) {
    public static Ingredient from(Document d) {
        return new Ingredient(d.getString("_id"), d.getString("name"), d.getString("unit"), QuantityUtil.scaled(d.get("stock")), QuantityUtil.scaled(d.get("minimum")));
    }
}
