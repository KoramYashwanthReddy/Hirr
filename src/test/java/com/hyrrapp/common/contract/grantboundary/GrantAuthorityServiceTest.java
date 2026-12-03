package com.hyrrapp.common.contract.grantboundary;

import com.hyrrapp.common.contract.permission.PermissionIdentifierNormalizer;
import com.hyrrapp.common.contract.permission.PermissionRegistryService;
import com.hyrrapp.common.contract.permissionconstraint.PermissionConstraintService;
import com.hyrrapp.common.contract.role.RoleRegistryService;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import org.junit.jupiter.api.Test;

import static com.hyrrapp.common.contract.accessassignment.AccessAssignmentModels.ScopeType.COMPANY;
import static com.hyrrapp.common.contract.grantboundary.GrantAuthorityModels.*;
import static org.junit.jupiter.api.Assertions.assertEquals;

class GrantAuthorityServiceTest {
    @Test
    void unavailablePrerequisitesFailClosedForOtherwisePrivilegedActor() {
        GrantAuthorityService service = new GrantAuthorityService(new RoleRegistryService(),
                new PermissionRegistryService(new PermissionIdentifierNormalizer()),
                new PermissionConstraintService(new PermissionRegistryService(new PermissionIdentifierNormalizer()), new PermissionIdentifierNormalizer()));
        UserPrincipal admin = UserPrincipal.builder().id(1L).role(Role.SUPER_ADMIN).enabled(true).build();

        GrantDecision result = service.evaluate(new GrantRequest(Operation.ASSIGN_ROLE, 2L, COMPANY, 44L,
                "COMPANY:COMPANY_ADMIN", null, "request-1"), admin);

        assertEquals(com.hyrrapp.common.contract.iam.CanonicalSecurityContracts.DecisionOutcome.DENY, result.outcome());
        assertEquals("GRANT_AUTHORITY_UNAVAILABLE", result.reasonCode());
    }
}
