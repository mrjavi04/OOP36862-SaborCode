package ec.edu.espe.saborcode.view;

import ec.edu.espe.saborcode.model.StorageKeys;
import ec.edu.espe.saborcode.service.InventoryService;
import ec.edu.espe.saborcode.util.QuantityUtil;
import ec.edu.espe.saborcode.util.UiMessages;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.IntConsumer;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.table.DefaultTableModel;
import org.bson.Document;

/**
 * SaborCodeV1.4.0
 * @author Anghelo Suntaxi, Daniel Sangoquiza, Denis Paucar, Codex, @ESPE
 */
public final class RecipeEditor {
    private record Choice(String id, String label, String unit) {
        @Override public String toString() {
            return label;
        }
    }

    private static final String REQUIRED = "No se puede retirar";
    private static String productLabel(Document d) {
        String id = d.getString("_id");
        String[] p = id.split(":", 2);
        String type = switch (p[0]) {
            case StorageKeys.DETAILS -> "Plato";
            case StorageKeys.DRINKS -> "Bebida";
            case StorageKeys.EXTRA_PORTIONS -> "Porción extra";
            default -> "Acompañamiento";
        };
        return d.getString("name") + " — " + type + " #" + p[1];
    }

    public static Document chooseProduct(Component parent, List<Document> products, List<Document> recipes) {
        Set<String> existing = new HashSet<>();
        for (Document r : recipes) {
            existing.add(r.getString("_id"));
        }
        List<Document> available = products.stream().filter(d -> !existing.contains(d.getString("_id"))).toList();
        if (available.isEmpty()) {
            JOptionPane.showMessageDialog(parent, "Todos los productos activos ya tienen receta. Seleccione Editar receta para modificarlos.", "Crear receta", JOptionPane.INFORMATION_MESSAGE);
            return null;
        }
        JComboBox<Choice> combo = new JComboBox<>();
        for (Document d : available) {
            combo.addItem(new Choice(d.getString("_id"), productLabel(d), ""));
        }
        if (JOptionPane.showConfirmDialog(parent, new Object[] {
            "Seleccione un producto sin receta:", combo
        }, "Crear receta", JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE) != JOptionPane.OK_OPTION) {
            return null;
        }
        Choice selected = (Choice) combo.getSelectedItem();
        return available.stream().filter(d -> d.getString("_id").equals(selected.id())).findFirst().orElse(null);
    }

    private static String name(Map<String, Choice> choices, String id) {
        Choice c = choices.get(id);
        return c == null ? id : c.label();
    }

    private static String unit(Map<String, Choice> choices, String id) {
        Choice c = choices.get(id);
        return c == null ? "Sin unidad" : c.unit();
    }

    public static List<Document> show(Component parent, Document recipe, Document product, List<Document> ingredients, boolean edit) {
        Map<String, Choice> choices = new LinkedHashMap<>();
        choices.put("@piece", new Choice("@piece", "Presa seleccionada por el comensal", "Unidad"));
        JComboBox<Choice> ingredient = new JComboBox<>();
        String recipeId = recipe.getString("_id");
        if (recipeId.startsWith("details:") || recipeId.startsWith("extraPortions:")) {
            ingredient.addItem(choices.get("@piece"));
        }
        for (Document d : ingredients) {
            String id = d.getString("_id");
            Choice c = new Choice(id, d.getString("name"), d.getString("unit"));
            choices.put(id, c);
            if (!Boolean.FALSE.equals(d.getBoolean("active"))) {
                ingredient.addItem(c);
            }
        }
        List<Document> components = new ArrayList<>();
        for (Document c : recipe.getList("components", Document.class)) {
            components.add(new Document(c));
        }
        Set<String> labels = new LinkedHashSet<>();
        labels.add(REQUIRED);
        String desc = product.getString("description");
        if (desc != null) {
            for (String part : desc.split(",")) {
                if (!part.isBlank()) {
                    labels.add(part.trim());
                }
            }
        }
        for (Document c : components) {
            String r = c.getString("removable");
            if (r != null && !r.isBlank()) {
                labels.add(r);
            }
        }
        JComboBox<String> removable = new JComboBox<>(labels.toArray(String[]::new));
        JTextField amount = new JTextField("1", 8);
        JLabel unitLabel = new JLabel("");
        ingredient.addActionListener(e -> {
            Choice c = (Choice) ingredient.getSelectedItem();
            unitLabel.setText(c == null ? "" : c.unit());
        });
        if (ingredient.getSelectedItem() instanceof Choice c) {
            unitLabel.setText(c.unit());
        }
        DefaultTableModel model = new DefaultTableModel(new String[] {
            "Ingrediente", "Cantidad por producto", "Unidad", "Retirable con"
        }, 0) {
            @Override public boolean isCellEditable(int r, int c) {
                return false;
            }
        };
        JTable table = new JTable(model);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.setFillsViewportHeight(true);
        Runnable render = () -> {
            model.setRowCount(0);
            for (Document c : components) {
                String id = c.getString("ingredient"), r = c.getString("removable");
                model.addRow(new Object[] {
                    name(choices, id), InventoryService.format(QuantityUtil.scaled(c.get("amount"))), unit(choices, id), r == null || r.isBlank() ? "No" : r
                });
            }
        };
        render.run();
        JScrollPane scroll = new JScrollPane(table);
        scroll.setPreferredSize(new Dimension(690, 250));
        JPanel panel = new JPanel(new BorderLayout(8, 8));
        panel.add(new JLabel("Producto: " + recipe.getString("name")), BorderLayout.NORTH);
        panel.add(scroll, BorderLayout.CENTER);
        if (!edit) {
            JOptionPane.showMessageDialog(parent, panel, "Componentes de la receta", JOptionPane.PLAIN_MESSAGE);
            return null;
        }
        JButton add = new JButton("Agregar ingrediente"), change = new JButton("Actualizar componente"), remove = new JButton("Quitar componente");
        change.setEnabled(false);
        remove.setEnabled(false);
        table.getSelectionModel().addListSelectionListener(e -> {
            int row = table.getSelectedRow();
            change.setEnabled(row >= 0);
            remove.setEnabled(row >= 0);
            if (row >= 0 && row<components.size()) {
                Document c = components.get(row);
                Choice selected = choices.get(c.getString("ingredient"));
                ingredient.setSelectedIndex(-1);
                if (selected != null) {
                    for (int i = 0; i<ingredient.getItemCount(); i++) {
                        if (ingredient.getItemAt(i).id().equals(selected.id())) {
                            ingredient.setSelectedIndex(i);
                            break;
                        }
                    }
                }
                amount.setText(InventoryService.format(QuantityUtil.scaled(c.get("amount"))));
                String r = c.getString("removable");
                removable.setSelectedItem(r == null || r.isBlank() ? REQUIRED : r);
            }
        });
        IntConsumer save = index -> {
            try {
                Choice c = (Choice) ingredient.getSelectedItem();
                if (c == null) {
                    throw new IllegalArgumentException("Seleccione un ingrediente activo.");
                }
                long n = InventoryService.amount(amount.getText());
                if (n <= 0) {
                    throw new IllegalArgumentException("La cantidad debe ser mayor que cero.");
                }
                String r = (String) removable.getSelectedItem();
                if (REQUIRED.equals(r) || r == null) {
                    r = "";
                }
                Document component = new Document("ingredient", c.id()).append("amount", QuantityUtil.stored(n)).append("removable", r);
                if (index<0) {
                    components.add(component);
                } else {
                    components.set(index, component);
                }
                render.run();
            } catch (Exception ex) {
                JOptionPane.showMessageDialog(panel, UiMessages.error(ex), "Revise el componente", JOptionPane.WARNING_MESSAGE);
            }
        };
        add.addActionListener(e -> save.accept(-1));
        change.addActionListener(e -> {
            int row = table.getSelectedRow();
            if (row >= 0) {
                save.accept(row);
            }
        });
        remove.addActionListener(e -> {
            int row = table.getSelectedRow();
            if (row >= 0) {
                components.remove(row);
                render.run();
            }
        });
        JPanel editor = new JPanel(new BorderLayout(5, 5)), fields = new JPanel(new GridLayout(0, 2, 5, 5));
        fields.add(new JLabel("Ingrediente:"));
        fields.add(ingredient);
        fields.add(new JLabel("Cantidad por producto:"));
        JPanel quantity = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 0));
        quantity.add(amount);
        quantity.add(unitLabel);
        fields.add(quantity);
        fields.add(new JLabel("Se retira cuando el comensal quita:"));
        fields.add(removable);
        editor.add(fields, BorderLayout.NORTH);
        JPanel buttons = new JPanel();
        buttons.add(add);
        buttons.add(change);
        buttons.add(remove);
        editor.add(buttons, BorderLayout.CENTER);
        editor.add(new JLabel("Seleccione una fila para editarla. Revise las cantidades y unidades antes de guardar."), BorderLayout.SOUTH);
        panel.add(editor, BorderLayout.SOUTH);
        while (true) {
            int result = JOptionPane.showOptionDialog(parent, panel, "Editar receta", JOptionPane.DEFAULT_OPTION, JOptionPane.PLAIN_MESSAGE, null, new Object[] {
                "Guardar receta", "Cancelar"
            }, "Guardar receta");
            if (result != 0) {
                return null;
            }
            if (!components.isEmpty()) {
                return List.copyOf(components);
            }
            JOptionPane.showMessageDialog(parent, "Agregue al menos un componente.", "Receta incompleta", JOptionPane.WARNING_MESSAGE);
        }
    }
}
