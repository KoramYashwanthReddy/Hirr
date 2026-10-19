package com.hyrrapp.modules.billing.service;

import com.hyrrapp.modules.billing.dto.PlanVersionDto;
import com.hyrrapp.modules.billing.dto.publishing.*;

public interface ControlledPlanPublishingService {

    PlanPublishingOverviewDto getPublishingOverview();

    PlanValidationResultDto validateDraftVersion(Long versionId);

    PlanVersionDiffDto previewVersionDiff(Long draftVersionId);

    PlanVersionDto submitForApproval(Long versionId, String changeNotes, String actorEmail);

    PlanVersionDto approveVersion(Long versionId, PlanApprovalRequest request, String actorEmail);

    PlanVersionDto rejectVersion(Long versionId, String reason, String actorEmail);

    PlanVersionDto schedulePublication(Long versionId, SchedulePublicationRequest request, String actorEmail);

    PlanVersionDto cancelScheduledPublication(Long versionId, String reason, String actorEmail);

    PlanVersionDto publishImmediately(Long versionId, String actorEmail);

    PlanVersionDto deprecateVersion(Long versionId, String reason, String actorEmail);

    PlanVersionDto retireVersion(Long versionId, String reason, String actorEmail);

    PlanRetirementImpactDto previewPlanRetirementImpact(Long planId);

    BillingConfigurationDto getBillingConfiguration();

    BillingConfigurationDto updateBillingConfiguration(BillingConfigurationUpdateRequest request, String actorEmail);

    void executeDueScheduledPublications();
}
