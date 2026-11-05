package com.hyrrapp.modules.billing.security.abuse;

import com.hyrrapp.modules.billing.security.abuse.dto.BillingAbuseDtos.*;

import java.util.List;

public interface BillingRestrictionService {

    boolean isRestricted(String actorId, String clientIp, String tenantId, String scope);

    long getSecondsRemaining(String actorId, String clientIp, String tenantId, String scope);

    BillingRestrictionDto applyRestriction(CreateRestrictionRequest request, String operator);

    BillingRestrictionDto applyAutomatedRestriction(
            String restrictionType,
            String targetIdentifier,
            String scope,
            String reason,
            int durationMinutes,
            String severity
    );

    boolean releaseRestriction(String restrictionId, String operator, String reason);

    List<BillingRestrictionDto> getActiveRestrictions();

    void sweepExpiredRestrictions();
}

