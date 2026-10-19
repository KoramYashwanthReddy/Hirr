package com.hyrrapp.modules.billing.capability;

import com.hyrrapp.modules.billing.capability.dto.CompositeFeatureDecisionDto;
import com.hyrrapp.modules.billing.capability.dto.CompositeFeatureEvaluationRequest;
import org.springframework.security.core.Authentication;

public interface UnifiedFeatureAccessService {

    CompositeFeatureDecisionDto evaluateAccess(
            String featureKey,
            Long userId,
            Long companyId,
            Long billingAccountId,
            Long currentUsage,
            Authentication auth
    );

    CompositeFeatureDecisionDto evaluateAccess(CompositeFeatureEvaluationRequest request, Authentication auth);

    void enforceAccess(
            String featureKey,
            Long userId,
            Long companyId,
            Long billingAccountId,
            Long currentUsage,
            Authentication auth
    );
}
