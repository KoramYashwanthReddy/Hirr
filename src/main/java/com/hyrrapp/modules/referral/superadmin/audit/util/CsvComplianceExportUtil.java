package com.hyrrapp.modules.referral.superadmin.audit.util;

import java.io.IOException;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;

/**
 * Utility for producing RFC 4180 compliant CSV exports with strict protection against
 * spreadsheet formula injection (CWE-1236) and sensitive-field sanitization (Module 88).
 */
public final class CsvComplianceExportUtil {

    private static final char[] DANGEROUS_PREFIXES = {'=', '+', '-', '@', '\t', '\r'};

    private CsvComplianceExportUtil() {
    }

    /**
     * Sanitizes a cell value to prevent spreadsheet formula injection.
     * If the value begins with '=', '+', '-', '@', tab, or carriage return,
     * it is prefixed with a single quote ('\') per OWASP CSV Injection prevention guidelines.
     */
    public static String sanitizeCell(String value) {
        if (value == null || value.isEmpty()) {
            return "";
        }

        char firstChar = value.charAt(0);
        for (char prefix : DANGEROUS_PREFIXES) {
            if (firstChar == prefix) {
                // Prefix with single quote to force spreadsheet to treat as literal text
                return "'" + value;
            }
        }

        // Also check if leading whitespace precedes a formula prefix
        String stripped = value.stripLeading();
        if (!stripped.isEmpty()) {
            char strippedFirst = stripped.charAt(0);
            if (strippedFirst == '=' || strippedFirst == '+' || strippedFirst == '-' || strippedFirst == '@') {
                return "'" + value;
            }
        }
        return value;
    }

    /**
     * Formats a row of cells into an RFC 4180 compliant CSV line.
     * Encloses cells containing commas, double quotes, or newlines in double quotes,
     * doubling any internal double quotes.
     */
    public static String formatRow(List<String> cells) {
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
     * Calculates the SHA-256 hex digest of the exported bytes for audit evidence verification.
     */
    public static String calculateSha256(byte[] data) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(data);
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 algorithm not available in runtime", e);
        }
    }
}

