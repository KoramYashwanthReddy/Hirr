package com.hyrrapp.modules.candidate.service;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.modules.candidate.config.ResumeIngestionProperties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("ResumeDocumentValidator Unit & Security Tests")
class ResumeDocumentValidatorTest {

    private ResumeDocumentValidator validator;
    private ResumeIngestionProperties properties;

    @BeforeEach
    void setUp() {
        properties = new ResumeIngestionProperties();
        validator = new ResumeDocumentValidator(properties);
    }

    @Test
    @DisplayName("Should validate and accept genuine PDF file with %PDF magic header")
    void testValidPdfSuccess() {
        byte[] pdfBytes = "%PDF-1.7\n1 0 obj\n<< /Type /Catalog >>\nendobj\n%%EOF".getBytes(StandardCharsets.US_ASCII);
        MockMultipartFile file = new MockMultipartFile("file", "my_resume.pdf", "application/pdf", pdfBytes);

        ValidatedResumeFile result = validator.validateAndRead(file);

        assertNotNull(result);
        assertEquals("my_resume.pdf", result.rawFilename());
        assertEquals(".pdf", result.extension());
        assertEquals("application/pdf", result.mimeType());
        assertNotNull(result.checksum());
        assertEquals(64, result.checksum().length());
        assertArrayEquals(pdfBytes, result.bytes());
    }

    @Test
    @DisplayName("Should validate and accept genuine DOCX with OpenXML [Content_Types].xml")
    void testValidDocxSuccess() throws IOException {
        byte[] docxBytes = createMockZip("[Content_Types].xml", "<Types xmlns=\"http://schemas.openxmlformats.org\"></Types>");
        MockMultipartFile file = new MockMultipartFile("file", "curriculum_vitae.docx", "application/vnd.openxmlformats-officedocument.wordprocessingml.document", docxBytes);

        ValidatedResumeFile result = validator.validateAndRead(file);

        assertNotNull(result);
        assertEquals("curriculum_vitae.docx", result.rawFilename());
        assertEquals(".docx", result.extension());
        assertEquals("application/vnd.openxmlformats-officedocument.wordprocessingml.document", result.mimeType());
        assertNotNull(result.checksum());
    }

    @Test
    @DisplayName("Should validate and accept clean UTF-8 plain text resume")
    void testValidTxtSuccess() {
        String content = "John Doe\nSoftware Engineer\nExperience: 5 years in Java and Spring Boot.\nSkills: Java, SQL, Cloud";
        byte[] txtBytes = content.getBytes(StandardCharsets.UTF_8);
        MockMultipartFile file = new MockMultipartFile("file", "resume_notes.txt", "text/plain", txtBytes);

        ValidatedResumeFile result = validator.validateAndRead(file);

        assertNotNull(result);
        assertEquals("resume_notes.txt", result.rawFilename());
        assertEquals(".txt", result.extension());
        assertEquals("text/plain", result.mimeType());
        assertNotNull(result.checksum());
    }

    @Test
    @DisplayName("Should reject fake PDF with invalid magic header")
    void testInvalidPdfHeaderRejected() {
        byte[] invalidBytes = "NOT_A_PDF_FILE_HEADER".getBytes(StandardCharsets.US_ASCII);
        MockMultipartFile file = new MockMultipartFile("file", "fake.pdf", "application/pdf", invalidBytes);

        BadRequestException ex = assertThrows(BadRequestException.class, () -> validator.validateAndRead(file));
        assertTrue(ex.getMessage().contains("magic-byte header (%PDF)"));
    }

    @Test
    @DisplayName("Should reject arbitrary non-OpenXML ZIP masquerading as DOCX")
    void testArbitraryZipAsDocxRejected() throws IOException {
        byte[] arbitraryZip = createMockZip("random_folder/payload.txt", "some random plain file");
        MockMultipartFile file = new MockMultipartFile("file", "fake_word.docx", "application/vnd.openxmlformats-officedocument.wordprocessingml.document", arbitraryZip);

        BadRequestException ex = assertThrows(BadRequestException.class, () -> validator.validateAndRead(file));
        assertTrue(ex.getMessage().contains("missing required OpenXML package parts"));
    }

    @Test
    @DisplayName("Should reject disguised executable (MZ header) in TXT file")
    void testDisguisedExecutableInTxtRejected() {
        byte[] mzBytes = new byte[]{'M', 'Z', 0x00, 0x01, 0x02, 0x03};
        MockMultipartFile file = new MockMultipartFile("file", "disguised.txt", "text/plain", mzBytes);

        BadRequestException ex = assertThrows(BadRequestException.class, () -> validator.validateAndRead(file));
        assertTrue(ex.getMessage().contains("executable header (MZ)"));
    }

    @Test
    @DisplayName("Should reject disguised ELF binary in TXT file")
    void testDisguisedElfInTxtRejected() {
        byte[] elfBytes = new byte[]{0x7F, 'E', 'L', 'F', 0x02, 0x01};
        MockMultipartFile file = new MockMultipartFile("file", "disguised_elf.txt", "text/plain", elfBytes);

        BadRequestException ex = assertThrows(BadRequestException.class, () -> validator.validateAndRead(file));
        assertTrue(ex.getMessage().contains("binary header (ELF)"));
    }

    @Test
    @DisplayName("Should reject null bytes in TXT file")
    void testNullBytesInTxtRejected() {
        byte[] nullByteContent = "Hello World\0HiddenBinaryPayload".getBytes(StandardCharsets.US_ASCII);
        MockMultipartFile file = new MockMultipartFile("file", "null_bytes.txt", "text/plain", nullByteContent);

        BadRequestException ex = assertThrows(BadRequestException.class, () -> validator.validateAndRead(file));
        assertTrue(ex.getMessage().contains("null bytes"));
    }

    @Test
    @DisplayName("Should reject oversized file exceeding 10MB limit")
    void testOversizedFileRejected() {
        byte[] largeBytes = new byte[11 * 1024 * 1024]; // 11MB
        largeBytes[0] = '%'; largeBytes[1] = 'P'; largeBytes[2] = 'D'; largeBytes[3] = 'F';
        MockMultipartFile file = new MockMultipartFile("file", "large.pdf", "application/pdf", largeBytes);

        BadRequestException ex = assertThrows(BadRequestException.class, () -> validator.validateAndRead(file));
        assertTrue(ex.getMessage().contains("exceeds maximum permitted limit"));
    }

    @Test
    @DisplayName("Should reject empty or zero-byte file")
    void testEmptyFileRejected() {
        MockMultipartFile file = new MockMultipartFile("file", "empty.pdf", "application/pdf", new byte[0]);

        BadRequestException ex = assertThrows(BadRequestException.class, () -> validator.validateAndRead(file));
        assertTrue(ex.getMessage().contains("empty"));
    }

    @Test
    @DisplayName("Should reject unsafe path traversal in filename")
    void testPathTraversalRejected() {
        byte[] pdfBytes = "%PDF-1.7".getBytes(StandardCharsets.US_ASCII);
        MockMultipartFile file = new MockMultipartFile("file", "../../etc/passwd.pdf", "application/pdf", pdfBytes);

        BadRequestException ex = assertThrows(BadRequestException.class, () -> validator.validateAndRead(file));
        assertTrue(ex.getMessage().contains("Invalid or unsafe filename"));
    }

    @Test
    @DisplayName("Should reject unsupported extension")
    void testUnsupportedExtensionRejected() {
        MockMultipartFile file = new MockMultipartFile("file", "malicious.exe", "application/x-msdownload", new byte[]{0x4D, 0x5A});

        BadRequestException ex = assertThrows(BadRequestException.class, () -> validator.validateAndRead(file));
        assertTrue(ex.getMessage().contains("Unsupported resume file format"));
    }

    private byte[] createMockZip(String entryName, String content) throws IOException {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        try (ZipOutputStream zos = new ZipOutputStream(baos)) {
            ZipEntry entry = new ZipEntry(entryName);
            zos.putNextEntry(entry);
            zos.write(content.getBytes(StandardCharsets.UTF_8));
            zos.closeEntry();
        }
        return baos.toByteArray();
    }
}

