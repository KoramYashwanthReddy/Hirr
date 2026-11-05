package com.hyrrapp.modules.search.export;

import com.hyrrapp.modules.search.export.enums.ExportFileFormat;
import com.hyrrapp.modules.search.export.service.impl.SearchExportDocumentGeneratorImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;

class SearchExportDocumentGeneratorTest {

    private SearchExportDocumentGeneratorImpl generator;

    @BeforeEach
    void setUp() {
        generator = new SearchExportDocumentGeneratorImpl();
    }

    @Test
    @DisplayName("Should generate valid CSV with UTF-8 BOM and formula injection neutralization")
    void testGenerateCsvWithFormulaNeutralization() {
        List<String> headers = List.of("Name", "Company", "Formula Injection Payload");
        List<List<Object>> rows = List.of(
                List.of("Alice Developer", "TechCorp", "=1+1"),
                List.of("Bob Architect", "InfraLabs", "@SUM(1,2)")
        );

        byte[] csvBytes = generator.generateDocument(
                ExportFileFormat.CSV,
                "Candidate Export",
                "software",
                "CANDIDATE",
                Map.of("location", "Remote"),
                headers,
                rows
        );

        assertThat(csvBytes).isNotNull();
        // UTF-8 BOM (0xEF, 0xBB, 0xBF)
        assertThat(csvBytes[0]).isEqualTo((byte) 0xEF);
        assertThat(csvBytes[1]).isEqualTo((byte) 0xBB);
        assertThat(csvBytes[2]).isEqualTo((byte) 0xBF);

        String csvContent = new String(csvBytes, StandardCharsets.UTF_8);
        assertThat(csvContent).contains("Name,Company,Formula Injection Payload");
        assertThat(csvContent).contains("Alice Developer,TechCorp,\"\'=1+1\"");
        assertThat(csvContent).contains("Bob Architect,InfraLabs,\"\'@SUM(1,2)\"");
    }

    @Test
    @DisplayName("Should generate valid Excel SpreadsheetML XML payload")
    void testGenerateExcelXml() {
        List<String> headers = List.of("Candidate", "Experience", "Location");
        List<List<Object>> rows = List.of(
                List.of("Koram Bhupal Reddy", "8 years", "Bengaluru, India")
        );

        byte[] xmlBytes = generator.generateDocument(
                ExportFileFormat.XLSX,
                "Backend Engineers",
                "bhu",
                "PEOPLE",
                Map.of("location", "Bengaluru"),
                headers,
                rows
        );

        assertThat(xmlBytes).isNotNull();
        String xmlContent = new String(xmlBytes, StandardCharsets.UTF_8);
        assertThat(xmlContent).contains("<?xml version=\"1.0\" encoding=\"UTF-8\"?>");
        assertThat(xmlContent).contains("xmlns=\"urn:schemas-microsoft-com:office:spreadsheet\"");
        assertThat(xmlContent).contains("<Cell><Data ss:Type=\"String\">Koram Bhupal Reddy</Data></Cell>");
    }

    @Test
    @DisplayName("Should generate valid PDF-1.4 binary structure with headers and confidentiality notices")
    void testGeneratePdfReport() {
        List<String> headers = List.of("Name", "Role", "Score");
        List<List<Object>> rows = List.of(
                List.of("Jane Doe", "Principal Architect", "96%")
        );

        byte[] pdfBytes = generator.generateDocument(
                ExportFileFormat.PDF,
                "Executive Search Report",
                "architect",
                "CANDIDATE",
                Map.of("role", "Principal"),
                headers,
                rows
        );

        assertThat(pdfBytes).isNotNull();
        String pdfHeader = new String(pdfBytes, 0, 8, StandardCharsets.ISO_8859_1);
        assertThat(pdfHeader).startsWith("%PDF-1.4");

        String pdfText = new String(pdfBytes, StandardCharsets.ISO_8859_1);
        assertThat(pdfText).contains("HIRRAPP UNIFIED SEARCH PLATFORM \\(HUSP\\)");
        assertThat(pdfText).contains("CONFIDENTIALITY NOTICE");
        assertThat(pdfText).contains("trailer");
        assertThat(pdfText).contains("%%EOF");
    }
}

