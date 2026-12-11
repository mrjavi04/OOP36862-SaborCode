package ec.edu.espe.saborcode.controller;

import ec.edu.espe.saborcode.model.*;
import ec.edu.espe.saborcode.service.ReportService;
import java.io.IOException;
import java.time.LocalDate;
import java.util.List;
import org.bson.Document;

/**
 * SaborCodeV1.3.0
 * @author Anghelo Suntaxi, Daniel Sangoquiza, Denis Paucar, Codex, @ESPE
 */
public final class ReportController {
    private final Manager.Session user;
    public ReportController(Manager.Session user) {
        this.user = user;
    }

    public ReportData generate(String type, LocalDate from, LocalDate to, String filter) throws IOException {
        return ReportService.generate(user, type, from, to, filter);
    }

    public void save(ReportData report) throws IOException {
        ReportService.save(user, report);
    }

    public List<Document> history() throws IOException {
        return ReportService.history(user);
    }

    public ReportData historical(Document d) throws IOException {
        return ReportService.historical(user, d);
    }
}
