package com.hyrrapp.modules.support.attachment;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.support.attachment.controller.SupportEvidenceRetentionController;
import com.hyrrapp.modules.support.attachment.dto.*;
import com.hyrrapp.modules.support.attachment.service.SupportEvidenceRetentionService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.Instant;
import java.util.List;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@ExtendWith(MockitoExtension.class)
class SupportEvidenceRetentionControllerTest {

    private MockMvc mockMvc;
    private ObjectMapper objectMapper;

    @Mock
    private SupportEvidenceRetentionService evidenceRetentionService;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        SupportEvidenceRetentionController controller = new SupportEvidenceRetentionController(evidenceRetentionService);
        mockMvc = MockMvcBuilders.standaloneSetup(controller).build();
    }

    @Test
    @DisplayName("GET /api/v1/support/attachments/{id}/evidence returns event list")
    void getEvidence_returnsList() throws Exception {
        when(evidenceRetentionService.getAttachmentEvidence(eq("ATT-001"), any(), any(), anyBoolean(), any()))
                .thenReturn(List.of(SupportAttachmentEvidenceDto.builder()
                        .evidenceId("EVD-101")
                        .attachmentId("ATT-001")
                        .eventType("INTEGRITY_VERIFIED")
                        .outcome("SUCCESS")
                        .eventTimestamp(Instant.now())
                        .build()));

        mockMvc.perform(get("/api/v1/support/attachments/ATT-001/evidence")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].evidenceId").value("EVD-101"))
                .andExpect(jsonPath("$[0].eventType").value("INTEGRITY_VERIFIED"));
    }

    @Test
    @DisplayName("POST /api/v1/support/attachments/{id}/integrity/verify triggers on-demand verification")
    void verifyIntegrity_triggersVerification() throws Exception {
        when(evidenceRetentionService.verifyAttachmentIntegrity(eq("ATT-001"), any(), any(), anyBoolean(), any()))
                .thenReturn(AttachmentIntegrityVerificationResponse.builder()
                        .attachmentId("ATT-001")
                        .checksumMatches(true)
                        .integrityStatus("VERIFIED")
                        .expectedSha256("abc123expected")
                        .actualSha256("abc123expected")
                        .build());

        mockMvc.perform(post("/api/v1/support/attachments/ATT-001/integrity/verify")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.checksumMatches").value(true))
                .andExpect(jsonPath("$.integrityStatus").value("VERIFIED"));
    }

    @Test
    @DisplayName("POST /api/v1/support/attachments/{id}/retention/hold applies hold")
    void applyHold_returnsDetails() throws Exception {
        ApplyRetentionHoldRequest request = ApplyRetentionHoldRequest.builder()
                .reason("Legal hold investigation")
                .build();

        when(evidenceRetentionService.applyRetentionHold(eq("ATT-001"), any(), any(), any(), any(), any(), any()))
                .thenReturn(AttachmentRetentionDetailsResponse.builder()
                        .attachmentId("ATT-001")
                        .retentionHold(true)
                        .retentionHoldReason("Legal hold investigation")
                        .build());

        mockMvc.perform(post("/api/v1/support/attachments/ATT-001/retention/hold")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request))
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.retentionHold").value(true))
                .andExpect(jsonPath("$.retentionHoldReason").value("Legal hold investigation"));
    }

    @Test
    @DisplayName("POST /api/v1/support/retention/evaluate runs batch expiry evaluation")
    void evaluateExpiry_returnsBatchResult() throws Exception {
        when(evidenceRetentionService.evaluateAndProcessRetentionExpiry(anyInt(), any()))
                .thenReturn(RetentionEvaluationBatchResult.builder()
                        .evaluatedCount(15)
                        .deletedCount(10)
                        .holdProtectedCount(5)
                        .failedCount(0)
                        .build());

        mockMvc.perform(post("/api/v1/support/retention/evaluate?batchLimit=50")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.evaluatedCount").value(15))
                .andExpect(jsonPath("$.deletedCount").value(10))
                .andExpect(jsonPath("$.holdProtectedCount").value(5));
    }
}
