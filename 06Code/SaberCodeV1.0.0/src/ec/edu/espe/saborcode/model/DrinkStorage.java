package ec.edu.espe.saborcode.model;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Properties;
import java.util.Set;

public class DrinkStorage {
    private final Path path;

    public DrinkStorage(Path path) {
        this.path = path.toAbsolutePath();
    }

    public List<Drink> load(List<Drink> defaults) throws IOException {
        if (!Files.exists(path)) return new ArrayList<>(defaults);
        Properties data = new Properties();
        try (var in = Files.newInputStream(path)) {
            data.load(in);
        }
        List<Drink> drinks = new ArrayList<>();
        Set<Integer> ids = new HashSet<>();
        try {
            int count = Integer.parseInt(data.getProperty("count"));
            if (count < 0) throw new IllegalArgumentException();
            for (int i = 0; i < count; i++) {
                int id = Integer.parseInt(data.getProperty(i + ".id"));
                String name = data.getProperty(i + ".name");
                double price = Double.parseDouble(data.getProperty(i + ".price"));
                if (id <= 0 || !ids.add(id) || name == null || name.isBlank() || !Double.isFinite(price) || price < 0) {
                    throw new IllegalArgumentException();
                }
                drinks.add(new Drink(id, name, price));
            }
        } catch (RuntimeException e) {
            throw new IOException("Catalogo de bebidas invalido", e);
        }
        return drinks;
    }

    public void save(List<Drink> drinks) throws IOException {
        Properties data = new Properties();
        data.setProperty("count", String.valueOf(drinks.size()));
        for (int i = 0; i < drinks.size(); i++) {
            Drink drink = drinks.get(i);
            data.setProperty(i + ".id", String.valueOf(drink.getId()));
            data.setProperty(i + ".name", drink.getName());
            data.setProperty(i + ".price", String.valueOf(drink.getPrice()));
        }
        Path temp = Files.createTempFile(path.getParent(), "drinks-", ".tmp");
        try {
            try (var out = Files.newOutputStream(temp)) {
                data.store(out, null);
            }
            try {
                Files.move(temp, path, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (java.nio.file.AtomicMoveNotSupportedException e) {
                Files.move(temp, path, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(temp);
        }
    }
}
