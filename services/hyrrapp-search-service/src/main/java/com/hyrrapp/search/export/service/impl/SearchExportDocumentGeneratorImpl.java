package com.hyrrapp.search.export.service.impl;

import com.hyrrapp.search.export.enums.ExportFileFormat;
import com.hyrrapp.search.export.service.SearchExportDocumentGenerator;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Service
@Slf4j
public class SearchExportDocumentGeneratorImpl implements SearchExportDocumentGenerator {

    private static final byte[] UTF8_BOM = new byte[]{(byte) 0xEF, (byte) 0xBB, (byte) 0xBF};
    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    @Override
    public byte[] generateDocument(
            ExportFileFormat format,
            String reportTitle,
            String searchQuery,
            String domain,
            Map<String, String> criteriaSummary,
            List<String> headers,
            List<List<Object>> rows
    ) {
        if (format == null) {
            format = ExportFileFormat.CSV;
        }

        return switch (format) {
            case CSV -> generateCsv(headers, rows);
            case XLSX -> generateExcelXml(reportTitle, headers, rows);
            case PDF -> generatePdf(reportTitle, searchQuery, domain, criteriaSummary, headers, rows);
        };
    }

    private byte[] generateCsv(List<String> headers, List<List<Object>> rows) {
        try (ByteArrayOutputStream baos = new ByteArrayOutputStream();
             OutputStreamWriter writer = new OutputStreamWriter(baos, StandardCharsets.UTF_8)) {

            baos.write(UTF8_BOM);

            if (headers != null) {
                for (int i = 0; i < headers.size(); i++) {
                    writer.write(escapeCsvCell(headers.get(i)));
                    if (i < headers.size() - 1) writer.write(",");
                }
                writer.write("\r\n");
            }

            if (rows != null) {
                for (List<Object> row : rows) {
                    for (int i = 0; i < row.size(); i++) {
                        writer.write(escapeCsvCell(row.get(i)));
                        if (i < row.size() - 1) writer.write(",");
                    }
                    writer.write("\r\n");
                }
            }

            writer.flush();
            return baos.toByteArray();
        } catch (Exception e) {
            log.error("Failed to generate CSV: {}", e.getMessage(), e);
            throw new IllegalStateException("Failed to generate CSV export", e);
        }
    }

    private String escapeCsvCell(Object value) {
        if (value == null) return "";
        String str = value.toString();
        if (str.isEmpty()) return "";

        char firstChar = str.charAt(0);
        if (firstChar == '=' || firstChar == '+' || firstChar == '-' || firstChar == '@' || firstChar == '\t' || firstChar == '\r') {
            str = "'" + str;
        }

        boolean containsSpecial = str.contains(",") || str.contains("\"") || str.contains("\n") || str.contains("\r");
        if (containsSpecial || str.startsWith("'")) {
            str = str.replace("\"", "\"\"");
            return "\"" + str + "\"";
        }
        return str;
    }

    private byte[] generateExcelXml(String sheetTitle, List<String> headers, List<List<Object>> rows) {
        try (ByteArrayOutputStream baos = new ByteArrayOutputStream();
             OutputStreamWriter writer = new OutputStreamWriter(baos, StandardCharsets.UTF_8)) {

            String sanitizedTitle = (sheetTitle != null && !sheetTitle.isBlank()) ? escapeXml(sheetTitle) : "Search Results";

            writer.write("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\r\n");
            writer.write("<?mso-application progid=\"Excel.Sheet\"?>\r\n");
            writer.write("<Workbook xmlns=\"urn:schemas-microsoft-com:office:spreadsheet\"\r\n");
            writer.write(" xmlns:o=\"urn:schemas-microsoft-com:office:office\"\r\n");
            writer.write(" xmlns:x=\"urn:schemas-microsoft-com:office:excel\"\r\n");
            writer.write(" xmlns:ss=\"urn:schemas-microsoft-com:office:spreadsheet\">\r\n");

            writer.write(" <Styles>\r\n");
            writer.write("  <Style ss:ID=\"Default\" ss:Name=\"Normal\">\r\n");
            writer.write("   <Alignment ss:Vertical=\"Bottom\"/>\r\n");
            writer.write("   <Font ss:FontName=\"Segoe UI\" ss:Size=\"10\" ss:Color=\"#1E293B\"/>\r\n");
            writer.write("  </Style>\r\n");
            writer.write("  <Style ss:ID=\"HeaderStyle\">\r\n");
            writer.write("   <Alignment ss:Vertical=\"Center\" ss:Horizontal=\"Center\" ss:WrapText=\"1\"/>\r\n");
            writer.write("   <Borders>\r\n");
            writer.write("    <Border ss:Position=\"Bottom\" ss:LineStyle=\"Continuous\" ss:Weight=\"1\" ss:Color=\"#CBD5E1\"/>\r\n");
            writer.write("   </Borders>\r\n");
            writer.write("   <Font ss:FontName=\"Segoe UI\" ss:Size=\"10\" ss:Bold=\"1\" ss:Color=\"#FFFFFF\"/>\r\n");
            writer.write("   <Interior ss:Color=\"#0A66C2\" ss:Pattern=\"Solid\"/>\r\n");
            writer.write("  </Style>\r\n");
            writer.write("  <Style ss:ID=\"DataStyle\">\r\n");
            writer.write("   <Borders>\r\n");
            writer.write("    <Border ss:Position=\"Bottom\" ss:LineStyle=\"Continuous\" ss:Weight=\"1\" ss:Color=\"#F1F5F9\"/>\r\n");
            writer.write("   </Borders>\r\n");
            writer.write("   <Font ss:FontName=\"Segoe UI\" ss:Size=\"9\" ss:Color=\"#334155\"/>\r\n");
            writer.write("  </Style>\r\n");
            writer.write(" </Styles>\r\n");

            writer.write(" <Worksheet ss:Name=\"" + sanitizedTitle + "\">\r\n");
            writer.write("  <Table ss:DefaultRowHeight=\"18\">\r\n");

            if (headers != null) {
                for (int i = 0; i < headers.size(); i++) {
                    writer.write("   <Column ss:AutoFitWidth=\"1\" ss:Width=\"140\"/>\r\n");
                }

                writer.write("   <Row ss:Height=\"24\" ss:StyleID=\"HeaderStyle\">\r\n");
                for (String header : headers) {
                    writer.write("    <Cell><Data ss:Type=\"String\">" + escapeXml(header) + "</Data></Cell>\r\n");
                }
                writer.write("   </Row>\r\n");
            }

            if (rows != null) {
                for (List<Object> row : rows) {
                    writer.write("   <Row ss:Height=\"20\" ss:StyleID=\"DataStyle\">\r\n");
                    for (Object val : row) {
                        String cellVal = (val != null) ? sanitizeCellValue(val.toString()) : "";
                        writer.write("    <Cell><Data ss:Type=\"String\">" + escapeXml(cellVal) + "</Data></Cell>\r\n");
                    }
                    writer.write("   </Row>\r\n");
                }
            }

            writer.write("  </Table>\r\n");
            writer.write(" </Worksheet>\r\n");
            writer.write("</Workbook>\r\n");

            writer.flush();
            return baos.toByteArray();
        } catch (Exception e) {
            log.error("Failed to generate Excel XML: {}", e.getMessage(), e);
            throw new IllegalStateException("Failed to generate XLSX spreadsheet", e);
        }
    }

    private byte[] generatePdf(
            String reportTitle,
            String searchQuery,
            String domain,
            Map<String, String> criteriaSummary,
            List<String> headers,
            List<List<Object>> rows
    ) {
        try {
            List<String> lines = new ArrayList<>();
            String title = (reportTitle != null && !reportTitle.isBlank()) ? reportTitle : "HUSP Search Result Report";
            lines.add("================================================================================");
            lines.add("                          HIRRAPP UNIFIED SEARCH PLATFORM (HUSP)                ");
            lines.add("                                    SEARCH RESULT REPORT                        ");
            lines.add("================================================================================");
            lines.add("");
            lines.add("Report Title     : " + title);
            lines.add("Search Query     : " + (searchQuery != null ? searchQuery : "*"));
            lines.add("Domain Category  : " + (domain != null ? domain : "ALL"));
            lines.add("Generated At     : " + LocalDateTime.now().format(DATE_FMT));
            lines.add("Total Records    : " + (rows != null ? rows.size() : 0));
            lines.add("");

            if (criteriaSummary != null && !criteriaSummary.isEmpty()) {
                lines.add("Applied Criteria & Filters:");
                for (Map.Entry<String, String> entry : criteriaSummary.entrySet()) {
                    lines.add("  - " + entry.getKey() + ": " + entry.getValue());
                }
                lines.add("");
            }

            lines.add("--------------------------------------------------------------------------------");
            if (headers != null && !headers.isEmpty()) {
                StringBuilder headerLine = new StringBuilder();
                for (String h : headers) {
                    headerLine.append(String.format("%-18s ", truncate(h, 17)));
                }
                lines.add(headerLine.toString());
                lines.add("--------------------------------------------------------------------------------");

                if (rows != null) {
                    for (List<Object> row : rows) {
                        StringBuilder rowLine = new StringBuilder();
                        for (Object cell : row) {
                            String val = (cell != null) ? cell.toString() : "-";
                            rowLine.append(String.format("%-18s ", truncate(sanitizePdfText(val), 17)));
                        }
                        lines.add(rowLine.toString());
                    }
                }
            }
            lines.add("--------------------------------------------------------------------------------");
            lines.add("");
            lines.add("CONFIDENTIALITY NOTICE: This document contains proprietary recruitment intelligence.");
            lines.add("Unauthorized dissemination, copying, or export is strictly prohibited.");
            lines.add("================================================================================");

            int linesPerPage = 44;
            List<List<String>> pages = new ArrayList<>();
            List<String> current = new ArrayList<>();
            for (String l : lines) {
                current.add(l);
                if (current.size() >= linesPerPage) {
                    pages.add(new ArrayList<>(current));
                    current.clear();
                }
            }
            if (!current.isEmpty() || pages.isEmpty()) {
                pages.add(current);
            }

            return compilePdfBytes(pages);
        } catch (Exception e) {
            log.error("Failed to generate PDF: {}", e.getMessage(), e);
            throw new IllegalStateException("Failed to generate PDF report", e);
        }
    }

    private byte[] compilePdfBytes(List<List<String>> pages) {
        int totalPages = Math.max(1, pages.size());
        List<Integer> pageObjIds = new ArrayList<>();
        for (int i = 0; i < totalPages; i++) {
            pageObjIds.add(3 + i * 2);
        }

        StringBuilder pdf = new StringBuilder();
        pdf.append("%PDF-1.4\n");

        List<Integer> offsets = new ArrayList<>();
        offsets.add(0);

        offsets.add(pdf.length());
        pdf.append("1 0 obj\n<< /Type /Catalog /Pages 2 0 R >>\nendobj\n");

        offsets.add(pdf.length());
        pdf.append("2 0 obj\n<< /Type /Pages /Kids [");
        for (int pId : pageObjIds) {
            pdf.append(pId).append(" 0 R ");
        }
        pdf.append("] /Count ").append(totalPages).append(" >>\nendobj\n");

        int fontObjId = 3 + totalPages * 2;

        for (int i = 0; i < totalPages; i++) {
            int pageObjId = 3 + i * 2;
            int streamObjId = 4 + i * 2;
            List<String> pageLines = pages.get(i);

            StringBuilder stream = new StringBuilder();
            stream.append("BT\n/F1 9 Tf\n12 TL\n40 760 Td\n");

            for (String l : pageLines) {
                stream.append("(").append(escapePdfString(l)).append(") '\n");
            }

            stream.append(String.format("T* (Page %d of %d) '\n", i + 1, totalPages));
            stream.append("ET\n");

            byte[] streamBytes = stream.toString().getBytes(StandardCharsets.ISO_8859_1);

            offsets.add(pdf.length());
            pdf.append(pageObjId).append(" 0 obj\n<< /Type /Page /Parent 2 0 R ")
               .append("/MediaBox [0 0 612 792] /Contents ").append(streamObjId).append(" 0 R ")
               .append("/Resources << /Font << /F1 ").append(fontObjId).append(" 0 R >> >> >>\nendobj\n");

            offsets.add(pdf.length());
            pdf.append(streamObjId).append(" 0 obj\n<< /Length ").append(streamBytes.length).append(" >>\nstream\n");
            pdf.append(stream.toString());
            pdf.append("endstream\nendobj\n");
        }

        offsets.add(pdf.length());
        pdf.append(fontObjId).append(" 0 obj\n<< /Type /Font /Subtype /Type1 /BaseFont /Courier >>\nendobj\n");

        int xrefOffset = pdf.length();
        int totalObjects = fontObjId;
        pdf.append("xref\n0 ").append(totalObjects + 1).append("\n");
        pdf.append("0000000000 65535 f \n");
        for (int i = 1; i <= totalObjects; i++) {
            int off = (i < offsets.size()) ? offsets.get(i) : 0;
            pdf.append(String.format("%010d 00000 n \n", off));
        }

        pdf.append("trailer\n<< /Size ").append(totalObjects + 1).append(" /Root 1 0 R >>\n");
        pdf.append("startxref\n").append(xrefOffset).append("\n%%EOF\n");

        return pdf.toString().getBytes(StandardCharsets.ISO_8859_1);
    }

    private String sanitizeCellValue(String val) {
        if (val == null || val.isEmpty()) return "";
        char first = val.charAt(0);
        if (first == '=' || first == '+' || first == '-' || first == '@' || first == '\t' || first == '\r') {
            return "'" + val;
        }
        return val;
    }

    private String escapeXml(String s) {
        if (s == null) return "";
        return s.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&apos;");
    }

    private String escapePdfString(String s) {
        if (s == null) return "";
        return s.replace("\\", "\\\\")
                .replace("(", "\\(")
                .replace(")", "\\)");
    }

    private String sanitizePdfText(String s) {
        if (s == null) return "";
        return s.replace("\r", " ").replace("\n", " ");
    }

    private String truncate(String s, int maxLen) {
        if (s == null) return "";
        return (s.length() <= maxLen) ? s : s.substring(0, maxLen - 1) + "~";
    }
}

