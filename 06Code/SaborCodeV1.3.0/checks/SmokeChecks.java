import ec.edu.espe.saborcode.model.*;
import ec.edu.espe.saborcode.service.*;
import ec.edu.espe.saborcode.util.PasswordUtil;
import ec.edu.espe.saborcode.view.*;
import java.util.*;
import java.security.MessageDigest;
import org.bson.Document;
import javax.swing.*;
import java.lang.reflect.Field;

/**
 * SaborCodeV1.3.0
 * @author Anghelo Suntaxi, Daniel Sangoquiza, Denis Paucar, Codex, @ESPE
 */
public class SmokeChecks {
    private static int passed;
    private static void check(boolean value, String message) {
        if (!value) {
            throw new AssertionError(message);
        }
        passed++;
    }
    private static void inventory() throws Exception {
        List<Document> recipe = List.of(new Document("ingredient", "papas").append("amount", 250L).append("removable", "Papas"), new Document("ingredient", "@piece").append("amount", 1000L).append("removable", "Presa de pollo"), new Document("ingredient", "aceite").append("amount", 100L).append("removable", ""));
        List<UnitSelection> units = List.of(new UnitSelection("Ala", List.of(), Map.of("Sal", 2)), new UnitSelection("Pierna", List.of("Papas"), Map.of()), new UnitSelection("Ala", List.of(), Map.of()));
        Map<String, Long> totals = InventoryService.calculate(recipe, units);
        check(totals.get("papas") == 500L, "personalización");
        check(totals.get("presa: ala") == 2000L, "agregación");
        check(totals.get("presa: pierna") == 1000L, "presa por unidad");
        check(totals.get("aceite") == 300L, "cantidad obligatoria");
        check(totals.get("sal") == 2000L, "condimentos");
        check(InventoryService.amount("0,125") == 125L, "precisión");
        check(InventoryService.format(125).equals("0.125"), "formato");
        try {
            InventoryService.amount("-1");
            throw new AssertionError("negativo");
        } catch (IllegalArgumentException ok) {
            passed++;
        }
        try {
            InventoryService.calculate(recipe, List.of(new UnitSelection("", List.of(), Map.of())));
            throw new AssertionError("presa faltante");
        } catch (java.io.IOException ok) {
            passed++;
        }
    }
    private static void roles() {
        for (Permission p:Permission.values()) {
            check(AuthorizationService.has(Role.DEVELOPER, p), "developer: "+p);
        }
        check(AuthorizationService.has(Role.CHEF, Permission.PREPARE), "chef prepara");
        check(!AuthorizationService.has(Role.CHEF, Permission.PAY), "chef no cobra");
        check(!AuthorizationService.has(Role.CHEF, Permission.INVENTORY_EDIT), "chef no edita inventario");
        check(AuthorizationService.has(Role.WAITER, Permission.DELIVER), "mesero entrega");
        check(!AuthorizationService.has(Role.WAITER, Permission.PREPARE), "mesero no prepara");
        check(AuthorizationService.has(Role.WAITER, Permission.CALL_ATTEND), "mesero atiende");
        check(!AuthorizationService.has(Role.ADMIN, Permission.SYSTEM), "admin no configuración técnica");
        check(AuthorizationService.has(Role.DINER, Permission.CALL_CREATE), "cliente llama");
        check(!AuthorizationService.has(Role.DINER, Permission.PAY), "cliente no registra pago");
        check(Role.fromStored("CUSTOMER") == Role.DINER, "compatibilidad diner");
        check(!AuthorizationService.has(Role.WAITER, Permission.TABLE_CATALOG), "mesero no administra mesas");
        check(ec.edu.espe.saborcode.util.SearchUtil.matches("PRESa", "Presa: Ala"), "buscador");
        check(ec.edu.espe.saborcode.util.SearchUtil.matches("cafe", "Café"), "tildes");
        check(!ec.edu.espe.saborcode.util.SearchUtil.matches("papas", "Arroz"), "sin coincidencia");
        check(Role.fromStored(null) == Role.WAITER && Role.fromStored("EMPLOYEE") == Role.WAITER, "legacy");
    }
    private static void password() throws Exception {
        char[] p = "PasswordDemo-123".toCharArray();
        Document d = PasswordUtil.passwordFields(p);
        byte[] salt = Base64.getDecoder().decode(d.getString("salt"));
        byte[] hash = Base64.getDecoder().decode(d.getString("hash"));
        check(MessageDigest.isEqual(hash, PasswordUtil.hash(p, salt)), "hash");
        check(!MessageDigest.isEqual(hash, PasswordUtil.hash("WrongPassword-123".toCharArray(), salt)), "contraseña incorrecta");
        Arrays.fill(p, '\0');
    }
    private static void ui() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            try {
                FrmMain main = new FrmMain();
                Field field = FrmMain.class.getDeclaredField("itmUsers");
                field.setAccessible(true);
                check(!((JMenuItem) field.get(main)).isEnabled(), "sin sesión no hay permisos");
                main.dispose();
                new FrmLogin().dispose();
                new FrmUsers().dispose();
                FrmOperations ops = new FrmOperations();
                Field rows = FrmOperations.class.getDeclaredField("allRows");
                rows.setAccessible(true);
                rows.set(ops, List.of(new Document("_id", "papas").append("name", "Papas").append("unit", "kg").append("stock", 1000L).append("minimum", 2000L), new Document("_id", "arroz").append("name", "Arroz").append("unit", "kg").append("stock", 0L).append("minimum", 1000L)));
                Field search = FrmOperations.class.getDeclaredField("search");
                search.setAccessible(true);
                ((JTextField) search.get(ops)).setText("pap");
                Field data = FrmOperations.class.getDeclaredField("tblData");
                data.setAccessible(true);
                check(((JTable) data.get(ops)).getRowCount() == 1, "buscador Swing");
                ops.dispose();
                new FrmOperations(null, "dishes").dispose();
                new FrmOperations(null, "tables").dispose();
                new FrmOperations(null, "RECIPES").dispose();
                check(true, "constructores Swing");
            } catch (Exception ex) {
                throw new RuntimeException(ex);
            }
        });
    }
    private static Object field(Object target, String name) throws Exception {
        Field f = target.getClass().getDeclaredField(name);
        f.setAccessible(true);
        return f.get(target);
    }
    private static void setField(Object target, String name, Object value) throws Exception {
        Field f = target.getClass().getDeclaredField(name);
        f.setAccessible(true);
        f.set(target, value);
    }
    private static Object invoke(Object target, String name, Class<?>[] types, Object... args) throws Exception {
        var m = target.getClass().getDeclaredMethod(name, types);
        m.setAccessible(true);
        return m.invoke(target, args);
    }
    private static Manager.Session session(String role) throws Exception {
        var c = Manager.Session.class.getDeclaredConstructor(String.class, String.class, String.class);
        c.setAccessible(true);
        return c.newInstance("test", "Test", role);
    }
    private static Document ingredient(String id, Boolean active) {
        Document d = new Document("_id", id).append("name", id).append("unit", "porción").append("stock", 0L).append("minimum", 1000L);
        if (active != null) {
            d.append("active", active);
        }
        return d;
    }
    private static boolean enabled(FrmOperations ops, String name) throws Exception {
        return((JButton) field(ops, name)).isEnabled();
    }
    private static void regression() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            try {
                FrmOperations ops = new FrmOperations();
                setField(ops, "user", session("DEVELOPER"));
                List<Document> docs = List.of(ingredient("aji", null), ingredient("papas", true), ingredient("queso", false), ingredient("sal", null).append("active", null));
                invoke(ops, "render", new Class<?>[] {
                    List.class
                }, docs);
                JTable t =(JTable) field(ops, "tblData");
                check(!enabled(ops, "btnSecond"), "sin selección no reabastece");
                for (int i:new int[] {
                    0, 1, 3
                }) {
                    t.setRowSelectionInterval(i, i);
                    check(enabled(ops, "btnSecond"), "reabastecer documento activo o legacy");
                    check(enabled(ops, "btnThird"), "editar documento activo o legacy");
                }
                t.setRowSelectionInterval(2, 2);
                check(!enabled(ops, "btnSecond"), "no reabastece desactivado");
                check(enabled(ops, "btnThird"), "editar desactivado permitido");
                t.setRowSelectionInterval(0, 0);
                invoke(ops, "render", new Class<?>[] {
                    List.class
                }, docs);
                check(enabled(ops, "btnSecond") && t.getSelectedRow() == 0, "actualizar conserva selección legacy");
                JComboBox<?> filter =(JComboBox<?>) field(ops, "filter");
                filter.setSelectedIndex(2);
                check(t.getRowCount() == 3, "agotados incluye legacy excluye inactivo");
                filter.setSelectedIndex(3);
                check(t.getRowCount() == 1, "filtro desactivado");
                filter.setSelectedIndex(0);
                setField(ops, "user", session("ADMIN"));
                t.setRowSelectionInterval(0, 0);
                invoke(ops, "updateButtons", new Class<?>[] {
                });
                check(enabled(ops, "btnSecond") && enabled(ops, "btnThird"), "admin puede reabastecer y editar");
                setField(ops, "user", session("CHEF"));
                invoke(ops, "updateButtons", new Class<?>[] {
                });
                check(!enabled(ops, "btnSecond") && !enabled(ops, "btnThird") && enabled(ops, "btnFourth"), "chef consulta alertas sin editar");
                ops.dispose();
                FrmOperations calls = new FrmOperations(null, "CALLS");
                check(!((JButton) field(calls, "btnFourth")).isVisible(), "no hay botón sin función");
                String text =(String) invoke(calls, "detailText", new Class<?>[] {
                    Document.class
                }, new Document("_id", "oculto").append("orderId", 99).append("tableNumber", 3).append("reason", "Consultar disponibilidad").append("state", "PENDING"));
                check(text.contains("Consultar sobre el menú") && text.contains("Mesa: 3") && !text.contains("oculto") && !text.contains("orderId"), "detalle legible sin identificadores internos");
                calls.dispose();
                FrmOperations recipes = new FrmOperations(null, "RECIPES");
                check(!((JButton) field(recipes, "btnFourth")).isVisible(), "recetas sin botón vacío");
                recipes.dispose();
                ec.edu.espe.saborcode.util.UiMessages.spanish();
                check("Aceptar".equals(UIManager.get("OptionPane.okButtonText")), "diálogo español");
                check(!ec.edu.espe.saborcode.util.UiMessages.error(new ArithmeticException()).contains("Exception"), "error de cantidad legible");
            } catch (Exception ex) {
                throw new RuntimeException(ex);
            }
        });
    }
    private static <T extends java.awt.Component> List<T> components(java.awt.Component root, Class<T> type) {
        List<T> result = new ArrayList<>();
        if (type.isInstance(root)) {
            result.add(type.cast(root));
        }
        if (root instanceof java.awt.Container c) {
            for (java.awt.Component child:c.getComponents()) {
                result.addAll(components(child, type));
            }
        }
        return result;
    }
    private static void recipeDialog() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            Document recipe = new Document("_id", "details:9").append("name", "Choclo").append("components", List.of(new Document("ingredient", "choclo").append("amount", 1000L).append("removable", "Choclo con queso")));
            Document product = new Document("description", "Choclo con queso");
            List<Document> ingredients = List.of(ingredient("choclo", null), ingredient("queso", true));
            java.util.concurrent.atomic.AtomicReference<Throwable> failure = new java.util.concurrent.atomic.AtomicReference<>();
            javax.swing.Timer timer = new javax.swing.Timer(120, e -> {
                for (java.awt.Window w:java.awt.Window.getWindows()) {
                    if (w instanceof JDialog d && d.isShowing() && "Editar receta".equals(d.getTitle())) {
                        ((javax.swing.Timer) e.getSource()).stop();
                        try {
                            JTable table = components(d, JTable.class).getFirst();
                            check(table.getRowCount() == 1, "editor muestra receta existente");
                            check("Choclo con queso".equals(table.getValueAt(0, 3)), "preserva grupo retirable");
                            table.setRowSelectionInterval(0, 0);
                            JTextField amount = components(d, JTextField.class).getFirst();
                            amount.setText("2");
                            components(d, JButton.class).stream().filter(b -> "Actualizar componente".equals(b.getText())).findFirst().orElseThrow().doClick();
                            check("2".equals(table.getValueAt(0, 1)), "edición gráfica de cantidad");
                            components(d, JButton.class).stream().filter(b -> "Guardar receta".equals(b.getText())).findFirst().orElseThrow().doClick();
                        } catch (Throwable ex) {
                            failure.set(ex);
                            d.dispose();
                        }
                        break;
                    }
                }
            });
            timer.start();
            List<Document> result = RecipeEditor.show(null, recipe, product, ingredients, true);
            timer.stop();
            if (failure.get() != null) {
                throw new AssertionError(failure.get());
            }
            check(result != null && ec.edu.espe.saborcode.util.QuantityUtil.scaled(result.getFirst().get("amount")) == 2000L, "editor devuelve cantidad guardada");
            check(((Number) recipe.getList("components", Document.class).getFirst().get("amount")).longValue() == 1000L, "editor no modifica original antes de guardar");
        });
    }
    private static void updated() throws Exception {
        var q = ec.edu.espe.saborcode.util.QuantityUtil.stored(7000);
        check(q.bigDecimalValue().compareTo(new java.math.BigDecimal("7")) == 0, "Mongo guarda cantidad real");
        Document old = new Document("stock", 7000L).append("minimum", 125L);
        Document changed = ec.edu.espe.saborcode.util.QuantityUtil.migrate("ingredients", old);
        check(ec.edu.espe.saborcode.util.QuantityUtil.scaled(changed.get("stock")) == 7000L, "migración conserva stock");
        check(ec.edu.espe.saborcode.util.QuantityUtil.migrate("ingredients", changed).isEmpty(), "migración idempotente");
        Document kitchen = new Document("reserved", List.of(new Document("ingredient", "coca-cola").append("quantity", 7000L)));
        Document m = ec.edu.espe.saborcode.util.QuantityUtil.migrate("kitchenOrders", kitchen);
        check(ec.edu.espe.saborcode.util.QuantityUtil.scaled(m.getList("reserved", Document.class).getFirst().get("quantity")) == 7000L, "reservas antiguas");
        check(ec.edu.espe.saborcode.util.DateUtil.format(Date.from(java.time.Instant.parse("2026-12-03T23:06:38.246Z"))).equals("03/12/2026 18:06:38"), "hora Ecuador");
        check(ec.edu.espe.saborcode.util.DateUtil.start(java.time.LocalDate.parse("2026-12-03")).toInstant().equals(java.time.Instant.parse("2026-12-03T05:00:00Z")), "límite día Ecuador");
        List<List<String>> rows = new ArrayList<>();
        for (int i = 0; i<80; i++) {
            rows.add(List.of(""+(i+1), "Mesa 4", "03/12/2026 18:06:38", "$1.50"));
        }
        var data = new ec.edu.espe.saborcode.model.ReportData("Ventas", "Del 2026-12-03 al 2026-12-03 (Ecuador)", "03/12/2026 18:06:38", List.of("Pedido", "Mesa", "Fecha de pago", "Total cobrado"), rows, "Total: $120.00");
        var file = java.nio.file.Path.of(System.getProperty("java.io.tmpdir"), "sabor-report-test.pdf");
        ec.edu.espe.saborcode.util.PdfExporter.export(data, file);
        check(java.nio.file.Files.size(file)>1000, "PDF de varias páginas");
    }
    private static void v13() throws Exception {
        var unit = new UnitSelection("", List.of(), Map.of());
        Order o = new Order(9, 2);
        CartLine drink = new CartLine(new Drink(new Drink(1, "Coca-Cola", 1.5), 2), List.of(unit, unit));
        CartLine extra = new CartLine(new ExtraPortion(new ExtraPortion(2, "Choclo", 1), 1), List.of(unit));
        drink.append(o);
        extra.append(o);
        check(drink.kind().equals("drinks") && drink.productId() == 1 && drink.quantity() == 2, "línea bebida");
        check(o.getDrinks().size() == 1 && o.getExtraPortions().size() == 1 && o.calculateTotal() == 4, "carrito mixto total");
        check(o.getId() == 9 && o.getTableNumber() == 2, "conserva cuenta de mesa");
        var data = new ReportData("Ventas", "Del 2026-12-08 al 2026-12-08 (Ecuador)", "08/12/2026 18:00:00", List.of("Pedido", "Mesa", "Fecha de pago", "Total cobrado"), List.of(List.of("1", "2", "08/12/2026 18:00:00", "$3.50"), List.of("2", "3", "08/12/2026 18:15:00", "$4.25")), "Pedidos pagados: 2 | Total cobrado: $7.75");
        java.nio.file.Path temp = java.nio.file.Path.of(System.getProperty("java.io.tmpdir"));
        var xlsx = temp.resolve("sabor-v13-test.xlsx");
        ec.edu.espe.saborcode.util.SpreadsheetExporter.xlsx(data, xlsx);
        try (var zip = new java.util.zip.ZipFile(xlsx.toFile())) {
            String sheet = new String(zip.getInputStream(zip.getEntry("xl/worksheets/sheet1.xml")).readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
            check(sheet.contains("<v>3.50</v>") && sheet.contains("<v>4.25</v>"), "XLSX importes numéricos");
            check(sheet.contains("autoFilter") && sheet.contains("frozen"), "XLSX filtros y encabezado fijo");
        }
    }
    public static void main(String[] args) throws Exception {
        inventory();
        roles();
        password();
        updated();
        v13();
        if (args.length>0 && args[0].equals("--ui")) {
            ui();
            regression();
            recipeDialog();
        }
        System.out.println("Comprobaciones correctas: "+passed);
    }
}
