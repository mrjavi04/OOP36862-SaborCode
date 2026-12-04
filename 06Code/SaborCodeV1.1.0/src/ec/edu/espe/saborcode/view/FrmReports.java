package ec.edu.espe.saborcode.view;
import ec.edu.espe.saborcode.controller.ReportController;
import ec.edu.espe.saborcode.model.*;
import ec.edu.espe.saborcode.service.*;
import ec.edu.espe.saborcode.util.*;
import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.time.LocalDate;
import java.util.List;
import java.nio.file.Path;
import java.text.MessageFormat;
import org.bson.Document;
/**
 *
 * @author Anghelo Suntaxi, Daniel Sangoquiza, Denis Paucar, Codex, @ESPE
 */
public final class FrmReports extends JDialog {
    private final ReportController controller;
    private final Manager.Session user;
    private final JComboBox<String> types=new JComboBox<>(ReportService.TYPES.toArray(String[]::new));
    private final JTextField from=new JTextField(DateUtil.today().toString(),10),to=new JTextField(DateUtil.today().toString(),10),filter=new JTextField(13);
    private final JTable table=new JTable();private final JLabel summary=new JLabel("Seleccione un reporte y presione Generar.");
    private final JButton save=new JButton("Guardar en MongoDB"),pdf=new JButton("Exportar PDF"),print=new JButton("Imprimir");private ReportData current;
    public FrmReports(JFrame parent,Manager.Session user){super(parent,"SaborCodeV1.2.0 — Reportes",true);this.user=user;controller=new ReportController(user);setDefaultCloseOperation(DISPOSE_ON_CLOSE);setLayout(new BorderLayout(8,8));
        JPanel controls=new JPanel(new FlowLayout(FlowLayout.LEFT));controls.add(new JLabel("Reporte:"));controls.add(types);controls.add(new JLabel("Desde (AAAA-MM-DD):"));controls.add(from);controls.add(new JLabel("Hasta:"));controls.add(to);controls.add(new JLabel("Buscar:"));controls.add(filter);JButton generate=new JButton("Generar"),history=new JButton("Historial");controls.add(generate);controls.add(history);controls.setPreferredSize(new Dimension(900,70));add(controls,BorderLayout.NORTH);table.setFillsViewportHeight(true);add(new JScrollPane(table),BorderLayout.CENTER);
        JPanel south=new JPanel(new BorderLayout());south.add(summary,BorderLayout.NORTH);JPanel buttons=new JPanel();buttons.add(save);buttons.add(pdf);buttons.add(print);south.add(buttons);add(south,BorderLayout.SOUTH);save.setEnabled(false);pdf.setEnabled(false);print.setEnabled(false);
        if(!AuthorizationService.has(user,Permission.SALES)){types.setSelectedItem("Inventario");types.setEnabled(false);}types.addActionListener(e->dates());dates();
        generate.addActionListener(e->run(()->{String type=(String)types.getSelectedItem();LocalDate a=type.equals("Inventario")?DateUtil.today():LocalDate.parse(from.getText().trim()),b=type.equals("Inventario")?a:LocalDate.parse(to.getText().trim());showReport(controller.generate(type,a,b,filter.getText()));}));
        save.addActionListener(e->run(()->{controller.save(current);JOptionPane.showMessageDialog(this,"Reporte guardado en MongoDB.");}));
        pdf.addActionListener(e->run(()->{checkAccess();JFileChooser chooser=new JFileChooser();chooser.setSelectedFile(new java.io.File("Reporte_"+current.title().replace(' ','_')+"_"+DateUtil.today()+".pdf"));if(chooser.showSaveDialog(this)!=JFileChooser.APPROVE_OPTION)return;Path p=chooser.getSelectedFile().toPath();if(!p.toString().toLowerCase(java.util.Locale.ROOT).endsWith(".pdf"))p=Path.of(p+".pdf");if(java.nio.file.Files.exists(p)&&JOptionPane.showConfirmDialog(this,"¿Reemplazar archivo?","Confirmar",JOptionPane.YES_NO_OPTION)!=JOptionPane.YES_OPTION)return;PdfExporter.export(current,p);JOptionPane.showMessageDialog(this,"PDF guardado en "+p);}));
        print.addActionListener(e->run(()->{checkAccess();table.print(JTable.PrintMode.FIT_WIDTH,new MessageFormat("SaborCode — "+current.title()+" | "+current.period().replace("'","''").replace("{","'{'")),new MessageFormat("Página {0} — "+current.summary().replace("'","''").replace("{","'{'")));}));
        history.addActionListener(e->run(()->{List<Document> docs=controller.history();if(docs.isEmpty()){JOptionPane.showMessageDialog(this,"No hay reportes guardados.");return;}String[] labels=docs.stream().map(d->java.util.Objects.toString(d.get("reportType"),"Ventas")+" | "+DateUtil.format(d.get("createdAt"))+" | "+java.util.Objects.toString(d.get("period"),java.util.Objects.toString(d.get("date"),""))).toArray(String[]::new);JList<String> list=new JList<>(labels);list.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);list.setSelectedIndex(0);JScrollPane pane=new JScrollPane(list);pane.setPreferredSize(new Dimension(650,220));if(JOptionPane.showConfirmDialog(this,pane,"Reportes históricos",JOptionPane.OK_CANCEL_OPTION)==JOptionPane.OK_OPTION&&list.getSelectedIndex()>=0)showReport(controller.historical(docs.get(list.getSelectedIndex())));}));
        setSize(1120,550);setMinimumSize(new Dimension(800,400));setLocationRelativeTo(parent);
    }
    private void dates(){boolean use=!"Inventario".equals(types.getSelectedItem());from.setEnabled(use);to.setEnabled(use);}
    private void checkAccess()throws java.io.IOException{AuthorizationService.require(user,current.title().equals("Inventario")?Permission.INVENTORY_VIEW:Permission.SALES);}
    private void showReport(ReportData report){current=report;DefaultTableModel model=new DefaultTableModel(report.columns().toArray(),0){public boolean isCellEditable(int r,int c){return false;}};for(List<String> row:report.rows())model.addRow(row.toArray());table.setModel(model);summary.setText(report.period()+" | "+report.summary());save.setEnabled(true);pdf.setEnabled(true);print.setEnabled(true);}
    private interface Action{void execute()throws Exception;}
    private void run(Action action){try{action.execute();}catch(Exception e){JOptionPane.showMessageDialog(this,UiMessages.error(e),"No se completó la operación",JOptionPane.ERROR_MESSAGE);}}
}
