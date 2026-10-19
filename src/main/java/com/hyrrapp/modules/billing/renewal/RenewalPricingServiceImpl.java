package com.hyrrapp.modules.billing.renewal;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.billing.entity.BillingInterval;
import com.hyrrapp.modules.billing.entity.PlanVersionEntity;
import com.hyrrapp.modules.billing.entity.SubscriptionEntity;
import com.hyrrapp.modules.billing.entity.SubscriptionPlanEntity;
import com.hyrrapp.modules.billing.repository.PlanVersionRepository;
import com.hyrrapp.modules.billing.repository.SubscriptionPlanRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

@Service
@RequiredArgsConstructor
@Slf4j
public class RenewalPricingServiceImpl implements RenewalPricingService {

    private final SubscriptionPlanRepository planRepository;
    private final PlanVersionRepository planVersionRepository;
    private final ObjectMapper objectMapper;

    @Override
    public RenewalPricingSnapshot calculateRenewalPrice(SubscriptionEntity subscription, Long targetPlanId, Long targetPlanVersionId) {
        Long planId = targetPlanId != null ? targetPlanId : subscription.getPlanId();
        Long versionId = targetPlanVersionId;
        if (versionId == null && (targetPlanId == null || targetPlanId.equals(subscription.getPlanId()))) {
            versionId = subscription.getPlanVersionId();
        }

        SubscriptionPlanEntity plan = planRepository.findById(planId).orElse(null);
        PlanVersionEntity version = versionId != null ? planVersionRepository.findById(versionId).orElse(null) : null;

        BigDecimal price;
        String planCode = plan != null ? plan.getCode() : "unknown";
        BillingInterval interval = subscription.getBillingInterval() != null ? subscription.getBillingInterval() : BillingInterval.MONTHLY;
        String currency = subscription.getCurrency() != null ? subscription.getCurrency() : (plan != null && plan.getCurrency() != null ? plan.getCurrency() : "INR");

        if (version != null && version.getPrice() != null && version.getPrice().compareTo(BigDecimal.ZERO) > 0) {
            price = version.getPrice();
        } else if (plan != null && plan.getPrice() != null && plan.getPrice().compareTo(BigDecimal.ZERO) > 0) {
            price = plan.getPrice();
        } else if (subscription.getCurrentPrice() != null && subscription.getCurrentPrice().compareTo(BigDecimal.ZERO) > 0) {
            price = subscription.getCurrentPrice();
        } else {
            price = new BigDecimal("2499.00");
        }

        BigDecimal discount = BigDecimal.ZERO;
        BigDecimal finalAmount = price.subtract(discount).max(BigDecimal.ZERO);

        Map<String, Object> snapshot = new LinkedHashMap<>();
        snapshot.put("planId", planId);
        snapshot.put("planVersionId", versionId);
        snapshot.put("planCode", planCode);
        snapshot.put("billingInterval", interval.name());
        snapshot.put("baseAmount", price);
        snapshot.put("discountAmount", discount);
        snapshot.put("finalAmount", finalAmount);
        snapshot.put("currency", currency);
        snapshot.put("calculatedAt", LocalDateTime.now().toString());

        String json;
        try {
            json = objectMapper.writeValueAsString(snapshot);
        } catch (Exception e) {
            json = "{\"finalAmount\":" + finalAmount + ",\"currency\":\"" + currency + "\"}";
        }

        return RenewalPricingSnapshot.builder()
                .planId(planId)
                .planVersionId(versionId)
                .planCode(planCode)
                .billingInterval(interval)
                .baseAmount(price)
                .discountAmount(discount)
                .finalAmount(finalAmount)
                .currency(currency)
                .pricingType("RECURRING_PLAN_RENEWAL")
                .snapshotJson(json)
                .calculatedAt(LocalDateTime.now())
                .build();
    }
}
