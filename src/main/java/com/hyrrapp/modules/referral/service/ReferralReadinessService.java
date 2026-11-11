package com.hyrrapp.modules.referral.service;

import com.hyrrapp.modules.referral.dto.*;
import com.hyrrapp.modules.referral.model.ReferralFindingSeverity;
import com.hyrrapp.modules.referral.model.ReferralFindingStatus;

import java.util.List;

public interface ReferralReadinessService {

    ReferralReadinessSummaryDto getReadinessSummary();

    List<ReferralIntegrationComponentDto> getComponentInventory();

    ReferralIntegrationComponentDto getComponentById(String id);

    List<ReferralModuleRoadmapDto> getModuleRoadmap();

    List<ReferralIntegrationRiskDto> getIntegrationRisks();

    ReferralArchitectureDiagnosticDto getDiagnostics();

    ReferralReadinessVerificationResultDto verifyArchitectureReadiness();

    List<ReferralAuditFindingDto> getFindings(ReferralFindingStatus status, ReferralFindingSeverity severity);

    ReferralAuditFindingDto getFindingById(Long id);

    ReferralAuditFindingDto createFinding(CreateReferralFindingRequest request, String actorUsername);

    ReferralAuditFindingDto updateFinding(Long id, UpdateReferralFindingRequest request, String actorUsername);

    ReferralAuditFindingDto remediateFinding(Long id, RemediateFindingRequest request, String actorUsername);

    ReferralAuditFindingDto verifyFinding(Long id, VerifyFindingRequest request, String actorUsername);
}

