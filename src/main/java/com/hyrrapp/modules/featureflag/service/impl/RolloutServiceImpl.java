package com.hyrrapp.modules.featureflag.service.impl;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.featureflag.dto.*;
import com.hyrrapp.modules.featureflag.entity.*;
import com.hyrrapp.modules.featureflag.repository.EnvironmentRepository;
import com.hyrrapp.modules.featureflag.repository.FeatureFlagRepository;
import com.hyrrapp.modules.featureflag.repository.FeatureFlagRolloutRepository;
import com.hyrrapp.modules.featureflag.service.DeterministicRolloutBucketService;
import com.hyrrapp.modules.featureflag.service.RolloutService;
import com.hyrrapp.modules.superadmin.service.SuperAdminAuditLogService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import com.hyrrapp.modules.featureflag.service.FeatureAuditService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class RolloutServiceImpl implements RolloutService {

    private final FeatureFlagRolloutRepository rolloutRepository;
    private final FeatureFlagRepository featureFlagRepository;
    private final EnvironmentRepository environmentRepository;
    private final DeterministicRolloutBucketService bucketService;
    private final SuperAdminAuditLogService auditLogService;

    @Autowired(required = false)
    private FeatureAuditService featureAuditService;

    @Override
    @Transactional
    public RolloutResponse createRollout(CreateRolloutRequest request, Long actorId, String actorEmail) {
        if (request.getRolloutPercentage() == null || request.getRolloutPercentage() < 0 || request.getRolloutPercentage() > 100) {
            throw new BadRequestException("Rollout percentage must be an integer between 0 and 100 inclusive.");
        }

        FeatureFlag flag = featureFlagRepository.findById(request.getFeatureFlagId())
                .orElseThrow(() -> new ResourceNotFoundException("FeatureFlag", "id", request.getFeatureFlagId()));

        if (flag.getStatus() == FeatureFlagStatus.ARCHIVED) {
            throw new BadRequestException("Cannot create a rollout for an archived feature flag.");
        }

        Environment env = environmentRepository.findById(request.getEnvironmentId())
                .orElseThrow(() -> new ResourceNotFoundException("Environment", "id", request.getEnvironmentId()));

        if (env.getStatus() == EnvironmentStatus.ARCHIVED) {
            throw new BadRequestException("Cannot create a rollout in an archived environment.");
        }

        String actor = (actorEmail != null && !actorEmail.isBlank()) ? actorEmail : "SYSTEM";
        String salt = UUID.randomUUID().toString();

        FeatureFlagRollout rollout = FeatureFlagRollout.builder()
                .featureFlag(flag)
                .environment(env)
                .name(request.getName().trim())
                .description(request.getDescription())
                .rolloutPercentage(request.getRolloutPercentage())
                .rolloutUnit(request.getRolloutUnit() != null ? request.getRolloutUnit() : RolloutUnit.USER)
                .assignmentSalt(salt)
                .status(RolloutStatus.DRAFT)
                .createdBy(actor)
                .updatedBy(actor)
                .build();

        FeatureFlagRollout saved = rolloutRepository.save(rollout);

        auditLogService.logAction(
                actorId,
                actor,
                saved.getId(),
                flag.getFlagKey(),
                "FEATURE_FLAG_ROLLOUT_CREATED",
                String.format("Created rollout '%s' for flag '%s' in env '%s' with %d%% (%s)",
                        saved.getName(), flag.getFlagKey(), env.getKey(), saved.getRolloutPercentage(), saved.getRolloutUnit())
        );

        if (featureAuditService != null) {
            featureAuditService.recordEvent(
                    AuditCategory.CONFIGURATION,
                    "ROLLOUT_CREATED",
                    AuditResourceType.ROLLOUT,
                    saved.getId().toString(),
                    flag.getFlagKey(),
                    env.getKey(),
                    null,
                    actorId,
                    actor,
                    "SUPER_ADMIN",
                    AuditOutcome.SUCCESS,
                    "ROLLOUT_CREATE",
                    String.format("Created rollout '%s' for flag '%s' in env '%s' with %d%% (%s)",
                            saved.getName(), flag.getFlagKey(), env.getKey(), saved.getRolloutPercentage(), saved.getRolloutUnit()),
                    null,
                    saved
            );
        }

        log.info("Rollout created: id={}, name='{}', flag={}, env={}, percentage={}%",
                saved.getId(), saved.getName(), flag.getFlagKey(), env.getKey(), saved.getRolloutPercentage());

        return mapToResponse(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<RolloutResponse> getRollouts(
            Long featureId,
            Long environmentId,
            RolloutStatus status,
            RolloutUnit rolloutUnit,
            String search,
            Pageable pageable
    ) {
        Page<FeatureFlagRollout> page = rolloutRepository.searchRollouts(
                featureId, environmentId, status, rolloutUnit, search, pageable
        );
        return page.map(this::mapToResponse);
    }

    @Override
    @Transactional(readOnly = true)
    public RolloutResponse getRolloutById(Long rolloutId) {
        FeatureFlagRollout rollout = rolloutRepository.findById(rolloutId)
                .orElseThrow(() -> new ResourceNotFoundException("FeatureFlagRollout", "id", rolloutId));
        return mapToResponse(rollout);
    }

    @Override
    @Transactional
    public RolloutResponse updateRollout(
            Long rolloutId,
            UpdateRolloutRequest request,
            Long actorId,
            String actorEmail
    ) {
        FeatureFlagRollout rollout = rolloutRepository.findById(rolloutId)
                .orElseThrow(() -> new ResourceNotFoundException("FeatureFlagRollout", "id", rolloutId));

        if (rollout.getStatus() == RolloutStatus.ARCHIVED || rollout.getStatus() == RolloutStatus.STOPPED) {
            throw new BadRequestException("Cannot modify a rollout in " + rollout.getStatus() + " status.");
        }

        if (request.getRolloutPercentage() == null || request.getRolloutPercentage() < 0 || request.getRolloutPercentage() > 100) {
            throw new BadRequestException("Rollout percentage must be an integer between 0 and 100 inclusive.");
        }

        String actor = (actorEmail != null && !actorEmail.isBlank()) ? actorEmail : "SYSTEM";

        int oldPercentage = rollout.getRolloutPercentage();
        rollout.setName(request.getName().trim());
        rollout.setDescription(request.getDescription());
        rollout.setRolloutPercentage(request.getRolloutPercentage());
        if (request.getRolloutUnit() != null) {
            rollout.setRolloutUnit(request.getRolloutUnit());
        }
        rollout.setUpdatedBy(actor);
        rollout.setUpdatedAt(LocalDateTime.now());

        FeatureFlagRollout updated = rolloutRepository.save(rollout);

        auditLogService.logAction(
                actorId,
                actor,
                updated.getId(),
                updated.getFeatureFlag().getFlagKey(),
                "FEATURE_FLAG_ROLLOUT_UPDATED",
                String.format("Updated rollout '%s' percentage: %d%% -> %d%%",
                        updated.getName(), oldPercentage, updated.getRolloutPercentage())
        );

        if (featureAuditService != null) {
            featureAuditService.recordEvent(
                    AuditCategory.CONFIGURATION,
                    "ROLLOUT_UPDATED",
                    AuditResourceType.ROLLOUT,
                    updated.getId().toString(),
                    updated.getFeatureFlag().getFlagKey(),
                    updated.getEnvironment().getKey(),
                    null,
                    actorId,
                    actor,
                    "SUPER_ADMIN",
                    AuditOutcome.SUCCESS,
                    "ROLLOUT_UPDATE",
                    String.format("Updated rollout '%s' percentage: %d%% -> %d%%",
                            updated.getName(), oldPercentage, updated.getRolloutPercentage()),
                    null,
                    updated
            );
        }

        log.info("Rollout updated: id={}, percentage: {}% -> {}%", updated.getId(), oldPercentage, updated.getRolloutPercentage());
        return mapToResponse(updated);
    }

    @Override
    @Transactional
    public RolloutResponse activateRollout(Long rolloutId, Long actorId, String actorEmail) {
        FeatureFlagRollout rollout = rolloutRepository.findById(rolloutId)
                .orElseThrow(() -> new ResourceNotFoundException("FeatureFlagRollout", "id", rolloutId));

        if (rollout.getStatus() == RolloutStatus.ARCHIVED) {
            throw new BadRequestException("Cannot activate an archived rollout.");
        }
        if (rollout.getStatus() == RolloutStatus.STOPPED) {
            throw new BadRequestException("Cannot directly activate a stopped rollout. Please create a new rollout or clone.");
        }
        if (rollout.getStatus() == RolloutStatus.ACTIVE) {
            return mapToResponse(rollout);
        }

        // Verify there is no other ACTIVE rollout for the same feature flag and environment
        Optional<FeatureFlagRollout> existingActive = rolloutRepository
                .findByFeatureFlagIdAndEnvironmentIdAndStatus(
                        rollout.getFeatureFlag().getId(),
                        rollout.getEnvironment().getId(),
                        RolloutStatus.ACTIVE
                );
        if (existingActive.isPresent() && !existingActive.get().getId().equals(rollout.getId())) {
            throw new BadRequestException(String.format(
                    "An active rollout '%s' (id=%d) already exists for flag '%s' in environment '%s'. Only one active rollout is permitted per flag and environment.",
                    existingActive.get().getName(),
                    existingActive.get().getId(),
                    rollout.getFeatureFlag().getFlagKey(),
                    rollout.getEnvironment().getKey()
            ));
        }

        String actor = (actorEmail != null && !actorEmail.isBlank()) ? actorEmail : "SYSTEM";
        LocalDateTime now = LocalDateTime.now();

        rollout.setStatus(RolloutStatus.ACTIVE);
        if (rollout.getStartedAt() == null) {
            rollout.setStartedAt(now);
        }
        rollout.setUpdatedBy(actor);
        rollout.setUpdatedAt(now);

        FeatureFlagRollout updated = rolloutRepository.save(rollout);

        auditLogService.logAction(
                actorId,
                actor,
                updated.getId(),
                updated.getFeatureFlag().getFlagKey(),
                "FEATURE_FLAG_ROLLOUT_ACTIVATED",
                String.format("Activated rollout '%s' (%d%%)", updated.getName(), updated.getRolloutPercentage())
        );

        if (featureAuditService != null) {
            featureAuditService.recordEvent(
                    AuditCategory.LIFECYCLE,
                    "ROLLOUT_ACTIVATED",
                    AuditResourceType.ROLLOUT,
                    updated.getId().toString(),
                    updated.getFeatureFlag().getFlagKey(),
                    updated.getEnvironment().getKey(),
                    null,
                    actorId,
                    actor,
                    "SUPER_ADMIN",
                    AuditOutcome.SUCCESS,
                    "ROLLOUT_ACTIVATE",
                    String.format("Activated rollout '%s' (%d%%)", updated.getName(), updated.getRolloutPercentage()),
                    null,
                    updated
            );
        }

        log.info("Rollout activated: id={}, flag={}, env={}", updated.getId(), updated.getFeatureFlag().getFlagKey(), updated.getEnvironment().getKey());
        return mapToResponse(updated);
    }

    @Override
    @Transactional
    public RolloutResponse pauseRollout(Long rolloutId, Long actorId, String actorEmail) {
        FeatureFlagRollout rollout = rolloutRepository.findById(rolloutId)
                .orElseThrow(() -> new ResourceNotFoundException("FeatureFlagRollout", "id", rolloutId));

        if (rollout.getStatus() != RolloutStatus.ACTIVE) {
            throw new BadRequestException("Only ACTIVE rollouts can be paused. Current status is " + rollout.getStatus());
        }

        String actor = (actorEmail != null && !actorEmail.isBlank()) ? actorEmail : "SYSTEM";
        LocalDateTime now = LocalDateTime.now();

        rollout.setStatus(RolloutStatus.PAUSED);
        rollout.setPausedAt(now);
        rollout.setUpdatedBy(actor);
        rollout.setUpdatedAt(now);

        FeatureFlagRollout updated = rolloutRepository.save(rollout);

        auditLogService.logAction(
                actorId,
                actor,
                updated.getId(),
                updated.getFeatureFlag().getFlagKey(),
                "FEATURE_FLAG_ROLLOUT_PAUSED",
                String.format("Paused rollout '%s'", updated.getName())
        );

        if (featureAuditService != null) {
            featureAuditService.recordEvent(
                    AuditCategory.LIFECYCLE,
                    "ROLLOUT_PAUSED",
                    AuditResourceType.ROLLOUT,
                    updated.getId().toString(),
                    updated.getFeatureFlag().getFlagKey(),
                    updated.getEnvironment().getKey(),
                    null,
                    actorId,
                    actor,
                    "SUPER_ADMIN",
                    AuditOutcome.SUCCESS,
                    "ROLLOUT_PAUSE",
                    String.format("Paused rollout '%s'", updated.getName()),
                    null,
                    updated
            );
        }

        log.info("Rollout paused: id={}", updated.getId());
        return mapToResponse(updated);
    }

    @Override
    @Transactional
    public RolloutResponse resumeRollout(Long rolloutId, Long actorId, String actorEmail) {
        FeatureFlagRollout rollout = rolloutRepository.findById(rolloutId)
                .orElseThrow(() -> new ResourceNotFoundException("FeatureFlagRollout", "id", rolloutId));

        if (rollout.getStatus() != RolloutStatus.PAUSED) {
            throw new BadRequestException("Only PAUSED rollouts can be resumed. Current status is " + rollout.getStatus());
        }

        // Verify no other active rollout exists
        Optional<FeatureFlagRollout> existingActive = rolloutRepository
                .findByFeatureFlagIdAndEnvironmentIdAndStatus(
                        rollout.getFeatureFlag().getId(),
                        rollout.getEnvironment().getId(),
                        RolloutStatus.ACTIVE
                );
        if (existingActive.isPresent() && !existingActive.get().getId().equals(rollout.getId())) {
            throw new BadRequestException(String.format(
                    "Cannot resume: another active rollout '%s' (id=%d) is currently running for this flag and environment.",
                    existingActive.get().getName(),
                    existingActive.get().getId()
            ));
        }

        String actor = (actorEmail != null && !actorEmail.isBlank()) ? actorEmail : "SYSTEM";
        LocalDateTime now = LocalDateTime.now();

        rollout.setStatus(RolloutStatus.ACTIVE);
        rollout.setUpdatedBy(actor);
        rollout.setUpdatedAt(now);

        FeatureFlagRollout updated = rolloutRepository.save(rollout);

        auditLogService.logAction(
                actorId,
                actor,
                updated.getId(),
                updated.getFeatureFlag().getFlagKey(),
                "FEATURE_FLAG_ROLLOUT_RESUMED",
                String.format("Resumed rollout '%s'", updated.getName())
        );

        if (featureAuditService != null) {
            featureAuditService.recordEvent(
                    AuditCategory.LIFECYCLE,
                    "ROLLOUT_RESUMED",
                    AuditResourceType.ROLLOUT,
                    updated.getId().toString(),
                    updated.getFeatureFlag().getFlagKey(),
                    updated.getEnvironment().getKey(),
                    null,
                    actorId,
                    actor,
                    "SUPER_ADMIN",
                    AuditOutcome.SUCCESS,
                    "ROLLOUT_RESUME",
                    String.format("Resumed rollout '%s'", updated.getName()),
                    null,
                    updated
            );
        }

        log.info("Rollout resumed: id={}", updated.getId());
        return mapToResponse(updated);
    }

    @Override
    @Transactional
    public RolloutResponse stopRollout(Long rolloutId, Long actorId, String actorEmail) {
        FeatureFlagRollout rollout = rolloutRepository.findById(rolloutId)
                .orElseThrow(() -> new ResourceNotFoundException("FeatureFlagRollout", "id", rolloutId));

        if (rollout.getStatus() == RolloutStatus.ARCHIVED) {
            throw new BadRequestException("Cannot stop an archived rollout.");
        }
        if (rollout.getStatus() == RolloutStatus.STOPPED) {
            return mapToResponse(rollout);
        }

        String actor = (actorEmail != null && !actorEmail.isBlank()) ? actorEmail : "SYSTEM";
        LocalDateTime now = LocalDateTime.now();

        rollout.setStatus(RolloutStatus.STOPPED);
        rollout.setStoppedAt(now);
        rollout.setUpdatedBy(actor);
        rollout.setUpdatedAt(now);

        FeatureFlagRollout updated = rolloutRepository.save(rollout);

        auditLogService.logAction(
                actorId,
                actor,
                updated.getId(),
                updated.getFeatureFlag().getFlagKey(),
                "FEATURE_FLAG_ROLLOUT_STOPPED",
                String.format("Terminated rollout '%s'", updated.getName())
        );

        if (featureAuditService != null) {
            featureAuditService.recordEvent(
                    AuditCategory.LIFECYCLE,
                    "ROLLOUT_STOPPED",
                    AuditResourceType.ROLLOUT,
                    updated.getId().toString(),
                    updated.getFeatureFlag().getFlagKey(),
                    updated.getEnvironment().getKey(),
                    null,
                    actorId,
                    actor,
                    "SUPER_ADMIN",
                    AuditOutcome.SUCCESS,
                    "ROLLOUT_STOP",
                    String.format("Terminated rollout '%s'", updated.getName()),
                    null,
                    updated
            );
        }

        log.info("Rollout stopped: id={}", updated.getId());
        return mapToResponse(updated);
    }

    @Override
    @Transactional
    public RolloutResponse archiveRollout(Long rolloutId, Long actorId, String actorEmail) {
        FeatureFlagRollout rollout = rolloutRepository.findById(rolloutId)
                .orElseThrow(() -> new ResourceNotFoundException("FeatureFlagRollout", "id", rolloutId));

        if (rollout.getStatus() == RolloutStatus.ARCHIVED) {
            return mapToResponse(rollout);
        }
        if (rollout.getStatus() == RolloutStatus.ACTIVE) {
            throw new BadRequestException("Cannot archive an ACTIVE rollout directly. Please stop or pause it first.");
        }

        String actor = (actorEmail != null && !actorEmail.isBlank()) ? actorEmail : "SYSTEM";
        LocalDateTime now = LocalDateTime.now();

        rollout.setStatus(RolloutStatus.ARCHIVED);
        rollout.setArchivedAt(now);
        rollout.setUpdatedBy(actor);
        rollout.setUpdatedAt(now);

        FeatureFlagRollout updated = rolloutRepository.save(rollout);

        auditLogService.logAction(
                actorId,
                actor,
                updated.getId(),
                updated.getFeatureFlag().getFlagKey(),
                "FEATURE_FLAG_ROLLOUT_ARCHIVED",
                String.format("Archived rollout '%s'", updated.getName())
        );

        if (featureAuditService != null) {
            featureAuditService.recordEvent(
                    AuditCategory.LIFECYCLE,
                    "ROLLOUT_ARCHIVED",
                    AuditResourceType.ROLLOUT,
                    updated.getId().toString(),
                    updated.getFeatureFlag().getFlagKey(),
                    updated.getEnvironment().getKey(),
                    null,
                    actorId,
                    actor,
                    "SUPER_ADMIN",
                    AuditOutcome.SUCCESS,
                    "ROLLOUT_ARCHIVE",
                    String.format("Archived rollout '%s'", updated.getName()),
                    null,
                    updated
            );
        }

        log.info("Rollout archived: id={}", updated.getId());
        return mapToResponse(updated);
    }

    @Override
    @Transactional(readOnly = true)
    public RolloutStatsResponse getRolloutStats() {
        return RolloutStatsResponse.builder()
                .totalRollouts(rolloutRepository.count())
                .draftRollouts(rolloutRepository.countByStatus(RolloutStatus.DRAFT))
                .activeRollouts(rolloutRepository.countByStatus(RolloutStatus.ACTIVE))
                .pausedRollouts(rolloutRepository.countByStatus(RolloutStatus.PAUSED))
                .stoppedRollouts(rolloutRepository.countByStatus(RolloutStatus.STOPPED))
                .archivedRollouts(rolloutRepository.countByStatus(RolloutStatus.ARCHIVED))
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public RolloutPreviewResponse previewRollout(Long rolloutId, RolloutPreviewRequest previewRequest) {
        FeatureFlagRollout rollout = rolloutRepository.findById(rolloutId)
                .orElseThrow(() -> new ResourceNotFoundException("FeatureFlagRollout", "id", rolloutId));

        if (previewRequest == null || previewRequest.getSubjectId() == null || previewRequest.getSubjectId().isBlank()) {
            throw new BadRequestException("Subject ID is required for rollout preview.");
        }

        String subjectId = previewRequest.getSubjectId().trim();
        RolloutUnit unit = previewRequest.getRolloutUnit() != null ? previewRequest.getRolloutUnit() : rollout.getRolloutUnit();

        int bucket = bucketService.calculateBucket(rollout.getAssignmentSalt(), unit.name(), subjectId);
        boolean eligible = bucketService.isBucketEligible(bucket, rollout.getRolloutPercentage());

        String reason = eligible
                ? String.format("Subject '%s' evaluated to bucket %d / 10000, which is below the %d%% threshold (%d). Assigned to variant: ENABLED.",
                subjectId, bucket, rollout.getRolloutPercentage(), rollout.getRolloutPercentage() * 100)
                : String.format("Subject '%s' evaluated to bucket %d / 10000, which is at or above the %d%% threshold (%d). Assigned to variant: DISABLED.",
                subjectId, bucket, rollout.getRolloutPercentage(), rollout.getRolloutPercentage() * 100);

        return RolloutPreviewResponse.builder()
                .subjectId(subjectId)
                .rolloutUnit(unit)
                .bucket(bucket)
                .rolloutPercentage(rollout.getRolloutPercentage())
                .eligible(eligible)
                .reason(reason)
                .build();
    }

    private RolloutResponse mapToResponse(FeatureFlagRollout rollout) {
        return RolloutResponse.builder()
                .id(rollout.getId())
                .featureFlagId(rollout.getFeatureFlag().getId())
                .featureFlagKey(rollout.getFeatureFlag().getFlagKey())
                .featureFlagName(rollout.getFeatureFlag().getName())
                .environmentId(rollout.getEnvironment().getId())
                .environmentKey(rollout.getEnvironment().getKey())
                .environmentName(rollout.getEnvironment().getName())
                .name(rollout.getName())
                .description(rollout.getDescription())
                .rolloutPercentage(rollout.getRolloutPercentage())
                .rolloutUnit(rollout.getRolloutUnit())
                .assignmentSalt(rollout.getAssignmentSalt())
                .status(rollout.getStatus())
                .version(rollout.getVersion())
                .createdBy(rollout.getCreatedBy())
                .updatedBy(rollout.getUpdatedBy())
                .createdAt(rollout.getCreatedAt())
                .updatedAt(rollout.getUpdatedAt())
                .startedAt(rollout.getStartedAt())
                .pausedAt(rollout.getPausedAt())
                .stoppedAt(rollout.getStoppedAt())
                .archivedAt(rollout.getArchivedAt())
                .build();
    }
}
