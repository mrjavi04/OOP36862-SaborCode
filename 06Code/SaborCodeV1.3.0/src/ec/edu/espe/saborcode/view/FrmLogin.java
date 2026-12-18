package ec.edu.espe.saborcode.view;

import ec.edu.espe.saborcode.model.Manager;
import java.util.Arrays;
import javax.swing.JOptionPane;

/**
 * SaborCodeV1.3.0
 * @author Anghelo Suntaxi, Daniel Sangoquiza, Denis Paucar, Codex, @ESPE
 */
public class FrmLogin extends javax.swing.JFrame {
    public FrmLogin() {
        initComponents();
        setLocationRelativeTo(null);
        setResizable(false);
        getRootPane().setDefaultButton(btnLogin);
    }

    @SuppressWarnings("unchecked")

    private void initComponents() {//GEN-BEGIN:initComponents
        lblTitle = new javax.swing.JLabel();
        lblInfo = new javax.swing.JLabel();
        lblUser = new javax.swing.JLabel();
        txtUser = new javax.swing.JTextField();
        lblPassword = new javax.swing.JLabel();
        txtPassword = new javax.swing.JPasswordField();
        btnLogin = new javax.swing.JButton();
        btnExit = new javax.swing.JButton();
        btnCustomer = new javax.swing.JButton();
        setDefaultCloseOperation(javax.swing.WindowConstants.EXIT_ON_CLOSE);
        setTitle("SaborCodeV1.3.0 - Acceso");
        lblTitle.setText("SaborCodeV1.3.0");
        lblTitle.setFont(new java.awt.Font("SansSerif", 1, 28));
        lblTitle.setHorizontalAlignment(0);
        lblInfo.setText("Iniciar sesión");
        lblInfo.setHorizontalAlignment(0);
        lblUser.setText("Usuario");
        txtUser.setColumns(18);
        lblPassword.setText("Contraseña");
        txtPassword.setColumns(18);
        btnLogin.setText("Ingresar");
        btnLogin.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                btnLoginActionPerformed(evt);
            }
        });
        btnExit.setText("Salir");
        btnExit.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                btnExitActionPerformed(evt);
            }
        });
        btnCustomer.setText("Ingresar como comensal");
        btnCustomer.addActionListener(new java.awt.event.ActionListener() { public void actionPerformed(java.awt.event.ActionEvent evt) { btnCustomerActionPerformed(evt); } });
        javax.swing.GroupLayout layout = new javax.swing.GroupLayout(getContentPane());
        getContentPane().setLayout(layout);
        layout.setHorizontalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(layout.createSequentialGroup().addGap(24).addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                .addComponent(btnCustomer, javax.swing.GroupLayout.PREFERRED_SIZE, 360, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addComponent(lblTitle, javax.swing.GroupLayout.PREFERRED_SIZE, 360, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addComponent(lblInfo, javax.swing.GroupLayout.PREFERRED_SIZE, 360, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addGroup(layout.createSequentialGroup().addComponent(lblUser, javax.swing.GroupLayout.PREFERRED_SIZE, 110, javax.swing.GroupLayout.PREFERRED_SIZE).addGap(8).addComponent(txtUser, javax.swing.GroupLayout.PREFERRED_SIZE, 242, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addGroup(layout.createSequentialGroup().addComponent(lblPassword, javax.swing.GroupLayout.PREFERRED_SIZE, 110, javax.swing.GroupLayout.PREFERRED_SIZE).addGap(8).addComponent(txtPassword, javax.swing.GroupLayout.PREFERRED_SIZE, 242, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addGroup(layout.createSequentialGroup().addComponent(btnLogin, javax.swing.GroupLayout.PREFERRED_SIZE, 176, javax.swing.GroupLayout.PREFERRED_SIZE).addGap(8).addComponent(btnExit, javax.swing.GroupLayout.PREFERRED_SIZE, 176, javax.swing.GroupLayout.PREFERRED_SIZE))).addGap(24))
        );
        layout.setVerticalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(layout.createSequentialGroup().addGap(24)
            .addComponent(lblTitle, javax.swing.GroupLayout.PREFERRED_SIZE, 42, javax.swing.GroupLayout.PREFERRED_SIZE)
            .addGap(12)
            .addComponent(lblInfo, javax.swing.GroupLayout.PREFERRED_SIZE, 24, javax.swing.GroupLayout.PREFERRED_SIZE)
            .addGap(12)
            .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING).addComponent(lblUser, javax.swing.GroupLayout.PREFERRED_SIZE, 28, javax.swing.GroupLayout.PREFERRED_SIZE).addComponent(txtUser, javax.swing.GroupLayout.PREFERRED_SIZE, 28, javax.swing.GroupLayout.PREFERRED_SIZE))
            .addGap(12)
            .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING).addComponent(lblPassword, javax.swing.GroupLayout.PREFERRED_SIZE, 28, javax.swing.GroupLayout.PREFERRED_SIZE).addComponent(txtPassword, javax.swing.GroupLayout.PREFERRED_SIZE, 28, javax.swing.GroupLayout.PREFERRED_SIZE))
            .addGap(12)
            .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING).addComponent(btnLogin, javax.swing.GroupLayout.PREFERRED_SIZE, 34, javax.swing.GroupLayout.PREFERRED_SIZE).addComponent(btnExit, javax.swing.GroupLayout.PREFERRED_SIZE, 34, javax.swing.GroupLayout.PREFERRED_SIZE)).addGap(10).addComponent(btnCustomer, javax.swing.GroupLayout.PREFERRED_SIZE, 34, javax.swing.GroupLayout.PREFERRED_SIZE).addGap(24))
        );
        pack();
    }//GEN-END:initComponents

    private void btnLoginActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_btnLoginActionPerformed
        submit();
    }//GEN-LAST:event_btnLoginActionPerformed

    private void btnExitActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_btnExitActionPerformed
        dispose();
    }//GEN-LAST:event_btnExitActionPerformed

    private void btnCustomerActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_btnCustomerActionPerformed
        selectCustomerTable();
    }//GEN-LAST:event_btnCustomerActionPerformed

    private int failures;
    private long retryAt;

    private boolean available() {
        if (System.currentTimeMillis() >= retryAt) return true;
        JOptionPane.showMessageDialog(this, "Espere 30 segundos antes de reintentar.");
        return false;
    }

    private void failed() {
        if (++failures >= 3) { retryAt = System.currentTimeMillis() + 30_000; failures = 0; }
    }

    private void selectCustomerTable() {
        if (!available()) return;
        try {
            java.util.List<ec.edu.espe.saborcode.model.Table> tables = ec.edu.espe.saborcode.dao.RestaurantDAO.loadCloudTables();
            javax.swing.JPanel panel = new javax.swing.JPanel(new java.awt.GridLayout(0, 3, 8, 8));
            javax.swing.JDialog dialog = new javax.swing.JDialog(this, "Seleccione su mesa", true);
            for (var table : tables) {
                boolean free = table.getCurrentOrder() == null;
                javax.swing.JButton button = new javax.swing.JButton("Mesa " + table.getTableNumber()
                        + (free ? " - Libre" : " - " + table.getStatus()));
                button.setEnabled(!free && !table.getCurrentOrder().isPaid());
                button.addActionListener(event -> enterCustomerTable(dialog, table.getTableNumber()));
                panel.add(button);
            }
            if (tables.isEmpty() || tables.stream().noneMatch(t -> t.getCurrentOrder() != null && !t.getCurrentOrder().isPaid())) {
                panel.add(new javax.swing.JLabel("Solicite al mesero abrir su mesa."));
            }
            javax.swing.JScrollPane scroll = new javax.swing.JScrollPane(panel);
            scroll.setPreferredSize(new java.awt.Dimension(600, Math.min(400, Math.max(120, ((tables.size() + 2) / 3) * 48))));
            dialog.add(scroll, java.awt.BorderLayout.CENTER);
            javax.swing.JButton refresh = new javax.swing.JButton("Actualizar mesas");
            refresh.addActionListener(event -> {
                dialog.dispose();
                javax.swing.SwingUtilities.invokeLater(this::selectCustomerTable);
            });
            dialog.add(refresh, java.awt.BorderLayout.SOUTH);
            dialog.pack();
            dialog.setLocationRelativeTo(this);
            dialog.setDefaultCloseOperation(javax.swing.WindowConstants.DISPOSE_ON_CLOSE);
            dialog.setVisible(true);
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, ec.edu.espe.saborcode.util.UiMessages.error(ex), "Acceso comensal", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void enterCustomerTable(javax.swing.JDialog dialog, int tableNumber) {
        if (!available()) return;
        javax.swing.JPasswordField code = new javax.swing.JPasswordField(20);
        if (JOptionPane.showConfirmDialog(dialog, new Object[]{"Código entregado por el mesero:", code},
                "Mesa " + tableNumber, JOptionPane.OK_CANCEL_OPTION) != JOptionPane.OK_OPTION) return;
        char[] value = code.getPassword();
        try {
            Manager.Session session = Manager.loginDiner(tableNumber, new String(value));
            failures = 0;
            dialog.dispose();
            new FrmMain(session).setVisible(true);
            dispose();
        } catch (Exception ex) {
            failed();
            JOptionPane.showMessageDialog(dialog, ec.edu.espe.saborcode.util.UiMessages.error(ex), "Mesa no disponible", JOptionPane.WARNING_MESSAGE);
        } finally {
            Arrays.fill(value, '\0');
        }
    }

    private void submit() {
        if (!available() || !btnLogin.isEnabled()) return;
        String user = txtUser.getText().trim();
        char[] password = txtPassword.getPassword();
        txtPassword.setText("");
        btnLogin.setEnabled(false);
        btnCustomer.setEnabled(false);
        lblInfo.setText("Verificando credenciales...");
        new javax.swing.SwingWorker<Manager.Session, Void>() {
            protected Manager.Session doInBackground() throws Exception {
                try { return Manager.login(user, password); }
                finally { Arrays.fill(password, '\0'); }
            }
            protected void done() {
                if (!isDisplayable()) return;
                btnLogin.setEnabled(true);
                btnCustomer.setEnabled(true);
                lblInfo.setText("Iniciar sesión");
                try {
                    Manager.Session session = get();
                    if (session == null) {
                        failed();
                        JOptionPane.showMessageDialog(FrmLogin.this, "Usuario o contraseña incorrectos, o cuenta temporalmente bloqueada.");
                    } else {
                        failures = 0;
                        new FrmMain(session).setVisible(true);
                        dispose();
                    }
                } catch (Exception ex) {
                    JOptionPane.showMessageDialog(FrmLogin.this, ec.edu.espe.saborcode.util.UiMessages.error(ex.getCause() == null ? ex : ex.getCause()), "Error", JOptionPane.ERROR_MESSAGE);
                }
            }
        }.execute();
    }

    //GEN-BEGIN:variables
    private javax.swing.JLabel lblTitle;
    private javax.swing.JLabel lblInfo;
    private javax.swing.JLabel lblUser;
    private javax.swing.JTextField txtUser;
    private javax.swing.JLabel lblPassword;
    private javax.swing.JPasswordField txtPassword;
    private javax.swing.JButton btnLogin;
    private javax.swing.JButton btnExit;
    private javax.swing.JButton btnCustomer;
    //GEN-END:variables
}
