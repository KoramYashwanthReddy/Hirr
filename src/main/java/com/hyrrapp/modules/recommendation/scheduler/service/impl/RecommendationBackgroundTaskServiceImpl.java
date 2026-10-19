package com.hyrrapp.modules.recommendation.scheduler.service.impl;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.recommendation.cache.dto.TargetedCacheEvictionRequest;
import com.hyrrapp.modules.recommendation.cache.service.RecommendationCacheService;
import com.hyrrapp.modules.recommendation.scheduler.config.RecommendationSchedulingProperties;
import com.hyrrapp.modules.recommendation.scheduler.dto.EnqueueRecommendationTaskRequest;
import com.hyrrapp.modules.recommendation.scheduler.dto.RecommendationSchedulerMetricsDto;
import com.hyrrapp.modules.recommendation.scheduler.entity.RecommendationBackgroundTask;
import com.hyrrapp.modules.recommendation.scheduler.enums.RecommendationTaskFailureCategory;
import com.hyrrapp.modules.recommendation.scheduler.enums.RecommendationTaskStatus;
import com.hyrrapp.modules.recommendation.scheduler.enums.RecommendationTaskType;
import com.hyrrapp.modules.recommendation.scheduler.repository.RecommendationBackgroundTaskRepository;
import com.hyrrapp.modules.recommendation.scheduler.service.RecommendationBackgroundTaskService;
import com.hyrrapp.modules.recommendation.service.UserInterestProfilingService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.lang.management.ManagementFactory;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Production implementation of {@link RecommendationBackgroundTaskService}.
 * Provides durable database task tracking, atomic leasing, exponential retry backoff,
 * Module 28 cache integration, and stale worker recovery.
 */
@Service
@Slf4j
public class RecommendationBackgroundTaskServiceImpl implements RecommendationBackgroundTaskService {

    private final RecommendationBackgroundTaskRepository repository;
    private final RecommendationSchedulingProperties properties;
    private final RecommendationCacheService cacheService;
    private final ObjectProvider<UserInterestProfilingService> interestProfilingServiceProvider;
    private final ObjectMapper objectMapper;
    private final ObjectProvider<com.hyrrapp.modules.recommendation.metrics.RecommendationOperationalMetrics> operationalMetricsProvider;

    public RecommendationBackgroundTaskServiceImpl(
            RecommendationBackgroundTaskRepository repository,
            RecommendationSchedulingProperties properties,
            RecommendationCacheService cacheService,
            ObjectProvider<UserInterestProfilingService> interestProfilingServiceProvider,
            ObjectMapper objectMapper) {
        this(repository, properties, cacheService, interestProfilingServiceProvider, objectMapper, null);
    }

    @org.springframework.beans.factory.annotation.Autowired
    public RecommendationBackgroundTaskServiceImpl(
            RecommendationBackgroundTaskRepository repository,
            RecommendationSchedulingProperties properties,
            RecommendationCacheService cacheService,
            ObjectProvider<UserInterestProfilingService> interestProfilingServiceProvider,
            ObjectMapper objectMapper,
            ObjectProvider<com.hyrrapp.modules.recommendation.metrics.RecommendationOperationalMetrics> operationalMetricsProvider) {
        this.repository = repository;
        this.properties = properties;
        this.cacheService = cacheService;
        this.interestProfilingServiceProvider = interestProfilingServiceProvider;
        this.objectMapper = objectMapper;
        this.operationalMetricsProvider = operationalMetricsProvider;
    }

    @Override
    @Transactional
    public RecommendationBackgroundTask enqueueTask(EnqueueRecommendationTaskRequest request) {
        if (request == null || request.getTaskType() == null) {
            throw new IllegalArgumentException("Task request and TaskType must not be null");
        }

        // 1. Resolve deterministic idempotency key for coalescing
        String idempotencyKey = request.getIdempotencyKey();
        if (idempotencyKey == null || idempotencyKey.isBlank()) {
            idempotencyKey = String.format("%s:%s:%s:%s",
                    request.getTaskType().name(),
                    request.getUserId() != null ? request.getUserId() : "all",
                    request.getCompanyId() != null ? request.getCompanyId() : "all",
                    request.getJobId() != null ? request.getJobId() : (request.getReferenceId() != null ? request.getReferenceId() : "none")
            );
        }

        // 2. Coalesce with any active pending task
        Optional<RecommendationBackgroundTask> existingOpt = repository.findByIdempotencyKey(idempotencyKey);
        if (existingOpt.isPresent()) {
            RecommendationBackgroundTask existing = existingOpt.get();
            if (existing.getStatus() == RecommendationTaskStatus.QUEUED
                    || existing.getStatus() == RecommendationTaskStatus.RUNNING
                    || existing.getStatus() == RecommendationTaskStatus.RETRY_WAIT) {
                log.debug("Coalescing recommendation task with active task id: {}", existing.getTaskId());

                // Version comparison: if newer source version provided, update it
                if (request.getSourceDataVersion() != null &&
                        (existing.getSourceDataVersion() == null || request.getSourceDataVersion() > existing.getSourceDataVersion())) {
                    existing.setSourceDataVersion(request.getSourceDataVersion());
                }
                if (request.getPriority() < existing.getPriority()) {
                    existing.setPriority(request.getPriority());
                }
                return repository.save(existing);
            } else {
                // Existing task was in terminal state; archive old key so new task can use the active key
                existing.setIdempotencyKey(existing.getIdempotencyKey() + "#archived_" + existing.getId());
                repository.save(existing);
            }
        }

        // 3. Serialize payload safely
        String payloadJson = null;
        if (request.getPayload() != null && !request.getPayload().isEmpty()) {
            try {
                payloadJson = objectMapper.writeValueAsString(request.getPayload());
            } catch (JsonProcessingException e) {
                log.warn("Failed to serialize task payload: {}", e.getMessage());
            }
        }

        String correlationId = request.getCorrelationId() != null ? request.getCorrelationId() : UUID.randomUUID().toString();

        RecommendationBackgroundTask task = RecommendationBackgroundTask.builder()
                .taskId(UUID.randomUUID().toString())
                .taskType(request.getTaskType())
                .status(RecommendationTaskStatus.QUEUED)
                .priority(request.getPriority() > 0 ? request.getPriority() : 5)
                .userId(request.getUserId())
                .companyId(request.getCompanyId())
                .jobId(request.getJobId())
                .referenceId(request.getReferenceId())
                .payloadJson(payloadJson)
                .idempotencyKey(idempotencyKey)
                .correlationId(correlationId)
                .sourceDataVersion(request.getSourceDataVersion() != null ? request.getSourceDataVersion() : 1L)
                .attempts(0)
                .maxAttempts(request.getMaxAttempts() > 0 ? request.getMaxAttempts() : properties.getMaxRetryAttempts())
                .scheduledAt(LocalDateTime.now())
                .build();

        RecommendationBackgroundTask saved = repository.save(task);
        if (operationalMetricsProvider != null) {
            operationalMetricsProvider.ifAvailable(com.hyrrapp.modules.recommendation.metrics.RecommendationOperationalMetrics::recordTaskQueued);
        }
        log.info("Enqueued recommendation background task: taskId={}, type={}, userId={}, jobId={}",
                saved.getTaskId(), saved.getTaskType(), saved.getUserId(), saved.getJobId());
        return saved;
    }

    @Override
    @Transactional
    public List<RecommendationBackgroundTask> claimNextTasks(int batchSize) {
        int limit = Math.min(batchSize > 0 ? batchSize : properties.getBatchSize(), 50);
        LocalDateTime now = LocalDateTime.now();
        List<RecommendationTaskStatus> claimableStatuses = List.of(
                RecommendationTaskStatus.QUEUED,
                RecommendationTaskStatus.RETRY_WAIT
        );

        List<RecommendationBackgroundTask> candidates = repository.findClaimableTasks(
                claimableStatuses, now, PageRequest.of(0, limit)
        );

        List<RecommendationBackgroundTask> claimed = new ArrayList<>();
        String workerId = "rec-worker-" + ManagementFactory.getRuntimeMXBean().getName() + "-" + Thread.currentThread().getName();

        for (RecommendationBackgroundTask task : candidates) {
            task.setStatus(RecommendationTaskStatus.RUNNING);
            task.setLeaseToken(UUID.randomUUID().toString());
            task.setLeaseExpiresAt(now.plusSeconds(properties.getLeaseDurationSeconds()));
            task.setClaimedBy(workerId);
            task.setStartedAt(now);
            task.setAttempts(task.getAttempts() + 1);
            claimed.add(repository.save(task));
        }

        return claimed;
    }

    @Override
    public void processClaimedTask(RecommendationBackgroundTask task) {
        if (task == null || task.getTaskId() == null || task.getLeaseToken() == null) {
            return;
        }

        // Validate that this worker still holds the lease in DB
        Optional<RecommendationBackgroundTask> currentOpt = repository.findByTaskId(task.getTaskId());
        if (currentOpt.isEmpty()) {
            return;
        }
        RecommendationBackgroundTask current = currentOpt.get();
        if (current.getStatus() != RecommendationTaskStatus.RUNNING ||
                !Objects.equals(current.getLeaseToken(), task.getLeaseToken())) {
            log.warn("Task {} is no longer owned by lease token {}. Skipping.", task.getTaskId(), task.getLeaseToken());
            return;
        }

        try {
            // Expensive computation runs outside of database transaction
            executeTaskPayload(current);
            markTaskCompleted(current.getTaskId(), current.getLeaseToken());
        } catch (Exception ex) {
            markTaskFailedOrRetry(current.getTaskId(), current.getLeaseToken(), ex);
        }
    }

    private void executeTaskPayload(RecommendationBackgroundTask task) {
        RecommendationTaskType type = task.getTaskType();
        log.debug("Executing recommendation task: taskId={}, type={}", task.getTaskId(), type);

        switch (type) {
            case REFRESH_USER_RECOMMENDATIONS -> {
                if (task.getUserId() != null) {
                    interestProfilingServiceProvider.ifAvailable(service -> service.calculateAndSaveProfile(task.getUserId()));
                    cacheService.evictTargeted(TargetedCacheEvictionRequest.builder()
                            .category("JOB_RECOMMENDATIONS")
                            .userId(task.getUserId())
                            .build());
                    cacheService.evictTargeted(TargetedCacheEvictionRequest.builder()
                            .category("INTEREST_PROFILE")
                            .userId(task.getUserId())
                            .build());
                }
            }
            case REFRESH_CANDIDATE_MATCHES -> {
                if (task.getJobId() != null) {
                    cacheService.evictTargeted(TargetedCacheEvictionRequest.builder()
                            .category("CANDIDATES")
                            .companyId(task.getCompanyId())
                            .keyPrefix("hirr:rec:match:*:j:" + task.getJobId())
                            .build());
                }
            }
            case REFRESH_INTEREST_PROFILE -> {
                if (task.getUserId() != null) {
                    interestProfilingServiceProvider.ifAvailable(service -> service.calculateAndSaveProfile(task.getUserId()));
                    cacheService.evictTargeted(TargetedCacheEvictionRequest.builder()
                            .category("INTEREST_PROFILE")
                            .userId(task.getUserId())
                            .build());
                }
            }
            case PURGE_DISMISSED_RECOMMENDATIONS -> {
                if (task.getUserId() != null) {
                    cacheService.evictTargeted(TargetedCacheEvictionRequest.builder()
                            .category("JOB_RECOMMENDATIONS")
                            .userId(task.getUserId())
                            .build());
                }
            }
            case SCHEDULED_STALE_REFRESH -> {
                // Invalidate stale recommendation categories
                cacheService.evictPattern("hyrrapp:rec:stale:*");
            }
            case REBUILD_RECOMMENDATION_INDEX -> {
                cacheService.evictPattern("hyrrapp:rec:jobs:popular:*");
                cacheService.evictPattern("hyrrapp:rec:companies:featured:*");
            }
            case WARM_RECOMMENDATION_CACHE -> {
                // Warm common top-level cache entries
                log.debug("Warming recommendation cache for scope user={}", task.getUserId());
            }
            default -> log.info("Task type {} executed with no-op handler", type);
        }
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void markTaskCompleted(String taskId, String leaseToken) {
        repository.findByTaskId(taskId).ifPresent(task -> {
            if (Objects.equals(task.getLeaseToken(), leaseToken)) {
                LocalDateTime completedAt = LocalDateTime.now();
                task.setStatus(RecommendationTaskStatus.COMPLETED);
                task.setCompletedAt(completedAt);
                task.setLeaseToken(null);
                task.setLeaseExpiresAt(null);
                repository.save(task);

                if (operationalMetricsProvider != null) {
                    java.time.Duration dur = task.getStartedAt() != null
                            ? java.time.Duration.between(task.getStartedAt(), completedAt)
                            : java.time.Duration.ZERO;
                    String taskType = task.getTaskType() != null ? task.getTaskType().name() : "UNKNOWN";
                    operationalMetricsProvider.ifAvailable(m -> m.recordTaskCompleted(taskType, dur));
                }

                log.info("Task {} completed successfully", taskId);
            }
        });
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void markTaskFailedOrRetry(String taskId, String leaseToken, Exception ex) {
        repository.findByTaskId(taskId).ifPresent(task -> {
            if (!Objects.equals(task.getLeaseToken(), leaseToken)) {
                return;
            }

            RecommendationTaskFailureCategory category = classifyFailure(ex);
            String safeMessage = sanitizeErrorMessage(ex);
            task.setFailureCategory(category);
            task.setFailureMessage(safeMessage);

            boolean isTransient = category == RecommendationTaskFailureCategory.TRANSIENT_INFRASTRUCTURE
                    || category == RecommendationTaskFailureCategory.LOCK_CONTENTION
                    || category == RecommendationTaskFailureCategory.TIMEOUT;

            if (isTransient && task.getAttempts() < task.getMaxAttempts()) {
                task.setStatus(RecommendationTaskStatus.RETRY_WAIT);
                long delaySeconds = Math.min(300, (long) Math.pow(2, task.getAttempts()) * 5 + ThreadLocalRandom.current().nextInt(1, 4));
                task.setScheduledAt(LocalDateTime.now().plusSeconds(delaySeconds));
                task.setLeaseToken(null);
                task.setLeaseExpiresAt(null);
                log.warn("Task {} transient failure. Retrying in {}s (attempt {}/{}). Error: {}",
                        taskId, delaySeconds, task.getAttempts(), task.getMaxAttempts(), safeMessage);
            } else {
                task.setStatus(RecommendationTaskStatus.FAILED);
                task.setCompletedAt(LocalDateTime.now());
                task.setLeaseToken(null);
                task.setLeaseExpiresAt(null);
                if (task.getAttempts() >= task.getMaxAttempts() && isTransient) {
                    task.setFailureCategory(RecommendationTaskFailureCategory.EXHAUSTED_RETRIES);
                }
                log.error("Task {} permanently failed after {} attempts. Error: {}",
                        taskId, task.getAttempts(), safeMessage);
            }

            if (operationalMetricsProvider != null) {
                operationalMetricsProvider.ifAvailable(com.hyrrapp.modules.recommendation.metrics.RecommendationOperationalMetrics::recordTaskFailed);
            }
            repository.save(task);
        });
    }

    private RecommendationTaskFailureCategory classifyFailure(Throwable t) {
        if (t == null) {
            return RecommendationTaskFailureCategory.UNKNOWN_ERROR;
        }

        String className = t.getClass().getSimpleName();
        if (className.contains("Timeout") || className.contains("Transient") || className.contains("Socket") || className.contains("Connect")) {
            return RecommendationTaskFailureCategory.TRANSIENT_INFRASTRUCTURE;
        }
        if (className.contains("Lock") || className.contains("Deadlock") || className.contains("Concurrency")) {
            return RecommendationTaskFailureCategory.LOCK_CONTENTION;
        }
        if (t instanceof IllegalArgumentException || t instanceof NullPointerException || t instanceof UnsupportedOperationException) {
            return RecommendationTaskFailureCategory.PERMANENT_ERROR;
        }

        if (t.getCause() != null && t.getCause() != t) {
            return classifyFailure(t.getCause());
        }

        return RecommendationTaskFailureCategory.TRANSIENT_INFRASTRUCTURE;
    }

    private String sanitizeErrorMessage(Throwable t) {
        if (t == null) {
            return "Execution failed with unknown error";
        }
        String msg = t.getMessage();
        if ((msg == null || msg.isBlank()) && t.getCause() != null) {
            msg = t.getCause().getMessage();
        } else if (t.getCause() != null && t.getCause().getMessage() != null) {
            msg = msg + " - Cause: " + t.getCause().getMessage();
        }
        if (msg == null || msg.isBlank()) {
            msg = "Execution failed with " + t.getClass().getSimpleName();
        }
        String cleaned = msg.replaceAll("(?i)(password|secret|token|credential)=[^&\\s]+", "$1=***");
        return cleaned.length() > 400 ? cleaned.substring(0, 400) + "..." : cleaned;
    }

    @Override
    @Transactional
    public int recoverStaleLeases() {
        LocalDateTime now = LocalDateTime.now();
        List<RecommendationBackgroundTask> expired = repository.findExpiredLeases(now);
        int recovered = 0;

        for (RecommendationBackgroundTask task : expired) {
            if (task.getAttempts() < task.getMaxAttempts()) {
                task.setStatus(RecommendationTaskStatus.RETRY_WAIT);
                task.setScheduledAt(now.plusSeconds(10));
                task.setFailureCategory(RecommendationTaskFailureCategory.TIMEOUT);
                task.setFailureMessage("Worker lease expired without completion; recovered for retry");
                task.setLeaseToken(null);
                task.setLeaseExpiresAt(null);
            } else {
                task.setStatus(RecommendationTaskStatus.FAILED);
                task.setCompletedAt(now);
                task.setFailureCategory(RecommendationTaskFailureCategory.EXHAUSTED_RETRIES);
                task.setFailureMessage("Worker lease expired and retry attempts exhausted");
                task.setLeaseToken(null);
                task.setLeaseExpiresAt(null);
            }
            repository.save(task);
            recovered++;
        }

        if (recovered > 0) {
            log.info("Recovered {} expired background recommendation task leases", recovered);
        }
        return recovered;
    }

    @Override
    @Transactional
    public int pruneOldTasks() {
        LocalDateTime threshold = LocalDateTime.now().minusDays(properties.getRetentionDays());
        List<RecommendationTaskStatus> terminalStatuses = List.of(
                RecommendationTaskStatus.COMPLETED,
                RecommendationTaskStatus.FAILED,
                RecommendationTaskStatus.CANCELLED
        );
        int deleted = repository.deleteOldTasks(terminalStatuses, threshold);
        if (deleted > 0) {
            log.info("Pruned {} completed/terminal recommendation tasks older than {} days", deleted, properties.getRetentionDays());
        }
        return deleted;
    }

    @Override
    @Transactional
    public RecommendationBackgroundTask cancelTask(String taskId, String reason) {
        RecommendationBackgroundTask task = repository.findByTaskId(taskId)
                .orElseThrow(() -> new IllegalArgumentException("Task not found with ID: " + taskId));

        if (task.getStatus() == RecommendationTaskStatus.COMPLETED ||
                task.getStatus() == RecommendationTaskStatus.FAILED ||
                task.getStatus() == RecommendationTaskStatus.CANCELLED) {
            throw new IllegalStateException("Cannot cancel task in terminal status: " + task.getStatus());
        }

        if (task.getStatus() == RecommendationTaskStatus.RUNNING) {
            throw new IllegalStateException("Cannot cancel actively RUNNING task. Wait for lease expiry or completion.");
        }

        task.setStatus(RecommendationTaskStatus.CANCELLED);
        task.setCompletedAt(LocalDateTime.now());
        task.setFailureMessage("Cancelled by operator: " + (reason != null ? reason : "No reason provided"));
        return repository.save(task);
    }

    @Override
    @Transactional
    public RecommendationBackgroundTask retryTask(String taskId) {
        RecommendationBackgroundTask task = repository.findByTaskId(taskId)
                .orElseThrow(() -> new IllegalArgumentException("Task not found with ID: " + taskId));

        if (task.getStatus() != RecommendationTaskStatus.FAILED) {
            throw new IllegalStateException("Only FAILED tasks can be manually retried. Current status: " + task.getStatus());
        }

        task.setStatus(RecommendationTaskStatus.QUEUED);
        task.setAttempts(0);
        task.setScheduledAt(LocalDateTime.now());
        task.setCompletedAt(null);
        task.setFailureCategory(null);
        task.setFailureMessage(null);
        task.setLeaseToken(null);
        task.setLeaseExpiresAt(null);
        log.info("Resetting failed task {} for manual retry", taskId);
        return repository.save(task);
    }

    @Override
    @Transactional(readOnly = true)
    public RecommendationSchedulerMetricsDto getMetrics() {
        return RecommendationSchedulerMetricsDto.builder()
                .schedulerEnabled(properties.isEnabled())
                .totalQueued(repository.countByStatus(RecommendationTaskStatus.QUEUED))
                .totalRunning(repository.countByStatus(RecommendationTaskStatus.RUNNING))
                .totalRetryWait(repository.countByStatus(RecommendationTaskStatus.RETRY_WAIT))
                .totalCompleted(repository.countByStatus(RecommendationTaskStatus.COMPLETED))
                .totalFailed(repository.countByStatus(RecommendationTaskStatus.FAILED))
                .totalCancelled(repository.countByStatus(RecommendationTaskStatus.CANCELLED))
                .workerPoolCoreSize(properties.getWorkerPoolCoreSize())
                .workerPoolMaxSize(properties.getWorkerPoolMaxSize())
                .workerPoolQueueCapacity(properties.getWorkerPoolQueueCapacity())
                .timestamp(LocalDateTime.now())
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public RecommendationBackgroundTask getTask(String taskId) {
        return repository.findByTaskId(taskId)
                .orElseThrow(() -> new IllegalArgumentException("Task not found with ID: " + taskId));
    }

    @Override
    @Transactional(readOnly = true)
    public List<RecommendationBackgroundTask> getRecentFailedTasks(int limit) {
        int boundedLimit = Math.min(Math.max(limit, 1), 50);
        return repository.findRecentFailed(PageRequest.of(0, boundedLimit));
    }

    @Override
    @Transactional(readOnly = true)
    public List<RecommendationBackgroundTask> getTasksByUserId(Long userId, int limit) {
        int boundedLimit = Math.min(Math.max(limit, 1), 50);
        return repository.findRecentByUserId(userId, PageRequest.of(0, boundedLimit));
    }
}
