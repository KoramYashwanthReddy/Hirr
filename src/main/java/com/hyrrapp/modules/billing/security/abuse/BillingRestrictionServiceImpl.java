package com.hyrrapp.modules.billing.security.abuse;

import com.hyrrapp.modules.billing.audit.BillingAuditTrailService;
import com.hyrrapp.modules.billing.audit.AuditActionOutcome;
import com.hyrrapp.modules.billing.security.abuse.dto.BillingAbuseDtos.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class BillingRestrictionServiceImpl implements BillingRestrictionService {

    private final BillingTemporaryRestrictionRepository restrictionRepository;
    private final BillingAuditTrailService auditTrailService;

    // Fast memory cache for hot path check with short TTL
    private final Map<String, CacheEntry> localCheckCache = new ConcurrentHashMap<>();

    private record CacheEntry(boolean restricted, long secondsRemaining, LocalDateTime cachedAt) {}

    @Override
    public boolean isRestricted(String actorId, String clientIp, String tenantId, String scope) {
        return getSecondsRemaining(actorId, clientIp, tenantId, scope) > 0;
    }

    @Override
    public long getSecondsRemaining(String actorId, String clientIp, String tenantId, String scope) {
        String cacheKey = (actorId != null ? actorId : "") + "|" +
                (clientIp != null ? clientIp : "") + "|" +
                (tenantId != null ? tenantId : "") + "|" +
                (scope != null ? scope : "ALL_BILLING");

        LocalDateTime now = LocalDateTime.now();
        CacheEntry entry = localCheckCache.get(cacheKey);
        if (entry != null && Duration.between(entry.cachedAt(), now).getSeconds() < 5) {
            return entry.secondsRemaining();
        }

        long maxRemaining = 0;
        List<String> targets = new ArrayList<>();
        if (actorId != null && !actorId.isBlank()) targets.add(actorId);
        if (clientIp != null && !clientIp.isBlank()) targets.add(clientIp);
        if (tenantId != null && !tenantId.isBlank()) targets.add(tenantId);

        String effectiveScope = (scope != null && !scope.isBlank()) ? scope : "ALL_BILLING";

        for (String target : targets) {
            List<BillingTemporaryRestrictionEntity> list = restrictionRepository.findActiveRestrictionsForTarget(
                    target, effectiveScope, now
            );
            for (BillingTemporaryRestrictionEntity r : list) {
                if (r.isActive() && !r.isExpired(now)) {
                    long remaining = Duration.between(now, r.getExpiresAt()).getSeconds();
                    if (remaining > maxRemaining) {
                        maxRemaining = remaining;
                    }
                }
            }
        }

        localCheckCache.put(cacheKey, new CacheEntry(maxRemaining > 0, maxRemaining, now));
        return maxRemaining;
    }

    @Override
    @Transactional
    public BillingRestrictionDto applyRestriction(CreateRestrictionRequest request, String operator) {
        if (request.getTargetIdentifier() == null || request.getTargetIdentifier().isBlank()) {
            throw new IllegalArgumentException("Target identifier must not be blank");
        }
        int minutes = request.getDurationMinutes() > 0 ? Math.min(request.getDurationMinutes(), 1440) : 15;
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime expiresAt = now.plusMinutes(minutes);

        BillingTemporaryRestrictionEntity entity = BillingTemporaryRestrictionEntity.builder()
                .restrictionId("res_" + UUID.randomUUID().toString().replace("-", "").substring(0, 16))
                .restrictionType(request.getRestrictionType() != null ? request.getRestrictionType().toUpperCase() : "IP")
                .targetIdentifier(request.getTargetIdentifier().trim())
                .scope(request.getScope() != null ? request.getScope().toUpperCase() : "ALL_BILLING")
                .reason(request.getReason() != null ? request.getReason() : "Administrative temporary restriction")
                .severity(request.getSeverity() != null ? request.getSeverity().toUpperCase() : "HIGH")
                .expiresAt(expiresAt)
                .active(true)
                .createdAt(now)
                .build();

        BillingTemporaryRestrictionEntity saved = restrictionRepository.saveAndFlush(entity);
        localCheckCache.clear();

        log.warn("Applied temporary billing restriction: id={}, target={}, scope={}, expires={}",
                saved.getRestrictionId(), saved.getTargetIdentifier(), saved.getScope(), saved.getExpiresAt());

        recordAudit("APPLY_TEMPORARY_RESTRICTION", saved.getRestrictionId(),
                "Applied restriction to " + saved.getTargetIdentifier() + " for " + minutes + "m",
                operator != null ? operator : "SYSTEM");

        return mapToDto(saved);
    }

    @Override
    @Transactional
    public BillingRestrictionDto applyAutomatedRestriction(
            String restrictionType,
            String targetIdentifier,
            String scope,
            String reason,
            int durationMinutes,
            String severity
    ) {
        CreateRestrictionRequest req = CreateRestrictionRequest.builder()
                .restrictionType(restrictionType)
                .targetIdentifier(targetIdentifier)
                .scope(scope)
                .reason(reason)
                .durationMinutes(durationMinutes)
                .severity(severity)
                .build();
        return applyRestriction(req, "AUTOMATED_ABUSE_ENGINE");
    }

    @Override
    @Transactional
    public boolean releaseRestriction(String restrictionId, String operator, String reason) {
        Optional<BillingTemporaryRestrictionEntity> opt = restrictionRepository.findByRestrictionId(restrictionId);
        if (opt.isEmpty()) {
            return false;
        }
        BillingTemporaryRestrictionEntity entity = opt.get();
        if (!entity.isActive()) {
            return false;
        }

        entity.setActive(false);
        entity.setReleasedBy(operator != null ? operator : "SUPER_ADMIN");
        entity.setReleasedAt(LocalDateTime.now());
        entity.setReleaseReason(reason != null ? reason : "Administrative release / false-positive resolution");
        restrictionRepository.saveAndFlush(entity);
        localCheckCache.clear();

        log.info("Released billing temporary restriction [{}]: releasedBy={}, reason={}",
                restrictionId, entity.getReleasedBy(), entity.getReleaseReason());

        recordAudit("RELEASE_TEMPORARY_RESTRICTION", restrictionId,
                "Released restriction for " + entity.getTargetIdentifier() + ": " + entity.getReleaseReason(),
                entity.getReleasedBy());

        return true;
    }

    @Override
    @Transactional(readOnly = true)
    public List<BillingRestrictionDto> getActiveRestrictions() {
        LocalDateTime now = LocalDateTime.now();
        return restrictionRepository.findByActiveTrueAndExpiresAtAfterOrderByCreatedAtDesc(now)
                .stream()
                .map(this::mapToDto)
                .collect(Collectors.toList());
    }

    @Override
    @Scheduled(fixedRate = 60_000)
    @Transactional
    public void sweepExpiredRestrictions() {
        LocalDateTime now = LocalDateTime.now();
        List<BillingTemporaryRestrictionEntity> expired = restrictionRepository.findExpiredActiveRestrictions(now);
        if (!expired.isEmpty()) {
            for (BillingTemporaryRestrictionEntity r : expired) {
                r.setActive(false);
                r.setReleaseReason("Automatic expiration past TTL window");
            }
            restrictionRepository.saveAllAndFlush(expired);
            localCheckCache.clear();
            log.info("BillingRestrictionManager: Swept and deactivated {} expired restrictions", expired.size());
        }
    }

    private BillingRestrictionDto mapToDto(BillingTemporaryRestrictionEntity entity) {
        LocalDateTime now = LocalDateTime.now();
        long remaining = (entity.isActive() && !entity.isExpired(now))
                ? Duration.between(now, entity.getExpiresAt()).getSeconds()
                : 0L;

        return BillingRestrictionDto.builder()
                .restrictionId(entity.getRestrictionId())
                .restrictionType(entity.getRestrictionType())
                .targetIdentifier(entity.getTargetIdentifier())
                .scope(entity.getScope())
                .reason(entity.getReason())
                .severity(entity.getSeverity())
                .expiresAt(entity.getExpiresAt())
                .active(entity.isActive() && remaining > 0)
                .secondsRemaining(remaining)
                .releasedBy(entity.getReleasedBy())
                .releasedAt(entity.getReleasedAt())
                .releaseReason(entity.getReleaseReason())
                .createdAt(entity.getCreatedAt())
                .build();
    }

    private void recordAudit(String action, String targetId, String summary, String actor) {
        if (auditTrailService != null) {
            try {
                auditTrailService.recordSecurityEvent(
                        action,
                        "BILLING_RESTRICTION",
                        targetId,
                        AuditActionOutcome.SUCCESS,
                        "HIGH",
                        summary,
                        "Abuse mitigation controls",
                        "SYSTEM",
                        UUID.randomUUID().toString()
                );
            } catch (Exception ex) {
                log.warn("Failed recording audit event for restriction action {}: {}", action, ex.getMessage());
            }
        }
    }
}

