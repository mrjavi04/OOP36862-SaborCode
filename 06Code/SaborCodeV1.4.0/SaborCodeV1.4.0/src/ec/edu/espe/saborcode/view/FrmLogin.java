package ec.edu.espe.saborcode.view;

import ec.edu.espe.saborcode.dao.RestaurantDAO;
import ec.edu.espe.saborcode.model.Manager;
import ec.edu.espe.saborcode.model.Table;
import ec.edu.espe.saborcode.util.UiMessages;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GridLayout;
import java.awt.event.ActionEvent;
import java.util.Arrays;
import java.util.List;
import javax.swing.AbstractAction;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextField;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import javax.swing.WindowConstants;
import javax.swing.undo.UndoManager;

/**
 * SaborCodeV1.4.0
 * @author Anghelo Suntaxi, Daniel Sangoquiza, Denis Paucar, Codex, @ESPE
 */
public class FrmLogin extends JFrame {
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
        setTitle("SaborCodeV1.4.0 - Acceso");
        lblTitle.setText("SaborCodeV1.4.0");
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

    private void btnLoginActionPerformed(ActionEvent evt) {//GEN-FIRST:event_btnLoginActionPerformed
        submit();
    }//GEN-LAST:event_btnLoginActionPerformed

    private void btnExitActionPerformed(ActionEvent evt) {//GEN-FIRST:event_btnExitActionPerformed
        dispose();
    }//GEN-LAST:event_btnExitActionPerformed

    private void btnCustomerActionPerformed(ActionEvent evt) {//GEN-FIRST:event_btnCustomerActionPerformed
        selectCustomerTable();
    }//GEN-LAST:event_btnCustomerActionPerformed

    private int failures;
    private long retryAt;

    private boolean available() {
        if (System.currentTimeMillis() >= retryAt) {
            return true;
        }
        JOptionPane.showMessageDialog(this, "Espere 30 segundos antes de reintentar.");
        return false;
    }

    private void failed() {
        if (++failures >= 3) { retryAt = System.currentTimeMillis()  +  30_000;
            failures = 0; }
    }

    private void selectCustomerTable() {
        if (!available()) {
            return;
        }
        try {
            List<Table> tables = RestaurantDAO.loadCloudTables();
            JPanel panel = new JPanel(new GridLayout(0, 3, 8, 8));
            JDialog dialog = new JDialog(this, "Seleccione su mesa", true);
            for (var table : tables) {
                boolean free = table.getCurrentOrder() == null;
                JButton button = new JButton("Mesa "  +  table.getTableNumber()
                         +  (free ? " - Libre" : " - "  +  table.getStatus()));
                button.setEnabled(!free && !table.getCurrentOrder().isPaid());
                button.addActionListener(event -> enterCustomerTable(dialog, table.getTableNumber()));
                panel.add(button);
            }
            if (tables.isEmpty() || tables.stream().noneMatch(t -> t.getCurrentOrder() != null && !t.getCurrentOrder().isPaid())) {
                panel.add(new JLabel("Solicite al mesero abrir su mesa."));
            }
            JScrollPane scroll = new JScrollPane(panel);
            scroll.setPreferredSize(new Dimension(600, Math.min(400, Math.max(120, ((tables.size()  +  2) / 3) * 48))));
            dialog.add(scroll, BorderLayout.CENTER);
            JButton refresh = new JButton("Actualizar mesas");
            refresh.addActionListener(event -> {
                dialog.dispose();
                SwingUtilities.invokeLater(this::selectCustomerTable);
            });
            dialog.add(refresh, BorderLayout.SOUTH);
            dialog.pack();
            dialog.setLocationRelativeTo(this);
            dialog.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
            dialog.setVisible(true);
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, UiMessages.error(ex), "Acceso comensal", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void enterCustomerTable(JDialog dialog, int tableNumber) {
        if (!available()) {
            return;
        }
        JTextField code = new JTextField(12);
        code.setHorizontalAlignment(JTextField.CENTER);
        code.setFont(new Font(Font.MONOSPACED, Font.BOLD, 24));
        UndoManager undo = new UndoManager();
        code.getDocument().addUndoableEditListener(undo);
        code.getInputMap().put(KeyStroke.getKeyStroke("control Z"), "undoCode");
        code.getInputMap().put(KeyStroke.getKeyStroke("meta Z"), "undoCode");
        code.getActionMap().put("undoCode", new AbstractAction() {
            @Override public void actionPerformed(ActionEvent event) {
                if (undo.canUndo()) {
                    undo.undo();
                }
            }
        });
        JButton paste = new JButton("Pegar código");
        paste.addActionListener(event -> code.paste());
        if (JOptionPane.showConfirmDialog(dialog, new Object[]{"Ingrese los seis dígitos entregados por el mesero:", code, paste},
                "Mesa "  +  tableNumber, JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE) != JOptionPane.OK_OPTION) {
            return;
        }
        String value = code.getText().trim();
        if (!value.matches("[0-9]{6}")) {
            JOptionPane.showMessageDialog(dialog, "Ingrese un código de seis dígitos.", "Código inválido", JOptionPane.WARNING_MESSAGE);
            return;
        }
        try {
            Manager.Session session = Manager.loginDiner(tableNumber, value);
            failures = 0;
            dialog.dispose();
            new FrmMain(session).setVisible(true);
            dispose();
        } catch (Exception ex) {
            failed();
            JOptionPane.showMessageDialog(dialog, UiMessages.error(ex), "Mesa no disponible", JOptionPane.WARNING_MESSAGE);
        }
    }

    private void submit() {
        if (!available() || !btnLogin.isEnabled()) {
            return;
        }
        String user = txtUser.getText().trim();
        char[] password = txtPassword.getPassword();
        txtPassword.setText("");
        btnLogin.setEnabled(false);
        btnCustomer.setEnabled(false);
        lblInfo.setText("Verificando credenciales...");
        new SwingWorker<Manager.Session, Void>() {
            protected Manager.Session doInBackground() throws Exception {
                try { return Manager.login(user, password); }
                finally { Arrays.fill(password, '\0'); }
            }
            protected void done() {
                if (!isDisplayable()) {
                    return;
                }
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
                    JOptionPane.showMessageDialog(FrmLogin.this, UiMessages.error(ex.getCause() == null ? ex : ex.getCause()), "Error", JOptionPane.ERROR_MESSAGE);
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
