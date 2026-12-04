package ec.edu.espe.saborcode.model;
import java.util.List;
/**
 *
 * @author Anghelo Suntaxi, Daniel Sangoquiza, Denis Paucar, Codex, @ESPE
 */
public record ReportData(String title,String period,String generated,List<String> columns,List<List<String>> rows,String summary) {}
