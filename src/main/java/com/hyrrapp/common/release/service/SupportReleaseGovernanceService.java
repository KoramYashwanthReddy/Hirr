package com.hyrrapp.common.release.service;

import com.hyrrapp.common.release.dto.*;

import java.util.List;

public interface SupportReleaseGovernanceService {

    ReleaseCatalogDto getCatalog();

    ReleaseDashboardSummaryDto getDashboardSummary();

    List<ReleaseDefinitionDto> getAllReleases();

    ReleaseDefinitionDto getRelease(String releaseId);

    ReleaseDefinitionDto createRelease(CreateReleaseRequest request, String actor);

    ReleaseReadinessEvaluationDto evaluateReadiness(String releaseId);

    ReleaseDefinitionDto approveRelease(String releaseId, ApproveReleaseRequest request, String actor);

    DeploymentExecutionDto executeDeployment(String releaseId, TriggerDeploymentRequest request, String actor);

    List<DeploymentExecutionDto> getDeployments(String releaseId);

    RollbackEligibilityDto assessRollbackEligibility(String releaseId);

    ReleaseRollbackDto executeRollback(String releaseId, TriggerRollbackRequest request, String actor);

    List<ReleaseRollbackDto> getRollbacks(String releaseId);

    List<ReleaseAuditDto> getAuditEvents(String releaseId);

    List<ReleaseAuditDto> getAllAuditEvents();
}

