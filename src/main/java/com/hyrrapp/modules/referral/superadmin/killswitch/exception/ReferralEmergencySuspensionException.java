package com.hyrrapp.modules.referral.superadmin.killswitch.exception;

import com.hyrrapp.modules.referral.exception.ReferralDomainException;
import com.hyrrapp.modules.referral.superadmin.killswitch.model.EmergencyControlScope;
import com.hyrrapp.modules.referral.superadmin.killswitch.model.ReferralEmergencyControlType;
import lombok.Getter;

/**
 * Thrown when an attempted referral or credit operation is intercepted by an active emergency kill switch.
 */
@Getter
public class ReferralEmergencySuspensionException extends ReferralDomainException {

    private final ReferralEmergencyControlType controlType;
    private final EmergencyControlScope scope;
    private final Long targetCampaignId;
    private final String incidentReference;
    private final String suspensionReason;

    public ReferralEmergencySuspensionException(
            ReferralEmergencyControlType controlType,
            EmergencyControlScope scope,
            Long targetCampaignId,
            String incidentReference,
            String suspensionReason
    ) {
        super(
                "REFERRAL_OPERATION_SUSPENDED",
                String.format(
                        "Operation [%s] is temporarily suspended due to an active emergency governance control (%s%s). Reason: %s",
                        controlType.getDisplayName(),
                        incidentReference != null ? incidentReference : "ACTIVE_CIRCUIT_BREAKER",
                        targetCampaignId != null ? " [Campaign #" + targetCampaignId + "]" : "",
                        suspensionReason != null ? suspensionReason : "Emergency operational restriction in effect"
                )
        );
        this.controlType = controlType;
        this.scope = scope;
        this.targetCampaignId = targetCampaignId;
        this.incidentReference = incidentReference;
        this.suspensionReason = suspensionReason;
    }
}

