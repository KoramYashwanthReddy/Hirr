package com.hyrrapp.modules.featureflag.service.impl;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.featureflag.dto.UpdateFeatureEnvironmentConfigRequest;
import com.hyrrapp.modules.featureflag.dto.UpdateRolloutRequest;
import com.hyrrapp.modules.featureflag.entity.*;
import com.hyrrapp.modules.featureflag.repository.*;
import com.hyrrapp.modules.featureflag.service.EnvironmentService;
import com.hyrrapp.modules.featureflag.service.FeatureFlagService;
import com.hyrrapp.modules.featureflag.service.FeatureScheduleExecutionEngine;
import com.hyrrapp.modules.featureflag.service.RolloutService;
import com.hyrrapp.modules.superadmin.service.SuperAdminAuditLogService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.Collections;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
@Slf4j
public class FeatureScheduleExecutionEngineImpl implements FeatureScheduleExecutionEngine {

    private final FeatureFlagScheduleRepository scheduleRepository;
    private final FeatureFlagScheduleHistoryRepository historyRepository;
    private final FeatureFlagRepository featureFlagRepository;
    private final EnvironmentRepository environmentRepository;
    private final FeatureFlagRolloutRepository rolloutRepository;
    private final FeatureFlagService featureFlagService;
    private final EnvironmentService environmentService;
    private final RolloutService rolloutService;
    private final SuperAdminAuditLogService auditLogService;
    private final ObjectMapper objectMapper;

    private Clock clock = Clock.systemUTC();

    public void setClock(Clock clock) {
        if (clock != null) {
            this.clock = clock;
        }
    }

    @Override
    @Transactional
    public int processDueSchedules() {
        Instant now = clock.instant();
        // Bounded batch of due schedules
        List<FeatureFlagSchedule> dueSchedules = scheduleRepository.findDueSchedules(now, PageRequest.of(0, 50));
        if (dueSchedules.isEmpty()) {
            return 0;
        }

        int processedCount = 0;
        for (FeatureFlagSchedule schedule : dueSchedules) {
            // Atomic conditional update ensures only one worker claims this schedule
            int claimed = scheduleRepository.claimScheduleForExecution(schedule.getId(), ScheduleStatus.EXECUTING, now);
            if (claimed == 1) {
                try {
                    executeClaimedSchedule(schedule.getId(), false, "SYSTEM_SCHEDULER");
                    processedCount++;
                } catch (Exception ex) {
                    log.error("Unhandled error processing schedule ID {}: {}", schedule.getId(), ex.getMessage(), ex);
                }
            } else {
                log.debug("Schedule ID {} was already claimed by another worker instance", schedule.getId());
            }
        }
        return processedCount;
    }

    @Override
    @Transactional
    public boolean executeSchedule(Long scheduleId, boolean isManualRetry, String executor) {
        FeatureFlagSchedule schedule = scheduleRepository.findById(scheduleId)
                .orElseThrow(() -> new IllegalArgumentException("Schedule not found with ID: " + scheduleId));

        if (isManualRetry) {
            if (schedule.getStatus() != ScheduleStatus.FAILED) {
                throw new IllegalStateException("Only FAILED schedules can be retried. Current status: " + schedule.getStatus());
            }
            schedule.setStatus(ScheduleStatus.EXECUTING);
            schedule.setAttemptCount(schedule.getAttemptCount() + 1);
            schedule.setLastAttemptAt(clock.instant());
            scheduleRepository.save(schedule);
        }

        return executeClaimedSchedule(scheduleId, isManualRetry, executor);
    }

    private boolean executeClaimedSchedule(Long scheduleId, boolean isManualRetry, String executor) {
        long startTime = System.currentTimeMillis();
        Instant executedAt = clock.instant();

        FeatureFlagSchedule schedule = scheduleRepository.findById(scheduleId)
                .orElseThrow(() -> new IllegalArgumentException("Schedule not found: " + scheduleId));

        String actor = (executor != null && !executor.isBlank()) ? executor : "SYSTEM_SCHEDULER";
        Long actorId = schedule.getCreatedById();

        try {
            // Validate target feature flag
            FeatureFlag flag = schedule.getFeatureFlag();
            if (flag == null || flag.getStatus() == FeatureFlagStatus.ARCHIVED) {
                throw new IllegalStateException("Target feature flag is missing or archived.");
            }

            // Validate environment if present
            Environment env = schedule.getEnvironment();
            if (env != null && env.getStatus() != EnvironmentStatus.ACTIVE) {
                throw new IllegalStateException("Target environment '" + env.getKey() + "' is not active.");
            }

            // Validate rollout if present
            FeatureFlagRollout rollout = schedule.getRollout();
            if (rollout != null && (rollout.getStatus() == RolloutStatus.ARCHIVED || rollout.getStatus() == RolloutStatus.STOPPED)) {
                throw new IllegalStateException("Target rollout is archived or stopped.");
            }

            Map<String, Object> payload = parsePayload(schedule.getPayloadJson());

            // Execute through domain services
            applyOperation(schedule, flag, env, rollout, payload, actor, actorId);

            // Mark successful completion
            schedule.setStatus(ScheduleStatus.COMPLETED);
            schedule.setExecutedAt(executedAt);
            schedule.setLastErrorCode(null);
            schedule.setFailureReason(null);
            schedule.setNextRetryAt(null);
            schedule.setUpdatedBy(actor);
            scheduleRepository.save(schedule);

            recordHistory(schedule, ScheduleStatus.COMPLETED, executedAt, null, null,
                    System.currentTimeMillis() - startTime, actor);

            auditLogService.logAction(
                    actorId,
                    actor,
                    schedule.getId(),
                    flag.getFlagKey(),
                    "FEATURE_SCHEDULE_COMPLETED",
                    String.format("Scheduled operation '%s' completed successfully for feature '%s'",
                            schedule.getOperationType(), flag.getFlagKey())
            );

            log.info("Schedule ID {} ('{}') successfully executed", schedule.getId(), schedule.getName());
            return true;

        } catch (Exception ex) {
            long duration = System.currentTimeMillis() - startTime;
            String errorCode = determineErrorCode(ex);
            String failureDescription = sanitizeErrorMessage(ex.getMessage());

            boolean canRetry = schedule.getAttemptCount() < schedule.getMaxRetries() && isRetryableError(errorCode);
            if (canRetry) {
                long backoffSeconds = (long) Math.min(3600, Math.pow(2, schedule.getAttemptCount()) * 30);
                schedule.setNextRetryAt(executedAt.plusSeconds(backoffSeconds));
                log.warn("Schedule ID {} failed (attempt {}/{}). Next retry scheduled in {} seconds. Error: {}",
                        schedule.getId(), schedule.getAttemptCount(), schedule.getMaxRetries(), backoffSeconds, failureDescription);
            } else {
                schedule.setNextRetryAt(null);
                log.error("Schedule ID {} permanently failed (attempt {}/{}). Error: {}",
                        schedule.getId(), schedule.getAttemptCount(), schedule.getMaxRetries(), failureDescription);
            }

            schedule.setStatus(ScheduleStatus.FAILED);
            schedule.setLastErrorCode(errorCode);
            schedule.setFailureReason(failureDescription);
            schedule.setUpdatedBy(actor);
            scheduleRepository.save(schedule);

            recordHistory(schedule, ScheduleStatus.FAILED, executedAt, errorCode, failureDescription, duration, actor);

            String flagKey = (schedule.getFeatureFlag() != null) ? schedule.getFeatureFlag().getFlagKey() : "UNKNOWN";
            auditLogService.logAction(
                    actorId,
                    actor,
                    schedule.getId(),
                    flagKey,
                    "FEATURE_SCHEDULE_FAILED",
                    String.format("Scheduled operation '%s' failed for feature '%s': %s",
                            schedule.getOperationType(), flagKey, failureDescription)
            );

            return false;
        }
    }

    private void applyOperation(
            FeatureFlagSchedule schedule,
            FeatureFlag flag,
            Environment env,
            FeatureFlagRollout rollout,
            Map<String, Object> payload,
            String actor,
            Long actorId
    ) {
        switch (schedule.getOperationType()) {
            case FEATURE_ACTIVATE -> {
                if (env != null) {
                    environmentService.updateFeatureEnvironmentConfig(
                            env.getId(),
                            flag.getId(),
                            new UpdateFeatureEnvironmentConfigRequest(true),
                            actorId,
                            actor
                    );
                } else {
                    featureFlagService.toggleFeatureFlag(flag.getId(), "ACTIVE", actor, actorId);
                }
            }
            case FEATURE_DEACTIVATE -> {
                if (env != null) {
                    environmentService.updateFeatureEnvironmentConfig(
                            env.getId(),
                            flag.getId(),
                            new UpdateFeatureEnvironmentConfigRequest(false),
                            actorId,
                            actor
                    );
                } else {
                    featureFlagService.toggleFeatureFlag(flag.getId(), "DISABLED", actor, actorId);
                }
            }
            case ROLLOUT_PERCENTAGE_UPDATE -> {
                if (rollout == null) {
                    throw new IllegalStateException("Rollout percentage update requires a target rollout.");
                }
                Integer targetPercentage = null;
                if (payload != null && payload.containsKey("rolloutPercentage")) {
                    Object val = payload.get("rolloutPercentage");
                    if (val instanceof Number num) {
                        targetPercentage = num.intValue();
                    }
                }
                if (targetPercentage == null || targetPercentage < 0 || targetPercentage > 100) {
                    throw new IllegalArgumentException("Valid rollout percentage (0-100) is required in payload.");
                }

                UpdateRolloutRequest rolloutReq = UpdateRolloutRequest.builder()
                        .name(rollout.getName())
                        .description(rollout.getDescription())
                        .rolloutPercentage(targetPercentage)
                        .rolloutUnit(rollout.getRolloutUnit())
                        .build();

                rolloutService.updateRollout(rollout.getId(), rolloutReq, actorId, actor);
            }
            case ENVIRONMENT_CONFIG_UPDATE -> {
                if (env == null) {
                    throw new IllegalStateException("Environment configuration update requires a target environment.");
                }
                Boolean enabled = true;
                if (payload != null && payload.containsKey("enabled")) {
                    enabled = Boolean.parseBoolean(String.valueOf(payload.get("enabled")));
                }
                environmentService.updateFeatureEnvironmentConfig(
                        env.getId(),
                        flag.getId(),
                        new UpdateFeatureEnvironmentConfigRequest(enabled),
                        actorId,
                        actor
                );
            }
            case ROLLOUT_STATUS_CHANGE -> {
                if (rollout == null) {
                    throw new IllegalStateException("Rollout status change requires a target rollout.");
                }
                String targetStatus = (payload != null && payload.containsKey("status"))
                        ? String.valueOf(payload.get("status")).trim().toUpperCase()
                        : "ACTIVE";

                switch (targetStatus) {
                    case "ACTIVE" -> rolloutService.activateRollout(rollout.getId(), actorId, actor);
                    case "PAUSED" -> rolloutService.pauseRollout(rollout.getId(), actorId, actor);
                    case "RESUMED" -> rolloutService.resumeRollout(rollout.getId(), actorId, actor);
                    case "STOPPED" -> rolloutService.stopRollout(rollout.getId(), actorId, actor);
                    default -> throw new IllegalArgumentException("Unsupported rollout status: " + targetStatus);
                }
            }
        }
    }

    @Override
    @Transactional
    public int recoverStaleExecutingClaims(long staleThresholdMinutes) {
        Instant threshold = clock.instant().minusSeconds(staleThresholdMinutes * 60);
        List<FeatureFlagSchedule> staleList = scheduleRepository.findStaleExecutingSchedules(threshold);
        if (staleList.isEmpty()) {
            return 0;
        }

        int recovered = 0;
        for (FeatureFlagSchedule schedule : staleList) {
            log.warn("Recovering stale executing schedule ID {} (last attempted at {})", schedule.getId(), schedule.getLastAttemptAt());
            boolean canRetry = schedule.getAttemptCount() < schedule.getMaxRetries();
            schedule.setStatus(ScheduleStatus.FAILED);
            schedule.setLastErrorCode("STALE_EXECUTION_TIMEOUT");
            schedule.setFailureReason("Execution timed out or node terminated unexpectedly.");
            if (canRetry) {
                schedule.setNextRetryAt(clock.instant().plusSeconds(60));
            } else {
                schedule.setNextRetryAt(null);
            }
            scheduleRepository.save(schedule);

            recordHistory(schedule, ScheduleStatus.FAILED, clock.instant(), "STALE_EXECUTION_TIMEOUT",
                    "Execution timed out or node terminated unexpectedly.", 0L, "RECOVERY_SYSTEM");
            recovered++;
        }
        return recovered;
    }

    private void recordHistory(
            FeatureFlagSchedule schedule,
            ScheduleStatus status,
            Instant executedAt,
            String errorCode,
            String errorMessage,
            Long durationMs,
            String executor
    ) {
        FeatureFlagScheduleHistory history = FeatureFlagScheduleHistory.builder()
                .schedule(schedule)
                .attemptNumber(schedule.getAttemptCount())
                .status(status)
                .executedAt(executedAt)
                .errorCode(errorCode)
                .errorMessage(errorMessage)
                .durationMs(durationMs)
                .executor(executor)
                .build();
        historyRepository.save(history);
    }

    private Map<String, Object> parsePayload(String payloadJson) {
        if (payloadJson == null || payloadJson.isBlank()) {
            return Collections.emptyMap();
        }
        try {
            return objectMapper.readValue(payloadJson, new TypeReference<Map<String, Object>>() {});
        } catch (Exception ex) {
            log.warn("Failed to parse schedule payload JSON: {}", payloadJson);
            return Collections.emptyMap();
        }
    }

    private String determineErrorCode(Exception ex) {
        if (ex instanceof IllegalArgumentException) {
            return "INVALID_OPERATION_PAYLOAD";
        } else if (ex instanceof IllegalStateException) {
            return "TARGET_STATE_INVALID";
        }
        return "EXECUTION_FAILURE";
    }

    private String sanitizeErrorMessage(String msg) {
        if (msg == null || msg.isBlank()) {
            return "An internal error occurred during scheduled execution.";
        }
        if (msg.length() > 500) {
            return msg.substring(0, 500);
        }
        return msg;
    }

    private boolean isRetryableError(String errorCode) {
        // Validation errors and target state errors are not automatically retryable
        return !"INVALID_OPERATION_PAYLOAD".equals(errorCode) && !"TARGET_STATE_INVALID".equals(errorCode);
    }
}
