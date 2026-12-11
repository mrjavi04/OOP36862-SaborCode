package ec.edu.espe.saborcode.controller;

import ec.edu.espe.saborcode.dao.RestaurantDAO;
import ec.edu.espe.saborcode.model.ChickenPiece;
import ec.edu.espe.saborcode.model.Dish;
import ec.edu.espe.saborcode.model.Drink;
import ec.edu.espe.saborcode.model.ExtraPortion;
import ec.edu.espe.saborcode.model.Side;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * SaborCodeV1.3.0
 * @author Anghelo Suntaxi, Daniel Sangoquiza, Denis Paucar, Codex, @ESPE
 */
public class MenuController {
    private final List<Dish> menu;
    private final List<Drink> drinksMenu;
    private final List<Side> sidesMenu;
    private final List<ExtraPortion> extraPortionsMenu;
    private final List<ChickenPiece> chickenPiecesMenu;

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
        readAllDrinks();
    }

    public boolean createDrink(int id, String name, double price) throws IOException {
        validate(id, name, price);
        Drink drink = new Drink(id, name.trim(), price);
        boolean created = RestaurantDAO.insertCloudDrink(drink);
        if (created) {
            replaceDrink(drink);
        }
        return created;
    }

    public List<Drink> readAllDrinks() throws IOException {
        replaceCatalog(RestaurantDAO.readCloudDrinks());
        return List.copyOf(getDrinksMenu());
    }

    public Drink findDrink(int id) throws IOException {
        return RestaurantDAO.findCloudDrink(id);
    }

    public boolean updateDrink(int id, String name, double price) throws IOException {
        validate(id, name, price);
        Drink drink = new Drink(id, name.trim(), price);
        boolean updated = RestaurantDAO.updateCloudDrink(drink);
        if (updated) {
            replaceDrink(drink);
        }
        return updated;
    }

    public boolean deleteDrink(int id) throws IOException {
        boolean deleted = RestaurantDAO.deleteCloudDrink(id);
        if (deleted) {
            getDrinksMenu().removeIf(d -> d.getId() == id);
        }
        return deleted;
    }

    private void replaceDrink(Drink drink) {
        drinksMenu.removeIf(existing -> existing.getId() == drink.getId());
        drinksMenu.add(drink);
    }

    private void validate(int id, String name, double price) {
        if (id <= 0 || name == null || name.isBlank() || name.chars().anyMatch(Character::isISOControl) || !Double.isFinite(price) || price < 0) {
            throw new IllegalArgumentException("ID, nombre o precio invalido.");
        }
    }

    private void replaceCatalog(List<Drink> drinks) {
        getDrinksMenu().clear();
        getDrinksMenu().addAll(drinks);
    }
}
