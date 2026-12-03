package ec.edu.espe.saborcode.view;

import ec.edu.espe.saborcode.controller.DrinkController;
import ec.edu.espe.saborcode.controller.MenuController;
import ec.edu.espe.saborcode.model.Drink;
import ec.edu.espe.saborcode.model.FileManager;
import java.io.IOException;
import java.util.Scanner;

public class DrinkView {
    public static void show(DrinkController controller, MenuController menu, Scanner scanner) {
        while (true) {
            System.out.println("\n=== GESTION DE BEBIDAS ===");
            System.out.println("1. Crear bebida");
            System.out.println("2. Mostrar todas las bebidas");
            System.out.println("3. Buscar bebida por ID");
            System.out.println("4. Actualizar bebida");
            System.out.println("5. Eliminar bebida");
            System.out.println("6. Volver");
            int option = readInt(scanner, "Opcion: ", 1, 6);
            if (option == 6) return;
            if (option == 2) {
                if (controller.readAll().isEmpty()) System.out.println("No hay bebidas registradas.");
                for (Drink drink : controller.readAll()) print(drink);
                continue;
            }
            int id = readInt(scanner, "ID de bebida: ", 1, Integer.MAX_VALUE);
            Drink drink = controller.find(id);
            if (option == 1 && drink != null) {
                System.out.println("El ID ya existe.");
                continue;
            }
            if (option != 1 && drink == null) {
                System.out.println("Bebida no encontrada.");
                continue;
            }
            if (option == 3) {
                print(drink);
                continue;
            }
            try {
                if (option == 5) {
                    print(drink);
                    System.out.print("Confirmar eliminacion (s/n): ");
                    if (!scanner.nextLine().trim().equalsIgnoreCase("s")) continue;
                    controller.delete(id);
                    System.out.println("Bebida eliminada.");
                } else {
                    System.out.print("Nombre: ");
                    String name = scanner.nextLine().trim();
                    double price = readPrice(scanner);
                    if (option == 1) {
                        controller.create(id, name, price);
                        System.out.println("Bebida creada.");
                    } else {
                        controller.update(id, name, price);
                        System.out.println("Bebida actualizada.");
                    }
                }
                FileManager.saveMenuToJson(menu);
            } catch (IOException | IllegalArgumentException e) {
                System.out.println("No se pudo guardar: " + e.getMessage());
            }
        }
    }

    private static int readInt(Scanner scanner, String prompt, int min, int max) {
        while (true) {
            System.out.print(prompt);
            try {
                int value = Integer.parseInt(scanner.nextLine().trim());
                if (value >= min && value <= max) return value;
            } catch (NumberFormatException e) {
            }
            System.out.println("Ingrese un entero valido.");
        }
    }

    private static double readPrice(Scanner scanner) {
        while (true) {
            System.out.print("Precio: ");
            try {
                double price = Double.parseDouble(scanner.nextLine().trim().replace(',', '.'));
                if (Double.isFinite(price) && price >= 0) return price;
            } catch (NumberFormatException e) {
            }
            System.out.println("Ingrese un precio valido.");
        }
    }

    private static void print(Drink drink) {
        System.out.printf("%d. %s - $%.2f%n", drink.getId(), drink.getName(), drink.getPrice());
    }
}
