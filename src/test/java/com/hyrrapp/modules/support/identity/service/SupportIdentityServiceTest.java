package com.hyrrapp.modules.support.identity.service;

import com.hyrrapp.modules.support.identity.dto.*;
import com.hyrrapp.modules.support.identity.service.impl.SupportIdentityServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class SupportIdentityServiceTest {

    private SupportIdentityServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new SupportIdentityServiceImpl();
        service.init();
    }

    @Test
    @DisplayName("Should load summary with canonical authority and role assignment counts")
    void testGetSummary() {
        SupportIdentitySummaryDto summary = service.getSummary();
        assertNotNull(summary);
        assertEquals("com.hyrrapp.modules.auth (users table)", summary.getCanonicalAuthority());
        assertEquals("HirrApp BCrypt Password Encoder", summary.getPasswordAuthority());
        assertTrue(summary.getTotalAssignments() >= 8);
        assertTrue(summary.getActiveAssignments() >= 5);
        assertEquals(5, summary.getTotalCatalogRoles());
    }

    @Test
    @DisplayName("Should retrieve roles catalog and find defined support roles")
    void testGetRolesCatalog() {
        List<SupportRoleCatalogDto> catalog = service.getRolesCatalog();
        assertFalse(catalog.isEmpty());
        assertTrue(catalog.stream().anyMatch(r -> r.getRole().equals("SUPPORT_AGENT")));
        assertTrue(catalog.stream().anyMatch(r -> r.getRole().equals("SUPPORT_ADMIN")));
        assertTrue(catalog.stream().anyMatch(r -> r.getRole().equals("SUPPORT_SPECIALIST")));
    }

    @Test
    @DisplayName("Should filter assignments by status and scope")
    void testFilterAssignments() {
        List<SupportRoleAssignmentDto> activeAssignments = service.getAssignments("ACTIVE", null, null);
        assertFalse(activeAssignments.isEmpty());
        assertTrue(activeAssignments.stream().allMatch(a -> a.getStatus().equalsIgnoreCase("ACTIVE")));

        List<SupportRoleAssignmentDto> companyAssignments = service.getAssignments(null, null, "COMPANY");
        assertFalse(companyAssignments.isEmpty());
        assertTrue(companyAssignments.stream().allMatch(a -> a.getScopeType().equalsIgnoreCase("COMPANY")));
    }

    @Test
    @DisplayName("Should create new support role assignment with audit record")
    void testCreateAssignment() {
        CreateSupportAssignmentRequest req = CreateSupportAssignmentRequest.builder()
                .userId(99L)
                .userEmail("new.agent@hyrrapp.com")
                .supportRole("SUPPORT_AGENT")
                .scopeType("GLOBAL")
                .assignmentReason("New hire tier 1 customer support")
                .build();

        SupportRoleAssignmentDto created = service.createAssignment(req, "admin@hyrrapp.com");
        assertNotNull(created);
        assertNotNull(created.getAssignmentId());
        assertEquals("ACTIVE", created.getStatus());
        assertEquals("new.agent@hyrrapp.com", created.getUserEmail());

        List<SupportRoleAuditLogDto> audit = service.getAuditHistory(created.getAssignmentId());
        assertFalse(audit.isEmpty());
        assertEquals("ASSIGNED", audit.get(0).getAction());
        assertEquals("admin@hyrrapp.com", audit.get(0).getActingAdmin());
    }

    @Test
    @DisplayName("Should update assignment status to SUSPENDED and prevent modifying REVOKED")
    void testUpdateStatusLifecycle() {
        UpdateSupportAssignmentStatusRequest suspendReq = UpdateSupportAssignmentStatusRequest.builder()
                .status("SUSPENDED")
                .reason("Security audit investigation")
                .build();

        Optional<SupportRoleAssignmentDto> updated = service.updateAssignmentStatus("SRA-1004", suspendReq, "admin@hyrrapp.com");
        assertTrue(updated.isPresent());
        assertEquals("SUSPENDED", updated.get().getStatus());
        assertEquals("Security audit investigation", updated.get().getSuspensionReason());

        // Revoked assignment SRA-1008 cannot transition
        UpdateSupportAssignmentStatusRequest reinstateReq = UpdateSupportAssignmentStatusRequest.builder()
                .status("ACTIVE")
                .reason("Attempted reactivation")
                .build();

        assertThrows(IllegalStateException.class, () ->
                service.updateAssignmentStatus("SRA-1008", reinstateReq, "admin@hyrrapp.com"));
    }
}

