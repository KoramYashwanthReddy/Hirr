package com.hyrrapp.modules.billing.capability;

import com.hyrrapp.modules.billing.capability.dto.*;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;

public interface PlanCapabilityService {

    List<PlanCapabilityDto> getCapabilitiesForPlanVersion(Long planVersionId);

    List<PlanCapabilityDto> getCapabilitiesForPlan(Long planId);

    PlanCapabilityDto upsertPlanCapability(Long planVersionId, UpsertPlanCapabilityRequest request, String actorEmail);

    void deletePlanCapability(Long planVersionId, String featureCode, String actorEmail);

    List<PlanCapabilityDto> cloneCapabilities(Long sourceVersionId, Long targetVersionId, String actorEmail);

    List<FeatureDependencyDto> getAllDependencies();

    List<FeatureDependencyDto> getDependenciesForFeature(String featureCode);

    FeatureDependencyDto addDependency(CreateFeatureDependencyRequest request, String actorEmail);

    void removeDependency(Long dependencyId, String actorEmail);

    void emergencyDisableFeature(EmergencyDisableFeatureRequest request, String actorEmail);

    List<BillingFeatureAuditEventEntity> getAuditHistory(String featureKey);

    Page<BillingFeatureAuditEventEntity> getAuditHistoryPaged(String featureKey, Pageable pageable);
}
