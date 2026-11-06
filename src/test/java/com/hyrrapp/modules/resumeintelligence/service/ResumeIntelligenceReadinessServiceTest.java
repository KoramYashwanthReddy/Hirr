package com.hyrrapp.modules.resumeintelligence.service;

import com.hyrrapp.modules.candidate.service.CandidateResumeService;
import com.hyrrapp.modules.recommendation.service.CandidateJobMatchingService;
import com.hyrrapp.modules.resumeintelligence.dto.ArchitectureDiagnosticDto;
import com.hyrrapp.modules.resumeintelligence.dto.ComponentInventoryItemDto;
import com.hyrrapp.modules.resumeintelligence.dto.IntegrationRiskDto;
import com.hyrrapp.modules.resumeintelligence.dto.ModuleDependencyStatusDto;
import com.hyrrapp.modules.resumeintelligence.dto.ReadinessVerificationResultDto;
import com.hyrrapp.modules.resumeintelligence.dto.ResumeIntelligenceReadinessSummaryDto;
import com.hyrrapp.modules.resumeintelligence.model.ComponentStatus;
import com.hyrrapp.modules.resumeintelligence.model.ModuleImplementationStatus;
import com.hyrrapp.modules.resumeintelligence.model.ModuleReadinessStatus;
import com.hyrrapp.modules.resumeintelligence.service.impl.ResumeIntelligenceReadinessServiceImpl;
import com.hyrrapp.modules.search.suggestion.CanonicalSkillDictionary;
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
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ResumeIntelligenceReadinessServiceTest {

    @Mock
    private ApplicationContext applicationContext;

    @Mock
    private Environment environment;

    @Mock
    private ObjectProvider<DataSource> dataSourceProvider;

    @Mock
    private ObjectProvider<CandidateResumeService> candidateResumeServiceProvider;

    @Mock
    private ObjectProvider<CanonicalSkillDictionary> canonicalSkillDictionaryProvider;

    @Mock
    private ObjectProvider<CandidateJobMatchingService> candidateJobMatchingServiceProvider;

    private ResumeIntelligenceReadinessServiceImpl readinessService;

    @BeforeEach
    void setUp() {
        lenient().when(environment.getActiveProfiles()).thenReturn(new String[]{"test"});

        readinessService = new ResumeIntelligenceReadinessServiceImpl(
                applicationContext,
                environment,
                dataSourceProvider,
                candidateResumeServiceProvider,
                canonicalSkillDictionaryProvider,
                candidateJobMatchingServiceProvider
        );
    }

    @Test
    @DisplayName("Should aggregate architecture readiness summary correctly")
    void shouldAggregateReadinessSummary() {
        CandidateResumeService resumeService = mock(CandidateResumeService.class);
        when(candidateResumeServiceProvider.getIfAvailable()).thenReturn(resumeService);

        CanonicalSkillDictionary skillDict = mock(CanonicalSkillDictionary.class);
        when(canonicalSkillDictionaryProvider.getIfAvailable()).thenReturn(skillDict);

        ResumeIntelligenceReadinessSummaryDto summary = readinessService.getReadinessSummary();

        assertThat(summary).isNotNull();
        assertThat(summary.getTotalModules()).isEqualTo(25);
        assertThat(summary.getCompletedModules()).isEqualTo(1); // Module 01 completed
        assertThat(summary.getTotalComponents()).isGreaterThan(0);
        assertThat(summary.getVerifiedExistingCount()).isGreaterThanOrEqualTo(2);
        assertThat(summary.getTotalRisks()).isGreaterThan(0);
        assertThat(summary.getCriticalRisks()).isGreaterThan(0); // Tika absence
        assertThat(summary.isDeterministicEngineConstrained()).isTrue();
        assertThat(summary.getActiveProfile()).isEqualTo("test");
    }

    @Test
    @DisplayName("Should retrieve full 25-module dependency roadmap with accurate boundaries")
    void shouldRetrieve25ModuleDependencyMap() {
        List<ModuleDependencyStatusDto> modules = readinessService.getModuleDependencyStatus();

        assertThat(modules).hasSize(25);

        // Module 01 checks
        ModuleDependencyStatusDto m01 = modules.get(0);
        assertThat(m01.getModuleNumber()).isEqualTo(1);
        assertThat(m01.getModuleName()).isEqualTo("Resume Intelligence Architecture & Existing-System Integration");
        assertThat(m01.getImplementationStatus()).isEqualTo(ModuleImplementationStatus.COMPLETED);
        assertThat(m01.getReadinessStatus()).isEqualTo(ModuleReadinessStatus.READY);
        assertThat(m01.getDependencies()).isEmpty();

        // Module 02 checks
        ModuleDependencyStatusDto m02 = modules.get(1);
        assertThat(m02.getModuleNumber()).isEqualTo(2);
        assertThat(m02.getModuleName()).isEqualTo("Secure Resume Document Ingestion & Validation");
        assertThat(m02.getImplementationStatus()).isEqualTo(ModuleImplementationStatus.NOT_STARTED);
        assertThat(m02.getReadinessStatus()).isEqualTo(ModuleReadinessStatus.READY);
        assertThat(m02.getDependencies()).containsExactly(1);

        // Module 03 checks
        ModuleDependencyStatusDto m03 = modules.get(2);
        assertThat(m03.getModuleNumber()).isEqualTo(3);
        assertThat(m03.getModuleName()).isEqualTo("Document Text Extraction & Normalization Engine");
        assertThat(m03.getReadinessStatus()).isEqualTo(ModuleReadinessStatus.BLOCKED_BY_DEPENDENCY);
        assertThat(m03.getBlockingPrerequisites()).isNotEmpty();

        // Module 25 checks
        ModuleDependencyStatusDto m25 = modules.get(24);
        assertThat(m25.getModuleNumber()).isEqualTo(25);
        assertThat(m25.getModuleName()).isEqualTo("Security, Privacy, Performance, Reliability & End-to-End Production Verification");
        assertThat(m25.getPhase()).isEqualTo(5);
    }

    @Test
    @DisplayName("Should classify component inventory with evidence and gaps")
    void shouldClassifyComponentInventory() {
        when(candidateResumeServiceProvider.getIfAvailable()).thenReturn(mock(CandidateResumeService.class));
        when(canonicalSkillDictionaryProvider.getIfAvailable()).thenReturn(mock(CanonicalSkillDictionary.class));
        when(candidateJobMatchingServiceProvider.getIfAvailable()).thenReturn(mock(CandidateJobMatchingService.class));
        when(applicationContext.containsBean("transactionalOutboxService")).thenReturn(true);
        when(applicationContext.containsBean("entitlementService")).thenReturn(true);

        List<ComponentInventoryItemDto> inventory = readinessService.getComponentInventory();

        assertThat(inventory).isNotEmpty();

        // Verify CAP-01 (CandidateResumeServiceImpl)
        ComponentInventoryItemDto cap01 = inventory.stream().filter(c -> c.getId().equals("CAP-01")).findFirst().orElseThrow();
        assertThat(cap01.getStatus()).isEqualTo(ComponentStatus.VERIFIED_EXISTING);
        assertThat(cap01.getVerificationEvidence()).contains("20/20 unit and security tests passing");

        // Verify CAP-02 (DocumentTextExtractor) is missing
        ComponentInventoryItemDto cap02 = inventory.stream().filter(c -> c.getId().equals("CAP-02")).findFirst().orElseThrow();
        assertThat(cap02.getStatus()).isEqualTo(ComponentStatus.MISSING);
        assertThat(cap02.getKnownLimitations()).contains("Apache Tika");

        // Verify CAP-04 (CanonicalSkillDictionary) is partially implemented
        ComponentInventoryItemDto cap04 = inventory.stream().filter(c -> c.getId().equals("CAP-04")).findFirst().orElseThrow();
        assertThat(cap04.getStatus()).isEqualTo(ComponentStatus.PARTIALLY_IMPLEMENTED);
    }

    @Test
    @DisplayName("Should detect integration risks and prioritize critical gaps")
    void shouldDetectIntegrationRisks() {
        List<IntegrationRiskDto> risks = readinessService.getIntegrationRisks();

        assertThat(risks).isNotEmpty();

        IntegrationRiskDto tikaRisk = risks.stream().filter(r -> r.getRiskId().equals("RSK-01")).findFirst().orElseThrow();
        assertThat(tikaRisk.getTitle()).contains("Absence of Document Text Extraction");
        assertThat(tikaRisk.getSeverity().name()).isEqualTo("CRITICAL");

        IntegrationRiskDto outboxRisk = risks.stream().filter(r -> r.getRiskId().equals("RSK-02")).findFirst().orElseThrow();
        assertThat(outboxRisk.getTitle()).contains("Disconnected Transactional Outbox");
        assertThat(outboxRisk.getSeverity().name()).isEqualTo("HIGH");
    }

    @Test
    @DisplayName("Should collect safe operational diagnostics without leaking credentials")
    void shouldCollectOperationalDiagnostics() throws Exception {
        DataSource ds = mock(DataSource.class);
        Connection conn = mock(Connection.class);
        Statement stmt = mock(Statement.class);

        when(dataSourceProvider.getIfAvailable()).thenReturn(ds);
        when(ds.getConnection()).thenReturn(conn);
        when(conn.createStatement()).thenReturn(stmt);
        when(stmt.execute(anyString())).thenReturn(true);

        CanonicalSkillDictionary skillDict = mock(CanonicalSkillDictionary.class);
        when(canonicalSkillDictionaryProvider.getIfAvailable()).thenReturn(skillDict);
        when(skillDict.findMatches(anyString(), anyInt())).thenReturn(List.of());

        ArchitectureDiagnosticDto diagnostics = readinessService.getDiagnostics();

        assertThat(diagnostics).isNotNull();
        assertThat(diagnostics.isDatabaseConnected()).isTrue();
        assertThat(diagnostics.getDatabasePingMs()).isGreaterThanOrEqualTo(0);
        assertThat(diagnostics.getJvmVersion()).isNotEmpty();
        assertThat(diagnostics.isTikaLibrariesPresent()).isFalse(); // Not in pom
        assertThat(diagnostics.getSecurityPosture()).contains("Zero External AI");
    }

    @Test
    @DisplayName("Should execute on-demand verification sweep and produce timestamped snapshot")
    void shouldExecuteVerificationSweep() {
        ReadinessVerificationResultDto result = readinessService.verifyArchitectureReadiness();

        assertThat(result).isNotNull();
        assertThat(result.getVerificationId()).startsWith("VERIF-");
        assertThat(result.getTimestamp()).isNotNull();
        assertThat(result.getSummary()).isNotNull();
        assertThat(result.getComponents()).isNotEmpty();
        assertThat(result.getModules()).hasSize(25);
        assertThat(result.getRisks()).isNotEmpty();
        assertThat(result.getDiagnostics()).isNotNull();
    }
}

