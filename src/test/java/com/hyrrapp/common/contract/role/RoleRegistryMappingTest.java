package com.hyrrapp.common.contract.role;

import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.company.entity.CompanyRole;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import java.util.HashSet;
import static org.junit.jupiter.api.Assertions.*;

class RoleRegistryMappingTest {
    private final RoleRegistryService service = new RoleRegistryService();

    @Test void enumMatchRemainsUnverifiedAndCannotActivateRegistry() {
        var result = service.validateLegacyMapping("COMPANY", "COMPANY_ADMIN", "COMPANY:COMPANY_ADMIN");
        assertTrue(result.valid());
        assertEquals("UNVERIFIED", result.status());
        assertFalse(service.policy().productionActivationEnabled());
    }

    @Test void sourceSubstitutionAndUnknownRolesAreRejected() {
        assertFalse(service.validateLegacyMapping("COMPANY", "COMPANY_ADMIN", "CORE_SYSTEM:COMPANY_ADMIN").valid());
        assertFalse(service.validateLegacyMapping("COMPANY", "NOT_A_ROLE", "COMPANY:NOT_A_ROLE").valid());
        assertFalse(service.validateLegacyMapping(null, "USER", "CORE_SYSTEM:USER").valid());
    }

    @ParameterizedTest
    @EnumSource(Role.class)
    void everyPlatformRoleHasAUniqueUnverifiedRegistryProjection(Role role) {
        var expected = "CORE_SYSTEM:" + role.name();
        assertEquals(1, service.definitions().stream().filter(definition -> definition.canonicalId().equals(expected)).count());
        assertEquals("UNVERIFIED", service.validateLegacyMapping("CORE_SYSTEM", role.name(), expected).status());
    }

    @ParameterizedTest
    @EnumSource(CompanyRole.class)
    void everyCompanyRoleHasAUniqueUnverifiedRegistryProjection(CompanyRole role) {
        var expected = "COMPANY:" + role.name();
        assertEquals(1, service.definitions().stream().filter(definition -> definition.canonicalId().equals(expected)).count());
        assertEquals("UNVERIFIED", service.validateLegacyMapping("COMPANY", role.name(), expected).status());
    }

    @Test void namespacesPreventSameNamedRolesFromColliding() {
        var definitions = service.definitions();
        assertEquals(Role.values().length + CompanyRole.values().length, definitions.size());
        assertEquals(definitions.size(), new HashSet<>(definitions.stream().map(RoleRegistryDtos.RoleDefinition::canonicalId).toList()).size());
    }
}
