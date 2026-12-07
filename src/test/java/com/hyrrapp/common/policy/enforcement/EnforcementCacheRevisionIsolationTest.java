package com.hyrrapp.common.policy.enforcement;

import com.hyrrapp.common.policy.PolicyEvaluationEngine.Completeness;
import com.hyrrapp.common.policy.PolicyEvaluationModels.Outcome;
import com.hyrrapp.common.policy.enforcement.cache.EnforcementCacheService;
import com.hyrrapp.common.policy.enforcement.model.CanonicalEnforcementModels.EnforcementDecision;
import com.hyrrapp.common.policy.enforcement.model.CanonicalEnforcementModels.EnforcementMode;
import com.hyrrapp.common.policy.enforcement.model.CanonicalEnforcementModels.ExecutionMode;
import com.hyrrapp.common.policy.enforcement.model.CanonicalEnforcementModels.SecurityRevisions;
import com.hyrrapp.config.redis.CacheService;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class EnforcementCacheRevisionIsolationTest {
    private final CacheService backend = mock(CacheService.class);
    private final EnforcementCacheService cache = new EnforcementCacheService(backend);
    private final SecurityRevisions identityChanged = new SecurityRevisions(2, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0);
    private final SecurityRevisions roleChanged = new SecurityRevisions(0, 0, 2, 0, 0, 0, 0, 0, 0, 0, 0);

    @Test
    void revisionVectorsWithEqualSumsHaveDifferentKeys() {
        assertEquals(identityChanged.maxComposite(), roleChanged.maxComposite());
        assertNotEquals(key(identityChanged), key(roleChanged));
    }

    @Test
    void cachedAllowRequiresExactCurrentRevisionVector() {
        String key = key(identityChanged);
        EnforcementDecision decision = decision(identityChanged);
        when(backend.isAvailable()).thenReturn(true);
        when(backend.get(key, EnforcementDecision.class)).thenReturn(Optional.of(decision));

        assertTrue(cache.getVerifiedAuthoritativeDecision(key, 42L, 7L, 5L, identityChanged).isPresent());
        assertTrue(cache.getVerifiedAuthoritativeDecision(key, 42L, 7L, 5L, roleChanged).isEmpty());
        verify(backend).delete(key);
    }

    @Test
    void missingCurrentRevisionsCannotUseCachedAllow() {
        String key = key(identityChanged);
        when(backend.isAvailable()).thenReturn(true);
        when(backend.get(key, EnforcementDecision.class)).thenReturn(Optional.of(decision(identityChanged)));
        assertTrue(cache.getVerifiedAuthoritativeDecision(key, 42L, 7L, 5L, null).isEmpty());
    }

    private String key(SecurityRevisions revisions) {
        return cache.buildDecisionKey(ExecutionMode.AUTHORITATIVE, 42L, 7L, "org-1",
                "JOB", "9", 1L, "EDIT", 5L, revisions, "eval-1", "adapter-1");
    }

    private EnforcementDecision decision(SecurityRevisions revisions) {
        return new EnforcementDecision("d-1", Outcome.ALLOW, Completeness.COMPLETE,
                "release-1", 5L, "eval-1", "adapter-1", "adapter-1", revisions, 1L,
                List.of(), List.of(), List.of(), Instant.now(), Instant.now().plusSeconds(60),
                "POLICY_ALLOW", "audit:1", "corr-1", ExecutionMode.AUTHORITATIVE,
                EnforcementMode.CANONICAL_ENFORCED, "1.0");
    }
}
