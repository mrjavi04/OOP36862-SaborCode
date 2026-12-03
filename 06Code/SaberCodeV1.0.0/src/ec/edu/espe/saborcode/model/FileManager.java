/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package ec.edu.espe.saborcode.model;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Properties;
import java.util.Set;
import ec.edu.espe.saborcode.controller.MenuController;
import java.io.FileWriter;
import java.io.IOException;
import java.io.PrintWriter;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 *
 * @author Anghelo Suntaxi, Daniel Sangoquiza, Denis Paucar, Codex, @ESPE
 */
public class FileManager {

    private static final DateTimeFormatter FILE_NAME_FORMATTER =
            DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss");

    public static String exportDailySalesToCSV(List<Order> dailyOrders) {
        String timestamp = LocalDateTime.now().format(FILE_NAME_FORMATTER);
        String filename = "reporte_ventas_" + timestamp + ".csv";

        double totalSales = 0.0;
        double totalTips = 0.0;
        double totalGrand = 0.0;

        try (PrintWriter pw = new PrintWriter(new FileWriter(filename))) {
            pw.println("sep=;");
            pw.println("Orden ID;Mesa;Categoria;Descripcion;Cantidad;Precio Unitario;Subtotal");

            if (dailyOrders != null) {
                for (Order order : dailyOrders) {
                    double sub = order.calculateSubtotal();
                    double tot = order.calculateTotal();
                    double tipAmt = tot - sub;
                    totalSales += sub;
                    totalTips += tipAmt;
                    totalGrand += tot;

                    for (OrderDetail od : order.getDetails()) {
                        pw.println(
                            order.getId() + ";" +
                            order.getTableNumber() + ";" +
                            "Platillo;" +
                            escapeCsv(od.getDish().getName()) + ";" +
                            od.getQuantity() + ";" +
                            String.format("%.2f", od.getDish().getPrice()) + ";" +
                            String.format("%.2f", od.getSubtotal())
                        );
                    }
                    for (ExtraPortion ep : order.getExtraPortions()) {
                        pw.println(
                            order.getId() + ";" +
                            order.getTableNumber() + ";" +
                            "Porcion Extra;" +
                            escapeCsv(ep.getName()) + ";" +
                            ep.getQuantity() + ";" +
                            String.format("%.2f", ep.getPrice()) + ";" +
                            String.format("%.2f", ep.getSubtotal())
                        );
                    }
                    for (Drink d : order.getDrinks()) {
                        pw.println(
                            order.getId() + ";" +
                            order.getTableNumber() + ";" +
                            "Bebida;" +
                            escapeCsv(d.getName()) + ";" +
                            d.getQuantity() + ";" +
                            String.format("%.2f", d.getPrice()) + ";" +
                            String.format("%.2f", d.getSubtotal())
                        );
                    }
                    for (Side s : order.getSides()) {
                        pw.println(
                            order.getId() + ";" +
                            order.getTableNumber() + ";" +
                            "Acompanamiento;" +
                            escapeCsv(s.getName()) + ";" +
                            s.getQuantity() + ";0.00;0.00"
                        );
                    }
                }
            }

            pw.println(";;;;;;");
            pw.println(";;;Total Ventas Sin Propina;;;" + String.format("%.2f", totalSales));
            pw.println(";;;Total Propinas;;;" + String.format("%.2f", totalTips));
            pw.println(";;;Total General del Dia;;;" + String.format("%.2f", totalGrand));

            System.out.println("-> Reporte CSV generado con exito: " + filename);
            return filename;
        } catch (IOException e) {
            System.out.println("-> Error al exportar el reporte CSV: " + e.getMessage());
            return null;
        }
    }

    public static void saveMenuToJson(MenuController menuCtrl) {
        String filename = "menu_saborcode.json";
        try (PrintWriter pw = new PrintWriter(new FileWriter(filename))) {
            pw.println("{");
            
            pw.println("  \"dishes\": [");
            for (int i = 0; i < menuCtrl.getMenu().size(); i++) {
                var d = menuCtrl.getMenu().get(i);
                pw.print("    { \"id\": " + d.getId() + ", \"name\": \"" + escapeJson(d.getName()) + "\", \"price\": " + d.getPrice() + ", \"description\": \"" + escapeJson(d.getDescription()) + "\" }");
                if (i < menuCtrl.getMenu().size() - 1) pw.println(","); else pw.println();
            }
            pw.println("  ],");

            pw.println("  \"chickenPieces\": [");
            for (int i = 0; i < menuCtrl.getChickenPiecesMenu().size(); i++) {
                var cp = menuCtrl.getChickenPiecesMenu().get(i);
                pw.print("    { \"id\": " + cp.getId() + ", \"name\": \"" + escapeJson(cp.getName()) + "\" }");
                if (i < menuCtrl.getChickenPiecesMenu().size() - 1) pw.println(","); else pw.println();
            }
            pw.println("  ],");

            pw.println("  \"extraPortions\": [");
            for (int i = 0; i < menuCtrl.getExtraPortionsMenu().size(); i++) {
                var ep = menuCtrl.getExtraPortionsMenu().get(i);
                pw.print("    { \"id\": " + ep.getId() + ", \"name\": \"" + escapeJson(ep.getName()) + "\", \"price\": " + ep.getPrice() + " }");
                if (i < menuCtrl.getExtraPortionsMenu().size() - 1) pw.println(","); else pw.println();
            }
            pw.println("  ],");

            pw.println("  \"drinks\": [");
            for (int i = 0; i < menuCtrl.getDrinksMenu().size(); i++) {
                var b = menuCtrl.getDrinksMenu().get(i);
                pw.print("    { \"id\": " + b.getId() + ", \"name\": \"" + escapeJson(b.getName()) + "\", \"price\": " + b.getPrice() + " }");
                if (i < menuCtrl.getDrinksMenu().size() - 1) pw.println(","); else pw.println();
            }
            pw.println("  ],");

            pw.println("  \"sides\": [");
            for (int i = 0; i < menuCtrl.getSidesMenu().size(); i++) {
                var s = menuCtrl.getSidesMenu().get(i);
                pw.print("    { \"id\": " + s.getId() + ", \"name\": \"" + escapeJson(s.getName()) + "\" }");
                if (i < menuCtrl.getSidesMenu().size() - 1) pw.println(","); else pw.println();
            }
            pw.println("  ]");

            pw.println("}");
            System.out.println("-> Datos guardados en JSON exitosamente: " + filename);
        } catch (IOException e) {
            System.out.println("-> Error al guardar el archivo JSON: " + e.getMessage());
        }
    }

    private static String escapeJson(String value) {
        if (value == null) {
            return "";
        }
        return value.replace("\\", "\\\\")
                    .replace("\"", "\\\"")
                    .replace("\n", "\\n")
                    .replace("\r", "\\r");
    }

    private static String escapeCsv(String value) {
        if (value == null) {
            return "";
        }
        return value.replace(";", ",");
    }

    private static final Path DRINKS_PATH = Path.of("drinks.properties").toAbsolutePath();

    public static List<Drink> loadDrinks(List<Drink> defaults) throws IOException {
        if (!Files.exists(DRINKS_PATH)) return new ArrayList<>(defaults);
        Properties data = new Properties();
        try (var in = Files.newInputStream(DRINKS_PATH)) {
            data.load(in);
        }
        List<Drink> drinks = new ArrayList<>();
        Set<Integer> ids = new HashSet<>();
        try {
            int count = Integer.parseInt(data.getProperty("count"));
            if (count < 0) throw new IllegalArgumentException();
            for (int i = 0; i < count; i++) {
                int id = Integer.parseInt(data.getProperty(i + ".id"));
                String name = data.getProperty(i + ".name");
                double price = Double.parseDouble(data.getProperty(i + ".price"));
                if (id <= 0 || !ids.add(id) || name == null || name.isBlank() || !Double.isFinite(price) || price < 0) {
                    throw new IllegalArgumentException();
                }
                drinks.add(new Drink(id, name, price));
            }
        } catch (RuntimeException e) {
            throw new IOException("Catalogo de bebidas invalido", e);
        }
        return drinks;
    }

    public static void saveDrinks(List<Drink> drinks) throws IOException {
        Properties data = new Properties();
        data.setProperty("count", String.valueOf(drinks.size()));
        for (int i = 0; i < drinks.size(); i++) {
            Drink drink = drinks.get(i);
            data.setProperty(i + ".id", String.valueOf(drink.getId()));
            data.setProperty(i + ".name", drink.getName());
            data.setProperty(i + ".price", String.valueOf(drink.getPrice()));
        }
        Path temp = Files.createTempFile(DRINKS_PATH.getParent(), "drinks-", ".tmp");
        try {
            try (var out = Files.newOutputStream(temp)) {
                data.store(out, null);
            }
            try {
                Files.move(temp, DRINKS_PATH, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (java.nio.file.AtomicMoveNotSupportedException e) {
                Files.move(temp, DRINKS_PATH, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(temp);
        }
    }

}
