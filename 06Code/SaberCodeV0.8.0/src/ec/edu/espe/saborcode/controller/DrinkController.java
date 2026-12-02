package ec.edu.espe.saborcode.controller;

import ec.edu.espe.saborcode.model.Drink;
import ec.edu.espe.saborcode.model.DrinkStorage;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

public class DrinkController {
    private final MenuController menu;
    private final DrinkStorage storage;

    public DrinkController(MenuController menu, DrinkStorage storage) throws IOException {
        this.menu = menu;
        this.storage = storage;
        List<Drink> drinks = storage.load(menu.getDrinksMenu());
        replaceCatalog(drinks);
    }

    public boolean create(int id, String name, double price) throws IOException {
        validate(id, name, price);
        if (find(id) != null) return false;
        List<Drink> drinks = new ArrayList<>(readAll());
        drinks.add(new Drink(id, name.trim(), price));
        commit(drinks);
        return true;
    }

    public List<Drink> readAll() {
        return List.copyOf(menu.getDrinksMenu());
    }

    public Drink find(int id) {
        for (Drink drink : readAll()) {
            if (drink.getId() == id) return drink;
        }
        return null;
    }

    public boolean update(int id, String name, double price) throws IOException {
        validate(id, name, price);
        List<Drink> drinks = new ArrayList<>(readAll());
        for (int i = 0; i < drinks.size(); i++) {
            if (drinks.get(i).getId() == id) {
                drinks.set(i, new Drink(id, name.trim(), price));
                commit(drinks);
                return true;
            }
        }
        return false;
    }

    public boolean delete(int id) throws IOException {
        List<Drink> drinks = new ArrayList<>(readAll());
        if (!drinks.removeIf(drink -> drink.getId() == id)) return false;
        commit(drinks);
        return true;
    }

    private void validate(int id, String name, double price) {
        if (id <= 0 || name == null || name.isBlank() || name.chars().anyMatch(Character::isISOControl) || !Double.isFinite(price) || price < 0) {
            throw new IllegalArgumentException("ID, nombre o precio invalido.");
        }
    }

    private void commit(List<Drink> drinks) throws IOException {
        storage.save(drinks);
        replaceCatalog(drinks);
    }

    private void replaceCatalog(List<Drink> drinks) {
        menu.getDrinksMenu().clear();
        menu.getDrinksMenu().addAll(drinks);
    }
}
