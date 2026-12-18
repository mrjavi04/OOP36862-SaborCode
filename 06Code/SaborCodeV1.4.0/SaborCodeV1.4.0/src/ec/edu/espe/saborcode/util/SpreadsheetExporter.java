package ec.edu.espe.saborcode.util;

import ec.edu.espe.saborcode.model.ReportData;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/**
 * SaborCodeV1.4.0
 * @author Anghelo Suntaxi, Daniel Sangoquiza, Denis Paucar, Codex, @ESPE
 */
public final class SpreadsheetExporter {
    private static final Set<String> NUMERIC = Set.of("Pedido", "Mesa", "Total cobrado", "Disponible", "Mínimo", "Cantidad", "Antes", "Después", "Orden", "Cantidad vendida", "Importe");
    private static BigDecimal number(String column, String value) {
        if (!NUMERIC.contains(column)) {
            return null;
        }
        try {
            return new BigDecimal(value.replace("$", "").trim());
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    private static String xml(String s) {
        StringBuilder b = new StringBuilder();
        Objects.toString(s, "").codePoints().filter(c -> c == 9 || c == 10 || c == 13 || c >= 32 && c <= 0xD7FF || c >= 0xE000 && c <= 0xFFFD || c >= 0x10000 && c <= 0x10FFFF).forEach(b::appendCodePoint);
        return b.toString().replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;");
    }

    private static String col(int index) {
        StringBuilder b = new StringBuilder();
        for (int n = index + 1; n>0; n = (n-1)/26) {
            b.insert(0,(char)('A' + (n-1)%26));
        }
        return b.toString();
    }

    private static String cell(int row, int c, String value, BigDecimal n, int style) {
        String ref = col(c) + row;
        return n == null ? "<c r=\"" + ref + "\" s=\"" + style + "\" t=\"inlineStr\"><is><t xml:space=\"preserve\">" + xml(value) + "</t></is></c>" : "<c r=\"" + ref + "\" s=\"" + style + "\"><v>" + n.toPlainString() + "</v></c>";
    }

    private static void entry(ZipOutputStream zip, String path, String value) throws IOException {
        zip.putNextEntry(new ZipEntry(path));
        zip.write(value.getBytes(StandardCharsets.UTF_8));
        zip.closeEntry();
    }

    public static void xlsx(ReportData report, Path file) throws IOException {
        int count = report.columns().size();
        if (count == 0) {
            throw new IOException("Reporte sin columnas.");
        }
        if (count>16384 || report.rows().size()>1048568) {
            throw new IOException("Reporte excede los límites de Excel.");
        }
        String last = col(count-1);
        StringBuilder sheet = new StringBuilder("<?xml version=\"1.0\" encoding=\"UTF-8\"?><worksheet xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\"><sheetViews><sheetView workbookViewId=\"0\" showGridLines=\"0\"><pane ySplit=\"5\" topLeftCell=\"A6\" activePane=\"bottomLeft\" state=\"frozen\"/></sheetView></sheetViews><cols>");
        for (int c = 0; c<count; c++) {
            int width = report.columns().get(c).length() + 3;
            for (List<String> row : report.rows()) {
                if (c<row.size()) {
                    width = Math.max(width, row.get(c).length() + 2);
                }
            }
            sheet.append("<col min=\"").append(c + 1).append("\" max=\"").append(c + 1).append("\" width=\"").append(Math.max(15, Math.min(52, width + 2))).append("\" customWidth=\"1\"/>");
        }
        sheet.append("</cols><sheetData>");
        String[] metadata = {
            "SaborCodeV1.4.0 — " + report.title(), report.period(), "Generado: " + report.generated()
        };
        for (int i = 0; i<metadata.length; i++) {
            sheet.append("<row r=\"").append(i + 1).append(i == 0 ? "\" ht=\"30\" customHeight=\"1\">" : "\" ht=\"20\" customHeight=\"1\">").append(cell(i + 1, 0, metadata[i], null, i == 0 ? 1 : 8)).append("</row>");
        }
        sheet.append("<row r=\"5\" ht=\"26\" customHeight=\"1\">");
        for (int c = 0; c<count; c++) {
            sheet.append(cell(5, c, report.columns().get(c), null, 2));
        }
        sheet.append("</row>");
        int r = 6;
        for (List<String> row : report.rows()) {
            sheet.append("<row r=\"").append(r).append("\" ht=\"21\" customHeight=\"1\">");
            for (int c = 0; c<count; c++) {
                String v = c<row.size() ? row.get(c):"", column = report.columns().get(c);
                BigDecimal n = number(column, v);
                int style = n != null && (column.equals("Total cobrado") || column.equals("Importe")) ? 3 : n != null ? 4 : 0;
                if (r%2 != 0) {
                    style = style == 0 ? 5 : style == 3 ? 6 : 7;
                }
                sheet.append(cell(r, c, v, n, style));
            }
            sheet.append("</row>");
            r++;
        }
        int summary = r + 1;
        sheet.append("<row r=\"").append(summary).append("\" ht=\"25\" customHeight=\"1\">").append(cell(summary, 0, report.summary(), null, 9)).append("</row></sheetData><autoFilter ref=\"A5:").append(last).append(Math.max(5, r-1)).append("\"/>");
        if (count>1) {
            sheet.append("<mergeCells count=\"4\">");
            for (int i : new int[] {
                1, 2, 3, summary
            }) {
                sheet.append("<mergeCell ref=\"A").append(i).append(":").append(last).append(i).append("\"/>");
            }
            sheet.append("</mergeCells>");
        }
        sheet.append("</worksheet>");
        try (ZipOutputStream z = new ZipOutputStream(Files.newOutputStream(file))) {
            entry(z, "[Content_Types].xml", "<Types xmlns=\"http://schemas.openxmlformats.org/package/2006/content-types\"><Default Extension=\"rels\" ContentType=\"application/vnd.openxmlformats-package.relationships+xml\"/><Default Extension=\"xml\" ContentType=\"application/xml\"/><Override PartName=\"/xl/workbook.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml\"/><Override PartName=\"/xl/worksheets/sheet1.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml\"/><Override PartName=\"/xl/styles.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml\"/></Types>");
            entry(z, "_rels/.rels", "<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\"><Relationship Id=\"rId1\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument\" Target=\"xl/workbook.xml\"/></Relationships>");
            entry(z, "xl/workbook.xml", "<workbook xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\" xmlns:r=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships\"><sheets><sheet name=\"Reporte\" sheetId=\"1\" r:id=\"rId1\"/></sheets></workbook>");
            entry(z, "xl/_rels/workbook.xml.rels", "<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\"><Relationship Id=\"rId1\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet\" Target=\"worksheets/sheet1.xml\"/><Relationship Id=\"rId2\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles\" Target=\"styles.xml\"/></Relationships>");
            entry(z, "xl/styles.xml", "<styleSheet xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\"><numFmts count=\"2\"><numFmt numFmtId=\"164\" formatCode=\"&quot;$&quot;#,##0.00\"/><numFmt numFmtId=\"165\" formatCode=\"0.###\"/></numFmts><fonts count=\"4\"><font><sz val=\"11\"/><color rgb=\"FF243547\"/><name val=\"Calibri\"/></font><font><b/><sz val=\"18\"/><color rgb=\"FFFFFFFF\"/><name val=\"Calibri\"/></font><font><b/><color rgb=\"FFFFFFFF\"/><sz val=\"11\"/><name val=\"Calibri\"/></font><font><b/><sz val=\"12\"/><color rgb=\"FF14532D\"/><name val=\"Calibri\"/></font></fonts><fills count=\"5\"><fill><patternFill patternType=\"none\"/></fill><fill><patternFill patternType=\"gray125\"/></fill><fill><patternFill patternType=\"solid\"><fgColor rgb=\"FF166534\"/><bgColor indexed=\"64\"/></patternFill></fill><fill><patternFill patternType=\"solid\"><fgColor rgb=\"FFF0F6F2\"/><bgColor indexed=\"64\"/></patternFill></fill><fill><patternFill patternType=\"solid\"><fgColor rgb=\"FFDCEDE2\"/><bgColor indexed=\"64\"/></patternFill></fill></fills><borders count=\"1\"><border><left/><right/><top/><bottom/><diagonal/></border></borders><cellStyleXfs count=\"1\"><xf numFmtId=\"0\" fontId=\"0\" fillId=\"0\" borderId=\"0\"/></cellStyleXfs><cellXfs count=\"10\"><xf numFmtId=\"0\" fontId=\"0\" fillId=\"0\" borderId=\"0\" xfId=\"0\" applyFont=\"1\" applyFill=\"1\" applyNumberFormat=\"1\" applyAlignment=\"1\"><alignment horizontal=\"left\" vertical=\"center\"/></xf><xf numFmtId=\"0\" fontId=\"1\" fillId=\"2\" borderId=\"0\" xfId=\"0\" applyFont=\"1\" applyFill=\"1\" applyNumberFormat=\"1\" applyAlignment=\"1\"><alignment horizontal=\"left\" vertical=\"center\"/></xf><xf numFmtId=\"0\" fontId=\"2\" fillId=\"2\" borderId=\"0\" xfId=\"0\" applyFont=\"1\" applyFill=\"1\" applyNumberFormat=\"1\" applyAlignment=\"1\"><alignment horizontal=\"center\" vertical=\"center\"/></xf><xf numFmtId=\"164\" fontId=\"0\" fillId=\"0\" borderId=\"0\" xfId=\"0\" applyFont=\"1\" applyFill=\"1\" applyNumberFormat=\"1\" applyAlignment=\"1\"><alignment horizontal=\"right\" vertical=\"center\"/></xf><xf numFmtId=\"165\" fontId=\"0\" fillId=\"0\" borderId=\"0\" xfId=\"0\" applyFont=\"1\" applyFill=\"1\" applyNumberFormat=\"1\" applyAlignment=\"1\"><alignment horizontal=\"right\" vertical=\"center\"/></xf><xf numFmtId=\"0\" fontId=\"0\" fillId=\"3\" borderId=\"0\" xfId=\"0\" applyFont=\"1\" applyFill=\"1\" applyNumberFormat=\"1\" applyAlignment=\"1\"><alignment horizontal=\"left\" vertical=\"center\"/></xf><xf numFmtId=\"164\" fontId=\"0\" fillId=\"3\" borderId=\"0\" xfId=\"0\" applyFont=\"1\" applyFill=\"1\" applyNumberFormat=\"1\" applyAlignment=\"1\"><alignment horizontal=\"right\" vertical=\"center\"/></xf><xf numFmtId=\"165\" fontId=\"0\" fillId=\"3\" borderId=\"0\" xfId=\"0\" applyFont=\"1\" applyFill=\"1\" applyNumberFormat=\"1\" applyAlignment=\"1\"><alignment horizontal=\"right\" vertical=\"center\"/></xf><xf numFmtId=\"0\" fontId=\"0\" fillId=\"0\" borderId=\"0\" xfId=\"0\" applyFont=\"1\" applyFill=\"1\" applyNumberFormat=\"1\" applyAlignment=\"1\"><alignment horizontal=\"left\" vertical=\"center\"/></xf><xf numFmtId=\"0\" fontId=\"3\" fillId=\"4\" borderId=\"0\" xfId=\"0\" applyFont=\"1\" applyFill=\"1\" applyNumberFormat=\"1\" applyAlignment=\"1\"><alignment horizontal=\"left\" vertical=\"center\"/></xf></cellXfs><cellStyles count=\"1\"><cellStyle name=\"Normal\" xfId=\"0\" builtinId=\"0\"/></cellStyles></styleSheet>");
            entry(z, "xl/worksheets/sheet1.xml", sheet.toString());
        }
    }
}
