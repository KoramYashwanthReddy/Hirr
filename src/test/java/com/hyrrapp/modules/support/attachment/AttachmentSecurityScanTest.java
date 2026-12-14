package com.hyrrapp.modules.support.attachment;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.support.attachment.dto.SupportAttachmentDto;
import com.hyrrapp.modules.support.attachment.security.*;
import com.hyrrapp.modules.support.attachment.service.SupportAttachmentService;
import com.hyrrapp.modules.support.attachment.service.impl.SupportAttachmentServiceImpl;
import com.hyrrapp.modules.support.attachment.storage.LocalFileSystemSupportAttachmentStorageService;
import com.hyrrapp.modules.support.ticket.dto.TicketDto;
import com.hyrrapp.modules.support.ticket.history.service.TicketHistoryService;
import com.hyrrapp.modules.support.ticket.service.SupportTicketService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.Mockito;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.access.AccessDeniedException;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.when;

class AttachmentSecurityScanTest {

    private SupportAttachmentService attachmentService;
    private SupportTicketService ticketService;
    private TicketHistoryService ticketHistoryService;
    private AttachmentSecurityProperties securityProperties;
    private AttachmentValidationPipelineImpl pipeline;

    @TempDir
    Path tempDir;

    @BeforeEach
    void setUp() {
        ObjectMapper objectMapper = new ObjectMapper();
        ticketService = Mockito.mock(SupportTicketService.class);
        ticketHistoryService = Mockito.mock(TicketHistoryService.class);

        LocalFileSystemSupportAttachmentStorageService storageService =
                new LocalFileSystemSupportAttachmentStorageService(tempDir.toString());

        securityProperties = new AttachmentSecurityProperties();
        securityProperties.setEnabled(true);
        securityProperties.setFailClosed(true);
        securityProperties.setScannerProvider("rule-based");
        securityProperties.setSensitiveDataDetectionEnabled(true);

        RuleBasedAttachmentScanner ruleBasedScanner = new RuleBasedAttachmentScanner(securityProperties);
        ClamAvAttachmentScanner clamAvScanner = new ClamAvAttachmentScanner(securityProperties);
        SensitiveDataDetector sensitiveDetector = new SensitiveDataDetector();

        pipeline = new AttachmentValidationPipelineImpl(
                securityProperties,
                ruleBasedScanner,
                clamAvScanner,
                sensitiveDetector
        );

        attachmentService = new SupportAttachmentServiceImpl(
                objectMapper,
                storageService,
                SupportAttachmentTestRepository.inMemory(),
                ticketService,
                ticketHistoryService,
                pipeline
        );

        TicketDto ticket = new TicketDto();
        ticket.setId(2001L);
        ticket.setPublicReference("HIRR-SEC-9988");
        ticket.setRequesterUserId(101L);
        ticket.setRequesterEmail("applicant@hirrapp.com");
        ticket.setCompanyId("GLOBAL");
        ticket.setStatus("OPEN");
        when(ticketService.findTicketByReference("HIRR-SEC-9988")).thenReturn(Optional.of(ticket));
    }

    @Test
    @DisplayName("Clean PDF document passes security validation and transitions to AVAILABLE with scanStatus CLEAN")
    void cleanPdfFile_passesScanAndBecomesAvailable() {
        byte[] validPdfHeader = "%PDF-1.5\n%Benign resume document test content\n%%EOF".getBytes(StandardCharsets.UTF_8);
        MockMultipartFile file = new MockMultipartFile(
                "file", "resume.pdf", "application/pdf", validPdfHeader
        );

        SupportAttachmentDto result = attachmentService.uploadAttachment(
                "HIRR-SEC-9988", file, null, null, "PUBLIC",
                101L, "applicant@hirrapp.com", "Test Applicant", "ROLE_USER", false, "GLOBAL"
        );

        assertNotNull(result);
        assertEquals("AVAILABLE", result.getStatus());
        assertEquals("PASSED", result.getValidationStatus());
        assertEquals("CLEAN", result.getScanStatus());
        assertTrue(result.isCanDownload());
        assertFalse(result.getSensitiveDataDetected());
        assertNull(result.getQuarantineReason());
        assertNotNull(result.getScannedAt());

        // Can be downloaded by requester
        byte[] downloaded = attachmentService.downloadAttachment(
                result.getAttachmentId(), 101L, "applicant@hirrapp.com", false, "GLOBAL"
        );
        assertArrayEquals(validPdfHeader, downloaded);
    }

    @Test
    @DisplayName("EICAR standard test signature triggers INFECTED scan outcome and immediate quarantine")
    void eicarTestString_quarantinedImmediately() {
        String eicar = "X5O!P%@AP[4\\PZX54(P^)7CC)7}$EICAR-STANDARD-ANTIVIRUS-TEST-FILE!$H+H*";
        MockMultipartFile file = new MockMultipartFile(
                "file", "test-virus.txt", "text/plain", eicar.getBytes(StandardCharsets.UTF_8)
        );

        SupportAttachmentDto result = attachmentService.uploadAttachment(
                "HIRR-SEC-9988", file, null, null, "PUBLIC",
                101L, "applicant@hirrapp.com", "Test Applicant", "ROLE_USER", false, "GLOBAL"
        );

        assertNotNull(result);
        assertEquals("QUARANTINED", result.getStatus());
        assertEquals("FAILED", result.getValidationStatus());
        assertEquals("INFECTED", result.getScanStatus());
        assertFalse(result.isCanDownload());
        assertNotNull(result.getQuarantineReason());
        assertTrue(result.getQuarantineReason().contains("CONFIRMED_MALWARE"));
    }

    @Test
    @DisplayName("Disguised executable (.exe with .pdf name) triggers magic byte verification failure and quarantine")
    void disguisedExecutable_magicByteMismatch_quarantined() {
        // Windows MZ executable signature (0x4D, 0x5A) in a file named .pdf
        byte[] fakePdfBytes = new byte[]{'M', 'Z', (byte) 0x90, 0x00, 0x03, 0x00, 0x00, 0x00};
        MockMultipartFile file = new MockMultipartFile(
                "file", "invoice.pdf", "application/pdf", fakePdfBytes
        );

        SupportAttachmentDto result = attachmentService.uploadAttachment(
                "HIRR-SEC-9988", file, null, null, "PUBLIC",
                101L, "applicant@hirrapp.com", "Test Applicant", "ROLE_USER", false, "GLOBAL"
        );

        assertNotNull(result);
        assertEquals("QUARANTINED", result.getStatus());
        assertEquals("FAILED", result.getValidationStatus());
        assertEquals("SUSPICIOUS", result.getScanStatus());
        assertFalse(result.isCanDownload());
        assertNotNull(result.getQuarantineReason());
        assertTrue(result.getQuarantineReason().contains("MIME_TYPE_SPOOFING_DETECTED"));
    }

    @Test
    @DisplayName("Decompression bomb / Zip slip traversal sequence is detected and quarantined")
    void zipSlipArchive_detectedAndQuarantined() throws IOException {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        try (ZipOutputStream zos = new ZipOutputStream(baos)) {
            ZipEntry entry = new ZipEntry("../../etc/passwd");
            zos.putNextEntry(entry);
            zos.write("root:x:0:0:root:/root:/bin/bash".getBytes(StandardCharsets.UTF_8));
            zos.closeEntry();
        }
        byte[] zipBytes = baos.toByteArray();

        MockMultipartFile file = new MockMultipartFile(
                "file", "archive.docx", "application/vnd.openxmlformats-officedocument.wordprocessingml.document", zipBytes
        );

        SupportAttachmentDto result = attachmentService.uploadAttachment(
                "HIRR-SEC-9988", file, null, null, "PUBLIC",
                101L, "applicant@hirrapp.com", "Test Applicant", "ROLE_USER", false, "GLOBAL"
        );

        assertNotNull(result);
        assertEquals("QUARANTINED", result.getStatus());
        assertFalse(result.isCanDownload());
    }

    @Test
    @DisplayName("Sensitive payment card PAN is detected via Luhn algorithm and flagged without leaking raw PAN")
    void sensitiveDataDetection_creditCardPanDetected() {
        // Valid Luhn test card: 4532 0150 1234 5671 (sum=50, valid Luhn)
        String content = "Error log with customer credit card: 4532-0150-1234-5671 for payment processing.";
        MockMultipartFile file = new MockMultipartFile(
                "file", "error.log", "text/plain", content.getBytes(StandardCharsets.UTF_8)
        );

        SupportAttachmentDto result = attachmentService.uploadAttachment(
                "HIRR-SEC-9988", file, null, null, "PUBLIC",
                101L, "applicant@hirrapp.com", "Test Applicant", "ROLE_USER", false, "GLOBAL"
        );

        assertNotNull(result);
        assertTrue(result.getSensitiveDataDetected());
        assertEquals("PAYMENT_CARD", result.getSensitiveDataCategory());
    }

    @Test
    @DisplayName("Fail-closed security invariant: ClamAV provider offline with failClosed=true sets SCAN_FAILED")
    void failClosedInvariant_scannerOffline_fileRemainsUnavailable() {
        securityProperties.setScannerProvider("clamav");
        securityProperties.setFailClosed(true);

        byte[] validPdf = "%PDF-1.4\nClean file\n%%EOF".getBytes(StandardCharsets.UTF_8);
        MockMultipartFile file = new MockMultipartFile(
                "file", "document.pdf", "application/pdf", validPdf
        );

        SupportAttachmentDto result = attachmentService.uploadAttachment(
                "HIRR-SEC-9988", file, null, null, "PUBLIC",
                101L, "applicant@hirrapp.com", "Test Applicant", "ROLE_USER", false, "GLOBAL"
        );

        assertNotNull(result);
        assertEquals("SCAN_FAILED", result.getStatus());
        assertEquals("ERROR", result.getScanStatus());
        assertFalse(result.isCanDownload());
    }

    @Test
    @DisplayName("Customer cannot download quarantined or scan-failed attachments (anti-enumeration 404)")
    void customerCannotDownloadQuarantinedAttachment() {
        String eicar = "X5O!P%@AP[4\\PZX54(P^)7CC)7}$EICAR-STANDARD-ANTIVIRUS-TEST-FILE!$H+H*";
        MockMultipartFile file = new MockMultipartFile(
                "file", "eicar.txt", "text/plain", eicar.getBytes(StandardCharsets.UTF_8)
        );

        SupportAttachmentDto uploaded = attachmentService.uploadAttachment(
                "HIRR-SEC-9988", file, null, null, "PUBLIC",
                101L, "applicant@hirrapp.com", "Test Applicant", "ROLE_USER", false, "GLOBAL"
        );

        assertEquals("QUARANTINED", uploaded.getStatus());

        // Customer download attempt returns 404 (ResourceNotFoundException)
        assertThrows(ResourceNotFoundException.class, () ->
                attachmentService.downloadAttachment(
                        uploaded.getAttachmentId(), 101L, "applicant@hirrapp.com", false, "GLOBAL"
                )
        );

        // Customer getTicketAttachments excludes quarantined items
        List<SupportAttachmentDto> customerList = attachmentService.getTicketAttachments(
                "HIRR-SEC-9988", null, 101L, "applicant@hirrapp.com", false, "GLOBAL"
        );
        assertTrue(customerList.stream().noneMatch(a -> a.getAttachmentId().equals(uploaded.getAttachmentId())));

        // Support staff download attempt throws AccessDeniedException with clear quarantine reason
        assertThrows(AccessDeniedException.class, () ->
                attachmentService.downloadAttachment(
                        uploaded.getAttachmentId(), 999L, "agent@hirrapp.com", true, "GLOBAL"
                )
        );
    }

    @Test
    @DisplayName("Authorized support staff can trigger attachment rescan, updating scan attempt count")
    void supportStaffAuthorizedRescan_updatesAttemptCountAndAudit() {
        byte[] validPdf = "%PDF-1.4\nValid file for rescan\n%%EOF".getBytes(StandardCharsets.UTF_8);
        MockMultipartFile file = new MockMultipartFile(
                "file", "doc.pdf", "application/pdf", validPdf
        );

        SupportAttachmentDto uploaded = attachmentService.uploadAttachment(
                "HIRR-SEC-9988", file, null, null, "PUBLIC",
                101L, "applicant@hirrapp.com", "Test Applicant", "ROLE_USER", false, "GLOBAL"
        );
        assertEquals(1, uploaded.getScanAttemptCount());

        // Support staff rescans
        SupportAttachmentDto rescanned = attachmentService.rescanAttachment(
                uploaded.getAttachmentId(), 999L, "agent@hirrapp.com", true, "GLOBAL"
        );

        assertNotNull(rescanned);
        assertEquals(2, rescanned.getScanAttemptCount());
        assertEquals("AVAILABLE", rescanned.getStatus());
        assertEquals("CLEAN", rescanned.getScanStatus());
    }

    @Test
    @DisplayName("Non-support staff attempting to trigger rescan is blocked with AccessDeniedException")
    void nonSupportStaffRescan_blockedWithAccessDenied() {
        byte[] validPdf = "%PDF-1.4\nValid file\n%%EOF".getBytes(StandardCharsets.UTF_8);
        MockMultipartFile file = new MockMultipartFile(
                "file", "test.pdf", "application/pdf", validPdf
        );

        SupportAttachmentDto uploaded = attachmentService.uploadAttachment(
                "HIRR-SEC-9988", file, null, null, "PUBLIC",
                101L, "applicant@hirrapp.com", "Test Applicant", "ROLE_USER", false, "GLOBAL"
        );

        assertThrows(AccessDeniedException.class, () ->
                attachmentService.rescanAttachment(
                        uploaded.getAttachmentId(), 101L, "applicant@hirrapp.com", false, "GLOBAL"
                )
        );
    }
}
