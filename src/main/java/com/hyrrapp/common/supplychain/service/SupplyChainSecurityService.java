package com.hyrrapp.common.supplychain.service;

import com.hyrrapp.common.supplychain.dto.*;
import com.hyrrapp.modules.auth.security.UserPrincipal;

import java.util.List;

public interface SupplyChainSecurityService {

    SupplyChainCatalogDto getCatalog();

    SupplyChainSummaryDto getSummary();

    List<DependencyItemDto> getDependencies(String ecosystem, String scope);

    List<VulnerabilityFindingDto> getVulnerabilities(String severity, String status);

    VulnerabilityFindingDto triageVulnerability(TriageVulnerabilityRequest request, UserPrincipal actor, String ipAddress);

    VulnerabilityFindingDto registerException(CreateExceptionRequest request, UserPrincipal actor, String ipAddress);

    SbomSummaryDto getSbomSummary();

    AutomatedScanResultDto runAutomatedScan(UserPrincipal actor, String ipAddress);

    List<SupplyChainAuditDto> getAuditLedger();

    void recordSupplyChainAudit(String componentPurl, String action, String actorUsername, String actorRole, String ipAddress, String outcome, String details);
}

