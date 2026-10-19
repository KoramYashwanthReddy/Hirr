package com.hyrrapp.modules.company.util;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * Enterprise utility for CSV generation, RFC 4180 escaping, UTF-8 BOM attachment,
 * and formula-injection neutralization (Module 27).
 */
public final class CsvExportUtil {

    private static final byte[] UTF8_BOM = new byte[]{(byte) 0xEF, (byte) 0xBB, (byte) 0xBF};
    public static final DateTimeFormatter DATE_TIME_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private CsvExportUtil() {}

    /**
     * Sanitizes and escapes a single CSV cell value according to RFC 4180
     * and spreadsheet formula-injection neutralization rules.
     */
    public static String escapeCsvCell(Object value) {
        if (value == null) {
            return "";
        }
        String str = value.toString();
        if (str.isEmpty()) {
            return "";
        }

        // Neutralize formula injection (=, +, -, @, \t, \r)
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

    public static String formatDateTime(LocalDateTime dt) {
        return dt != null ? dt.format(DATE_TIME_FORMATTER) : "";
    }

    /**
     * Builds a complete, UTF-8 BOM prefixed CSV byte payload.
     */
    public static byte[] buildCsv(List<String> headers, List<List<Object>> rows) {
        try (ByteArrayOutputStream baos = new ByteArrayOutputStream();
             OutputStreamWriter writer = new OutputStreamWriter(baos, StandardCharsets.UTF_8)) {

            // Prepend UTF-8 BOM for automatic Excel character detection
            baos.write(UTF8_BOM);

            // Write headers
            for (int i = 0; i < headers.size(); i++) {
                writer.write(escapeCsvCell(headers.get(i)));
                if (i < headers.size() - 1) {
                    writer.write(",");
                }
            }
            writer.write("\r\n");

            // Write data rows
            if (rows != null) {
                for (List<Object> row : rows) {
                    for (int i = 0; i < row.size(); i++) {
                        writer.write(escapeCsvCell(row.get(i)));
                        if (i < row.size() - 1) {
                            writer.write(",");
                        }
                    }
                    writer.write("\r\n");
                }
            }

            writer.flush();
            return baos.toByteArray();
        } catch (IOException e) {
            throw new IllegalStateException("Failed to generate CSV export", e);
        }
    }
}
