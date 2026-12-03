package ec.edu.espe.saborcode.view;

import ec.edu.espe.saborcode.controller.MenuController;
import ec.edu.espe.saborcode.model.*;
import java.awt.Dimension;
import java.awt.GridLayout;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import javax.swing.*;

/**
 *
 * @author Anghelo Suntaxi, Daniel Sangoquiza, Denis Paucar, Codex, @ESPE
 */
public class FrmMain extends javax.swing.JFrame {
    private final String username;
    private final Manager.Session session;
    private FrmUsers usersForm;
    private FrmDrink drinksForm;

    public FrmMain() {
        this((Manager.Session) null);
    }

    public FrmMain(Manager.Session session) {
        this.session = session;
        this.username = session == null ? "Sin sesión" : session.getUsername();
        initComponents();
        lblSession.setText("Sesión: " + username + (session == null ? "" : " | " + session.getRole()) + " | MongoDB Atlas");
        mnuAdmin.setVisible(session != null && Manager.ADMIN.equals(session.getRole()));
        mnuTables.setEnabled(session != null);
        mnuOrders.setEnabled(session != null);
        mnuKitchen.setEnabled(session != null);
        setLocationRelativeTo(null);
        setMinimumSize(new Dimension(660, 440));
        if (session != null) runAction(() -> { catalog(); return refreshTables(); });
    }

    private void runAction(java.util.concurrent.Callable<Void> action) {
        try {
            Manager.requireSession(session);
            action.call();
        } catch (java.util.concurrent.CancellationException ex) {
            lblStatus.setText("Operación cancelada.");
        } catch (Exception ex) {
            lblStatus.setText("No se pudo completar la operación.");
            JOptionPane.showMessageDialog(this, ex.getMessage(), "SaborCodeV1.1.0", JOptionPane.ERROR_MESSAGE);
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
        txtContent.setText(content);
        txtContent.setCaretPosition(0);
        lblStatus.setText("Datos consultados en MongoDB.");
    }

    private Void refreshTables() throws IOException {
        List<Table> tables = FileManager.loadCloudTables();
        StringBuilder text = new StringBuilder();
        long free = tables.stream().filter(t -> t.getCurrentOrder() == null).count();
        text.append("Mesas libres: ").append(free).append("   |   Ocupadas: ").append(tables.size() - free).append("\n\n");
        for (Table t : tables) {
            text.append(t).append("\n");
            if (t.getCurrentOrder() != null) {
                Order o = t.getCurrentOrder();
                text.append("    Pedido #").append(o.getId()).append(o.isPaid() ? " | Pagado" : " | Pendiente").append(" | ").append(money(o.calculateTotal())).append("\n");
            }
        }
        display("Estado del restaurante", text.toString());
        return null;
    }

    private int chooseIndex(String title, String prompt, List<String> labels) {
        if (labels.isEmpty()) {
            JOptionPane.showMessageDialog(this, "No hay registros disponibles para esta operación.");
            throw new java.util.concurrent.CancellationException();
        }
        JComboBox<String> options = new JComboBox<>(labels.toArray(String[]::new));
        JPanel panel = new JPanel(new GridLayout(0, 1, 4, 4));
        panel.add(new JLabel(prompt));
        panel.add(options);
        if (JOptionPane.showConfirmDialog(this, panel, title, JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE) != JOptionPane.OK_OPTION) {
            throw new java.util.concurrent.CancellationException();
        }
        return options.getSelectedIndex();
    }

    private <T> T choose(String title, String prompt, List<T> values, java.util.function.Function<T, String> label) {
        return values.get(chooseIndex(title, prompt, values.stream().map(label).toList()));
    }

    private Table chooseTable(String title, java.util.function.Predicate<Table> filter) throws IOException {
        List<Table> tables = FileManager.loadCloudTables().stream().filter(filter).toList();
        return choose(title, "Seleccione una mesa:", tables, Table::toString);
    }

    private Order chooseOrder(String title, boolean unpaid) throws IOException {
        Table t = chooseTable(title, table -> table.getCurrentOrder() != null && (!unpaid || !table.getCurrentOrder().isPaid()));
        return t.getCurrentOrder();
    }

    private int quantity(String title) {
        JSpinner amount = new JSpinner(new SpinnerNumberModel(1, 1, 100, 1));
        if (JOptionPane.showConfirmDialog(this, new Object[]{"Cantidad:", amount}, title, JOptionPane.OK_CANCEL_OPTION) != JOptionPane.OK_OPTION) {
            throw new java.util.concurrent.CancellationException();
        }
        try { amount.commitEdit(); } catch (java.text.ParseException ex) { throw new IllegalArgumentException("Cantidad inválida."); }
        return ((Number) amount.getValue()).intValue();
    }

    private boolean confirm(String message) {
        return JOptionPane.showConfirmDialog(this, message, "Confirmar", JOptionPane.YES_NO_OPTION) == JOptionPane.YES_OPTION;
    }

    private Void openTable() throws IOException {
        Table t = chooseTable("Abrir mesa", table -> table.getCurrentOrder() == null);
        if (confirm("Abrir mesa " + t.getTableNumber() + " para un nuevo pedido?")) {
            Order order = new Order(FileManager.nextOrderId(), t.getTableNumber());
            FileManager.createCloudOrder(order);
            refreshTables();
            lblStatus.setText("Mesa abierta. Use el menú Pedidos para agregar productos.");
        }
        return null;
    }

    private Void showCatalog() throws IOException {
        MenuController c = catalog();
        StringBuilder text = new StringBuilder("PLATOS\n");
        for (Dish d : c.getMenu()) text.append(d).append("\n");
        text.append("\nBEBIDAS\n");
        for (Drink d : c.getDrinksMenu()) text.append(d.getId()).append(". ").append(d.getName()).append(" - ").append(money(d.getPrice())).append("\n");
        text.append("\nPORCIONES EXTRAS\n");
        for (ExtraPortion e : c.getExtraPortionsMenu()) text.append(e.getId()).append(". ").append(e.getName()).append(" - ").append(money(e.getPrice())).append("\n");
        text.append("\nACOMPAÑAMIENTOS DE CORTESÍA\n");
        for (Side s : c.getSidesMenu()) text.append(s.getName()).append("\n");
        text.append("\nPRESAS DE POLLO\n");
        for (ChickenPiece p : c.getChickenPiecesMenu()) text.append(p).append("\n");
        display("Catálogo del restaurante", text.toString());
        return null;
    }

    private OrderDetail configureDish(MenuController c, Dish dish, int qty) {
        List<String> pieces = new ArrayList<>();
        List<String> removed = new ArrayList<>();
        StringBuilder summary = new StringBuilder();
        for (int i = 1; i <= qty; i++) {
            JPanel panel = new JPanel(new GridLayout(0, 1, 3, 3));
            panel.add(new JLabel(dish.getName() + " | Unidad " + i + " de " + qty));
            JComboBox<String> piece = new JComboBox<>(c.getChickenPiecesMenu().stream().map(ChickenPiece::getName).toArray(String[]::new));
            boolean needsPiece = dish.getId() >= 1 && dish.getId() <= 4;
            if (needsPiece) {
                if (piece.getItemCount() == 0) throw new IllegalStateException("No hay presas disponibles en el catálogo.");
                panel.add(new JLabel("Presa de pollo:"));
                panel.add(piece);
            }
            panel.add(new JLabel("Marque los ingredientes que desea retirar:"));
            List<JCheckBox> checks = new ArrayList<>();
            for (String name : (dish.getDescription() == null ? "" : dish.getDescription()).split(",")) {
                if (name.isBlank()) continue;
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
            if (JOptionPane.showConfirmDialog(this, scroll, "Personalizar plato", JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE) != JOptionPane.OK_OPTION) {
                throw new java.util.concurrent.CancellationException();
            }
            List<String> without = checks.stream().filter(JCheckBox::isSelected).map(JCheckBox::getText).toList();
            String chosenPiece = needsPiece ? (String) piece.getSelectedItem() : "";
            if (!chosenPiece.isEmpty()) pieces.add("Unidad #" + i + ": " + chosenPiece);
            if (!without.isEmpty()) removed.add("Unidad #" + i + " (" + dish.getName() + "): " + String.join(", ", without));
            List<String> sides = new ArrayList<>();
            for (int j = 0; j < quantities.size(); j++) {
                JSpinner spinner = quantities.get(j);
                try { spinner.commitEdit(); } catch (java.text.ParseException ex) { throw new IllegalArgumentException("Cantidad de acompañamiento inválida."); }
                int amount = ((Number) spinner.getValue()).intValue();
                if (amount > 0) sides.add(amount + "x " + c.getSidesMenu().get(j).getName());
            }
            summary.append("\n      -> Unidad #").append(i).append(" (").append(dish.getName()).append("):");
            if (!chosenPiece.isEmpty()) summary.append(" Presa: ").append(chosenPiece).append(";");
            if (!without.isEmpty()) summary.append(" Sin: ").append(String.join(", ", without)).append(";");
            if (!sides.isEmpty()) summary.append(" Condimentos: ").append(String.join(", ", sides)).append(";");
            if (chosenPiece.isEmpty() && without.isEmpty() && sides.isEmpty()) summary.append(" Normal");
        }
        return new OrderDetail(dish, qty, String.join(" | ", pieces), String.join(" | ", removed), summary.toString());
    }

    private Void addDish() throws IOException {
        Order order = chooseOrder("Agregar plato", true);
        MenuController c = catalog();
        Dish dish = choose("Agregar plato", "Seleccione un plato:", c.getMenu(), Dish::toString);
        OrderDetail detail = configureDish(c, dish, quantity(dish.getName()));
        order.addDetail(detail);
        FileManager.saveCloudOrder(order);
        showOrder(order);
        return null;
    }

    private Void addExtra() throws IOException {
        Order order = chooseOrder("Agregar extra", true);
        MenuController c = catalog();
        ExtraPortion extra = choose("Agregar extra", "Seleccione una porción:", c.getExtraPortionsMenu(), e -> e.getName() + " - " + money(e.getPrice()));
        int qty = quantity(extra.getName());
        List<String> pieces = new ArrayList<>();
        if (extra.getId() == 8) {
            for (int i = 1; i <= qty; i++) {
                ChickenPiece piece = choose("Presa extra " + i, "Seleccione la presa:", c.getChickenPiecesMenu(), ChickenPiece::getName);
                pieces.add("Extra #" + i + ": " + piece.getName());
            }
        }
        order.addExtraPortion(new ExtraPortion(extra, qty, String.join(" | ", pieces)));
        FileManager.saveCloudOrder(order);
        showOrder(order);
        return null;
    }

    private Void addDrink() throws IOException {
        Order order = chooseOrder("Agregar bebida", true);
        Drink drink = choose("Agregar bebida", "Seleccione una bebida:", catalog().getDrinksMenu(), d -> d.getName() + " - " + money(d.getPrice()));
        order.addDrink(new Drink(drink, quantity(drink.getName())));
        FileManager.saveCloudOrder(order);
        showOrder(order);
        return null;
    }

    private Void addSide() throws IOException {
        Order order = chooseOrder("Agregar acompañamiento", true);
        Side side = choose("Acompañamientos", "Seleccione un acompañamiento:", catalog().getSidesMenu(), Side::getName);
        order.addSide(new Side(side, quantity(side.getName())));
        FileManager.saveCloudOrder(order);
        showOrder(order);
        return null;
    }

    private String describeOrder(Order order) {
        StringBuilder text = new StringBuilder("Pedido #" + order.getId() + " | Mesa " + order.getTableNumber() + " | " + (order.isPaid() ? "Pagado" : "Pendiente") + "\n\n");
        for (OrderDetail d : order.getDetails()) text.append("Plato: ").append(d).append("\n");
        for (ExtraPortion e : order.getExtraPortions()) text.append("Extra: ").append(e).append("\n");
        for (Drink d : order.getDrinks()) text.append("Bebida: ").append(d).append("\n");
        for (Side s : order.getSides()) text.append("Acompañamiento: ").append(s).append("\n");
        text.append("\nSubtotal: ").append(money(order.calculateSubtotal()));
        text.append("\nPropina: ").append(money(order.getTip().calculateTipAmount(order.calculateSubtotal())));
        text.append("\nTOTAL: ").append(money(order.calculateTotal())).append("\n");
        return text.toString();
    }

    private void showOrder(Order order) {
        display("Pedido de mesa " + order.getTableNumber(), describeOrder(order));
    }

    private Void viewOrder() throws IOException {
        showOrder(chooseOrder("Consultar pedido", false));
        return null;
    }

    private Void removeItem() throws IOException {
        Order order = chooseOrder("Eliminar artículo", true);
        List<String> labels = new ArrayList<>();
        List<Runnable> removals = new ArrayList<>();
        for (OrderDetail d : order.getDetails()) { labels.add("Plato: " + d.getQuantity() + "x " + d.getDish().getName()); removals.add(() -> order.getDetails().remove(d)); }
        for (ExtraPortion e : order.getExtraPortions()) { labels.add("Extra: " + e.getQuantity() + "x " + e.getName()); removals.add(() -> order.getExtraPortions().remove(e)); }
        for (Drink d : order.getDrinks()) { labels.add("Bebida: " + d.getQuantity() + "x " + d.getName()); removals.add(() -> order.getDrinks().remove(d)); }
        for (Side s : order.getSides()) { labels.add("Acompañamiento: " + s.getQuantity() + "x " + s.getName()); removals.add(() -> order.getSides().remove(s)); }
        int i = chooseIndex("Eliminar artículo", "Seleccione el artículo que desea retirar:", labels);
        if (confirm("Eliminar " + labels.get(i) + "?")) {
            removals.get(i).run();
            FileManager.saveCloudOrder(order);
            showOrder(order);
        }
        return null;
    }

    private Void payOrder() throws IOException {
        Order order = chooseOrder("Cobrar pedido", true);
        if (order.getDetails().isEmpty() && order.getDrinks().isEmpty() && order.getExtraPortions().isEmpty() && order.getSides().isEmpty()) {
            throw new IllegalArgumentException("No se puede cobrar un pedido vacío.");
        }
        JSpinner tip = new JSpinner(new SpinnerNumberModel(0.0, 0.0, 100.0, 1.0));
        if (JOptionPane.showConfirmDialog(this, new Object[]{"Subtotal: " + money(order.calculateSubtotal()), "Propina (%):", tip}, "Cobrar pedido", JOptionPane.OK_CANCEL_OPTION) != JOptionPane.OK_OPTION) return null;
        try { tip.commitEdit(); } catch (java.text.ParseException ex) { throw new IllegalArgumentException("Propina inválida."); }
        order.setTip(new Tip(((Number) tip.getValue()).doubleValue()));
        if (confirm("Registrar el pago de " + money(order.calculateTotal()) + "?")) {
            FileManager.payCloudOrder(order);
            showOrder(order);
            lblStatus.setText("Pago registrado en MongoDB.");
        }
        return null;
    }

    private Void kitchenOrders() throws IOException {
        List<Order> orders = new Chef("Chef Principal").getActiveOrders(FileManager.loadCloudTables());
        StringBuilder text = new StringBuilder();
        for (Order order : orders) text.append(describeOrder(order)).append("\n------------------------------\n\n");
        display("Pedidos activos en cocina", orders.isEmpty() ? "No hay pedidos activos." : text.toString());
        return null;
    }

    private Void releaseTable() throws IOException {
        Table t = chooseTable("Liberar mesa", table -> table.getCurrentOrder() != null);
        Order order = t.getCurrentOrder();
        boolean empty = order.getDetails().isEmpty() && order.getDrinks().isEmpty() && order.getExtraPortions().isEmpty() && order.getSides().isEmpty();
        if (!order.isPaid() && !empty) throw new IllegalArgumentException("La mesa tiene una cuenta pendiente. Registre el pago antes de liberarla.");
        if (confirm((empty && !order.isPaid() ? "Cancelar pedido vacío y liberar mesa " : "Liberar mesa ") + t.getTableNumber() + "?")) {
            FileManager.releaseCloudOrder(order);
            refreshTables();
        }
        return null;
    }

    private Void manageDrinks() throws IOException {
        Manager.requireAdmin(session);
        if (drinksForm != null && drinksForm.isDisplayable()) {
            drinksForm.toFront();
            return null;
        }
        drinksForm = new FrmDrink(catalog(), session);
        drinksForm.setLocationRelativeTo(this);
        drinksForm.setVisible(true);
        return null;
    }

    private Void manageUsers() throws IOException {
        Manager.requireAdmin(session);
        if (usersForm != null && usersForm.isDisplayable()) {
            usersForm.toFront();
            return null;
        }
        usersForm = new FrmUsers(session);
        usersForm.setLocationRelativeTo(this);
        usersForm.setVisible(true);
        return null;
    }

    private Void sales(boolean save) throws IOException {
        Manager.requireAdmin(session);
        List<Order> orders = FileManager.readPaidOrdersToday();
        Manager manager = new Manager(username);
        double subtotal = manager.calculateSubtotalSum(orders);
        double total = manager.calculateTotalSum(orders);
        String text = "Pedidos pagados: " + orders.size() + "\nSubtotal: " + money(subtotal) + "\nPropinas: " + money(total - subtotal) + "\nTotal: " + money(total);
        if (save) text += "\n\nReporte guardado en MongoDB: " + manager.generateDailySalesReport(orders);
        display(save ? "Reporte de ventas" : "Ventas del día", text);
        return null;
    }

    private Void endDay() throws IOException {
        Manager.requireAdmin(session);
        if (confirm("Guardar el reporte de ventas y cerrar SaborCodeV1.1.0?")) {
            sales(true);
            JOptionPane.showMessageDialog(this, "Reporte guardado correctamente.");
            closeWindows();
            System.exit(0);
        }
        return null;
    }

    private void closeWindows() {
        if (drinksForm != null) drinksForm.dispose();
        if (usersForm != null) usersForm.dispose();
        if (session != null) session.close();
        dispose();
    }

    private void logout() {
        if (confirm("Cerrar la sesión actual?")) {
            FrmLogin login = new FrmLogin();
            closeWindows();
            login.setVisible(true);
        }
    }

    private void exit() {
        if (confirm("Salir de SaborCodeV1.1.0?")) {
            closeWindows();
            System.exit(0);
        }
    }

    private void guide() {
        display("Cómo usar SaborCodeV1.1.0", "1. Mesas > Abrir mesa.\n2. Pedidos > Agregar platos, bebidas o extras.\n3. Pedidos > Consultar pedido o eliminar artículos.\n4. Pedidos > Cobrar pedido.\n5. Cocina > Liberar mesa.\n6. Administración > Gestionar bebidas, ventas y reportes.\n\nLas operaciones consultan o guardan datos en MongoDB. Use las opciones de consulta para refrescar los datos.");
        lblStatus.setText("Guía de uso.");
    }

    private void about() {
        JOptionPane.showMessageDialog(this, "SaborCodeV1.1.0\nSistema de gestión de restaurante\nJava Swing | MVC | MongoDB Atlas\nESPE", "Acerca de", JOptionPane.INFORMATION_MESSAGE);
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
        itmAddExtra = new javax.swing.JMenuItem();
        itmAddDrink = new javax.swing.JMenuItem();
        itmAddSide = new javax.swing.JMenuItem();
        itmViewOrder = new javax.swing.JMenuItem();
        itmRemove = new javax.swing.JMenuItem();
        itmPay = new javax.swing.JMenuItem();
        mnuKitchen = new javax.swing.JMenu();
        itmKitchenOrders = new javax.swing.JMenuItem();
        itmRelease = new javax.swing.JMenuItem();
        mnuAdmin = new javax.swing.JMenu();
        itmDrinks = new javax.swing.JMenuItem();
        itmUsers = new javax.swing.JMenuItem();
        itmSales = new javax.swing.JMenuItem();
        itmReport = new javax.swing.JMenuItem();
        itmEndDay = new javax.swing.JMenuItem();
        mnuHelp = new javax.swing.JMenu();
        itmGuide = new javax.swing.JMenuItem();
        itmAbout = new javax.swing.JMenuItem();
        setDefaultCloseOperation(javax.swing.WindowConstants.DO_NOTHING_ON_CLOSE);
        setTitle("SaborCodeV1.1.0 - Menú principal");
        addWindowListener(new java.awt.event.WindowAdapter() {
            public void windowClosing(java.awt.event.WindowEvent evt) {
                formWindowClosing(evt);
            }
        });
        lblTitle.setFont(new java.awt.Font("SansSerif", 1, 28));
        lblTitle.setText("SaborCodeV1.1.0 | Restaurante");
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
        mnuSystem.setText("SaborCodeV1.1.0");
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
        itmTables.setText("Estado de mesas");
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
        itmAddDish.setText("Agregar plato");
        itmAddDish.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                itmAddDishActionPerformed(evt);
            }
        });
        mnuOrders.add(itmAddDish);
        itmAddExtra.setText("Agregar porción extra");
        itmAddExtra.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                itmAddExtraActionPerformed(evt);
            }
        });
        mnuOrders.add(itmAddExtra);
        itmAddDrink.setText("Agregar bebida");
        itmAddDrink.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                itmAddDrinkActionPerformed(evt);
            }
        });
        mnuOrders.add(itmAddDrink);
        itmAddSide.setText("Agregar acompañamiento");
        itmAddSide.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                itmAddSideActionPerformed(evt);
            }
        });
        mnuOrders.add(itmAddSide);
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
        menuBar.add(mnuOrders);
        mnuKitchen.setText("Cocina");
        itmKitchenOrders.setText("Pedidos activos");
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
        mnuKitchen.add(itmRelease);
        menuBar.add(mnuKitchen);
        mnuAdmin.setText("Administración");
        itmDrinks.setText("Gestionar bebidas");
        itmDrinks.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                itmDrinksActionPerformed(evt);
            }
        });
        mnuAdmin.add(itmDrinks);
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
        itmReport.setText("Guardar reporte");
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
        menuBar.add(mnuAdmin);
        mnuHelp.setText("Ayuda");
        itmGuide.setText("Cómo usar SaborCodeV1.1.0");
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

    private void formWindowClosing(java.awt.event.WindowEvent evt) {//GEN-FIRST:event_formWindowClosing
        exit();
    }//GEN-LAST:event_formWindowClosing

    private void itmLogoutActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_itmLogoutActionPerformed
        logout();
    }//GEN-LAST:event_itmLogoutActionPerformed

    private void itmExitActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_itmExitActionPerformed
        exit();
    }//GEN-LAST:event_itmExitActionPerformed

    private void itmTablesActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_itmTablesActionPerformed
        runAction(() -> refreshTables());
    }//GEN-LAST:event_itmTablesActionPerformed

    private void itmOpenTableActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_itmOpenTableActionPerformed
        runAction(() -> openTable());
    }//GEN-LAST:event_itmOpenTableActionPerformed

    private void itmCatalogActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_itmCatalogActionPerformed
        runAction(() -> showCatalog());
    }//GEN-LAST:event_itmCatalogActionPerformed

    private void itmAddDishActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_itmAddDishActionPerformed
        runAction(() -> addDish());
    }//GEN-LAST:event_itmAddDishActionPerformed

    private void itmAddExtraActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_itmAddExtraActionPerformed
        runAction(() -> addExtra());
    }//GEN-LAST:event_itmAddExtraActionPerformed

    private void itmAddDrinkActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_itmAddDrinkActionPerformed
        runAction(() -> addDrink());
    }//GEN-LAST:event_itmAddDrinkActionPerformed

    private void itmAddSideActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_itmAddSideActionPerformed
        runAction(() -> addSide());
    }//GEN-LAST:event_itmAddSideActionPerformed

    private void itmViewOrderActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_itmViewOrderActionPerformed
        runAction(() -> viewOrder());
    }//GEN-LAST:event_itmViewOrderActionPerformed

    private void itmRemoveActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_itmRemoveActionPerformed
        runAction(() -> removeItem());
    }//GEN-LAST:event_itmRemoveActionPerformed

    private void itmPayActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_itmPayActionPerformed
        runAction(() -> payOrder());
    }//GEN-LAST:event_itmPayActionPerformed

    private void itmKitchenOrdersActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_itmKitchenOrdersActionPerformed
        runAction(() -> kitchenOrders());
    }//GEN-LAST:event_itmKitchenOrdersActionPerformed

    private void itmReleaseActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_itmReleaseActionPerformed
        runAction(() -> releaseTable());
    }//GEN-LAST:event_itmReleaseActionPerformed

    private void itmDrinksActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_itmDrinksActionPerformed
        runAction(() -> manageDrinks());
    }//GEN-LAST:event_itmDrinksActionPerformed

    private void itmUsersActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_itmUsersActionPerformed
        runAction(() -> manageUsers());
    }//GEN-LAST:event_itmUsersActionPerformed

    private void itmSalesActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_itmSalesActionPerformed
        runAction(() -> sales(false));
    }//GEN-LAST:event_itmSalesActionPerformed

    private void itmReportActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_itmReportActionPerformed
        runAction(() -> sales(true));
    }//GEN-LAST:event_itmReportActionPerformed

    private void itmEndDayActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_itmEndDayActionPerformed
        runAction(() -> endDay());
    }//GEN-LAST:event_itmEndDayActionPerformed

    private void itmGuideActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_itmGuideActionPerformed
        guide();
    }//GEN-LAST:event_itmGuideActionPerformed

    private void itmAboutActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_itmAboutActionPerformed
        about();
    }//GEN-LAST:event_itmAboutActionPerformed

    //GEN-BEGIN:variables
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
    private javax.swing.JMenuItem itmAddExtra;
    private javax.swing.JMenuItem itmAddDrink;
    private javax.swing.JMenuItem itmAddSide;
    private javax.swing.JMenuItem itmViewOrder;
    private javax.swing.JMenuItem itmRemove;
    private javax.swing.JMenuItem itmPay;
    private javax.swing.JMenu mnuKitchen;
    private javax.swing.JMenuItem itmKitchenOrders;
    private javax.swing.JMenuItem itmRelease;
    private javax.swing.JMenu mnuAdmin;
    private javax.swing.JMenuItem itmDrinks;
    private javax.swing.JMenuItem itmUsers;
    private javax.swing.JMenuItem itmSales;
    private javax.swing.JMenuItem itmReport;
    private javax.swing.JMenuItem itmEndDay;
    private javax.swing.JMenu mnuHelp;
    private javax.swing.JMenuItem itmGuide;
    private javax.swing.JMenuItem itmAbout;
    //GEN-END:variables
}
