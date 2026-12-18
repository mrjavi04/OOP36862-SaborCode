package ec.edu.espe.saborcode.util;

import ec.edu.espe.saborcode.model.StorageKeys;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import org.bson.Document;
import org.bson.types.Decimal128;

/**
 * SaborCodeV1.4.0
 * @author Anghelo Suntaxi, Daniel Sangoquiza, Denis Paucar, Codex, @ESPE
 */

public final class QuantityUtil {
    public static Decimal128 stored(long scaled) {
        return new Decimal128(BigDecimal.valueOf(scaled, 3).stripTrailingZeros());
    }

    public static long scaled(Object v) {
        if (v instanceof Decimal128 d) {
            return d.bigDecimalValue().movePointRight(3).longValueExact();
        }
        if (v instanceof Number n) {
            return n.longValue();
        }
        throw new IllegalArgumentException("Cantidad no válida.");
    }

    public static Document migrate(String collection, Document source) {
        Document changes = new Document();
        List<String> fields = switch (collection) {
            case StorageKeys.INGREDIENTS -> List.of("stock", "minimum");
            case StorageKeys.INVENTORY_MOVEMENTS -> List.of("quantity", "before", "after");
            default -> List.of();
        };
        for (String field : fields) {
            Object v = source.get(field);
            if (v instanceof Number && !(v instanceof Decimal128)) {
                changes.put(field, stored(scaled(v)));
            }
        }
        String list = collection.equals(StorageKeys.RECIPES) ? "components" : collection.equals(StorageKeys.KITCHEN_ORDERS) ? "reserved" : null;
        if (list != null && source.get(list) instanceof List<?>) {
            String field = list.equals("components") ? "amount" : "quantity";
            List<Document> out = new ArrayList<>();
            boolean changed = false;
            for (Document d : source.getList(list, Document.class)) {
                Document copy = new Document(d);
                Object v = d.get(field);
                if (v instanceof Number && !(v instanceof Decimal128)) {
                    copy.put(field, stored(scaled(v)));
                    changed = true;
                }
                out.add(copy);
            }
            if (changed) {
                changes.put(list, out);
            }
        }
        return changes;
    }
}
