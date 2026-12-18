package ec.edu.espe.saborcode.view;

import ec.edu.espe.saborcode.controller.MenuController;
import ec.edu.espe.saborcode.model.CatalogProduct;
import ec.edu.espe.saborcode.model.Drink;
import ec.edu.espe.saborcode.model.Manager;
import ec.edu.espe.saborcode.model.StorageKeys;
import ec.edu.espe.saborcode.service.CatalogService;
import ec.edu.espe.saborcode.util.Money;
import ec.edu.espe.saborcode.util.UiMessages;
import java.awt.event.ActionEvent;
import java.io.IOException;
import java.util.List;
import javax.swing.JFrame;
import javax.swing.JOptionPane;
import javax.swing.table.DefaultTableModel;

/**
 * SaborCodeV1.4.0
 * @author Anghelo Suntaxi, Daniel Sangoquiza, Denis Paucar, Codex, @ESPE
 */
public class FrmDrink extends JFrame {
    private final CatalogService catalogService = new CatalogService();

    private final MenuController menu;
    private final Manager.Session session;

    public FrmDrink() {
        this(new MenuController(), null);
    }

    public FrmDrink(MenuController menu) {
        this(menu, null);
    }

    public FrmDrink(MenuController menu, Manager.Session session) {
        this.session = session;
        this.menu = menu;
        initComponents();
        setLocationRelativeTo(null);
        setResizable(false);
        try {
            if (session != null) {
                showAll();
            }
        } catch (Exception ex) {
            showError(ex);
        }
        tblDrinks.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting() && tblDrinks.getSelectedRow() >= 0) {
                int row = tblDrinks.getSelectedRow();
                txtId.setText(String.valueOf(tblDrinks.getValueAt(row, 0)));
                txtName.setText(String.valueOf(tblDrinks.getValueAt(row, 1)));
                txtPrice.setText(String.valueOf(tblDrinks.getValueAt(row, 2)));
            }
        });
    }

    @SuppressWarnings("unchecked")

    private void initComponents() {//GEN-BEGIN:initComponents
        lblTitle = new javax.swing.JLabel();
        lblId = new javax.swing.JLabel();
        txtId = new javax.swing.JTextField();
        lblPrice = new javax.swing.JLabel();
        txtPrice = new javax.swing.JTextField();
        lblName = new javax.swing.JLabel();
        txtName = new javax.swing.JTextField();
        btnCreate = new javax.swing.JButton();
        btnRead = new javax.swing.JButton();
        btnFind = new javax.swing.JButton();
        btnUpdate = new javax.swing.JButton();
        btnDelete = new javax.swing.JButton();
        scrollDrinks = new javax.swing.JScrollPane();
        tblDrinks = new javax.swing.JTable();
        lblStatus = new javax.swing.JLabel();
        btnClear = new javax.swing.JButton();
        btnBack = new javax.swing.JButton();
        setDefaultCloseOperation(javax.swing.WindowConstants.DISPOSE_ON_CLOSE);
        setTitle("SaborCodeV1.4.0 - Gestión de bebidas");
        lblTitle.setText("Gestión de bebidas");
        lblTitle.setFont(new java.awt.Font("SansSerif", 1, 25));
        lblId.setText("ID");
        lblPrice.setText("Precio ($)");
        lblName.setText("Nombre");
        btnCreate.setText("Crear");
        btnCreate.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                btnCreateActionPerformed(evt);
            }
        });
        btnRead.setText("Mostrar todo");
        btnRead.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                btnReadActionPerformed(evt);
            }
        });
        btnFind.setText("Buscar");
        btnFind.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                btnFindActionPerformed(evt);
            }
        });
        btnUpdate.setText("Actualizar");
        btnUpdate.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                btnUpdateActionPerformed(evt);
            }
        });
        btnDelete.setText("Eliminar");
        btnDelete.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                btnDeleteActionPerformed(evt);
            }
        });
        tblDrinks.setModel(new javax.swing.table.DefaultTableModel(new Object[][] {}, new String[] {"ID", "Nombre", "Precio"}) {
            public boolean isCellEditable(int row, int column) { return false; }
            public Class<?> getColumnClass(int column) { return new Class<?>[] {Integer.class, String.class, Double.class}[column]; }
        });
        scrollDrinks.setViewportView(tblDrinks);
        lblStatus.setText("Seleccione una operación.");
        btnClear.setText("Limpiar campos");
        btnClear.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                btnClearActionPerformed(evt);
            }
        });
        btnBack.setText("Volver");
        btnBack.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                btnBackActionPerformed(evt);
            }
        });
        javax.swing.GroupLayout layout = new javax.swing.GroupLayout(getContentPane());
        getContentPane().setLayout(layout);
        layout.setHorizontalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(layout.createSequentialGroup().addGap(24).addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                .addComponent(lblTitle, javax.swing.GroupLayout.PREFERRED_SIZE, 560, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addGroup(layout.createSequentialGroup().addComponent(lblId, javax.swing.GroupLayout.PREFERRED_SIZE, 85, javax.swing.GroupLayout.PREFERRED_SIZE).addGap(8).addComponent(txtId, javax.swing.GroupLayout.PREFERRED_SIZE, 140, javax.swing.GroupLayout.PREFERRED_SIZE).addGap(8).addComponent(lblPrice, javax.swing.GroupLayout.PREFERRED_SIZE, 85, javax.swing.GroupLayout.PREFERRED_SIZE).addGap(8).addComponent(txtPrice, javax.swing.GroupLayout.PREFERRED_SIZE, 226, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addGroup(layout.createSequentialGroup().addComponent(lblName, javax.swing.GroupLayout.PREFERRED_SIZE, 85, javax.swing.GroupLayout.PREFERRED_SIZE).addGap(8).addComponent(txtName, javax.swing.GroupLayout.PREFERRED_SIZE, 467, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addGroup(layout.createSequentialGroup().addComponent(btnCreate, javax.swing.GroupLayout.PREFERRED_SIZE, 105, javax.swing.GroupLayout.PREFERRED_SIZE).addGap(8).addComponent(btnRead, javax.swing.GroupLayout.PREFERRED_SIZE, 105, javax.swing.GroupLayout.PREFERRED_SIZE).addGap(8).addComponent(btnFind, javax.swing.GroupLayout.PREFERRED_SIZE, 105, javax.swing.GroupLayout.PREFERRED_SIZE).addGap(8).addComponent(btnUpdate, javax.swing.GroupLayout.PREFERRED_SIZE, 105, javax.swing.GroupLayout.PREFERRED_SIZE).addGap(8).addComponent(btnDelete, javax.swing.GroupLayout.PREFERRED_SIZE, 108, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addComponent(scrollDrinks, javax.swing.GroupLayout.PREFERRED_SIZE, 560, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addComponent(lblStatus, javax.swing.GroupLayout.PREFERRED_SIZE, 560, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addGroup(layout.createSequentialGroup().addComponent(btnClear, javax.swing.GroupLayout.PREFERRED_SIZE, 276, javax.swing.GroupLayout.PREFERRED_SIZE).addGap(8).addComponent(btnBack, javax.swing.GroupLayout.PREFERRED_SIZE, 276, javax.swing.GroupLayout.PREFERRED_SIZE))).addGap(24))
        );
        layout.setVerticalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(layout.createSequentialGroup().addGap(24)
            .addComponent(lblTitle, javax.swing.GroupLayout.PREFERRED_SIZE, 38, javax.swing.GroupLayout.PREFERRED_SIZE)
            .addGap(12)
            .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING).addComponent(lblId, javax.swing.GroupLayout.PREFERRED_SIZE, 28, javax.swing.GroupLayout.PREFERRED_SIZE).addComponent(txtId, javax.swing.GroupLayout.PREFERRED_SIZE, 28, javax.swing.GroupLayout.PREFERRED_SIZE).addComponent(lblPrice, javax.swing.GroupLayout.PREFERRED_SIZE, 28, javax.swing.GroupLayout.PREFERRED_SIZE).addComponent(txtPrice, javax.swing.GroupLayout.PREFERRED_SIZE, 28, javax.swing.GroupLayout.PREFERRED_SIZE))
            .addGap(12)
            .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING).addComponent(lblName, javax.swing.GroupLayout.PREFERRED_SIZE, 28, javax.swing.GroupLayout.PREFERRED_SIZE).addComponent(txtName, javax.swing.GroupLayout.PREFERRED_SIZE, 28, javax.swing.GroupLayout.PREFERRED_SIZE))
            .addGap(12)
            .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING).addComponent(btnCreate, javax.swing.GroupLayout.PREFERRED_SIZE, 32, javax.swing.GroupLayout.PREFERRED_SIZE).addComponent(btnRead, javax.swing.GroupLayout.PREFERRED_SIZE, 32, javax.swing.GroupLayout.PREFERRED_SIZE).addComponent(btnFind, javax.swing.GroupLayout.PREFERRED_SIZE, 32, javax.swing.GroupLayout.PREFERRED_SIZE).addComponent(btnUpdate, javax.swing.GroupLayout.PREFERRED_SIZE, 32, javax.swing.GroupLayout.PREFERRED_SIZE).addComponent(btnDelete, javax.swing.GroupLayout.PREFERRED_SIZE, 32, javax.swing.GroupLayout.PREFERRED_SIZE))
            .addGap(12)
            .addComponent(scrollDrinks, javax.swing.GroupLayout.PREFERRED_SIZE, 245, javax.swing.GroupLayout.PREFERRED_SIZE)
            .addGap(12)
            .addComponent(lblStatus, javax.swing.GroupLayout.PREFERRED_SIZE, 24, javax.swing.GroupLayout.PREFERRED_SIZE)
            .addGap(12)
            .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING).addComponent(btnClear, javax.swing.GroupLayout.PREFERRED_SIZE, 32, javax.swing.GroupLayout.PREFERRED_SIZE).addComponent(btnBack, javax.swing.GroupLayout.PREFERRED_SIZE, 32, javax.swing.GroupLayout.PREFERRED_SIZE)).addGap(24))
        );
        pack();
    }//GEN-END:initComponents

    private void btnCreateActionPerformed(ActionEvent evt) {//GEN-FIRST:event_btnCreateActionPerformed
        change("create");
    }//GEN-LAST:event_btnCreateActionPerformed

    private void btnReadActionPerformed(ActionEvent evt) {//GEN-FIRST:event_btnReadActionPerformed
        try {
            showAll();
        } catch (Exception ex) {
            showError(ex);
        }
    }//GEN-LAST:event_btnReadActionPerformed

    private void btnFindActionPerformed(ActionEvent evt) {//GEN-FIRST:event_btnFindActionPerformed
        try {
            find();
        } catch (Exception ex) {
            showError(ex);
        }
    }//GEN-LAST:event_btnFindActionPerformed

    private void btnUpdateActionPerformed(ActionEvent evt) {//GEN-FIRST:event_btnUpdateActionPerformed
        change("update");
    }//GEN-LAST:event_btnUpdateActionPerformed

    private void btnDeleteActionPerformed(ActionEvent evt) {//GEN-FIRST:event_btnDeleteActionPerformed
        change("delete");
    }//GEN-LAST:event_btnDeleteActionPerformed

    private void btnClearActionPerformed(ActionEvent evt) {//GEN-FIRST:event_btnClearActionPerformed
        clearFields();
    }//GEN-LAST:event_btnClearActionPerformed

    private void btnBackActionPerformed(ActionEvent evt) {//GEN-FIRST:event_btnBackActionPerformed
        dispose();
    }//GEN-LAST:event_btnBackActionPerformed

    private int readId() {
        int id = Integer.parseInt(txtId.getText().trim());
        if (id <= 0) {
            throw new IllegalArgumentException("El ID debe ser positivo.");
        }
        return id;
    }

    private double readPrice() {
        return Money.parsePrice(txtPrice.getText());
    }

    private void showAll() throws IOException {
        Manager.requireAdmin(session);
        List<Drink> drinks = menu.readAllDrinks();
        DefaultTableModel model = (DefaultTableModel) tblDrinks.getModel();
        model.setRowCount(0);
        for (Drink drink : drinks) {
            model.addRow(new Object[]{drink.getId(), drink.getName(), drink.getPrice()});
        }
        lblStatus.setText(model.getRowCount()  +  " bebidas registradas.");
    }

    private void find() throws IOException {
        Manager.requireAdmin(session);
        Drink drink = menu.findDrink(readId());
        if (drink == null) {
            lblStatus.setText("Bebida no encontrada.");
            txtName.setText("");
            txtPrice.setText("");
            return;
        }
        txtName.setText(drink.getName());
        txtPrice.setText(String.valueOf(drink.getPrice()));
        lblStatus.setText("Bebida encontrada.");
        for (int i = 0; i < tblDrinks.getRowCount(); i++) {
            if (drink.getId() == (Integer) tblDrinks.getValueAt(i, 0)) {
                tblDrinks.setRowSelectionInterval(i, i);
                break;
            }
        }
    }

    private void change(String operation) {
        try {
            Manager.requireAdmin(session);
            int id = operation.equals("create") ? 0 : readId();
            boolean ok;
            switch (operation) {
                case "create":
                    catalogService.create(session, StorageKeys.DRINKS, new CatalogProduct(id, txtName.getText(), readPrice(), "", 0));
                    ok = true;
                    break;
                case "update":
                    catalogService.update(session, StorageKeys.DRINKS, new CatalogProduct(id, txtName.getText(), readPrice(), "", 0));
                    ok = true;
                    break;
                default:
                    if (JOptionPane.showConfirmDialog(this, "¿Eliminar la bebida "  +  id  +  "?", "Confirmar", JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) {
                        return;
                    }
                    catalogService.deleteProduct(session, StorageKeys.DRINKS, id);
                    ok = true;
            }
            showAll();
            lblStatus.setText(ok ? "Operación realizada correctamente." : operation.equals("create") ? "El ID ya existe." : "Bebida no encontrada.");
            if (ok) {
                clearFields();
            }
        } catch (Exception ex) {
            showError(ex);
        }
    }

    private void clearFields() {
        tblDrinks.clearSelection();
        txtId.setText("");
        txtName.setText("");
        txtPrice.setText("");
    }

    private void showError(Exception ex) {
        String message = ex instanceof NumberFormatException ? "Ingrese un ID entero y un precio numérico válido." : UiMessages.error(ex);
        JOptionPane.showMessageDialog(this, message, "Error", JOptionPane.ERROR_MESSAGE);
    }

    //GEN-BEGIN:variables
    private javax.swing.JLabel lblTitle;
    private javax.swing.JLabel lblId;
    private javax.swing.JTextField txtId;
    private javax.swing.JLabel lblPrice;
    private javax.swing.JTextField txtPrice;
    private javax.swing.JLabel lblName;
    private javax.swing.JTextField txtName;
    private javax.swing.JButton btnCreate;
    private javax.swing.JButton btnRead;
    private javax.swing.JButton btnFind;
    private javax.swing.JButton btnUpdate;
    private javax.swing.JButton btnDelete;
    private javax.swing.JScrollPane scrollDrinks;
    private javax.swing.JTable tblDrinks;
    private javax.swing.JLabel lblStatus;
    private javax.swing.JButton btnClear;
    private javax.swing.JButton btnBack;
    //GEN-END:variables
}
