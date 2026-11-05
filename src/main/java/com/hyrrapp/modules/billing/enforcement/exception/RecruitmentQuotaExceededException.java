package com.hyrrapp.modules.billing.enforcement.exception;

import lombok.Getter;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

@Getter
@ResponseStatus(HttpStatus.TOO_MANY_REQUESTS)
public class RecruitmentQuotaExceededException extends RuntimeException {

    private final Long tenantId;
    private final String featureKey;
    private final Long quotaLimit;
    private final Long remainingUnits;
    private final Long requestedUnits;

    public RecruitmentQuotaExceededException(Long tenantId, String featureKey, Long quotaLimit, Long remainingUnits, Long requestedUnits, String message) {
        super(message);
        this.tenantId = tenantId;
        this.featureKey = featureKey;
        this.quotaLimit = quotaLimit;
        this.remainingUnits = remainingUnits;
        this.requestedUnits = requestedUnits;
    }
}

