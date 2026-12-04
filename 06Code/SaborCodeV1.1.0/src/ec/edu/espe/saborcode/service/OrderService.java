package ec.edu.espe.saborcode.service;

import ec.edu.espe.saborcode.model.*;
import ec.edu.espe.saborcode.dao.*;
import static ec.edu.espe.saborcode.dao.OperationsDAO.*;
import com.mongodb.client.*;
import static com.mongodb.client.model.Filters.*;
import static com.mongodb.client.model.Updates.*;
import static com.mongodb.client.model.Sorts.*;
import org.bson.Document;
import org.bson.conversions.Bson;
import java.io.IOException;
import java.util.*;
import static ec.edu.espe.saborcode.util.QuantityUtil.*;
/**
 *
 * @author Anghelo Suntaxi, Daniel Sangoquiza, Denis Paucar, Codex, @ESPE
 */
public final class OrderService {
    private static final List<String> KINDS=List.of("details","extraPortions","drinks","sides");
    private static Document current(ClientSession s,int id) throws IOException {
        Document d=first("orders",s,and(eq("_id",id),eq("active",true),eq("paid",false)));if(d==null)throw new IOException("La cuenta ya no está abierta.");return d;
    }
    private static void touch(ClientSession s,int id) throws IOException {
        if(update("orders",s,and(eq("_id",id),eq("active",true),eq("paid",false)),combine(inc("operationRevision",1),set("updatedAt",new Date()))).getMatchedCount()!=1)throw new IOException("Cuenta cerrada.");
    }
    private static List<Document> items(Document d,String kind) {return new ArrayList<>(d.getList(kind,Document.class));}
    private static void compare(Document current,Document next,String kind,int index,boolean adding) throws IOException {
        for(String k:KINDS) {
            List<Document> a=items(current,k), b=items(next,k);
            if(k.equals(kind)) {if(adding){if(index!=b.size()-1)throw new IOException("Artículo inválido.");b.remove(index);}else{if(index<0||index>=a.size())throw new IOException("Artículo no encontrado.");a.remove(index);}}
            if(!a.equals(b))throw new IOException("La cuenta cambió en otra computadora. Vuelva a consultar.");
        }
    }
    public static String open(Manager.Session user,int table) throws IOException {
        AuthorizationService.require(user,Permission.TABLE_MANAGE);return openDiner(table).getString("customerToken");
    }
    public static Document openDiner(int table) throws IOException {
        RestaurantDAO.loadCloudTables();OperationsDAO.prepareCollections();
        String token=UUID.randomUUID().toString().replace("-","");
        return OperationsDAO.transaction(s->{
            if(update("tables",s,and(eq("_id",table),ne("active",false)),inc("operationRevision",1)).getMatchedCount()!=1)throw new IOException("Mesa no existe.");
            if(first("orders",s,and(eq("tableNumber",table),eq("active",true)))!=null)throw new IOException("Mesa ocupada.");
            int id=OperationsDAO.sequence(s,"orders_sequence");Order o=new Order(id,table);
            Document account=RestaurantDAO.orderDocument(o).append("_id",id).append("active",true).append("paid",false).append("customerToken",token).append("createdAt",new Date()).append("updatedAt",new Date());insert("orders",s,account);return account;
        });
    }
    public static String tableCode(Manager.Session user,int id) throws IOException {
        AuthorizationService.require(user,Permission.TABLE_MANAGE);OperationsDAO.prepareCollections();
        return OperationsDAO.transaction(s->{Document d=current(s,id);String code=d.getString("customerToken");if(code==null){code=UUID.randomUUID().toString().replace("-","");update("orders",s,eq("_id",id),set("customerToken",code));}return code;});
    }
    public static void add(Manager.Session user,Order order,String kind,int productId,List<UnitSelection> units,String label) throws IOException {
        AuthorizationService.require(user,Permission.ORDER_ADD);AuthorizationService.requireOrder(user,order.getId());OperationsDAO.prepareCollections();
        Document next=RestaurantDAO.orderDocument(order);int index=items(next,kind).size()-1;
        OperationsDAO.transaction(s->{Document old=current(s,order.getId());compare(old,next,kind,index,true);
            if(!Objects.equals(old.get("tableNumber"),next.get("tableNumber")))throw new IOException("Mesa incorrecta.");
            CatalogService.requireAvailable(s,kind,productId,units,items(next,kind).get(index));
            Map<String,Long> required=InventoryService.requirements(s,kind+":"+productId,units);
            int ticket=OperationsDAO.sequence(s,"kitchen_sequence");
            List<Document> reserved=new ArrayList<>();for(var e:required.entrySet()){InventoryService.change(s,e.getKey(),-e.getValue(),"RESERVA",ticket,user.getUsername());reserved.add(new Document("ingredient",e.getKey()).append("quantity",stored(e.getValue())));}
            update("orders",s,eq("_id",order.getId()),combine(set("updatedAt",new Date()),inc("operationRevision",1),new Document("$set",next)));
            insert("kitchenOrders",s,new Document("_id",ticket).append("orderId",order.getId()).append("tableNumber",order.getTableNumber()).append("kind",kind).append("index",index).append("description",label).append("state","PENDING").append("reserved",reserved).append("createdAt",new Date()).append("actor",user.getUsername()));return null;
        });
    }
    public static void remove(Manager.Session user,Order order,String kind,int index) throws IOException {
        AuthorizationService.require(user,Permission.ORDER_CANCEL);AuthorizationService.requireOrder(user,order.getId());OperationsDAO.prepareCollections();Document next=RestaurantDAO.orderDocument(order);
        OperationsDAO.transaction(s->{Document old=current(s,order.getId());compare(old,next,kind,index,false);
            Bson filter=and(eq("orderId",order.getId()),eq("kind",kind),eq("index",index),ne("state","CANCELLED"));Document ticket=first("kitchenOrders",s,filter);
            if(ticket==null)throw new IOException("Artículo anterior a V1.2.0 sin reserva. No se puede cancelar desde inventario; gestione la cuenta anterior.");
            if(!"PENDING".equals(ticket.getString("state")))throw new IOException("Solo se cancela un artículo antes de empezar a prepararlo.");
            for(Document r:ticket.getList("reserved",Document.class))InventoryService.change(s,r.getString("ingredient"),scaled(r.get("quantity")),"DEVOLUCION",ticket.getInteger("_id"),user.getUsername());
            update("kitchenOrders",s,eq("_id",ticket.getInteger("_id")),combine(set("state","CANCELLED"),set("updatedAt",new Date())));
            updateMany("kitchenOrders",s,and(eq("orderId",order.getId()),eq("kind",kind),gt("index",index),ne("state","CANCELLED")),inc("index",-1));
            update("orders",s,eq("_id",order.getId()),combine(new Document("$set",next),set("updatedAt",new Date()),inc("operationRevision",1)));return null;
        });
    }
    public static List<Document> kitchen(Manager.Session user) throws IOException {AuthorizationService.require(user,Permission.KITCHEN_VIEW);return OperationsDAO.list("kitchenOrders",new Document(),ascending("_id"));}
    public static void advance(Manager.Session user,int ticket,String expected) throws IOException {
        String next=switch(expected){case "PENDING"->"PREPARING";case "PREPARING"->"READY";case "READY"->"DELIVERED";default->throw new IOException("Estado no permite avanzar.");};
        AuthorizationService.require(user,"READY".equals(expected)?Permission.DELIVER:Permission.PREPARE);
        OperationsDAO.transaction(s->{Document d=first("kitchenOrders",s,and(eq("_id",ticket),eq("state",expected)));if(d==null)throw new IOException("La orden cambió. Actualice.");
            touch(s,d.getInteger("orderId"));update("kitchenOrders",s,eq("_id",ticket),combine(set("state",next),set("updatedAt",new Date()),set("lastActor",user.getUsername())));return null;});
    }
    public static void pay(Manager.Session user,Order order) throws IOException {
        AuthorizationService.require(user,Permission.PAY);order.setTip(new Tip(0));OperationsDAO.prepareCollections();Document next=RestaurantDAO.orderDocument(order);
        OperationsDAO.transaction(s->{Document old=current(s,order.getId());compare(old,next,"",0,false);
            if(first("kitchenOrders",s,and(eq("orderId",order.getId()),nin("state","DELIVERED","CANCELLED")))!=null)throw new IOException("Existen órdenes que aún no se entregaron.");
            update("orders",s,eq("_id",order.getId()),combine(new Document("$set",next),unset("tipPercentage"),set("paid",true),set("paidDate",RestaurantDAO.today()),set("paidAt",new Date()),set("updatedAt",new Date()),inc("operationRevision",1)));
            updateMany("waiterCalls",s,and(eq("orderId",order.getId()),ne("state","DONE")),set("state","DONE"));return null;});order.setPaid(true);
    }
    public static void release(Manager.Session user,Order order) throws IOException {
        AuthorizationService.require(user,Permission.TABLE_MANAGE);OperationsDAO.prepareCollections();
        OperationsDAO.transaction(s->{Document d=first("orders",s,and(eq("_id",order.getId()),eq("active",true)));if(d==null)throw new IOException("Mesa cerrada.");
            if(!Boolean.TRUE.equals(d.getBoolean("paid"))&&KINDS.stream().anyMatch(k->!items(d,k).isEmpty()))throw new IOException("La mesa tiene productos pendientes de cobro.");
            update("orders",s,eq("_id",order.getId()),combine(set("active",false),set("releasedAt",new Date()),inc("operationRevision",1)));
            updateMany("waiterCalls",s,and(eq("orderId",order.getId()),ne("state","DONE")),set("state","DONE"));return null;});
    }
}
