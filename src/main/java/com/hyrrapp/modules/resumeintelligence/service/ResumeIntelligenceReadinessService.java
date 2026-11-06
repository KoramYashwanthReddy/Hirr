package com.hyrrapp.modules.resumeintelligence.service;

import com.hyrrapp.modules.resumeintelligence.dto.ArchitectureDiagnosticDto;
import com.hyrrapp.modules.resumeintelligence.dto.ComponentInventoryItemDto;
import com.hyrrapp.modules.resumeintelligence.dto.IntegrationRiskDto;
import com.hyrrapp.modules.resumeintelligence.dto.ModuleDependencyStatusDto;
import com.hyrrapp.modules.resumeintelligence.dto.ReadinessVerificationResultDto;
import com.hyrrapp.modules.resumeintelligence.dto.ResumeIntelligenceReadinessSummaryDto;

import java.util.List;

/**
 * Service providing authoritative architecture audit, existing-system integration readiness,
 * component inventory, and module dependency tracking for HirrApp's 25-module Resume Intelligence system.
 */
public interface ResumeIntelligenceReadinessService {

    /**
     * Retrieve aggregate architecture readiness summary.
     */
    ResumeIntelligenceReadinessSummaryDto getReadinessSummary();

    /**
     * Retrieve inventory of verified existing components, gaps, and integration targets.
     */
    List<ComponentInventoryItemDto> getComponentInventory();

    /**
     * Retrieve the 25-module dependency map with implementation and readiness states.
     */
    List<ModuleDependencyStatusDto> getModuleDependencyStatus();

    /**
     * Retrieve prioritized integration risks and missing prerequisites.
     */
    List<IntegrationRiskDto> getIntegrationRisks();

    /**
     * Retrieve safe operational diagnostics for authorized administrators.
     */
    ArchitectureDiagnosticDto getDiagnostics();

    /**
     * Run an on-demand architecture readiness verification sweep.
     */
    ReadinessVerificationResultDto verifyArchitectureReadiness();
}

