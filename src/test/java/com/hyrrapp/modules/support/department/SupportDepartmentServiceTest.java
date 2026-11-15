package com.hyrrapp.modules.support.department;

import com.hyrrapp.modules.support.department.dto.*;
import com.hyrrapp.modules.support.department.repository.SupportDepartmentRepository;
import com.hyrrapp.modules.support.department.service.impl.SupportDepartmentServiceImpl;
import com.hyrrapp.modules.support.queue.service.SupportQueueService;
import com.hyrrapp.modules.support.team.dto.SupportTeamDto;
import com.hyrrapp.modules.support.team.service.SupportTeamService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@DisplayName("Module 52: Support Department Service - CRUD, Lifecycle & Validation Invariants")
class SupportDepartmentServiceTest {

    private SupportTeamService supportTeamService;
    private SupportQueueService supportQueueService;
    private SupportDepartmentServiceImpl departmentService;

    @BeforeEach
    void setUp() {
        supportTeamService = Mockito.mock(SupportTeamService.class);
        supportQueueService = Mockito.mock(SupportQueueService.class);

        when(supportTeamService.getTeams(any(), any(), any())).thenReturn(Collections.emptyList());
        when(supportQueueService.getAllQueues(any(), any())).thenReturn(Collections.emptyList());

        departmentService = new SupportDepartmentServiceImpl(supportTeamService, supportQueueService);
        departmentService.init();
    }

    @Test
    @DisplayName("AC-01: Catalog loading registers canonical enterprise departments")
    void testListDepartments() {
        List<SupportDepartmentDto> depts = departmentService.listDepartments(null, null, null);
        assertNotNull(depts);
        assertFalse(depts.isEmpty());
        assertTrue(depts.size() >= 3);

        assertTrue(depts.stream().anyMatch(d -> "CUSTOMER_SUPPORT".equalsIgnoreCase(d.getCode())));
        assertTrue(depts.stream().anyMatch(d -> "TECHNICAL_OPERATIONS".equalsIgnoreCase(d.getCode())));
        assertTrue(depts.stream().anyMatch(d -> "BILLING_OPERATIONS".equalsIgnoreCase(d.getCode())));
    }

    @Test
    @DisplayName("AC-02: Get department by ID and code lookup")
    void testGetDepartmentByIdAndCode() {
        Optional<SupportDepartmentDto> byId = departmentService.getDepartmentById("DEPT-CUSTOMER-SUPPORT");
        assertTrue(byId.isPresent());
        assertEquals("CUSTOMER_SUPPORT", byId.get().getCode());

        Optional<SupportDepartmentDto> byCode = departmentService.getDepartmentByCode("TECHNICAL_OPERATIONS");
        assertTrue(byCode.isPresent());
        assertEquals("DEPT-TECHNICAL-OPERATIONS", byCode.get().getDepartmentId());
    }

    @Test
    @DisplayName("AC-03: Create new support department successfully")
    void testCreateDepartmentSuccess() {
        CreateDepartmentRequest req = CreateDepartmentRequest.builder()
                .code("WORKPLACE_EXPERIENCE")
                .name("Workplace & Candidate Experience")
                .description("Onsite and remote candidate interview experience operations")
                .scopeType("GLOBAL")
                .managerEmail("cx.lead@hyrrapp.com")
                .reason("Enterprise expansion of support operations")
                .build();

        SupportDepartmentDto created = departmentService.createDepartment(req, "admin@hyrrapp.com");
        assertNotNull(created);
        assertEquals("WORKPLACE_EXPERIENCE", created.getCode());
        assertEquals("ACTIVE", created.getStatus());
        assertEquals("admin@hyrrapp.com", created.getCreatedBy());

        Optional<SupportDepartmentDto> fetched = departmentService.getDepartmentByCode("WORKPLACE_EXPERIENCE");
        assertTrue(fetched.isPresent());
    }

    @Test
    @DisplayName("AC-04: Create department rejects duplicate code")
    void testCreateDepartmentDuplicateCodeFails() {
        CreateDepartmentRequest req = CreateDepartmentRequest.builder()
                .code("CUSTOMER_SUPPORT")
                .name("Alternative Customer Support")
                .description("Duplicate code test")
                .scopeType("GLOBAL")
                .reason("Testing duplicate code rejection")
                .build();

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class, () ->
                departmentService.createDepartment(req, "admin@hyrrapp.com")
        );
        assertTrue(ex.getMessage().contains("already exists"));
    }

    @Test
    @DisplayName("AC-05: Create department rejects duplicate name in same scope")
    void testCreateDepartmentDuplicateNameInScopeFails() {
        CreateDepartmentRequest req = CreateDepartmentRequest.builder()
                .code("NEW_CS_CODE")
                .name("General Customer Support")
                .description("Duplicate name test")
                .scopeType("GLOBAL")
                .reason("Testing duplicate name rejection")
                .build();

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class, () ->
                departmentService.createDepartment(req, "admin@hyrrapp.com")
        );
        assertTrue(ex.getMessage().contains("already exists in scope GLOBAL"));
    }

    @Test
    @DisplayName("AC-06: Update department details successfully")
    void testUpdateDepartmentSuccess() {
        UpdateDepartmentRequest req = UpdateDepartmentRequest.builder()
                .name("Customer Care & Triage Central")
                .description("Updated enterprise customer care mission")
                .managerEmail("updated.lead@hyrrapp.com")
                .reason("Refining department naming and charter")
                .build();

        Optional<SupportDepartmentDto> updated = departmentService.updateDepartment("DEPT-CUSTOMER-SUPPORT", req, "admin@hyrrapp.com");
        assertTrue(updated.isPresent());
        assertEquals("Customer Care & Triage Central", updated.get().getName());
        assertEquals("updated.lead@hyrrapp.com", updated.get().getManagerEmail());
    }

    @Test
    @DisplayName("AC-07: Update department rejects setting self as parent")
    void testUpdateDepartmentSelfParentFails() {
        UpdateDepartmentRequest req = UpdateDepartmentRequest.builder()
                .name("Customer Support")
                .description("Self parent test")
                .parentDepartmentId("DEPT-CUSTOMER-SUPPORT")
                .reason("Testing self parent rejection")
                .build();

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class, () ->
                departmentService.updateDepartment("DEPT-CUSTOMER-SUPPORT", req, "admin@hyrrapp.com")
        );
        assertTrue(ex.getMessage().contains("cannot be its own parent"));
    }

    @Test
    @DisplayName("AC-08: Deactivate department succeeds when no active teams or queues remain")
    void testUpdateDepartmentStatusActiveToInactiveSafeSuccess() {
        UpdateDepartmentStatusRequest req = UpdateDepartmentStatusRequest.builder()
                .status("INACTIVE")
                .reason("Deprecating empty department safely")
                .build();

        Optional<SupportDepartmentDto> result = departmentService.updateDepartmentStatus("DEPT-CUSTOMER-SUPPORT", req, "admin@hyrrapp.com");
        assertTrue(result.isPresent());
        assertEquals("INACTIVE", result.get().getStatus());
    }

    @Test
    @DisplayName("AC-09: Deactivate department is rejected when active teams remain attached")
    void testDeactivateDepartmentWithActiveTeamsFails() {
        SupportTeamDto activeTeam = SupportTeamDto.builder()
                .teamId("STM-ACTIVE-TEST")
                .name("Active Tier 1 Team")
                .department("CUSTOMER_SUPPORT")
                .status("ACTIVE")
                .build();

        when(supportTeamService.getTeams(any(), any(), any())).thenReturn(List.of(activeTeam));

        UpdateDepartmentStatusRequest req = UpdateDepartmentStatusRequest.builder()
                .status("INACTIVE")
                .reason("Attempting premature deactivation")
                .build();

        IllegalStateException ex = assertThrows(IllegalStateException.class, () ->
                departmentService.updateDepartmentStatus("DEPT-CUSTOMER-SUPPORT", req, "admin@hyrrapp.com")
        );
        assertTrue(ex.getMessage().contains("Cannot deactivate department"));
        assertTrue(ex.getMessage().contains("active support team"));
    }

    @Test
    @DisplayName("AC-10: Department summary reports counts and breakdown")
    void testDepartmentSummary() {
        DepartmentSummaryDto summary = departmentService.getSummary();
        assertNotNull(summary);
        assertTrue(summary.getTotalDepartments() >= 3);
        assertTrue(summary.getActiveDepartments() >= 3);
        assertEquals(0, summary.getInactiveDepartments());
        assertNotNull(summary.getTeamsByDepartment());
    }
}

