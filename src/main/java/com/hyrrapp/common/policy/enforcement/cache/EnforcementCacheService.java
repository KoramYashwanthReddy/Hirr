package com.hyrrapp.common.policy.enforcement.cache;

import com.hyrrapp.common.policy.enforcement.model.CanonicalEnforcementModels.EnforcementDecision;
import com.hyrrapp.common.policy.enforcement.model.CanonicalEnforcementModels.ExecutionMode;
import com.hyrrapp.common.policy.enforcement.model.CanonicalEnforcementModels.SecurityRevisions;
import com.hyrrapp.config.redis.CacheService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.Optional;

/**
 * Redis enforcement cache isolator (Module 40 Part U).
 * Enforces strict namespace separation (authoritative vs shadow vs simulation),
 * cross-tenant/principal/revision key scoping, bounded TTLs, and fail-closed stale ALLOW rejection.
 * Redis is strictly auxiliary; PostgreSQL remains the sole authorization authority.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class EnforcementCacheService {

    public static final String NAMESPACE_SNAPSHOT = "hirr:authz:snapshot:";
    public static final String NAMESPACE_DECISION = "hirr:authz:decision:";
    public static final String NAMESPACE_SHADOW = "hirr:authz:shadow:";
    public static final String NAMESPACE_SIMULATION = "hirr:authz:simulation:";

    private static final long SNAPSHOT_TTL_SECONDS = 300L;
    private static final long DECISION_TTL_SECONDS = 60L;
    private static final long DIAGNOSTIC_TTL_SECONDS = 120L;

    private final CacheService cacheService;

    public String buildDecisionKey(ExecutionMode mode,
                                   Long tenantId,
                                   Long principalId,
                                   String orgScope,
                                   String resourceType,
                                   String resourceId,
                                   long resourceRevision,
                                   String action,
                                   long policyRevision,
                                   SecurityRevisions securityRevisions,
                                   String evaluatorVersion,
                                   String adapterVersion) {
        String namespace = switch (mode) {
            case AUTHORITATIVE -> NAMESPACE_DECISION;
            case SHADOW, DIAGNOSTIC_PARITY -> NAMESPACE_SHADOW;
            case SIMULATION -> NAMESPACE_SIMULATION;
        };
        return namespace
                + "t:" + (tenantId == null ? "platform" : tenantId)
                + ":p:" + (principalId == null ? "anon" : principalId)
                + ":o:" + sanitize(orgScope)
                + ":rt:" + sanitize(resourceType)
                + ":ri:" + sanitize(resourceId)
                + ":rr:" + resourceRevision
                + ":a:" + sanitize(action)
                + ":pr:" + policyRevision
                + ":sr:" + revisionFingerprint(securityRevisions)
                + ":ev:" + sanitize(evaluatorVersion)
                + ":av:" + sanitize(adapterVersion)
                + ":m:" + mode.name();
    }

    public boolean cacheAuthoritativeDecision(String key, EnforcementDecision decision) {
        if (decision == null || key == null || !key.startsWith(NAMESPACE_DECISION)) {
            return false;
        }
        // Never populate production decision caches with shadow/simulation/non-complete decisions.
        if (!decision.isAuthoritativeAllow() || decision.securityRevisions() == null
                || decision.validUntil() == null || !decision.validUntil().isAfter(Instant.now())) {
            return false;
        }
        if (!cacheService.isAvailable()) {
            return false;
        }
        return cacheService.set(key, decision, DECISION_TTL_SECONDS);
    }

    public boolean cacheShadowDiagnostic(String key, Object payload) {
        if (key == null || (!key.startsWith(NAMESPACE_SHADOW) && !key.startsWith(NAMESPACE_SIMULATION))) {
            throw new IllegalArgumentException("Shadow/simulation diagnostics cannot write to authoritative cache namespace");
        }
        if (!cacheService.isAvailable()) {
            return false;
        }
        return cacheService.set(key, payload, DIAGNOSTIC_TTL_SECONDS);
    }

    public Optional<EnforcementDecision> getVerifiedAuthoritativeDecision(String key,
                                                                           Long expectedTenantId,
                                                                           Long expectedPrincipalId,
                                                                           long expectedPolicyRevision,
                                                                           SecurityRevisions currentRevisions) {
        if (key == null || !key.startsWith(NAMESPACE_DECISION)) {
            return Optional.empty();
        }
        if (!cacheService.isAvailable()) {
            // Redis unavailable: never return a cached ALLOW; caller must re-evaluate against PostgreSQL.
            return Optional.empty();
        }
        Optional<EnforcementDecision> cached = cacheService.get(key, EnforcementDecision.class);
        if (cached.isEmpty()) {
            return Optional.empty();
        }
        EnforcementDecision decision = cached.get();
        if (!decision.isAuthoritativeAllow()
                || decision.validUntil() == null
                || !decision.validUntil().isAfter(Instant.now())
                || decision.policyRevision() != expectedPolicyRevision
                || currentRevisions == null
                || !currentRevisions.equals(decision.securityRevisions())) {
            cacheService.delete(key);
            return Optional.empty();
        }
        String expectedTenantMarker = ":t:" + (expectedTenantId == null ? "platform" : expectedTenantId) + ":";
        String expectedPrincipalMarker = ":p:" + (expectedPrincipalId == null ? "anon" : expectedPrincipalId) + ":";
        if (!key.contains(expectedTenantMarker) || !key.contains(expectedPrincipalMarker)) {
            return Optional.empty();
        }
        return Optional.of(decision);
    }

    public boolean cachePolicySnapshot(Long tenantId, String releaseId, String manifestDigest, Object snapshot) {
        if (!cacheService.isAvailable() || releaseId == null || manifestDigest == null) {
            return false;
        }
        String key = NAMESPACE_SNAPSHOT + "t:" + (tenantId == null ? "platform" : tenantId)
                + ":rel:" + sanitize(releaseId) + ":dig:" + sanitize(manifestDigest);
        return cacheService.set(key, snapshot, SNAPSHOT_TTL_SECONDS);
    }

    public void invalidateTenant(Long tenantId) {
        String tenantSeg = "t:" + (tenantId == null ? "platform" : tenantId) + ":";
        cacheService.deletePattern(NAMESPACE_DECISION + tenantSeg + "*");
        cacheService.deletePattern(NAMESPACE_SNAPSHOT + tenantSeg + "*");
    }

    public void invalidatePrincipal(Long principalId) {
        if (principalId == null) return;
        cacheService.deletePattern(NAMESPACE_DECISION + "*:p:" + principalId + ":*");
    }

    public boolean isRedisHealthy() {
        return cacheService.isAvailable();
    }

    private String sanitize(String raw) {
        if (raw == null || raw.isBlank()) return "none";
        return raw.replaceAll("[^a-zA-Z0-9._-]", "_");
    }

    private String revisionFingerprint(SecurityRevisions revisions) {
        if (revisions == null) return "none";
        return String.join(".",
                Long.toString(revisions.identityRevision()), Long.toString(revisions.sessionRevision()),
                Long.toString(revisions.roleRevision()), Long.toString(revisions.permissionRevision()),
                Long.toString(revisions.assignmentRevision()), Long.toString(revisions.tenantRevision()),
                Long.toString(revisions.resourceRevision()), Long.toString(revisions.relationshipRevision()),
                Long.toString(revisions.attributeRevision()), Long.toString(revisions.policyRevision()),
                Long.toString(revisions.adapterRevision()));
    }
}
