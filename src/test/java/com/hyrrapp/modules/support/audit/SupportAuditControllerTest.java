package com.hyrrapp.modules.support.audit;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.hyrrapp.modules.support.audit.controller.SupportAuditController;
import com.hyrrapp.modules.support.audit.dto.*;
import com.hyrrapp.modules.support.audit.entity.AuditExecutionStatus;
import com.hyrrapp.modules.support.audit.entity.FindingCategory;
import com.hyrrapp.modules.support.audit.entity.FindingSeverity;
import com.hyrrapp.modules.support.audit.entity.FindingVerificationStatus;
import com.hyrrapp.modules.support.audit.service.SupportAuditService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.MediaType;
import org.springframework.security.web.method.annotation.AuthenticationPrincipalArgumentResolver;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@ExtendWith(MockitoExtension.class)
class SupportAuditControllerTest {

    private MockMvc mockMvc;
    private ObjectMapper objectMapper;

    @Mock
    private SupportAuditService auditService;

    @InjectMocks
    private SupportAuditController auditController;

    private SupportAuditRunDto sampleRun;
    private SupportAuditFindingDto sampleFinding;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        objectMapper.registerModule(new JavaTimeModule());

        mockMvc = MockMvcBuilders.standaloneSetup(auditController)
                .setCustomArgumentResolvers(new AuthenticationPrincipalArgumentResolver())
                .build();

        sampleRun = SupportAuditRunDto.builder()
                .runId("SAR-20261113-001")
                .executionStatus(AuditExecutionStatus.COMPLETED_WITH_FINDINGS)
                .triggerType("SYSTEM_BASELINE")
                .triggeredBy("system_architect")
                .scope("COMPLETE_REPOSITORY_AND_ARCHITECTURE")
                .totalComponents(14)
                .totalChecks(28)
                .completedChecks(24)
                .failedChecks(2)
                .unverifiedChecks(2)
                .totalFindings(12)
                .criticalFindings(0)
                .highFindings(2)
                .mediumFindings(5)
                .lowFindings(3)
                .informationalFindings(2)
                .backendBuildStatus("VERIFIED_PASS")
                .backendTestStatus("VERIFIED_PASS")
                .frontendValidationStatus("PARTIALLY_VERIFIED")
                .databaseVerificationStatus("VERIFIED_PASS")
                .securityVerificationStatus("VERIFIED_PASS")
                .infrastructureStatus("PARTIALLY_VERIFIED")
                .startedAt(LocalDateTime.now())
                .completedAt(LocalDateTime.now())
                .build();

        sampleFinding = SupportAuditFindingDto.builder()
                .findingId("FINDING-SUP-001")
                .auditRunId("SAR-20261113-001")
                .category(FindingCategory.BACKEND)
                .severity(FindingSeverity.HIGH)
                .verificationStatus(FindingVerificationStatus.VERIFIED)
                .summary("Support domain module absent in core backend")
                .explanation("Verified absence of support package")
                .evidenceReferences("src/main/java/com/hyrrapp/modules/")
                .affectedComponent("Core Backend")
                .recommendedAction("Adopt modular monolith pattern")
                .resolutionStatus("RESOLVED_IN_MODULE_1")
                .detectionTimestamp(LocalDateTime.now())
                .build();
    }

    @Test
    @DisplayName("GET /api/v1/support/audit/runs/latest returns 200 with latest audit run")
    void testGetLatestAuditRun() throws Exception {
        when(auditService.getLatestAuditRun()).thenReturn(sampleRun);

        mockMvc.perform(get("/api/v1/support/audit/runs/latest"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.runId").value("SAR-20261113-001"))
                .andExpect(jsonPath("$.data.executionStatus").value("COMPLETED_WITH_FINDINGS"))
                .andExpect(jsonPath("$.data.totalFindings").value(12))
                .andExpect(jsonPath("$.data.backendBuildStatus").value("VERIFIED_PASS"));
    }

    @Test
    @DisplayName("GET /api/v1/support/audit/runs returns 200 with list of runs")
    void testListAuditRuns() throws Exception {
        when(auditService.listAuditRuns()).thenReturn(List.of(sampleRun));

        mockMvc.perform(get("/api/v1/support/audit/runs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data[0].runId").value("SAR-20261113-001"));
    }

    @Test
    @DisplayName("GET /api/v1/support/audit/runs/{runId} returns 200 for known run")
    void testGetAuditRunById() throws Exception {
        when(auditService.getAuditRun("SAR-20261113-001")).thenReturn(sampleRun);

        mockMvc.perform(get("/api/v1/support/audit/runs/SAR-20261113-001"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.runId").value("SAR-20261113-001"));
    }

    @Test
    @DisplayName("GET /api/v1/support/audit/runs/{runId}/findings returns 200 with paginated findings")
    void testSearchFindings() throws Exception {
        PageImpl<SupportAuditFindingDto> page = new PageImpl<>(List.of(sampleFinding), PageRequest.of(0, 20), 1);
        when(auditService.searchFindings(eq("SAR-20261113-001"), any(), any(), any(), any(), any()))
                .thenReturn(page);

        mockMvc.perform(get("/api/v1/support/audit/runs/SAR-20261113-001/findings")
                        .param("severity", "HIGH")
                        .param("category", "BACKEND"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.content[0].findingId").value("FINDING-SUP-001"))
                .andExpect(jsonPath("$.data.content[0].severity").value("HIGH"))
                .andExpect(jsonPath("$.data.content[0].category").value("BACKEND"));
    }

    @Test
    @DisplayName("GET /api/v1/support/audit/summary returns 200 with metrics and breakdown")
    void testGetAuditSummary() throws Exception {
        SupportAuditSummaryDto summary = SupportAuditSummaryDto.builder()
                .runId("SAR-20261113-001")
                .executionStatus("COMPLETED_WITH_FINDINGS")
                .auditedComponents(14)
                .totalFindings(12)
                .criticalAndHighFindings(2)
                .completedChecks(24)
                .failedChecks(2)
                .unverifiedChecks(2)
                .findingsBySeverity(Map.of("HIGH", 2L, "MEDIUM", 5L))
                .findingsByCategory(Map.of("BACKEND", 1L, "FRONTEND", 2L))
                .verificationSummary(VerificationSummaryDto.builder()
                        .backendBuildStatus("VERIFIED_PASS")
                        .backendTestStatus("VERIFIED_PASS")
                        .frontendValidationStatus("PARTIALLY_VERIFIED")
                        .databaseVerificationStatus("VERIFIED_PASS")
                        .securityVerificationStatus("VERIFIED_PASS")
                        .infrastructureStatus("PARTIALLY_VERIFIED")
                        .infrastructureBlockers(List.of("Redis unavailable on localhost:6379"))
                        .unresolvedIssues(List.of("Support workspace mock data fallback"))
                        .build())
                .build();

        when(auditService.getAuditSummary()).thenReturn(summary);

        mockMvc.perform(get("/api/v1/support/audit/summary"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.runId").value("SAR-20261113-001"))
                .andExpect(jsonPath("$.data.auditedComponents").value(14))
                .andExpect(jsonPath("$.data.totalFindings").value(12))
                .andExpect(jsonPath("$.data.criticalAndHighFindings").value(2));
    }

    @Test
    @DisplayName("GET /api/v1/support/audit/inventory returns 200 with repository components")
    void testGetRepositoryInventory() throws Exception {
        ArchitectureInventoryDto inventory = ArchitectureInventoryDto.builder()
                .generatedAt(LocalDateTime.now().toString())
                .components(List.of(ArchitectureInventoryDto.ComponentInventoryItem.builder()
                        .category("BACKEND")
                        .componentName("Core Spring Boot Application")
                        .status("IMPLEMENTED_AND_VERIFIED")
                        .implementationType("VERIFIED_EXISTING")
                        .location("src/main/java/com/hyrrapp/")
                        .evidence("Java 21, pom.xml")
                        .build()))
                .build();

        when(auditService.getRepositoryInventory()).thenReturn(inventory);

        mockMvc.perform(get("/api/v1/support/audit/inventory"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.components[0].componentName").value("Core Spring Boot Application"));
    }

    @Test
    @DisplayName("GET /api/v1/support/audit/architecture returns 200 with architecture overview")
    void testGetArchitectureOverview() throws Exception {
        ArchitectureOverviewDto overview = ArchitectureOverviewDto.builder()
                .existingVerifiedComponents(List.of(ArchitectureOverviewDto.ServiceNodeDto.builder()
                        .id("comp-core")
                        .name("Core Application")
                        .status("VERIFIED_EXISTING")
                        .build()))
                .proposedSupportDomains(List.of(ArchitectureOverviewDto.ServiceNodeDto.builder()
                        .id("sup-ticket-mgmt")
                        .name("Ticket Management Domain")
                        .status("PROPOSED")
                        .build()))
                .dependencyEdges(Collections.emptyList())
                .dataOwnershipBoundaries(Collections.emptyList())
                .build();

        when(auditService.getArchitectureOverview()).thenReturn(overview);

        mockMvc.perform(get("/api/v1/support/audit/architecture"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.existingVerifiedComponents[0].name").value("Core Application"))
                .andExpect(jsonPath("$.data.proposedSupportDomains[0].status").value("PROPOSED"));
    }

    @Test
    @DisplayName("POST /api/v1/support/audit/runs triggers new audit and returns 200")
    void testTriggerAuditRun() throws Exception {
        when(auditService.triggerAuditRun(any(), any())).thenReturn(sampleRun);

        TriggerAuditRequest req = TriggerAuditRequest.builder()
                .scope("FULL_AUDIT")
                .notes("Re-check after Module 1")
                .build();

        mockMvc.perform(post("/api/v1/support/audit/runs")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.runId").value("SAR-20261113-001"));
    }
}

