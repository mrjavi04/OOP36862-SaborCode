package ec.edu.espe.saborcode.view;

import ec.edu.espe.saborcode.model.Manager;
import java.util.Arrays;
import javax.swing.JOptionPane;
import javax.swing.table.DefaultTableModel;
import org.bson.Document;

/**
 *
 * @author Anghelo Suntaxi, Daniel Sangoquiza, Denis Paucar, Codex, @ESPE
 */
public class FrmUsers extends javax.swing.JFrame {
    private final Manager.Session session;

    public FrmUsers() {
        this(null);
    }

    public FrmUsers(Manager.Session session) {
        this.session = session;
        initComponents();
        setLocationRelativeTo(null);
        tblUsers.setSelectionMode(javax.swing.ListSelectionModel.SINGLE_SELECTION);
        tblUsers.getSelectionModel().addListSelectionListener(e -> {
            int row = tblUsers.getSelectedRow();
            if (!e.getValueIsAdjusting() && row >= 0) {
                txtUser.setText(String.valueOf(tblUsers.getValueAt(row, 0)));
                cmbRole.setSelectedItem(tblUsers.getValueAt(row, 1));
                txtPassword.setText("");
            }
        });
        if (session != null) runAction("read");
    }

    @SuppressWarnings("unchecked")
    private void initComponents() {//GEN-BEGIN:initComponents
        lblTitle = new javax.swing.JLabel();
        lblUser = new javax.swing.JLabel();
        txtUser = new javax.swing.JTextField();
        lblRole = new javax.swing.JLabel();
        cmbRole = new javax.swing.JComboBox<String>();
        lblPassword = new javax.swing.JLabel();
        txtPassword = new javax.swing.JPasswordField();
        btnCreate = new javax.swing.JButton();
        btnRead = new javax.swing.JButton();
        btnRole = new javax.swing.JButton();
        btnPassword = new javax.swing.JButton();
        btnState = new javax.swing.JButton();
        scrollUsers = new javax.swing.JScrollPane();
        tblUsers = new javax.swing.JTable();
        lblStatus = new javax.swing.JLabel();
        btnClear = new javax.swing.JButton();
        btnBack = new javax.swing.JButton();
        setDefaultCloseOperation(javax.swing.WindowConstants.DISPOSE_ON_CLOSE);
        setTitle("SaborCodeV1.1.0 - Gestión de usuarios");
        lblTitle.setText("Gestión de usuarios");
        lblTitle.setFont(new java.awt.Font("SansSerif", 1, 25));
        lblUser.setText("Usuario");
        lblRole.setText("Rol");
        lblPassword.setText("Nueva clave");
        cmbRole.setModel(new javax.swing.DefaultComboBoxModel<>(new String[] {"EMPLOYEE", "ADMIN"}));
        btnCreate.setText("Crear");
        btnCreate.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                btnCreateActionPerformed(evt);
            }
        });
        btnRead.setText("Mostrar");
        btnRead.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                btnReadActionPerformed(evt);
            }
        });
        btnRole.setText("Cambiar rol");
        btnRole.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                btnRoleActionPerformed(evt);
            }
        });
        btnPassword.setText("Nueva clave");
        btnPassword.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                btnPasswordActionPerformed(evt);
            }
        });
        btnState.setText("Estado");
        btnState.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                btnStateActionPerformed(evt);
            }
        });
        tblUsers.setModel(new javax.swing.table.DefaultTableModel(new Object[][] {}, new String[] {"Usuario", "Rol", "Activo"}) {
            public boolean isCellEditable(int row, int column) { return false; }
            public Class<?> getColumnClass(int column) { return new Class<?>[] {String.class, String.class, Boolean.class}[column]; }
        });
        scrollUsers.setViewportView(tblUsers);
        lblStatus.setText("Seleccione una cuenta o cree una nueva.");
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
                .addGroup(layout.createSequentialGroup().addComponent(lblUser, javax.swing.GroupLayout.PREFERRED_SIZE, 85, javax.swing.GroupLayout.PREFERRED_SIZE).addGap(8).addComponent(txtUser, javax.swing.GroupLayout.PREFERRED_SIZE, 140, javax.swing.GroupLayout.PREFERRED_SIZE).addGap(8).addComponent(lblRole, javax.swing.GroupLayout.PREFERRED_SIZE, 85, javax.swing.GroupLayout.PREFERRED_SIZE).addGap(8).addComponent(cmbRole, javax.swing.GroupLayout.PREFERRED_SIZE, 226, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addGroup(layout.createSequentialGroup().addComponent(lblPassword, javax.swing.GroupLayout.PREFERRED_SIZE, 85, javax.swing.GroupLayout.PREFERRED_SIZE).addGap(8).addComponent(txtPassword, javax.swing.GroupLayout.PREFERRED_SIZE, 467, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addGroup(layout.createSequentialGroup().addComponent(btnCreate, javax.swing.GroupLayout.PREFERRED_SIZE, 105, javax.swing.GroupLayout.PREFERRED_SIZE).addGap(8).addComponent(btnRead, javax.swing.GroupLayout.PREFERRED_SIZE, 105, javax.swing.GroupLayout.PREFERRED_SIZE).addGap(8).addComponent(btnRole, javax.swing.GroupLayout.PREFERRED_SIZE, 105, javax.swing.GroupLayout.PREFERRED_SIZE).addGap(8).addComponent(btnPassword, javax.swing.GroupLayout.PREFERRED_SIZE, 105, javax.swing.GroupLayout.PREFERRED_SIZE).addGap(8).addComponent(btnState, javax.swing.GroupLayout.PREFERRED_SIZE, 108, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addComponent(scrollUsers, javax.swing.GroupLayout.PREFERRED_SIZE, 560, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addComponent(lblStatus, javax.swing.GroupLayout.PREFERRED_SIZE, 560, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addGroup(layout.createSequentialGroup().addComponent(btnClear, javax.swing.GroupLayout.PREFERRED_SIZE, 276, javax.swing.GroupLayout.PREFERRED_SIZE).addGap(8).addComponent(btnBack, javax.swing.GroupLayout.PREFERRED_SIZE, 276, javax.swing.GroupLayout.PREFERRED_SIZE))).addGap(24))
        );
        layout.setVerticalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(layout.createSequentialGroup().addGap(24)
            .addComponent(lblTitle, javax.swing.GroupLayout.PREFERRED_SIZE, 38, javax.swing.GroupLayout.PREFERRED_SIZE)
            .addGap(12)
            .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING).addComponent(lblUser, javax.swing.GroupLayout.PREFERRED_SIZE, 28, javax.swing.GroupLayout.PREFERRED_SIZE).addComponent(txtUser, javax.swing.GroupLayout.PREFERRED_SIZE, 28, javax.swing.GroupLayout.PREFERRED_SIZE).addComponent(lblRole, javax.swing.GroupLayout.PREFERRED_SIZE, 28, javax.swing.GroupLayout.PREFERRED_SIZE).addComponent(cmbRole, javax.swing.GroupLayout.PREFERRED_SIZE, 28, javax.swing.GroupLayout.PREFERRED_SIZE))
            .addGap(12)
            .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING).addComponent(lblPassword, javax.swing.GroupLayout.PREFERRED_SIZE, 28, javax.swing.GroupLayout.PREFERRED_SIZE).addComponent(txtPassword, javax.swing.GroupLayout.PREFERRED_SIZE, 28, javax.swing.GroupLayout.PREFERRED_SIZE))
            .addGap(12)
            .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING).addComponent(btnCreate, javax.swing.GroupLayout.PREFERRED_SIZE, 32, javax.swing.GroupLayout.PREFERRED_SIZE).addComponent(btnRead, javax.swing.GroupLayout.PREFERRED_SIZE, 32, javax.swing.GroupLayout.PREFERRED_SIZE).addComponent(btnRole, javax.swing.GroupLayout.PREFERRED_SIZE, 32, javax.swing.GroupLayout.PREFERRED_SIZE).addComponent(btnPassword, javax.swing.GroupLayout.PREFERRED_SIZE, 32, javax.swing.GroupLayout.PREFERRED_SIZE).addComponent(btnState, javax.swing.GroupLayout.PREFERRED_SIZE, 32, javax.swing.GroupLayout.PREFERRED_SIZE))
            .addGap(12)
            .addComponent(scrollUsers, javax.swing.GroupLayout.PREFERRED_SIZE, 245, javax.swing.GroupLayout.PREFERRED_SIZE)
            .addGap(12)
            .addComponent(lblStatus, javax.swing.GroupLayout.PREFERRED_SIZE, 24, javax.swing.GroupLayout.PREFERRED_SIZE)
            .addGap(12)
            .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING).addComponent(btnClear, javax.swing.GroupLayout.PREFERRED_SIZE, 32, javax.swing.GroupLayout.PREFERRED_SIZE).addComponent(btnBack, javax.swing.GroupLayout.PREFERRED_SIZE, 32, javax.swing.GroupLayout.PREFERRED_SIZE)).addGap(24))
        );
        pack();
    }//GEN-END:initComponents

    private void runAction(String operation) {
        char[] password = txtPassword.getPassword();
        try {
            Manager.requireAdmin(session);
            String user = txtUser.getText().trim();
            String role = (String) cmbRole.getSelectedItem();
            switch (operation) {
                case "create" -> {
                    confirmPassword(password);
                    Manager.createUser(session, user, password, role);
                }
                case "role" -> {
                    if (!confirm("Cambiar el rol de " + user + " a " + role + "?")) return;
                    Manager.changeUserRole(session, user, role);
                }
                case "password" -> {
                    confirmPassword(password);
                    Manager.resetUserPassword(session, user, password);
                }
                case "state" -> {
                    Object selection = JOptionPane.showInputDialog(this, "Estado de " + user, "Estado de cuenta", JOptionPane.QUESTION_MESSAGE, null, new String[]{"Activar", "Desactivar"}, "Activar");
                    if (selection == null) return;
                    if (!confirm(selection + " la cuenta " + user + "?")) return;
                    Manager.setUserActive(session, user, "Activar".equals(selection));
                }
                default -> { }
            }
            showAll();
            if (!"read".equals(operation)) lblStatus.setText("Operación guardada en MongoDB.");
        } catch (java.util.concurrent.CancellationException ex) {
            lblStatus.setText("Operación cancelada.");
        } catch (Exception ex) {
            lblStatus.setText("No se pudo completar la operación.");
            JOptionPane.showMessageDialog(this, ex.getMessage(), "SaborCodeV1.1.0", JOptionPane.ERROR_MESSAGE);
        } finally {
            Arrays.fill(password, '\0');
            txtPassword.setText("");
        }
    }

    private boolean confirm(String message) {
        return JOptionPane.showConfirmDialog(this, message, "Confirmar", JOptionPane.YES_NO_OPTION) == JOptionPane.YES_OPTION;
    }

    private void confirmPassword(char[] password) {
        if (password.length < 12 || password.length > 256) throw new IllegalArgumentException("La clave debe tener entre 12 y 256 caracteres.");
        javax.swing.JPasswordField confirmation = new javax.swing.JPasswordField(20);
        int result = JOptionPane.showConfirmDialog(this, confirmation, "Confirme la nueva contraseña", JOptionPane.OK_CANCEL_OPTION);
        char[] repeated = confirmation.getPassword();
        try {
            if (result != JOptionPane.OK_OPTION) throw new java.util.concurrent.CancellationException();
            if (!Arrays.equals(password, repeated)) throw new IllegalArgumentException("Las contraseñas no coinciden.");
        } finally {
            Arrays.fill(repeated, '\0');
            confirmation.setText("");
        }
    }

    private void showAll() throws java.io.IOException {
        java.util.List<Document> accounts = Manager.listUsers(session);
        DefaultTableModel table = (DefaultTableModel) tblUsers.getModel();
        table.setRowCount(0);
        for (Document account : accounts) {
            table.addRow(new Object[]{account.getString("username"), account.getString("role"), account.get("active")});
        }
        lblStatus.setText(accounts.size() + " cuentas registradas. Clave nueva: mínimo 12 caracteres.");
    }

    private void clearFields() {
        tblUsers.clearSelection();
        txtUser.setText("");
        cmbRole.setSelectedItem(Manager.EMPLOYEE);
        txtPassword.setText("");
    }

    private void btnCreateActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_btnCreateActionPerformed
        runAction("create");
    }//GEN-LAST:event_btnCreateActionPerformed

    private void btnReadActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_btnReadActionPerformed
        runAction("read");
    }//GEN-LAST:event_btnReadActionPerformed

    private void btnRoleActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_btnRoleActionPerformed
        runAction("role");
    }//GEN-LAST:event_btnRoleActionPerformed

    private void btnPasswordActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_btnPasswordActionPerformed
        runAction("password");
    }//GEN-LAST:event_btnPasswordActionPerformed

    private void btnStateActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_btnStateActionPerformed
        runAction("state");
    }//GEN-LAST:event_btnStateActionPerformed

    private void btnClearActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_btnClearActionPerformed
        clearFields();
    }//GEN-LAST:event_btnClearActionPerformed

    private void btnBackActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_btnBackActionPerformed
        dispose();
    }//GEN-LAST:event_btnBackActionPerformed

    //GEN-BEGIN:variables
    private javax.swing.JLabel lblTitle;
    private javax.swing.JLabel lblUser;
    private javax.swing.JTextField txtUser;
    private javax.swing.JLabel lblRole;
    private javax.swing.JComboBox<String> cmbRole;
    private javax.swing.JLabel lblPassword;
    private javax.swing.JPasswordField txtPassword;
    private javax.swing.JButton btnCreate;
    private javax.swing.JButton btnRead;
    private javax.swing.JButton btnRole;
    private javax.swing.JButton btnPassword;
    private javax.swing.JButton btnState;
    private javax.swing.JScrollPane scrollUsers;
    private javax.swing.JTable tblUsers;
    private javax.swing.JLabel lblStatus;
    private javax.swing.JButton btnClear;
    private javax.swing.JButton btnBack;
    //GEN-END:variables
}
