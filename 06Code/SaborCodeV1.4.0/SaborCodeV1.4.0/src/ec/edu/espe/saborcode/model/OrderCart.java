package ec.edu.espe.saborcode.model;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * SaborCodeV1.4.0
 * @author Anghelo Suntaxi, Daniel Sangoquiza, Denis Paucar, Codex, @ESPE
 */
public final class OrderCart {
    private final List<CartLine> lines = new ArrayList<>();

    public void add(CartLine line) {
        lines.add(Objects.requireNonNull(line));
    }

    public CartLine get(int index) {
        return lines.get(index);
    }

    public void remove(int index) {
        lines.remove(index);
    }

    public void replace(int index, CartLine line) {
        lines.set(index, Objects.requireNonNull(line));
    }

    public List<CartLine> lines() {
        return List.copyOf(lines);
    }

    public boolean isEmpty() {
        return lines.isEmpty();
    }

    public BigDecimal subtotal() {
        return lines.stream().map(line -> BigDecimal.valueOf(line.subtotal()))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }
}
