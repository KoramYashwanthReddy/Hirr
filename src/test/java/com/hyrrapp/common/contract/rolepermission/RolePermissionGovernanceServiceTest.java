package com.hyrrapp.common.contract.rolepermission;

import com.hyrrapp.common.contract.permission.PermissionIdentifierNormalizer;
import com.hyrrapp.common.contract.permission.PermissionRegistryService;
import com.hyrrapp.common.contract.permission.compatibility.PermissionCompatibilityService;
import com.hyrrapp.common.contract.role.RoleRegistryService;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class RolePermissionGovernanceServiceTest {
    private final PermissionRegistryService permissionRegistry = new PermissionRegistryService(new PermissionIdentifierNormalizer());
    private final RolePermissionGovernanceService service = new RolePermissionGovernanceService(
            new RoleRegistryService(), permissionRegistry,
            new PermissionCompatibilityService(permissionRegistry));

    @Test
    void exposesRoleInventoryWithoutGrantingPermissions() {
        assertFalse(service.roleConfigurations().isEmpty());
        assertTrue(service.roleConfigurations().stream().allMatch(item -> item.status() == RolePermissionGovernanceModels.ConfigurationStatus.BLOCKED));
        assertTrue(service.roleConfigurations().stream().allMatch(item -> item.permissionKeys().isEmpty()));
    }

    @Test
    void bundlesAndTemplatesRemainInactive() {
        assertEquals(RolePermissionGovernanceModels.ConfigurationStatus.BLOCKED, service.bundles().getFirst().status());
        assertEquals(RolePermissionGovernanceModels.ConfigurationStatus.BLOCKED, service.templates().getFirst().status());
        assertFalse(service.policy().mutationEnabled());
    }
}
