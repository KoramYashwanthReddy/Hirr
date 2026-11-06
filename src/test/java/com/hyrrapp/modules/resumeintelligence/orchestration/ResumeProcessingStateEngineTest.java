package com.hyrrapp.modules.resumeintelligence.orchestration;

import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.resumeintelligence.orchestration.engine.ResumeProcessingOrchestratorImpl;
import com.hyrrapp.modules.resumeintelligence.orchestration.entity.ResumeProcessingAttemptEntity;
import com.hyrrapp.modules.resumeintelligence.orchestration.entity.ResumeProcessingJobEntity;
import com.hyrrapp.modules.resumeintelligence.orchestration.entity.ResumeProcessingStageEntity;
import com.hyrrapp.modules.resumeintelligence.orchestration.enums.FailureCategory;
import com.hyrrapp.modules.resumeintelligence.orchestration.enums.ProcessingJobStatus;
import com.hyrrapp.modules.resumeintelligence.orchestration.enums.ProcessingStageStatus;
import com.hyrrapp.modules.resumeintelligence.orchestration.enums.ProcessingStageType;
import com.hyrrapp.modules.resumeintelligence.orchestration.repository.ResumeProcessingAttemptRepository;
import com.hyrrapp.modules.resumeintelligence.orchestration.repository.ResumeProcessingJobRepository;
import com.hyrrapp.modules.resumeintelligence.orchestration.repository.ResumeProcessingStageRepository;
import com.hyrrapp.modules.user.entity.UserDocument;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.ApplicationEventPublisher;

import java.net.SocketTimeoutException;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Module 14: Resume Processing State Engine, Stage Dependencies & Failure Recovery Tests")
class ResumeProcessingStateEngineTest {

    @Mock
    private ResumeProcessingJobRepository jobRepository;

    @Mock
    private ResumeProcessingStageRepository stageRepository;

    @Mock
    private ResumeProcessingAttemptRepository attemptRepository;

    @Mock
    private ApplicationEventPublisher eventPublisher;

    @Mock
    private ObjectProvider provider;

    private ResumeProcessingOrchestratorImpl orchestrator;

    @BeforeEach
    void setUp() {
        orchestrator = new ResumeProcessingOrchestratorImpl(
                jobRepository,
                stageRepository,
                attemptRepository,
                eventPublisher,
                provider, provider, provider, provider, provider,
                provider, provider, provider, provider, provider
        );
    }

    @Test
    @DisplayName("Failure classification correctly identifies retryable vs non-retryable failures")
    void testFailureClassification() {
        assertThat(FailureCategory.classify(new SocketTimeoutException("Connection timed out"))).isEqualTo(FailureCategory.TRANSIENT_INFRASTRUCTURE);
        assertThat(FailureCategory.TRANSIENT_INFRASTRUCTURE.isRetryable()).isTrue();

        assertThat(FailureCategory.classify(new SQLException("Deadlock found when trying to get lock"))).isEqualTo(FailureCategory.DATABASE_CONNECTIVITY);
        assertThat(FailureCategory.DATABASE_CONNECTIVITY.isRetryable()).isTrue();

        assertThat(FailureCategory.classify(new OutOfMemoryError("Java heap space"))).isEqualTo(FailureCategory.RESOURCE_EXHAUSTION);
        assertThat(FailureCategory.RESOURCE_EXHAUSTION.isRetryable()).isTrue();

        assertThat(FailureCategory.classify(new IllegalArgumentException("Invalid or corrupt PDF document"))).isEqualTo(FailureCategory.INVALID_DOCUMENT);
        assertThat(FailureCategory.INVALID_DOCUMENT.isRetryable()).isFalse();

        assertThat(FailureCategory.classify(new SecurityException("Access denied"))).isEqualTo(FailureCategory.AUTHORIZATION_FAILURE);
        assertThat(FailureCategory.AUTHORIZATION_FAILURE.isRetryable()).isFalse();
    }

    @Test
    @DisplayName("Job and stage status state contracts follow deterministic lifecycle rules")
    void testStatusLifecycleRules() {
        assertThat(ProcessingJobStatus.QUEUED.canBeCancelled()).isTrue();
        assertThat(ProcessingJobStatus.RUNNING.canBeCancelled()).isTrue();
        assertThat(ProcessingJobStatus.COMPLETED.isTerminal()).isTrue();
        assertThat(ProcessingJobStatus.COMPLETED.canBeCancelled()).isFalse();
        assertThat(ProcessingJobStatus.FAILED.canBeRetried()).isTrue();
        assertThat(ProcessingJobStatus.CANCELLED.canBeRetried()).isTrue();

        assertThat(ProcessingStageStatus.PENDING.isTerminal()).isFalse();
        assertThat(ProcessingStageStatus.COMPLETED.isTerminal()).isTrue();
        assertThat(ProcessingStageStatus.COMPLETED.isSuccess()).isTrue();
        assertThat(ProcessingStageStatus.SKIPPED.isSuccess()).isTrue();
        assertThat(ProcessingStageStatus.FAILED.isSuccess()).isFalse();
    }

    @Test
    @DisplayName("Processing stages enforce strict topological prerequisite dependencies")
    void testStagePrerequisites() {
        assertThat(ProcessingStageType.INGESTION_VALIDATION.getPrerequisites()).isEmpty();
        assertThat(ProcessingStageType.TEXT_EXTRACTION.getPrerequisites()).contains("INGESTION_VALIDATION");
        assertThat(ProcessingStageType.LAYOUT_ADAPTATION.getPrerequisites()).contains("TEXT_EXTRACTION");
        assertThat(ProcessingStageType.SECTION_RECOGNITION.getPrerequisites()).contains("TEXT_EXTRACTION");
        assertThat(ProcessingStageType.CONTACT_EXTRACTION.getPrerequisites()).contains("SECTION_RECOGNITION");
        assertThat(ProcessingStageType.QUALITY_ASSESSMENT.getPrerequisites())
                .contains("CONTACT_EXTRACTION", "EXPERIENCE_EXTRACTION", "QUALIFICATIONS_EXTRACTION", "SKILL_CANONICALIZATION", "TIMELINE_INTELLIGENCE");
        assertThat(ProcessingStageType.PROVENANCE_INTEGRATION.getPrerequisites()).contains("QUALITY_ASSESSMENT");
        assertThat(ProcessingStageType.FINALIZATION.getPrerequisites()).contains("PROVENANCE_INTEGRATION");
    }

    @Test
    @DisplayName("Orchestrator successfully executes all stages to COMPLETED status with 100% progress")
    void testSuccessfulPipelineExecution() {
        User candidate = User.builder().id(1L).email("jane@example.com").build();
        UserDocument doc = UserDocument.builder().id(10L).user(candidate).scanStatus("CLEAN").build();

        ResumeProcessingJobEntity job = ResumeProcessingJobEntity.builder()
                .id(100L)
                .jobKey("job_100_test")
                .candidate(candidate)
                .document(doc)
                .status(ProcessingJobStatus.QUEUED)
                .totalStagesCount(12)
                .completedStagesCount(0)
                .build();

        List<ResumeProcessingStageEntity> stages = new ArrayList<>();
        for (ProcessingStageType st : ProcessingStageType.values()) {
            stages.add(ResumeProcessingStageEntity.builder()
                    .id((long) st.getSequenceOrder())
                    .job(job)
                    .stageType(st)
                    .sequenceOrder(st.getSequenceOrder())
                    .status(ProcessingStageStatus.PENDING)
                    .build());
        }

        when(jobRepository.findById(100L)).thenReturn(Optional.of(job));
        when(stageRepository.findByJobIdOrderBySequenceOrderAsc(100L)).thenReturn(stages);
        when(jobRepository.saveAndFlush(any())).thenAnswer(inv -> inv.getArgument(0));
        when(stageRepository.saveAndFlush(any())).thenAnswer(inv -> inv.getArgument(0));

        orchestrator.executeJob(100L, "worker-test-01");

        assertThat(job.getStatus()).isEqualTo(ProcessingJobStatus.COMPLETED);
        assertThat(job.getProgressPercentage()).isEqualTo(100);
        assertThat(job.getCompletedStagesCount()).isEqualTo(12);
        assertThat(job.getCompletedAt()).isNotNull();

        for (ResumeProcessingStageEntity stage : stages) {
            assertThat(stage.getStatus()).isEqualTo(ProcessingStageStatus.COMPLETED);
            assertThat(stage.getCompletedAt()).isNotNull();
        }

        verify(attemptRepository, atLeast(12)).saveAndFlush(any(ResumeProcessingAttemptEntity.class));
    }

    @Test
    @DisplayName("Cooperative cancellation stops execution immediately without advancing stages")
    void testCooperativeCancellation() {
        User candidate = User.builder().id(1L).build();
        UserDocument doc = UserDocument.builder().id(10L).user(candidate).scanStatus("CLEAN").build();

        ResumeProcessingJobEntity job = ResumeProcessingJobEntity.builder()
                .id(101L)
                .jobKey("job_101_cancel")
                .candidate(candidate)
                .document(doc)
                .status(ProcessingJobStatus.QUEUED)
                .totalStagesCount(12)
                .completedStagesCount(0)
                .isCancelled(true)
                .build();

        when(jobRepository.findById(101L)).thenReturn(Optional.of(job));

        orchestrator.executeJob(101L, "worker-test-01");

        // Job was cancelled, so no stage execution happens
        verify(stageRepository, never()).findByJobIdOrderBySequenceOrderAsc(any());
    }
}

