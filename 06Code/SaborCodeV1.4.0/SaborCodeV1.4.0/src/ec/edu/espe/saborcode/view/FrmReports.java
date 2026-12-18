package ec.edu.espe.saborcode.view;

import ec.edu.espe.saborcode.controller.ReportController;
import ec.edu.espe.saborcode.model.Manager;
import ec.edu.espe.saborcode.model.Permission;
import ec.edu.espe.saborcode.model.ReportData;
import ec.edu.espe.saborcode.service.AuthorizationService;
import ec.edu.espe.saborcode.service.ReportService;
import ec.edu.espe.saborcode.util.DateUtil;
import ec.edu.espe.saborcode.util.UiMessages;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.print.PrinterException;
import java.io.IOException;
import java.text.MessageFormat;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.table.DefaultTableModel;
import org.bson.Document;

/**
 * SaborCodeV1.4.0
 * @author Anghelo Suntaxi, Daniel Sangoquiza, Denis Paucar, Codex, @ESPE
 */
public final class FrmReports extends JDialog {
    private final ReportController controller;
    private final Manager.Session user;
    private final JComboBox<String> types = new JComboBox<>(ReportService.TYPES.toArray(String[]::new));
    private final JTextField from = new JTextField(DateUtil.today().toString(), 10);
    private final JTextField to = new JTextField(DateUtil.today().toString(), 10);
    private final JTextField filter = new JTextField(13);
    private final JTable table = new JTable();
    private final JLabel summary = new JLabel("Seleccione un reporte y presione Generar.");
    private final JButton save = new JButton("Guardar en MongoDB");
    private final JButton pdf = new JButton("Exportar PDF");
    private final JButton excel = new JButton("Exportar Excel");
    private final JButton print = new JButton("Imprimir");
    private ReportData current;
    public FrmReports(JFrame parent, Manager.Session user) {
        super(parent, "SaborCodeV1.4.0 — Reportes", true);
        this.user = user;
        controller = new ReportController(user);
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        setLayout(new BorderLayout(8, 8));
        add(createControls(), BorderLayout.NORTH);
        table.setFillsViewportHeight(true);
        add(new JScrollPane(table), BorderLayout.CENTER);
        add(createReportActions(), BorderLayout.SOUTH);
        setReportActionsEnabled(false);
        if (!AuthorizationService.has(user, Permission.SALES)) {
            types.setSelectedItem("Inventario");
            types.setEnabled(false);
        }
        types.addActionListener(event -> dates());
        dates();
        setSize(1120, 550);
        setMinimumSize(new Dimension(800, 400));
        setLocationRelativeTo(parent);
    }

    private JPanel createControls() {
        JPanel controls = new JPanel(new FlowLayout(FlowLayout.LEFT));
        controls.add(new JLabel("Reporte:"));
        controls.add(types);
        controls.add(new JLabel("Desde (AAAA-MM-DD):"));
        controls.add(from);
        controls.add(new JLabel("Hasta:"));
        controls.add(to);
        controls.add(new JLabel("Buscar:"));
        controls.add(filter);
        JButton generate = new JButton("Generar");
        JButton history = new JButton("Historial");
        generate.addActionListener(event -> run(this::generateReport));
        history.addActionListener(event -> run(this::showHistory));
        controls.add(generate);
        controls.add(history);
        controls.setPreferredSize(new Dimension(900, 70));
        return controls;
    }

    private JPanel createReportActions() {
        JPanel panel = new JPanel(new BorderLayout());
        panel.add(summary, BorderLayout.NORTH);
        JPanel buttons = new JPanel();
        buttons.add(save);
        buttons.add(pdf);
        buttons.add(excel);
        buttons.add(print);
        JButton back = new JButton("Volver");
        back.addActionListener(e -> dispose());
        buttons.add(back);
        panel.add(buttons, BorderLayout.CENTER);
        save.addActionListener(event -> run(this::saveReport));
        pdf.addActionListener(event -> run(() -> exportReport("pdf")));
        excel.addActionListener(event -> run(() -> exportReport("xlsx")));
        print.addActionListener(event -> run(this::printReport));
        return panel;
    }

    private void generateReport() throws IOException {
        String type = (String) types.getSelectedItem();
        boolean inventory = type.equals("Inventario");
        LocalDate start = inventory ? DateUtil.today() : LocalDate.parse(from.getText().trim());
        LocalDate end = inventory ? start : LocalDate.parse(to.getText().trim());
        showReport(controller.generate(type, start, end, filter.getText()));
    }

    private void saveReport() throws IOException {
        controller.save(current);
        JOptionPane.showMessageDialog(this, "Reporte guardado en MongoDB.");
    }

    private void exportReport(String format) throws IOException {
        checkAccess();
        ReportExportDialog.export(this, current, format);
    }

    private void printReport() throws IOException, PrinterException {
        checkAccess();
        String header = "SaborCode — "  +  current.title()  +  " | "  +  escapeMessage(current.period());
        String footer = "Página {0} — "  +  escapeMessage(current.summary());
        table.print(JTable.PrintMode.FIT_WIDTH, new MessageFormat(header), new MessageFormat(footer));
    }

    private String escapeMessage(String value) {
        return value.replace("'", "''").replace("{", "'{'");
    }

    private void showHistory() throws IOException {
        List<Document> documents = controller.history();
        if (documents.isEmpty()) {
            JOptionPane.showMessageDialog(this, "No hay reportes guardados.");
            return;
        }
        String[] labels = documents.stream().map(this::historyLabel).toArray(String[]::new);
        JList<String> list = new JList<>(labels);
        list.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        list.setSelectedIndex(0);
        JScrollPane pane = new JScrollPane(list);
        pane.setPreferredSize(new Dimension(650, 220));
        if (JOptionPane.showConfirmDialog(this, pane, "Reportes históricos", JOptionPane.OK_CANCEL_OPTION)
 == JOptionPane.OK_OPTION && list.getSelectedIndex() >= 0) {
            showReport(controller.historical(documents.get(list.getSelectedIndex())));
        }
    }

    private String historyLabel(Document document) {
        return Objects.toString(document.get("reportType"), "Ventas")  +  " | "
                 +  DateUtil.format(document.get("createdAt"))  +  " | "
                 +  Objects.toString(document.get("period"), Objects.toString(document.get("date"), ""));
    }

    private void setReportActionsEnabled(boolean enabled) {
        save.setEnabled(enabled);
        pdf.setEnabled(enabled);
        excel.setEnabled(enabled);
        print.setEnabled(enabled);
    }

    private void dates() {
        boolean use = !"Inventario".equals(types.getSelectedItem());
        from.setEnabled(use);
        to.setEnabled(use);
    }

    private void checkAccess() throws IOException {
        AuthorizationService.require(user, current.title().equals("Inventario") ? Permission.INVENTORY_VIEW : Permission.SALES);
    }

    private void showReport(ReportData report) {
        current = report;
        DefaultTableModel model = new DefaultTableModel(report.columns().toArray(), 0) {
            public boolean isCellEditable(int r, int c) {
                return false;
            }
        };
        for (List<String> row : report.rows()) {
            model.addRow(row.toArray());
        }
        table.setModel(model);
        summary.setText(report.period() + " | " + report.summary());
        setReportActionsEnabled(true);
    }

    @FunctionalInterface
    private interface Action {
        void execute() throws Exception;
    }

    private void run(Action action) {
        try {
            action.execute();
        } catch (Exception e) {
            JOptionPane.showMessageDialog(this, UiMessages.error(e), "No se completó la operación", JOptionPane.ERROR_MESSAGE);
        }
    }
}
