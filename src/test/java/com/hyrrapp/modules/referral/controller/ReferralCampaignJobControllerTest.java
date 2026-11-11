package com.hyrrapp.modules.referral.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.exception.GlobalExceptionHandler;
import com.hyrrapp.modules.referral.dto.*;
import com.hyrrapp.modules.referral.exception.ReferralAccessDeniedException;
import com.hyrrapp.modules.referral.exception.ReferralNotFoundException;
import com.hyrrapp.modules.referral.model.ReferralCampaignJobStatus;
import com.hyrrapp.modules.referral.service.ReferralCampaignJobService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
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
@DisplayName("Module 11: Referral Campaign Job Controller Tests")
class ReferralCampaignJobControllerTest {

    @Mock
    private ReferralCampaignJobService campaignJobService;

    private MockMvc mockMvc;
    private ObjectMapper objectMapper;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        objectMapper.findAndRegisterModules();

        ReferralCampaignJobController controller = new ReferralCampaignJobController(campaignJobService);
        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new GlobalExceptionHandler())
                .setCustomArgumentResolvers(new PageableHandlerMethodArgumentResolver())
                .build();
    }

    @Test
    @DisplayName("GET /api/v1/referrals/campaigns/{id}/jobs returns 200 with associated jobs")
    void shouldGetAssociatedJobs() throws Exception {
        ReferralCampaignJobDto jobDto = ReferralCampaignJobDto.builder()
                .id(1L)
                .campaignId(100L)
                .jobId(501L)
                .companyId(101L)
                .jobTitle("Principal Cloud Architect")
                .jobDepartment("Infrastructure")
                .jobStatus("ACTIVE")
                .associationStatus(ReferralCampaignJobStatus.ACTIVE)
                .displayPriority(10)
                .eligibleForReferral(true)
                .build();

        when(campaignJobService.getAssociatedJobs(any(), any(), eq(100L), any()))
                .thenReturn(List.of(jobDto));

        mockMvc.perform(get("/api/v1/referrals/campaigns/100/jobs")
                        .param("companyId", "101"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data[0].id").value(1))
                .andExpect(jsonPath("$.data[0].jobId").value(501))
                .andExpect(jsonPath("$.data[0].jobTitle").value("Principal Cloud Architect"))
                .andExpect(jsonPath("$.data[0].associationStatus").value("ACTIVE"));
    }

    @Test
    @DisplayName("POST /api/v1/referrals/campaigns/{id}/jobs associates job and returns 201")
    void shouldAssociateJob() throws Exception {
        AssociateJobToCampaignRequest request = AssociateJobToCampaignRequest.builder()
                .jobId(501L)
                .displayPriority(5)
                .customNotes("Key executive search role")
                .build();

        ReferralCampaignJobDto created = ReferralCampaignJobDto.builder()
                .id(2L)
                .campaignId(100L)
                .jobId(501L)
                .companyId(101L)
                .jobTitle("Principal Cloud Architect")
                .associationStatus(ReferralCampaignJobStatus.ACTIVE)
                .displayPriority(5)
                .customNotes("Key executive search role")
                .createdAt(LocalDateTime.now())
                .build();

        when(campaignJobService.associateJob(any(), any(), eq(100L), any(AssociateJobToCampaignRequest.class)))
                .thenReturn(created);

        mockMvc.perform(post("/api/v1/referrals/campaigns/100/jobs")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.id").value(2))
                .andExpect(jsonPath("$.data.jobId").value(501))
                .andExpect(jsonPath("$.data.associationStatus").value("ACTIVE"));
    }

    @Test
    @DisplayName("PUT /api/v1/referrals/campaigns/{id}/jobs/{jobId} updates association and returns 200")
    void shouldUpdateJobAssociation() throws Exception {
        UpdateCampaignJobRequest request = UpdateCampaignJobRequest.builder()
                .displayPriority(20)
                .customNotes("Boosted visibility")
                .build();

        ReferralCampaignJobDto updated = ReferralCampaignJobDto.builder()
                .id(2L)
                .campaignId(100L)
                .jobId(501L)
                .displayPriority(20)
                .customNotes("Boosted visibility")
                .associationStatus(ReferralCampaignJobStatus.ACTIVE)
                .build();

        when(campaignJobService.updateJobAssociation(any(), any(), eq(100L), eq(501L), any(UpdateCampaignJobRequest.class)))
                .thenReturn(updated);

        mockMvc.perform(put("/api/v1/referrals/campaigns/100/jobs/501")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.displayPriority").value(20))
                .andExpect(jsonPath("$.data.customNotes").value("Boosted visibility"));
    }

    @Test
    @DisplayName("DELETE /api/v1/referrals/campaigns/{id}/jobs/{jobId} removes association and returns 200")
    void shouldRemoveJobAssociation() throws Exception {
        ReferralCampaignJobDto removed = ReferralCampaignJobDto.builder()
                .id(2L)
                .campaignId(100L)
                .jobId(501L)
                .associationStatus(ReferralCampaignJobStatus.REMOVED)
                .build();

        when(campaignJobService.removeJobAssociation(any(), any(), eq(100L), eq(501L)))
                .thenReturn(removed);

        mockMvc.perform(delete("/api/v1/referrals/campaigns/100/jobs/501"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.associationStatus").value("REMOVED"));
    }

    @Test
    @DisplayName("GET /api/v1/referrals/campaigns/{id}/available-jobs returns page of company jobs")
    void shouldSearchAvailableJobs() throws Exception {
        AvailableJobSummaryDto availableJob = AvailableJobSummaryDto.builder()
                .jobId(502L)
                .title("Frontend Lead")
                .department("Engineering")
                .location("Remote")
                .status("ACTIVE")
                .eligibleForReferral(true)
                .alreadyAssociated(false)
                .build();

        when(campaignJobService.searchAvailableJobs(any(), any(), eq(100L), any(), any()))
                .thenReturn(new PageImpl<>(List.of(availableJob), PageRequest.of(0, 10), 1));

        mockMvc.perform(get("/api/v1/referrals/campaigns/100/available-jobs")
                        .param("query", "Frontend"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.content[0].jobId").value(502))
                .andExpect(jsonPath("$.data.content[0].title").value("Frontend Lead"))
                .andExpect(jsonPath("$.data.content[0].alreadyAssociated").value(false));
    }

    @Test
    @DisplayName("POST /api/v1/referrals/campaigns/{id}/jobs returns 403 on cross-tenant access violation")
    void shouldReturn403OnCrossTenantAccess() throws Exception {
        AssociateJobToCampaignRequest request = AssociateJobToCampaignRequest.builder()
                .jobId(999L)
                .build();

        when(campaignJobService.associateJob(any(), any(), eq(100L), any()))
                .thenThrow(new ReferralAccessDeniedException("Cross-tenant access violation"));

        mockMvc.perform(post("/api/v1/referrals/campaigns/100/jobs")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.success").value(false));
    }

    @Test
    @DisplayName("GET /api/v1/referrals/campaigns/{id}/jobs returns 404 when campaign not found")
    void shouldReturn404WhenCampaignNotFound() throws Exception {
        when(campaignJobService.getAssociatedJobs(any(), any(), eq(999L), any()))
                .thenThrow(new ReferralNotFoundException("Campaign not found with ID: 999"));

        mockMvc.perform(get("/api/v1/referrals/campaigns/999/jobs"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.success").value(false));
    }
}

