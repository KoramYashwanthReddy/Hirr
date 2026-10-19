package com.hyrrapp.modules.billing.quota;

import com.hyrrapp.modules.billing.quota.dto.*;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.Authentication;

import java.util.List;
import java.util.Map;

public interface QuotaEvaluationService {

    QuotaEvaluationResult evaluateQuota(QuotaEvaluationRequest request, Authentication auth);

    QuotaReservationDto reserveQuota(QuotaReservationRequest request, Authentication auth);

    QuotaReservationDto commitReservation(String reservationKey, Long billingAccountId, String metricKey);

    QuotaReservationDto releaseReservation(String reservationKey, Long billingAccountId, String metricKey, String reason);

    AccountQuotaSummaryDto getAccountQuotaSummary(Long companyId, Authentication auth);

    QuotaStatusDto getMetricQuotaStatus(Long companyId, String metricKey, Authentication auth);

    List<QuotaStatusDto> getNearLimitWarnings(Long companyId, Authentication auth);

    QuotaPolicyDto upsertQuotaPolicy(CreateQuotaPolicyRequest request);

    Page<QuotaPolicyDto> listQuotaPolicies(Pageable pageable);

    Page<QuotaReservationDto> listReservations(Long billingAccountId, Pageable pageable);

    int cleanupExpiredReservations();

    Map<String, Object> getQuotaOperationalStats();
}
