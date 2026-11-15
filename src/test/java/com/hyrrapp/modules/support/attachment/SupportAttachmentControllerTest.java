package com.hyrrapp.modules.support.attachment;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.attachment.controller.SupportAttachmentController;
import com.hyrrapp.modules.support.attachment.dto.SupportAttachmentDto;
import com.hyrrapp.modules.support.attachment.service.SupportAttachmentService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class SupportAttachmentControllerTest {

    private MockMvc mockMvc;
    private SupportAttachmentService attachmentService;

    @BeforeEach
    void setUp() {
        attachmentService = Mockito.mock(SupportAttachmentService.class);
        SupportAttachmentController controller = new SupportAttachmentController(attachmentService);
        this.mockMvc = MockMvcBuilders.standaloneSetup(controller).build();
    }

    private UsernamePasswordAuthenticationToken createAuth(Long userId, String email, String role) {
        UserPrincipal principal = UserPrincipal.builder()
                .id(userId)
                .email(email)
                .authorities(List.of(new SimpleGrantedAuthority(role)))
                .build();
        return new UsernamePasswordAuthenticationToken(principal, "token", principal.getAuthorities());
    }

    @Test
    @DisplayName("POST /api/v1/support/tickets/{ticketReference}/attachments uploads multipart file")
    void testUploadAttachment() throws Exception {
        SupportAttachmentDto dto = SupportAttachmentDto.builder()
                .attachmentId("ATT-TEST-001")
                .ticketReference("HIRR-1X9C4V3B")
                .originalFilename("test-doc.pdf")
                .sanitizedFilename("test_doc.pdf")
                .mediaType("application/pdf")
                .fileSize(1024L)
                .visibility("PUBLIC")
                .status("AVAILABLE")
                .downloadUrl("/api/v1/support/attachments/ATT-TEST-001/download")
                .canDownload(true)
                .createdAt(Instant.now())
                .build();

        when(attachmentService.uploadAttachment(
                eq("HIRR-1X9C4V3B"), any(), isNull(), isNull(), eq("PUBLIC"),
                eq(2L), eq("candidate@hirrapp.com"), anyString(), anyString(), eq(false), isNull()))
                .thenReturn(dto);

        MockMultipartFile file = new MockMultipartFile(
                "file", "test-doc.pdf", "application/pdf", "dummy-content".getBytes(StandardCharsets.UTF_8));

        mockMvc.perform(multipart("/api/v1/support/tickets/HIRR-1X9C4V3B/attachments")
                        .file(file)
                        .param("visibility", "PUBLIC")
                        .principal(createAuth(2L, "candidate@hirrapp.com", "ROLE_USER")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.attachmentId").value("ATT-TEST-001"))
                .andExpect(jsonPath("$.originalFilename").value("test-doc.pdf"))
                .andExpect(jsonPath("$.visibility").value("PUBLIC"))
                .andExpect(jsonPath("$.canDownload").value(true));
    }

    @Test
    @DisplayName("GET /api/v1/support/tickets/{ticketReference}/attachments returns list of attachments")
    void testGetTicketAttachments() throws Exception {
        SupportAttachmentDto dto = SupportAttachmentDto.builder()
                .attachmentId("ATT-TEST-001")
                .ticketReference("HIRR-1X9C4V3B")
                .originalFilename("screenshot.png")
                .sanitizedFilename("screenshot.png")
                .mediaType("image/png")
                .fileSize(2048L)
                .visibility("PUBLIC")
                .status("AVAILABLE")
                .canDownload(true)
                .build();

        when(attachmentService.getTicketAttachments(
                eq("HIRR-1X9C4V3B"), isNull(), eq(2L), eq("candidate@hirrapp.com"), eq(false), isNull()))
                .thenReturn(List.of(dto));

        mockMvc.perform(get("/api/v1/support/tickets/HIRR-1X9C4V3B/attachments")
                        .principal(createAuth(2L, "candidate@hirrapp.com", "ROLE_USER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].attachmentId").value("ATT-TEST-001"))
                .andExpect(jsonPath("$[0].mediaType").value("image/png"));
    }

    @Test
    @DisplayName("GET /api/v1/support/attachments/{attachmentId}/download streams file with safe headers")
    void testDownloadAttachmentSafeHeaders() throws Exception {
        SupportAttachmentDto meta = SupportAttachmentDto.builder()
                .attachmentId("ATT-TEST-001")
                .originalFilename("safe-file.pdf")
                .sanitizedFilename("safe_file.pdf")
                .mediaType("application/pdf")
                .fileSize(14L)
                .visibility("PUBLIC")
                .status("AVAILABLE")
                .build();

        when(attachmentService.getAttachmentMetadata(eq("ATT-TEST-001"), eq(2L), anyString(), eq(false), isNull()))
                .thenReturn(meta);

        byte[] payload = "%PDF-1.4 sample".getBytes(StandardCharsets.UTF_8);
        when(attachmentService.downloadAttachment(eq("ATT-TEST-001"), eq(2L), anyString(), eq(false), isNull()))
                .thenReturn(payload);

        mockMvc.perform(get("/api/v1/support/attachments/ATT-TEST-001/download")
                        .principal(createAuth(2L, "candidate@hirrapp.com", "ROLE_USER")))
                .andExpect(status().isOk())
                .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                .andExpect(header().string("Cache-Control", "private, no-cache, no-store, must-revalidate"))
                .andExpect(header().string("Content-Disposition", "attachment; filename=\"safe_file.pdf\""))
                .andExpect(content().contentType(MediaType.APPLICATION_PDF))
                .andExpect(content().bytes(payload));
    }

    @Test
    @DisplayName("DELETE /api/v1/support/attachments/{attachmentId} deletes attachment")
    void testDeleteAttachment() throws Exception {
        SupportAttachmentDto meta = SupportAttachmentDto.builder()
                .attachmentId("ATT-TEST-001")
                .status("DELETED")
                .canDownload(false)
                .build();

        when(attachmentService.deleteAttachment(eq("ATT-TEST-001"), eq(2L), anyString(), eq(false), isNull()))
                .thenReturn(meta);

        mockMvc.perform(delete("/api/v1/support/attachments/ATT-TEST-001")
                        .principal(createAuth(2L, "candidate@hirrapp.com", "ROLE_USER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("DELETED"))
                .andExpect(jsonPath("$.canDownload").value(false));
    }
}

