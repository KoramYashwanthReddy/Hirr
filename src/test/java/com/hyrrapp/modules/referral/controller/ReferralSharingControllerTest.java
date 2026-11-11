package com.hyrrapp.modules.referral.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.hyrrapp.common.exception.GlobalExceptionHandler;
import com.hyrrapp.modules.referral.dto.*;
import com.hyrrapp.modules.referral.exception.ReferralAccessDeniedException;
import com.hyrrapp.modules.referral.exception.ReferralNotFoundException;
import com.hyrrapp.modules.referral.model.ShareInteractionOutcome;
import com.hyrrapp.modules.referral.model.SharingChannel;
import com.hyrrapp.modules.referral.model.TokenScope;
import com.hyrrapp.modules.referral.model.TokenStatus;
import com.hyrrapp.modules.referral.service.ReferralSharingService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Module 15: Referral Sharing Controller Tests")
class ReferralSharingControllerTest {

    @Mock
    private ReferralSharingService sharingService;

    private MockMvc mockMvc;
    private ObjectMapper objectMapper;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        objectMapper.registerModule(new JavaTimeModule());

        ReferralSharingController controller = new ReferralSharingController(sharingService);
        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    @DisplayName("GET /api/v1/referrals/shareable-links - Returns 200 OK with shareable links")
    void testGetShareableLinksSuccess() throws Exception {
        ShareableReferralLinkDto linkDto = ShareableReferralLinkDto.builder()
                .tokenId(101L)
                .tokenValue("ref_test1234567890abcdef1234567890")
                .maskedToken("ref_test...890")
                .companyId(1L)
                .campaignId(10L)
                .campaignName("Engineering Hiring Drive")
                .canonicalUrl("http://localhost:8080/apply?ref=ref_test1234567890abcdef1234567890")
                .tokenScope(TokenScope.CAMPAIGN)
                .status(TokenStatus.ACTIVE)
                .shareable(true)
                .supportedChannels(List.of(SharingChannel.COPY_LINK, SharingChannel.WHATSAPP))
                .build();

        when(sharingService.getShareableLinks(any(), eq(1L), any(), any()))
                .thenReturn(List.of(linkDto));

        mockMvc.perform(get("/api/v1/referrals/shareable-links")
                        .param("companyId", "1")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data[0].tokenId").value(101))
                .andExpect(jsonPath("$.data[0].shareable").value(true))
                .andExpect(jsonPath("$.data[0].canonicalUrl").value("http://localhost:8080/apply?ref=ref_test1234567890abcdef1234567890"));
    }

    @Test
    @DisplayName("GET /api/v1/referrals/tokens/{tokenId}/sharing-payload - Returns 200 OK with channel links")
    void testGetSharingPayloadSuccess() throws Exception {
        ReferralSharingPayloadDto payloadDto = ReferralSharingPayloadDto.builder()
                .tokenId(101L)
                .tokenValue("ref_test1234567890abcdef1234567890")
                .canonicalUrl("http://localhost:8080/apply?ref=ref_test1234567890abcdef1234567890")
                .companyId(1L)
                .companyDisplayName("Acme Corp")
                .campaignId(10L)
                .campaignName("Q4 Engineering Hiring")
                .suggestedSubject("Career Opportunity at Acme Corp")
                .suggestedMessage("Hi! Apply through my referral link: http://localhost:8080/apply?ref=ref_test1234567890abcdef1234567890")
                .channelUrls(Map.of(
                        "whatsapp", "https://api.whatsapp.com/send?text=test",
                        "telegram", "https://t.me/share/url?url=test"
                ))
                .shareable(true)
                .build();

        when(sharingService.getSharingPayload(any(), eq(1L), eq(101L)))
                .thenReturn(payloadDto);

        mockMvc.perform(get("/api/v1/referrals/tokens/101/sharing-payload")
                        .param("companyId", "1")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.tokenId").value(101))
                .andExpect(jsonPath("$.data.companyDisplayName").value("Acme Corp"))
                .andExpect(jsonPath("$.data.channelUrls.whatsapp").value("https://api.whatsapp.com/send?text=test"));
    }

    @Test
    @DisplayName("GET /api/v1/referrals/tokens/{tokenId}/sharing-payload - 404 when token not found")
    void testGetSharingPayloadNotFound() throws Exception {
        when(sharingService.getSharingPayload(any(), any(), eq(999L)))
                .thenThrow(new ReferralNotFoundException("Referral token not found with ID: 999"));

        mockMvc.perform(get("/api/v1/referrals/tokens/999/sharing-payload")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.message").value("Referral token not found with ID: 999"));
    }

    @Test
    @DisplayName("POST /api/v1/referrals/tokens/{tokenId}/share-interactions - Returns 201 Created")
    void testRecordShareInteractionSuccess() throws Exception {
        RecordShareInteractionRequest request = RecordShareInteractionRequest.builder()
                .channel(SharingChannel.WHATSAPP)
                .outcome(ShareInteractionOutcome.HANDOFF_INITIATED)
                .idempotencyKey("idem-12345")
                .build();

        ReferralShareInteractionDto responseDto = ReferralShareInteractionDto.builder()
                .id(501L)
                .tokenId(101L)
                .companyId(1L)
                .campaignId(10L)
                .actorUserId(99L)
                .channel(SharingChannel.WHATSAPP)
                .outcome(ShareInteractionOutcome.HANDOFF_INITIATED)
                .idempotencyKey("idem-12345")
                .createdAt(LocalDateTime.now())
                .build();

        when(sharingService.recordShareInteraction(any(), eq(1L), eq(101L), any(), any(), any()))
                .thenReturn(responseDto);

        mockMvc.perform(post("/api/v1/referrals/tokens/101/share-interactions")
                        .param("companyId", "1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.id").value(501))
                .andExpect(jsonPath("$.data.channel").value("WHATSAPP"))
                .andExpect(jsonPath("$.data.outcome").value("HANDOFF_INITIATED"));
    }

    @Test
    @DisplayName("POST /api/v1/referrals/tokens/{tokenId}/share-interactions - 400 Bad Request on invalid request")
    void testRecordShareInteractionValidationFailure() throws Exception {
        RecordShareInteractionRequest invalidRequest = new RecordShareInteractionRequest(); // missing channel and outcome

        mockMvc.perform(post("/api/v1/referrals/tokens/101/share-interactions")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalidRequest)))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("GET /api/v1/referrals/tokens/{tokenId}/share-interactions/summary - Returns 200 OK with summary counts")
    void testGetShareInteractionSummarySuccess() throws Exception {
        ShareInteractionSummaryDto summaryDto = ShareInteractionSummaryDto.builder()
                .tokenId(101L)
                .totalInteractions(5L)
                .channelCounts(Map.of(
                        SharingChannel.COPY_LINK, 2L,
                        SharingChannel.WHATSAPP, 3L
                ))
                .outcomeCounts(Map.of(
                        ShareInteractionOutcome.COPIED, 2L,
                        ShareInteractionOutcome.HANDOFF_INITIATED, 3L
                ))
                .lastInteractedAt(LocalDateTime.now())
                .build();

        when(sharingService.getShareInteractionSummary(any(), eq(1L), eq(101L)))
                .thenReturn(summaryDto);

        mockMvc.perform(get("/api/v1/referrals/tokens/101/share-interactions/summary")
                        .param("companyId", "1")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.totalInteractions").value(5))
                .andExpect(jsonPath("$.data.channelCounts.WHATSAPP").value(3));
    }
}
