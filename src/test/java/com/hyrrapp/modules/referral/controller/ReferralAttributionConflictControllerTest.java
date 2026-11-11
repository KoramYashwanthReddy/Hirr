package com.hyrrapp.modules.referral.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.hyrrapp.common.exception.GlobalExceptionHandler;
import com.hyrrapp.modules.referral.dto.*;
import com.hyrrapp.modules.referral.model.ConflictClassification;
import com.hyrrapp.modules.referral.model.ConflictResolutionDecision;
import com.hyrrapp.modules.referral.model.ConflictStatus;
import com.hyrrapp.modules.referral.model.ReferralInteractionOutcome;
import com.hyrrapp.modules.referral.model.ReferralInteractionType;
import com.hyrrapp.modules.referral.service.ReferralAttributionConflictService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableHandlerMethodArgumentResolver;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.LocalDateTime;
import java.util.List;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Module 17: Referral Attribution Conflict Controller MockMvc Tests")
class ReferralAttributionConflictControllerTest {

    @Mock
    private ReferralAttributionConflictService conflictService;

    private MockMvc mockMvc;
    private ObjectMapper objectMapper;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        objectMapper.registerModule(new JavaTimeModule());

        ReferralAttributionConflictController controller = new ReferralAttributionConflictController(conflictService);
        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setCustomArgumentResolvers(new PageableHandlerMethodArgumentResolver())
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    @DisplayName("GET /api/v1/referrals/attribution-conflicts - Should return paged list of conflicts")
    void shouldReturnCompanyConflicts() throws Exception {
        AttributionConflictDto conflictDto = AttributionConflictDto.builder()
                .id(901L)
                .companyId(1L)
                .attributionId(50L)
                .campaignId(10L)
                .campaignName("Engineering Hiring")
                .jobId(300L)
                .jobTitle("Backend Engineer")
                .existingReferrerUserId(100L)
                .competingReferrerUserId(200L)
                .conflictClassification(ConflictClassification.COMPETING_REFERRER)
                .status(ConflictStatus.PENDING_REVIEW)
                .resolutionDecision(ConflictResolutionDecision.PRESERVE_EXISTING)
                .createdAt(LocalDateTime.now())
                .build();

        when(conflictService.getCompanyConflicts(any(), eq(1L), any(), any(), any(), any(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(conflictDto), PageRequest.of(0, 10), 1));

        mockMvc.perform(get("/api/v1/referrals/attribution-conflicts")
                        .param("companyId", "1")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.content[0].id").value(901))
                .andExpect(jsonPath("$.data.content[0].conflictClassification").value("COMPETING_REFERRER"))
                .andExpect(jsonPath("$.data.content[0].status").value("PENDING_REVIEW"));
    }

    @Test
    @DisplayName("GET /api/v1/referrals/attribution-conflicts/{conflictId} - Should return conflict detail")
    void shouldReturnConflictDetailById() throws Exception {
        AttributionConflictDto conflictDto = AttributionConflictDto.builder()
                .id(901L)
                .companyId(1L)
                .attributionId(50L)
                .existingReferrerUserId(100L)
                .competingReferrerUserId(200L)
                .conflictClassification(ConflictClassification.COMPETING_REFERRER)
                .status(ConflictStatus.PENDING_REVIEW)
                .build();

        when(conflictService.getConflictById(any(), eq(1L), eq(901L))).thenReturn(conflictDto);

        mockMvc.perform(get("/api/v1/referrals/attribution-conflicts/901")
                        .param("companyId", "1")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.id").value(901))
                .andExpect(jsonPath("$.data.existingReferrerUserId").value(100));
    }

    @Test
    @DisplayName("POST /api/v1/referrals/attribution-conflicts/{conflictId}/resolve - Should resolve conflict")
    void shouldResolveConflict() throws Exception {
        ResolveAttributionConflictRequest request = ResolveAttributionConflictRequest.builder()
                .decision(ConflictResolutionDecision.PRESERVE_EXISTING)
                .reasonCode("FIRST_TOUCH_VERIFIED")
                .justification("First touch interaction verified; original referrer maintained")
                .expectedVersion(0L)
                .build();

        AttributionConflictResolutionResultDto resultDto = AttributionConflictResolutionResultDto.builder()
                .conflictId(901L)
                .attributionId(50L)
                .status(ConflictStatus.RESOLVED)
                .decision(ConflictResolutionDecision.PRESERVE_EXISTING)
                .reasonCode("FIRST_TOUCH_VERIFIED")
                .message("Conflict successfully resolved with decision: PRESERVE_EXISTING")
                .resolvedByUserId(1L)
                .resolvedAt(LocalDateTime.now())
                .build();

        when(conflictService.resolveConflict(any(), eq(1L), eq(901L), any(ResolveAttributionConflictRequest.class)))
                .thenReturn(resultDto);

        mockMvc.perform(post("/api/v1/referrals/attribution-conflicts/901/resolve")
                        .param("companyId", "1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.conflictId").value(901))
                .andExpect(jsonPath("$.data.status").value("RESOLVED"))
                .andExpect(jsonPath("$.data.decision").value("PRESERVE_EXISTING"));
    }

    @Test
    @DisplayName("POST /api/v1/referrals/attributions/{id}/correct - Should apply authorized correction")
    void shouldCorrectAttribution() throws Exception {
        AttributionCorrectionRequest request = AttributionCorrectionRequest.builder()
                .newReferrerUserId(200L)
                .reasonCode("ADMIN_CORRECTION")
                .justification("Executive management approved attribution reassignment")
                .expectedVersion(0L)
                .build();

        ReferralAttributionDto dto = ReferralAttributionDto.builder()
                .id(50L)
                .companyId(1L)
                .referrerUserId(200L)
                .candidateUserId(300L)
                .build();

        when(conflictService.correctAttribution(any(), eq(1L), eq(50L), any(AttributionCorrectionRequest.class)))
                .thenReturn(dto);

        mockMvc.perform(post("/api/v1/referrals/attributions/50/correct")
                        .param("companyId", "1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.id").value(50))
                .andExpect(jsonPath("$.data.referrerUserId").value(200));
    }

    @Test
    @DisplayName("GET /api/v1/referrals/attribution-interactions - Should return interaction history")
    void shouldReturnCompanyInteractions() throws Exception {
        ReferralInteractionDto interactionDto = ReferralInteractionDto.builder()
                .id(801L)
                .companyId(1L)
                .campaignId(10L)
                .tokenId(1001L)
                .referrerUserId(100L)
                .interactionType(ReferralInteractionType.REFERRAL_LINK_VISITED)
                .interactionOutcome(ReferralInteractionOutcome.PROCESSED)
                .createdAt(LocalDateTime.now())
                .build();

        when(conflictService.getCompanyInteractions(any(), eq(1L), any(), any(), any(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(interactionDto), PageRequest.of(0, 10), 1));

        mockMvc.perform(get("/api/v1/referrals/attribution-interactions")
                        .param("companyId", "1")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.content[0].id").value(801))
                .andExpect(jsonPath("$.data.content[0].interactionType").value("REFERRAL_LINK_VISITED"));
    }
}
