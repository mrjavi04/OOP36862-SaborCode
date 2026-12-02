package ec.edu.espe.saborcode.view;

import ec.edu.espe.saborcode.model.Credentials;
import java.awt.GridLayout;
import java.util.Arrays;
import java.util.Scanner;
import javax.swing.*;

public class Login {
    public static boolean show(Credentials credentials, Scanner scanner, boolean console) throws Exception {
        if (console) {
            return authenticate(credentials, scanner, true);
        }
        boolean[] result = {false};
        Exception[] error = {null};
        SwingUtilities.invokeAndWait(() -> {
            try {
                result[0] = authenticate(credentials, scanner, false);
            } catch (Exception e) {
                error[0] = e;
            }
        });
        if (error[0] != null) {
            throw error[0];
        }
        return result[0];
    }

    private static boolean authenticate(Credentials credentials, Scanner scanner, boolean console) throws Exception {
        if (!credentials.exists()) {
            while (true) {
                Entry entry = readEntry(scanner, console, true);
                if (entry == null) return false;
                try {
                    if (!Arrays.equals(entry.password(), entry.confirmation())) {
                        message(console, "Las claves no coinciden.");
                    } else {
                        credentials.register(entry.username(), entry.password());
                        message(console, "Cuenta creada. Inicie sesion.");
                        break;
                    }
                } catch (IllegalArgumentException e) {
                    message(console, e.getMessage());
                } finally {
                    entry.clear();
                }
            }
        }
        for (int attempt = 0; attempt < 3; attempt++) {
            Entry entry = readEntry(scanner, console, false);
            if (entry == null) return false;
            try {
                if (credentials.authenticate(entry.username(), entry.password())) {
                    message(console, "Acceso concedido.");
                    return true;
                }
                message(console, "Usuario o clave incorrectos.");
            } finally {
                entry.clear();
            }
        }
        message(console, "Limite de intentos alcanzado.");
        return false;
    }

    private static Entry readEntry(Scanner scanner, boolean console, boolean register) {
        String title = register ? "Crear cuenta inicial (minimo 8 caracteres)" : "Iniciar sesion";
        if (console) {
            System.out.println(title);
            System.out.print("Usuario (vacio para salir): ");
            if (!scanner.hasNextLine()) return null;
            String name = scanner.nextLine().trim();
            if (name.isEmpty()) return null;
            char[] password = readPassword(scanner, "Clave: ");
            char[] confirmation = register ? readPassword(scanner, "Confirmar clave: ") : new char[0];
            return new Entry(name, password, confirmation);
        }
        JTextField username = new JTextField(20);
        JPasswordField password = new JPasswordField(20);
        JPasswordField confirmation = new JPasswordField(20);
        JPanel panel = new JPanel(new GridLayout(0, 2, 8, 8));
        panel.add(new JLabel("Usuario:"));
        panel.add(username);
        panel.add(new JLabel("Clave:"));
        panel.add(password);
        if (register) {
            panel.add(new JLabel("Confirmar clave:"));
            panel.add(confirmation);
        }
        int choice = JOptionPane.showConfirmDialog(null, panel, title, JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
        Entry entry = new Entry(username.getText().trim(), password.getPassword(), confirmation.getPassword());
        password.setText("");
        confirmation.setText("");
        if (choice == JOptionPane.OK_OPTION) return entry;
        entry.clear();
        return null;
    }

    private static char[] readPassword(Scanner scanner, String prompt) {
        if (System.console() != null) {
            char[] password = System.console().readPassword("%s", prompt);
            return password == null ? new char[0] : password;
        }
        System.out.print(prompt);
        return scanner.hasNextLine() ? scanner.nextLine().toCharArray() : new char[0];
    }

    private static void message(boolean console, String text) {
        if (console) System.out.println(text);
        else JOptionPane.showMessageDialog(null, text);
    }

    private record Entry(String username, char[] password, char[] confirmation) {
        void clear() {
            Arrays.fill(password, '\0');
            Arrays.fill(confirmation, '\0');
        }
    }
}
