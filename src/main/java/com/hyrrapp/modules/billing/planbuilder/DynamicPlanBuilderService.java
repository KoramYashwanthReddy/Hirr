package com.hyrrapp.modules.billing.planbuilder;

import com.hyrrapp.modules.billing.entity.PlanAudience;
import com.hyrrapp.modules.billing.entity.PlanStatus;
import com.hyrrapp.modules.billing.planbuilder.dto.*;

import java.util.List;

public interface DynamicPlanBuilderService {

    List<PlanSummaryDto> getManageablePlans(PlanAudience audience);

    PlanConfigurationDto getPlanConfiguration(Long planId);

    PlanConfigurationReviewDto reviewConfigurationChanges(Long planId, SavePlanConfigurationRequest request);

    PlanConfigurationDto savePlanConfiguration(SavePlanConfigurationRequest request, String actor);

    PlanComparisonDto comparePlans(Long planIdA, Long planIdB);

    PlanSummaryDto createPlan(CreatePlanRequest request, String actor);

    PlanSummaryDto updatePlanStatus(Long planId, PlanStatus status, String actor);

    void deletePlanPermanently(Long planId, String actor);

    void deletePlanPermanently(String planIdOrCode, String actor);
}

