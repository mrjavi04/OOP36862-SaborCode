package ec.edu.espe.saborcode.view;

import ec.edu.espe.saborcode.controller.MenuController;
import ec.edu.espe.saborcode.model.Chef;
import ec.edu.espe.saborcode.model.ChickenPiece;
import ec.edu.espe.saborcode.model.Dish;
import ec.edu.espe.saborcode.model.Drink;
import ec.edu.espe.saborcode.model.ExtraPortion;
import ec.edu.espe.saborcode.model.FileManager;
import ec.edu.espe.saborcode.model.Manager;
import ec.edu.espe.saborcode.model.Order;
import ec.edu.espe.saborcode.model.OrderDetail;
import ec.edu.espe.saborcode.model.Side;
import ec.edu.espe.saborcode.model.Table;
import ec.edu.espe.saborcode.model.Tip;
import java.util.ArrayList;
import java.io.IOException;
import java.util.List;
import java.util.Scanner;
/**
 *
 * @author Anghelo Suntaxi, Daniel Sangoquiza, Denis Paucar, Codex, @ESPE
 */
public class SaborCode {

    public static void main(String[] args) {
        java.awt.EventQueue.invokeLater(() -> new FrmSplash().start());
    }

    static void runRestaurant() {
        try {
            runConnectedRestaurant();
        } catch (IOException ex) {
            System.err.println("Operacion detenida: " + ex.getMessage());
            System.err.println("Vuelva a iniciar el programa para recuperar los datos confirmados en MongoDB.");
        }
    }

    private static void runConnectedRestaurant() throws IOException {
        MenuController menuCtrl = new MenuController();
        loadInitialData(menuCtrl);
        FileManager.loadCloudMenu(menuCtrl);
        menuCtrl.loadStoredDrinks();
        Chef chef = new Chef("Chef Principal");
        Manager manager = new Manager("Administrador");
        Scanner scanner = new Scanner(System.in);
        List<Table> restaurantTables = FileManager.loadCloudTables();

        System.out.println("=== BIENVENIDO A SABORCODE ===");

        boolean running = true;
        while (running) {
            System.out.println("\n=== MENU PRINCIPAL ===");
            System.out.println("1. Cliente / Mesero (Ocupar mesa y realizar pedido)");
            System.out.println("2. Ver orden de una mesa o pedir la cuenta");
            System.out.println("3. Cocina / Chef (Ver ordenes y liberar mesas)");
            System.out.println("4. Administrador / Manager (Ventas del dia, reportes y cerrar jornada)");

            int roleOption = readIntInRange(scanner, "Elija una opcion: ", 1, 4);

            switch (roleOption) {
                case 1:
                    handleCustomerFlow(menuCtrl, restaurantTables, scanner);
                    break;
                case 2:
                    handleTableOrderAndCheckout(restaurantTables, scanner);
                    break;
                case 3:
                    handleChefPanel(chef, restaurantTables, scanner);
                    break;
                case 4:
                    running = handleManagerPanel(manager, restaurantTables, scanner, menuCtrl);
                    break;
                default:
                    System.out.println("Opcion no valida.");
            }
        }

        scanner.close();
    }

    private static void handleCustomerFlow(MenuController menuCtrl, List<Table> restaurantTables, Scanner scanner) throws IOException {
        printTablesSummary(restaurantTables);

        Table selectedTable = chooseTable(restaurantTables, scanner, true);
        if (selectedTable == null) {
            return;
        }

        Order currentOrder = selectedTable.getCurrentOrder();
        if (currentOrder == null) {
            int uniqueOrderId = FileManager.nextOrderId();
            currentOrder = new Order(uniqueOrderId, selectedTable.getTableNumber());
            FileManager.createCloudOrder(currentOrder);
            selectedTable.occupyTable(currentOrder);
            System.out.println("\nMesa asignada exitosamente.");
        } else {
            System.out.println("\nAgregando items a la orden activa de la Mesa " + selectedTable.getTableNumber() + ".");
        }

        System.out.println("Estado actual: " + selectedTable.toString());

        boolean inTableMenu = true;
        while (inTableMenu) {
            System.out.println("\n=== ATENCION MESA " + selectedTable.getTableNumber() + " ===");
            System.out.println("1. Ver catalogo completo");
            System.out.println("2. Realizar pedido (Plato, Extras, Bebida y Acompanamientos)");
            System.out.println("3. Ver orden de esta mesa / eliminar items / pedir cuenta");
            System.out.println("4. Volver al menu principal (mantener mesa abierta)");

            int option = readIntInRange(scanner, "Elija una opcion: ", 1, 4);

            switch (option) {
                case 1:
                    showMenu(menuCtrl);
                    showExtraPortions(menuCtrl);
                    showDrinks(menuCtrl);
                    showSides(menuCtrl);
                    break;
                case 2:
                    if (currentOrder.isPaid()) {
                        System.out.println("La cuenta ya fue pagada. Cocina debe liberar la mesa.");
                    } else {
                        processOrderStep(menuCtrl, currentOrder, scanner);
                    }
                    break;
                case 3:
                    boolean paid = manageOrderAndCheckout(currentOrder, scanner);
                    if (paid) {
                        inTableMenu = false;
                    }
                    break;
                case 4:
                    inTableMenu = false;
                    break;
                default:
                    System.out.println("Opcion no valida.");
            }
        }
    }

    private static void handleTableOrderAndCheckout(List<Table> restaurantTables, Scanner scanner) throws IOException {
        printTablesSummary(restaurantTables);
        Table selectedTable = chooseTable(restaurantTables, scanner, false);
        if (selectedTable == null) {
            return;
        }

        if (selectedTable.getCurrentOrder() == null) {
            System.out.println("-> La Mesa " + selectedTable.getTableNumber() + " no tiene una orden activa.");
            return;
        }

        manageOrderAndCheckout(selectedTable.getCurrentOrder(), scanner);
    }

    private static void handleChefPanel(Chef chef, List<Table> restaurantTables, Scanner scanner) throws IOException {
        boolean inChefPanel = true;
        while (inChefPanel) {
            System.out.println("\n=== PANEL DE COCINA / CHEF (" + chef.getName() + ") ===");
            System.out.println("1. Ver todas las ordenes activas de las mesas");
            System.out.println("2. Marcar orden lista y quitar ocupado de una mesa (Liberar mesa)");
            System.out.println("3. Volver al menu principal");

            int choice = readIntInRange(scanner, "Elija una opcion: ", 1, 3);

            if (choice == 1) {
                List<Order> activeOrders = chef.getActiveOrders(restaurantTables);
                if (activeOrders.isEmpty()) {
                    System.out.println("-> No hay mesas ocupadas con ordenes activas en este momento.");
                } else {
                    for (Order order : activeOrders) {
                        printSingleOrderDetail(order);
                    }
                }
            } else if (choice == 2) {
                List<Table> occupiedTables = chef.getOccupiedTables(restaurantTables);
                if (occupiedTables.isEmpty()) {
                    System.out.println("-> No hay mesas ocupadas para liberar.");
                    continue;
                }

                System.out.println("\nMesas actualmente ocupadas:");
                for (Table t : occupiedTables) {
                    System.out.println("  - " + t.toString());
                }

                int tableNum = readIntInRange(
                    scanner,
                    "Ingrese el numero de mesa a liberar (1 al " + restaurantTables.size() + ", o 0 para cancelar): ",
                    0,
                    restaurantTables.size()
                );

                if (tableNum > 0) {
                    Table target = restaurantTables.get(tableNum - 1);
                    if (target.getCurrentOrder() != null) {
                        FileManager.releaseCloudOrder(target.getCurrentOrder());
                    }
                    if (chef.releaseTableByNumber(restaurantTables, tableNum)) {
                        System.out.println("-> Se quito el estado ocupado de la Mesa " + tableNum + ". Ahora esta Libre.");
                    } else {
                        System.out.println("-> Esa mesa ya estaba Libre.");
                    }
                }
            } else {
                inChefPanel = false;
            }
        }
    }

    private static boolean handleManagerPanel(Manager manager, List<Table> restaurantTables, Scanner scanner, MenuController menuCtrl) throws IOException {
        boolean inManagerPanel = true;
        while (inManagerPanel) {
            System.out.println("\n=== PANEL DE ADMINISTRADOR / MANAGER (" + manager.getName() + ") ===");
            System.out.println("1. Ver resumen de ventas registradas hoy");
            System.out.println("2. Ver estado de todas las mesas");
            System.out.println("3. Guardar reporte de ventas en MongoDB");
            System.out.println("4. Finalizar dia, guardar reporte y cerrar programa");
            System.out.println("5. Volver al menu principal");
            System.out.println("6. Gestionar bebidas (CRUD)");

            int choice = readIntInRange(scanner, "Elija una opcion: ", 1, 6);

            if (choice == 1) {
                List<Order> allOrders = FileManager.readPaidOrdersToday();
                if (allOrders.isEmpty()) {
                    System.out.println("-> Aun no hay ordenes registradas hoy.");
                } else {
                    double subtotalSum = manager.calculateSubtotalSum(allOrders);
                    double totalSum = manager.calculateTotalSum(allOrders);
                    System.out.println("\n--- RESUMEN DE VENTAS DEL DIA ---");
                    System.out.println("Total de ordenes: " + allOrders.size());
                    System.out.println("Subtotal acumulado: $" + String.format("%.2f", subtotalSum));
                    System.out.println("Total acumulado (con propinas): $" + String.format("%.2f", totalSum));
                }
            } else if (choice == 2) {
                printTablesSummary(restaurantTables);
            } else if (choice == 3) {
                List<Order> allOrders = FileManager.readPaidOrdersToday();
                String reportId = manager.generateDailySalesReport(allOrders);
                System.out.println("Reporte guardado en MongoDB: " + reportId);
            } else if (choice == 4) {
                List<Order> allOrders = FileManager.readPaidOrdersToday();
                String reportId = manager.generateDailySalesReport(allOrders);
                System.out.println("Reporte guardado en MongoDB: " + reportId);
                System.out.println("\nJornada finalizada por el Manager. Cerrando SaborCode...");
                return false;
            } else if (choice == 6) {
                FrmDrink.open(menuCtrl);
            } else {
                inManagerPanel = false;
            }
        }
        return true;
    }

    private static void printTablesSummary(List<Table> restaurantTables) {
        int tablesFor4 = 0;
        int tablesFor6 = 0;

        System.out.println("\n--- ESTADO ACTUAL DEL RESTAURANTE ---");
        for (Table t : restaurantTables) {
            System.out.println(t.toString());
            if ("Libre".equals(t.getStatus())) {
                if (t.getCapacity() == 4) tablesFor4++;
                if (t.getCapacity() == 6) tablesFor6++;
            }
        }

        System.out.println("\nRESUMEN DE DISPONIBILIDAD:");
        System.out.println("- Mesas para 4 personas disponibles: " + tablesFor4);
        System.out.println("- Mesas para 6 personas disponibles: " + tablesFor6);
    }

    private static Table chooseTable(List<Table> restaurantTables, Scanner scanner, boolean onlyFreeForNewOrder) {
        int selectedNumber = readIntInRange(
            scanner,
            "\nIngrese el numero de mesa (1 al " + restaurantTables.size() + ", o 0 para cancelar): ",
            0,
            restaurantTables.size()
        );

        if (selectedNumber == 0) {
            return null;
        }

        Table table = restaurantTables.get(selectedNumber - 1);
        if (onlyFreeForNewOrder && "Ocupada".equals(table.getStatus())) {
            System.out.println("-> La Mesa " + table.getTableNumber() + " ya esta ocupada. Pida a cocina que la libere o elija otra mesa.");
            return null;
        }

        return table;
    }

    private static void printSingleOrderDetail(Order currentOrder) {
        System.out.println("\n--- ORDEN #" + currentOrder.getId() + " (MESA " + currentOrder.getTableNumber() + ") ---");
        if (!currentOrder.getDetails().isEmpty()) {
            System.out.println("PLATILLOS:");
            for (int i = 0; i < currentOrder.getDetails().size(); i++) {
                System.out.println("  [P" + (i + 1) + "] " + currentOrder.getDetails().get(i).toString());
            }
        }
        if (!currentOrder.getExtraPortions().isEmpty()) {
            System.out.println("PORCIONES EXTRA:");
            for (int i = 0; i < currentOrder.getExtraPortions().size(); i++) {
                System.out.println("  [E" + (i + 1) + "] " + currentOrder.getExtraPortions().get(i).toString());
            }
        }
        if (!currentOrder.getDrinks().isEmpty()) {
            System.out.println("BEBIDAS:");
            for (int i = 0; i < currentOrder.getDrinks().size(); i++) {
                System.out.println("  [B" + (i + 1) + "] " + currentOrder.getDrinks().get(i).toString());
            }
        }
        if (!currentOrder.getSides().isEmpty()) {
            System.out.println("ACOMPANAMIENTOS (CORTESIA):");
            for (int i = 0; i < currentOrder.getSides().size(); i++) {
                System.out.println("  [A" + (i + 1) + "] " + currentOrder.getSides().get(i).toString());
            }
        }
    }

    private static boolean manageOrderAndCheckout(Order currentOrder, Scanner scanner) throws IOException {
        if (currentOrder.isPaid()) {
            printSingleOrderDetail(currentOrder);
            System.out.println("Esta cuenta ya fue pagada.");
            return true;
        }
        while (true) {
            System.out.println("\n--- RESUMEN DE SU ORDEN (MESA " + currentOrder.getTableNumber() + ") ---");
            boolean isEmpty = currentOrder.getDetails().isEmpty()
                    && currentOrder.getDrinks().isEmpty()
                    && currentOrder.getExtraPortions().isEmpty()
                    && currentOrder.getSides().isEmpty();

            if (isEmpty) {
                System.out.println("Su orden esta vacia.");
                return false;
            }

            printSingleOrderDetail(currentOrder);

            double subtotal = currentOrder.calculateSubtotal();
            System.out.println("--------------------------------");
            System.out.println("Subtotal: $" + String.format("%.2f", subtotal));

            System.out.println("\n1. Pedir la cuenta y registrar pago");
            System.out.println("2. Eliminar un item del pedido");
            System.out.println("3. Volver");
            int action = readIntInRange(scanner, "Elija una opcion: ", 1, 3);

            if (action == 3) {
                return false;
            }

            if (action == 2) {
                removeItemFromOrder(currentOrder, scanner);
                continue;
            }

            double tipPercentage = readDoubleInRange(
                scanner,
                "Desea agregar propina? Ingrese el porcentaje (ej. 10 para 10%, 0 para nada): ",
                0.0,
                100.0
            );

            currentOrder.setTip(new Tip(tipPercentage));
            FileManager.payCloudOrder(currentOrder);

            double tipAmount = currentOrder.getTip().calculateTipAmount(subtotal);
            System.out.println("Propina (" + tipPercentage + "%): $" + String.format("%.2f", tipAmount));
            System.out.println("TOTAL A PAGAR: $" + String.format("%.2f", currentOrder.calculateTotal()));

            System.out.println("\n-> Cuenta registrada en las ventas del dia. (Cocina puede liberar la mesa cuando este lista)");
            return true;
        }
    }

    private static void removeItemFromOrder(Order currentOrder, Scanner scanner) throws IOException {
        System.out.println("\nQue tipo de item desea eliminar?");
        System.out.println("1. Platillo (" + currentOrder.getDetails().size() + ")");
        System.out.println("2. Porcion extra (" + currentOrder.getExtraPortions().size() + ")");
        System.out.println("3. Bebida (" + currentOrder.getDrinks().size() + ")");
        System.out.println("4. Acompanamiento (" + currentOrder.getSides().size() + ")");
        System.out.println("0. Cancelar");

        int category = readIntInRange(scanner, "Elija una categoria: ", 0, 4);
        if (category == 0) {
            return;
        }

        if (category == 1) {
            if (currentOrder.getDetails().isEmpty()) {
                System.out.println("-> No hay platillos para eliminar.");
                return;
            }
            for (int i = 0; i < currentOrder.getDetails().size(); i++) {
                System.out.println((i + 1) + ". " + currentOrder.getDetails().get(i).getDish().getName() + " (x" + currentOrder.getDetails().get(i).getQuantity() + ")");
            }
            int idx = readIntInRange(scanner, "Ingrese el numero del platillo a eliminar (0 para cancelar): ", 0, currentOrder.getDetails().size());
            if (idx > 0) {
                OrderDetail removed = currentOrder.getDetails().remove(idx - 1);
                FileManager.saveCloudOrder(currentOrder);
                System.out.println("-> Eliminado: " + removed.getDish().getName());
            }
        } else if (category == 2) {
            if (currentOrder.getExtraPortions().isEmpty()) {
                System.out.println("-> No hay porciones extra para eliminar.");
                return;
            }
            for (int i = 0; i < currentOrder.getExtraPortions().size(); i++) {
                System.out.println((i + 1) + ". " + currentOrder.getExtraPortions().get(i).getName() + " (x" + currentOrder.getExtraPortions().get(i).getQuantity() + ")");
            }
            int idx = readIntInRange(scanner, "Ingrese el numero de la porcion extra a eliminar (0 para cancelar): ", 0, currentOrder.getExtraPortions().size());
            if (idx > 0) {
                ExtraPortion removed = currentOrder.getExtraPortions().remove(idx - 1);
                FileManager.saveCloudOrder(currentOrder);
                System.out.println("-> Eliminada: " + removed.getName());
            }
        } else if (category == 3) {
            if (currentOrder.getDrinks().isEmpty()) {
                System.out.println("-> No hay bebidas para eliminar.");
                return;
            }
            for (int i = 0; i < currentOrder.getDrinks().size(); i++) {
                System.out.println((i + 1) + ". " + currentOrder.getDrinks().get(i).getName() + " (x" + currentOrder.getDrinks().get(i).getQuantity() + ")");
            }
            int idx = readIntInRange(scanner, "Ingrese el numero de la bebida a eliminar (0 para cancelar): ", 0, currentOrder.getDrinks().size());
            if (idx > 0) {
                Drink removed = currentOrder.getDrinks().remove(idx - 1);
                FileManager.saveCloudOrder(currentOrder);
                System.out.println("-> Eliminada: " + removed.getName());
            }
        } else if (category == 4) {
            if (currentOrder.getSides().isEmpty()) {
                System.out.println("-> No hay acompanamientos para eliminar.");
                return;
            }
            for (int i = 0; i < currentOrder.getSides().size(); i++) {
                System.out.println((i + 1) + ". " + currentOrder.getSides().get(i).getName() + " (x" + currentOrder.getSides().get(i).getQuantity() + ")");
            }
            int idx = readIntInRange(scanner, "Ingrese el numero del acompanamiento a eliminar (0 para cancelar): ", 0, currentOrder.getSides().size());
            if (idx > 0) {
                Side removed = currentOrder.getSides().remove(idx - 1);
                FileManager.saveCloudOrder(currentOrder);
                System.out.println("-> Eliminado: " + removed.getName());
            }
        }
    }

    private static void processOrderStep(MenuController menuCtrl, Order currentOrder, Scanner scanner) throws IOException {
        int step = 1;
        Dish chosenDish = null;
        int quantity = 1;
        OrderDetail newDetail = null;

        while (step >= 1 && step <= 4) {
            if (step == 1) {
                showMenu(menuCtrl);
                int selectedId = readIntInRange(
                    scanner,
                    "\nIngrese el ID del platillo que desea ordenar (1 al " + menuCtrl.getMenu().size() + ", o 0 para volver): ",
                    0,
                    menuCtrl.getMenu().size()
                );

                if (selectedId == 0) {
                    return;
                }

                chosenDish = null;
                for (Dish d : menuCtrl.getMenu()) { 
                    if (d.getId() == selectedId) {
                        chosenDish = d;
                        break;
                    }
                }

                if (chosenDish != null) {
                    System.out.println("Ha seleccionado: " + chosenDish.getName());
                    step = 2;
                } else {
                    System.out.println("-> Error: Platillo no encontrado.");
                }
            } else if (step == 2) {
                quantity = readIntInRange(
                    scanner,
                    "Cuantas unidades de " + chosenDish.getName() + " desea ordenar? (1 al 100, o 0 para volver a elegir plato): ",
                    0,
                    100
                );

                if (quantity == 0) {
                    step = 1;
                    continue;
                }

                newDetail = configureDishUnits(menuCtrl, chosenDish, quantity, scanner);
                if (newDetail == null) {
                    step = 2;
                } else {
                    currentOrder.addDetail(newDetail);
                    FileManager.saveCloudOrder(currentOrder);
                    System.out.println("-> " + quantity + "x " + chosenDish.getName() + " agregado(s) a su orden!");
                    step = 3;
                }
            } else if (step == 3) {
                int action = readIntInRange(
                    scanner,
                    "\nQue desea hacer ahora? (1. Continuar a porciones extra y bebida | 2. Corregir cantidad/unidades de este plato): ",
                    1,
                    2
                );

                if (action == 2) {
                    currentOrder.getDetails().remove(newDetail);
                    FileManager.saveCloudOrder(currentOrder);
                    System.out.println("-> Se quito el plato anterior para volver a configurarlo.");
                    step = 2;
                } else {
                    step = 4;
                }
            } else if (step == 4) {
                addExtrasDrinksAndSides(menuCtrl, currentOrder, scanner);
                System.out.println("-> Pedido registrado con exito.");
                step = 5;
            }
        }
    }

    private static OrderDetail configureDishUnits(
            MenuController menuCtrl,
            Dish dish,
            int quantity,
            Scanner scanner) {
        List<String> allPieces = new ArrayList<>();
        List<String> allRemoved = new ArrayList<>();
        StringBuilder summary = new StringBuilder();
        boolean hasChickenPieceOption = dish.getId() >= 1 && dish.getId() <= 4;

        int unitIndex = 1;
        while (unitIndex <= quantity) {
            System.out.println("\n--- Configurando " + dish.getName() + " - Unidad #" + unitIndex + " de " + quantity + " ---");

            String chosenPieceName = "";
            if (hasChickenPieceOption) {
                chosenPieceName = selectSingleChickenPiece(menuCtrl, dish, unitIndex, scanner);
            }

            String removedForUnit = selectRemovedIngredientsForUnit(dish, unitIndex, chosenPieceName, scanner);

            List<String> unitSides = new ArrayList<>();
            int sideAction = readIntInRange(
                scanner,
                "Desea agregar acompanamientos/condimentos de cortesia para " + dish.getName() + " (Unidad #" + unitIndex + ")? (1. Si | 2. No): ",
                1,
                2
            );

            if (sideAction == 1) {
                showSides(menuCtrl);
                int sideId = -1;
                while (sideId != 0) {
                    sideId = readIntInRange(
                        scanner,
                        "Ingrese el ID del condimento/acompanamiento para Unidad #" + unitIndex + " (1 al " + menuCtrl.getSidesMenu().size() + ", o 0 para terminar): ",
                        0,
                        menuCtrl.getSidesMenu().size()
                    );

                    if (sideId > 0) {
                        Side chosenSide = null;
                        for (Side s : menuCtrl.getSidesMenu()) {
                            if (s.getId() == sideId) {
                                chosenSide = s;
                                break;
                            }
                        }

                        if (chosenSide != null) {
                            int sideQty = readIntInRange(
                                scanner,
                                "Cuantas porciones/sobres de " + chosenSide.getName() + " para Unidad #" + unitIndex + "?: ",
                                1,
                                100
                            );

                            unitSides.add(sideQty + "x " + chosenSide.getName());
                            System.out.println("-> " + sideQty + "x " + chosenSide.getName() + " agregado(s) a Unidad #" + unitIndex + ".");
                        } else {
                            System.out.println("-> Acompanamiento no encontrado.");
                        }
                    }
                }
            }

            System.out.println("\nResumen de " + dish.getName() + " (Unidad #" + unitIndex + "):");
            if (!chosenPieceName.isEmpty()) {
                System.out.println("  - Presa: " + chosenPieceName);
            }
            if (!removedForUnit.isEmpty()) {
                System.out.println("  - Sin: " + removedForUnit);
            }
            if (!unitSides.isEmpty()) {
                System.out.println("  - Condimentos/Acompanamientos: " + String.join(", ", unitSides));
            }
            if (chosenPieceName.isEmpty() && removedForUnit.isEmpty() && unitSides.isEmpty()) {
                System.out.println("  - Sin modificaciones");
            }

            int confirmUnit = readIntInRange(
                scanner,
                "Confirmar Unidad #" + unitIndex + " de " + dish.getName() + "? (1. Confirmar | 2. Repetir esta unidad | 3. Volver a la cantidad de platos): ",
                1,
                3
            );

            if (confirmUnit == 2) {
                continue;
            }
            if (confirmUnit == 3) {
                return null;
            }

            if (!chosenPieceName.isEmpty()) {
                allPieces.add("Unidad #" + unitIndex + ": " + chosenPieceName);
            }
            if (!removedForUnit.isEmpty()) {
                allRemoved.add("Unidad #" + unitIndex + " (" + dish.getName() + "): " + removedForUnit);
            }

            summary.append("\n      -> Unidad #").append(unitIndex).append(" (").append(dish.getName()).append("):");
            if (!chosenPieceName.isEmpty()) {
                summary.append(" Presa: ").append(chosenPieceName).append(";");
            }
            if (!removedForUnit.isEmpty()) {
                summary.append(" Sin: ").append(removedForUnit).append(";");
            }
            if (!unitSides.isEmpty()) {
                summary.append(" Condimentos: ").append(String.join(", ", unitSides)).append(";");
            }
            if (chosenPieceName.isEmpty() && removedForUnit.isEmpty() && unitSides.isEmpty()) {
                summary.append(" Normal");
            }

            unitIndex++;
        }

        return new OrderDetail(
            dish,
            quantity,
            String.join(" | ", allPieces),
            String.join(" | ", allRemoved),
            summary.toString()
        );
    }

    private static String selectSingleChickenPiece(MenuController menuCtrl, Dish dish, int unitNumber, Scanner scanner) {
        showChickenPieces(menuCtrl);
        int pieceId = readIntInRange(
            scanner,
            "Que presa de pollo desea para " + dish.getName() + " (Unidad #" + unitNumber + ")? (Ingrese numero del 1 al " + menuCtrl.getChickenPiecesMenu().size() + "): ",
            1,
            menuCtrl.getChickenPiecesMenu().size()
        );

        for (ChickenPiece cp : menuCtrl.getChickenPiecesMenu()) {
            if (cp.getId() == pieceId) {
                System.out.println("-> Presa seleccionada para Unidad #" + unitNumber + ": " + cp.getName());
                return cp.getName();
            }
        }

        System.out.println("-> Se asigno Pechuga por defecto para Unidad #" + unitNumber + ".");
        return "Pechuga";
    }

    private static String selectRemovedIngredientsForUnit(Dish dish, int unitNumber, String chosenPieceName, Scanner scanner) {
        if (dish == null || dish.getDescription() == null || dish.getDescription().trim().isEmpty()) {
            return "";
        }

        String[] parts = dish.getDescription().split(",");
        List<String> ingredients = new ArrayList<>();
        for (String part : parts) {
            String clean = part.trim();
            if (!clean.isEmpty()) {
                if (clean.equalsIgnoreCase("Presa de pollo") && chosenPieceName != null && !chosenPieceName.isEmpty()) {
                    ingredients.add("Presa de pollo (" + dish.getName() + " - Unidad #" + unitNumber + ": " + chosenPieceName + ")");
                } else {
                    ingredients.add(clean);
                }
            }
        }

        if (ingredients.isEmpty()) {
            return "";
        }

        List<String> removedList = new ArrayList<>();
        while (true) {
            System.out.println("\nIngredientes de " + dish.getName() + " (Unidad #" + unitNumber + "):");
            for (int i = 0; i < ingredients.size(); i++) {
                System.out.println((i + 1) + ". " + ingredients.get(i));
            }

            int choice = readIntInRange(
                scanner,
                "Ingrese el numero de lo que desea quitar de Unidad #" + unitNumber + " (1 al " + ingredients.size() + "), o 0 para continuar: ",
                0,
                ingredients.size()
            );

            if (choice == 0) {
                break;
            }

            String chosenIngredient = ingredients.get(choice - 1);
            if (!removedList.contains(chosenIngredient)) {
                removedList.add(chosenIngredient);
                System.out.println("-> Se quitara en Unidad #" + unitNumber + ": " + chosenIngredient);
            } else {
                System.out.println("-> Ya habia quitado en Unidad #" + unitNumber + ": " + chosenIngredient);
            }
        }

        return String.join(", ", removedList);
    }

    private static void addExtrasDrinksAndSides(MenuController menuCtrl, Order currentOrder, Scanner scanner) throws IOException {
        showExtraPortions(menuCtrl);
        int extraId = -1;
        while (extraId != 0) {
            extraId = readIntInRange(
                scanner,
                "\nDesea agregar alguna porcion extra? (Ingrese el ID del 1 al " + menuCtrl.getExtraPortionsMenu().size() + ", o 0 para continuar): ",
                0,
                menuCtrl.getExtraPortionsMenu().size()
            );

            if (extraId > 0) {
                ExtraPortion chosenExtra = null;
                for (ExtraPortion ep : menuCtrl.getExtraPortionsMenu()) {
                    if (ep.getId() == extraId) {
                        chosenExtra = ep;
                        break;
                    }
                }

                if (chosenExtra != null) {
                    int extraQty = readIntInRange(
                        scanner,
                        "Cuantas porciones extra de " + chosenExtra.getName() + " desea?: ",
                        1,
                        100
                    );

                    String selectedExtraPieces = "";
                    if (chosenExtra.getId() == 8) {
                        selectedExtraPieces = selectChickenPiecesForExtra(menuCtrl, chosenExtra, scanner, extraQty);
                    }

                    ExtraPortion orderedExtra = new ExtraPortion(chosenExtra, extraQty, selectedExtraPieces);
                    currentOrder.addExtraPortion(orderedExtra);
                    FileManager.saveCloudOrder(currentOrder);
                    System.out.println("-> " + extraQty + "x Porcion extra de " + chosenExtra.getName() + " agregada(s) a su orden!");
                } else {
                    System.out.println("-> Porcion extra no encontrada.");
                }
            }
        }

        try {
            menuCtrl.readAllDrinks();
        } catch (java.io.IOException ex) {
            System.err.println("No se pudo consultar el catalogo de bebidas. Se omitira la bebida en este pedido.");
            return;
        }
        showDrinks(menuCtrl);
        int drinkId = readIntInRange(
            scanner,
            "\nQue bebida desea para acompanar su pedido? (Ingrese el ID mostrado, o 0 para ninguna): ",
            0,
            Integer.MAX_VALUE
        );

        if (drinkId > 0) {
            Drink chosenDrink = null;
            for (Drink b : menuCtrl.getDrinksMenu()) {
                if (b.getId() == drinkId) {
                    chosenDrink = b;
                    break;
                }
            }

            if (chosenDrink != null) {
                int drinkQty = readIntInRange(
                    scanner,
                    "Cuantas unidades de " + chosenDrink.getName() + " desea?: ",
                    1,
                    100
                );

                Drink orderedDrink = new Drink(chosenDrink, drinkQty);
                currentOrder.addDrink(orderedDrink);
                FileManager.saveCloudOrder(currentOrder);
                System.out.println("-> " + drinkQty + "x " + chosenDrink.getName() + " agregada(s) a su orden!");
            } else {
                System.out.println("-> Bebida no encontrada, se omitio la bebida.");
            }
        } else {
            System.out.println("-> Sin bebida agregada.");
        }
    }

    private static String selectChickenPiecesForExtra(MenuController menuCtrl, ExtraPortion extra, Scanner scanner, int quantity) {
        showChickenPieces(menuCtrl);
        List<String> pieceNamesList = new ArrayList<>();
        
        for (int i = 1; i <= quantity; i++) {
            int pieceId = readIntInRange(
                scanner,
                "Que presa desea para " + extra.getName() + " #" + i + "? (Ingrese numero del 1 al " + menuCtrl.getChickenPiecesMenu().size() + "): ",
                1,
                menuCtrl.getChickenPiecesMenu().size()
            );

            ChickenPiece chosenPiece = null;
            for (ChickenPiece cp : menuCtrl.getChickenPiecesMenu()) {
                if (cp.getId() == pieceId) {
                    chosenPiece = cp;
                    break;
                }
            }

            if (chosenPiece != null) {
                pieceNamesList.add("Extra #" + i + ": " + chosenPiece.getName());
                System.out.println("-> Presa seleccionada: " + chosenPiece.getName());
            } else {
                pieceNamesList.add("Extra #" + i + ": Pechuga");
                System.out.println("-> Opcion no valida, se asigno Pechuga por defecto.");
            }
        }
        return String.join(" | ", pieceNamesList);
    }

    private static void loadInitialData(MenuController menuCtrl) {
        menuCtrl.addDish(new Dish(1, "Parrillada Normal", 2.75, "Presa de pollo, papas chauchas, habas, tostado, ensalada"));
        menuCtrl.addDish(new Dish(2, "Parrillada Mixta de Mollejas", 3.50, "Presa de pollo, mollejas, papas chauchas, habas, tostado, ensalada"));
        menuCtrl.addDish(new Dish(3, "Parrillada Mixta de Embutido", 3.50, "Presa de pollo, chorizo, papas chauchas, habas, tostado, ensalada"));
        menuCtrl.addDish(new Dish(4, "Parrillada Mixta de Patitas", 3.50, "Presa de pollo, patitas, papas chauchas, habas, tostado, ensalada"));
        menuCtrl.addDish(new Dish(5, "Parrillada de Mollejas", 2.75, "Mollejas, papas chauchas, habas, tostado, ensalada"));
        menuCtrl.addDish(new Dish(6, "Parrillada Mixta de Mollejas y Patitas", 3.50, "Mollejas, patitas, papas chauchas, habas, tostado, ensalada"));
        menuCtrl.addDish(new Dish(7, "Parrillada de Patitas", 1.75, "Patitas, papas chauchas, habas, tostado, ensalada"));
        menuCtrl.addDish(new Dish(8, "Habas con Queso", 1.50, "Habas con queso"));
        menuCtrl.addDish(new Dish(9, "Choclo", 1.00, "Choclo con queso"));
        menuCtrl.addDish(new Dish(10, "Platano Asado", 1.00, "Platano asado con queso"));

        menuCtrl.addChickenPiece(new ChickenPiece(1, "Ala"));
        menuCtrl.addChickenPiece(new ChickenPiece(2, "Pierna"));
        menuCtrl.addChickenPiece(new ChickenPiece(3, "Pospierna"));
        menuCtrl.addChickenPiece(new ChickenPiece(4, "Pechuga"));
        menuCtrl.addChickenPiece(new ChickenPiece(5, "Rabadilla"));

        menuCtrl.addDrink(new Drink(1, "Coca-Cola", 1.50));
        menuCtrl.addDrink(new Drink(2, "Fanta", 1.50));
        menuCtrl.addDrink(new Drink(3, "Sprite", 1.50));
        menuCtrl.addDrink(new Drink(4, "Pepsi", 1.25));
        menuCtrl.addDrink(new Drink(5, "Gallito", 1.00));
        menuCtrl.addDrink(new Drink(6, "Fuze Tea", 1.50));
        menuCtrl.addDrink(new Drink(7, "Colada Morada", 2.50));

        menuCtrl.addSide(new Side(1, "Mayonesa"));
        menuCtrl.addSide(new Side(2, "Sal"));
        menuCtrl.addSide(new Side(3, "Aji"));
        menuCtrl.addSide(new Side(4, "Pimienta"));
        menuCtrl.addSide(new Side(5, "Mostaza"));
        menuCtrl.addSide(new Side(6, "Salsa de Tomate"));

        menuCtrl.addExtraPortion(new ExtraPortion(1, "Papas Chauchas", 1.00));
        menuCtrl.addExtraPortion(new ExtraPortion(2, "Habas", 1.00));
        menuCtrl.addExtraPortion(new ExtraPortion(3, "Tostado", 1.00));
        menuCtrl.addExtraPortion(new ExtraPortion(4, "Ensalada", 1.00));
        menuCtrl.addExtraPortion(new ExtraPortion(5, "Embutido", 1.00));
        menuCtrl.addExtraPortion(new ExtraPortion(6, "Patas de Pollo", 1.00));
        menuCtrl.addExtraPortion(new ExtraPortion(7, "Mollejas", 1.00));
        menuCtrl.addExtraPortion(new ExtraPortion(8, "Presa de Pollo", 2.50));
    }

    private static int readIntInRange(Scanner scanner, String prompt, int min, int max) {
        while (true) {
            System.out.print(prompt);
            if (scanner.hasNextInt()) {
                int value = scanner.nextInt();
                scanner.nextLine();
                if (value >= min && value <= max) {
                    return value;
                }
            } else {
                scanner.nextLine();
            }
            System.out.println("Por favor, ingrese un numero valido entre " + min + " y " + max + ".");
        }
    }

    private static double readDoubleInRange(Scanner scanner, String prompt, double min, double max) {
        while (true) {
            System.out.print(prompt);
            if (scanner.hasNextDouble()) {
                double value = scanner.nextDouble();
                scanner.nextLine();
                if (value >= min && value <= max) {
                    return value;
                }
            } else {
                scanner.nextLine();
            }
            System.out.println("Por favor, ingrese un numero valido entre " + min + " y " + max + ".");
        }
    }

    private static void showMenu(MenuController controller) {
        System.out.println("\n--- CATALOGO DE PLATILLOS ---");
        for (Dish d : controller.getMenu()) {
            System.out.println(d.getId() + ". " + d.getName() + " - $" + String.format("%.2f", d.getPrice()));
            System.out.println("   " + d.getDescription());
        }
    }

    private static void showChickenPieces(MenuController controller) {
        System.out.println("\n--- PRESAS DE POLLO DISPONIBLES ---");
        for (ChickenPiece cp : controller.getChickenPiecesMenu()) {
            System.out.println(cp.toString());
        }
    }

    private static void showExtraPortions(MenuController controller) {
        System.out.println("\n--- CATALOGO DE PORCIONES EXTRA ---");
        for (ExtraPortion ep : controller.getExtraPortionsMenu()) {
            System.out.println(ep.getId() + ". " + ep.getName() + " - $" + String.format("%.2f", ep.getPrice()));
        }
    }

    private static void showDrinks(MenuController controller) {
        System.out.println("\n--- CATALOGO DE BEBIDAS ---");
        for (Drink b : controller.getDrinksMenu()) {
            System.out.println(b.getId() + ". " + b.getName() + " - $" + String.format("%.2f", b.getPrice()));
        }
    }

    private static void showSides(MenuController controller) {
        System.out.println("\n--- CATALOGO DE ACOMPANAMIENTOS (CORTESIA) ---");
        for (Side s : controller.getSidesMenu()) {
            System.out.println(s.getId() + ". " + s.getName());
        }
    }
}