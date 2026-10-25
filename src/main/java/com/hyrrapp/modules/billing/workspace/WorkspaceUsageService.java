package com.hyrrapp.modules.billing.workspace;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.billing.matrix.FeatureAccessEvaluationDto;
import com.hyrrapp.modules.billing.workspace.dto.ConsumeWorkspaceQuotaRequest;
import com.hyrrapp.modules.billing.workspace.dto.ConsumeWorkspaceQuotaResponse;
import com.hyrrapp.modules.billing.workspace.dto.WorkspaceFeatureQuotaDto;
import com.hyrrapp.modules.billing.workspace.dto.WorkspaceUsageSummaryDto;

public interface WorkspaceUsageService {

    /**
     * Retrieves the authoritative workspace usage and quota summary.
     * If companyId is specified, retrieves the company-scoped workspace quotas after membership verification.
     * If companyId is null, retrieves the authenticated candidate's personal workspace quotas.
     */
    WorkspaceUsageSummaryDto getWorkspaceUsageSummary(Long companyId, UserPrincipal principal);

    /**
     * Retrieves the specific feature quota and current consumption for caller / company.
     */
    WorkspaceFeatureQuotaDto getFeatureQuota(String featureCode, Long companyId, UserPrincipal principal);

    /**
     * Atomically consumes quota for a limited workspace feature.
     * Enforces concurrency safety, checks limit compliance, and supports idempotency.
     */
    ConsumeWorkspaceQuotaResponse consumeQuota(String featureCode, ConsumeWorkspaceQuotaRequest request, UserPrincipal principal);

    /**
     * Asserts that a company or candidate has sufficient quota to perform an action.
     * Throws UsageLimitExceededException if quota is exhausted.
     */
    void enforceFeatureQuota(String featureCode, Long companyId, UserPrincipal principal, long requiredQuantity);

    /**
     * Evaluates comprehensive 4-tier access for a workspace feature.
     */
    FeatureAccessEvaluationDto evaluateWorkspaceFeature(String featureCode, Long companyId, UserPrincipal principal);
}
