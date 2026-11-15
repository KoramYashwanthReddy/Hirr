package com.hyrrapp.modules.support.billing.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.billing.dto.*;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface SupportPlanChangeRequestService {

    PlanChangePreviewResponse previewPlanChange(Long subscriptionId, Long targetPlanId, UserPrincipal principal);

    PlanChangeRequestResponse createPlanChangeRequest(CreateSupportPlanChangeRequest request, UserPrincipal principal);

    PlanChangeRequestResponse approvePlanChange(Long requestId, ApprovePlanChangeRequest request, UserPrincipal principal);

    PlanChangeRequestResponse rejectPlanChange(Long requestId, RejectPlanChangeRequest request, UserPrincipal principal);

    PlanChangeRequestResponse cancelPlanChange(Long requestId, CancelPlanChangeRequestDto request, UserPrincipal principal);

    PlanChangeRequestResponse applyPlanChange(Long requestId, UserPrincipal principal);

    PlanChangeRequestResponse getPlanChangeRequestById(Long requestId);

    Page<PlanChangeRequestResponse> searchPlanChangeRequests(
            String status,
            String changeType,
            Long subscriptionId,
            Long companyId,
            String query,
            Pageable pageable
    );
}
