package com.hyrrapp.modules.billing.matrix;

import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.company.entity.CompanyRole;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Structured 4-tier evaluation result for an identity requesting a feature:
 * 1. Identity authentication & status
 * 2. Role permission (RBAC)
 * 3. Resource authorization (ownership & tenant isolation)
 * 4. Subscription entitlement & usage quota
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FeatureAccessEvaluationDto {

    private String featureCode;
    private String identity;
    private Long userId;
    private Role globalRole;
    private CompanyRole companyRole;
    private Long companyId;

    // 4-Tier evaluation results
    private boolean identityAuthenticated;
    private boolean identityEnabled;
    private boolean rolePermissionGranted;
    private boolean resourceAuthorizationGranted;
    private boolean subscriptionEntitlementGranted;
    private boolean usageLimitCompliant;

    // Final decision
    private boolean overallAllowed;
    private String denialReason;
    private String errorCode; // e.g. "ACCESS_DENIED", "SUBSCRIPTION_ENTITLEMENT_REQUIRED", "USAGE_LIMIT_EXCEEDED"
    private String upgradeUrl;
}
