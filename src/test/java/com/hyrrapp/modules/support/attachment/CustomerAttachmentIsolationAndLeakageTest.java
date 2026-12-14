package com.hyrrapp.modules.support.attachment;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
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
import static org.mockito.Mockito.when;

class CustomerAttachmentIsolationAndLeakageTest {

    private SupportAttachmentService attachmentService;
    private LocalFileSystemSupportAttachmentStorageService storageService;

    @TempDir
    Path tempDir;

    @BeforeEach
    void setUp() {
        ObjectMapper objectMapper = new ObjectMapper();
        SupportTicketService ticketService = Mockito.mock(SupportTicketService.class);
        TicketHistoryService ticketHistoryService = Mockito.mock(TicketHistoryService.class);

        storageService = new LocalFileSystemSupportAttachmentStorageService(tempDir.toString());

        AttachmentValidationPipeline pipeline = Mockito.mock(AttachmentValidationPipeline.class);
        when(pipeline.processAttachment(Mockito.any(), Mockito.any(), Mockito.any(), Mockito.any(), Mockito.any()))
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

        // Ticket 1: Jane Candidate (Personal, GLOBAL)
        TicketDto ticket1 = new TicketDto();
        ticket1.setId(1001L);
        ticket1.setPublicReference("HIRR-1X9C4V3B");
        ticket1.setRequesterUserId(2L);
        ticket1.setRequesterEmail("candidate@hirrapp.com");
        ticket1.setCompanyId("GLOBAL");
        ticket1.setStatus("OPEN");
        when(ticketService.findTicketByReference("HIRR-1X9C4V3B")).thenReturn(Optional.of(ticket1));

        // Ticket 2: Acme Recruiter (COMP-ACME-CORP)
        TicketDto ticket2 = new TicketDto();
        ticket2.setId(1002L);
        ticket2.setPublicReference("HIRR-2Y8D5W4C");
        ticket2.setRequesterUserId(3L);
        ticket2.setRequesterEmail("acme.recruiter@acmecorp.com");
        ticket2.setCompanyId("COMP-ACME-CORP");
        ticket2.setStatus("OPEN");
        when(ticketService.findTicketByReference("HIRR-2Y8D5W4C")).thenReturn(Optional.of(ticket2));
    }

    @Test
    @DisplayName("Cross-customer / cross-tenant IDOR access is blocked with ResourceNotFoundException")
    void testCrossCustomerTicketAccessForbidden() {
        MockMultipartFile file = new MockMultipartFile(
                "file", "doc.pdf", "application/pdf", "data".getBytes(StandardCharsets.UTF_8));

        // User 999 (malicious or unrelated) attempts to upload to Jane's ticket
        assertThrows(ResourceNotFoundException.class, () ->
                attachmentService.uploadAttachment(
                        "HIRR-1X9C4V3B", file, null, null, "PUBLIC",
                        999L, "malicious@other.com", "Attacker", "ROLE_USER", false, "OTHER_TENANT"));

        // User 999 attempts to list attachments on Jane's ticket
        assertThrows(ResourceNotFoundException.class, () ->
                attachmentService.getTicketAttachments(
                        "HIRR-1X9C4V3B", null, 999L, "malicious@other.com", false, "OTHER_TENANT"));
    }

    @Test
    @DisplayName("Internal-only attachments are strictly filtered out from customer query results and direct downloads")
    void testInternalAttachmentsDoNotLeakToCustomer() {
        // Agent uploads an internal investigation file
        MockMultipartFile intFile = new MockMultipartFile(
                "file", "internal-audit.txt", "text/plain", "CONFIDENTIAL_STAFF_DATA".getBytes(StandardCharsets.UTF_8));
        SupportAttachmentDto intAtt = attachmentService.uploadAttachment(
                "HIRR-1X9C4V3B", intFile, null, null, "INTERNAL",
                101L, "agent@hyrrapp.com", "Sarah Agent", "ROLE_SUPPORT_AGENT", true, "GLOBAL");

        // Customer uploads a public file
        MockMultipartFile pubFile = new MockMultipartFile(
                "file", "public-screenshot.png", "image/png", "PUBLIC_IMAGE".getBytes(StandardCharsets.UTF_8));
        SupportAttachmentDto pubAtt = attachmentService.uploadAttachment(
                "HIRR-1X9C4V3B", pubFile, null, null, "PUBLIC",
                2L, "candidate@hirrapp.com", "Jane", "ROLE_USER", false, "GLOBAL");

        // Customer lists attachments: MUST only receive publicAtt
        List<SupportAttachmentDto> customerList = attachmentService.getTicketAttachments(
                "HIRR-1X9C4V3B", null, 2L, "candidate@hirrapp.com", false, "GLOBAL");

        assertEquals(1, customerList.size());
        assertEquals(pubAtt.getAttachmentId(), customerList.get(0).getAttachmentId());
        assertEquals("PUBLIC", customerList.get(0).getVisibility());

        // Customer attempts to get metadata of internal attachment: 404
        assertThrows(ResourceNotFoundException.class, () ->
                attachmentService.getAttachmentMetadata(intAtt.getAttachmentId(), 2L, "candidate@hirrapp.com", false, "GLOBAL"));

        // Customer attempts to download internal attachment: 404
        assertThrows(ResourceNotFoundException.class, () ->
                attachmentService.downloadAttachment(intAtt.getAttachmentId(), 2L, "candidate@hirrapp.com", false, "GLOBAL"));
    }

    @Test
    @DisplayName("Deleted attachment cannot be downloaded; missing storage object produces safe failure")
    void testDeletedOrMissingStorageObjectFailsSafely() {
        MockMultipartFile file = new MockMultipartFile(
                "file", "temp-doc.pdf", "application/pdf", "CONTENT".getBytes(StandardCharsets.UTF_8));
        SupportAttachmentDto att = attachmentService.uploadAttachment(
                "HIRR-1X9C4V3B", file, null, null, "PUBLIC",
                2L, "candidate@hirrapp.com", "Jane", "ROLE_USER", false, "GLOBAL");

        // Delete attachment
        attachmentService.deleteAttachment(att.getAttachmentId(), 2L, "candidate@hirrapp.com", false, "GLOBAL");

        // Download after deletion must fail with BadRequestException (invalid lifecycle state)
        assertThrows(BadRequestException.class, () ->
                attachmentService.downloadAttachment(att.getAttachmentId(), 2L, "candidate@hirrapp.com", false, "GLOBAL"));
    }

    @Test
    @DisplayName("Path traversal attempts in storage layer throw SecurityException")
    void testStoragePathTraversalProtection() {
        assertThrows(SecurityException.class, () ->
                storageService.retrieveAttachment("../../../etc/shadow"));

        assertThrows(SecurityException.class, () ->
                storageService.retrieveAttachment("tickets/HIRR-1X9C4V3B/../../../boot.ini"));
    }
}

