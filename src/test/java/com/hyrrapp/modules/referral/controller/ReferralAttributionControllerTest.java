package com.hyrrapp.modules.referral.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.hyrrapp.common.exception.GlobalExceptionHandler;
import com.hyrrapp.modules.referral.dto.*;
import com.hyrrapp.modules.referral.model.AttributionOutcome;
import com.hyrrapp.modules.referral.model.AttributionScope;
import com.hyrrapp.modules.referral.model.AttributionStatus;
import com.hyrrapp.modules.referral.model.TokenScope;
import com.hyrrapp.modules.referral.service.ReferralAttributionService;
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

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Module 16: Referral Attribution Controller MockMvc Tests")
class ReferralAttributionControllerTest {

    @Mock
    private ReferralAttributionService attributionService;

    private MockMvc mockMvc;
    private ObjectMapper objectMapper;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        objectMapper.registerModule(new JavaTimeModule());

        ReferralAttributionController controller = new ReferralAttributionController(attributionService);
        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    @DisplayName("GET /r/{token} - Should return JSON token resolution when requested with format=json")
    void shouldResolveTokenAsJson() throws Exception {
        PublicReferralTokenResolutionDto resolution = PublicReferralTokenResolutionDto.builder()
                .tokenValue("ref_abc123")
                .campaignId(10L)
                .campaignName("Engineering Referral")
                .jobId(300L)
                .jobTitle("Senior Backend Engineer")
                .tokenScope(TokenScope.JOB_SPECIFIC)
                .active(true)
                .valid(true)
                .status("ACTIVE")
                .build();

        when(attributionService.resolveLandingToken("ref_abc123")).thenReturn(resolution);

        mockMvc.perform(get("/r/ref_abc123")
                        .param("format", "json")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.tokenValue").value("ref_abc123"))
                .andExpect(jsonPath("$.data.valid").value(true))
                .andExpect(jsonPath("$.data.jobId").value(300));
    }

    @Test
    @DisplayName("GET /r/{token} - Should redirect browser to job posting with ref query param")
    void shouldRedirectBrowserToJobPosting() throws Exception {
        PublicReferralTokenResolutionDto resolution = PublicReferralTokenResolutionDto.builder()
                .tokenValue("ref_abc123")
                .jobId(300L)
                .valid(true)
                .active(true)
                .build();

        when(attributionService.resolveLandingToken("ref_abc123")).thenReturn(resolution);

        mockMvc.perform(get("/r/ref_abc123")
                        .accept(MediaType.TEXT_HTML))
                .andExpect(status().isFound())
                .andExpect(header().string("Location", "/jobs/300?ref=ref_abc123"));
    }

    @Test
    @DisplayName("POST /api/v1/referrals/attributions/establish - Should establish first-touch attribution")
    void shouldEstablishAttribution() throws Exception {
        ReferralAttributionDto attrDto = ReferralAttributionDto.builder()
                .id(1L)
                .companyId(1L)
                .campaignId(10L)
                .jobId(300L)
                .referrerUserId(100L)
                .candidateUserId(200L)
                .attributionScope(AttributionScope.JOB_SPECIFIC)
                .status(AttributionStatus.ATTRIBUTED)
                .build();

        AttributionEstablishmentResultDto resultDto = AttributionEstablishmentResultDto.builder()
                .outcome(AttributionOutcome.NEWLY_ESTABLISHED)
                .message("First-touch referral attribution successfully established")
                .attribution(attrDto)
                .firstInteractionAt(LocalDateTime.now())
                .build();

        when(attributionService.establishAttribution(any(), any(EstablishAttributionRequest.class)))
                .thenReturn(resultDto);

        EstablishAttributionRequest request = EstablishAttributionRequest.builder()
                .referralToken("ref_abc123")
                .candidateEmail("charlie@applicant.com")
                .build();

        mockMvc.perform(post("/api/v1/referrals/attributions/establish")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.outcome").value("NEWLY_ESTABLISHED"))
                .andExpect(jsonPath("$.data.attribution.referrerUserId").value(100))
                .andExpect(jsonPath("$.data.attribution.candidateUserId").value(200));
    }

    @Test
    @DisplayName("POST /api/v1/referrals/attributions/associate-application - Should associate application with attribution")
    void shouldAssociateApplication() throws Exception {
        ReferralAttributionDto attrDto = ReferralAttributionDto.builder()
                .id(1L)
                .companyId(1L)
                .jobId(300L)
                .jobApplicationId(9001L)
                .applicationAssociated(true)
                .status(AttributionStatus.ATTRIBUTED)
                .build();

        when(attributionService.associateApplication(any(), any(), eq(300L), eq(9001L), any()))
                .thenReturn(attrDto);

        AssociateApplicationRequest request = AssociateApplicationRequest.builder()
                .applicationId(9001L)
                .jobId(300L)
                .build();

        mockMvc.perform(post("/api/v1/referrals/attributions/associate-application")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.jobApplicationId").value(9001))
                .andExpect(jsonPath("$.data.applicationAssociated").value(true));
    }

    @Test
    @DisplayName("GET /api/v1/referrals/attributions/me - Should return candidate attributions")
    void shouldGetMyAttributions() throws Exception {
        CandidateAttributionSummaryDto summary = CandidateAttributionSummaryDto.builder()
                .attributionId(1L)
                .companyId(1L)
                .companyName("Acme Corp")
                .campaignId(10L)
                .campaignName("Engineering Campaign")
                .jobId(300L)
                .jobTitle("Backend Engineer")
                .status(AttributionStatus.ATTRIBUTED)
                .build();

        when(attributionService.getMyAttributions(any())).thenReturn(List.of(summary));

        mockMvc.perform(get("/api/v1/referrals/attributions/me"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data[0].attributionId").value(1))
                .andExpect(jsonPath("$.data[0].companyName").value("Acme Corp"));
    }

    @Test
    @DisplayName("GET /api/v1/referrals/attributions - Should return company-scoped attributions")
    void shouldGetCompanyAttributions() throws Exception {
        ReferralAttributionDto attrDto = ReferralAttributionDto.builder()
                .id(1L)
                .companyId(1L)
                .campaignId(10L)
                .jobId(300L)
                .referrerUserId(100L)
                .status(AttributionStatus.ATTRIBUTED)
                .build();

        when(attributionService.getCompanyAttributions(any(), eq(1L), any(), any(), any(), any()))
                .thenReturn(List.of(attrDto));

        mockMvc.perform(get("/api/v1/referrals/attributions")
                        .param("companyId", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data[0].id").value(1))
                .andExpect(jsonPath("$.data[0].companyId").value(1));
    }
}
