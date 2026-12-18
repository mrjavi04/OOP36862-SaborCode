package ec.edu.espe.saborcode.view;

import java.awt.Component;
import java.awt.Font;
import java.awt.GridLayout;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.SwingConstants;

/**
 * SaborCodeV1.4.0
 * @author Anghelo Suntaxi, Daniel Sangoquiza, Denis Paucar, Codex, @ESPE
 */
final class TableCodeDialog {
    private TableCodeDialog() {
    }

    static void show(Component owner, int table, String code) {
        JPanel panel = new JPanel(new GridLayout(0, 1, 0, 8));
        JLabel title = new JLabel("Mesa "  +  table  +  " — código para el comensal", SwingConstants.CENTER);
        JTextField field = new JTextField(code, 8);
        field.setEditable(false);
        field.setHorizontalAlignment(JTextField.CENTER);
        field.setFont(new Font(Font.MONOSPACED, Font.BOLD, 28));
        JButton copy = new JButton("Copiar código");
        JLabel status = new JLabel("Válido hasta el pago de la cuenta.", SwingConstants.CENTER);
        copy.addActionListener(event -> {
            field.selectAll();
            try {
                field.copy();
                status.setText("Código copiado. Puede pegarlo con Ctrl+V.");
            } catch (IllegalStateException ex) {
                status.setText("No se pudo copiar. Seleccione el código e intente otra vez.");
            }
        });
        panel.add(title);
        panel.add(field);
        panel.add(copy);
        panel.add(status);
        JOptionPane.showMessageDialog(owner, panel, "Código para el comensal", JOptionPane.PLAIN_MESSAGE);
    }

}
