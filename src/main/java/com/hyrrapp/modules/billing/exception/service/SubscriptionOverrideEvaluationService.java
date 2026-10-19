package com.hyrrapp.modules.billing.exception.service;

import com.hyrrapp.modules.billing.exception.dto.EffectiveSubscriptionAccessDto;
import org.springframework.security.core.Authentication;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public interface SubscriptionOverrideEvaluationService {

    EffectiveSubscriptionAccessDto getEffectiveAccess(Long companyId, Long subscriptionId, Authentication auth);

    boolean isFeatureGrantedByException(Long companyId, String featureCode);

    Integer getEffectiveSeatLimit(Long companyId, Integer standardSeatLimit);

    BigDecimal getEffectiveQuotaLimit(Long companyId, String metricKey, BigDecimal standardQuotaLimit);

    LocalDateTime getEffectiveGracePeriodEndDate(Long companyId, Long subscriptionId, LocalDateTime standardGracePeriodEndDate);

    boolean isSuspensionExempt(Long companyId, Long subscriptionId);
}
