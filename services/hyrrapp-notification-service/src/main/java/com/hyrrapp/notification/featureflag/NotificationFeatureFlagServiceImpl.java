package com.hyrrapp.notification.featureflag;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.communication.InternalTenantContext;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.notification.featureflag.dto.*;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class NotificationFeatureFlagServiceImpl implements NotificationFeatureFlagService {

    private final NotificationFeatureFlagRepository flagRepository;
    private final NotificationTenantOverrideRepository overrideRepository;
    private final NotificationFeatureFlagAuditRepository auditRepository;
    private final ObjectMapper objectMapper;

    // Fast in-memory cache to reduce database lookups during high-frequency evaluation
    private final Map<String, NotificationFeatureFlagEntity> flagCache = new ConcurrentHashMap<>();
    private final Map<String, Map<Long, Boolean>> overrideCache = new ConcurrentHashMap<>();

    @PostConstruct
    public void init() {
        seedCanonicalFlags();
        refreshCaches();
    }

    private void seedCanonicalFlags() {
        List<NotificationFeatureFlagEntity> canonicalFlags = List.of(
                NotificationFeatureFlagEntity.builder()
                        .flagKey("notification.channel.email.enabled")
                        .name("Email Delivery Channel")
                        .description("Operational kill switch for outbound email notifications")
                        .category(FeatureFlagCategory.OPERATIONAL_KILL_SWITCH)
                        .status(FeatureFlagStatus.ACTIVE)
                        .defaultEnabled(true)
                        .emergencyDisabled(false)
                        .rolloutPercentage(100)
                        .updatedBy("SYSTEM_INITIALIZER")
                        .changeReason("Canonical operational kill switch baseline")
                        .build(),
                NotificationFeatureFlagEntity.builder()
                        .flagKey("notification.channel.in_app.enabled")
                        .name("In-App Notification Channel")
                        .description("Operational kill switch for in-app bell notifications")
                        .category(FeatureFlagCategory.OPERATIONAL_KILL_SWITCH)
                        .status(FeatureFlagStatus.ACTIVE)
                        .defaultEnabled(true)
                        .emergencyDisabled(false)
                        .rolloutPercentage(100)
                        .updatedBy("SYSTEM_INITIALIZER")
                        .changeReason("Canonical operational kill switch baseline")
                        .build(),
                NotificationFeatureFlagEntity.builder()
                        .flagKey("notification.channel.webhook.enabled")
                        .name("Outbound Webhook Delivery Channel")
                        .description("Operational kill switch for outbound enterprise webhook delivery")
                        .category(FeatureFlagCategory.OPERATIONAL_KILL_SWITCH)
                        .status(FeatureFlagStatus.ACTIVE)
                        .defaultEnabled(true)
                        .emergencyDisabled(false)
                        .rolloutPercentage(100)
                        .updatedBy("SYSTEM_INITIALIZER")
                        .changeReason("Canonical operational kill switch baseline")
                        .build(),
                NotificationFeatureFlagEntity.builder()
                        .flagKey("notification.channel.websocket.enabled")
                        .name("Real-time WebSocket Streaming")
                        .description("Operational kill switch for browser WebSocket push notifications")
                        .category(FeatureFlagCategory.OPERATIONAL_KILL_SWITCH)
                        .status(FeatureFlagStatus.ACTIVE)
                        .defaultEnabled(true)
                        .emergencyDisabled(false)
                        .rolloutPercentage(100)
                        .updatedBy("SYSTEM_INITIALIZER")
                        .changeReason("Canonical operational kill switch baseline")
                        .build(),
                NotificationFeatureFlagEntity.builder()
                        .flagKey("notification.digest.workflow.enabled")
                        .name("Daily/Weekly Communication Digest Workflow")
                        .description("Controls execution of periodic aggregated notification digests")
                        .category(FeatureFlagCategory.OPERATIONAL_KILL_SWITCH)
                        .status(FeatureFlagStatus.ACTIVE)
                        .defaultEnabled(true)
                        .emergencyDisabled(false)
                        .rolloutPercentage(100)
                        .updatedBy("SYSTEM_INITIALIZER")
                        .changeReason("Canonical operational kill switch baseline")
                        .build(),
                NotificationFeatureFlagEntity.builder()
                        .flagKey("notification.v2.rendering.enabled")
                        .name("Modern HTML Template Engine v2")
                        .description("Release flag for next-generation responsive email template renderer")
                        .category(FeatureFlagCategory.RELEASE)
                        .status(FeatureFlagStatus.ACTIVE)
                        .defaultEnabled(false)
                        .emergencyDisabled(false)
                        .rolloutPercentage(0)
                        .updatedBy("SYSTEM_INITIALIZER")
                        .changeReason("Canonical release flag baseline")
                        .build(),
                NotificationFeatureFlagEntity.builder()
                        .flagKey("notification.smart.batching.enabled")
                        .name("Predictive Notification Batching")
                        .description("Progressive delivery experiment for machine-learning-informed notification batching")
                        .category(FeatureFlagCategory.PERCENTAGE_ROLLOUT)
                        .status(FeatureFlagStatus.ACTIVE)
                        .defaultEnabled(false)
                        .emergencyDisabled(false)
                        .rolloutPercentage(25)
                        .updatedBy("SYSTEM_INITIALIZER")
                        .changeReason("Canonical progressive delivery baseline")
                        .build()
        );

        for (NotificationFeatureFlagEntity flag : canonicalFlags) {
            if (!flagRepository.existsByFlagKey(flag.getFlagKey())) {
                flagRepository.save(flag);
                log.info("Seeded canonical notification feature flag: {}", flag.getFlagKey());
            }
        }
    }

    public synchronized void refreshCaches() {
        flagCache.clear();
        for (NotificationFeatureFlagEntity entity : flagRepository.findAll()) {
            flagCache.put(entity.getFlagKey(), entity);
        }
        overrideCache.clear();
        for (NotificationTenantOverrideEntity override : overrideRepository.findAll()) {
            overrideCache.computeIfAbsent(override.getFlagKey(), k -> new ConcurrentHashMap<>())
                    .put(override.getTenantId(), override.isEnabled());
        }
    }

    @Override
    public boolean isEnabled(String flagKey) {
        Long tenantId = InternalTenantContext.getCompanyId();
        return evaluate(flagKey, tenantId).isEnabled();
    }

    @Override
    public boolean isEnabled(String flagKey, Long tenantId) {
        return evaluate(flagKey, tenantId).isEnabled();
    }

    @Override
    public FeatureFlagEvaluationResult evaluate(String flagKey, Long tenantId) {
        LocalDateTime now = LocalDateTime.now();

        if (flagKey == null || flagKey.isBlank()) {
            return FeatureFlagEvaluationResult.builder()
                    .enabled(false)
                    .flagKey("UNKNOWN")
                    .reason("FLAG_KEY_NULL_OR_EMPTY")
                    .tenantId(tenantId)
                    .evaluationTimestamp(now)
                    .build();
        }

        NotificationFeatureFlagEntity flag = flagCache.get(flagKey);
        if (flag == null) {
            Optional<NotificationFeatureFlagEntity> dbOpt = flagRepository.findByFlagKey(flagKey);
            if (dbOpt.isPresent()) {
                flag = dbOpt.get();
                flagCache.put(flagKey, flag);
            } else {
                return FeatureFlagEvaluationResult.builder()
                        .enabled(false)
                        .flagKey(flagKey)
                        .reason("FLAG_NOT_FOUND")
                        .tenantId(tenantId)
                        .evaluationTimestamp(now)
                        .build();
            }
        }

        // 1. Status Check
        if (flag.getStatus() != FeatureFlagStatus.ACTIVE) {
            return FeatureFlagEvaluationResult.builder()
                    .enabled(false)
                    .flagKey(flagKey)
                    .reason("STATUS_" + flag.getStatus().name())
                    .tenantId(tenantId)
                    .flagVersion(flag.getVersion())
                    .evaluationTimestamp(now)
                    .build();
        }

        // 2. Expiry Check
        if (flag.getExpiresAt() != null && now.isAfter(flag.getExpiresAt())) {
            return FeatureFlagEvaluationResult.builder()
                    .enabled(false)
                    .flagKey(flagKey)
                    .reason("FLAG_EXPIRED")
                    .tenantId(tenantId)
                    .flagVersion(flag.getVersion())
                    .evaluationTimestamp(now)
                    .build();
        }

        // 3. Emergency Kill Switch Check (Supreme Precedence: overrides tenant overrides and rollouts!)
        if (flag.isEmergencyDisabled()) {
            return FeatureFlagEvaluationResult.builder()
                    .enabled(false)
                    .flagKey(flagKey)
                    .reason("EMERGENCY_KILL_SWITCH_ACTIVE")
                    .tenantId(tenantId)
                    .flagVersion(flag.getVersion())
                    .evaluationTimestamp(now)
                    .build();
        }

        // 4. Tenant Override Check
        if (tenantId != null) {
            Map<Long, Boolean> overrides = overrideCache.get(flagKey);
            Boolean tenantVal = overrides != null ? overrides.get(tenantId) : null;
            if (tenantVal != null) {
                return FeatureFlagEvaluationResult.builder()
                        .enabled(tenantVal)
                        .flagKey(flagKey)
                        .reason("TENANT_OVERRIDE_" + (tenantVal ? "ENABLED" : "DISABLED"))
                        .tenantId(tenantId)
                        .flagVersion(flag.getVersion())
                        .evaluationTimestamp(now)
                        .build();
            }
        }

        // 5. Percentage Rollout Check (Deterministic SHA-256 Cohort Hashing)
        if (flag.getCategory() == FeatureFlagCategory.PERCENTAGE_ROLLOUT && tenantId != null) {
            int bucket = computeCohortBucket(flagKey, tenantId);
            boolean inCohort = bucket < flag.getRolloutPercentage();
            return FeatureFlagEvaluationResult.builder()
                    .enabled(inCohort)
                    .flagKey(flagKey)
                    .reason(inCohort
                            ? "PERCENTAGE_ROLLOUT_MATCH (bucket=" + bucket + " < " + flag.getRolloutPercentage() + "%)"
                            : "PERCENTAGE_ROLLOUT_EXCLUDED (bucket=" + bucket + " >= " + flag.getRolloutPercentage() + "%)")
                    .tenantId(tenantId)
                    .flagVersion(flag.getVersion())
                    .evaluationTimestamp(now)
                    .build();
        }

        // 6. Global Default Fallback
        return FeatureFlagEvaluationResult.builder()
                .enabled(flag.isDefaultEnabled())
                .flagKey(flagKey)
                .reason("GLOBAL_DEFAULT_" + (flag.isDefaultEnabled() ? "ENABLED" : "DISABLED"))
                .tenantId(tenantId)
                .flagVersion(flag.getVersion())
                .evaluationTimestamp(now)
                .build();
    }

    public static int computeCohortBucket(String flagKey, Long tenantId) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            String input = flagKey + ":" + tenantId;
            byte[] hash = md.digest(input.getBytes(StandardCharsets.UTF_8));
            // Read first 4 bytes as positive integer
            int val = ((hash[0] & 0xFF) << 24) |
                      ((hash[1] & 0xFF) << 16) |
                      ((hash[2] & 0xFF) << 8)  |
                      (hash[3] & 0xFF);
            return Math.abs(val % 100);
        } catch (NoSuchAlgorithmException e) {
            return Math.abs((flagKey + ":" + tenantId).hashCode() % 100);
        }
    }

    @Override
    public List<FeatureFlagDto> listFlags() {
        return flagRepository.findAll().stream()
                .map(this::toDto)
                .collect(Collectors.toList());
    }

    @Override
    public FeatureFlagDto getFlag(String flagKey) {
        NotificationFeatureFlagEntity entity = flagRepository.findByFlagKey(flagKey)
                .orElseThrow(() -> new ResourceNotFoundException("Feature flag not found with key: " + flagKey));
        return toDto(entity);
    }

    @Override
    @Transactional
    public FeatureFlagDto createFlag(CreateFeatureFlagRequest request, String actor) {
        if (flagRepository.existsByFlagKey(request.getFlagKey())) {
            throw new BadRequestException("Feature flag already exists with key: " + request.getFlagKey());
        }

        NotificationFeatureFlagEntity entity = NotificationFeatureFlagEntity.builder()
                .flagKey(request.getFlagKey())
                .name(request.getName())
                .description(request.getDescription())
                .category(request.getCategory())
                .status(FeatureFlagStatus.ACTIVE)
                .defaultEnabled(request.isDefaultEnabled())
                .emergencyDisabled(false)
                .rolloutPercentage(request.getRolloutPercentage())
                .expiresAt(request.getExpiresAt())
                .updatedBy(actor)
                .changeReason(request.getReason() != null ? request.getReason() : "Initial creation")
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();

        NotificationFeatureFlagEntity saved = flagRepository.save(entity);
        recordAudit(saved.getFlagKey(), "CREATE", actor, null, saved, entity.getChangeReason(), null);
        refreshCaches();
        return toDto(saved);
    }

    @Override
    @Transactional
    public FeatureFlagDto updateFlag(String flagKey, UpdateFeatureFlagRequest request, String actor) {
        NotificationFeatureFlagEntity entity = flagRepository.findByFlagKey(flagKey)
                .orElseThrow(() -> new ResourceNotFoundException("Feature flag not found with key: " + flagKey));

        String prevStateJson = toJson(entity);

        if (request.getName() != null) entity.setName(request.getName());
        if (request.getDescription() != null) entity.setDescription(request.getDescription());
        if (request.getStatus() != null) entity.setStatus(request.getStatus());
        if (request.getDefaultEnabled() != null) entity.setDefaultEnabled(request.getDefaultEnabled());
        if (request.getRolloutPercentage() != null) entity.setRolloutPercentage(request.getRolloutPercentage());
        if (request.getExpiresAt() != null) entity.setExpiresAt(request.getExpiresAt());
        entity.setUpdatedBy(actor);
        entity.setChangeReason(request.getReason() != null ? request.getReason() : "Configuration update");
        entity.setUpdatedAt(LocalDateTime.now());

        NotificationFeatureFlagEntity saved = flagRepository.save(entity);
        recordAudit(saved.getFlagKey(), "UPDATE_CONFIG", actor, prevStateJson, saved, entity.getChangeReason(), null);
        refreshCaches();
        return toDto(saved);
    }

    @Override
    @Transactional
    public void emergencyDisable(String flagKey, String actor, String reason) {
        NotificationFeatureFlagEntity entity = flagRepository.findByFlagKey(flagKey)
                .orElseThrow(() -> new ResourceNotFoundException("Feature flag not found with key: " + flagKey));

        String prevStateJson = toJson(entity);
        entity.setEmergencyDisabled(true);
        entity.setUpdatedBy(actor);
        entity.setChangeReason("EMERGENCY_DISABLE: " + reason);
        entity.setUpdatedAt(LocalDateTime.now());

        NotificationFeatureFlagEntity saved = flagRepository.save(entity);
        recordAudit(saved.getFlagKey(), "EMERGENCY_DISABLE", actor, prevStateJson, saved, reason, null);
        refreshCaches();
        log.warn("EMERGENCY KILL SWITCH ACTIVATED by {} on flag '{}': {}", actor, flagKey, reason);
    }

    @Override
    @Transactional
    public void restoreFromEmergency(String flagKey, String actor, String reason) {
        NotificationFeatureFlagEntity entity = flagRepository.findByFlagKey(flagKey)
                .orElseThrow(() -> new ResourceNotFoundException("Feature flag not found with key: " + flagKey));

        String prevStateJson = toJson(entity);
        entity.setEmergencyDisabled(false);
        entity.setUpdatedBy(actor);
        entity.setChangeReason("EMERGENCY_RESTORE: " + reason);
        entity.setUpdatedAt(LocalDateTime.now());

        NotificationFeatureFlagEntity saved = flagRepository.save(entity);
        recordAudit(saved.getFlagKey(), "EMERGENCY_RESTORE", actor, prevStateJson, saved, reason, null);
        refreshCaches();
        log.info("Feature flag '{}' restored from emergency disable by {}: {}", flagKey, actor, reason);
    }

    @Override
    @Transactional
    public void setTenantOverride(String flagKey, Long tenantId, boolean enabled, String actor, String reason) {
        if (!flagRepository.existsByFlagKey(flagKey)) {
            throw new ResourceNotFoundException("Feature flag not found with key: " + flagKey);
        }
        if (tenantId == null || tenantId <= 0) {
            throw new BadRequestException("Valid tenantId is required for tenant override");
        }

        NotificationTenantOverrideEntity override = overrideRepository.findByFlagKeyAndTenantId(flagKey, tenantId)
                .orElseGet(() -> NotificationTenantOverrideEntity.builder()
                        .flagKey(flagKey)
                        .tenantId(tenantId)
                        .build());

        String prevStateJson = toJson(override);
        override.setEnabled(enabled);
        override.setUpdatedBy(actor);
        override.setReason(reason);
        override.setUpdatedAt(LocalDateTime.now());

        NotificationTenantOverrideEntity saved = overrideRepository.save(override);
        recordAudit(flagKey, "TENANT_OVERRIDE_SET", actor, prevStateJson, saved, reason, tenantId);
        refreshCaches();
        log.info("Set tenant override for flag '{}' on tenant {}: enabled={} by {}", flagKey, tenantId, enabled, actor);
    }

    @Override
    @Transactional
    public void removeTenantOverride(String flagKey, Long tenantId, String actor, String reason) {
        Optional<NotificationTenantOverrideEntity> opt = overrideRepository.findByFlagKeyAndTenantId(flagKey, tenantId);
        if (opt.isPresent()) {
            NotificationTenantOverrideEntity existing = opt.get();
            String prevStateJson = toJson(existing);
            overrideRepository.delete(existing);
            recordAudit(flagKey, "TENANT_OVERRIDE_REMOVED", actor, prevStateJson, null, reason, tenantId);
            refreshCaches();
            log.info("Removed tenant override for flag '{}' on tenant {} by {}", flagKey, tenantId, actor);
        }
    }

    @Override
    @Transactional
    public void adjustRolloutPercentage(String flagKey, int percentage, String actor, String reason) {
        if (percentage < 0 || percentage > 100) {
            throw new BadRequestException("Rollout percentage must be between 0 and 100");
        }
        NotificationFeatureFlagEntity entity = flagRepository.findByFlagKey(flagKey)
                .orElseThrow(() -> new ResourceNotFoundException("Feature flag not found with key: " + flagKey));

        String prevStateJson = toJson(entity);
        entity.setRolloutPercentage(percentage);
        entity.setUpdatedBy(actor);
        entity.setChangeReason("ROLLOUT_ADJUSTMENT to " + percentage + "%: " + reason);
        entity.setUpdatedAt(LocalDateTime.now());

        NotificationFeatureFlagEntity saved = flagRepository.save(entity);
        recordAudit(saved.getFlagKey(), "ROLLOUT_ADJUSTED", actor, prevStateJson, saved, reason, null);
        refreshCaches();
        log.info("Adjusted rollout percentage for flag '{}' to {}% by {}", flagKey, percentage, actor);
    }

    @Override
    public List<FeatureFlagAuditDto> getFlagAudits(String flagKey) {
        return auditRepository.findByFlagKeyOrderByTimestampDesc(flagKey).stream()
                .map(this::toAuditDto)
                .collect(Collectors.toList());
    }

    @Override
    public List<NotificationTenantOverrideEntity> getTenantOverrides(String flagKey) {
        return overrideRepository.findByFlagKey(flagKey);
    }

    private void recordAudit(String flagKey, String action, String actor, Object prev, Object next, String reason, Long tenantId) {
        NotificationFeatureFlagAuditEntity audit = NotificationFeatureFlagAuditEntity.builder()
                .flagKey(flagKey)
                .action(action)
                .actor(actor != null ? actor : "SYSTEM")
                .previousStateJson(prev != null ? toJson(prev) : null)
                .newStateJson(next != null ? toJson(next) : null)
                .reason(reason)
                .tenantId(tenantId)
                .correlationId(UUID.randomUUID().toString())
                .timestamp(LocalDateTime.now())
                .build();
        auditRepository.save(audit);
    }

    private String toJson(Object obj) {
        try {
            return objectMapper.writeValueAsString(obj);
        } catch (Exception e) {
            return String.valueOf(obj);
        }
    }

    private FeatureFlagDto toDto(NotificationFeatureFlagEntity entity) {
        return FeatureFlagDto.builder()
                .id(entity.getId())
                .flagKey(entity.getFlagKey())
                .name(entity.getName())
                .description(entity.getDescription())
                .category(entity.getCategory())
                .status(entity.getStatus())
                .defaultEnabled(entity.isDefaultEnabled())
                .emergencyDisabled(entity.isEmergencyDisabled())
                .rolloutPercentage(entity.getRolloutPercentage())
                .version(entity.getVersion())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .expiresAt(entity.getExpiresAt())
                .updatedBy(entity.getUpdatedBy())
                .changeReason(entity.getChangeReason())
                .build();
    }

    private FeatureFlagAuditDto toAuditDto(NotificationFeatureFlagAuditEntity entity) {
        return FeatureFlagAuditDto.builder()
                .id(entity.getId())
                .flagKey(entity.getFlagKey())
                .action(entity.getAction())
                .actor(entity.getActor())
                .previousStateJson(entity.getPreviousStateJson())
                .newStateJson(entity.getNewStateJson())
                .reason(entity.getReason())
                .tenantId(entity.getTenantId())
                .correlationId(entity.getCorrelationId())
                .timestamp(entity.getTimestamp())
                .build();
    }
}

