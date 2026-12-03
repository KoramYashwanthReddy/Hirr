package com.hyrrapp.common.contract.permissionlifecycle;

import com.hyrrapp.common.contract.permission.PermissionIdentifierNormalizer;
import com.hyrrapp.common.contract.permission.PermissionRegistryService;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class PermissionLifecycleServiceTest {
    private final PermissionLifecycleService service = new PermissionLifecycleService(
            new PermissionRegistryService(new PermissionIdentifierNormalizer()), new PermissionIdentifierNormalizer());

    @Test
    void publishedPermissionCannotBeRewrittenDirectly() {
        var result = service.validateTransition(PermissionLifecycleModels.State.PUBLISHED,
                PermissionLifecycleModels.State.DRAFT);
        assertFalse(result.valid());
    }

    @Test
    void retiredPermissionFailsClosedAtRuntime() {
        var result = service.runtimeDecision("verification.dashboard.read", PermissionLifecycleModels.State.RETIRED);
        assertEquals(PermissionLifecycleModels.Decision.DENY, result.decision());
    }

    @Test
    void draftPermissionNeverAuthorizes() {
        var result = service.runtimeDecision("verification.dashboard.read", PermissionLifecycleModels.State.DRAFT);
        assertEquals(PermissionLifecycleModels.Decision.DENY, result.decision());
    }

    @Test
    void lifecycleReadinessRemainsNoGoWithoutAuthority() {
        assertEquals("NO_GO", service.readiness().decision());
        assertFalse(service.policy().activationEnabled());
    }
}
