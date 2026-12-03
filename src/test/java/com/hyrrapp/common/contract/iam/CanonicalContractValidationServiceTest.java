package com.hyrrapp.common.contract.iam;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class CanonicalContractValidationServiceTest {
    private final CanonicalContractValidationService service = new CanonicalContractValidationService();

    @Test
    void rejectsUnsupportedVersionAndUntrustedScope() {
        var identity = new CanonicalSecurityContracts.IdentityRef("core-user", "42", CanonicalSecurityContracts.IdentityType.HUMAN, CanonicalSecurityContracts.IdentityStatus.ACTIVE);
        var principal = new CanonicalSecurityContracts.Principal(identity, "JWT", null, "session-1", "core-auth", "1.0");
        var request = new CanonicalSecurityContracts.AuthorizationRequest("req-1", principal, null, "read", new CanonicalSecurityContracts.ResourceRef("job", "job-1", "tenant-1", "42", "owner"), new CanonicalSecurityContracts.ScopeRef("tenant", "tenant-1", CanonicalSecurityContracts.ContextType.TENANT, CanonicalSecurityContracts.TrustLevel.UNTRUSTED), List.of("jobs.read"), Map.of(), "9.0");
        var result = service.validate(new CanonicalContractDtos.ValidationRequest("9.0", request, null));
        assertFalse(result.valid());
        assertTrue(result.errors().stream().anyMatch(error -> error.contains("Unsupported contract version")));
        assertTrue(result.errors().stream().anyMatch(error -> error.contains("Untrusted scope")));
    }

    @Test
    void acceptsVerifiedRequestWithoutGrantingAccess() {
        var identity = new CanonicalSecurityContracts.IdentityRef("core-user", "42", CanonicalSecurityContracts.IdentityType.HUMAN, CanonicalSecurityContracts.IdentityStatus.ACTIVE);
        var principal = new CanonicalSecurityContracts.Principal(identity, "JWT", null, "session-1", "core-auth", "1.0");
        var request = new CanonicalSecurityContracts.AuthorizationRequest("req-1", principal, null, "read", new CanonicalSecurityContracts.ResourceRef("job", "job-1", "tenant-1", "42", "owner"), new CanonicalSecurityContracts.ScopeRef("tenant", "tenant-1", CanonicalSecurityContracts.ContextType.TENANT, CanonicalSecurityContracts.TrustLevel.VERIFIED), List.of("jobs.read"), Map.of(), "1.0");
        var result = service.validate(new CanonicalContractDtos.ValidationRequest("1.0", request, null));
        assertTrue(result.valid());
        assertEquals("VALID", result.status());
    }
}
