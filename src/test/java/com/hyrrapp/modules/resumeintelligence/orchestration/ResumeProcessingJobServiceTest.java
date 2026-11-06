package com.hyrrapp.modules.resumeintelligence.orchestration;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.resumeintelligence.orchestration.dto.ResumeProcessingJobDto;
import com.hyrrapp.modules.resumeintelligence.orchestration.dto.ResumeProcessingStageDto;
import com.hyrrapp.modules.resumeintelligence.orchestration.entity.ResumeProcessingJobEntity;
import com.hyrrapp.modules.resumeintelligence.orchestration.entity.ResumeProcessingStageEntity;
import com.hyrrapp.modules.resumeintelligence.orchestration.enums.ProcessingJobStatus;
import com.hyrrapp.modules.resumeintelligence.orchestration.enums.ProcessingStageStatus;
import com.hyrrapp.modules.resumeintelligence.orchestration.enums.ProcessingStageType;
import com.hyrrapp.modules.resumeintelligence.orchestration.repository.ResumeProcessingAttemptRepository;
import com.hyrrapp.modules.resumeintelligence.orchestration.repository.ResumeProcessingJobRepository;
import com.hyrrapp.modules.resumeintelligence.orchestration.repository.ResumeProcessingStageRepository;
import com.hyrrapp.modules.resumeintelligence.orchestration.service.ResumeProcessingQueueService;
import com.hyrrapp.modules.resumeintelligence.orchestration.service.impl.ResumeProcessingJobServiceImpl;
import com.hyrrapp.modules.resumeintelligence.versioning.entity.ResumeVersion;
import com.hyrrapp.modules.resumeintelligence.versioning.service.ResumeVersionService;
import com.hyrrapp.modules.user.entity.UserDocument;
import com.hyrrapp.modules.user.repository.UserDocumentRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Module 14: Resume Processing Job Service & Security Authorization Tests")
class ResumeProcessingJobServiceTest {

    @Mock
    private ResumeProcessingJobRepository jobRepository;

    @Mock
    private ResumeProcessingStageRepository stageRepository;

    @Mock
    private ResumeProcessingAttemptRepository attemptRepository;

    @Mock
    private ResumeProcessingQueueService queueService;

    @Mock
    private UserDocumentRepository userDocumentRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private ResumeVersionService resumeVersionService;

    private ResumeProcessingJobServiceImpl jobService;

    private User candidate;
    private User otherCandidate;
    private UserPrincipal candidatePrincipal;
    private UserPrincipal otherPrincipal;
    private UserDocument document;
    private ResumeVersion version;

    @BeforeEach
    void setUp() {
        jobService = new ResumeProcessingJobServiceImpl(
                jobRepository,
                stageRepository,
                attemptRepository,
                queueService,
                userDocumentRepository,
                userRepository,
                resumeVersionService
        );

        candidate = User.builder().id(10L).email("candidate@example.com").build();
        otherCandidate = User.builder().id(99L).email("intruder@example.com").build();
        candidatePrincipal = UserPrincipal.create(candidate);
        otherPrincipal = UserPrincipal.create(otherCandidate);

        document = UserDocument.builder().id(101L).user(candidate).active(true).scanStatus("CLEAN").build();
        version = ResumeVersion.builder().id(501L).build();
    }

    @Test
    @DisplayName("createOrGetJob creates a new job with 12 stages and enqueues worker task")
    void testCreateNewJob() {
        when(userRepository.findById(10L)).thenReturn(Optional.of(candidate));
        when(userDocumentRepository.findById(101L)).thenReturn(Optional.of(document));
        when(resumeVersionService.getOrCreateVersionForDocument(candidate, document)).thenReturn(version);
        when(jobRepository.findTopByDocumentIdOrderByCreatedAtDesc(101L)).thenReturn(Optional.empty());

        ResumeProcessingJobEntity savedJob = ResumeProcessingJobEntity.builder()
                .id(1L)
                .jobKey("job_101_key")
                .candidate(candidate)
                .document(document)
                .resumeVersion(version)
                .status(ProcessingJobStatus.QUEUED)
                .totalStagesCount(12)
                .build();
        when(jobRepository.saveAndFlush(any())).thenReturn(savedJob);
        when(stageRepository.findByJobIdOrderBySequenceOrderAsc(1L)).thenReturn(Collections.emptyList());
        when(attemptRepository.findByJobIdOrderByExecutedAtDesc(1L)).thenReturn(Collections.emptyList());

        ResumeProcessingJobDto result = jobService.createOrGetJob(candidatePrincipal, 101L, "STANDARD_PIPELINE");

        assertThat(result).isNotNull();
        assertThat(result.getId()).isEqualTo(1L);
        assertThat(result.getStatus()).isEqualTo(ProcessingJobStatus.QUEUED);
        verify(stageRepository, times(12)).save(any());
        verify(queueService).enqueueJob(1L);
    }

    @Test
    @DisplayName("createOrGetJob returns existing active job idempotently without creating duplicates")
    void testReturnExistingActiveJob() {
        when(userRepository.findById(10L)).thenReturn(Optional.of(candidate));
        when(userDocumentRepository.findById(101L)).thenReturn(Optional.of(document));
        when(resumeVersionService.getOrCreateVersionForDocument(candidate, document)).thenReturn(version);

        ResumeProcessingJobEntity existingJob = ResumeProcessingJobEntity.builder()
                .id(2L)
                .jobKey("job_existing_2")
                .candidate(candidate)
                .document(document)
                .resumeVersion(version)
                .status(ProcessingJobStatus.RUNNING)
                .progressPercentage(40)
                .build();
        when(jobRepository.findTopByDocumentIdOrderByCreatedAtDesc(101L)).thenReturn(Optional.of(existingJob));
        when(stageRepository.findByJobIdOrderBySequenceOrderAsc(2L)).thenReturn(Collections.emptyList());
        when(attemptRepository.findByJobIdOrderByExecutedAtDesc(2L)).thenReturn(Collections.emptyList());

        ResumeProcessingJobDto result = jobService.createOrGetJob(candidatePrincipal, 101L, "STANDARD_PIPELINE");

        assertThat(result.getId()).isEqualTo(2L);
        assertThat(result.getStatus()).isEqualTo(ProcessingJobStatus.RUNNING);
        verify(jobRepository, never()).saveAndFlush(any());
        verify(queueService, never()).enqueueJob(any());
    }

    @Test
    @DisplayName("createOrGetJob rejects document flagged as infected by malware scan")
    void testRejectInfectedDocument() {
        document.setScanStatus("INFECTED");
        when(userRepository.findById(10L)).thenReturn(Optional.of(candidate));
        when(userDocumentRepository.findById(101L)).thenReturn(Optional.of(document));

        assertThrows(BadRequestException.class, () ->
                jobService.createOrGetJob(candidatePrincipal, 101L, "STANDARD_PIPELINE")
        );
    }

    @Test
    @DisplayName("getJobById denies access when requested by unauthorized user")
    void testDenyUnauthorizedJobAccess() {
        ResumeProcessingJobEntity job = ResumeProcessingJobEntity.builder()
                .id(5L)
                .candidate(candidate)
                .document(document)
                .build();

        when(userRepository.findById(99L)).thenReturn(Optional.of(otherCandidate));
        when(jobRepository.findById(5L)).thenReturn(Optional.of(job));

        assertThrows(AccessDeniedException.class, () ->
                jobService.getJobById(otherPrincipal, 5L)
        );
    }

    @Test
    @DisplayName("retryJob resets failed job to QUEUED and re-enqueues processing")
    void testRetryFailedJob() {
        ResumeProcessingJobEntity job = ResumeProcessingJobEntity.builder()
                .id(7L)
                .candidate(candidate)
                .document(document)
                .status(ProcessingJobStatus.FAILED)
                .retryCount(1)
                .build();

        ResumeProcessingStageEntity stage1 = ResumeProcessingStageEntity.builder()
                .id(1L)
                .status(ProcessingStageStatus.COMPLETED)
                .build();
        ResumeProcessingStageEntity stage2 = ResumeProcessingStageEntity.builder()
                .id(2L)
                .status(ProcessingStageStatus.FAILED)
                .build();

        when(userRepository.findById(10L)).thenReturn(Optional.of(candidate));
        when(jobRepository.findById(7L)).thenReturn(Optional.of(job));
        when(stageRepository.findByJobIdOrderBySequenceOrderAsc(7L)).thenReturn(List.of(stage1, stage2));

        ResumeProcessingJobDto result = jobService.retryJob(candidatePrincipal, 7L);

        assertThat(job.getStatus()).isEqualTo(ProcessingJobStatus.QUEUED);
        assertThat(stage2.getStatus()).isEqualTo(ProcessingStageStatus.PENDING);
        verify(queueService).enqueueJob(7L);
    }

    @Test
    @DisplayName("cancelJob cooperatively marks active job and pending stages as CANCELLED")
    void testCancelActiveJob() {
        ResumeProcessingJobEntity job = ResumeProcessingJobEntity.builder()
                .id(8L)
                .candidate(candidate)
                .document(document)
                .status(ProcessingJobStatus.RUNNING)
                .isCancelled(false)
                .build();

        ResumeProcessingStageEntity stage = ResumeProcessingStageEntity.builder()
                .id(1L)
                .status(ProcessingStageStatus.RUNNING)
                .build();

        when(userRepository.findById(10L)).thenReturn(Optional.of(candidate));
        when(jobRepository.findById(8L)).thenReturn(Optional.of(job));
        when(stageRepository.findByJobIdOrderBySequenceOrderAsc(8L)).thenReturn(List.of(stage));

        ResumeProcessingJobDto result = jobService.cancelJob(candidatePrincipal, 8L);

        assertThat(job.getStatus()).isEqualTo(ProcessingJobStatus.CANCELLED);
        assertThat(job.isCancelled()).isTrue();
        assertThat(stage.getStatus()).isEqualTo(ProcessingStageStatus.CANCELLED);
    }
}

