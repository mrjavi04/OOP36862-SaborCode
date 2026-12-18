package ec.edu.espe.saborcode.service;

import ec.edu.espe.saborcode.dao.ReportDAO;
import ec.edu.espe.saborcode.dao.ReportRepository;
import ec.edu.espe.saborcode.model.Manager;
import ec.edu.espe.saborcode.model.Permission;
import ec.edu.espe.saborcode.model.ReportData;
import ec.edu.espe.saborcode.model.StorageKeys;
import ec.edu.espe.saborcode.util.DateUtil;
import ec.edu.espe.saborcode.util.QuantityUtil;
import ec.edu.espe.saborcode.util.SearchUtil;
import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;
import java.util.UUID;
import org.bson.Document;
import org.bson.types.Decimal128;

/**
 * SaborCodeV1.4.0
 * @author Anghelo Suntaxi, Daniel Sangoquiza, Denis Paucar, Codex, @ESPE
 */
public final class ReportService {
    private final ReportRepository repository;
    private final InventoryService inventoryService;

    public ReportService() {
        this(new ReportDAO(), new InventoryService());
    }

    public ReportService(ReportRepository repository, InventoryService inventoryService) {
        this.repository = Objects.requireNonNull(repository);
        this.inventoryService = Objects.requireNonNull(inventoryService);
    }

    public static final List<String> TYPES = List.of("Ventas", "Inventario", "Movimientos de inventario", "Productos vendidos");
    private static void authorize(Manager.Session user, String type) throws IOException {
        if (!TYPES.contains(type)) {
            throw new IOException("Reporte no válido.");
        }
        AuthorizationService.require(user, type.equals("Inventario") ? Permission.INVENTORY_VIEW : Permission.SALES);
    }

    private static String text(Object o) {
        return Objects.toString(o, "—");
    }

    private static String qty(Object o) {
        return InventoryService.format(QuantityUtil.scaled(o));
    }

    private static BigDecimal decimal(Object o) {
        return o instanceof Decimal128 d ? d.bigDecimalValue():o instanceof Number n ? new BigDecimal(n.toString()):BigDecimal.ZERO;
    }

    private static String money(BigDecimal d) {
        return "$" + d.setScale(2, RoundingMode.HALF_UP).toPlainString();
    }

    public ReportData generate(Manager.Session user, String type, LocalDate from, LocalDate to, String filter) throws IOException {
        authorize(user, type);
        if (from == null || to == null || from.isAfter(to)) {
            throw new IOException("Rango de fechas inválido.");
        }
        String period = type.equals("Inventario") ? "Existencias actuales" : "Del "  +  from  +  " al "  +  to  +  " (Ecuador)";
        if (filter != null && !filter.isBlank()) {
            period += " | Filtro: "  +  filter.trim();
        }
        return switch (type) {
            case "Ventas" -> sales(from, to, filter, period, user);
            case "Inventario" -> inventory(user, filter, period);
            case "Movimientos de inventario" -> movements(from, to, filter, period, user);
            default -> productsSold(from, to, filter, period, user);
        };
    }

    private ReportData sales(LocalDate from, LocalDate to, String filter, String period, Manager.Session reportUser) throws IOException {
        List<List<String>> rows = new ArrayList<>();
        List<String> columns = List.of("Pedido", "Mesa", "Fecha de pago", "Base imponible", "IVA incluido", "Propina", "Total cobrado");
        BigDecimal total = BigDecimal.ZERO;
        for (Document d : repository.paid(from, to)) {
            if (!SearchUtil.matches(filter, d.get("_id"), d.get("tableNumber"))) {
                continue;
            }
            BigDecimal v = decimal(d.get("total"));
            rows.add(List.of(text(d.get("_id")), text(d.get("tableNumber")), DateUtil.format(d.get("paidAt")), d.get("taxBase") == null ? "—" : money(decimal(d.get("taxBase"))), d.get("vat") == null ? "—" : money(decimal(d.get("vat"))), d.get("tipAmount") == null ? "—" : money(decimal(d.get("tipAmount"))), money(v)));
            total = total.add(v);
        }
        String summary = "Pedidos pagados: " + rows.size() + " | Total cobrado: " + money(total);
        return new ReportData("Ventas", period, DateUtil.format(new Date())  +  " — "  +  reportUser.getUsername(), columns, rows, summary);
    }

    private ReportData inventory(Manager.Session user, String filter, String period) throws IOException {
        List<List<String>> rows = new ArrayList<>();
        List<String> columns = List.of("ID", "Ingrediente", "Unidad", "Disponible", "Mínimo", "Estado");
        int low = 0, empty = 0;
        for (Document d : inventoryService.ingredients(user)) {
            if (!SearchUtil.matches(filter, d.get("_id"), d.get("name"))) {
                continue;
            }
            long stock = QuantityUtil.scaled(d.get("stock")), minimum = QuantityUtil.scaled(d.get("minimum"));
            boolean inactive = Boolean.FALSE.equals(d.getBoolean("active"));
            String status = inactive ? "Desactivado" : stock == 0 ? "Agotado" : stock <= minimum ? "Stock bajo" : "Disponible";
            if (!inactive && stock == 0) {
                empty++;
            } else if (!inactive && stock <= minimum) {
                low++;
            }
            rows.add(List.of(text(d.get("_id")), text(d.get("name")), text(d.get("unit")), qty(d.get("stock")), qty(d.get("minimum")), status));
        }
        String summary = "Ingredientes: " + rows.size() + " | Agotados: " + empty + " | Stock bajo: " + low;
        return new ReportData("Inventario", period, DateUtil.format(new Date())  +  " — "  +  user.getUsername(), columns, rows, summary);
    }

    private ReportData movements(LocalDate from, LocalDate to, String filter, String period, Manager.Session reportUser) throws IOException {
        List<List<String>> rows = new ArrayList<>();
        List<String> columns = List.of("Ingrediente", "Movimiento", "Cantidad", "Antes", "Después", "Orden", "Usuario", "Fecha (EC)");
        for (Document d : repository.movements(from, to)) {
            if (!SearchUtil.matches(filter, d.get("ingredient"), d.get("actor"), d.get("type"))) {
                continue;
            }
            rows.add(List.of(text(d.get("ingredient")), text(d.get("type")), qty(d.get("quantity")), qty(d.get("before")), qty(d.get("after")), text(d.get("ticket")), text(d.get("actor")), DateUtil.format(d.get("date"))));
        }
        String summary = "Movimientos: " + rows.size();
        return new ReportData("Movimientos de inventario", period, DateUtil.format(new Date())  +  " — "  +  reportUser.getUsername(), columns, rows, summary);
    }

    private ReportData productsSold(LocalDate from, LocalDate to, String filter, String period, Manager.Session reportUser) throws IOException {
        List<List<String>> rows = new ArrayList<>();
        List<String> columns = List.of("Producto", "Categoría", "Cantidad vendida", "Importe");
        Map<String, BigDecimal[]> grouped = new TreeMap<>();
        for (Document d : repository.paid(from, to)) {
            for (String kind : List.of(StorageKeys.DETAILS, StorageKeys.DRINKS, StorageKeys.EXTRA_PORTIONS, StorageKeys.SIDES)) {
                List<Document> items = d.getList(kind, Document.class, List.of());
                for (Document item : items) {
                    Document prod = kind.equals(StorageKeys.DETAILS) ? item.get("dish", Document.class):item;
                    if (prod == null) {
                        continue;
                    }
                    String name = text(prod.get("name"));
                    if (!SearchUtil.matches(filter, name, prod.get("_id"))) {
                        continue;
                    }
                    String category = switch (kind) {
                        case StorageKeys.DETAILS -> "Plato";
                        case StorageKeys.DRINKS -> "Bebida";
                        case StorageKeys.EXTRA_PORTIONS -> "Extra";
                        default -> "Acompañamiento";
                    };
                    String key = name + "\u0001" + category;
                    BigDecimal[] a = grouped.computeIfAbsent(key, k -> new BigDecimal[] {
                        BigDecimal.ZERO, BigDecimal.ZERO
                    });
                    BigDecimal count = decimal(item.get("quantity"));
                    a[0] = a[0].add(count);
                    a[1] = a[1].add(count.multiply(decimal(prod.get("price"))));
                }
            }
        }
        BigDecimal total = BigDecimal.ZERO, count = BigDecimal.ZERO;
        for (var e : grouped.entrySet()) {
            String[] parts = e.getKey().split("\u0001", 2);
            rows.add(List.of(parts[0], parts[1], e.getValue()[0].stripTrailingZeros().toPlainString(), money(e.getValue()[1])));
            total = total.add(e.getValue()[1]);
            count = count.add(e.getValue()[0]);
        }
        String summary = "Unidades vendidas: " + count.stripTrailingZeros().toPlainString() + " | Importe de productos: " + money(total);
        return new ReportData("Productos vendidos", period, DateUtil.format(new Date())  +  " — "  +  reportUser.getUsername(), columns, rows, summary);
    }

    public void save(Manager.Session user, ReportData report) throws IOException {
        authorize(user, report.title());
        repository.save(new Document("_id", UUID.randomUUID().toString()).append("reportType", report.title()).append("period", report.period()).append("generated", report.generated()).append("columns", report.columns()).append("rows", report.rows()).append("summary", report.summary()).append("createdAt", new Date()).append("actor", user.getUsername()));
    }

    public List<Document> history(Manager.Session user) throws IOException {
        AuthorizationService.require(user, Permission.INVENTORY_VIEW);
        return repository.history().stream().filter(d -> AuthorizationService.has(user, Permission.SALES) || "Inventario".equals(d.getString("reportType"))).toList();
    }

    public ReportData historical(Manager.Session user, Document d) throws IOException {
        String type = d.getString("reportType");
        if (type == null) {
            authorize(user, "Ventas");
            List<List<String>> rows = new ArrayList<>();
            for (Document order : d.getList(StorageKeys.ORDERS, Document.class, List.of())) {
                rows.add(List.of(text(order.get("orderId")), text(order.get("tableNumber")), money(decimal(order.get("total")))));
            }
            return new ReportData("Ventas", text(d.get("date")), DateUtil.format(d.get("createdAt")), List.of("Pedido", "Mesa", "Total cobrado"), rows, "Total cobrado: " + money(decimal(d.get("total"))));
        }
        authorize(user, type);
        List<List<String>> rows = new ArrayList<>();
        for (Object r : d.getList("rows", List.class, List.of())) {
            List<String> line = new ArrayList<>();
            for (Object v:(List<?>) r) {
                line.add(text(v));
            }
            rows.add(line);
        }
        return new ReportData(type, text(d.get("period")), text(d.get("generated")), d.getList("columns", String.class), rows, text(d.get("summary")));
    }
}
