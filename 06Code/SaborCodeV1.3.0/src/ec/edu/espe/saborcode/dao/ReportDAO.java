package ec.edu.espe.saborcode.dao;

import ec.edu.espe.saborcode.util.DateUtil;
import java.io.IOException;
import java.time.LocalDate;
import java.util.List;
import org.bson.Document;
import static com.mongodb.client.model.Filters.*;
import static com.mongodb.client.model.Sorts.*;

/**
 * SaborCodeV1.3.0
 * @author Anghelo Suntaxi, Daniel Sangoquiza, Denis Paucar, Codex, @ESPE
 */
public final class ReportDAO {
    public static List<Document> paid(LocalDate from, LocalDate to) throws IOException {
        return OperationsDAO.list("orders", and(eq("paid", true), or(and(gte("paidAt", DateUtil.start(from)), lt("paidAt", DateUtil.start(to.plusDays(1)))), and(eq("paidAt", null), gte("paidDate", from.toString()), lte("paidDate", to.toString())))), ascending("paidAt", "_id"));
    }

    public static List<Document> movements(LocalDate from, LocalDate to) throws IOException {
        return OperationsDAO.list("inventoryMovements", and(gte("date", DateUtil.start(from)), lt("date", DateUtil.start(to.plusDays(1)))), ascending("date"));
    }

    public static void save(Document d) throws IOException {
        OperationsDAO.insert("salesReports", d);
    }

    public static List<Document> history() throws IOException {
        return OperationsDAO.list("salesReports", new Document(), descending("createdAt"));
    }
}
