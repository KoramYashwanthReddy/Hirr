package com.hyrrapp.modules.resumeintelligence.candidate;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.candidate.dto.CandidateResumeDto;
import com.hyrrapp.modules.resumeintelligence.candidate.controller.CandidateResumeIntelligenceController;
import com.hyrrapp.modules.resumeintelligence.candidate.dto.CandidateResumeIntelligenceDashboardDto;
import com.hyrrapp.modules.resumeintelligence.candidate.dto.ResumeIntelligenceDetailDto;
import com.hyrrapp.modules.resumeintelligence.candidate.dto.ResumeIntelligenceSummaryItemDto;
import com.hyrrapp.modules.resumeintelligence.candidate.service.CandidateResumeIntelligenceService;
import com.hyrrapp.modules.resumeintelligence.orchestration.dto.ResumeProcessingJobDto;
import com.hyrrapp.modules.resumeintelligence.orchestration.enums.ProcessingJobStatus;
import com.hyrrapp.modules.resumeintelligence.review.dto.ApproveReviewRequest;
import com.hyrrapp.modules.resumeintelligence.review.dto.ResumeStagingProfileDto;
import com.hyrrapp.modules.resumeintelligence.review.dto.SaveReviewDraftRequest;
import com.hyrrapp.modules.resumeintelligence.review.dto.SubmitReviewRequest;
import com.hyrrapp.modules.resumeintelligence.review.enums.ReviewWorkflowStatus;
import com.hyrrapp.modules.resumeintelligence.review.service.ResumeExtractionStagingService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("Module 19: Candidate Resume Intelligence Controller Unit Tests")
class CandidateResumeIntelligenceControllerTest {

    @Mock
    private CandidateResumeIntelligenceService intelligenceService;

    @Mock
    private ObjectProvider<ResumeExtractionStagingService> stagingServiceProvider;
    @Mock
    private ResumeExtractionStagingService stagingService;

    private CandidateResumeIntelligenceController controller;
    private UserPrincipal principal;

    @BeforeEach
    void setUp() {
        when(stagingServiceProvider.getIfAvailable()).thenReturn(stagingService);
        controller = new CandidateResumeIntelligenceController(intelligenceService, stagingServiceProvider);

        User user = User.builder().id(101L).email("cand@example.com").role(Role.USER).build();
        principal = UserPrincipal.create(user);
    }

    @Test
    @DisplayName("getDashboard: Returns 200 OK with dashboard metrics and resume list")
    void testGetDashboard_Success() {
        CandidateResumeIntelligenceDashboardDto dto = CandidateResumeIntelligenceDashboardDto.builder()
                .totalResumes(2)
                .completedResumes(1)
                .processingResumes(1)
                .awaitingReviewResumes(1)
                .resumes(List.of(
                        ResumeIntelligenceSummaryItemDto.builder().id(501L).filename("cv.pdf").processingStatus("COMPLETED").build()
                ))
                .build();

        when(intelligenceService.getDashboard(principal)).thenReturn(dto);

        ResponseEntity<ApiResponse<CandidateResumeIntelligenceDashboardDto>> response = controller.getDashboard(principal);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().isSuccess()).isTrue();
        assertThat(response.getBody().getData().getTotalResumes()).isEqualTo(2);
    }

    @Test
    @DisplayName("getResumeIntelligenceDetail: Returns 200 OK with aggregated intelligence detail")
    void testGetResumeIntelligenceDetail_Success() {
        ResumeIntelligenceDetailDto detail = ResumeIntelligenceDetailDto.builder()
                .resume(CandidateResumeDto.builder().id(501L).originalFilename("cv.pdf").build())
                .canRetry(false)
                .build();

        when(intelligenceService.getResumeIntelligenceDetail(principal, 501L)).thenReturn(detail);

        ResponseEntity<ApiResponse<ResumeIntelligenceDetailDto>> response = controller.getResumeIntelligenceDetail(principal, 501L);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().isSuccess()).isTrue();
        assertThat(response.getBody().getData().getResume().getId()).isEqualTo(501L);
    }

    @Test
    @DisplayName("retryProcessing: Returns 200 OK with updated processing job")
    void testRetryProcessing_Success() {
        ResumeProcessingJobDto job = ResumeProcessingJobDto.builder()
                .id(999L)
                .documentId(501L)
                .status(ProcessingJobStatus.QUEUED)
                .build();

        when(intelligenceService.retryProcessing(principal, 501L)).thenReturn(job);

        ResponseEntity<ApiResponse<ResumeProcessingJobDto>> response = controller.retryProcessing(principal, 501L);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getData().getStatus()).isEqualTo(ProcessingJobStatus.QUEUED);
    }

    @Test
    @DisplayName("createOrGetStaging: Delegates to Module 15 Staging Service")
    void testCreateOrGetStaging_Success() {
        ResumeStagingProfileDto staging = ResumeStagingProfileDto.builder()
                .id(301L)
                .status(ReviewWorkflowStatus.PENDING_REVIEW)
                .build();

        when(stagingService.createOrGetStaging(principal, 501L)).thenReturn(staging);

        ResponseEntity<ApiResponse<ResumeStagingProfileDto>> response = controller.createOrGetStaging(principal, 501L);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody().getData().getId()).isEqualTo(301L);
    }

    @Test
    @DisplayName("approveReview: Delegates to Module 15 Staging Service and approves review")
    void testApproveReview_Success() {
        ApproveReviewRequest req = ApproveReviewRequest.builder().notes("Approved all").build();
        ResumeStagingProfileDto approved = ResumeStagingProfileDto.builder()
                .id(301L)
                .status(ReviewWorkflowStatus.APPROVED)
                .build();

        when(stagingService.approveReview(eq(principal), eq(301L), any())).thenReturn(approved);

        ResponseEntity<ApiResponse<ResumeStagingProfileDto>> response = controller.approveReview(principal, 301L, req);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody().getData().getStatus()).isEqualTo(ReviewWorkflowStatus.APPROVED);
    }
}

