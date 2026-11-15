package com.hyrrapp.modules.support.analytics.executive.util;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;

/**
 * Utility for producing RFC 4180 compliant CSV exports with strict protection against
 * spreadsheet formula injection (OWASP CWE-1236) and SHA-256 integrity digest computation.
 */
public final class ExecutiveExportCsvUtil {

    private static final char[] DANGEROUS_PREFIXES = {'=', '+', '-', '@', '\t', '\r'};

    private ExecutiveExportCsvUtil() {
    }

    /**
     * Sanitizes a cell value to prevent spreadsheet formula injection (CWE-1236).
     * If the cell starts with '=', '+', '-', '@', tab, or carriage return,
     * it is prefixed with a single quote to force spreadsheet applications to treat it as a literal string.
     */
    public static String sanitizeCell(String value) {
        if (value == null || value.isEmpty()) {
            return "";
        }

        char firstChar = value.charAt(0);
        for (char prefix : DANGEROUS_PREFIXES) {
            if (firstChar == prefix) {
                return "'" + value;
            }
        }

        // Check if leading whitespace precedes a dangerous formula character
        String stripped = value.stripLeading();
        if (!stripped.isEmpty()) {
            char strippedFirst = stripped.charAt(0);
            for (char prefix : DANGEROUS_PREFIXES) {
                if (strippedFirst == prefix) {
                    return "'" + value;
                }
            }
        }

        return value;
    }

    /**
     * Formats a row of cells into an RFC 4180 compliant CSV line with CRLF terminator.
     * Encloses cells containing commas, double quotes, or newlines in double quotes,
     * and escapes embedded quotes by doubling them.
     */
    public static String formatRow(List<String> cells) {
        if (cells == null || cells.isEmpty()) {
            return "\r\n";
        }
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < cells.size(); i++) {
            if (i > 0) {
                sb.append(',');
            }
            String cell = sanitizeCell(cells.get(i));
            if (cell.contains(",") || cell.contains("\"") || cell.contains("\n") || cell.contains("\r")) {
                sb.append('"');
                sb.append(cell.replace("\"", "\"\""));
                sb.append('"');
            } else {
                sb.append(cell);
            }
        }
        sb.append("\r\n");
        return sb.toString();
    }

    /**
     * Computes a deterministic SHA-256 hex string for export integrity verification.
     */
    public static String calculateSha256(byte[] data) {
        if (data == null) {
            return "";
        }
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(data);
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 algorithm unavailable", e);
        }
    }
}

