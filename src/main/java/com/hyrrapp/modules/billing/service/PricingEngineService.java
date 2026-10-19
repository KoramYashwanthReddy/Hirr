package com.hyrrapp.modules.billing.service;

import com.hyrrapp.modules.billing.domain.model.PlanPriceSnapshot;
import com.hyrrapp.modules.billing.dto.PriceChangeRequest;
import com.hyrrapp.modules.billing.dto.PriceHistoryDto;
import com.hyrrapp.modules.billing.entity.BillingInterval;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Authoritative Application Service for Plan Pricing Resolution and Price History Tracking.
 */
public interface PricingEngineService {

    PlanPriceSnapshot resolvePrice(Long planId, LocalDateTime evaluationTime, String currency, BillingInterval interval);

    PlanPriceSnapshot resolvePriceForPlanCode(String planCode, LocalDateTime evaluationTime, String currency, BillingInterval interval);

    PriceHistoryDto recordPriceChange(Long planId, PriceChangeRequest request, String actorEmail);

    PriceHistoryDto cancelScheduledPriceChange(Long priceHistoryId, String cancelReason, String actorEmail);

    List<PriceHistoryDto> getPriceHistory(Long planId);

    List<PriceHistoryDto> getPriceHistoryByCode(String planCode);

    void activateScheduledPrices(LocalDateTime now);
}
