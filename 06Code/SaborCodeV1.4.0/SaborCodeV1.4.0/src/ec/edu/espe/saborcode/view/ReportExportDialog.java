package ec.edu.espe.saborcode.view;

import ec.edu.espe.saborcode.model.ReportData;
import ec.edu.espe.saborcode.util.DateUtil;
import ec.edu.espe.saborcode.util.PdfExporter;
import ec.edu.espe.saborcode.util.SpreadsheetExporter;
import java.awt.Component;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Locale;
import javax.swing.JFileChooser;
import javax.swing.JOptionPane;
import javax.swing.filechooser.FileNameExtensionFilter;

/**
 * SaborCodeV1.4.0
 * @author Anghelo Suntaxi, Daniel Sangoquiza, Denis Paucar, Codex, @ESPE
 */
final class ReportExportDialog {
    static boolean export(Component parent, ReportData report, String format) throws IOException {
        if (!format.equals("pdf") && !format.equals("xlsx")) {
            throw new IOException("Formato no válido.");
        }
        JFileChooser chooser = new JFileChooser();
        chooser.setFileFilter(new FileNameExtensionFilter(format.equals("xlsx") ? "Excel" : "PDF", format));
        chooser.setSelectedFile(new File("Reporte_" + report.title().replaceAll("[^\\p{L}\\p{N}]+", "_") + "_" + DateUtil.today() + "." + format));
        if (chooser.showSaveDialog(parent) != JFileChooser.APPROVE_OPTION) {
            return false;
        }
        Path file = chooser.getSelectedFile().toPath().toAbsolutePath();
        if (!file.toString().toLowerCase(Locale.ROOT).endsWith("." + format)) {
            file = Path.of(file + "." + format);
        }
        if (Files.exists(file) && JOptionPane.showConfirmDialog(parent, "¿Reemplazar el archivo existente?", "Confirmar", JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) {
            return false;
        }
        Path temp = Files.createTempFile(file.getParent(), "sabor-reporte-", ".tmp");
        try {
            switch (format) {
                case "pdf" -> PdfExporter.export(report, temp);
                case "xlsx" -> SpreadsheetExporter.xlsx(report, temp);
                default -> throw new IOException("Formato no válido.");
            }
            Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING);
        } finally {
            Files.deleteIfExists(temp);
        }
        JOptionPane.showMessageDialog(parent, "Reporte guardado en:\n" + file);
        return true;
    }
}
