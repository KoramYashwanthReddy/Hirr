package com.hyrrapp.modules.billing.service;

import com.hyrrapp.modules.billing.dto.*;
import com.hyrrapp.modules.billing.entity.PlanVersionEntity;

import java.util.List;

/**
 * Authoritative Application Service for Subscription Plan Catalog and Versioning Management.
 */
public interface PlanCatalogService {

    PlanDefinitionDto createPlan(CreatePlanDraftRequest request, String actorEmail);

    PlanDefinitionDto getPlan(Long planId);

    PlanDefinitionDto getPlanByCode(String code);

    List<PlanDefinitionDto> getAllPlans(boolean includeAllVersions);

    PlanVersionDto createDraftVersion(Long planId, CreatePlanVersionRequest request, String actorEmail);

    PlanVersionDto cloneVersionAsDraft(Long sourceVersionId, String changeSummary, String actorEmail);

    PlanVersionDto updateDraftVersion(Long versionId, UpdatePlanVersionRequest request, String actorEmail);

    PlanVersionDto publishVersion(Long versionId, String actorEmail);

    PlanVersionDto retireVersion(Long versionId, String actorEmail);

    PlanVersionDto archiveVersion(Long versionId, String actorEmail);

    List<PlanVersionDto> getPlanVersions(Long planId);

    PlanVersionDto getPlanVersion(Long versionId);

    List<PlanDefinitionDto> getPublicCatalog(String audience);

    PlanVersionEntity resolveEffectiveVersionForSubscription(Long planId);
}
