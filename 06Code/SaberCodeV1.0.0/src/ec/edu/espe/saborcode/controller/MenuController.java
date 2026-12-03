package ec.edu.espe.saborcode.controller;

import ec.edu.espe.saborcode.model.FileManager;
import java.io.IOException;
import ec.edu.espe.saborcode.model.ChickenPiece;
import ec.edu.espe.saborcode.model.Dish;
import ec.edu.espe.saborcode.model.Drink;
import ec.edu.espe.saborcode.model.ExtraPortion;
import ec.edu.espe.saborcode.model.Side;
import java.util.ArrayList;
import java.util.List;

/**
 *
 * @author Anghelo Suntaxi, Daniel Sangoquiza, Denis Paucar, Codex, @ESPE
 */
public class MenuController {
    private List<Dish> menu;
    private List<Drink> drinksMenu;
    private List<Side> sidesMenu;
    private List<ExtraPortion> extraPortionsMenu;
    private List<ChickenPiece> chickenPiecesMenu;

    public MenuController() {
        this.menu = new ArrayList<>();
        this.drinksMenu = new ArrayList<>();
        this.sidesMenu = new ArrayList<>();
        this.extraPortionsMenu = new ArrayList<>();
        this.chickenPiecesMenu = new ArrayList<>();
    }

    public void addDish(Dish dish) {
        if (dish != null) {
            menu.add(dish);
        }
    }

    public void addDrink(Drink drink) {
        if (drink != null) {
            drinksMenu.add(drink);
        }
    }

    public void addSide(Side side) {
        if (side != null) {
            sidesMenu.add(side);
        }
    }

    public void addExtraPortion(ExtraPortion extraPortion) {
        if (extraPortion != null) {
            extraPortionsMenu.add(extraPortion);
        }
    }

    public void addChickenPiece(ChickenPiece chickenPiece) {
        if (chickenPiece != null) {
            chickenPiecesMenu.add(chickenPiece);
        }
    }

    public List<Dish> getMenu() {
        return menu;
    }

    public List<Drink> getDrinksMenu() {
        return drinksMenu;
    }

    public List<Side> getSidesMenu() {
        return sidesMenu;
    }

    public List<ExtraPortion> getExtraPortionsMenu() {
        return extraPortionsMenu;
    }

    public List<ChickenPiece> getChickenPiecesMenu() {
        return chickenPiecesMenu;
    }

    public void loadStoredDrinks() throws IOException {
        replaceCatalog(FileManager.loadDrinks(getDrinksMenu()));
    }

    public boolean createDrink(int id, String name, double price) throws IOException {
        validate(id, name, price);
        if (findDrink(id) != null) return false;
        List<Drink> drinks = new ArrayList<>(readAllDrinks());
        drinks.add(new Drink(id, name.trim(), price));
        commit(drinks);
        return true;
    }

    public List<Drink> readAllDrinks() {
        return List.copyOf(getDrinksMenu());
    }

    public Drink findDrink(int id) {
        for (Drink drink : readAllDrinks()) {
            if (drink.getId() == id) return drink;
        }
        return null;
    }

    public boolean updateDrink(int id, String name, double price) throws IOException {
        validate(id, name, price);
        List<Drink> drinks = new ArrayList<>(readAllDrinks());
        for (int i = 0; i < drinks.size(); i++) {
            if (drinks.get(i).getId() == id) {
                drinks.set(i, new Drink(id, name.trim(), price));
                commit(drinks);
                return true;
            }
        }
        return false;
    }

    public boolean deleteDrink(int id) throws IOException {
        List<Drink> drinks = new ArrayList<>(readAllDrinks());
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
        FileManager.saveDrinks(drinks);
        replaceCatalog(drinks);
        FileManager.saveMenuToJson(this);
    }

    private void replaceCatalog(List<Drink> drinks) {
        getDrinksMenu().clear();
        getDrinksMenu().addAll(drinks);
    }

}
