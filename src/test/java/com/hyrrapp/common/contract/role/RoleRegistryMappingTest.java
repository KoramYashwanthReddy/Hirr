package com.hyrrapp.common.contract.role;

import org.junit.jupiter.api.Test;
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
}
