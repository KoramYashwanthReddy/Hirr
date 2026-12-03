package com.hyrrapp.common.contract.permission.compatibility;

import com.hyrrapp.common.contract.permission.PermissionIdentifierNormalizer;
import com.hyrrapp.common.contract.permission.PermissionRegistryService;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class PermissionCompatibilityServiceTest {
    private final PermissionCompatibilityService service = new PermissionCompatibilityService(
            new PermissionRegistryService(new PermissionIdentifierNormalizer()));

    @Test
    void discoversAllInScopeCatalogsWithoutActivatingAdapters() {
        var entries = service.entries();
        assertTrue(entries.stream().anyMatch(entry -> entry.sourceCatalog().equals("SUPPORT")));
        assertTrue(entries.stream().anyMatch(entry -> entry.sourceCatalog().equals("INTEGRATION")));
        assertTrue(entries.stream().anyMatch(entry -> entry.sourceCatalog().equals("REFERRAL")));
        assertTrue(entries.stream().anyMatch(entry -> entry.sourceCatalog().equals("BILLING")));
        assertTrue(entries.stream().anyMatch(entry -> entry.sourceCatalog().equals("VERIFICATION")));
        assertTrue(entries.stream().noneMatch(PermissionCompatibilityModels.CatalogEntry::adapterActive));
    }

    @Test
    void readinessRemainsNoGoUntilSemanticReviewAndModule16ReadinessExist() {
        assertEquals("NO_GO", service.readiness().decision());
        assertFalse(service.policy().adapterActivationEnabled());
    }
}
