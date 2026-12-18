package ec.edu.espe.saborcode.view;

import ec.edu.espe.saborcode.controller.MenuController;
import ec.edu.espe.saborcode.controller.OrderController;
import ec.edu.espe.saborcode.dao.RestaurantDAO;
import ec.edu.espe.saborcode.model.ChickenPiece;
import ec.edu.espe.saborcode.model.Dish;
import ec.edu.espe.saborcode.model.Drink;
import ec.edu.espe.saborcode.model.ExtraPortion;
import ec.edu.espe.saborcode.model.Manager;
import ec.edu.espe.saborcode.model.Order;
import ec.edu.espe.saborcode.model.OrderDetail;
import ec.edu.espe.saborcode.model.Permission;
import ec.edu.espe.saborcode.model.ReportData;
import ec.edu.espe.saborcode.model.Side;
import ec.edu.espe.saborcode.model.StorageKeys;
import ec.edu.espe.saborcode.model.Table;
import ec.edu.espe.saborcode.model.Tip;
import ec.edu.espe.saborcode.model.WorkflowStates;
import ec.edu.espe.saborcode.service.AuthorizationService;
import ec.edu.espe.saborcode.service.InventoryService;
import ec.edu.espe.saborcode.service.OrderService;
import ec.edu.espe.saborcode.service.ReportService;
import ec.edu.espe.saborcode.util.DateUtil;
import ec.edu.espe.saborcode.util.UiMessages;
import java.awt.AWTEvent;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.GridLayout;
import java.awt.Toolkit;
import java.awt.Window;
import java.awt.event.AWTEventListener;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.WindowEvent;
import java.io.IOException;
import java.text.ParseException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.CancellationException;
import java.util.function.Function;
import java.util.function.Predicate;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JMenu;
import javax.swing.JMenuItem;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JSpinner;
import javax.swing.KeyStroke;
import javax.swing.SpinnerNumberModel;
import javax.swing.SwingConstants;
import javax.swing.SwingWorker;
import javax.swing.Timer;
import org.bson.Document;

/**
 * SaborCodeV1.4.0
 * @author Anghelo Suntaxi, Daniel Sangoquiza, Denis Paucar, Codex, @ESPE
 */
public class FrmMain extends JFrame {
    private final OrderService orderService = new OrderService();
    private final InventoryService inventoryService = new InventoryService();
    private final ReportService reportService = new ReportService();

    private final String username;
    private final Manager.Session session;
    private final OrderController orderController;
    private FrmUsers usersForm;
    private FrmReports reportsForm;
    private final Map<String, FrmOperations> openOperations = new LinkedHashMap<>();
    private Timer inactivityTimer;
    private AWTEventListener activityListener;
    private final List<FrmOperations> operationForms = new ArrayList<>();
    private FrmDrink drinksForm;

    public FrmMain() {
        this((Manager.Session) null);
    }

    public FrmMain(Manager.Session session) {
        this.session = session;
        this.orderController = new OrderController(session);
        this.username = session == null ? "Sin sesión" : session.getUsername();
        initComponents();
        JMenuItem codeItem = new JMenuItem("Consultar código de mesa");
        codeItem.setEnabled(allowed(Permission.TABLE_MANAGE));
        codeItem.addActionListener(e -> runAction(Permission.TABLE_MANAGE, this::tableCode));
        mnuTables.add(codeItem);
        lblSession.setText("Sesión: "  +  username  + (session == null ? "" : " | "  +  session.getRole())  +  " | MongoDB Atlas");
        applyPermissions();
        configureShortcuts();
        monitorInactivity();
        if (session != null && session.getCustomerOrder() != null) {
            installDinerActions();
        }
        setLocationRelativeTo(null);
        setMinimumSize(new Dimension(660, 440));
        if (session != null) {
            boolean showTables = allowed(Permission.TABLE_VIEW);
            lblStatus.setText("Cargando datos...");
            menuBar.setVisible(false);
            new SwingWorker<Object, Void>() {
                protected Object doInBackground() throws Exception {
                    return showTables ? orderController.tables() : catalog();
                }
                protected void done() {
                    if (!isDisplayable()) {
                        return;
                    }
                    menuBar.setVisible(true);
                    try {
                        Object data = get();
                        if (data instanceof MenuController menu) {
                            renderCatalog(menu);
                        }
                        else if (data instanceof List<?> tables) {
                            renderTables(tables.stream().map(Table.class::cast).toList());
                        }
                    } catch (Exception ex) {
                        lblStatus.setText("No se pudieron cargar los datos. Intente desde el menú.");
                    }
                }
            }.execute();
        }
    }

    private void installDinerActions() {
        Container old = getContentPane();
        JPanel panel = new JPanel(new BorderLayout());
        JPanel buttons = new JPanel(new GridLayout(1, 5, 5, 5));
        String[] labels = {
            "Ver menú", "Realizar pedido", "Mi cuenta", "Solicitar cuenta", "Llamar al mesero"
        };
        ActionListener[] actions = {
            e -> itmCatalog.doClick(), e -> itmAddDish.doClick(), e -> itmViewOrder.doClick(), e -> runAction(Permission.CALL_CREATE,() -> {
                Order o = chooseOrder("Solicitar cuenta", true);
                orderController.call(o.getId(), "Solicitar cuenta");
                display("Atención", "Solicitud de cuenta enviada.");
            }), e -> itmCall.doClick()
        };
        for (int i = 0; i<labels.length; i++) {
            JButton b = new JButton(labels[i]);
            b.addActionListener(actions[i]);
            buttons.add(b);
        }
        buttons.setBorder(BorderFactory.createEmptyBorder(10, 12, 0, 12));
        setContentPane(panel);
        panel.add(buttons, BorderLayout.NORTH);
        panel.add(old, BorderLayout.CENTER);
        pack();
    }

    private boolean allowed(Permission p) {
        return AuthorizationService.has(session, p);
    }

    private void applyPermissions() {
        itmTables.setEnabled(allowed(Permission.TABLE_VIEW));
        itmOpenTable.setEnabled(allowed(Permission.TABLE_MANAGE));
        itmCatalog.setEnabled(allowed(Permission.MENU));
        itmAddDish.setEnabled(allowed(Permission.ORDER_ADD));
        itmViewOrder.setEnabled(allowed(Permission.ORDER_VIEW));
        itmRemove.setEnabled(allowed(Permission.ORDER_CANCEL));
        itmPay.setEnabled(allowed(Permission.PAY));
        itmKitchenOrders.setEnabled(allowed(Permission.KITCHEN_VIEW));
        itmRelease.setEnabled(allowed(Permission.TABLE_MANAGE));
        itmDrinks.setEnabled(allowed(Permission.PRODUCTS));
        itmDishes.setEnabled(allowed(Permission.PRODUCTS));
        itmPieces.setEnabled(allowed(Permission.PRODUCTS));
        itmExtras.setEnabled(allowed(Permission.PRODUCTS));
        itmSides.setEnabled(allowed(Permission.PRODUCTS));
        itmTableCrud.setEnabled(allowed(Permission.TABLE_CATALOG));

        itmUsers.setEnabled(allowed(Permission.USERS));
        itmSales.setEnabled(allowed(Permission.SALES));
        itmReport.setEnabled(allowed(Permission.INVENTORY_VIEW));
        itmEndDay.setEnabled(allowed(Permission.SALES));
        itmMyCalls.setEnabled(allowed(Permission.CALL_CREATE));
        itmInventory.setEnabled(allowed(Permission.INVENTORY_VIEW));
        itmRecipes.setEnabled(allowed(Permission.INVENTORY_EDIT));
        itmInventorySetup.setEnabled(allowed(Permission.INVENTORY_EDIT));
        itmMovements.setEnabled(allowed(Permission.INVENTORY_EDIT));
        itmCall.setEnabled(allowed(Permission.CALL_CREATE));
        itmAttend.setEnabled(allowed(Permission.CALL_ATTEND));
        itmSystemInfo.setEnabled(allowed(Permission.SYSTEM));
        for (JMenu menu : List.of(mnuTables, mnuOrders, mnuKitchen, mnuInventory, mnuAttention, mnuAdmin, mnuProducts)) {
            boolean enabled = false;
            for (int i = 0; i<menu.getItemCount(); i++) {
                if (menu.getItem(i) != null) {
                    menu.getItem(i).setVisible(menu.getItem(i).isEnabled());
                    if (menu.getItem(i).isEnabled()) {
                        enabled = true;
                    }
                }
            }
            menu.setEnabled(enabled);
            menu.setVisible(enabled);
        }
    }

    private void configureShortcuts() {
        Set<Integer> used = new HashSet<>();
        for (int i = 0; i < menuBar.getMenuCount(); i++) {
            JMenu menu = menuBar.getMenu(i);
            for (char c : menu.getText().toUpperCase(Locale.ROOT).toCharArray()) {
                if (Character.isLetter(c) && used.add((int)c)) {
                    menu.setMnemonic(c);
                    break;
                }
            }
            for (int j = 0; j < menu.getItemCount(); j++) {
                JMenuItem item = menu.getItem(j);
                if (item == null) {
                    continue;
                }
                Set<Character> assigned = new HashSet<>();
                for (int k = 0; k < j; k++) if (menu.getItem(k) != null) {
                    assigned.add((char)menu.getItem(k).getMnemonic());
                }
                for (char c : item.getText().toUpperCase(Locale.ROOT).toCharArray()) {
                    if (Character.isLetter(c) && !assigned.contains(c)) { item.setMnemonic(c);
                        break; }
                }
            }
        }
        itmLogout.setAccelerator(KeyStroke.getKeyStroke("control L"));
        itmCatalog.setAccelerator(KeyStroke.getKeyStroke("control M"));
        itmAddDish.setAccelerator(KeyStroke.getKeyStroke("control N"));
        itmReport.setAccelerator(KeyStroke.getKeyStroke("control R"));
        itmTables.setAccelerator(KeyStroke.getKeyStroke("control T"));
    }

    private void monitorInactivity() {
        if (session == null || session.getCustomerOrder() != null) {
            return;
        }
        activityListener = event -> session.touchActivity();
        Toolkit.getDefaultToolkit().addAWTEventListener(activityListener,
            AWTEvent.KEY_EVENT_MASK | AWTEvent.MOUSE_EVENT_MASK | AWTEvent.MOUSE_WHEEL_EVENT_MASK);
        inactivityTimer = new Timer(15000, event -> {
            if (session.expired()) {
                closeWindows();
                new FrmLogin().setVisible(true);
                JOptionPane.showMessageDialog(null, "Sesión cerrada por inactividad.");
            }
        });
        inactivityTimer.start();
    }



    private void showOperations(String mode) throws IOException {
        FrmOperations form = openOperations.get(mode);
        if (form != null && form.isDisplayable()) { form.toFront();
            return; }
        operationForms.removeIf(f -> !f.isDisplayable());
        form = new FrmOperations(session, mode);
        openOperations.put(mode, form);
        operationForms.add(form);
        form.setLocationRelativeTo(this);
        form.setVisible(true);
    }

    private void setupInventory() throws IOException {
        if (confirm("¿Crear recetas sugeridas pendientes de revisión y existencias iniciales de cero? No sobrescribe datos existentes.")) {
            inventoryService.setup(session);
            display("Inventario configurado", "Guarde las recetas pendientes desde Gestionar recetas y reabastezca las existencias antes de registrar pedidos.");
        }
    }

    private void tableCode() throws IOException {
        Order order = chooseOrder("Código de mesa", true);
        TableCodeDialog.show(this, order.getTableNumber(), orderController.tableCode(order.getId()));
    }

    private void callWaiter() throws IOException {
        Order order = chooseOrder("Solicitar atención", true);
        String reason = choose("Llamar al mesero", "Motivo:", List.of("Tomar pedido", "Solicitar cuenta", "Consultar sobre el menú", "Solicitar servicio adicional", "Otra solicitud"), x -> x);
        orderController.call(order.getId(), reason);
        display("Atención", "Solicitud enviada a los meseros de la mesa " + order.getTableNumber());
    }

    private void myCalls() throws IOException {
        StringBuilder b = new StringBuilder();
        for (Document d : orderController.calls()) {
            String reason = d.getString("reason");
            String state = switch (Objects.toString(d.getString("state"), "")) {
                case WorkflowStates.PENDING -> "Pendiente";
                case WorkflowStates.ATTENDING -> "En atención";
                case WorkflowStates.DONE -> "Atendida";
                default -> "Sin estado";
            };
            b.append("Consultar disponibilidad".equals(reason) ? "Consultar sobre el menú" : reason).append(" | ").append(state).append(" | ").append(DateUtil.format(d.get("createdAt"))).append("\n");
        }
        display("Mis solicitudes", b.isEmpty() ? "No tiene solicitudes registradas." : b.toString());
    }

    private void systemInfo() throws IOException {
        display("Diagnóstico", "Versión: SaborCodeV1.4.0\nBase: SaborCode\nJava: " + System.getProperty("java.version") + "\nSesión: " + session.getRole());
    }

    private void runAction(Permission permission, UiAction action) {
        try {
            AuthorizationService.require(session, permission);
            action.run();
        } catch (CancellationException ex) {
            lblStatus.setText("Operación cancelada.");
        } catch (Exception ex) {
            applyPermissions();
            lblStatus.setText("No se pudo completar la operación.");
            JOptionPane.showMessageDialog(this, UiMessages.error(ex), "SaborCodeV1.4.0", JOptionPane.ERROR_MESSAGE);
        }
    }

    private MenuController catalog() throws IOException {
        return SaborCode.loadMenu();
    }

    private String money(double value) {
        return String.format(Locale.US, "$%.2f", value);
    }

    private void display(String title, String content) {
        lblSection.setText(title);
        scrollContent.setViewportView(txtContent);
        txtContent.setText(content);
        txtContent.setCaretPosition(0);
        lblStatus.setText("Datos consultados en MongoDB.");
    }

    private void refreshTables() throws IOException {
        renderTables(orderController.tables());
    }

    private void renderTables(List<Table> tables) {
        long free = tables.stream().filter(table -> table.getCurrentOrder() == null).count();
        lblSection.setText("Estado del restaurante — "  +  free  +  " libres / "
                 +  (tables.size() - free)  +  " ocupadas");
        JPanel grid = new JPanel(new GridLayout(0, 3, 12, 12));
        grid.setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));
        for (Table table : tables) {
            grid.add(createTableTile(table));
        }
        scrollContent.setViewportView(grid);
        lblStatus.setText("Datos consultados en MongoDB.");
    }

    private JPanel createTableTile(Table table) {
        Order order = table.getCurrentOrder();
        JPanel tile = new JPanel(new GridLayout(0, 1, 4, 4));
        Color borderColor = order == null
                ? new Color(40, 135, 80) : new Color(170, 65, 50);
        tile.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(borderColor, 2),
                BorderFactory.createEmptyBorder(12, 12, 12, 12)));
        tile.add(new JLabel("Mesa "  +  table.getTableNumber(), SwingConstants.CENTER));
        tile.add(new JLabel("Capacidad: "  +  table.getCapacity(), SwingConstants.CENTER));
        String status = order == null ? "Disponible"
                : order.isPaid() ? "Pagada — liberar" : "Ocupada — "  +  money(order.calculateTotal());
        tile.add(new JLabel(status, SwingConstants.CENTER));
        return tile;
    }

    private int chooseIndex(String title, String prompt, List<String> labels) {
        if (labels.isEmpty()) {
            JOptionPane.showMessageDialog(this, "No hay registros disponibles para esta operación.");
            throw new CancellationException();
        }
        JComboBox<String> options = new JComboBox<>(labels.toArray(String[]::new));
        JPanel panel = new JPanel(new GridLayout(0, 1, 4, 4));
        panel.add(new JLabel(prompt));
        panel.add(options);
        if (JOptionPane.showConfirmDialog(this, panel, title, JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE) != JOptionPane.OK_OPTION) {
            throw new CancellationException();
        }
        return options.getSelectedIndex();
    }

    private <T> T choose(String title, String prompt, List<T> values, Function<T, String> label) {
        return values.get(chooseIndex(title, prompt, values.stream().map(label).toList()));
    }

    private Table chooseTable(String title, Predicate<Table> filter) throws IOException {
        List<Table> tables = orderController.tables().stream().filter(table -> session.getCustomerOrder() == null || (table.getCurrentOrder() != null && table.getCurrentOrder().getId() == session.getCustomerOrder())).filter(filter).toList();
        return choose(title, "Seleccione una mesa:", tables, Table::toString);
    }

    private Order chooseOrder(String title, boolean unpaid) throws IOException {
        if (session.getCustomerOrder() != null) {
            List<Table> own = orderController.tables();
            if (own.isEmpty() || own.getFirst().getCurrentOrder() == null || (unpaid && own.getFirst().getCurrentOrder().isPaid())) {
                throw new IOException("La cuenta de mesa no está abierta.");
            }
            return own.getFirst().getCurrentOrder();
        }
        Table t = chooseTable(title, table -> table.getCurrentOrder() != null && (!unpaid || !table.getCurrentOrder().isPaid()));
        AuthorizationService.requireOrder(session, t.getCurrentOrder().getId());
        return t.getCurrentOrder();
    }

    private int quantity(String title) {
        JSpinner amount = new JSpinner(new SpinnerNumberModel(1, 1, 100, 1));
        if (JOptionPane.showConfirmDialog(this, new Object[] {
            "Cantidad:", amount
        }, title, JOptionPane.OK_CANCEL_OPTION) != JOptionPane.OK_OPTION) {
            throw new CancellationException();
        }
        try {
            amount.commitEdit();
        } catch (ParseException ex) {
            throw new IllegalArgumentException("Cantidad inválida.");
        }
        return((Number) amount.getValue()).intValue();
    }

    private boolean confirm(String message) {
        return JOptionPane.showConfirmDialog(this, message, "Confirmar", JOptionPane.YES_NO_OPTION) == JOptionPane.YES_OPTION;
    }

    private void openTable() throws IOException {
        Table t = chooseTable("Abrir mesa", table -> table.getCurrentOrder() == null);
        if (confirm("Abrir mesa "  +  t.getTableNumber()  +  " para un nuevo pedido?")) {
            String code = orderController.open(t.getTableNumber());
            TableCodeDialog.show(this, t.getTableNumber(), code);
            refreshTables();
            lblStatus.setText("Mesa abierta. Use el menú Pedidos para agregar productos.");
        }
    }

    private void showCatalog() throws IOException {
        renderCatalog(catalog());
    }

    private void renderCatalog(MenuController c) {
        StringBuilder text = new StringBuilder("PLATOS\n");
        for (Dish d : c.getMenu()) {
            text.append(d).append("\n");
        }
        text.append("\nBEBIDAS\n");
        for (Drink d : c.getDrinksMenu()) {
            text.append(d.getId()).append(". ").append(d.getName()).append(" - ").append(money(d.getPrice())).append("\n");
        }
        text.append("\nPORCIONES EXTRAS\n");
        for (ExtraPortion e : c.getExtraPortionsMenu()) {
            text.append(e.getId()).append(". ").append(e.getName()).append(" - ").append(money(e.getPrice())).append("\n");
        }
        text.append("\nACOMPAÑAMIENTOS DE CORTESÍA\n");
        for (Side s : c.getSidesMenu()) {
            text.append(s.getName()).append("\n");
        }
        text.append("\nPRESAS DE POLLO\n");
        for (ChickenPiece p : c.getChickenPiecesMenu()) {
            text.append(p).append("\n");
        }
        display("Catálogo del restaurante", text.toString());
    }

    private void cart() throws IOException {
        Order account = chooseOrder("Realizar pedido", true);
        new CartDialog(this, orderController).show(account, catalog(), message -> display("Pedido enviado", message));
    }

    private void addDish() throws IOException {
        cart();
    }

    private String describeOrder(Order order) {
        StringBuilder text = new StringBuilder("Pedido #"  +  order.getId()  +  " | Mesa "  +  order.getTableNumber()  +  " | "  + (order.isPaid() ? "Pagado" : "Pendiente")  +  "\n\n");
        for (OrderDetail d : order.getDetails()) {
            text.append("Plato: ").append(d).append("\n");
        }
        for (ExtraPortion e : order.getExtraPortions()) {
            text.append("Extra: ").append(e).append("\n");
        }
        for (Drink d : order.getDrinks()) {
            text.append("Bebida: ").append(d).append("\n");
        }
        for (Side s : order.getSides()) {
            text.append("Acompañamiento: ").append(s).append("\n");
        }
        text.append("\nBase imponible: ").append(money(order.taxBaseDecimal().doubleValue()));
        text.append("\nIVA incluido (15 %): ").append(money(order.vatDecimal().doubleValue()));
        text.append("\nSubtotal con IVA: ").append(money(order.calculateSubtotal()));
        if (order.isPaid()) {
            text.append("\nPropina: ").append(money(order.tipDecimal().doubleValue()));
        }

        text.append("\nTOTAL: ").append(money(order.calculateTotal())).append("\n");
        return text.toString();
    }

    private void showOrder(Order order) {
        display("Pedido de mesa "  +  order.getTableNumber(), describeOrder(order));
    }

    private void viewOrder() throws IOException {
        showOrder(chooseOrder("Consultar pedido", false));
    }

    private void removeItem() throws IOException {
        Order order = chooseOrder("Eliminar artículo", true);
        List<String> labels = new ArrayList<>();
        for (OrderDetail d : order.getDetails()) {
            labels.add("Plato: "  +  d.getQuantity()  +  "x "  +  d.getDish().getName());
        }
        for (ExtraPortion e : order.getExtraPortions()) {
            labels.add("Extra: "  +  e.getQuantity()  +  "x "  +  e.getName());
        }
        for (Drink d : order.getDrinks()) {
            labels.add("Bebida: "  +  d.getQuantity()  +  "x "  +  d.getName());
        }
        for (Side s : order.getSides()) {
            labels.add("Acompañamiento: "  +  s.getQuantity()  +  "x "  +  s.getName());
        }
        int i = chooseIndex("Eliminar artículo", "Seleccione el artículo que desea retirar:", labels);
        if (confirm("Eliminar "  +  labels.get(i)  +  "?")) {
            int index = i;
            String kind = StorageKeys.DETAILS;
            if (index >= order.getDetails().size()) {
                index -= order.getDetails().size();
                kind = StorageKeys.EXTRA_PORTIONS;
                if (index >= order.getExtraPortions().size()) {
                    index -= order.getExtraPortions().size();
                    kind = StorageKeys.DRINKS;
                    if (index >= order.getDrinks().size()) {
                        index -= order.getDrinks().size();
                        kind = StorageKeys.SIDES;
                    }
                }
            }
            order.removeItem(kind, index);
            orderController.remove(order, kind, index);
            showOrder(order);
        }
    }

    private void payOrder() throws IOException {
        Order order = chooseOrder("Cobrar pedido", true);
        if (order.isEmpty()) {
            throw new IllegalArgumentException("No se puede cobrar un pedido vacío.");
        }
        JSpinner tip = new JSpinner(new SpinnerNumberModel(0, 0, 30, 1));
        JPanel payment = new JPanel(new GridLayout(0, 1));
        payment.add(new JLabel("Precio con IVA incluido: "  +  money(order.calculateSubtotal())));
        payment.add(new JLabel("Propina opcional (0–30 %):"));
        payment.add(tip);
        if (JOptionPane.showConfirmDialog(this, payment, "Cobrar pedido", JOptionPane.OK_CANCEL_OPTION) != JOptionPane.OK_OPTION) {
            return;
        }
        order.setTip(new Tip(((Number)tip.getValue()).doubleValue()));
        if (confirm("Registrar el pago de "  +  money(order.calculateTotal())  +  "?")) {
            orderController.pay(order);
            showOrder(order);
            lblStatus.setText("Pago registrado en MongoDB.");
        }
    }

    private void kitchenOrders() throws IOException {
        showOperations("KITCHEN");
    }

    private void releaseTable() throws IOException {
        Table t = chooseTable("Liberar mesa", table -> table.getCurrentOrder() != null);
        Order order = t.getCurrentOrder();
        boolean empty = order.isEmpty();
        if (!order.isPaid() && !empty) {
            throw new IllegalArgumentException("La mesa tiene una cuenta pendiente. Registre el pago antes de liberarla.");
        }
        if (confirm((empty && !order.isPaid() ? "Cancelar pedido vacío y liberar mesa " : "Liberar mesa ")  +  t.getTableNumber()  +  "?")) {
            orderController.release(order);
            refreshTables();
        }
    }

    private void manageDrinks() throws IOException {
        Manager.requireAdmin(session);
        if (drinksForm != null && drinksForm.isDisplayable()) {
            drinksForm.toFront();
            return;
        }
        drinksForm = new FrmDrink(catalog(), session);
        drinksForm.setLocationRelativeTo(this);
        drinksForm.setVisible(true);
    }

    private void manageUsers() throws IOException {
        Manager.requireAdmin(session);
        if (usersForm != null && usersForm.isDisplayable()) {
            usersForm.toFront();
            return;
        }
        usersForm = new FrmUsers(session);
        usersForm.setLocationRelativeTo(this);
        usersForm.setVisible(true);
    }

    private void sales(boolean save) throws IOException {
        Manager.requireAdmin(session);
        List<Order> orders = RestaurantDAO.readPaidOrdersToday();
        Manager manager = new Manager(username);
        double subtotal = manager.calculateSubtotalSum(orders);
        double total = manager.calculateTotalSum(orders);
        String text = "Pedidos pagados: "  +  orders.size()  +  "\nSubtotal: "  +  money(subtotal)  +  "\nTotal: "  +  money(total);
        if (save) {
            text += "\n\nReporte guardado en MongoDB: "  +  manager.generateDailySalesReport(orders);
        }
        display(save ? "Reporte de ventas" : "Ventas del día", text);
    }

    private void endDay() throws IOException {
        Manager.requireAdmin(session);
        if (orderController.tables().stream().anyMatch(table -> table.getCurrentOrder() != null) || orderService.kitchen(session).stream().anyMatch(d -> !List.of(WorkflowStates.DELIVERED, WorkflowStates.CANCELLED).contains(d.getString("state")))) {
            throw new IOException("Hay mesas abiertas u órdenes pendientes. Complete los pedidos y libere las mesas antes de finalizar la jornada.");
        }
        LocalDate day = DateUtil.today();
        ReportData report = reportService.generate(session, "Ventas", day, day, "");
        JCheckBox pdf = new JCheckBox("Guardar PDF", true), excel = new JCheckBox("Guardar Excel");
        JPanel panel = new JPanel(new GridLayout(0, 1, 4, 4));
        panel.add(new JLabel(report.summary()));
        panel.add(new JLabel("El reporte se guardará en MongoDB. Elija las copias locales:"));
        panel.add(pdf);
        panel.add(excel);
        if (JOptionPane.showConfirmDialog(this, panel, "Finalizar jornada", JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE) != JOptionPane.OK_OPTION) {
            return;
        }
        if (pdf.isSelected() && !ReportExportDialog.export(this, report, "pdf")) {
            return;
        }
        if (excel.isSelected() && !ReportExportDialog.export(this, report, "xlsx")) {
            return;
        }
        if (orderController.tables().stream().anyMatch(table -> table.getCurrentOrder() != null) || orderService.kitchen(session).stream().anyMatch(d -> !List.of(WorkflowStates.DELIVERED, WorkflowStates.CANCELLED).contains(d.getString("state")))) {
            throw new IOException("Se abrió una mesa o ingresó una orden. No se cerró la jornada; vuelva a generar el reporte.");
        }
        ReportData latest = reportService.generate(session, "Ventas", day, day, "");
        if (!latest.rows().equals(report.rows())) {
            throw new IOException("Las ventas cambiaron mientras se exportaba. Genere nuevamente el reporte antes de cerrar.");
        }
        reportService.save(session, report);
        JOptionPane.showMessageDialog(this, "Reporte de jornada guardado en MongoDB.");
        closeWindows();
        new FrmLogin().setVisible(true);
    }

    private void closeWindows() {
        if (inactivityTimer != null) {
            inactivityTimer.stop();
        }
        if (activityListener != null) {
            Toolkit.getDefaultToolkit().removeAWTEventListener(activityListener);
        }
        if (reportsForm != null) {
            reportsForm.dispose();
        }
        for (Window w : getOwnedWindows()) {
            w.dispose();
        }
        for (FrmOperations form : operationForms) {
            form.dispose();
        }
        if (drinksForm != null) {
            drinksForm.dispose();
        }
        if (usersForm != null) {
            usersForm.dispose();
        }
        if (session != null) {
            session.close();
        }
        dispose();
    }

    private void logout() {
        if (confirm(session != null && session.getCustomerOrder() != null ? "Cerrar sesión? La mesa seguirá ocupada; vuelva a ingresar con el código de mesa." : "Cerrar la sesión actual?")) {
            FrmLogin login = new FrmLogin();
            closeWindows();
            login.setVisible(true);
        }
    }

    private void exit() {
        if (confirm(session != null && session.getCustomerOrder() != null ? "Salir? La mesa seguirá ocupada; vuelva a ingresar con el código de mesa." : "Salir de SaborCodeV1.4.0?")) {
            closeWindows();
            System.exit(0);
        }
    }

    private void guide() {
        display("Cómo usar SaborCodeV1.4.0", "1. Administración: asignar roles.\n2. Inventario: configurar recetas y reabastecer.\n3. Mesero: abrir mesa y entregar el código; comensal: elegir la mesa e ingresar el código.\n4. Pedidos: agregar productos al carrito y confirmar una sola orden.\n5. Cocina: preparar y marcar listo; mesero entrega.\n6. Pedidos: cobrar; Mesas: liberar.\n7. Atención: atender solicitudes del cliente.\nUse Actualizar en los paneles para consultar cambios de otras computadoras.");
        lblStatus.setText("Guía de uso.");
    }

    private void about() {
        JOptionPane.showMessageDialog(this, "SaborCodeV1.4.0\nSistema de gestión de restaurante\nJava Swing | MVC | MongoDB Atlas\nESPE", "Acerca de", JOptionPane.INFORMATION_MESSAGE);
    }

    @SuppressWarnings("unchecked")

    private void initComponents() {//GEN-BEGIN:initComponents
        lblTitle = new javax.swing.JLabel();
        lblSession = new javax.swing.JLabel();
        lblSection = new javax.swing.JLabel();
        scrollContent = new javax.swing.JScrollPane();
        txtContent = new javax.swing.JTextArea();
        lblStatus = new javax.swing.JLabel();
        menuBar = new javax.swing.JMenuBar();
        mnuSystem = new javax.swing.JMenu();
        itmLogout = new javax.swing.JMenuItem();
        itmExit = new javax.swing.JMenuItem();
        mnuTables = new javax.swing.JMenu();
        itmTables = new javax.swing.JMenuItem();
        itmOpenTable = new javax.swing.JMenuItem();
        mnuOrders = new javax.swing.JMenu();
        itmCatalog = new javax.swing.JMenuItem();
        itmAddDish = new javax.swing.JMenuItem();
        itmViewOrder = new javax.swing.JMenuItem();
        itmRemove = new javax.swing.JMenuItem();
        itmPay = new javax.swing.JMenuItem();
        mnuKitchen = new javax.swing.JMenu();
        itmKitchenOrders = new javax.swing.JMenuItem();
        itmRelease = new javax.swing.JMenuItem();
        itmMyCalls = new javax.swing.JMenuItem();
        mnuInventory = new javax.swing.JMenu();
        itmInventory = new javax.swing.JMenuItem();
        itmRecipes = new javax.swing.JMenuItem();
        itmInventorySetup = new javax.swing.JMenuItem();
        itmMovements = new javax.swing.JMenuItem();
        mnuAttention = new javax.swing.JMenu();
        itmCall = new javax.swing.JMenuItem();
        itmAttend = new javax.swing.JMenuItem();
        itmSystemInfo = new javax.swing.JMenuItem();
        mnuAdmin = new javax.swing.JMenu();
        mnuProducts = new javax.swing.JMenu();
        itmDishes=new javax.swing.JMenuItem();
        itmPieces=new javax.swing.JMenuItem();
        itmExtras=new javax.swing.JMenuItem();
        itmSides=new javax.swing.JMenuItem();
        itmTableCrud=new javax.swing.JMenuItem();

        itmDrinks = new javax.swing.JMenuItem();
        itmUsers = new javax.swing.JMenuItem();
        itmSales = new javax.swing.JMenuItem();
        itmReport = new javax.swing.JMenuItem();
        itmEndDay = new javax.swing.JMenuItem();
        mnuHelp = new javax.swing.JMenu();
        itmGuide = new javax.swing.JMenuItem();
        itmAbout = new javax.swing.JMenuItem();
        setDefaultCloseOperation(javax.swing.WindowConstants.DO_NOTHING_ON_CLOSE);
        setTitle("SaborCodeV1.4.0 - Menú principal");
        addWindowListener(new java.awt.event.WindowAdapter() {
            public void windowClosing(java.awt.event.WindowEvent evt) {
                formWindowClosing(evt);
            }
        });
        lblTitle.setFont(new java.awt.Font("SansSerif", 1, 28));
        lblTitle.setText("SaborCodeV1.4.0 | Restaurante");
        lblSession.setText("Sesión: Usuario | MongoDB Atlas");
        lblSection.setFont(new java.awt.Font("SansSerif", 1, 18));
        lblSection.setText("Estado del restaurante");
        txtContent.setEditable(false);
        txtContent.setColumns(45);
        txtContent.setRows(16);
        txtContent.setLineWrap(true);
        txtContent.setWrapStyleWord(true);
        scrollContent.setViewportView(txtContent);
        lblStatus.setText("Seleccione una opción del menú.");
        mnuSystem.setText("SaborCodeV1.4.0");
        itmLogout.setText("Cerrar sesión");
        itmLogout.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                itmLogoutActionPerformed(evt);
            }
        });
        mnuSystem.add(itmLogout);
        itmExit.setText("Salir");
        itmExit.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                itmExitActionPerformed(evt);
            }
        });
        mnuSystem.add(itmExit);
        menuBar.add(mnuSystem);
        mnuTables.setText("Mesas");
        itmTables.setText("Consultar estado de mesas");
        itmTables.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                itmTablesActionPerformed(evt);
            }
        });
        mnuTables.add(itmTables);
        itmOpenTable.setText("Abrir mesa");
        itmOpenTable.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                itmOpenTableActionPerformed(evt);
            }
        });
        mnuTables.add(itmOpenTable);

        menuBar.add(mnuTables);
        mnuOrders.setText("Pedidos");
        itmCatalog.setText("Ver catálogo");
        itmCatalog.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                itmCatalogActionPerformed(evt);
            }
        });
        mnuOrders.add(itmCatalog);
        itmAddDish.setText("Realizar pedido");
        itmAddDish.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                itmAddDishActionPerformed(evt);
            }
        });
        mnuOrders.add(itmAddDish);
        itmViewOrder.setText("Consultar pedido");
        itmViewOrder.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                itmViewOrderActionPerformed(evt);
            }
        });
        mnuOrders.add(itmViewOrder);
        itmRemove.setText("Eliminar artículo");
        itmRemove.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                itmRemoveActionPerformed(evt);
            }
        });
        mnuOrders.add(itmRemove);
        itmPay.setText("Cobrar pedido");
        itmPay.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                itmPayActionPerformed(evt);
            }
        });
        mnuOrders.add(itmPay);
        itmMyCalls.setText("Mis solicitudes");
        itmMyCalls.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                itmMyCallsActionPerformed(evt);
            }
        });
        mnuOrders.add(itmMyCalls);
        menuBar.add(mnuOrders);
        mnuKitchen.setText("Cocina");
        itmKitchenOrders.setText("Panel de órdenes");
        itmKitchenOrders.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                itmKitchenOrdersActionPerformed(evt);
            }
        });
        mnuKitchen.add(itmKitchenOrders);
        itmRelease.setText("Liberar mesa");
        itmRelease.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                itmReleaseActionPerformed(evt);
            }
        });
        mnuTables.add(itmRelease);
        menuBar.add(mnuKitchen);
        mnuInventory.setText("Inventario");
        itmInventory.setText("Consultar existencias");
        itmInventory.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                itmInventoryActionPerformed(evt);
            }
        });
        mnuInventory.add(itmInventory);
        itmRecipes.setText("Gestionar recetas");
        itmRecipes.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                itmRecipesActionPerformed(evt);
            }
        });
        mnuInventory.add(itmRecipes);
        itmInventorySetup.setText("Configurar inventario inicial");
        itmInventorySetup.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                itmInventorySetupActionPerformed(evt);
            }
        });
        mnuInventory.add(itmInventorySetup);
        itmMovements.setText("Historial de movimientos");
        itmMovements.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                itmMovementsActionPerformed(evt);
            }
        });
        mnuInventory.add(itmMovements);
        menuBar.add(mnuInventory);
        mnuAttention.setText("Atención");
        itmCall.setText("Llamar al mesero");
        itmCall.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                itmCallActionPerformed(evt);
            }
        });
        mnuAttention.add(itmCall);
        itmAttend.setText("Atender solicitudes");
        itmAttend.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                itmAttendActionPerformed(evt);
            }
        });
        mnuAttention.add(itmAttend);
        menuBar.add(mnuAttention);
        mnuAdmin.setText("Administración");
        itmDrinks.setText("Gestionar bebidas");
        itmDrinks.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                itmDrinksActionPerformed(evt);
            }
        });
        mnuProducts.setText("Productos");
        mnuProducts.add(itmDrinks);
        itmDishes.setText("Gestionar platos");
        itmDishes.addActionListener(e -> itmDishesActionPerformed(e));
        mnuProducts.add(itmDishes);
        itmPieces.setText("Gestionar presas de pollo");
        itmPieces.addActionListener(e -> itmPiecesActionPerformed(e));
        mnuProducts.add(itmPieces);
        itmExtras.setText("Gestionar porciones extras");
        itmExtras.addActionListener(e -> itmExtrasActionPerformed(e));
        mnuProducts.add(itmExtras);
        itmSides.setText("Gestionar acompañamientos");
        itmSides.addActionListener(e -> itmSidesActionPerformed(e));
        mnuProducts.add(itmSides);
        itmTableCrud.setText("Gestionar mesas");
        itmTableCrud.addActionListener(e -> itmTableCrudActionPerformed(e));
        mnuAdmin.add(itmTableCrud);
        menuBar.add(mnuProducts);
        itmUsers.setText("Gestionar usuarios");
        itmUsers.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                itmUsersActionPerformed(evt);
            }
        });
        mnuAdmin.add(itmUsers);
        itmSales.setText("Ventas del día");
        itmSales.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                itmSalesActionPerformed(evt);
            }
        });
        mnuAdmin.add(itmSales);
        itmReport.setText("Reportes");
        itmReport.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                itmReportActionPerformed(evt);
            }
        });
        mnuAdmin.add(itmReport);
        itmEndDay.setText("Finalizar jornada");
        itmEndDay.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                itmEndDayActionPerformed(evt);
            }
        });
        mnuAdmin.add(itmEndDay);
        itmSystemInfo.setText("Diagnóstico del sistema");
        itmSystemInfo.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                itmSystemInfoActionPerformed(evt);
            }
        });
        mnuAdmin.add(itmSystemInfo);
        menuBar.add(mnuAdmin);
        mnuHelp.setText("Ayuda");
        itmGuide.setText("Cómo usar SaborCodeV1.4.0");
        itmGuide.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                itmGuideActionPerformed(evt);
            }
        });
        mnuHelp.add(itmGuide);
        itmAbout.setText("Acerca de");
        itmAbout.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                itmAboutActionPerformed(evt);
            }
        });
        mnuHelp.add(itmAbout);
        menuBar.add(mnuHelp);
        setJMenuBar(menuBar);
        javax.swing.GroupLayout layout = new javax.swing.GroupLayout(getContentPane());
        getContentPane().setLayout(layout);
        layout.setHorizontalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(layout.createSequentialGroup().addGap(24)
                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(lblTitle, javax.swing.GroupLayout.DEFAULT_SIZE, 680, Short.MAX_VALUE)
                    .addComponent(lblSession, javax.swing.GroupLayout.DEFAULT_SIZE, 680, Short.MAX_VALUE)
                    .addComponent(lblSection, javax.swing.GroupLayout.DEFAULT_SIZE, 680, Short.MAX_VALUE)
                    .addComponent(scrollContent, javax.swing.GroupLayout.DEFAULT_SIZE, 680, Short.MAX_VALUE)
                    .addComponent(lblStatus, javax.swing.GroupLayout.DEFAULT_SIZE, 680, Short.MAX_VALUE))
                .addGap(24))
        );
        layout.setVerticalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(layout.createSequentialGroup().addGap(24)
                .addComponent(lblTitle, javax.swing.GroupLayout.PREFERRED_SIZE, 42, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addGap(8)
                .addComponent(lblSession, javax.swing.GroupLayout.PREFERRED_SIZE, 24, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addGap(20)
                .addComponent(lblSection, javax.swing.GroupLayout.PREFERRED_SIZE, 28, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addGap(8)
                .addComponent(scrollContent, javax.swing.GroupLayout.DEFAULT_SIZE, 300, Short.MAX_VALUE)
                .addGap(12)
                .addComponent(lblStatus, javax.swing.GroupLayout.PREFERRED_SIZE, 24, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addGap(24))
        );
        pack();
    }//GEN-END:initComponents

    private void formWindowClosing(WindowEvent evt) {//GEN-FIRST:event_formWindowClosing
        exit();
    }//GEN-LAST:event_formWindowClosing

    private void itmLogoutActionPerformed(ActionEvent evt) {//GEN-FIRST:event_itmLogoutActionPerformed
        logout();
    }//GEN-LAST:event_itmLogoutActionPerformed

    private void itmExitActionPerformed(ActionEvent evt) {//GEN-FIRST:event_itmExitActionPerformed
        exit();
    }//GEN-LAST:event_itmExitActionPerformed

    private void itmTablesActionPerformed(ActionEvent evt) {//GEN-FIRST:event_itmTablesActionPerformed
        runAction(Permission.TABLE_VIEW, () -> refreshTables());
    }//GEN-LAST:event_itmTablesActionPerformed

    private void itmOpenTableActionPerformed(ActionEvent evt) {//GEN-FIRST:event_itmOpenTableActionPerformed
        runAction(Permission.TABLE_MANAGE, () -> openTable());
    }//GEN-LAST:event_itmOpenTableActionPerformed

    private void itmCatalogActionPerformed(ActionEvent evt) {//GEN-FIRST:event_itmCatalogActionPerformed
        runAction(Permission.MENU, () -> showCatalog());
    }//GEN-LAST:event_itmCatalogActionPerformed

    private void itmAddDishActionPerformed(ActionEvent evt) {//GEN-FIRST:event_itmAddDishActionPerformed
        runAction(Permission.ORDER_ADD, () -> addDish());
    }//GEN-LAST:event_itmAddDishActionPerformed




    private void itmViewOrderActionPerformed(ActionEvent evt) {//GEN-FIRST:event_itmViewOrderActionPerformed
        runAction(Permission.ORDER_VIEW, () -> viewOrder());
    }//GEN-LAST:event_itmViewOrderActionPerformed

    private void itmRemoveActionPerformed(ActionEvent evt) {//GEN-FIRST:event_itmRemoveActionPerformed
        runAction(Permission.ORDER_CANCEL, () -> removeItem());
    }//GEN-LAST:event_itmRemoveActionPerformed

    private void itmPayActionPerformed(ActionEvent evt) {//GEN-FIRST:event_itmPayActionPerformed
        runAction(Permission.PAY, () -> payOrder());
    }//GEN-LAST:event_itmPayActionPerformed

    private void itmKitchenOrdersActionPerformed(ActionEvent evt) {//GEN-FIRST:event_itmKitchenOrdersActionPerformed
        runAction(Permission.KITCHEN_VIEW, () -> kitchenOrders());
    }//GEN-LAST:event_itmKitchenOrdersActionPerformed

    private void itmReleaseActionPerformed(ActionEvent evt) {//GEN-FIRST:event_itmReleaseActionPerformed
        runAction(Permission.TABLE_MANAGE, () -> releaseTable());
    }//GEN-LAST:event_itmReleaseActionPerformed

    private void itmDrinksActionPerformed(ActionEvent evt) {//GEN-FIRST:event_itmDrinksActionPerformed
        runAction(Permission.PRODUCTS, () -> showOperations(StorageKeys.DRINKS));
    }//GEN-LAST:event_itmDrinksActionPerformed

    private void itmUsersActionPerformed(ActionEvent evt) {//GEN-FIRST:event_itmUsersActionPerformed
        runAction(Permission.USERS, () -> manageUsers());
    }//GEN-LAST:event_itmUsersActionPerformed

    private void itmSalesActionPerformed(ActionEvent evt) {//GEN-FIRST:event_itmSalesActionPerformed
        runAction(Permission.SALES, () -> sales(false));
    }//GEN-LAST:event_itmSalesActionPerformed

    private void itmReportActionPerformed(ActionEvent evt) {//GEN-FIRST:event_itmReportActionPerformed
        runAction(Permission.INVENTORY_VIEW, () -> {if (reportsForm == null || !reportsForm.isDisplayable()) {
            reportsForm = new FrmReports(this, session);
        }
            reportsForm.setVisible(true);});
    }//GEN-LAST:event_itmReportActionPerformed

    private void itmEndDayActionPerformed(ActionEvent evt) {//GEN-FIRST:event_itmEndDayActionPerformed
        runAction(Permission.SALES, () -> endDay());
    }//GEN-LAST:event_itmEndDayActionPerformed

    private void itmGuideActionPerformed(ActionEvent evt) {//GEN-FIRST:event_itmGuideActionPerformed
        guide();
    }//GEN-LAST:event_itmGuideActionPerformed

    private void itmAboutActionPerformed(ActionEvent evt) {//GEN-FIRST:event_itmAboutActionPerformed
        about();
    }//GEN-LAST:event_itmAboutActionPerformed


    private void itmMyCallsActionPerformed(ActionEvent evt) {//GEN-FIRST:event_itmMyCallsActionPerformed
        runAction(Permission.CALL_CREATE, () -> myCalls());
    }//GEN-LAST:event_itmMyCallsActionPerformed

    private void itmInventoryActionPerformed(ActionEvent evt) {//GEN-FIRST:event_itmInventoryActionPerformed
        runAction(Permission.INVENTORY_VIEW, () -> showOperations("INVENTORY"));
    }//GEN-LAST:event_itmInventoryActionPerformed

    private void itmRecipesActionPerformed(ActionEvent evt) {//GEN-FIRST:event_itmRecipesActionPerformed
        runAction(Permission.INVENTORY_EDIT, () -> showOperations("RECIPES"));
    }//GEN-LAST:event_itmRecipesActionPerformed

    private void itmInventorySetupActionPerformed(ActionEvent evt) {//GEN-FIRST:event_itmInventorySetupActionPerformed
        runAction(Permission.INVENTORY_EDIT, () -> setupInventory());
    }//GEN-LAST:event_itmInventorySetupActionPerformed

    private void itmMovementsActionPerformed(ActionEvent evt) {//GEN-FIRST:event_itmMovementsActionPerformed
        runAction(Permission.INVENTORY_EDIT, () -> showOperations("MOVEMENTS"));
    }//GEN-LAST:event_itmMovementsActionPerformed

    private void itmCallActionPerformed(ActionEvent evt) {//GEN-FIRST:event_itmCallActionPerformed
        runAction(Permission.CALL_CREATE, () -> callWaiter());
    }//GEN-LAST:event_itmCallActionPerformed

    private void itmAttendActionPerformed(ActionEvent evt) {//GEN-FIRST:event_itmAttendActionPerformed
        runAction(Permission.CALL_ATTEND, () -> showOperations("CALLS"));
    }//GEN-LAST:event_itmAttendActionPerformed

    private void itmSystemInfoActionPerformed(ActionEvent evt) {//GEN-FIRST:event_itmSystemInfoActionPerformed
        runAction(Permission.SYSTEM, () -> systemInfo());
    }//GEN-LAST:event_itmSystemInfoActionPerformed

    private void itmDishesActionPerformed(ActionEvent evt) {//GEN-FIRST:event_itmDishesActionPerformed
        runAction(Permission.PRODUCTS, () -> showOperations(StorageKeys.DISHES));
    }//GEN-LAST:event_itmDishesActionPerformed

    private void itmPiecesActionPerformed(ActionEvent evt) {//GEN-FIRST:event_itmPiecesActionPerformed
        runAction(Permission.PRODUCTS, () -> showOperations(StorageKeys.CHICKEN_PIECES));
    }//GEN-LAST:event_itmPiecesActionPerformed

    private void itmExtrasActionPerformed(ActionEvent evt) {//GEN-FIRST:event_itmExtrasActionPerformed
        runAction(Permission.PRODUCTS, () -> showOperations(StorageKeys.EXTRA_PORTIONS));
    }//GEN-LAST:event_itmExtrasActionPerformed

    private void itmSidesActionPerformed(ActionEvent evt) {//GEN-FIRST:event_itmSidesActionPerformed
        runAction(Permission.PRODUCTS, () -> showOperations(StorageKeys.SIDES));
    }//GEN-LAST:event_itmSidesActionPerformed

    private void itmTableCrudActionPerformed(ActionEvent evt) {//GEN-FIRST:event_itmTableCrudActionPerformed
        runAction(Permission.TABLE_CATALOG, () -> showOperations(StorageKeys.TABLES));
    }//GEN-LAST:event_itmTableCrudActionPerformed

    //GEN-BEGIN:variables
    private javax.swing.JMenu mnuProducts;
    private javax.swing.JMenuItem itmDishes;
    private javax.swing.JMenuItem itmPieces;
    private javax.swing.JMenuItem itmExtras;
    private javax.swing.JMenuItem itmSides;
    private javax.swing.JMenuItem itmTableCrud;

    private javax.swing.JLabel lblTitle;
    private javax.swing.JLabel lblSession;
    private javax.swing.JLabel lblSection;
    private javax.swing.JScrollPane scrollContent;
    private javax.swing.JTextArea txtContent;
    private javax.swing.JLabel lblStatus;
    private javax.swing.JMenuBar menuBar;
    private javax.swing.JMenu mnuSystem;
    private javax.swing.JMenuItem itmLogout;
    private javax.swing.JMenuItem itmExit;
    private javax.swing.JMenu mnuTables;
    private javax.swing.JMenuItem itmTables;
    private javax.swing.JMenuItem itmOpenTable;
    private javax.swing.JMenu mnuOrders;
    private javax.swing.JMenuItem itmCatalog;
    private javax.swing.JMenuItem itmAddDish;
    private javax.swing.JMenuItem itmViewOrder;
    private javax.swing.JMenuItem itmRemove;
    private javax.swing.JMenuItem itmPay;
    private javax.swing.JMenu mnuKitchen;
    private javax.swing.JMenuItem itmKitchenOrders;
    private javax.swing.JMenuItem itmRelease;
    private javax.swing.JMenu mnuInventory;
    private javax.swing.JMenu mnuAttention;
    private javax.swing.JMenu mnuAdmin;
    private javax.swing.JMenuItem itmDrinks;
    private javax.swing.JMenuItem itmUsers;
    private javax.swing.JMenuItem itmSales;
    private javax.swing.JMenuItem itmReport;
    private javax.swing.JMenuItem itmEndDay;
    private javax.swing.JMenu mnuHelp;
    private javax.swing.JMenuItem itmGuide;
    private javax.swing.JMenuItem itmAbout;
    private javax.swing.JMenuItem itmMyCalls;
    private javax.swing.JMenuItem itmInventory;
    private javax.swing.JMenuItem itmRecipes;
    private javax.swing.JMenuItem itmInventorySetup;
    private javax.swing.JMenuItem itmMovements;
    private javax.swing.JMenuItem itmCall;
    private javax.swing.JMenuItem itmAttend;
    private javax.swing.JMenuItem itmSystemInfo;
    //GEN-END:variables
}
