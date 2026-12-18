package ec.edu.espe.saborcode.view;

import ec.edu.espe.saborcode.controller.MenuController;
import ec.edu.espe.saborcode.controller.OrderController;
import ec.edu.espe.saborcode.model.CartLine;
import ec.edu.espe.saborcode.model.Order;
import ec.edu.espe.saborcode.model.OrderCart;
import ec.edu.espe.saborcode.model.StorageKeys;
import ec.edu.espe.saborcode.util.UiMessages;
import java.awt.BorderLayout;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CancellationException;
import java.util.function.Consumer;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.ListSelectionModel;
import javax.swing.table.DefaultTableModel;


/**
 * SaborCodeV1.4.0
 * @author Anghelo Suntaxi, Daniel Sangoquiza, Denis Paucar, Codex, @ESPE
 */
final class CartDialog {
    private final JFrame owner;
    private final OrderController orderController;
    private final CartProductSelector selector = new CartProductSelector();

    CartDialog(JFrame owner, OrderController orderController) {
        this.owner = owner;
        this.orderController = orderController;
    }

    private String money(double value) {
        return String.format(Locale.US, "$%.2f", value);
    }

    void show(Order account, MenuController c, Consumer<String> onSubmitted) {
        OrderCart cart = new OrderCart();
        JDialog dialog = new JDialog(owner, "Realizar pedido — Mesa " + account.getTableNumber(), true);
        dialog.setDefaultCloseOperation(JDialog.DO_NOTHING_ON_CLOSE);
        DefaultTableModel model = new DefaultTableModel(new String[] {
            "Cantidad", "Producto y personalización", "Subtotal"
        }, 0) {
            public boolean isCellEditable(int r, int col) {
                return false;
            }
        };
        JTable table = new JTable(model);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.getColumnModel().getColumn(0).setPreferredWidth(75);
        table.getColumnModel().getColumn(1).setPreferredWidth(570);
        table.getColumnModel().getColumn(2).setPreferredWidth(100);
        JLabel total = new JLabel(" ");
        JButton send = new JButton("Confirmar y enviar pedido"), remove = new JButton("Quitar"), edit = new JButton("Cambiar cantidad / personalizar"), detail = new JButton("Ver detalle"), cancel = new JButton("Cancelar");
        Runnable render = () -> {
            model.setRowCount(0);
            for (CartLine line : cart.lines()) {
                model.addRow(new Object[] {
                    line.quantity(), line.label().replace('\n', ' '), money(line.subtotal())
                });
            }
            double amount = cart.subtotal().doubleValue();
            total.setText("Total nuevo pedido: " + money(amount) + " | Cuenta previa: " + money(account.calculateTotal()));
            send.setEnabled(!cart.isEmpty());
            remove.setEnabled(false);
            edit.setEnabled(false);
            detail.setEnabled(false);
        };
        JPanel top = new JPanel();
        String[] kinds = {
            StorageKeys.DETAILS, StorageKeys.DRINKS, StorageKeys.EXTRA_PORTIONS, StorageKeys.SIDES
        }, names = {
            "Agregar plato", "Agregar bebida", "Agregar extra", "Agregar acompañamiento"
        };
        for (int i = 0; i<kinds.length; i++) {
            String kind = kinds[i];
            JButton button = new JButton(names[i]);
            button.addActionListener(e -> {
                try {
                    cart.add(selector.selectLine(dialog, c, kind, null));
                    render.run();
                } catch (CancellationException ignored) {
                } catch (Exception ex) {
                    JOptionPane.showMessageDialog(dialog, UiMessages.error(ex));
                }
            });
            top.add(button);
        }
        table.getSelectionModel().addListSelectionListener(e -> {
            boolean selected = table.getSelectedRow() >= 0;
            remove.setEnabled(selected);
            edit.setEnabled(selected);
            detail.setEnabled(selected);
        });
        remove.addActionListener(e -> {
            int i = table.getSelectedRow();
            if (i >= 0) {
                cart.remove(i);
                render.run();
            }
        });
        edit.addActionListener(e -> {
            int i = table.getSelectedRow();
            if (i >= 0) {
                try {
                    CartLine line = cart.get(i);
                    cart.replace(i, selector.selectLine(dialog, c, line.kind(), line));
                    render.run();
                } catch (CancellationException ignored) {
                } catch (Exception ex) {
                    JOptionPane.showMessageDialog(dialog, UiMessages.error(ex));
                }
            }
        });
        detail.addActionListener(e -> {
            int i = table.getSelectedRow();
            if (i >= 0) {
                JTextArea area = new JTextArea(cart.get(i).label(), 10, 48);
                area.setEditable(false);
                area.setLineWrap(true);
                area.setWrapStyleWord(true);
                JOptionPane.showMessageDialog(dialog, new JScrollPane(area), "Detalle del producto", JOptionPane.PLAIN_MESSAGE);
            }
        });
        Runnable discard = () -> {
            if (cart.isEmpty() || JOptionPane.showConfirmDialog(dialog, "¿Descartar productos sin enviar?", "Confirmar", JOptionPane.YES_NO_OPTION) == JOptionPane.YES_OPTION) {
                dialog.dispose();
            }
        };
        cancel.addActionListener(e -> discard.run());
        dialog.addWindowListener(new WindowAdapter() {
            public void windowClosing(WindowEvent e) {
                discard.run();
            }
        });
        send.addActionListener(e -> {
            send.setEnabled(false);
            try {
                int ticket = orderController.submit(account.getId(), cart.lines());
                dialog.dispose();
                onSubmitted.accept("Orden #" + String.format("%04d", ticket) + " enviada a cocina.\nMesa " + account.getTableNumber() + ".\nPuede realizar otro pedido cuando lo desee.");
            } catch (Exception ex) {
                JOptionPane.showMessageDialog(dialog, UiMessages.error(ex), "No se envió el pedido", JOptionPane.ERROR_MESSAGE);
                send.setEnabled(true);
            }
        });
        JPanel bottom = new JPanel(new BorderLayout());
        JPanel buttons = new JPanel();
        for (JButton b : List.of(detail, edit, remove, cancel, send)) {
            buttons.add(b);
        }
        bottom.add(total, BorderLayout.NORTH);
        bottom.add(buttons, BorderLayout.SOUTH);
        dialog.add(top, BorderLayout.NORTH);
        dialog.add(new JScrollPane(table), BorderLayout.CENTER);
        dialog.add(bottom, BorderLayout.SOUTH);
        dialog.setSize(920, 460);
        dialog.setLocationRelativeTo(owner);
        render.run();
        dialog.setVisible(true);
    }
}
