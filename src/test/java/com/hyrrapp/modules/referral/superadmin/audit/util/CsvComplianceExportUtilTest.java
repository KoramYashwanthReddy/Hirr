package com.hyrrapp.modules.referral.superadmin.audit.util;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("Module 88: CSV Compliance Export Utility Tests")
class CsvComplianceExportUtilTest {

    @Test
    @DisplayName("Sanitizes dangerous formula prefixes (=, +, -, @, tab, CR)")
    void shouldSanitizeDangerousPrefixes() {
        assertThat(CsvComplianceExportUtil.sanitizeCell("=cmd|' /C calc'!A0")).isEqualTo("'=cmd|' /C calc'!A0");
        assertThat(CsvComplianceExportUtil.sanitizeCell("+123456")).isEqualTo("'+123456");
        assertThat(CsvComplianceExportUtil.sanitizeCell("-250.00")).isEqualTo("'-250.00");
        assertThat(CsvComplianceExportUtil.sanitizeCell("@SUM(A1:A10)")).isEqualTo("'@SUM(A1:A10)");
        assertThat(CsvComplianceExportUtil.sanitizeCell("\tDangerousTab")).isEqualTo("'\tDangerousTab");
        assertThat(CsvComplianceExportUtil.sanitizeCell("\rDangerousCR")).isEqualTo("'\rDangerousCR");
    }

    @Test
    @DisplayName("Preserves safe text and numeric literals")
    void shouldPreserveSafeValues() {
        assertThat(CsvComplianceExportUtil.sanitizeCell("Normal referral description")).isEqualTo("Normal referral description");
        assertThat(CsvComplianceExportUtil.sanitizeCell("500.00")).isEqualTo("500.00");
        assertThat(CsvComplianceExportUtil.sanitizeCell("")).isEqualTo("");
        assertThat(CsvComplianceExportUtil.sanitizeCell(null)).isEqualTo("");
    }

    @Test
    @DisplayName("Formats row according to RFC 4180 with quotes and escaping")
    void shouldFormatRowAccordingToRfc4180() {
        List<String> cells = List.of(
                "rae-12345",
                "Referral, with comma",
                "Note with \"quotes\"",
                "=1+1"
        );

        String row = CsvComplianceExportUtil.formatRow(cells);

        assertThat(row).isEqualTo("rae-12345,\"Referral, with comma\",\"Note with \"\"quotes\"\"\",'=1+1\r\n");
    }

    @Test
    @DisplayName("Calculates valid deterministic SHA-256 hex digest")
    void shouldCalculateSha256Digest() {
        byte[] data = "Authoritative Audit Record".getBytes(StandardCharsets.UTF_8);
        String sha256 = CsvComplianceExportUtil.calculateSha256(data);

        assertThat(sha256).isNotNull().hasSize(64);
        // Repeat check
        assertThat(CsvComplianceExportUtil.calculateSha256(data)).isEqualTo(sha256);
    }
}

