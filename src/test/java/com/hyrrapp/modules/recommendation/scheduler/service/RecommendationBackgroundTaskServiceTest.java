package com.hyrrapp.modules.recommendation.scheduler.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.recommendation.cache.service.RecommendationCacheService;
import com.hyrrapp.modules.recommendation.scheduler.config.RecommendationSchedulingProperties;
import com.hyrrapp.modules.recommendation.scheduler.dto.EnqueueRecommendationTaskRequest;
import com.hyrrapp.modules.recommendation.scheduler.dto.RecommendationSchedulerMetricsDto;
import com.hyrrapp.modules.recommendation.scheduler.entity.RecommendationBackgroundTask;
import com.hyrrapp.modules.recommendation.scheduler.enums.RecommendationTaskFailureCategory;
import com.hyrrapp.modules.recommendation.scheduler.enums.RecommendationTaskStatus;
import com.hyrrapp.modules.recommendation.scheduler.enums.RecommendationTaskType;
import com.hyrrapp.modules.recommendation.scheduler.repository.RecommendationBackgroundTaskRepository;
import com.hyrrapp.modules.recommendation.scheduler.service.impl.RecommendationBackgroundTaskServiceImpl;
import com.hyrrapp.modules.recommendation.service.UserInterestProfilingService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.data.domain.Pageable;

import java.net.SocketTimeoutException;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class RecommendationBackgroundTaskServiceTest {

    @Mock
    private RecommendationBackgroundTaskRepository repository;

    @Mock
    private RecommendationCacheService cacheService;

    @Mock
    private ObjectProvider<UserInterestProfilingService> interestProfilingServiceProvider;

    @Mock
    private UserInterestProfilingService interestProfilingService;

    private RecommendationSchedulingProperties properties;
    private ObjectMapper objectMapper;
    private RecommendationBackgroundTaskServiceImpl taskService;

    @BeforeEach
    void setUp() {
        properties = new RecommendationSchedulingProperties();
        properties.setEnabled(true);
        properties.setBatchSize(10);
        properties.setLeaseDurationSeconds(60);
        properties.setMaxRetryAttempts(3);
        properties.setRetentionDays(7);

        objectMapper = new ObjectMapper();
        doAnswer(invocation -> {
            @SuppressWarnings("unchecked")
            java.util.function.Consumer<UserInterestProfilingService> consumer = invocation.getArgument(0);
            consumer.accept(interestProfilingService);
            return null;
        }).when(interestProfilingServiceProvider).ifAvailable(any());

        taskService = new RecommendationBackgroundTaskServiceImpl(
                repository,
                properties,
                cacheService,
                interestProfilingServiceProvider,
                objectMapper
        );
    }

    @Test
    @DisplayName("enqueueTask creates new QUEUED task with deterministic idempotency key")
    void testEnqueueTask_NewTask_Success() {
        when(repository.findByIdempotencyKey(anyString())).thenReturn(Optional.empty());
        when(repository.save(any(RecommendationBackgroundTask.class))).thenAnswer(i -> {
            RecommendationBackgroundTask t = i.getArgument(0);
            t.setId(101L);
            return t;
        });

        EnqueueRecommendationTaskRequest req = EnqueueRecommendationTaskRequest.builder()
                .taskType(RecommendationTaskType.REFRESH_USER_RECOMMENDATIONS)
                .userId(42L)
                .priority(3)
                .sourceDataVersion(2L)
                .build();

        RecommendationBackgroundTask result = taskService.enqueueTask(req);

        assertNotNull(result);
        assertEquals(101L, result.getId());
        assertEquals(RecommendationTaskStatus.QUEUED, result.getStatus());
        assertEquals(RecommendationTaskType.REFRESH_USER_RECOMMENDATIONS, result.getTaskType());
        assertEquals(42L, result.getUserId());
        assertEquals(3, result.getPriority());
        assertEquals(2L, result.getSourceDataVersion());
        assertNotNull(result.getTaskId());
        assertTrue(result.getIdempotencyKey().contains("REFRESH_USER_RECOMMENDATIONS:42"));

        verify(repository).save(any(RecommendationBackgroundTask.class));
    }

    @Test
    @DisplayName("enqueueTask coalesces with existing active task without duplicate insertion")
    void testEnqueueTask_CoalesceExistingActiveTask() {
        RecommendationBackgroundTask activeTask = RecommendationBackgroundTask.builder()
                .id(50L)
                .taskId(UUID.randomUUID().toString())
                .taskType(RecommendationTaskType.REFRESH_USER_RECOMMENDATIONS)
                .status(RecommendationTaskStatus.QUEUED)
                .userId(42L)
                .priority(5)
                .sourceDataVersion(1L)
                .idempotencyKey("REFRESH_USER_RECOMMENDATIONS:42:all:none")
                .build();

        when(repository.findByIdempotencyKey("REFRESH_USER_RECOMMENDATIONS:42:all:none"))
                .thenReturn(Optional.of(activeTask));
        when(repository.save(any(RecommendationBackgroundTask.class))).thenAnswer(i -> i.getArgument(0));

        EnqueueRecommendationTaskRequest req = EnqueueRecommendationTaskRequest.builder()
                .taskType(RecommendationTaskType.REFRESH_USER_RECOMMENDATIONS)
                .userId(42L)
                .priority(2) // Higher priority
                .sourceDataVersion(5L) // Newer version
                .build();

        RecommendationBackgroundTask result = taskService.enqueueTask(req);

        assertEquals(50L, result.getId());
        assertEquals(2, result.getPriority(), "Priority should be updated to higher urgency");
        assertEquals(5L, result.getSourceDataVersion(), "Source data version should be updated to newer version");
        verify(repository, times(1)).save(activeTask);
    }

    @Test
    @DisplayName("claimNextTasks atomically assigns lease and marks candidates RUNNING")
    void testClaimNextTasks_Success() {
        RecommendationBackgroundTask t1 = RecommendationBackgroundTask.builder()
                .id(1L)
                .taskId("task-1")
                .taskType(RecommendationTaskType.REFRESH_USER_RECOMMENDATIONS)
                .status(RecommendationTaskStatus.QUEUED)
                .attempts(0)
                .scheduledAt(LocalDateTime.now().minusMinutes(1))
                .build();

        when(repository.findClaimableTasks(anyCollection(), any(LocalDateTime.class), any(Pageable.class)))
                .thenReturn(List.of(t1));
        when(repository.save(any(RecommendationBackgroundTask.class))).thenAnswer(i -> i.getArgument(0));

        List<RecommendationBackgroundTask> claimed = taskService.claimNextTasks(10);

        assertEquals(1, claimed.size());
        RecommendationBackgroundTask claimedTask = claimed.get(0);
        assertEquals(RecommendationTaskStatus.RUNNING, claimedTask.getStatus());
        assertNotNull(claimedTask.getLeaseToken());
        assertNotNull(claimedTask.getLeaseExpiresAt());
        assertTrue(claimedTask.getLeaseExpiresAt().isAfter(LocalDateTime.now()));
        assertEquals(1, claimedTask.getAttempts());
        assertNotNull(claimedTask.getClaimedBy());

        verify(repository).save(t1);
    }

    @Test
    @DisplayName("processClaimedTask executes refresh, clears lease, and marks COMPLETED")
    void testProcessClaimedTask_RefreshUserRecommendations_Success() {
        String leaseToken = "valid-lease-token";
        RecommendationBackgroundTask task = RecommendationBackgroundTask.builder()
                .id(2L)
                .taskId("task-success")
                .taskType(RecommendationTaskType.REFRESH_USER_RECOMMENDATIONS)
                .status(RecommendationTaskStatus.RUNNING)
                .leaseToken(leaseToken)
                .userId(100L)
                .attempts(1)
                .maxAttempts(3)
                .build();

        when(repository.findByTaskId("task-success")).thenReturn(Optional.of(task));

        taskService.processClaimedTask(task);

        assertEquals(RecommendationTaskStatus.COMPLETED, task.getStatus());
        assertNotNull(task.getCompletedAt());
        assertNull(task.getLeaseToken());
        assertNull(task.getLeaseExpiresAt());

        verify(interestProfilingService).calculateAndSaveProfile(100L);
        verify(cacheService, atLeastOnce()).evictTargeted(any());
        verify(repository, atLeastOnce()).save(task);
    }

    @Test
    @DisplayName("processClaimedTask transitions to RETRY_WAIT with exponential backoff on transient failure")
    void testProcessClaimedTask_TransientError_RetryWait() {
        String leaseToken = "lease-retry";
        RecommendationBackgroundTask task = RecommendationBackgroundTask.builder()
                .id(3L)
                .taskId("task-retry")
                .taskType(RecommendationTaskType.REFRESH_USER_RECOMMENDATIONS)
                .status(RecommendationTaskStatus.RUNNING)
                .leaseToken(leaseToken)
                .userId(200L)
                .attempts(1)
                .maxAttempts(3)
                .build();

        when(repository.findByTaskId("task-retry")).thenReturn(Optional.of(task));
        doThrow(new RuntimeException("Transient connection timeout", new SocketTimeoutException("Read timed out")))
                .when(interestProfilingService).calculateAndSaveProfile(200L);

        taskService.processClaimedTask(task);

        assertEquals(RecommendationTaskStatus.RETRY_WAIT, task.getStatus());
        assertEquals(RecommendationTaskFailureCategory.TRANSIENT_INFRASTRUCTURE, task.getFailureCategory());
        assertNotNull(task.getFailureMessage());
        assertTrue(task.getFailureMessage().contains("Read timed out"));
        assertNull(task.getLeaseToken());
        assertTrue(task.getScheduledAt().isAfter(LocalDateTime.now()));

        verify(repository, atLeastOnce()).save(task);
    }

    @Test
    @DisplayName("processClaimedTask transitions directly to FAILED on permanent validation failure")
    void testProcessClaimedTask_PermanentError_ImmediateFailed() {
        String leaseToken = "lease-permanent";
        RecommendationBackgroundTask task = RecommendationBackgroundTask.builder()
                .id(4L)
                .taskId("task-permanent")
                .taskType(RecommendationTaskType.REFRESH_USER_RECOMMENDATIONS)
                .status(RecommendationTaskStatus.RUNNING)
                .leaseToken(leaseToken)
                .userId(300L)
                .attempts(1)
                .maxAttempts(3)
                .build();

        when(repository.findByTaskId("task-permanent")).thenReturn(Optional.of(task));
        doThrow(new IllegalArgumentException("Invalid user ID provided"))
                .when(interestProfilingService).calculateAndSaveProfile(300L);

        taskService.processClaimedTask(task);

        assertEquals(RecommendationTaskStatus.FAILED, task.getStatus());
        assertEquals(RecommendationTaskFailureCategory.PERMANENT_ERROR, task.getFailureCategory());
        assertNotNull(task.getFailureMessage());
        assertTrue(task.getFailureMessage().contains("Invalid user ID provided"));
        assertNotNull(task.getCompletedAt());
        assertNull(task.getLeaseToken());

        verify(repository, atLeastOnce()).save(task);
    }

    @Test
    @DisplayName("processClaimedTask skips processing when worker no longer owns the active lease")
    void testProcessClaimedTask_InvalidLeaseToken_Skipped() {
        RecommendationBackgroundTask task = RecommendationBackgroundTask.builder()
                .taskId("task-stolen")
                .leaseToken("my-lease")
                .build();

        RecommendationBackgroundTask dbTask = RecommendationBackgroundTask.builder()
                .taskId("task-stolen")
                .status(RecommendationTaskStatus.RUNNING)
                .leaseToken("different-worker-lease")
                .build();

        when(repository.findByTaskId("task-stolen")).thenReturn(Optional.of(dbTask));

        taskService.processClaimedTask(task);

        // No cache eviction or entity mutation should have happened
        verify(cacheService, never()).evictTargeted(any());
        verify(repository, never()).save(any());
    }

    @Test
    @DisplayName("recoverStaleLeases resets expired running tasks to RETRY_WAIT")
    void testRecoverStaleLeases_Success() {
        RecommendationBackgroundTask expiredTask = RecommendationBackgroundTask.builder()
                .id(10L)
                .taskId("task-expired")
                .status(RecommendationTaskStatus.RUNNING)
                .attempts(1)
                .maxAttempts(3)
                .leaseExpiresAt(LocalDateTime.now().minusMinutes(5))
                .build();

        when(repository.findExpiredLeases(any(LocalDateTime.class))).thenReturn(List.of(expiredTask));

        int recovered = taskService.recoverStaleLeases();

        assertEquals(1, recovered);
        assertEquals(RecommendationTaskStatus.RETRY_WAIT, expiredTask.getStatus());
        assertEquals(RecommendationTaskFailureCategory.TIMEOUT, expiredTask.getFailureCategory());
        assertNull(expiredTask.getLeaseToken());
        verify(repository).save(expiredTask);
    }

    @Test
    @DisplayName("cancelTask cancels QUEUED task safely")
    void testCancelTask_Queued_Success() {
        RecommendationBackgroundTask task = RecommendationBackgroundTask.builder()
                .id(15L)
                .taskId("task-cancel")
                .status(RecommendationTaskStatus.QUEUED)
                .build();

        when(repository.findByTaskId("task-cancel")).thenReturn(Optional.of(task));
        when(repository.save(any(RecommendationBackgroundTask.class))).thenAnswer(i -> i.getArgument(0));

        RecommendationBackgroundTask cancelled = taskService.cancelTask("task-cancel", "User cancelled");

        assertEquals(RecommendationTaskStatus.CANCELLED, cancelled.getStatus());
        assertNotNull(cancelled.getCompletedAt());
        assertTrue(cancelled.getFailureMessage().contains("User cancelled"));
    }

    @Test
    @DisplayName("cancelTask rejects cancellation for RUNNING task")
    void testCancelTask_Running_ThrowsIllegalStateException() {
        RecommendationBackgroundTask task = RecommendationBackgroundTask.builder()
                .id(16L)
                .taskId("task-running")
                .status(RecommendationTaskStatus.RUNNING)
                .build();

        when(repository.findByTaskId("task-running")).thenReturn(Optional.of(task));

        assertThrows(IllegalStateException.class, () -> taskService.cancelTask("task-running", "abort"));
    }

    @Test
    @DisplayName("retryTask resets FAILED task for immediate retry")
    void testRetryTask_Failed_Success() {
        RecommendationBackgroundTask task = RecommendationBackgroundTask.builder()
                .id(17L)
                .taskId("task-failed")
                .status(RecommendationTaskStatus.FAILED)
                .attempts(3)
                .failureCategory(RecommendationTaskFailureCategory.EXHAUSTED_RETRIES)
                .failureMessage("failed")
                .build();

        when(repository.findByTaskId("task-failed")).thenReturn(Optional.of(task));
        when(repository.save(any(RecommendationBackgroundTask.class))).thenAnswer(i -> i.getArgument(0));

        RecommendationBackgroundTask retried = taskService.retryTask("task-failed");

        assertEquals(RecommendationTaskStatus.QUEUED, retried.getStatus());
        assertEquals(0, retried.getAttempts());
        assertNull(retried.getFailureCategory());
        assertNull(retried.getFailureMessage());
        assertNull(retried.getCompletedAt());
    }

    @Test
    @DisplayName("getMetrics aggregates task status counts and executor pool parameters")
    void testGetMetrics_Success() {
        when(repository.countByStatus(RecommendationTaskStatus.QUEUED)).thenReturn(5L);
        when(repository.countByStatus(RecommendationTaskStatus.RUNNING)).thenReturn(2L);
        when(repository.countByStatus(RecommendationTaskStatus.RETRY_WAIT)).thenReturn(1L);
        when(repository.countByStatus(RecommendationTaskStatus.COMPLETED)).thenReturn(40L);
        when(repository.countByStatus(RecommendationTaskStatus.FAILED)).thenReturn(3L);
        when(repository.countByStatus(RecommendationTaskStatus.CANCELLED)).thenReturn(0L);

        RecommendationSchedulerMetricsDto metrics = taskService.getMetrics();

        assertTrue(metrics.isSchedulerEnabled());
        assertEquals(5L, metrics.getTotalQueued());
        assertEquals(2L, metrics.getTotalRunning());
        assertEquals(1L, metrics.getTotalRetryWait());
        assertEquals(40L, metrics.getTotalCompleted());
        assertEquals(3L, metrics.getTotalFailed());
        assertEquals(0L, metrics.getTotalCancelled());
        assertEquals(4, metrics.getWorkerPoolCoreSize());
        assertEquals(8, metrics.getWorkerPoolMaxSize());
        assertEquals(100, metrics.getWorkerPoolQueueCapacity());
    }
}
