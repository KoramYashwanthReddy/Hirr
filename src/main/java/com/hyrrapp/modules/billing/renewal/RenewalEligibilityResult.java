package com.hyrrapp.modules.billing.renewal;

import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RenewalEligibilityResult {
    private boolean eligible;
    private String reason;
    private EligibilityAction action;
    private Long effectivePlanId;
    private Long effectivePlanVersionId;
    private boolean scheduledPlanChange;

    public enum EligibilityAction {
        RENEW,
        EXPIRE_CANCELLED,
        EXPIRE_NON_RENEWING,
        IN_GRACE_PERIOD,
        SKIP_NOT_DUE,
        SKIP_UNRESOLVED_RENEWAL,
        INELIGIBLE
    }
}
