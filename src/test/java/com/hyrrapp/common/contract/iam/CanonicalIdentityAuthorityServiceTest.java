package com.hyrrapp.common.contract.iam;

import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class CanonicalIdentityAuthorityServiceTest {
    @Test
    void resolvesExistingPrincipalWithoutUsingEmailAsIdentifier() {
        var principal = UserPrincipal.builder().id(42L).email("user@example.test").role(Role.USER).enabled(true).accountNonLocked(true).supportRoles(java.util.Set.of()).authorities(List.of()).build();
        var view = new CanonicalIdentityAuthorityService().resolve(principal);
        assertEquals("42", view.principal().identity().value());
        assertEquals("CORE_APPLICATION", view.principal().identity().namespace());
        assertNotEquals(principal.getEmail(), view.principal().identity().value());
        assertFalse(new CanonicalIdentityAuthorityService().authorityStatus().productionActivationEnabled());
    }
}
