package ec.edu.espe.saborcode.dao;

import java.io.IOException;
import java.time.LocalDate;
import java.util.List;
import org.bson.Document;

/**
 * SaborCodeV1.4.0
 * @author Anghelo Suntaxi, Daniel Sangoquiza, Denis Paucar, Codex, @ESPE
 */
public interface ReportRepository {
    List<Document> paid(LocalDate from, LocalDate to) throws IOException;

    List<Document> movements(LocalDate from, LocalDate to) throws IOException;

    void save(Document d) throws IOException;

    List<Document> history() throws IOException;

}
