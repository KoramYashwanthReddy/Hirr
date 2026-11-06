package com.hyrrapp.modules.resumeintelligence.orchestration;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.candidate.controller.CandidateResumeController;
import com.hyrrapp.modules.candidate.service.CandidateResumeService;
import com.hyrrapp.modules.resumeintelligence.orchestration.dto.ResumeProcessingAttemptDto;
import com.hyrrapp.modules.resumeintelligence.orchestration.dto.ResumeProcessingJobDto;
import com.hyrrapp.modules.resumeintelligence.orchestration.dto.ResumeProcessingStageDto;
import com.hyrrapp.modules.resumeintelligence.orchestration.enums.ProcessingJobStatus;
import com.hyrrapp.modules.resumeintelligence.orchestration.enums.ProcessingStageStatus;
import com.hyrrapp.modules.resumeintelligence.orchestration.enums.ProcessingStageType;
import com.hyrrapp.modules.resumeintelligence.orchestration.service.ResumeProcessingJobService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Module 14: Candidate Resume Processing Orchestration Controller Tests")
class ResumeProcessingControllerTest {

    @Mock
    private CandidateResumeService candidateResumeService;

    @Mock
    private ResumeProcessingJobService processingJobService;

    private CandidateResumeController controller;
    private UserPrincipal principal;

    @BeforeEach
    void setUp() {
        controller = new CandidateResumeController(candidateResumeService);
        controller.setProcessingJobService(processingJobService);

        User user = User.builder().id(12L).email("user@example.com").build();
        principal = UserPrincipal.create(user);
    }

    @Test
    @DisplayName("POST /me/resumes/{id}/processing-jobs initiates orchestration and returns 200 OK")
    void testStartJobEndpoint() {
        ResumeProcessingJobDto mockJob = ResumeProcessingJobDto.builder()
                .id(1L)
                .status(ProcessingJobStatus.QUEUED)
                .build();

        when(processingJobService.createOrGetJob(principal, 55L, "STANDARD_PIPELINE")).thenReturn(mockJob);

        ResponseEntity<ApiResponse<ResumeProcessingJobDto>> response = controller.startResumeProcessingJob(principal, 55L, "STANDARD_PIPELINE");

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getData().getStatus()).isEqualTo(ProcessingJobStatus.QUEUED);
        verify(processingJobService).createOrGetJob(principal, 55L, "STANDARD_PIPELINE");
    }

    @Test
    @DisplayName("GET /me/processing-jobs/{jobId} returns job details")
    void testGetJobEndpoint() {
        ResumeProcessingJobDto mockJob = ResumeProcessingJobDto.builder()
                .id(99L)
                .status(ProcessingJobStatus.RUNNING)
                .progressPercentage(60)
                .build();

        when(processingJobService.getJobById(principal, 99L)).thenReturn(mockJob);

        ResponseEntity<ApiResponse<ResumeProcessingJobDto>> response = controller.getResumeProcessingJob(principal, 99L);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getData().getProgressPercentage()).isEqualTo(60);
    }

    @Test
    @DisplayName("GET /me/processing-jobs/{jobId}/stages returns stage breakdown")
    void testGetStagesEndpoint() {
        ResumeProcessingStageDto s1 = ResumeProcessingStageDto.builder()
                .stageType(ProcessingStageType.INGESTION_VALIDATION)
                .status(ProcessingStageStatus.COMPLETED)
                .build();

        when(processingJobService.getStagesForJob(principal, 99L)).thenReturn(List.of(s1));

        ResponseEntity<ApiResponse<List<ResumeProcessingStageDto>>> response = controller.getResumeProcessingStages(principal, 99L);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody().getData()).hasSize(1);
        assertThat(response.getBody().getData().get(0).getStageType()).isEqualTo(ProcessingStageType.INGESTION_VALIDATION);
    }

    @Test
    @DisplayName("POST /me/processing-jobs/{jobId}/retry schedules retry")
    void testRetryJobEndpoint() {
        ResumeProcessingJobDto retried = ResumeProcessingJobDto.builder()
                .id(99L)
                .status(ProcessingJobStatus.QUEUED)
                .retryCount(1)
                .build();

        when(processingJobService.retryJob(principal, 99L)).thenReturn(retried);

        ResponseEntity<ApiResponse<ResumeProcessingJobDto>> response = controller.retryResumeProcessingJob(principal, 99L);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody().getData().getStatus()).isEqualTo(ProcessingJobStatus.QUEUED);
    }

    @Test
    @DisplayName("POST /me/processing-jobs/{jobId}/cancel cancels job")
    void testCancelJobEndpoint() {
        ResumeProcessingJobDto cancelled = ResumeProcessingJobDto.builder()
                .id(99L)
                .status(ProcessingJobStatus.CANCELLED)
                .isCancelled(true)
                .build();

        when(processingJobService.cancelJob(principal, 99L)).thenReturn(cancelled);

        ResponseEntity<ApiResponse<ResumeProcessingJobDto>> response = controller.cancelResumeProcessingJob(principal, 99L);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody().getData().getStatus()).isEqualTo(ProcessingJobStatus.CANCELLED);
    }
}

