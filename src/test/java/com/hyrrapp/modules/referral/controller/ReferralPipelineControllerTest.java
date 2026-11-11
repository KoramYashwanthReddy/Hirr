package com.hyrrapp.modules.referral.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.exception.GlobalExceptionHandler;
import com.hyrrapp.modules.application.entity.ApplicationStatus;
import com.hyrrapp.modules.referral.dto.RecruiterReferralPipelineDetailDto;
import com.hyrrapp.modules.referral.dto.RecruiterReferralPipelineItemDto;
import com.hyrrapp.modules.referral.dto.RecruiterReferralPipelineSummaryDto;
import com.hyrrapp.modules.referral.dto.ReferralPipelineTimelineEventDto;
import com.hyrrapp.modules.referral.exception.ReferralNotFoundException;
import com.hyrrapp.modules.referral.lifecycle.model.ReferralLifecycleState;
import com.hyrrapp.modules.referral.model.ReferralEligibilityStatus;
import com.hyrrapp.modules.referral.model.ReferralStatus;
import com.hyrrapp.modules.referral.service.ReferralPipelineService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Module 79: Referral Pipeline Controller Tests")
class ReferralPipelineControllerTest {

    @Mock
    private ReferralPipelineService pipelineService;

    private MockMvc mockMvc;
    private ObjectMapper objectMapper;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        objectMapper.findAndRegisterModules();

        ReferralPipelineController controller = new ReferralPipelineController(pipelineService);
        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    @DisplayName("GET /api/v1/referrals/pipeline/summary returns 200 with pipeline metrics")
    void shouldReturnPipelineSummary() throws Exception {
        RecruiterReferralPipelineSummaryDto summary = RecruiterReferralPipelineSummaryDto.builder()
                .companyId(10L)
                .totalReferrals(42)
                .awaitingReviewCount(12)
                .inEvaluationCount(20)
                .hiredCount(5)
                .terminalInactiveCount(5)
                .attentionRequiredCount(3)
                .recentUpdatesCount(8)
                .generatedAt(LocalDateTime.now())
                .build();

        when(pipelineService.getPipelineSummary(any(), eq(10L))).thenReturn(summary);

        mockMvc.perform(get("/api/v1/referrals/pipeline/summary")
                        .param("companyId", "10")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.companyId").value(10))
                .andExpect(jsonPath("$.data.totalReferrals").value(42))
                .andExpect(jsonPath("$.data.awaitingReviewCount").value(12))
                .andExpect(jsonPath("$.data.inEvaluationCount").value(20))
                .andExpect(jsonPath("$.data.hiredCount").value(5))
                .andExpect(jsonPath("$.data.attentionRequiredCount").value(3));
    }

    @Test
    @DisplayName("GET /api/v1/referrals/pipeline returns 200 with paginated referral items")
    void shouldListPipelineReferrals() throws Exception {
        RecruiterReferralPipelineItemDto item = RecruiterReferralPipelineItemDto.builder()
                .submissionId(101L)
                .companyId(10L)
                .candidateUserId(501L)
                .candidateName("Jane Doe")
                .candidateEmail("jane.doe@example.com")
                .jobId(201L)
                .jobTitle("Principal Engineer")
                .campaignId(301L)
                .campaignName("Q4 Tech Referral Campaign")
                .referrerUserId(401L)
                .referrerName("John Referrer")
                .referralStatus(ReferralStatus.ACCEPTED)
                .lifecycleStatus(ReferralLifecycleState.IN_RECRUITMENT)
                .referralStageLabel("In Recruitment")
                .eligibilityStatus(ReferralEligibilityStatus.ELIGIBLE)
                .jobApplicationId(601L)
                .applicationStatus(ApplicationStatus.INTERVIEW)
                .applicationStageLabel("Interview")
                .submittedAt(LocalDateTime.now().minusDays(3))
                .latestUpdateAt(LocalDateTime.now().minusHours(4))
                .isTerminal(false)
                .isHired(false)
                .attentionRequired(false)
                .build();

        when(pipelineService.listPipeline(any(), eq(10L), isNull(), isNull(), isNull(), eq("ALL"), eq(false), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(item), Pageable.ofSize(20), 1));

        mockMvc.perform(get("/api/v1/referrals/pipeline")
                        .param("companyId", "10")
                        .param("stage", "ALL")
                        .param("attentionOnly", "false")
                        .param("page", "0")
                        .param("size", "20")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.content[0].submissionId").value(101))
                .andExpect(jsonPath("$.data.content[0].candidateName").value("Jane Doe"))
                .andExpect(jsonPath("$.data.content[0].lifecycleStatus").value("IN_RECRUITMENT"))
                .andExpect(jsonPath("$.data.content[0].applicationStatus").value("INTERVIEW"))
                .andExpect(jsonPath("$.data.totalElements").value(1));
    }

    @Test
    @DisplayName("GET /api/v1/referrals/pipeline/{submissionId} returns 200 with referral detail")
    void shouldGetPipelineDetail() throws Exception {
        RecruiterReferralPipelineItemDto item = RecruiterReferralPipelineItemDto.builder()
                .submissionId(101L)
                .companyId(10L)
                .candidateName("Jane Doe")
                .candidateEmail("jane.doe@example.com")
                .jobId(201L)
                .jobTitle("Principal Engineer")
                .campaignId(301L)
                .campaignName("Q4 Tech Referral Campaign")
                .referrerUserId(401L)
                .referrerName("John Referrer")
                .referralStatus(ReferralStatus.ACCEPTED)
                .lifecycleStatus(ReferralLifecycleState.IN_RECRUITMENT)
                .referralStageLabel("In Recruitment")
                .eligibilityStatus(ReferralEligibilityStatus.ELIGIBLE)
                .jobApplicationId(601L)
                .applicationStatus(ApplicationStatus.INTERVIEW)
                .applicationStageLabel("Interview")
                .submittedAt(LocalDateTime.now().minusDays(5))
                .latestUpdateAt(LocalDateTime.now().minusHours(2))
                .build();

        ReferralPipelineTimelineEventDto event = ReferralPipelineTimelineEventDto.builder()
                .eventId("EVT-1")
                .sourceType("REFERRAL")
                .eventType("REFERRAL_SUBMITTED")
                .title("Referral Submitted")
                .description("Referral submitted for Jane Doe")
                .actorRole("REFERRER")
                .occurredAt(LocalDateTime.now().minusDays(5))
                .metadata(Map.of("submissionId", 101L))
                .build();

        RecruiterReferralPipelineDetailDto detail = RecruiterReferralPipelineDetailDto.builder()
                .referral(item)
                .assignedRecruiterId(701L)
                .assignedRecruiterName("Alice Recruiter")
                .nextAction("Technical Interview")
                .nextActionDueAt(LocalDateTime.now().plusDays(2))
                .timeline(List.of(event))
                .build();

        when(pipelineService.getPipelineDetail(any(), eq(10L), eq(101L))).thenReturn(detail);

        mockMvc.perform(get("/api/v1/referrals/pipeline/101")
                        .param("companyId", "10")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.referral.submissionId").value(101))
                .andExpect(jsonPath("$.data.assignedRecruiterName").value("Alice Recruiter"))
                .andExpect(jsonPath("$.data.nextAction").value("Technical Interview"))
                .andExpect(jsonPath("$.data.timeline[0].title").value("Referral Submitted"));
    }

    @Test
    @DisplayName("GET /api/v1/referrals/pipeline/{submissionId}/timeline returns 200 with chronological events")
    void shouldGetPipelineTimeline() throws Exception {
        ReferralPipelineTimelineEventDto event1 = ReferralPipelineTimelineEventDto.builder()
                .eventId("REF-1")
                .sourceType("REFERRAL")
                .eventType("REFERRAL_SUBMITTED")
                .title("Referral Submitted")
                .occurredAt(LocalDateTime.now().minusDays(3))
                .build();

        ReferralPipelineTimelineEventDto event2 = ReferralPipelineTimelineEventDto.builder()
                .eventId("APP-1")
                .sourceType("APPLICATION")
                .eventType("APPLICATION_STAGE_CHANGED")
                .title("Application Stage: Applied -> Interview")
                .occurredAt(LocalDateTime.now().minusDays(1))
                .build();

        when(pipelineService.getPipelineTimeline(any(), eq(10L), eq(101L))).thenReturn(List.of(event1, event2));

        mockMvc.perform(get("/api/v1/referrals/pipeline/101/timeline")
                        .param("companyId", "10")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data[0].eventId").value("REF-1"))
                .andExpect(jsonPath("$.data[1].eventId").value("APP-1"));
    }

    @Test
    @DisplayName("GET /api/v1/referrals/pipeline/{submissionId} throws 404 when not found")
    void shouldReturn404WhenNotFound() throws Exception {
        when(pipelineService.getPipelineDetail(any(), eq(10L), eq(999L)))
                .thenThrow(new ReferralNotFoundException("Referral submission not found with ID: 999"));

        mockMvc.perform(get("/api/v1/referrals/pipeline/999")
                        .param("companyId", "10")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.success").value(false));
    }
}

