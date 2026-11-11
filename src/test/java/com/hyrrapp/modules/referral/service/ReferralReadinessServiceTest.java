package com.hyrrapp.modules.referral.service;

import com.hyrrapp.modules.referral.dto.*;
import com.hyrrapp.modules.referral.entity.ReferralAuditFindingEntity;
import com.hyrrapp.modules.referral.entity.ReferralAuditHistoryEntity;
import com.hyrrapp.modules.referral.model.*;
import com.hyrrapp.modules.referral.repository.ReferralAuditFindingRepository;
import com.hyrrapp.modules.referral.repository.ReferralAuditHistoryRepository;
import com.hyrrapp.modules.referral.service.impl.ReferralReadinessServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.ApplicationContext;
import org.springframework.core.env.Environment;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.Statement;
import java.time.LocalDateTime;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ReferralReadinessServiceTest {

    @Mock
    private ApplicationContext applicationContext;

    @Mock
    private Environment environment;

    @Mock
    private ObjectProvider<DataSource> dataSourceProvider;

    @Mock
    private ReferralAuditFindingRepository findingRepository;

    @Mock
    private ReferralAuditHistoryRepository historyRepository;

    private ReferralReadinessServiceImpl readinessService;

    @BeforeEach
    void setUp() {
        lenient().when(environment.getActiveProfiles()).thenReturn(new String[]{"test"});

        readinessService = new ReferralReadinessServiceImpl(
                applicationContext,
                environment,
                dataSourceProvider,
                findingRepository,
                historyRepository
        );
    }

    @Test
    @DisplayName("Should aggregate referral readiness summary correctly")
    void shouldAggregateReadinessSummary() {
        when(findingRepository.countByStatus(ReferralFindingStatus.OPEN)).thenReturn(1L);
        when(findingRepository.countByStatus(ReferralFindingStatus.IN_PROGRESS)).thenReturn(0L);
        when(findingRepository.countByStatus(ReferralFindingStatus.REMEDIATED)).thenReturn(1L);
        when(findingRepository.countByStatus(ReferralFindingStatus.VERIFIED)).thenReturn(1L);
        when(findingRepository.countByStatus(ReferralFindingStatus.CLOSED)).thenReturn(0L);

        ReferralReadinessSummaryDto summary = readinessService.getReadinessSummary();

        assertThat(summary).isNotNull();
        assertThat(summary.getTotalModules()).isEqualTo(89);
        assertThat(summary.getCompletedModules()).isEqualTo(1); // Module 01 completed
        assertThat(summary.getReadyModules()).isGreaterThanOrEqualTo(2); // Modules 02 and 03 ready
        assertThat(summary.getTotalComponents()).isEqualTo(14);
        assertThat(summary.getVerifiedExistingCount()).isGreaterThanOrEqualTo(10);
        assertThat(summary.getTotalRisks()).isEqualTo(4);
        assertThat(summary.getCriticalRisks()).isEqualTo(1); // Bounty Escrow Double-Spending
        assertThat(summary.isMultiTenantSchemaSeparationVerified()).isTrue();
        assertThat(summary.isFinancialLedgerIntegrityVerified()).isTrue();
        assertThat(summary.isDeterministicEngineConstrained()).isTrue();
        assertThat(summary.getActiveProfile()).isEqualTo("test");
        assertThat(summary.getOverallStatus()).isEqualTo("ACTION_REQUIRED"); // Critical risk requires mitigation in Mod 49
    }

    @Test
    @DisplayName("Should retrieve full component inventory covering all 14 architectural integration points")
    void shouldRetrieveComponentInventory() {
        List<ReferralIntegrationComponentDto> components = readinessService.getComponentInventory();

        assertThat(components).hasSize(14);

        ReferralIntegrationComponentDto iam = components.stream()
                .filter(c -> c.getId().equals("REF-INT-01")).findFirst().orElse(null);
        assertThat(iam).isNotNull();
        assertThat(iam.getStatus()).isEqualTo(ReferralComponentStatus.VERIFIED_EXISTING);
        assertThat(iam.getCategory()).isEqualTo(ReferralIntegrationCategory.AUTH_AND_IDENTITY);

        ReferralIntegrationComponentDto tenancy = components.stream()
                .filter(c -> c.getId().equals("REF-INT-02")).findFirst().orElse(null);
        assertThat(tenancy).isNotNull();
        assertThat(tenancy.getCategory()).isEqualTo(ReferralIntegrationCategory.COMPANY_AND_TENANCY);

        ReferralIntegrationComponentDto ledger = components.stream()
                .filter(c -> c.getId().equals("REF-INT-08")).findFirst().orElse(null);
        assertThat(ledger).isNotNull();
        assertThat(ledger.getCategory()).isEqualTo(ReferralIntegrationCategory.FINANCIAL_AND_LEDGER);
        assertThat(ledger.getStatus()).isEqualTo(ReferralComponentStatus.PARTIALLY_IMPLEMENTED);
    }

    @Test
    @DisplayName("Should retrieve complete 89-module dependency roadmap mapped across 6 phases")
    void shouldRetrieve89ModuleRoadmap() {
        List<ReferralModuleRoadmapDto> modules = readinessService.getModuleRoadmap();

        assertThat(modules).hasSize(89);

        // Verify Module 01 is completed
        ReferralModuleRoadmapDto mod01 = modules.stream()
                .filter(m -> m.getModuleNumber() == 1).findFirst().orElse(null);
        assertThat(mod01).isNotNull();
        assertThat(mod01.getReadinessStatus()).isEqualTo(ReferralModuleReadinessStatus.COMPLETED);
        assertThat(mod01.getPhase()).isEqualTo(1);

        // Verify Module 02 is ready for implementation
        ReferralModuleRoadmapDto mod02 = modules.stream()
                .filter(m -> m.getModuleNumber() == 2).findFirst().orElse(null);
        assertThat(mod02).isNotNull();
        assertThat(mod02.getReadinessStatus()).isEqualTo(ReferralModuleReadinessStatus.READY);
        assertThat(mod02.getDependencies()).contains("MOD-01");

        // Verify Phase counts
        long phase1Count = modules.stream().filter(m -> m.getPhase() == 1).count();
        long phase2Count = modules.stream().filter(m -> m.getPhase() == 2).count();
        long phase3Count = modules.stream().filter(m -> m.getPhase() == 3).count();
        long phase4Count = modules.stream().filter(m -> m.getPhase() == 4).count();
        long phase5Count = modules.stream().filter(m -> m.getPhase() == 5).count();
        long phase6Count = modules.stream().filter(m -> m.getPhase() == 6).count();

        assertThat(phase1Count).isEqualTo(15);
        assertThat(phase2Count).isEqualTo(15);
        assertThat(phase3Count).isEqualTo(18);
        assertThat(phase4Count).isEqualTo(17);
        assertThat(phase5Count).isEqualTo(12);
        assertThat(phase6Count).isEqualTo(12);
        assertThat(phase1Count + phase2Count + phase3Count + phase4Count + phase5Count + phase6Count).isEqualTo(89);
    }

    @Test
    @DisplayName("Should execute architecture readiness sweep and return verification outcome")
    void shouldExecuteReadinessSweep() {
        when(findingRepository.countByStatus(ReferralFindingStatus.OPEN)).thenReturn(2L);
        when(findingRepository.countByStatus(ReferralFindingStatus.IN_PROGRESS)).thenReturn(1L);

        ReferralReadinessVerificationResultDto result = readinessService.verifyArchitectureReadiness();

        assertThat(result).isNotNull();
        assertThat(result.getStatus()).isEqualTo("COMPLETED");
        assertThat(result.getCheckedComponents()).isEqualTo(14);
        assertThat(result.getEvaluatedModules()).isEqualTo(89);
        assertThat(result.getEvaluatedRisks()).isEqualTo(4);
        assertThat(result.isReadyForModule02()).isTrue();
        assertThat(result.getVerificationMessages()).isNotEmpty();
    }

    @Test
    @DisplayName("Should perform full finding lifecycle: create, update, remediate, verify")
    void shouldPerformFindingLifecycle() {
        CreateReferralFindingRequest createReq = CreateReferralFindingRequest.builder()
                .findingCode("REF-AUDIT-TEST-01")
                .title("Test Finding Title")
                .category(ReferralIntegrationCategory.COMPANY_AND_TENANCY)
                .severity(ReferralFindingSeverity.HIGH)
                .affectedComponent("TestComponent")
                .description("Test description")
                .assignedOwner("Lead Architect")
                .build();

        when(findingRepository.existsByFindingCode("REF-AUDIT-TEST-01")).thenReturn(false);

        ReferralAuditFindingEntity savedEntity = ReferralAuditFindingEntity.builder()
                .id(101L)
                .findingCode("REF-AUDIT-TEST-01")
                .title("Test Finding Title")
                .category(ReferralIntegrationCategory.COMPANY_AND_TENANCY)
                .severity(ReferralFindingSeverity.HIGH)
                .status(ReferralFindingStatus.OPEN)
                .affectedComponent("TestComponent")
                .description("Test description")
                .assignedOwner("Lead Architect")
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();

        when(findingRepository.save(any(ReferralAuditFindingEntity.class))).thenReturn(savedEntity);

        // 1. Create
        ReferralAuditFindingDto created = readinessService.createFinding(createReq, "TEST_ADMIN");
        assertThat(created).isNotNull();
        assertThat(created.getId()).isEqualTo(101L);
        assertThat(created.getStatus()).isEqualTo(ReferralFindingStatus.OPEN);

        verify(historyRepository).save(any(ReferralAuditHistoryEntity.class));

        // 2. Remediate
        when(findingRepository.findById(101L)).thenReturn(Optional.of(savedEntity));
        RemediateFindingRequest remReq = RemediateFindingRequest.builder()
                .remediationNotes("Applied patch V164_1")
                .supportingEvidence("Git commit abcd123")
                .build();

        ReferralAuditFindingDto remediated = readinessService.remediateFinding(101L, remReq, "TEST_ADMIN");
        assertThat(remediated).isNotNull();
        assertThat(savedEntity.getStatus()).isEqualTo(ReferralFindingStatus.REMEDIATED);

        // 3. Verify
        VerifyFindingRequest verReq = VerifyFindingRequest.builder()
                .verificationOutcome("PASSED")
                .verificationNotes("Tested in CI runner")
                .build();

        ReferralAuditFindingDto verified = readinessService.verifyFinding(101L, verReq, "SECURITY_AUDITOR");
        assertThat(verified).isNotNull();
        assertThat(savedEntity.getStatus()).isEqualTo(ReferralFindingStatus.VERIFIED);
        assertThat(savedEntity.getVerifiedBy()).isEqualTo("SECURITY_AUDITOR");
    }

    @Test
    @DisplayName("Should prevent creation of finding with duplicate code")
    void shouldPreventDuplicateFindingCode() {
        CreateReferralFindingRequest req = CreateReferralFindingRequest.builder()
                .findingCode("REF-DUPLICATE")
                .title("Dup")
                .category(ReferralIntegrationCategory.AUTH_AND_IDENTITY)
                .severity(ReferralFindingSeverity.LOW)
                .affectedComponent("Comp")
                .description("Desc")
                .build();

        when(findingRepository.existsByFindingCode("REF-DUPLICATE")).thenReturn(true);

        assertThatThrownBy(() -> readinessService.createFinding(req, "ADMIN"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("already exists");
    }

    @Test
    @DisplayName("Should throw NoSuchElementException when remediating non-existent finding")
    void shouldThrowWhenRemediatingNonExistentFinding() {
        when(findingRepository.findById(999L)).thenReturn(Optional.empty());

        RemediateFindingRequest req = RemediateFindingRequest.builder()
                .remediationNotes("Notes")
                .build();

        assertThatThrownBy(() -> readinessService.remediateFinding(999L, req, "ADMIN"))
                .isInstanceOf(NoSuchElementException.class)
                .hasMessageContaining("Finding not found with id: 999");
    }
}

