package ec.edu.espe.saborcode.view;

import ec.edu.espe.saborcode.controller.MenuController;
import ec.edu.espe.saborcode.model.CartLine;
import ec.edu.espe.saborcode.model.ChickenPiece;
import ec.edu.espe.saborcode.model.Dish;
import ec.edu.espe.saborcode.model.Drink;
import ec.edu.espe.saborcode.model.ExtraPortion;
import ec.edu.espe.saborcode.model.OrderDetail;
import ec.edu.espe.saborcode.model.Side;
import ec.edu.espe.saborcode.model.StorageKeys;
import ec.edu.espe.saborcode.model.UnitSelection;
import ec.edu.espe.saborcode.service.CatalogService;
import java.awt.Dimension;
import java.awt.GridLayout;
import java.io.IOException;
import java.text.ParseException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.CancellationException;
import java.util.function.Function;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.SpinnerNumberModel;


/**
 * SaborCodeV1.4.0
 * @author Anghelo Suntaxi, Daniel Sangoquiza, Denis Paucar, Codex, @ESPE
 */
final class CartProductSelector {
    private final CatalogService catalogService = new CatalogService();

    private List<UnitSelection> plainUnits(int qty) {
        return Collections.nCopies(qty, new UnitSelection("", List.of(), Map.of()));
    }

    private String money(double value) {
        return String.format(Locale.US, "$%.2f", value);
    }

    private CartLine configureDish(JDialog parent, MenuController c, Dish dish, int qty) throws IOException {
        List<UnitSelection> configuredUnits = new ArrayList<>();
        List<String> pieces = new ArrayList<>();
        List<String> removed = new ArrayList<>();
        StringBuilder summary = new StringBuilder();
        boolean needsPiece = catalogService.needsPiece(StorageKeys.DISHES, dish.getId());
        for (int i = 1; i <= qty; i++) {
            JPanel panel = new JPanel(new GridLayout(0, 1, 3, 3));
            panel.add(new JLabel(dish.getName()  +  " | Unidad "  +  i  +  " de "  +  qty));
            JComboBox<String> piece = new JComboBox<>(c.getChickenPiecesMenu().stream().map(ChickenPiece::getName).toArray(String[]::new));
            if (needsPiece) {
                if (piece.getItemCount() == 0) {
                    throw new IllegalStateException("No hay presas disponibles en el catálogo.");
                }
                panel.add(new JLabel("Presa de pollo:"));
                panel.add(piece);
            }
            panel.add(new JLabel("Marque los ingredientes que desea retirar:"));
            List<JCheckBox> checks = new ArrayList<>();
            for (String name :(dish.getDescription() == null ? "" : dish.getDescription()).split(",")) {
                if (name.isBlank()) {
                    continue;
                }
                JCheckBox check = new JCheckBox(name.trim());
                checks.add(check);
                panel.add(check);
            }
            panel.add(new JLabel("Condimentos de cortesía (cantidad, 0 = ninguno):"));
            List<JSpinner> quantities = new ArrayList<>();
            for (Side side : c.getSidesMenu()) {
                JPanel row = new JPanel(new GridLayout(1, 2, 6, 0));
                row.add(new JLabel(side.getName()));
                JSpinner spinner = new JSpinner(new SpinnerNumberModel(0, 0, 100, 1));
                quantities.add(spinner);
                row.add(spinner);
                panel.add(row);
            }
            JScrollPane scroll = new JScrollPane(panel);
            scroll.setPreferredSize(new Dimension(430, Math.min(480, 32 * panel.getComponentCount())));
            if (JOptionPane.showConfirmDialog(parent, scroll, "Personalizar plato", JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE) != JOptionPane.OK_OPTION) {
                throw new CancellationException();
            }
            List<String> without = checks.stream().filter(JCheckBox::isSelected).map(JCheckBox::getText).toList();
            String chosenPiece = needsPiece ?(String) piece.getSelectedItem() : "";
            if (!chosenPiece.isEmpty()) {
                pieces.add("Unidad #"  +  i  +  ": "  +  chosenPiece);
            }
            if (!without.isEmpty()) {
                removed.add("Unidad #"  +  i  +  " ("  +  dish.getName()  +  "): "  +  String.join(", ", without));
            }
            List<String> sides = new ArrayList<>();
            Map<String, Integer> sideMap = new LinkedHashMap<>();
            for (int j = 0; j < quantities.size(); j++) {
                JSpinner spinner = quantities.get(j);
                try {
                    spinner.commitEdit();
                } catch (ParseException ex) {
                    throw new IllegalArgumentException("Cantidad de acompañamiento inválida.");
                }
                int amount = ((Number) spinner.getValue()).intValue();
                if (amount > 0) {
                    sides.add(amount  +  "x "  +  c.getSidesMenu().get(j).getName());
                    sideMap.put(c.getSidesMenu().get(j).getName(), amount);
                }
            }
            configuredUnits.add(new UnitSelection(chosenPiece, without, sideMap));
            summary.append("\n      -> Unidad #").append(i).append(" (").append(dish.getName()).append("):");
            if (!chosenPiece.isEmpty()) {
                summary.append(" Presa: ").append(chosenPiece).append(";");
            }
            if (!without.isEmpty()) {
                summary.append(" Sin: ").append(String.join(", ", without)).append(";");
            }
            if (!sides.isEmpty()) {
                summary.append(" Condimentos: ").append(String.join(", ", sides)).append(";");
            }
            if (chosenPiece.isEmpty() && without.isEmpty() && sides.isEmpty()) {
                summary.append(" Normal");
            }
        }
        return new CartLine(new OrderDetail(dish, qty, String.join(" | ", pieces), String.join(" | ", removed), summary.toString()), configuredUnits);
    }

    private record Selection<T>(T product, int quantity) {
    }

    private <T> Selection<T> selectProduct(JDialog parent, String title, List<T> values, Function<T, String> label, T previous, int oldQty) {
        List<T> options = previous == null ? values : List.of(previous);
        if (options.isEmpty()) {
            throw new IllegalArgumentException("No hay productos disponibles.");
        }
        JComboBox<String> products = new JComboBox<>(options.stream().map(label).toArray(String[]::new));
        products.setEnabled(previous == null);
        JSpinner qty = new JSpinner(new SpinnerNumberModel(oldQty, 1, 100, 1));
        JPanel panel = new JPanel(new GridLayout(0, 1, 4, 4));
        panel.add(new JLabel("Producto:"));
        panel.add(products);
        panel.add(new JLabel("Cantidad:"));
        panel.add(qty);
        if (JOptionPane.showConfirmDialog(parent, panel, title, JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE) != JOptionPane.OK_OPTION) {
            throw new CancellationException();
        }
        try {
            qty.commitEdit();
        } catch (ParseException ex) {
            throw new IllegalArgumentException("Cantidad inválida.");
        }
        return new Selection<>(options.get(products.getSelectedIndex()),((Number) qty.getValue()).intValue());
    }

    CartLine selectLine(JDialog parent, MenuController c, String kind, CartLine previous) throws IOException {
        int oldQty = previous == null ? 1 : previous.quantity();
        return switch (kind) {
            case StorageKeys.DETAILS -> {
                var selection = selectProduct(parent, "Agregar plato", c.getMenu(), d -> d.getName() + " - " + money(d.getPrice()), previous == null ? null:((OrderDetail) previous.item()).getDish(), oldQty);
                yield configureDish(parent, c, selection.product(), selection.quantity());
            }
            case StorageKeys.EXTRA_PORTIONS -> {
                var selection = selectProduct(parent, "Agregar extra", c.getExtraPortionsMenu(), e -> e.getName() + " - " + money(e.getPrice()), previous == null ? null:(ExtraPortion) previous.item(), oldQty);
                ExtraPortion extra = selection.product();
                int qty = selection.quantity();
                List<String> pieces = new ArrayList<>();
                List<UnitSelection> units = new ArrayList<>();
                if (catalogService.needsPiece(StorageKeys.EXTRA_PORTIONS, extra.getId())) {
                    for (int i = 1; i <= qty; i++) {
                        String[] options = c.getChickenPiecesMenu().stream().map(ChickenPiece::getName).toArray(String[]::new);
                        if (options.length == 0) {
                            throw new IOException("No hay presas disponibles.");
                        }
                        String piece = (String) JOptionPane.showInputDialog(parent, "Seleccione la presa " + i, "Presa extra", JOptionPane.PLAIN_MESSAGE, null, options, options[0]);
                        if (piece == null) {
                            throw new CancellationException();
                        }
                        pieces.add("Extra #" + i + ": " + piece);
                        units.add(new UnitSelection(piece, List.of(), Map.of()));
                    }
                }
                if (units.isEmpty()) {
                    units = plainUnits(qty);
                }
                yield new CartLine(new ExtraPortion(extra, qty, String.join(" | ", pieces)), units);
            }
            case StorageKeys.DRINKS -> {
                var selection = selectProduct(parent, "Agregar bebida", c.getDrinksMenu(), d -> d.getName() + " - " + money(d.getPrice()), previous == null ? null:(Drink) previous.item(), oldQty);
                yield new CartLine(new Drink(selection.product(), selection.quantity()), plainUnits(selection.quantity()));
            }
            case StorageKeys.SIDES -> {
                var selection = selectProduct(parent, "Acompañamientos", c.getSidesMenu(), Side::getName, previous == null ? null:(Side) previous.item(), oldQty);
                yield new CartLine(new Side(selection.product(), selection.quantity()), plainUnits(selection.quantity()));
            }
            default -> throw new IOException("Categoría inválida.");
        };
    }

}
