package ec.edu.espe.saborcode.controller;

import ec.edu.espe.saborcode.model.ChickenPiece;
import ec.edu.espe.saborcode.model.Dish;
import ec.edu.espe.saborcode.model.Drink;
import ec.edu.espe.saborcode.model.ExtraPortion;
import ec.edu.espe.saborcode.model.Side;
import java.util.ArrayList;
import java.util.List;

/**
 *
 * @author Javi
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
}