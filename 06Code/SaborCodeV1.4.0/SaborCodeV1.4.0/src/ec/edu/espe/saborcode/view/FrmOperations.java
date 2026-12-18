package ec.edu.espe.saborcode.view;

import ec.edu.espe.saborcode.controller.OperationsController;
import ec.edu.espe.saborcode.model.CatalogProduct;
import ec.edu.espe.saborcode.model.Manager;
import ec.edu.espe.saborcode.model.Permission;
import ec.edu.espe.saborcode.model.StorageKeys;
import ec.edu.espe.saborcode.model.WorkflowStates;
import ec.edu.espe.saborcode.service.AuthorizationService;
import ec.edu.espe.saborcode.service.CatalogService;
import ec.edu.espe.saborcode.service.InventoryService;
import ec.edu.espe.saborcode.util.DateUtil;
import ec.edu.espe.saborcode.util.Money;
import ec.edu.espe.saborcode.util.QuantityUtil;
import ec.edu.espe.saborcode.util.SearchUtil;
import ec.edu.espe.saborcode.util.UiMessages;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.awt.event.ActionEvent;
import java.io.IOException;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.concurrent.CancellationException;
import javax.swing.BorderFactory;
import javax.swing.DefaultComboBoxModel;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.SwingWorker;
import javax.swing.Timer;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import org.bson.Document;

/**
 * SaborCodeV1.4.0
 * @author Anghelo Suntaxi, Daniel Sangoquiza, Denis Paucar, Codex, @ESPE
 */
public class FrmOperations extends JFrame {
    private final Manager.Session user;
    private final String mode;
    private final OperationsController controller;
    private List<Document> rows = List.of(), allRows = List.of();
    private final JTextField search = new JTextField(24);
    private final JComboBox<String> filter = new JComboBox<>(new String[] {
        "Todos", "Stock bajo", "Agotados", "Desactivados"
    });
    private final JButton toggle = new JButton("Eliminar");
    private boolean catalogMode() {
        return CatalogService.COLLECTIONS.contains(mode);
    }

    private boolean catalogEdit() {
        return has(mode.equals(StorageKeys.TABLES) ? Permission.TABLE_CATALOG : Permission.PRODUCTS);
    }

    private String catalogTitle() {
        return switch (mode) {
            case StorageKeys.DISHES -> "Platos";
            case StorageKeys.DRINKS -> "Bebidas";
            case StorageKeys.CHICKEN_PIECES -> "Presas de pollo";
            case StorageKeys.EXTRA_PORTIONS -> "Porciones extras";
            case StorageKeys.SIDES -> "Acompañamientos";
            default -> "Mesas";
        };
    }

    private void installSearch() {
        Container old = getContentPane();
        JPanel wrapper = new JPanel(new BorderLayout());
        JPanel bar = new JPanel(new FlowLayout(FlowLayout.LEFT));
        bar.add(new JLabel("Buscar por ID o nombre:"));
        bar.add(search);
        JButton clear = new JButton("Limpiar");
        bar.add(clear);
        JButton back = new JButton("Volver");
        back.addActionListener(e -> dispose());
        bar.add(back);
        if (mode.equals("INVENTORY")) {
            bar.add(filter);
        }
        if (mode.equals("INVENTORY") || mode.equals("RECIPES")) {
            bar.add(toggle);
        }
        clear.addActionListener(e -> {
            search.setText("");
            filter.setSelectedIndex(0);
        });
        filter.addActionListener(e -> applyFilter());
        toggle.addActionListener(e -> run(() -> {
            Document d = selected();
            if (!confirmDelete(d)) {
                return;
            }
            if (mode.equals("INVENTORY")) {
                controller.deleteIngredient(d.getString("_id"));
            } else {
                controller.deleteRecipe(d.getString("_id"));
            }
            reload();
        }));
        search.getDocument().addDocumentListener(new DocumentListener() {
            public void insertUpdate(DocumentEvent e) {
                applyFilter();
            }
            public void removeUpdate(DocumentEvent e) {
                applyFilter();
            }
            public void changedUpdate(DocumentEvent e) {
                applyFilter();
            }
        });
        setContentPane(wrapper);
        wrapper.add(bar, BorderLayout.NORTH);
        wrapper.add(old, BorderLayout.CENTER);
        pack();
    }

    private void applyFilter() {
        renderFiltered(allRows.stream().filter(d -> SearchUtil.matches(search.getText(), d.get("_id"), d.get("name"), mode.equals("RECIPES") ? recipeCode(d.getString("_id")):null, d.get("description"), d.get("ingredient"), d.get("tableNumber"), d.get("orderId"))).filter(d -> {
            if (!mode.equals("INVENTORY")) {
                return true;
            }
            boolean active = !Boolean.FALSE.equals(d.getBoolean("active"));
            long stock = InventoryService.stock(d);
            return switch (filter.getSelectedIndex()) {
                case 1 -> active && stock>0 && stock <= QuantityUtil.scaled(d.get("minimum"));
                case 2 -> active && stock == 0;
                case 3 -> !active;
                default -> true;
            };
        }).toList());
    }

    private Timer refreshTimer;
    private boolean loading;
    public FrmOperations() {
        this(null, "INVENTORY");
    }

    public FrmOperations(Manager.Session user, String mode) {
        this.user = user;
        this.mode = mode;
        this.controller = new OperationsController(user, mode);
        initComponents();
        setLocationRelativeTo(null);
        setMinimumSize(new Dimension(850, 480));
        lblTitle.setText(switch (mode) {
            case "KITCHEN" -> "Panel de órdenes de cocina";
            case "CALLS" -> "Solicitudes de atención";
            case "RECIPES" -> "Recetas";
            case "MOVEMENTS" -> "Movimientos de inventario";
            default -> "Existencias de inventario";
        });
        tblData.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        tblData.setAutoCreateRowSorter(false);
        tblData.getSelectionModel().addListSelectionListener(e -> updateButtons());
        installSearch();
        if (catalogMode()) {
            lblTitle.setText("Gestionar " + catalogTitle());
        }
        configureButtons();
        if (user != null) {
            run(() -> reload());
        }
        if (user != null && (mode.equals("CALLS") || mode.equals("KITCHEN"))) {
            refreshTimer = new Timer(5000, e -> refreshAsync());
            refreshTimer.start();
        }
    }

    @Override public void dispose() {
        if (refreshTimer != null) {
            refreshTimer.stop();
        }
        super.dispose();
    }

    private boolean has(Permission p) {
        return AuthorizationService.has(user, p);
    }

    private void configureButtons() {
        if (catalogMode()) {
            btnFirst.setText("Crear");
            btnSecond.setText("Editar");
            btnThird.setText("Eliminar");
            btnFourth.setText("Ver detalle");
            updateButtons();
            return;
        }
        switch (mode) {
            case "KITCHEN" -> {
                btnFirst.setText("Iniciar preparación");
                btnSecond.setText("Marcar listo");
                btnThird.setText("Entregar");
                btnFourth.setText("Ver detalle");
            }
            case "CALLS" -> {
                btnFirst.setText("Atender");
                btnSecond.setText("Finalizar atención");
                btnThird.setText("Ver detalle");
                btnFourth.setVisible(false);
            }
            case "INVENTORY" -> {
                btnFirst.setText("Registrar ingrediente");
                btnSecond.setText("Reabastecer");
                btnThird.setText("Editar ingrediente");
                btnFourth.setText("Ver alertas");
            }
            case "RECIPES" -> {
                btnFirst.setText("Editar receta");
                btnSecond.setText("Ver componentes");
                btnThird.setText("Crear receta");
                btnFourth.setVisible(false);
            }
            default -> {
                btnFirst.setText("Ver detalle");
                btnSecond.setVisible(false);
                btnThird.setVisible(false);
                btnFourth.setVisible(false);
            }
        }
        updateButtons();
    }

    private void updateButtons() {
        int index = tblData.getSelectedRow();
        boolean selected = index >= 0 && index<rows.size();
        String state = selected ? rows.get(index).getString("state"):null;
        boolean edit = has(Permission.INVENTORY_EDIT);
        toggle.setEnabled(edit && selected);
        if (catalogMode()) {
            btnFirst.setEnabled(catalogEdit());
            btnSecond.setEnabled(catalogEdit() && selected);
            btnThird.setEnabled(catalogEdit() && selected);
            btnFourth.setEnabled(catalogEdit() && selected);
            return;
        }
        switch (mode) {
            case "KITCHEN" -> {
                btnFirst.setEnabled(has(Permission.PREPARE) && WorkflowStates.PENDING.equals(state));
                btnSecond.setEnabled(has(Permission.PREPARE) && WorkflowStates.PREPARING.equals(state));
                btnThird.setEnabled(has(Permission.DELIVER) && WorkflowStates.READY.equals(state));
                btnFourth.setEnabled(has(Permission.KITCHEN_VIEW) && selected);
            }
            case "CALLS" -> {
                btnFirst.setEnabled(has(Permission.CALL_ATTEND) && WorkflowStates.PENDING.equals(state));
                btnSecond.setEnabled(has(Permission.CALL_ATTEND) && WorkflowStates.ATTENDING.equals(state));
                btnThird.setEnabled(has(Permission.CALL_ATTEND) && selected);
                btnFourth.setEnabled(false);
            }
            case "INVENTORY" -> {
                btnFirst.setEnabled(edit);
                btnSecond.setEnabled(edit && selected && !Boolean.FALSE.equals(rows.get(index).getBoolean("active")));
                btnThird.setEnabled(edit && selected);
                btnFourth.setEnabled(has(Permission.INVENTORY_VIEW));
            }
            case "RECIPES" -> {
                btnFirst.setEnabled(edit && selected);
                btnSecond.setEnabled(edit && selected);
                btnThird.setEnabled(edit);
                btnFourth.setEnabled(false);
            }
            default -> {
                btnFirst.setEnabled(edit && selected);
                btnSecond.setEnabled(false);
                btnThird.setEnabled(false);
                btnFourth.setEnabled(false);
            }
        }
    }

    private interface Action {
        void run() throws Exception;
    }

    private void run(Action action) {
        try {
            action.run();
        } catch (CancellationException ex) {
            lblStatus.setText("Operación cancelada.");
        } catch (Exception ex) {
            lblStatus.setText("No se completó la operación.");
            JOptionPane.showMessageDialog(this, UiMessages.error(ex), "SaborCodeV1.4.0", JOptionPane.ERROR_MESSAGE);
        }
    }

    private List<Document> fetch() throws IOException {
        return controller.fetch();
    }

    private void reload() throws IOException {
        render(fetch());
    }

    private void refreshAsync() {
        if (loading || !isDisplayable()) {
            return;
        }
        loading = true;
        new SwingWorker<List<Document>, Void>() {
            protected List<Document> doInBackground() throws Exception {
                return fetch();
            }
            protected void done() {
                try {
                    if (isDisplayable()) {
                        render(get());
                    }
                } catch (Exception ex) {
                    lblStatus.setText("No se pudo actualizar. Revise la sesión o conexión.");
                } finally {
                    loading = false;
                }
            }
        }.execute();
    }

    private String state(String value) {
        if (value == null) {
            return "";
        }
        return switch (value) {
            case WorkflowStates.PENDING -> "Pendiente";
            case WorkflowStates.PREPARING -> "En preparación";
            case WorkflowStates.READY -> "Listo";
            case WorkflowStates.DELIVERED -> "Entregado";
            case WorkflowStates.CANCELLED -> "Cancelado";
            case WorkflowStates.ATTENDING -> "En atención";
            case WorkflowStates.DONE -> "Atendida";
            default -> value;
        };
    }

    private String fmt(Object value) {
        return InventoryService.format(QuantityUtil.scaled(value));
    }

    private String brief(String s) {
        return s == null ? "" : s.replace('\n', ' ').trim();
    }

    private void render(List<Document> data) {
        allRows = data;
        applyFilter();
    }

    private void renderFiltered(List<Document> data) {
        Object old = tblData.getSelectedRow() >= 0 && tblData.getSelectedRow()<rows.size() ? rows.get(tblData.getSelectedRow()).get("_id"):null;
        rows = data;
        String[] columns = catalogMode() ? (mode.equals(StorageKeys.TABLES) ? new String[] {
            "Número de mesa", "Capacidad", "Estado"
        }
        :CatalogService.priced(mode) ? (mode.equals(StorageKeys.DISHES) ? new String[] {
            "ID", "Nombre", "Precio ($)", "Descripción", "Estado"
        }
        :new String[] {
            "ID", "Nombre", "Precio ($)", "Estado"
        }):new String[] {
            "ID", "Nombre", "Estado"
        }):switch (mode) {
            case "KITCHEN" -> new String[] {
                "Orden", "Mesa", "Productos / personalización", "Estado", "Fecha (EC)"
            };
            case "CALLS" -> new String[] {
                "Mesa", "Motivo", "Estado", "Atendió", "Fecha (EC)"
            };
            case "RECIPES" -> new String[] {
                "Producto", "Código", "Componentes", "Estado"
            };
            case "MOVEMENTS" -> new String[] {
                "Ingrediente", "Movimiento", "Cantidad", "Antes", "Después", "Orden", "Usuario", "Fecha"
            };
            default -> new String[] {
                "ID", "Ingrediente", "Unidad", "Disponible", "Mínimo", "Estado"
            };
        };
        DefaultTableModel model = new DefaultTableModel(columns, 0) {
            public boolean isCellEditable(int r, int c) {
                return false;
            }
        };
        int selected = -1, i = 0;
        int pending = 0;
        for (Document d : rows) {
            Object[] row = catalogMode() ? catalogRow(d):switch (mode) {
                case "KITCHEN" -> new Object[] {
                    String.format("%04d", d.getInteger("_id")), d.get("tableNumber"), brief(d.getString("description")), state(d.getString("state")), date(d.get("createdAt"))
                };
                case "CALLS" -> new Object[] {
                    d.get("tableNumber"), callReason(d.getString("reason")), state(d.getString("state")), value(d.get("actor"), "Sin asignar"), date(d.get("createdAt"))
                };
                case "RECIPES" -> new Object[] {
                    d.get("name"), recipeCode(d.getString("_id")), d.getList("components", Document.class).size(), Boolean.FALSE.equals(d.getBoolean("active")) ? "Desactivada" : Boolean.TRUE.equals(d.getBoolean("needsReview")) ? "Revisar" : "Activa"
                };
                case "MOVEMENTS" -> new Object[] {
                    d.get("ingredient"), d.get("type"), fmt(d.get("quantity")), fmt(d.get("before")), fmt(d.get("after")), d.get("ticket"), d.get("actor"), date(d.get("date"))
                };
                default -> new Object[] {
                    d.get("_id"), d.get("name"), d.get("unit"), fmt(d.get("stock")), fmt(d.get("minimum")), Boolean.FALSE.equals(d.getBoolean("active")) ? "Desactivado" : InventoryService.stock(d) == 0 ? "AGOTADO" : InventoryService.stock(d) <= QuantityUtil.scaled(d.get("minimum")) ? "STOCK BAJO" : "Disponible"
                };
            };
            model.addRow(row);
            if (Objects.equals(old, d.get("_id"))) {
                selected = i;
            }
            if (WorkflowStates.PENDING.equals(d.getString("state"))) {
                pending++;
            }
            i++;
        }
        tblData.setModel(model);
        if (selected >= 0) {
            tblData.setRowSelectionInterval(selected, selected);
        }
        if (mode.equals("KITCHEN")) {
            tblData.getColumnModel().getColumn(2).setPreferredWidth(460);
        }
        updateButtons();
        lblStatus.setText(rows.size() + " registros" + ((mode.equals("KITCHEN") || mode.equals("CALLS")) ? " | Pendientes: " + pending + " | Actualización automática cada 5 s" : ""));
    }

    private Document selected() {
        int i = tblData.getSelectedRow();
        if (i<0 || i >= rows.size()) {
            throw new IllegalArgumentException("Seleccione un registro.");
        }
        return rows.get(i);
    }

    private String input(String title, String initial) {
        String s = (String) JOptionPane.showInputDialog(this, title, "SaborCodeV1.4.0", JOptionPane.PLAIN_MESSAGE, null, null, initial);
        if (s == null) {
            throw new CancellationException();
        }
        return s.trim();
    }

    private static String value(Object v, String fallback) {
        return v == null || v.toString().isBlank() ? fallback : v.toString();
    }

    private static String date(Object v) {
        return DateUtil.format(v);
    }

    private static String callReason(String reason) {
        return "Consultar disponibilidad".equals(reason) ? "Consultar sobre el menú" : value(reason, "Sin motivo");
    }

    private static String recipeCode(String id) {
        if (id == null) {
            return "";
        }
        String[] p = id.split(":", 2);
        if (p.length != 2) {
            return id;
        }
        return switch (p[0]) {
            case StorageKeys.DETAILS -> "Plato";
            case StorageKeys.DRINKS -> "Bebida";
            case StorageKeys.EXTRA_PORTIONS -> "Porción extra";
            case StorageKeys.SIDES -> "Acompañamiento";
            default -> "Producto";
        }
         + " #" + p[1];
    }

    private String activeLabel(Document d) {
        return Boolean.FALSE.equals(d.getBoolean("active")) ? "Desactivado" : "Activo";
    }

    private Object[] catalogRow(Document d) {
        String active = activeLabel(d);
        if (mode.equals(StorageKeys.TABLES)) {
            return new Object[] {
                d.get("_id"), d.get("capacity"), active
            };
        }
        if (mode.equals(StorageKeys.DISHES)) {
            return new Object[] {
                d.get("_id"), d.get("name"), d.get("price"), d.get("description"), active
            };
        }
        if (CatalogService.priced(mode)) {
            return new Object[] {
                d.get("_id"), d.get("name"), d.get("price"), active
            };
        }
        return new Object[] {
            d.get("_id"), d.get("name"), active
        };
    }

    private String detailText(Document d) {
        if (catalogMode()) {
            return(mode.equals(StorageKeys.TABLES) ? "Mesa: " + d.get("_id") + "\nCapacidad: " + d.get("capacity"):"Nombre: " + value(d.get("name"), "Sin nombre") + "\nID: " + d.get("_id") + (CatalogService.priced(mode) ? "\nPrecio: $" + String.format(Locale.US, "%.2f",((Number) d.get("price")).doubleValue()):"") + (mode.equals(StorageKeys.DISHES) ? "\nDescripción: " + value(d.get("description"), "Sin descripción"):"")) + "\nEstado: " + activeLabel(d);
        }
        return switch (mode) {
            case "KITCHEN" -> "Orden: " + String.format("%04d", d.getInteger("_id")) + "\nMesa: " + d.get("tableNumber") + "\nEstado: " + state(d.getString("state")) + "\nRegistrado por: " + value(d.get("actor"), "Sin registro") + "\nFecha: " + date(d.get("createdAt")) + "\n\nProductos y personalización:\n" + value(d.get("description"), "Sin descripción");
            case "CALLS" -> "Mesa: " + d.get("tableNumber") + "\nMotivo: " + callReason(d.getString("reason")) + "\nEstado: " + state(d.getString("state")) + "\nMesero: " + value(d.get("actor"), "Sin asignar") + "\nSolicitud: " + date(d.get("createdAt")) + "\nÚltima atención: " + date(d.get("updatedAt"));
            case "MOVEMENTS" -> "Ingrediente: " + d.get("ingredient") + "\nMovimiento: " + d.get("type") + "\nCantidad: " + fmt(d.get("quantity")) + "\nAntes: " + fmt(d.get("before")) + "\nDespués: " + fmt(d.get("after")) + "\nOrden: " + value(d.get("ticket"), "No aplica") + "\nUsuario: " + value(d.get("actor"), "Sin registro") + "\nFecha: " + date(d.get("date"));
            default -> "Ingrediente: " + value(d.get("name"), "Sin nombre") + "\nDisponible: " + fmt(d.get("stock")) + " " + d.get("unit") + "\nMínimo: " + fmt(d.get("minimum")) + "\nEstado: " + activeLabel(d);
        };
    }

    private boolean confirmDelete(Document d) {
        return JOptionPane.showConfirmDialog(this, "¿Eliminar definitivamente " + value(d.get("name"), String.valueOf(d.get("_id"))) + "?", "Confirmar eliminación", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE) == JOptionPane.YES_OPTION;
    }

    private void productForm(Document d) throws IOException {
        boolean create = d == null;
        JTextField id = new JTextField(create ? "" : String.valueOf(d.get("_id")), 12), name = new JTextField(create ? "" : value(d.get("name"), ""), 20), price = new JTextField(create ? "" : value(d.get("price"), "0.00"), 12), capacity = new JTextField(create ? "4" : value(d.get("capacity"), "4"), 12);
        JTextArea desc = new JTextArea(create ? "" : value(d.get("description"), ""), 3, 25);
        desc.setLineWrap(true);
        desc.setWrapStyleWord(true);
        id.setEditable(false);
        if (create) {
            id.setText("Automático");
        }
        JPanel panel = new JPanel(new GridLayout(0, 2, 6, 6));
        panel.add(new JLabel(mode.equals(StorageKeys.TABLES) ? "Número de mesa:" : "ID:"));
        panel.add(id);
        if (mode.equals(StorageKeys.TABLES)) {
            panel.add(new JLabel("Capacidad:"));
            panel.add(capacity);
        } else {
            panel.add(new JLabel("Nombre:"));
            panel.add(name);
            if (CatalogService.priced(mode)) {
                panel.add(new JLabel("Precio ($):"));
                panel.add(price);
            }
            if (mode.equals(StorageKeys.DISHES)) {
                panel.add(new JLabel("Ingredientes separados por comas:"));
                panel.add(new JScrollPane(desc));
            }
        }
        if (JOptionPane.showConfirmDialog(this, panel, create ? "Crear registro" : "Editar registro", JOptionPane.OK_CANCEL_OPTION) != JOptionPane.OK_OPTION) {
            return;
        }
        CatalogProduct product = new CatalogProduct(create ? 0 : Integer.parseInt(id.getText().trim()), name.getText(), CatalogService.priced(mode) ? Money.parsePrice(price.getText()):0, desc.getText(), mode.equals(StorageKeys.TABLES) ? Integer.parseInt(capacity.getText().trim()):0);
        if (create) {
            controller.createProduct(product);
        } else {
            controller.updateProduct(product);
        }
    }

    private void ingredientForm(Document d) throws IOException {
        JTextField name = new JTextField(d == null ? "" : d.getString("name"), 20), minimum = new JTextField(d == null ? "1" : fmt(d.get("minimum")), 12);
        JComboBox<String> unit = new JComboBox<>(new String[] {
            "unidad", "porción", "g", "kg", "ml", "L"
        });
        if (d != null) {
            String u = d.getString("unit");
            if (((DefaultComboBoxModel<String>) unit.getModel()).getIndexOf(u)<0) {
                unit.addItem(u);
            }
            unit.setSelectedItem(u);
        } else {
            unit.setSelectedItem("unidad");
        }
        JPanel panel = new JPanel(new GridLayout(0, 2, 6, 6));
        panel.add(new JLabel("Nombre:"));
        panel.add(name);
        panel.add(new JLabel("Unidad de medida:"));
        panel.add(unit);
        panel.add(new JLabel("Stock mínimo:"));
        panel.add(minimum);
        if (JOptionPane.showConfirmDialog(this, panel, d == null ? "Registrar ingrediente" : "Editar ingrediente", JOptionPane.OK_CANCEL_OPTION) != JOptionPane.OK_OPTION) {
            return;
        }
        String u = (String) unit.getSelectedItem();
        long n = InventoryService.amount(minimum.getText());
        if (d == null) {
            controller.createIngredient(name.getText(), u, n);
        } else {
            controller.editIngredient(d.getString("_id"), name.getText(), u, n);
        }
    }

    private void detail(Document d) {
        JTextArea area = new JTextArea(detailText(d), 12, 46);
        area.setEditable(false);
        area.setLineWrap(true);
        area.setWrapStyleWord(true);
        area.setCaretPosition(0);
        JOptionPane.showMessageDialog(this, new JScrollPane(area), "Detalle", JOptionPane.PLAIN_MESSAGE);
    }

    private void recipe(boolean edit, boolean create) throws IOException {
        List<Document> products = edit ? controller.recipeProducts():List.of();
        Document d = create ? RecipeEditor.chooseProduct(this, products, allRows):selected();
        if (d == null) {
            return;
        }
        List<Document> ingredients = controller.ingredients();
        Document product = products.stream().filter(p -> Objects.equals(p.get("_id"), d.get("_id"))).findFirst().orElse(d);
        List<Document> components = RecipeEditor.show(this, d, product, ingredients, edit);
        if (edit && components != null) {
            controller.saveRecipe(d.getString("_id"), components, create);
        }
    }

    private void alerts() throws IOException {
        List<Document> items = controller.ingredients().stream().filter(d -> !Boolean.FALSE.equals(d.getBoolean("active"))).toList();
        List<Document> warnings = items.stream().filter(d -> InventoryService.stock(d) <= QuantityUtil.scaled(d.get("minimum"))).sorted(Comparator.comparingLong(InventoryService::stock)).toList();
        long empty = warnings.stream().filter(d -> InventoryService.stock(d) == 0).count();
        DefaultTableModel model = new DefaultTableModel(new String[] {
            "Ingrediente", "Disponible", "Mínimo", "Unidad", "Estado"
        }, 0) {
            public boolean isCellEditable(int r, int c) {
                return false;
            }
        };
        for (Document d : warnings) {
            model.addRow(new Object[] {
                d.get("name"), fmt(d.get("stock")), fmt(d.get("minimum")), d.get("unit"), InventoryService.stock(d) == 0 ? "Agotado" : "Stock bajo"
            });
        }
        JTable table = new JTable(model);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.setFillsViewportHeight(true);
        table.getColumnModel().getColumn(4).setCellRenderer(new DefaultTableCellRenderer() {
            @Override public Component getTableCellRendererComponent(JTable t, Object v, boolean sel, boolean focus, int row, int col) {
                super.getTableCellRendererComponent(t, v, sel, focus, row, col);
                if (!sel) {
                    setForeground("Agotado".equals(v) ? new Color(165, 30, 30):new Color(145, 85, 0));
                }
                return this;
            }
        });
        JScrollPane pane = new JScrollPane(table);
        pane.setPreferredSize(new Dimension(640, 270));
        JDialog dialog = new JDialog(this, "Alertas de inventario", true);
        JPanel panel = new JPanel(new BorderLayout(8, 8));
        panel.setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));
        panel.add(new JLabel("Agotados: " + empty + "  |  Stock bajo: " + (warnings.size()-empty) + "  |  Disponibles: " + (items.size()-warnings.size())), BorderLayout.NORTH);
        panel.add(pane, BorderLayout.CENTER);
        JButton restock = new JButton("Reabastecer"), close = new JButton("Cerrar");
        restock.setEnabled(false);
        table.getSelectionModel().addListSelectionListener(e -> restock.setEnabled(has(Permission.INVENTORY_EDIT) && table.getSelectedRow() >= 0));
        restock.addActionListener(e -> {
            int row = table.getSelectedRow();
            if (row<0 || !has(Permission.INVENTORY_EDIT)) {
                return;
            }
            try {
                Document d = warnings.get(row);
                controller.restock(d.getString("_id"), InventoryService.amount(input("Cantidad a ingresar (" + d.getString("unit") + ")", "1")));
                dialog.dispose();
                reload();
            } catch (CancellationException ignored) {
            } catch (Exception ex) {
                JOptionPane.showMessageDialog(dialog, UiMessages.error(ex), "No se pudo reabastecer", JOptionPane.ERROR_MESSAGE);
            }
        });
        close.addActionListener(e -> dialog.dispose());
        JPanel buttons = new JPanel();
        buttons.add(restock);
        buttons.add(close);
        panel.add(buttons, BorderLayout.SOUTH);
        dialog.setContentPane(panel);
        dialog.pack();
        dialog.setLocationRelativeTo(this);
        dialog.setVisible(true);
    }

    private void action(int i) throws IOException {
        if (catalogMode()) {
            if (i == 0 || i == 1) {
                productForm(i == 0 ? null : selected());
            } else if (i == 2) {
                Document d = selected();
                if (confirmDelete(d)) {
                    controller.deleteProduct(d.getInteger("_id"));
                }
            } else {
                detail(selected());
            }
            reload();
            return;
        }
        switch (mode) {
            case "KITCHEN" -> {
                Document d = selected();
                if (i == 3) {
                    detail(d);
                } else {
                    controller.advanceOrder(d.getInteger("_id"), switch (i) {
                        case 0 -> WorkflowStates.PENDING;
                        case 1 -> WorkflowStates.PREPARING;
                        default -> WorkflowStates.READY;
                    });
                }
            }
            case "CALLS" -> {
                Document d = selected();
                if (i == 2) {
                    detail(d);
                } else {
                    controller.advanceCall(d.getString("_id"), i == 0 ? WorkflowStates.PENDING : WorkflowStates.ATTENDING);
                }
            }
            case "INVENTORY" -> {
                switch (i) {
                    case 0 -> ingredientForm(null);
                    case 1 -> {
                        Document d = selected();
                        controller.restock(d.getString("_id"), InventoryService.amount(input("Cantidad a ingresar (" + d.getString("unit") + ")", "1")));
                    }
                    case 2 -> ingredientForm(selected());
                    case 3 -> alerts();
                }
            }
            case "RECIPES" -> recipe(i != 1, i == 2);
            default -> detail(selected());
        }
        reload();
    }
    @SuppressWarnings("unchecked")

    private void initComponents() {//GEN-BEGIN:initComponents
        lblTitle=new javax.swing.JLabel();scrollData=new javax.swing.JScrollPane();tblData=new javax.swing.JTable();lblStatus=new javax.swing.JLabel();
        btnRefresh=new javax.swing.JButton();btnFirst=new javax.swing.JButton();btnSecond=new javax.swing.JButton();btnThird=new javax.swing.JButton();btnFourth=new javax.swing.JButton();
        setDefaultCloseOperation(javax.swing.WindowConstants.DISPOSE_ON_CLOSE);setTitle("SaborCodeV1.4.0 - Operaciones");
        lblTitle.setFont(new java.awt.Font("SansSerif",1,24));lblTitle.setText("Operaciones");lblStatus.setText("Listo");scrollData.setViewportView(tblData);
        btnRefresh.setText("Actualizar");btnFirst.setText("Acción 1");btnSecond.setText("Acción 2");btnThird.setText("Acción 3");btnFourth.setText("Acción 4");
        btnRefresh.addActionListener(e->btnRefreshActionPerformed(e));btnFirst.addActionListener(e->btnFirstActionPerformed(e));btnSecond.addActionListener(e->btnSecondActionPerformed(e));btnThird.addActionListener(e->btnThirdActionPerformed(e));btnFourth.addActionListener(e->btnFourthActionPerformed(e));
        javax.swing.GroupLayout layout=new javax.swing.GroupLayout(getContentPane());getContentPane().setLayout(layout);
        layout.setHorizontalGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING).addGroup(layout.createSequentialGroup().addGap(16).addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING).addComponent(lblTitle,javax.swing.GroupLayout.DEFAULT_SIZE,820,Short.MAX_VALUE).addComponent(scrollData,javax.swing.GroupLayout.DEFAULT_SIZE,820,Short.MAX_VALUE).addComponent(lblStatus,javax.swing.GroupLayout.DEFAULT_SIZE,820,Short.MAX_VALUE).addGroup(layout.createSequentialGroup().addComponent(btnRefresh).addGap(8).addComponent(btnFirst).addGap(8).addComponent(btnSecond).addGap(8).addComponent(btnThird).addGap(8).addComponent(btnFourth))).addGap(16)));
        layout.setVerticalGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING).addGroup(layout.createSequentialGroup().addGap(16).addComponent(lblTitle,36,36,36).addGap(12).addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE).addComponent(btnRefresh).addComponent(btnFirst).addComponent(btnSecond).addComponent(btnThird).addComponent(btnFourth)).addGap(12).addComponent(scrollData,javax.swing.GroupLayout.DEFAULT_SIZE,350,Short.MAX_VALUE).addGap(8).addComponent(lblStatus,24,24,24).addGap(16)));
        pack();
    }//GEN-END:initComponents
    private void btnRefreshActionPerformed(ActionEvent evt) {//GEN-FIRST:event_btnRefreshActionPerformed
        run(() -> reload());
    }//GEN-LAST:event_btnRefreshActionPerformed
    private void btnFirstActionPerformed(ActionEvent evt) {//GEN-FIRST:event_btnFirstActionPerformed
        run(() -> action(0));
    }//GEN-LAST:event_btnFirstActionPerformed
    private void btnSecondActionPerformed(ActionEvent evt) {//GEN-FIRST:event_btnSecondActionPerformed
        run(() -> action(1));
    }//GEN-LAST:event_btnSecondActionPerformed
    private void btnThirdActionPerformed(ActionEvent evt) {//GEN-FIRST:event_btnThirdActionPerformed
        run(() -> action(2));
    }//GEN-LAST:event_btnThirdActionPerformed
    private void btnFourthActionPerformed(ActionEvent evt) {//GEN-FIRST:event_btnFourthActionPerformed
        run(() -> action(3));
    }//GEN-LAST:event_btnFourthActionPerformed
    //GEN-BEGIN:variables
    private javax.swing.JLabel lblTitle;
    private javax.swing.JLabel lblStatus;
    private javax.swing.JScrollPane scrollData;
    private javax.swing.JTable tblData;
    private javax.swing.JButton btnRefresh;
    private javax.swing.JButton btnFirst;
    private javax.swing.JButton btnSecond;
    private javax.swing.JButton btnThird;
    private javax.swing.JButton btnFourth;
    //GEN-END:variables
}
