package com.hyrrapp.modules.resumeintelligence.extraction.extractor;

import com.hyrrapp.modules.resumeintelligence.extraction.config.ResumeExtractionProperties;
import com.hyrrapp.modules.resumeintelligence.extraction.model.ExtractionResult;
import com.hyrrapp.modules.resumeintelligence.extraction.model.ExtractionStatus;
import com.hyrrapp.modules.resumeintelligence.extraction.normalizer.TextNormalizer;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.encryption.AccessPermission;
import org.apache.pdfbox.pdmodel.encryption.StandardProtectionPolicy;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.usermodel.XWPFParagraph;
import org.apache.poi.xwpf.usermodel.XWPFTable;
import org.apache.poi.xwpf.usermodel.XWPFTableRow;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("DocumentFormatExtractor Unit Tests — PDF, DOCX, and TXT Extraction")
class DocumentFormatExtractorTest {

    private TextNormalizer textNormalizer;
    private ResumeExtractionProperties properties;
    private PdfDocumentExtractor pdfExtractor;
    private DocxDocumentExtractor docxExtractor;
    private TxtDocumentExtractor txtExtractor;

    @BeforeEach
    void setUp() {
        textNormalizer = new TextNormalizer();
        properties = new ResumeExtractionProperties();
        pdfExtractor = new PdfDocumentExtractor(textNormalizer);
        docxExtractor = new DocxDocumentExtractor(textNormalizer);
        txtExtractor = new TxtDocumentExtractor(textNormalizer);
    }

    // ==========================================
    // PDF EXTRACTION TESTS
    // ==========================================

    @Test
    @DisplayName("Should extract multi-page PDF preserving page numbers and text boundaries")
    void testPdfMultiPageExtraction() throws IOException {
        byte[] pdfBytes = createPdfWithPages(
                "Jane Doe\nPrincipal Architect\nSkills: Java 21, Spring Boot, Microservices, C++",
                "Work Experience\nTech Corp (2020 - 2026)\nLed enterprise backend platform architecture."
        );

        ExtractionResult result = pdfExtractor.extract(1L, 101L, "resume.pdf", pdfBytes, properties);

        assertNotNull(result);
        assertEquals(ExtractionStatus.COMPLETED, result.getStatus());
        assertEquals("PDF", result.getDetectedFormat());
        assertEquals(2, result.getPages().size());
        assertEquals(1, result.getPages().get(0).getPageNumber());
        assertEquals(2, result.getPages().get(1).getPageNumber());
        assertTrue(result.getNormalizedText().contains("Principal Architect"));
        assertTrue(result.getNormalizedText().contains("Tech Corp"));
        assertTrue(result.getNormalizedText().contains("Java 21"));
        assertTrue(result.getNormalizedText().contains("C++"));
    }

    @Test
    @DisplayName("Should detect scanned / image-only PDF with insufficient extractable text (<50 chars) and flag OCR required")
    void testPdfScannedDetectionRequiresOcr() throws IOException {
        // Less than 50 characters of text
        byte[] pdfBytes = createPdfWithPages("Scanned Doc");

        ExtractionResult result = pdfExtractor.extract(2L, 101L, "scanned_resume.pdf", pdfBytes, properties);

        assertNotNull(result);
        assertEquals(ExtractionStatus.REQUIRES_OCR, result.getStatus());
        assertTrue(result.getDiagnostics().isRequiresOcr());
        assertTrue(result.getDiagnostics().getWarnings().stream().anyMatch(w -> w.contains("scanned image")));
    }

    @Test
    @DisplayName("Should detect encrypted / password-protected PDF and return ENCRYPTED status")
    void testPdfEncryptedDetection() throws IOException {
        byte[] encryptedPdf;
        try (PDDocument doc = new PDDocument()) {
            PDPage page = new PDPage();
            doc.addPage(page);
            try (PDPageContentStream stream = new PDPageContentStream(doc, page)) {
                stream.beginText();
                stream.setFont(new PDType1Font(Standard14Fonts.FontName.HELVETICA), 12);
                stream.newLineAtOffset(50, 700);
                stream.showText("Secret confidential content that is password encrypted");
                stream.endText();
            }
            AccessPermission ap = new AccessPermission();
            StandardProtectionPolicy spp = new StandardProtectionPolicy("secret_pass", "user_pass", ap);
            spp.setEncryptionKeyLength(128);
            doc.protect(spp);

            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            doc.save(baos);
            encryptedPdf = baos.toByteArray();
        }

        ExtractionResult result = pdfExtractor.extract(3L, 101L, "encrypted.pdf", encryptedPdf, properties);

        assertNotNull(result);
        assertEquals(ExtractionStatus.ENCRYPTED, result.getStatus());
        assertTrue(result.getFailureReason().contains("password-protected"));
    }

    @Test
    @DisplayName("Should safely handle corrupted or malformed PDF bytes")
    void testPdfCorruptedStructure() {
        byte[] malformedPdf = "%PDF-1.7\nCorrupted binary payload\0junk".getBytes(StandardCharsets.US_ASCII);

        ExtractionResult result = pdfExtractor.extract(4L, 101L, "corrupt.pdf", malformedPdf, properties);

        assertNotNull(result);
        assertEquals(ExtractionStatus.CORRUPTED, result.getStatus());
        assertTrue(result.getFailureReason().contains("Malformed or corrupted"));
    }

    // ==========================================
    // DOCX EXTRACTION TESTS
    // ==========================================

    @Test
    @DisplayName("Should extract DOCX paragraphs and embedded tables preserving structure")
    void testDocxExtractionSuccess() throws IOException {
        byte[] docxBytes;
        try (XWPFDocument doc = new XWPFDocument()) {
            XWPFParagraph p1 = doc.createParagraph();
            p1.createRun().setText("Alex Smith — Senior Full Stack Engineer");

            XWPFParagraph p2 = doc.createParagraph();
            p2.createRun().setText("Expertise in Java, C#, .NET Core, Node.js, and CI/CD.");

            // Table with experience
            XWPFTable table = doc.createTable(2, 2);
            table.getRow(0).getCell(0).setText("Company");
            table.getRow(0).getCell(1).setText("Role");
            table.getRow(1).getCell(0).setText("Acme Global");
            table.getRow(1).getCell(1).setText("Senior Engineer");

            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            doc.write(baos);
            docxBytes = baos.toByteArray();
        }

        ExtractionResult result = docxExtractor.extract(5L, 102L, "alex_resume.docx", docxBytes, properties);

        assertNotNull(result);
        assertEquals(ExtractionStatus.COMPLETED, result.getStatus());
        assertEquals("DOCX", result.getDetectedFormat());
        assertTrue(result.getNormalizedText().contains("Alex Smith"));
        assertTrue(result.getNormalizedText().contains("C#"));
        assertTrue(result.getNormalizedText().contains(".NET Core"));
        assertTrue(result.getNormalizedText().contains("Node.js"));
        assertTrue(result.getNormalizedText().contains("Acme Global | Senior Engineer"));
    }

    @Test
    @DisplayName("Should flag empty DOCX with INSUFFICIENT_TEXT status")
    void testDocxEmptyExtraction() throws IOException {
        byte[] emptyDocxBytes;
        try (XWPFDocument doc = new XWPFDocument()) {
            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            doc.write(baos);
            emptyDocxBytes = baos.toByteArray();
        }

        ExtractionResult result = docxExtractor.extract(6L, 102L, "empty.docx", emptyDocxBytes, properties);

        assertNotNull(result);
        assertEquals(ExtractionStatus.INSUFFICIENT_TEXT, result.getStatus());
    }

    // ==========================================
    // TXT EXTRACTION TESTS
    // ==========================================

    @Test
    @DisplayName("Should extract and normalize plain text document")
    void testTxtExtractionSuccess() {
        String content = "Michael Brown\nDevOps Engineer\nSkills: Docker, Kubernetes, CI/CD, Python\n\nExperience: 6 years";
        byte[] bytes = content.getBytes(StandardCharsets.UTF_8);

        ExtractionResult result = txtExtractor.extract(7L, 103L, "devops.txt", bytes, properties);

        assertNotNull(result);
        assertEquals(ExtractionStatus.COMPLETED, result.getStatus());
        assertEquals("TXT", result.getDetectedFormat());
        assertTrue(result.getNormalizedText().contains("Michael Brown"));
        assertTrue(result.getNormalizedText().contains("CI/CD"));
    }

    @Test
    @DisplayName("Should strip UTF-8 Byte Order Mark (BOM) from plain text")
    void testTxtBomStripping() {
        String contentWithBom = "\uFEFFCandidate Profile\nSkills: Java, SQL";
        byte[] bytes = contentWithBom.getBytes(StandardCharsets.UTF_8);

        ExtractionResult result = txtExtractor.extract(8L, 103L, "bom.txt", bytes, properties);

        assertNotNull(result);
        assertFalse(result.getNormalizedText().startsWith("\uFEFF"));
        assertTrue(result.getNormalizedText().startsWith("Candidate Profile"));
        assertTrue(result.getDiagnostics().getWarnings().stream().anyMatch(w -> w.contains("Byte Order Mark")));
    }

    @Test
    @DisplayName("Should reject plain text with embedded null bytes as CORRUPTED")
    void testTxtNullBytesRejected() {
        byte[] nullBytes = "Text\0BinaryPayload".getBytes(StandardCharsets.US_ASCII);

        ExtractionResult result = txtExtractor.extract(9L, 103L, "nulls.txt", nullBytes, properties);

        assertNotNull(result);
        assertEquals(ExtractionStatus.CORRUPTED, result.getStatus());
        assertTrue(result.getFailureReason().contains("null bytes"));
    }

    private byte[] createPdfWithPages(String... pageTexts) throws IOException {
        try (PDDocument doc = new PDDocument()) {
            for (String text : pageTexts) {
                PDPage page = new PDPage();
                doc.addPage(page);
                try (PDPageContentStream stream = new PDPageContentStream(doc, page)) {
                    stream.beginText();
                    stream.setFont(new PDType1Font(Standard14Fonts.FontName.HELVETICA), 12);
                    stream.newLineAtOffset(50, 700);

                    String[] lines = text.split("\n");
                    for (int i = 0; i < lines.length; i++) {
                        stream.showText(lines[i]);
                        if (i < lines.length - 1) {
                            stream.newLineAtOffset(0, -18);
                        }
                    }
                    stream.endText();
                }
            }
            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            doc.save(baos);
            return baos.toByteArray();
        }
    }
}

