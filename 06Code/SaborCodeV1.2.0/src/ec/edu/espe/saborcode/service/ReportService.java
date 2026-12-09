package ec.edu.espe.saborcode.service;
import ec.edu.espe.saborcode.model.*;
import ec.edu.espe.saborcode.dao.ReportDAO;
import ec.edu.espe.saborcode.util.*;
import java.time.LocalDate;
import java.io.IOException;
import java.math.*;
import java.util.*;
import org.bson.Document;
/**
 *
 * @author Anghelo Suntaxi, Daniel Sangoquiza, Denis Paucar, Codex, @ESPE
 */
public final class ReportService {
    public static final List<String> TYPES=List.of("Ventas","Inventario","Movimientos de inventario","Productos vendidos");
    private static void authorize(Manager.Session user,String type)throws IOException{if(!TYPES.contains(type))throw new IOException("Reporte no válido.");AuthorizationService.require(user,type.equals("Inventario")?Permission.INVENTORY_VIEW:Permission.SALES);}
    private static String text(Object o){return Objects.toString(o,"—");}
    private static String qty(Object o){return InventoryService.format(QuantityUtil.scaled(o));}
    private static BigDecimal decimal(Object o){return o instanceof org.bson.types.Decimal128 d?d.bigDecimalValue():o instanceof Number n?new BigDecimal(n.toString()):BigDecimal.ZERO;}
    private static String money(BigDecimal d){return "$"+d.setScale(2,RoundingMode.HALF_UP).toPlainString();}
    public static ReportData generate(Manager.Session user,String type,LocalDate from,LocalDate to,String filter)throws IOException{
        authorize(user,type);if(from==null||to==null||from.isAfter(to))throw new IOException("Rango de fechas inválido.");List<List<String>> rows=new ArrayList<>();List<String> columns;String summary;String period=type.equals("Inventario")?"Existencias actuales":"Del "+from+" al "+to+" (Ecuador)";
        switch(type){
            case "Ventas"->{columns=List.of("Pedido","Mesa","Fecha de pago","Total cobrado");BigDecimal total=BigDecimal.ZERO;for(Document d:ReportDAO.paid(from,to)){if(!SearchUtil.matches(filter,d.get("_id"),d.get("tableNumber")))continue;BigDecimal v=decimal(d.get("total"));rows.add(List.of(text(d.get("_id")),text(d.get("tableNumber")),d.get("paidAt")==null?text(d.get("paidDate")):DateUtil.format(d.get("paidAt")),money(v)));total=total.add(v);}summary="Pedidos pagados: "+rows.size()+" | Total cobrado: "+money(total);}
            case "Inventario"->{columns=List.of("ID","Ingrediente","Unidad","Disponible","Mínimo","Estado");int low=0,empty=0;for(Document d:InventoryService.ingredients(user)){if(!SearchUtil.matches(filter,d.get("_id"),d.get("name")))continue;long stock=QuantityUtil.scaled(d.get("stock")),minimum=QuantityUtil.scaled(d.get("minimum"));boolean inactive=Boolean.FALSE.equals(d.getBoolean("active"));String status=inactive?"Desactivado":stock==0?"Agotado":stock<=minimum?"Stock bajo":"Disponible";if(!inactive&&stock==0)empty++;else if(!inactive&&stock<=minimum)low++;rows.add(List.of(text(d.get("_id")),text(d.get("name")),text(d.get("unit")),qty(d.get("stock")),qty(d.get("minimum")),status));}summary="Ingredientes: "+rows.size()+" | Agotados: "+empty+" | Stock bajo: "+low;}
            case "Movimientos de inventario"->{columns=List.of("Ingrediente","Movimiento","Cantidad","Antes","Después","Orden","Usuario","Fecha (EC)");for(Document d:ReportDAO.movements(from,to)){if(!SearchUtil.matches(filter,d.get("ingredient"),d.get("actor"),d.get("type")))continue;rows.add(List.of(text(d.get("ingredient")),text(d.get("type")),qty(d.get("quantity")),qty(d.get("before")),qty(d.get("after")),text(d.get("ticket")),text(d.get("actor")),DateUtil.format(d.get("date"))));}summary="Movimientos: "+rows.size();}
            default->{columns=List.of("Producto","Categoría","Cantidad vendida","Importe");Map<String,BigDecimal[]> grouped=new TreeMap<>();for(Document d:ReportDAO.paid(from,to)){for(String kind:List.of("details","drinks","extraPortions","sides")){List<Document> items=d.getList(kind,Document.class,List.of());for(Document item:items){Document prod=kind.equals("details")?item.get("dish",Document.class):item;if(prod==null)continue;String name=text(prod.get("name"));if(!SearchUtil.matches(filter,name,prod.get("_id")))continue;String category=switch(kind){case "details"->"Plato";case "drinks"->"Bebida";case "extraPortions"->"Extra";default->"Acompañamiento";};String key=name+"\u0001"+category;BigDecimal[] a=grouped.computeIfAbsent(key,k->new BigDecimal[]{BigDecimal.ZERO,BigDecimal.ZERO});BigDecimal count=decimal(item.get("quantity"));a[0]=a[0].add(count);a[1]=a[1].add(count.multiply(decimal(prod.get("price"))));}}}BigDecimal total=BigDecimal.ZERO,count=BigDecimal.ZERO;for(var e:grouped.entrySet()){String[] parts=e.getKey().split("\u0001",2);rows.add(List.of(parts[0],parts[1],e.getValue()[0].stripTrailingZeros().toPlainString(),money(e.getValue()[1])));total=total.add(e.getValue()[1]);count=count.add(e.getValue()[0]);}summary="Unidades vendidas: "+count.stripTrailingZeros().toPlainString()+" | Importe de productos: "+money(total);}
        }
        if(filter!=null&&!filter.isBlank())period+=" | Filtro: "+filter.trim();return new ReportData(type,period,DateUtil.format(new Date())+" — "+user.getUsername(),columns,rows,summary);
    }
    public static void save(Manager.Session user,ReportData report)throws IOException{authorize(user,report.title());ReportDAO.save(new Document("_id",UUID.randomUUID().toString()).append("reportType",report.title()).append("period",report.period()).append("generated",report.generated()).append("columns",report.columns()).append("rows",report.rows()).append("summary",report.summary()).append("createdAt",new Date()).append("actor",user.getUsername()));}
    public static List<Document> history(Manager.Session user)throws IOException{AuthorizationService.require(user,Permission.INVENTORY_VIEW);return ReportDAO.history().stream().filter(d->AuthorizationService.has(user,Permission.SALES)||"Inventario".equals(d.getString("reportType"))).toList();}
    public static ReportData historical(Manager.Session user,Document d)throws IOException{String type=d.getString("reportType");if(type==null){authorize(user,"Ventas");List<List<String>> rows=new ArrayList<>();for(Document order:d.getList("orders",Document.class,List.of()))rows.add(List.of(text(order.get("orderId")),text(order.get("tableNumber")),money(decimal(order.get("total")))));return new ReportData("Ventas",text(d.get("date")),DateUtil.format(d.get("createdAt")),List.of("Pedido","Mesa","Total cobrado"),rows,"Total cobrado: "+money(decimal(d.get("total"))));}authorize(user,type);List<List<String>> rows=new ArrayList<>();for(Object r:d.getList("rows",List.class,List.of())){List<String> line=new ArrayList<>();for(Object v:(List<?>)r)line.add(text(v));rows.add(line);}return new ReportData(type,text(d.get("period")),text(d.get("generated")),d.getList("columns",String.class),rows,text(d.get("summary")));}
}
