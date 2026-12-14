package com.hyrrapp.modules.support.attachment;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.support.attachment.dto.AttachmentSummaryDto;
import com.hyrrapp.modules.support.attachment.dto.SupportAttachmentDto;
import com.hyrrapp.modules.support.attachment.security.AttachmentValidationPipeline;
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

import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

class SupportAttachmentServiceTest {

    private SupportAttachmentService attachmentService;
    private SupportTicketService ticketService;
    private TicketHistoryService ticketHistoryService;

    @TempDir
    Path tempDir;

    @BeforeEach
    void setUp() {
        ObjectMapper objectMapper = new ObjectMapper();
        ticketService = Mockito.mock(SupportTicketService.class);
        ticketHistoryService = Mockito.mock(TicketHistoryService.class);

        LocalFileSystemSupportAttachmentStorageService storageService =
                new LocalFileSystemSupportAttachmentStorageService(tempDir.toString());

        AttachmentValidationPipeline pipeline = Mockito.mock(AttachmentValidationPipeline.class);
        when(pipeline.processAttachment(any(), any(), any(), any(), any()))
                .thenReturn(new AttachmentValidationPipeline.PipelineResult(
                        "AVAILABLE", "PASSED", "CLEAN", "RULE_BASED", null, null, false, null, 1L));

        attachmentService = new SupportAttachmentServiceImpl(
                objectMapper,
                storageService,
                SupportAttachmentTestRepository.inMemory(),
                ticketService,
                ticketHistoryService,
                pipeline
        );

        // Ticket 1: Jane Candidate
        TicketDto ticket1 = new TicketDto();
        ticket1.setId(1001L);
        ticket1.setPublicReference("HIRR-1X9C4V3B");
        ticket1.setRequesterUserId(2L);
        ticket1.setRequesterEmail("candidate@hirrapp.com");
        ticket1.setCompanyId("GLOBAL");
        ticket1.setStatus("OPEN");
        when(ticketService.findTicketByReference("HIRR-1X9C4V3B")).thenReturn(Optional.of(ticket1));

        // Ticket 2: Acme Recruiter
        TicketDto ticket2 = new TicketDto();
        ticket2.setId(1002L);
        ticket2.setPublicReference("HIRR-2Y8D5W4C");
        ticket2.setRequesterUserId(3L);
        ticket2.setRequesterEmail("acme.recruiter@acmecorp.com");
        ticket2.setCompanyId("COMP-ACME-CORP");
        ticket2.setStatus("IN_PROGRESS");
        when(ticketService.findTicketByReference("HIRR-2Y8D5W4C")).thenReturn(Optional.of(ticket2));
    }

    @Test
    @DisplayName("Authorized customer successfully uploads a valid PNG screenshot")
    void testCustomerUploadsValidAttachment() {
        MockMultipartFile file = new MockMultipartFile(
                "file", "error-screen.png", "image/png", "PNG_DUMMY_IMAGE_DATA".getBytes(StandardCharsets.UTF_8));

        SupportAttachmentDto dto = attachmentService.uploadAttachment(
                "HIRR-1X9C4V3B", file, "MSG-001", null, "PUBLIC",
                2L, "candidate@hirrapp.com", "Jane", "ROLE_USER", false, "GLOBAL");

        assertNotNull(dto);
        assertNotNull(dto.getAttachmentId());
        assertTrue(dto.getAttachmentId().startsWith("ATT-"));
        assertEquals("HIRR-1X9C4V3B", dto.getTicketReference());
        assertEquals("error-screen.png", dto.getOriginalFilename());
        assertEquals("PUBLIC", dto.getVisibility());
        assertEquals("CUSTOMER", dto.getUploaderType());
        assertEquals("AVAILABLE", dto.getStatus());
        assertNotNull(dto.getSha256Checksum());
    }

    @Test
    @DisplayName("Customer cannot upload attachment marked INTERNAL")
    void testCustomerCannotUploadInternalAttachment() {
        MockMultipartFile file = new MockMultipartFile(
                "file", "secret-notes.txt", "text/plain", "content".getBytes(StandardCharsets.UTF_8));

        assertThrows(BadRequestException.class, () ->
                attachmentService.uploadAttachment(
                        "HIRR-1X9C4V3B", file, null, null, "INTERNAL",
                        2L, "candidate@hirrapp.com", "Jane", "ROLE_USER", false, "GLOBAL"));
    }

    @Test
    @DisplayName("Customer cannot associate an attachment with an internal note")
    void testCustomerCannotAssociateWithInternalNote() {
        MockMultipartFile file = new MockMultipartFile(
                "file", "document.pdf", "application/pdf", "%PDF-1.4...".getBytes(StandardCharsets.UTF_8));

        assertThrows(BadRequestException.class, () ->
                attachmentService.uploadAttachment(
                        "HIRR-1X9C4V3B", file, null, "NOTE-001", "PUBLIC",
                        2L, "candidate@hirrapp.com", "Jane", "ROLE_USER", false, "GLOBAL"));
    }

    @Test
    @DisplayName("Dangerous file extensions (exe, sh, bat) are rejected")
    void testDangerousFileExtensionsRejected() {
        MockMultipartFile exeFile = new MockMultipartFile(
                "file", "malware.exe", "application/octet-stream", "MZ...".getBytes(StandardCharsets.UTF_8));

        assertThrows(BadRequestException.class, () ->
                attachmentService.uploadAttachment(
                        "HIRR-1X9C4V3B", exeFile, null, null, "PUBLIC",
                        2L, "candidate@hirrapp.com", "Jane", "ROLE_USER", false, "GLOBAL"));

        MockMultipartFile shFile = new MockMultipartFile(
                "file", "exploit.sh", "text/x-shellscript", "#!/bin/sh".getBytes(StandardCharsets.UTF_8));

        assertThrows(BadRequestException.class, () ->
                attachmentService.uploadAttachment(
                        "HIRR-1X9C4V3B", shFile, null, null, "PUBLIC",
                        2L, "candidate@hirrapp.com", "Jane", "ROLE_USER", false, "GLOBAL"));
    }

    @Test
    @DisplayName("Empty uploads and oversized uploads (>10MB) are rejected")
    void testEmptyAndOversizedUploadsRejected() {
        MockMultipartFile emptyFile = new MockMultipartFile(
                "file", "empty.txt", "text/plain", new byte[0]);

        assertThrows(BadRequestException.class, () ->
                attachmentService.uploadAttachment(
                        "HIRR-1X9C4V3B", emptyFile, null, null, "PUBLIC",
                        2L, "candidate@hirrapp.com", "Jane", "ROLE_USER", false, "GLOBAL"));

        byte[] bigBytes = new byte[(int) (SupportAttachmentServiceImpl.MAX_FILE_SIZE_BYTES + 1024)];
        MockMultipartFile bigFile = new MockMultipartFile(
                "file", "large.pdf", "application/pdf", bigBytes);

        assertThrows(BadRequestException.class, () ->
                attachmentService.uploadAttachment(
                        "HIRR-1X9C4V3B", bigFile, null, null, "PUBLIC",
                        2L, "candidate@hirrapp.com", "Jane", "ROLE_USER", false, "GLOBAL"));
    }

    @Test
    @DisplayName("Path traversal attempts in filenames are blocked")
    void testPathTraversalInFilenameBlocked() {
        MockMultipartFile traversalFile = new MockMultipartFile(
                "file", "../../etc/passwd.txt", "text/plain", "root:x:0:0".getBytes(StandardCharsets.UTF_8));

        assertThrows(BadRequestException.class, () ->
                attachmentService.uploadAttachment(
                        "HIRR-1X9C4V3B", traversalFile, null, null, "PUBLIC",
                        2L, "candidate@hirrapp.com", "Jane", "ROLE_USER", false, "GLOBAL"));
    }

    @Test
    @DisplayName("Agent uploads INTERNAL attachment; customer cannot see or download it")
    void testAgentInternalAttachmentNotVisibleOrDownloadableByCustomer() {
        MockMultipartFile agentFile = new MockMultipartFile(
                "file", "agent-diagnostics.log", "text/plain", "Auth server token dump".getBytes(StandardCharsets.UTF_8));

        SupportAttachmentDto uploaded = attachmentService.uploadAttachment(
                "HIRR-1X9C4V3B", agentFile, null, null, "INTERNAL",
                101L, "agent@hyrrapp.com", "Sarah", "ROLE_SUPPORT_AGENT", true, "GLOBAL");

        assertEquals("INTERNAL", uploaded.getVisibility());
        assertEquals("AGENT", uploaded.getUploaderType());

        // Customer lists attachments: INTERNAL attachment must be excluded!
        List<SupportAttachmentDto> customerList = attachmentService.getTicketAttachments(
                "HIRR-1X9C4V3B", null, 2L, "candidate@hirrapp.com", false, "GLOBAL");
        assertTrue(customerList.stream().noneMatch(a -> a.getAttachmentId().equals(uploaded.getAttachmentId())));

        // Customer attempts direct download of INTERNAL attachment by ID: must fail with ResourceNotFoundException (anti-enumeration)
        assertThrows(ResourceNotFoundException.class, () ->
                attachmentService.downloadAttachment(
                        uploaded.getAttachmentId(), 2L, "candidate@hirrapp.com", false, "GLOBAL"));

        // Agent can list and download it
        List<SupportAttachmentDto> agentList = attachmentService.getTicketAttachments(
                "HIRR-1X9C4V3B", null, 101L, "agent@hyrrapp.com", true, "GLOBAL");
        assertTrue(agentList.stream().anyMatch(a -> a.getAttachmentId().equals(uploaded.getAttachmentId())));

        byte[] downloadedBytes = attachmentService.downloadAttachment(
                uploaded.getAttachmentId(), 101L, "agent@hyrrapp.com", true, "GLOBAL");
        assertNotNull(downloadedBytes);
        assertEquals("Auth server token dump", new String(downloadedBytes, StandardCharsets.UTF_8));
    }

    @Test
    @DisplayName("Ticket attachment summary accurately counts public vs internal attachments")
    void testTicketAttachmentSummary() {
        MockMultipartFile pubFile = new MockMultipartFile(
                "file", "doc.pdf", "application/pdf", "PDF_DATA".getBytes(StandardCharsets.UTF_8));
        attachmentService.uploadAttachment(
                "HIRR-1X9C4V3B", pubFile, null, null, "PUBLIC",
                2L, "candidate@hirrapp.com", "Jane", "ROLE_USER", false, "GLOBAL");

        MockMultipartFile intFile = new MockMultipartFile(
                "file", "staff-notes.txt", "text/plain", "STAFF_DATA".getBytes(StandardCharsets.UTF_8));
        attachmentService.uploadAttachment(
                "HIRR-1X9C4V3B", intFile, null, null, "INTERNAL",
                101L, "agent@hyrrapp.com", "Sarah", "ROLE_SUPPORT_AGENT", true, "GLOBAL");

        // Summary for customer: internal count is 0
        AttachmentSummaryDto customerSummary = attachmentService.getTicketAttachmentSummary(
                "HIRR-1X9C4V3B", 2L, "candidate@hirrapp.com", false, "GLOBAL");
        assertEquals(1, customerSummary.getPublicCount());
        assertEquals(0, customerSummary.getInternalCount());

        // Summary for agent: includes internal count
        AttachmentSummaryDto agentSummary = attachmentService.getTicketAttachmentSummary(
                "HIRR-1X9C4V3B", 101L, "agent@hyrrapp.com", true, "GLOBAL");
        assertEquals(1, agentSummary.getPublicCount());
        assertEquals(1, agentSummary.getInternalCount());
        assertEquals(2, agentSummary.getTotalCount());
    }
}

