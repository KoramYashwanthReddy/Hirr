package com.hyrrapp.common.contract.permissionconstraint;

import com.hyrrapp.common.contract.permission.PermissionIdentifierNormalizer;
import com.hyrrapp.common.contract.permission.PermissionRegistryService;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class PermissionConstraintServiceTest {
    private final PermissionConstraintService service = new PermissionConstraintService(
            new PermissionRegistryService(new PermissionIdentifierNormalizer()), new PermissionIdentifierNormalizer());

    @Test
    void explicitDenyTakesPrecedenceOverGrant() {
        var result = service.analyze("verification.dashboard.read",
                List.of("verification.dashboard.read"), List.of("verification.dashboard.read"));
        assertEquals(PermissionConstraintModels.Decision.DENY, result.decision());
        assertEquals(List.of("verification.dashboard.read"), result.applicableDenials());
    }

    @Test
    void unknownPermissionFailsClosed() {
        assertEquals(PermissionConstraintModels.Decision.DENY,
                service.analyze("platform.unknown.read", Set.of(), Set.of()).decision());
    }

    @Test
    void circularDependencyIsRejected() {
        var result = service.validateGraph(Map.of("a.b.read", Set.of("a.c.read"), "a.c.read", Set.of("a.b.read")));
        assertFalse(result.valid());
        assertFalse(result.cycles().isEmpty());
    }

    @Test
    void readinessRemainsNoGoWithoutApprovedConstraintAuthority() {
        assertEquals("NO_GO", service.readiness().decision());
        assertFalse(service.policy().denyEnforcementEnabled());
    }
}
