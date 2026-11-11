package com.hyrrapp.modules.duplicate.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.duplicate.dto.*;
import com.hyrrapp.modules.duplicate.model.DuplicateConfidence;
import com.hyrrapp.modules.duplicate.model.DuplicateMatchCategory;
import com.hyrrapp.modules.duplicate.model.DuplicateSubjectType;
import com.hyrrapp.modules.duplicate.service.DuplicateDetectionService;
import com.hyrrapp.modules.resumeintelligence.duplicate.enums.DuplicateReviewStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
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

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class DuplicateDetectionControllerTest {

    private MockMvc mockMvc;

    @Mock
    private DuplicateDetectionService duplicateDetectionService;

    @InjectMocks
    private DuplicateDetectionController controller;

    private final ObjectMapper objectMapper = new ObjectMapper().findAndRegisterModules();

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setCustomArgumentResolvers(new PageableHandlerMethodArgumentResolver())
                .build();
    }

    @Test
    @DisplayName("POST /api/v1/candidates/{id}/duplicate-checks returns 200 with summary")
    void evaluateCandidateDuplicates_success() throws Exception {
        DuplicateDetectionSummaryDto summary = DuplicateDetectionSummaryDto.builder()
                .subjectType(DuplicateSubjectType.CANDIDATE)
                .subjectId(101L)
                .hasDuplicates(true)
                .primaryMatchCategory(DuplicateMatchCategory.EXACT_ACCOUNT_MATCH)
                .confidenceLevel(DuplicateConfidence.HIGH_CONFIDENCE)
                .confidenceScore(0.95)
                .overallClassification(DuplicateReviewStatus.POTENTIAL_DUPLICATE)
                .summary("Candidate match detected")
                .totalMatches(1)
                .totalFindings(1)
                .evaluationTimestamp(LocalDateTime.now())
                .build();

        when(duplicateDetectionService.evaluateCandidateDuplicates(any(), eq(101L), any(), any()))
                .thenReturn(summary);

        CandidateDuplicateCheckRequest request = CandidateDuplicateCheckRequest.builder()
                .companyId(1L)
                .correlationId("CORR-1")
                .build();

        mockMvc.perform(post("/api/v1/candidates/101/duplicate-checks")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.hasDuplicates").value(true))
                .andExpect(jsonPath("$.data.primaryMatchCategory").value("EXACT_ACCOUNT_MATCH"))
                .andExpect(jsonPath("$.data.confidenceLevel").value("HIGH_CONFIDENCE"));
    }

    @Test
    @DisplayName("GET /api/v1/candidates/{id}/duplicate-checks returns 200 with paginated cases")
    void getCandidateDuplicateResults_success() throws Exception {
        DuplicateDetectionCaseDto caseDto = DuplicateDetectionCaseDto.builder()
                .id(1L)
                .detectionReference("CASE-REF-101")
                .subjectType(DuplicateSubjectType.CANDIDATE)
                .subjectId(101L)
                .overallClassification(DuplicateReviewStatus.POTENTIAL_DUPLICATE)
                .confidenceLevel(DuplicateConfidence.HIGH_CONFIDENCE)
                .confidenceScore(0.90)
                .createdAt(LocalDateTime.now())
                .build();

        when(duplicateDetectionService.getCandidateDuplicateResults(any(), eq(101L), any()))
                .thenReturn(new PageImpl<>(List.of(caseDto), PageRequest.of(0, 10), 1));

        mockMvc.perform(get("/api/v1/candidates/101/duplicate-checks?page=0&size=10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.content[0].detectionReference").value("CASE-REF-101"))
                .andExpect(jsonPath("$.data.totalElements").value(1));
    }

    @Test
    @DisplayName("POST /api/v1/applications/duplicate-checks returns 200 with concurrency check")
    void evaluateApplicationDuplicates_success() throws Exception {
        DuplicateDetectionSummaryDto summary = DuplicateDetectionSummaryDto.builder()
                .subjectType(DuplicateSubjectType.JOB_APPLICATION)
                .subjectId(50L)
                .hasDuplicates(true)
                .primaryMatchCategory(DuplicateMatchCategory.ACTIVE_APPLICATION_DUPLICATE)
                .confidenceLevel(DuplicateConfidence.HIGH_CONFIDENCE)
                .confidenceScore(0.95)
                .overallClassification(DuplicateReviewStatus.CONFIRMED_DUPLICATE)
                .summary("Duplicate submission prevented")
                .totalMatches(1)
                .totalFindings(1)
                .evaluationTimestamp(LocalDateTime.now())
                .build();

        when(duplicateDetectionService.evaluateApplicationDuplicates(any(), any()))
                .thenReturn(summary);

        ApplicationDuplicateCheckRequest req = ApplicationDuplicateCheckRequest.builder()
                .candidateId(101L)
                .jobId(50L)
                .companyId(1L)
                .build();

        mockMvc.perform(post("/api/v1/applications/duplicate-checks")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.hasDuplicates").value(true))
                .andExpect(jsonPath("$.data.overallClassification").value("CONFIRMED_DUPLICATE"));
    }

    @Test
    @DisplayName("POST /api/v1/applications/duplicate-checks returns 400 when candidateId is missing")
    void evaluateApplicationDuplicates_missingCandidateId_returns400() throws Exception {
        ApplicationDuplicateCheckRequest req = ApplicationDuplicateCheckRequest.builder()
                .jobId(50L)
                .build();

        mockMvc.perform(post("/api/v1/applications/duplicate-checks")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("POST /api/v1/resumes/{id}/duplicate-checks returns 200 with fingerprint summary")
    void evaluateResumeDuplicates_success() throws Exception {
        DuplicateDetectionSummaryDto summary = DuplicateDetectionSummaryDto.builder()
                .subjectType(DuplicateSubjectType.RESUME)
                .subjectId(701L)
                .hasDuplicates(false)
                .confidenceLevel(DuplicateConfidence.NO_MATCH)
                .confidenceScore(0.0)
                .overallClassification(DuplicateReviewStatus.NOT_DUPLICATE)
                .summary("Clean resume")
                .totalMatches(0)
                .totalFindings(0)
                .evaluationTimestamp(LocalDateTime.now())
                .build();

        when(duplicateDetectionService.evaluateResumeDuplicates(any(), eq(701L), any(), any()))
                .thenReturn(summary);

        mockMvc.perform(post("/api/v1/resumes/701/duplicate-checks")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.hasDuplicates").value(false));
    }

    @Test
    @DisplayName("GET /api/v1/duplicate-findings/{id} returns 200 with atomic finding detail")
    void getDuplicateFindingDetails_success() throws Exception {
        DuplicateFindingDto finding = DuplicateFindingDto.builder()
                .id(99L)
                .caseId(10L)
                .matchId(5L)
                .reasonCode("EXACT_ACCOUNT_MATCH")
                .evidenceCategory("IDENTITY_ATTRIBUTE")
                .evidenceReference("CandidateId:202")
                .matchingMethod("EXACT_HASH")
                .explanation("Identical normalized email match")
                .confidenceContribution(0.95)
                .algorithmVersion("v1.0.0")
                .detectionTimestamp(LocalDateTime.now())
                .build();

        when(duplicateDetectionService.getDuplicateFindingDetails(any(), eq(99L)))
                .thenReturn(finding);

        mockMvc.perform(get("/api/v1/duplicate-findings/99"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.reasonCode").value("EXACT_ACCOUNT_MATCH"))
                .andExpect(jsonPath("$.data.matchingMethod").value("EXACT_HASH"));
    }

    @Test
    @DisplayName("GET /api/v1/companies/{id}/duplicate-detections returns 200 with overview")
    void getCompanyDuplicateOverview_success() throws Exception {
        CompanyDuplicateOverviewDto overview = CompanyDuplicateOverviewDto.builder()
                .companyId(1L)
                .totalCases(12)
                .pendingReviewCases(3)
                .confirmedDuplicateCases(4)
                .resolvedCases(5)
                .activeApplicationDuplicates(4)
                .resumeCollisions(2)
                .candidateProfileMatches(3)
                .recentCases(List.of())
                .build();

        when(duplicateDetectionService.getCompanyDuplicateOverview(any(), eq(1L), any(), any(), any()))
                .thenReturn(overview);

        mockMvc.perform(get("/api/v1/companies/1/duplicate-detections"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.totalCases").value(12))
                .andExpect(jsonPath("$.data.activeApplicationDuplicates").value(4));
    }
}

