package com.hyrrapp.modules.featureflag.service.impl;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.featureflag.dto.*;
import com.hyrrapp.modules.featureflag.entity.*;
import com.hyrrapp.modules.featureflag.repository.*;
import com.hyrrapp.modules.featureflag.service.*;
import com.hyrrapp.modules.superadmin.service.SuperAdminAuditLogService;
import jakarta.persistence.criteria.Predicate;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.*;

@Service
@RequiredArgsConstructor
@Slf4j
public class FeatureScheduleServiceImpl implements FeatureScheduleService {

    private final FeatureFlagScheduleRepository scheduleRepository;
    private final FeatureFlagScheduleHistoryRepository historyRepository;
    private final FeatureFlagRepository featureFlagRepository;
    private final EnvironmentRepository environmentRepository;
    private final FeatureFlagRolloutRepository rolloutRepository;
    private final FeatureScheduleTimeService timeService;
    private final FeatureScheduleExecutionEngine executionEngine;
    private final SuperAdminAuditLogService auditLogService;
    private final ObjectMapper objectMapper;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private FeatureAuditService featureAuditService;

    private Clock clock = Clock.systemUTC();

    public void setClock(Clock clock) {
        if (clock != null) {
            this.clock = clock;
        }
    }

    @Override
    @Transactional
    public FeatureScheduleResponse createSchedule(CreateFeatureScheduleRequest request, Long actorId, String actorEmail) {
        if (request == null) {
            throw new BadRequestException("Request body cannot be null.");
        }

        // Validate Feature Flag
        FeatureFlag flag = featureFlagRepository.findById(request.getFeatureFlagId())
                .orElseThrow(() -> new ResourceNotFoundException("FeatureFlag", "id", request.getFeatureFlagId()));

        if (flag.getStatus() == FeatureFlagStatus.ARCHIVED) {
            throw new BadRequestException("Cannot create a schedule for an archived feature flag.");
        }

        // Validate Environment if specified
        Environment env = null;
        if (request.getEnvironmentId() != null) {
            env = environmentRepository.findById(request.getEnvironmentId())
                    .orElseThrow(() -> new ResourceNotFoundException("Environment", "id", request.getEnvironmentId()));
            if (env.getStatus() != EnvironmentStatus.ACTIVE) {
                throw new BadRequestException("Cannot schedule operations for an inactive or archived environment.");
            }
        }

        // Validate Rollout if specified
        FeatureFlagRollout rollout = null;
        if (request.getRolloutId() != null) {
            rollout = rolloutRepository.findById(request.getRolloutId())
                    .orElseThrow(() -> new ResourceNotFoundException("FeatureFlagRollout", "id", request.getRolloutId()));
            if (rollout.getStatus() == RolloutStatus.ARCHIVED || rollout.getStatus() == RolloutStatus.STOPPED) {
                throw new BadRequestException("Cannot schedule operations for an archived or stopped rollout.");
            }
        }

        // Validate Operation-Specific Constraints
        validateOperationPrerequisites(request.getOperationType(), env, rollout, request.getPayload());

        // Resolve and validate execution time with timezone & DST validation
        Instant scheduledInstant = timeService.resolveScheduledInstant(
                request.getScheduledTime(),
                request.getLocalDateTime(),
                request.getTimezone()
        );
        timeService.validateFutureTime(scheduledInstant, request.getTimezone());

        ScheduleStatus initialStatus = request.getInitialStatus() != null ? request.getInitialStatus() : ScheduleStatus.SCHEDULED;
        if (initialStatus != ScheduleStatus.SCHEDULED && initialStatus != ScheduleStatus.DRAFT) {
            throw new BadRequestException("Initial status must be either SCHEDULED or DRAFT.");
        }

        String payloadJson = serializePayload(request.getPayload());
        String actor = (actorEmail != null && !actorEmail.isBlank()) ? actorEmail : "SYSTEM";

        FeatureFlagSchedule schedule = FeatureFlagSchedule.builder()
                .name(request.getName().trim())
                .description(request.getDescription())
                .operationType(request.getOperationType())
                .featureFlag(flag)
                .environment(env)
                .rollout(rollout)
                .payloadJson(payloadJson)
                .scheduledTime(scheduledInstant)
                .requestedTimezone(request.getTimezone().trim())
                .status(initialStatus)
                .maxRetries(request.getMaxRetries() != null ? request.getMaxRetries() : 3)
                .createdBy(actor)
                .createdById(actorId)
                .updatedBy(actor)
                .build();

        FeatureFlagSchedule saved = scheduleRepository.save(schedule);

        auditLogService.logAction(
                actorId,
                actor,
                saved.getId(),
                flag.getFlagKey(),
                "FEATURE_SCHEDULE_CREATED",
                String.format("Created %s schedule '%s' for feature '%s' at %s (%s)",
                        saved.getStatus(), saved.getName(), flag.getFlagKey(),
                        timeService.formatForTimezone(saved.getScheduledTime(), saved.getRequestedTimezone()),
                        saved.getRequestedTimezone())
        );

        if (featureAuditService != null) {
            featureAuditService.recordEvent(
                    AuditCategory.CONFIGURATION,
                    "SCHEDULE_CREATED",
                    AuditResourceType.SCHEDULE,
                    saved.getId().toString(),
                    flag.getFlagKey(),
                    saved.getEnvironment() != null ? saved.getEnvironment().getKey() : null,
                    null,
                    actorId,
                    actor,
                    "SUPER_ADMIN",
                    AuditOutcome.SUCCESS,
                    "SCHEDULE_CREATE",
                    String.format("Created %s schedule '%s' for feature '%s' (%s)", saved.getStatus(), saved.getName(), flag.getFlagKey(), saved.getOperationType()),
                    null,
                    saved
            );
        }

        log.info("Schedule created with ID {} by actor '{}'", saved.getId(), actor);
        return mapToResponse(saved);
    }

    @Override
    @Transactional
    public FeatureScheduleResponse updateSchedule(Long scheduleId, UpdateFeatureScheduleRequest request, Long actorId, String actorEmail) {
        FeatureFlagSchedule schedule = scheduleRepository.findById(scheduleId)
                .orElseThrow(() -> new ResourceNotFoundException("FeatureFlagSchedule", "id", scheduleId));

        if (schedule.getStatus() != ScheduleStatus.DRAFT && schedule.getStatus() != ScheduleStatus.SCHEDULED) {
            throw new BadRequestException("Cannot edit a schedule in " + schedule.getStatus() + " status.");
        }

        String actor = (actorEmail != null && !actorEmail.isBlank()) ? actorEmail : "SYSTEM";

        if (request.getName() != null && !request.getName().isBlank()) {
            schedule.setName(request.getName().trim());
        }
        if (request.getDescription() != null) {
            schedule.setDescription(request.getDescription());
        }

        if (request.getTimezone() != null && !request.getTimezone().isBlank()) {
            schedule.setRequestedTimezone(request.getTimezone().trim());
        }

        if (request.getScheduledTime() != null || request.getLocalDateTime() != null) {
            Instant newInstant = timeService.resolveScheduledInstant(
                    request.getScheduledTime(),
                    request.getLocalDateTime(),
                    schedule.getRequestedTimezone()
            );
            timeService.validateFutureTime(newInstant, schedule.getRequestedTimezone());
            schedule.setScheduledTime(newInstant);
        }

        if (request.getPayload() != null) {
            validateOperationPrerequisites(schedule.getOperationType(), schedule.getEnvironment(), schedule.getRollout(), request.getPayload());
            schedule.setPayloadJson(serializePayload(request.getPayload()));
        }

        if (request.getMaxRetries() != null) {
            schedule.setMaxRetries(request.getMaxRetries());
        }

        if (request.getStatus() != null) {
            validateStatusTransition(schedule.getStatus(), request.getStatus());
            schedule.setStatus(request.getStatus());
        }

        schedule.setUpdatedBy(actor);
        FeatureFlagSchedule updated = scheduleRepository.save(schedule);

        auditLogService.logAction(
                actorId,
                actor,
                updated.getId(),
                updated.getFeatureFlag().getFlagKey(),
                "FEATURE_SCHEDULE_UPDATED",
                String.format("Updated schedule '%s' for flag '%s'", updated.getName(), updated.getFeatureFlag().getFlagKey())
        );

        if (featureAuditService != null) {
            featureAuditService.recordEvent(
                    AuditCategory.CONFIGURATION,
                    "SCHEDULE_UPDATED",
                    AuditResourceType.SCHEDULE,
                    updated.getId().toString(),
                    updated.getFeatureFlag().getFlagKey(),
                    updated.getEnvironment() != null ? updated.getEnvironment().getKey() : null,
                    null,
                    actorId,
                    actor,
                    "SUPER_ADMIN",
                    AuditOutcome.SUCCESS,
                    "SCHEDULE_UPDATE",
                    String.format("Updated schedule '%s' for flag '%s'", updated.getName(), updated.getFeatureFlag().getFlagKey()),
                    null,
                    updated
            );
        }

        return mapToResponse(updated);
    }

    @Override
    @Transactional(readOnly = true)
    public FeatureScheduleResponse getScheduleById(Long scheduleId) {
        FeatureFlagSchedule schedule = scheduleRepository.findById(scheduleId)
                .orElseThrow(() -> new ResourceNotFoundException("FeatureFlagSchedule", "id", scheduleId));
        return mapToResponse(schedule);
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<FeatureScheduleResponse> getSchedules(
            Long featureFlagId,
            Long environmentId,
            ScheduleStatus status,
            ScheduleOperationType operationType,
            String search,
            Pageable pageable
    ) {
        Specification<FeatureFlagSchedule> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();

            if (featureFlagId != null) {
                predicates.add(cb.equal(root.get("featureFlag").get("id"), featureFlagId));
            }
            if (environmentId != null) {
                predicates.add(cb.equal(root.get("environment").get("id"), environmentId));
            }
            if (status != null) {
                predicates.add(cb.equal(root.get("status"), status));
            }
            if (operationType != null) {
                predicates.add(cb.equal(root.get("operationType"), operationType));
            }
            if (search != null && !search.isBlank()) {
                String pattern = "%" + search.trim().toLowerCase() + "%";
                Predicate nameMatch = cb.like(cb.lower(root.get("name")), pattern);
                Predicate descMatch = cb.like(cb.lower(root.get("description")), pattern);
                Predicate flagMatch = cb.like(cb.lower(root.get("featureFlag").get("flagKey")), pattern);
                predicates.add(cb.or(nameMatch, descMatch, flagMatch));
            }

            return cb.and(predicates.toArray(new Predicate[0]));
        };

        Page<FeatureFlagSchedule> page = scheduleRepository.findAll(spec, pageable);
        return PageResponse.of(page, this::mapToResponse);
    }

    @Override
    @Transactional
    public FeatureScheduleResponse cancelSchedule(Long scheduleId, Long actorId, String actorEmail) {
        FeatureFlagSchedule schedule = scheduleRepository.findById(scheduleId)
                .orElseThrow(() -> new ResourceNotFoundException("FeatureFlagSchedule", "id", scheduleId));

        if (schedule.getStatus() != ScheduleStatus.SCHEDULED && schedule.getStatus() != ScheduleStatus.DRAFT) {
            throw new BadRequestException("Cannot cancel a schedule with status " + schedule.getStatus() +
                    ". Only SCHEDULED or DRAFT schedules can be cancelled.");
        }

        String actor = (actorEmail != null && !actorEmail.isBlank()) ? actorEmail : "SYSTEM";
        schedule.setStatus(ScheduleStatus.CANCELLED);
        schedule.setUpdatedBy(actor);
        FeatureFlagSchedule cancelled = scheduleRepository.save(schedule);

        auditLogService.logAction(
                actorId,
                actor,
                cancelled.getId(),
                cancelled.getFeatureFlag().getFlagKey(),
                "FEATURE_SCHEDULE_CANCELLED",
                String.format("Cancelled schedule '%s'", cancelled.getName())
        );

        if (featureAuditService != null) {
            featureAuditService.recordEvent(
                    AuditCategory.LIFECYCLE,
                    "SCHEDULE_CANCELLED",
                    AuditResourceType.SCHEDULE,
                    cancelled.getId().toString(),
                    cancelled.getFeatureFlag().getFlagKey(),
                    cancelled.getEnvironment() != null ? cancelled.getEnvironment().getKey() : null,
                    null,
                    actorId,
                    actor,
                    "SUPER_ADMIN",
                    AuditOutcome.SUCCESS,
                    "SCHEDULE_CANCEL",
                    String.format("Cancelled schedule '%s'", cancelled.getName()),
                    null,
                    cancelled
            );
        }

        return mapToResponse(cancelled);
    }

    @Override
    @Transactional
    public FeatureScheduleResponse retrySchedule(Long scheduleId, Long actorId, String actorEmail) {
        FeatureFlagSchedule schedule = scheduleRepository.findById(scheduleId)
                .orElseThrow(() -> new ResourceNotFoundException("FeatureFlagSchedule", "id", scheduleId));

        if (schedule.getStatus() != ScheduleStatus.FAILED) {
            throw new BadRequestException("Only FAILED schedules can be retried. Current status: " + schedule.getStatus());
        }

        String actor = (actorEmail != null && !actorEmail.isBlank()) ? actorEmail : "SYSTEM";

        auditLogService.logAction(
                actorId,
                actor,
                schedule.getId(),
                schedule.getFeatureFlag().getFlagKey(),
                "FEATURE_SCHEDULE_RETRY_REQUESTED",
                String.format("Manual retry requested for failed schedule '%s'", schedule.getName())
        );

        executionEngine.executeSchedule(scheduleId, true, actor);

        FeatureFlagSchedule reloaded = scheduleRepository.findById(scheduleId).orElse(schedule);

        if (featureAuditService != null) {
            featureAuditService.recordEvent(
                    AuditCategory.OPERATIONAL,
                    "SCHEDULE_RETRIED",
                    AuditResourceType.SCHEDULE,
                    schedule.getId().toString(),
                    schedule.getFeatureFlag().getFlagKey(),
                    schedule.getEnvironment() != null ? schedule.getEnvironment().getKey() : null,
                    null,
                    actorId,
                    actor,
                    "SUPER_ADMIN",
                    AuditOutcome.SUCCESS,
                    "SCHEDULE_RETRY",
                    String.format("Manual retry requested for failed schedule '%s'", schedule.getName()),
                    null,
                    reloaded
            );
        }

        return mapToResponse(reloaded);
    }

    @Override
    @Transactional(readOnly = true)
    public List<FeatureScheduleHistoryResponse> getScheduleHistory(Long scheduleId) {
        scheduleRepository.findById(scheduleId)
                .orElseThrow(() -> new ResourceNotFoundException("FeatureFlagSchedule", "id", scheduleId));

        List<FeatureFlagScheduleHistory> histories = historyRepository.findByScheduleIdOrderByAttemptNumberDesc(scheduleId);
        return histories.stream().map(h -> FeatureScheduleHistoryResponse.builder()
                .id(h.getId())
                .scheduleId(scheduleId)
                .attemptNumber(h.getAttemptNumber())
                .status(h.getStatus())
                .executedAt(h.getExecutedAt())
                .executedAtFormatted(timeService.formatForTimezone(h.getExecutedAt(), "UTC"))
                .errorCode(h.getErrorCode())
                .errorMessage(h.getErrorMessage())
                .durationMs(h.getDurationMs())
                .executor(h.getExecutor())
                .build()
        ).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public FeatureScheduleStatsResponse getScheduleStats() {
        Instant now = clock.instant();
        return FeatureScheduleStatsResponse.builder()
                .totalSchedules(scheduleRepository.count())
                .upcomingSchedules(scheduleRepository.countUpcomingSchedules(now))
                .completedSchedules(scheduleRepository.countByStatus(ScheduleStatus.COMPLETED))
                .failedSchedules(scheduleRepository.countByStatus(ScheduleStatus.FAILED))
                .draftSchedules(scheduleRepository.countByStatus(ScheduleStatus.DRAFT))
                .cancelledSchedules(scheduleRepository.countByStatus(ScheduleStatus.CANCELLED))
                .build();
    }

    private void validateOperationPrerequisites(
            ScheduleOperationType operationType,
            Environment env,
            FeatureFlagRollout rollout,
            Map<String, Object> payload
    ) {
        if (operationType == ScheduleOperationType.ROLLOUT_PERCENTAGE_UPDATE) {
            if (rollout == null) {
                throw new BadRequestException("Target rollout is required for ROLLOUT_PERCENTAGE_UPDATE operation.");
            }
            if (payload == null || !payload.containsKey("rolloutPercentage")) {
                throw new BadRequestException("'rolloutPercentage' (0-100) must be provided in the payload.");
            }
            try {
                int percentage = Integer.parseInt(String.valueOf(payload.get("rolloutPercentage")));
                if (percentage < 0 || percentage > 100) {
                    throw new BadRequestException("Rollout percentage must be between 0 and 100 inclusive.");
                }
            } catch (NumberFormatException e) {
                throw new BadRequestException("Invalid rollout percentage value. Must be an integer between 0 and 100.");
            }
        } else if (operationType == ScheduleOperationType.ENVIRONMENT_CONFIG_UPDATE) {
            if (env == null) {
                throw new BadRequestException("Target environment is required for ENVIRONMENT_CONFIG_UPDATE operation.");
            }
        } else if (operationType == ScheduleOperationType.ROLLOUT_STATUS_CHANGE) {
            if (rollout == null) {
                throw new BadRequestException("Target rollout is required for ROLLOUT_STATUS_CHANGE operation.");
            }
        }
    }

    private void validateStatusTransition(ScheduleStatus current, ScheduleStatus target) {
        if (current == target) {
            return;
        }
        if (current == ScheduleStatus.DRAFT && (target == ScheduleStatus.SCHEDULED || target == ScheduleStatus.CANCELLED)) {
            return;
        }
        if (current == ScheduleStatus.SCHEDULED && (target == ScheduleStatus.DRAFT || target == ScheduleStatus.CANCELLED)) {
            return;
        }
        throw new BadRequestException(String.format("Invalid status transition from '%s' to '%s'.", current, target));
    }

    private FeatureScheduleResponse mapToResponse(FeatureFlagSchedule s) {
        Map<String, Object> payloadMap = Collections.emptyMap();
        if (s.getPayloadJson() != null && !s.getPayloadJson().isBlank()) {
            try {
                payloadMap = objectMapper.readValue(s.getPayloadJson(), new TypeReference<Map<String, Object>>() {});
            } catch (Exception ignored) {}
        }

        boolean retryable = s.getStatus() == ScheduleStatus.FAILED;
        boolean cancellable = s.getStatus() == ScheduleStatus.SCHEDULED || s.getStatus() == ScheduleStatus.DRAFT;
        boolean editable = s.getStatus() == ScheduleStatus.SCHEDULED || s.getStatus() == ScheduleStatus.DRAFT;

        return FeatureScheduleResponse.builder()
                .id(s.getId())
                .name(s.getName())
                .description(s.getDescription())
                .operationType(s.getOperationType())
                .featureFlagId(s.getFeatureFlag().getId())
                .featureFlagKey(s.getFeatureFlag().getFlagKey())
                .featureFlagName(s.getFeatureFlag().getName())
                .environmentId(s.getEnvironment() != null ? s.getEnvironment().getId() : null)
                .environmentKey(s.getEnvironment() != null ? s.getEnvironment().getKey() : null)
                .environmentName(s.getEnvironment() != null ? s.getEnvironment().getName() : null)
                .rolloutId(s.getRollout() != null ? s.getRollout().getId() : null)
                .rolloutName(s.getRollout() != null ? s.getRollout().getName() : null)
                .payload(payloadMap)
                .scheduledTime(s.getScheduledTime())
                .scheduledTimeFormatted(timeService.formatForTimezone(s.getScheduledTime(), s.getRequestedTimezone()))
                .requestedTimezone(s.getRequestedTimezone())
                .status(s.getStatus())
                .attemptCount(s.getAttemptCount())
                .maxRetries(s.getMaxRetries())
                .lastAttemptAt(s.getLastAttemptAt())
                .executedAt(s.getExecutedAt())
                .nextRetryAt(s.getNextRetryAt())
                .lastErrorCode(s.getLastErrorCode())
                .failureReason(s.getFailureReason())
                .version(s.getVersion())
                .createdBy(s.getCreatedBy())
                .updatedBy(s.getUpdatedBy())
                .createdAt(s.getCreatedAt())
                .updatedAt(s.getUpdatedAt())
                .retryable(retryable)
                .cancellable(cancellable)
                .editable(editable)
                .build();
    }

    private String serializePayload(Map<String, Object> payload) {
        if (payload == null || payload.isEmpty()) {
            return null;
        }
        try {
            return objectMapper.writeValueAsString(payload);
        } catch (JsonProcessingException e) {
            throw new BadRequestException("Invalid JSON payload structure: " + e.getMessage());
        }
    }
}
