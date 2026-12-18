package ec.edu.espe.saborcode.controller;

import ec.edu.espe.saborcode.model.Manager;
import ec.edu.espe.saborcode.model.ReportData;
import ec.edu.espe.saborcode.service.ReportService;
import java.io.IOException;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import org.bson.Document;

/**
 * SaborCodeV1.4.0
 * @author Anghelo Suntaxi, Daniel Sangoquiza, Denis Paucar, Codex, @ESPE
 */
public final class ReportController {
    private final ReportService reportService;

    private final Manager.Session user;
    public ReportController(Manager.Session user) {
        this(user, new ReportService());
    }

    public ReportController(Manager.Session user, ReportService reportService) {
        this.reportService = Objects.requireNonNull(reportService);
        this.user = user;
    }

    public ReportData generate(String type, LocalDate from, LocalDate to, String filter) throws IOException {
        return reportService.generate(user, type, from, to, filter);
    }

    public void save(ReportData report) throws IOException {
        reportService.save(user, report);
    }

    public List<Document> history() throws IOException {
        return reportService.history(user);
    }

    public ReportData historical(Document d) throws IOException {
        return reportService.historical(user, d);
    }
}
