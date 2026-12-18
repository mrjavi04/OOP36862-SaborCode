package ec.edu.espe.saborcode.dao;

import ec.edu.espe.saborcode.model.StorageKeys;
import ec.edu.espe.saborcode.util.DateUtil;
import java.io.IOException;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import org.bson.Document;
import static com.mongodb.client.model.Filters.and;
import static com.mongodb.client.model.Filters.eq;
import static com.mongodb.client.model.Filters.gte;
import static com.mongodb.client.model.Filters.lt;
import static com.mongodb.client.model.Sorts.ascending;
import static com.mongodb.client.model.Sorts.descending;

/**
 * SaborCodeV1.4.0
 * @author Anghelo Suntaxi, Daniel Sangoquiza, Denis Paucar, Codex, @ESPE
 */
public final class ReportDAO implements ReportRepository {
    private final OperationsRepository repository;

    public ReportDAO() {
        this(new OperationsDAO());
    }

    public ReportDAO(OperationsRepository repository) {
        this.repository = Objects.requireNonNull(repository);
    }

    @Override
    public List<Document> paid(LocalDate from, LocalDate to) throws IOException {
        return repository.list(StorageKeys.ORDERS, and(eq("paid", true), gte("paidAt", DateUtil.start(from)), lt("paidAt", DateUtil.start(to.plusDays(1)))), ascending("paidAt", "_id"));
    }

    @Override
    public List<Document> movements(LocalDate from, LocalDate to) throws IOException {
        return repository.list(StorageKeys.INVENTORY_MOVEMENTS, and(gte("date", DateUtil.start(from)), lt("date", DateUtil.start(to.plusDays(1)))), ascending("date"));
    }

    @Override
    public void save(Document d) throws IOException {
        repository.insert(StorageKeys.SALES_REPORTS, d);
    }

    @Override
    public List<Document> history() throws IOException {
        return repository.list(StorageKeys.SALES_REPORTS, new Document(), descending("createdAt"));
    }
}
