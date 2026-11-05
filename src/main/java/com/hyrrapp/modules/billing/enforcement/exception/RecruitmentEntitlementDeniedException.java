package com.hyrrapp.modules.billing.enforcement.exception;

import lombok.Getter;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

@Getter
@ResponseStatus(HttpStatus.FORBIDDEN)
public class RecruitmentEntitlementDeniedException extends RuntimeException {

    private final Long tenantId;
    private final String featureKey;
    private final String reasonCode;

    public RecruitmentEntitlementDeniedException(Long tenantId, String featureKey, String reasonCode, String message) {
        super(message);
        this.tenantId = tenantId;
        this.featureKey = featureKey;
        this.reasonCode = reasonCode;
    }
}

