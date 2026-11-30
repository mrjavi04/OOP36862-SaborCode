/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package ec.edu.espe.saborcode.model;

import ec.edu.espe.saborcode.controller.MenuController;
import java.io.FileWriter;
import java.io.IOException;
import java.io.PrintWriter;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 *
 * @author Javi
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
}