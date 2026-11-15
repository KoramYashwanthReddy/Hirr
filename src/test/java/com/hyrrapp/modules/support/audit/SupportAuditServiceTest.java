package com.hyrrapp.modules.support.audit;

import com.hyrrapp.modules.support.audit.dto.*;
import com.hyrrapp.modules.support.audit.entity.*;
import com.hyrrapp.modules.support.audit.repository.SupportAuditFindingRepository;
import com.hyrrapp.modules.support.audit.repository.SupportAuditRunRepository;
import com.hyrrapp.modules.support.audit.service.impl.SupportAuditServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SupportAuditServiceTest {

    @Mock
    private SupportAuditRunRepository runRepository;

    @Mock
    private SupportAuditFindingRepository findingRepository;

    @InjectMocks
    private SupportAuditServiceImpl auditService;

    private SupportAuditRunEntity sampleRun;
    private SupportAuditFindingEntity sampleFinding;

    @BeforeEach
    void setUp() {
        sampleRun = SupportAuditRunEntity.builder()
                .id(1L)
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

        sampleFinding = SupportAuditFindingEntity.builder()
                .id(1L)
                .findingId("FINDING-SUP-001")
                .auditRunId("SAR-20261113-001")
                .category(FindingCategory.BACKEND)
                .severity(FindingSeverity.HIGH)
                .verificationStatus(FindingVerificationStatus.VERIFIED)
                .summary("Support domain module absent in core backend and Maven reactor")
                .explanation("Verified absence of support package in com.hyrrapp.modules")
                .evidenceReferences("src/main/java/com/hyrrapp/modules/")
                .affectedComponent("Core Backend")
                .recommendedAction("Adopt modular monolith pattern")
                .resolutionStatus("RESOLVED_IN_MODULE_1")
                .detectionTimestamp(LocalDateTime.now())
                .build();
    }

    @Test
    @DisplayName("getLatestAuditRun should return existing run if present")
    void testGetLatestAuditRun() {
        when(runRepository.findFirstByOrderByStartedAtDesc()).thenReturn(Optional.of(sampleRun));

        SupportAuditRunDto result = auditService.getLatestAuditRun();

        assertThat(result).isNotNull();
        assertThat(result.getRunId()).isEqualTo("SAR-20261113-001");
        assertThat(result.getExecutionStatus()).isEqualTo(AuditExecutionStatus.COMPLETED_WITH_FINDINGS);
        assertThat(result.getTotalFindings()).isEqualTo(12);
        assertThat(result.getBackendBuildStatus()).isEqualTo("VERIFIED_PASS");
    }

    @Test
    @DisplayName("getAuditSummary should calculate findings breakdown correctly")
    void testGetAuditSummary() {
        when(runRepository.findFirstByOrderByStartedAtDesc()).thenReturn(Optional.of(sampleRun));
        when(findingRepository.findByAuditRunId("SAR-20261113-001")).thenReturn(List.of(sampleFinding));

        SupportAuditSummaryDto summary = auditService.getAuditSummary();

        assertThat(summary).isNotNull();
        assertThat(summary.getRunId()).isEqualTo("SAR-20261113-001");
        assertThat(summary.getAuditedComponents()).isEqualTo(14);
        assertThat(summary.getFindingsBySeverity()).containsEntry("HIGH", 1L);
        assertThat(summary.getFindingsByCategory()).containsEntry("BACKEND", 1L);
        assertThat(summary.getVerificationSummary()).isNotNull();
        assertThat(summary.getVerificationSummary().getBackendBuildStatus()).isEqualTo("VERIFIED_PASS");
        assertThat(summary.getVerificationSummary().getInfrastructureBlockers()).isNotEmpty();
    }

    @Test
    @DisplayName("listAuditRuns should return list sorted by date")
    void testListAuditRuns() {
        when(runRepository.findAllByOrderByStartedAtDesc()).thenReturn(List.of(sampleRun));

        List<SupportAuditRunDto> runs = auditService.listAuditRuns();

        assertThat(runs).hasSize(1);
        assertThat(runs.get(0).getRunId()).isEqualTo("SAR-20261113-001");
    }

    @Test
    @DisplayName("getAuditRun with unknown ID should throw IllegalArgumentException")
    void testGetAuditRunWithUnknownId() {
        when(runRepository.findByRunId("UNKNOWN")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> auditService.getAuditRun("UNKNOWN"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Audit run not found");
    }

    @Test
    @DisplayName("searchFindings should query repository with filters and pagination")
    void testSearchFindings() {
        Pageable pageable = PageRequest.of(0, 10);
        Page<SupportAuditFindingEntity> page = new PageImpl<>(List.of(sampleFinding), pageable, 1);

        when(findingRepository.searchFindings(
                eq("SAR-20261113-001"),
                eq(FindingSeverity.HIGH),
                eq(FindingCategory.BACKEND),
                eq(FindingVerificationStatus.VERIFIED),
                eq("Core Backend"),
                eq(pageable)
        )).thenReturn(page);

        Page<SupportAuditFindingDto> result = auditService.searchFindings(
                "SAR-20261113-001",
                FindingSeverity.HIGH,
                FindingCategory.BACKEND,
                FindingVerificationStatus.VERIFIED,
                "Core Backend",
                pageable
        );

        assertThat(result).isNotNull();
        assertThat(result.getContent()).hasSize(1);
        assertThat(result.getContent().get(0).getFindingId()).isEqualTo("FINDING-SUP-001");
    }

    @Test
    @DisplayName("getRepositoryInventory should return truthful discovered inventory")
    void testGetRepositoryInventory() {
        ArchitectureInventoryDto inventory = auditService.getRepositoryInventory();

        assertThat(inventory).isNotNull();
        assertThat(inventory.getComponents()).isNotEmpty();
        assertThat(inventory.getComponents()).anyMatch(c -> c.getComponentName().contains("Core Spring Boot"));
        assertThat(inventory.getComponents()).anyMatch(c -> c.getComponentName().contains("PostgreSQL"));
        assertThat(inventory.getComponents()).anyMatch(c -> c.getCategory().equals("FRONTEND"));
    }

    @Test
    @DisplayName("getArchitectureOverview should distinguish existing from proposed services")
    void testGetArchitectureOverview() {
        ArchitectureOverviewDto overview = auditService.getArchitectureOverview();

        assertThat(overview).isNotNull();
        assertThat(overview.getExistingVerifiedComponents()).isNotEmpty();
        assertThat(overview.getProposedSupportDomains()).isNotEmpty();
        assertThat(overview.getDependencyEdges()).isNotEmpty();
        assertThat(overview.getDataOwnershipBoundaries()).isNotEmpty();

        assertThat(overview.getExistingVerifiedComponents())
                .allMatch(c -> "VERIFIED_EXISTING".equals(c.getStatus()));
        assertThat(overview.getProposedSupportDomains())
                .anyMatch(c -> "PROPOSED".equals(c.getStatus()));
    }

    @Test
    @DisplayName("triggerAuditRun should create and persist new audit run with findings")
    void testTriggerAuditRun() {
        when(runRepository.save(any(SupportAuditRunEntity.class))).thenAnswer(inv -> {
            SupportAuditRunEntity run = inv.getArgument(0);
            run.setId(2L);
            return run;
        });

        TriggerAuditRequest req = TriggerAuditRequest.builder()
                .scope("FULL_AUDIT")
                .notes("Manual audit verification")
                .build();

        SupportAuditRunDto created = auditService.triggerAuditRun(req, "admin@hyrrapp.com");

        assertThat(created).isNotNull();
        assertThat(created.getRunId()).startsWith("SAR-");
        assertThat(created.getTriggeredBy()).isEqualTo("admin@hyrrapp.com");
        verify(findingRepository, times(1)).saveAll(any());
    }
}

