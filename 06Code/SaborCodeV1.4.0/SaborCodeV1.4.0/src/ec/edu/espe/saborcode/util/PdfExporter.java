package ec.edu.espe.saborcode.util;

import ec.edu.espe.saborcode.model.ReportData;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

/**
 * SaborCodeV1.4.0
 * @author Anghelo Suntaxi, Daniel Sangoquiza, Denis Paucar, Codex, @ESPE
 */
public final class PdfExporter {
    private static final Charset WIN = Charset.forName("windows-1252");
    private static String hex(String s) {
        return HexFormat.of().formatHex(s.replace('\n', ' ').replace('\r', ' ').getBytes(WIN));
    }

    private static void text(StringBuilder b, String s, int x, int y, int size, boolean bold) {
        b.append("BT /").append(bold ? "F2" : "F1").append(' ').append(size).append(" Tf 1 0 0 1 ").append(x).append(' ').append(y).append(" Tm <").append(hex(s)).append("> Tj ET\n");
    }

    private static List<String> wrap(String s, int n) {
        s = Objects.toString(s, "").replace('\n', ' ').replace('\r', ' ');
        List<String> lines = new ArrayList<>();
        while (s.length()>n) {
            int cut = s.lastIndexOf(' ', n);
            if (cut<1) {
                cut = n;
            }
            lines.add(s.substring(0, cut));
            s = s.substring(cut).stripLeading();
        }
        lines.add(s);
        return lines;
    }

    public static void export(ReportData report, Path file) throws IOException {
        int columns = report.columns().size();
        if (columns == 0) {
            throw new IOException("Reporte sin columnas.");
        }
        int cell = 770/columns, max = Math.max(8,(cell-12)/6);
        List<String> pages = new ArrayList<>();
        StringBuilder page = null;
        int y = 0;
        for (int i = 0; i <= report.rows().size(); i++) {
            List<String> row = i == report.rows().size() ? List.of(report.summary()):report.rows().get(i);
            boolean summary = i == report.rows().size();
            List<List<String>> lines = new ArrayList<>();
            int height = 1;
            for (String value : row) {
                List<String> l = wrap(value, summary ? 110 : max);
                lines.add(l);
                height = Math.max(height, l.size());
            }
            int h = height*13 + 9;
            if (h>420) {
                throw new IOException("Una fila es demasiado extensa para imprimir.");
            }
            if (page == null || y-h<42) {
                if (page != null) {
                    pages.add(page.toString());
                }
                page = new StringBuilder();
                text(page, "SaborCodeV1.4.0 | Restaurante", 36, 555, 19, true);
                text(page, report.title(), 36, 529, 15, true);
                int py = 510;
                for (String line : wrap(report.period(), 120)) {
                    text(page, line, 36, py, 10, false);
                    py -= 13;
                }
                text(page, "Generado: " + report.generated(), 36, py, 10, false);
                y = py-18;
                page.append("0.15 0.21 0.27 rg 36 ").append(y-26).append(" 770 26 re f\n1 1 1 rg\n");
                for (int c = 0; c<columns; c++) {
                    List<String> head = wrap(report.columns().get(c), max);
                    for (int j = 0; j<Math.min(2, head.size()); j++) {
                        text(page, head.get(j), 42 + c*cell, y-10-11*j, 10, true);
                    }
                }
                page.append("0 0 0 rg\n");
                y -= 26;
            }
            if (!summary && i%2 == 0) {
                page.append("0.95 0.96 0.97 rg 36 ").append(y-h).append(" 770 ").append(h).append(" re f\n0 0 0 rg\n");
            }
            for (int c = 0; c<lines.size(); c++) {
                for (int j = 0; j<lines.get(c).size(); j++) {
                    text(page, lines.get(c).get(j), 42 + c*cell, y-13-j*13, 10, summary);
                }
            }
            y -= h;
        }
        if (page != null) {
            pages.add(page.toString());
        }
        List<byte[]> objects = new ArrayList<>();
        objects.add(bytes("<< /Type /Catalog /Pages 2 0 R >>"));
        StringBuilder kids = new StringBuilder();
        for (int i = 0; i<pages.size(); i++) {
            kids.append(5 + i*2).append(" 0 R ");
        }
        objects.add(bytes("<< /Type /Pages /Count " + pages.size() + " /Kids [" + kids + "] >>"));
        objects.add(bytes("<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica /Encoding /WinAnsiEncoding >>"));
        objects.add(bytes("<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica-Bold /Encoding /WinAnsiEncoding >>"));
        for (int i = 0; i<pages.size(); i++) {
            int content = 6 + i*2;
            objects.add(bytes("<< /Type /Page /Parent 2 0 R /MediaBox [0 0 842 595] /Resources << /Font << /F1 3 0 R /F2 4 0 R >> >> /Contents " + content + " 0 R >>"));
            StringBuilder body = new StringBuilder(pages.get(i));
            text(body, "Página " + (i + 1) + " de " + pages.size(), 710, 22, 9, false);
            byte[] stream = bytes(body.toString());
            objects.add(bytes("<< /Length " + stream.length + " >>\nstream\n" + body + "endstream"));
        }
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        out.write(bytes("%PDF-1.4\n"));
        List<Integer> offsets = new ArrayList<>();
        for (int i = 0; i<objects.size(); i++) {
            offsets.add(out.size());
            out.write(bytes((i + 1) + " 0 obj\n"));
            out.write(objects.get(i));
            out.write(bytes("\nendobj\n"));
        }
        int xref = out.size();
        out.write(bytes("xref\n0 " + (objects.size() + 1) + "\n0000000000 65535 f \n"));
        for (int offset : offsets) {
            out.write(bytes(String.format(Locale.ROOT, "%010d 00000 n \n", offset)));
        }
        out.write(bytes("trailer\n<< /Size " + (objects.size() + 1) + " /Root 1 0 R >>\nstartxref\n" + xref + "\n%%EOF\n"));
        Files.write(file, out.toByteArray());
    }

    private static byte[] bytes(String s) {
        return s.getBytes(StandardCharsets.US_ASCII);
    }
}
