package com.hyrrapp.common.contract.iam;

import java.util.List;

public final class CanonicalIdentityDtos {
    private CanonicalIdentityDtos() { }
    public record AuthorityStatus(String authorityId, String namespace, String mode, boolean productionActivationEnabled, String activationDecision) { }
    public record PrincipalView(CanonicalSecurityContracts.Principal principal, String existingRole, String category, List<String> existingSupportRoles) { }
}
