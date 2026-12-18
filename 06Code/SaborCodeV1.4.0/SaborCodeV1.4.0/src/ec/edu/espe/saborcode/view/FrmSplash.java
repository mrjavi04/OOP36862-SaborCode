package ec.edu.espe.saborcode.view;

import ec.edu.espe.saborcode.dao.OperationsDAO;
import ec.edu.espe.saborcode.dao.UserDAO;
import ec.edu.espe.saborcode.model.Manager;
import ec.edu.espe.saborcode.util.MongoDBConnection;
import ec.edu.espe.saborcode.util.UiMessages;
import java.util.Arrays;
import java.util.List;
import javax.swing.JFrame;
import javax.swing.JOptionPane;
import javax.swing.JPasswordField;
import javax.swing.JTextField;
import javax.swing.SwingWorker;
import org.bson.Document;

/**
 * SaborCodeV1.4.0
 * @author Anghelo Suntaxi, Daniel Sangoquiza, Denis Paucar, Codex, @ESPE
 */
public class FrmSplash extends JFrame {
    public FrmSplash() {
        initComponents();
        setLocationRelativeTo(null);
        setResizable(false);
    }

    @SuppressWarnings("unchecked")

    private void initComponents() {//GEN-BEGIN:initComponents
        lblTitle = new javax.swing.JLabel();
        lblSubtitle = new javax.swing.JLabel();
        progressBar = new javax.swing.JProgressBar();
        lblLoading = new javax.swing.JLabel();
        setDefaultCloseOperation(javax.swing.WindowConstants.EXIT_ON_CLOSE);
        setTitle("SaborCodeV1.4.0 - Bienvenida");
        lblTitle.setText("SaborCodeV1.4.0");
        lblTitle.setFont(new java.awt.Font("SansSerif", 1, 28));
        lblTitle.setHorizontalAlignment(0);
        lblSubtitle.setText("Sistema de gestión de restaurante");
        lblSubtitle.setHorizontalAlignment(0);
        progressBar.setStringPainted(true);
        lblLoading.setText("Cargando...");
        lblLoading.setHorizontalAlignment(0);
        javax.swing.GroupLayout layout = new javax.swing.GroupLayout(getContentPane());
        getContentPane().setLayout(layout);
        layout.setHorizontalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(layout.createSequentialGroup().addGap(24).addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                .addComponent(lblTitle, javax.swing.GroupLayout.PREFERRED_SIZE, 420, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addComponent(lblSubtitle, javax.swing.GroupLayout.PREFERRED_SIZE, 420, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addComponent(progressBar, javax.swing.GroupLayout.PREFERRED_SIZE, 420, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addComponent(lblLoading, javax.swing.GroupLayout.PREFERRED_SIZE, 420, javax.swing.GroupLayout.PREFERRED_SIZE)).addGap(24))
        );
        layout.setVerticalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(layout.createSequentialGroup().addGap(24)
            .addComponent(lblTitle, javax.swing.GroupLayout.PREFERRED_SIZE, 42, javax.swing.GroupLayout.PREFERRED_SIZE)
            .addGap(12)
            .addComponent(lblSubtitle, javax.swing.GroupLayout.PREFERRED_SIZE, 28, javax.swing.GroupLayout.PREFERRED_SIZE)
            .addGap(12)
            .addComponent(progressBar, javax.swing.GroupLayout.PREFERRED_SIZE, 28, javax.swing.GroupLayout.PREFERRED_SIZE)
            .addGap(12)
            .addComponent(lblLoading, javax.swing.GroupLayout.PREFERRED_SIZE, 24, javax.swing.GroupLayout.PREFERRED_SIZE).addGap(24))
        );
        pack();
    }//GEN-END:initComponents


    public void start() {
        setVisible(true);
        progressBar.setIndeterminate(true);
        lblLoading.setText("Comprobando conexión a MongoDB...");
        new SwingWorker<Boolean, String>() {
            protected Boolean doInBackground() throws Exception {
                MongoDBConnection.database().runCommand(new Document("ping", 1));
                publish("Preparando colecciones e índices...");
                new OperationsDAO().prepareCollections();
                publish("Consultando usuarios y catálogos...");
                SaborCode.loadMenu();
                return UserDAO.isEmpty();
            }
            protected void process(List<String> steps) { lblLoading.setText(steps.getLast()); }
            protected void done() {
                try {
                    boolean empty = get();
                    progressBar.setIndeterminate(false);
                    progressBar.setValue(100);
                    if (empty) {
                        if (!firstAdmin()) { dispose();
                            return; }
                    }
                    dispose();
                    new FrmLogin().setVisible(true);
                } catch (Exception ex) {
                    progressBar.setIndeterminate(false);
                    Throwable cause = ex.getCause() == null ? ex : ex.getCause();
                    lblLoading.setText("No se pudo inicializar.");
                    if (JOptionPane.showConfirmDialog(FrmSplash.this, UiMessages.error(cause)  +  "\n¿Reintentar?",
                            "Conexión", JOptionPane.YES_NO_OPTION) == JOptionPane.YES_OPTION) {
                        start();
                    }
                    else {
                        dispose();
                    }
                }
            }
        }.execute();
    }

    private boolean firstAdmin() throws Exception {
        JTextField username = new JTextField(18);
        JPasswordField password = new JPasswordField(18), confirmation = new JPasswordField(18);
        while (true) {
            if (JOptionPane.showConfirmDialog(this, new Object[]{"Base sin usuarios. Cree la cuenta inicial autorizada:",
                "Usuario", username, "Contraseña (mínimo 12 caracteres)", password, "Confirmar", confirmation},
                    "Configuración inicial", JOptionPane.OK_CANCEL_OPTION) != JOptionPane.OK_OPTION) {
                return false;
            }
            char[] a = password.getPassword(), b = confirmation.getPassword();
            try {
                if (!Arrays.equals(a, b)) {
                    throw new IllegalArgumentException("Las contraseñas no coinciden.");
                }
                UserDAO.bootstrap(Manager.prepareAdminDocument(username.getText(), a));
                return true;
            } catch (IllegalArgumentException ex) {
                JOptionPane.showMessageDialog(this, ex.getMessage());
            } finally {
                Arrays.fill(a, '\0');
                Arrays.fill(b, '\0');
                password.setText("");
                confirmation.setText("");
            }
        }
    }

    //GEN-BEGIN:variables
    private javax.swing.JLabel lblTitle;
    private javax.swing.JLabel lblSubtitle;
    private javax.swing.JProgressBar progressBar;
    private javax.swing.JLabel lblLoading;
    //GEN-END:variables
}
