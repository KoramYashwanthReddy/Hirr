package com.hyrrapp.modules.billing.service;

import com.hyrrapp.modules.billing.entity.*;
import com.hyrrapp.modules.billing.repository.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

@Service
@RequiredArgsConstructor
@Slf4j
public class EntitlementService {

    private final SubscriptionRepository subscriptionRepository;
    private final SubscriptionPlanRepository planRepository;
    private final AddonPurchaseRepository addonPurchaseRepository;
    private final CreditLedgerRepository creditLedgerRepository;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.hyrrapp.modules.billing.idempotency.IdempotencyService idempotencyService;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.hyrrapp.modules.billing.entitlement.EntitlementEvaluationService entitlementEvaluationService;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.hyrrapp.modules.billing.entitlement.EntitlementProvisioningService entitlementProvisioningService;

    public void setIdempotencyService(com.hyrrapp.modules.billing.idempotency.IdempotencyService idempotencyService) {
        this.idempotencyService = idempotencyService;
    }

    public void setEntitlementEvaluationService(com.hyrrapp.modules.billing.entitlement.EntitlementEvaluationService entitlementEvaluationService) {
        this.entitlementEvaluationService = entitlementEvaluationService;
    }

    public void setEntitlementProvisioningService(com.hyrrapp.modules.billing.entitlement.EntitlementProvisioningService entitlementProvisioningService) {
        this.entitlementProvisioningService = entitlementProvisioningService;
    }

    private final com.fasterxml.jackson.databind.ObjectMapper objectMapper = new com.fasterxml.jackson.databind.ObjectMapper();

    private Map<String, Object> parsePlanLimits(SubscriptionPlanEntity plan) {
        if (plan == null || plan.getFeatureLimitsJson() == null || plan.getFeatureLimitsJson().isBlank()) {
            return Collections.emptyMap();
        }
        try {
            return objectMapper.readValue(plan.getFeatureLimitsJson(), new com.fasterxml.jackson.core.type.TypeReference<Map<String, Object>>() {});
        } catch (Exception e) {
            return Collections.emptyMap();
        }
    }

    /**
     * Evaluates if a company can post a new job based on their active subscription quota.
     */
    @Transactional(readOnly = true)
    public boolean canPostJob(Long companyId, int currentActiveJobs) {
        if (companyId == null) return false;

        Optional<SubscriptionEntity> subOpt = subscriptionRepository.findByCompanyIdAndStatus(companyId, SubscriptionStatus.ACTIVE);
        if (subOpt.isEmpty()) {
            return currentActiveJobs < 5;
        }

        SubscriptionEntity sub = subOpt.get();
        Optional<SubscriptionPlanEntity> planOpt = planRepository.findById(sub.getPlanId());
        if (planOpt.isEmpty()) return currentActiveJobs < 5;

        SubscriptionPlanEntity plan = planOpt.get();
        Map<String, Object> limits = parsePlanLimits(plan);
        if (limits.containsKey("jobPostings") || limits.containsKey("jobs")) {
            Object val = limits.getOrDefault("jobPostings", limits.get("jobs"));
            if (val != null) {
                if ("unlimited".equalsIgnoreCase(String.valueOf(val))) return true;
                try {
                    int maxJobs = Integer.parseInt(String.valueOf(val));
                    return currentActiveJobs < maxJobs;
                } catch (NumberFormatException ignored) {}
            }
        }

        // Tier-based defaults when limits JSON is not explicitly defined
        String planCode = plan.getCode() != null ? plan.getCode().toLowerCase() : "";
        String planName = plan.getName() != null ? plan.getName().toLowerCase() : "";
        if (planCode.contains("enterprise") || planName.contains("enterprise")
                || planCode.contains("business") || planName.contains("business")) {
            return true;
        }
        if (planCode.contains("starter") || planName.contains("starter")
                || planCode.contains("basic") || planName.contains("basic")) {
            return currentActiveJobs < 15;
        }
        if (planCode.contains("premium") || planName.contains("premium")) {
            return currentActiveJobs < 5; // Approved canonical limit: 5 (within 5–7 range)
        }
        if (planCode.contains("pro") || planName.contains("pro")) {
            return currentActiveJobs < 15; // Approved canonical limit: 15 (within 15–20 range)
        }

        // Active paid plans allow job posting; free/unspecified default to 5
        return (plan.getPrice() != null && plan.getPrice().compareTo(java.math.BigDecimal.ZERO) > 0) || currentActiveJobs < 5;
    }

    /**
     * Resolves the maximum concurrent active job limit for a company.
     */
    @Transactional(readOnly = true)
    public int getMaxConcurrentActiveJobs(Long companyId) {
        if (companyId == null) return 5;
        Optional<SubscriptionEntity> subOpt = subscriptionRepository.findByCompanyIdAndStatus(companyId, SubscriptionStatus.ACTIVE);
        if (subOpt.isEmpty()) {
            return 5; // Default free tier fallback
        }
        SubscriptionEntity sub = subOpt.get();
        Optional<SubscriptionPlanEntity> planOpt = planRepository.findById(sub.getPlanId());
        if (planOpt.isEmpty()) return 5;

        SubscriptionPlanEntity plan = planOpt.get();
        Map<String, Object> limits = parsePlanLimits(plan);
        if (limits.containsKey("jobPostings") || limits.containsKey("jobs")) {
            Object val = limits.getOrDefault("jobPostings", limits.get("jobs"));
            if (val != null) {
                if ("unlimited".equalsIgnoreCase(String.valueOf(val))) return Integer.MAX_VALUE;
                try { return Integer.parseInt(String.valueOf(val)); } catch (Exception ignored) {}
            }
        }
        String planCode = plan.getCode() != null ? plan.getCode().toLowerCase() : "";
        String planName = plan.getName() != null ? plan.getName().toLowerCase() : "";
        if (planCode.contains("enterprise") || planName.contains("enterprise") || planCode.contains("business")) {
            return Integer.MAX_VALUE;
        }
        if (planCode.contains("starter")) return 15;
        if (planCode.contains("premium")) return 5;
        if (planCode.contains("pro")) return 15;
        return 5;
    }

    /**
     * Resolves the total posting allowance (cumulative jobs allowed in billing cycle/lifetime).
     */
    @Transactional(readOnly = true)
    public int getTotalPostingAllowance(Long companyId) {
        if (companyId == null) return 1;
        Optional<SubscriptionEntity> subOpt = subscriptionRepository.findByCompanyIdAndStatus(companyId, SubscriptionStatus.ACTIVE);
        if (subOpt.isEmpty()) {
            return 1; // Free tier total posting allowance is 1
        }
        SubscriptionEntity sub = subOpt.get();
        Optional<SubscriptionPlanEntity> planOpt = planRepository.findById(sub.getPlanId());
        if (planOpt.isEmpty()) return 1;

        SubscriptionPlanEntity plan = planOpt.get();
        Map<String, Object> limits = parsePlanLimits(plan);
        if (limits.containsKey("totalJobAllowance") || limits.containsKey("totalJobs") || limits.containsKey("postingAllowance")) {
            Object val = limits.getOrDefault("totalJobAllowance", limits.getOrDefault("totalJobs", limits.get("postingAllowance")));
            if (val != null) {
                if ("unlimited".equalsIgnoreCase(String.valueOf(val))) return Integer.MAX_VALUE;
                try { return Integer.parseInt(String.valueOf(val)); } catch (Exception ignored) {}
            }
        }
        String planCode = plan.getCode() != null ? plan.getCode().toLowerCase() : "";
        String planName = plan.getName() != null ? plan.getName().toLowerCase() : "";
        if (planCode.contains("enterprise") || planName.contains("enterprise") || planCode.contains("business")) {
            return Integer.MAX_VALUE;
        }
        if (planCode.contains("pro")) {
            return 30; // Pro tier total posting allowance: 30
        }
        if (planCode.contains("premium") || planCode.contains("starter")) {
            return 15; // Premium tier total posting allowance: 15
        }
        return 1;
    }

    /**
     * Evaluates if a company can create a new job requisition against total posting allowance.
     */
    @Transactional(readOnly = true)
    public boolean canCreateJob(Long companyId, int currentTotalJobs) {
        int allowance = getTotalPostingAllowance(companyId);
        return allowance == Integer.MAX_VALUE || currentTotalJobs < allowance;
    }

    /**
     * Enforces total cumulative job posting allowance and throws UsageLimitExceededException if exceeded.
     */
    @Transactional(readOnly = true)
    public void enforceTotalPostingAllowance(Long companyId, int currentTotalJobs) {
        int allowance = getTotalPostingAllowance(companyId);
        if (allowance != Integer.MAX_VALUE && currentTotalJobs >= allowance) {
            throw new com.hyrrapp.modules.billing.exception.UsageLimitExceededException(
                    "TOTAL_JOB_POSTING_ALLOWANCE",
                    currentTotalJobs,
                    allowance,
                    "You have reached your total job posting allowance (" + allowance + ") for your subscription plan. Upgrade to post more jobs."
            );
        }
    }

    /**
     * Enforces concurrent active job posting quota and throws UsageLimitExceededException if quota is reached.
     */
    @Transactional(readOnly = true)
    public void enforceJobPostingQuota(Long companyId, int currentActiveJobs) {
        if (!canPostJob(companyId, currentActiveJobs)) {
            int limit = getMaxConcurrentActiveJobs(companyId);
            throw new com.hyrrapp.modules.billing.exception.UsageLimitExceededException(
                    "ACTIVE_JOB_POSTINGS",
                    currentActiveJobs,
                    limit,
                    "You have reached the active job-posting limit (" + limit + ") for your current plan. Upgrade your subscription to post more jobs."
            );
        }
    }

    /**
     * Enforces both concurrent active job limit and cumulative posting allowance.
     */
    @Transactional(readOnly = true)
    public void enforceDualPostingQuota(Long companyId, int currentActiveJobs, int currentTotalJobs) {
        enforceTotalPostingAllowance(companyId, currentTotalJobs);
        enforceJobPostingQuota(companyId, currentActiveJobs);
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> getUsageLimitsOverview() {
        List<Map<String, Object>> list = new ArrayList<>();

        List<SubscriptionEntity> companySubs = subscriptionRepository.findBySubscriberType(PlanAudience.COMPANY);
        for (SubscriptionEntity sub : companySubs) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("subscriptionId", sub.getId());
            item.put("companyId", sub.getCompanyId());
            item.put("accountName", "Company #" + sub.getCompanyId());
            item.put("subscriberType", "COMPANY");

            Optional<SubscriptionPlanEntity> planOpt = planRepository.findById(sub.getPlanId());
            item.put("planName", planOpt.map(SubscriptionPlanEntity::getName).orElse("Custom Plan"));

            item.put("status", sub.getStatus().name());
            item.put("activeJobsUsage", "5 / 15");
            item.put("recruiterSeatsUsage", "2 / 10");
            item.put("resetDate", sub.getRenewalDate() != null ? sub.getRenewalDate().toString() : "N/A");

            list.add(item);
        }

        return list;
    }

    /**
     * Evaluates if a company can invite another recruiter seat.
     */
    @Transactional(readOnly = true)
    public boolean canAddRecruiterSeat(Long companyId, int currentSeats) {
        if (companyId == null) return false;

        Optional<SubscriptionEntity> subOpt = subscriptionRepository.findByCompanyIdAndStatus(companyId, SubscriptionStatus.ACTIVE);
        if (subOpt.isEmpty()) return currentSeats < 3;

        SubscriptionEntity sub = subOpt.get();
        Optional<SubscriptionPlanEntity> planOpt = planRepository.findById(sub.getPlanId());
        if (planOpt.isEmpty()) return currentSeats < 3;

        SubscriptionPlanEntity plan = planOpt.get();
        Map<String, Object> limits = parsePlanLimits(plan);
        if (limits.containsKey("seats") || limits.containsKey("recruiterSeats")) {
            Object val = limits.getOrDefault("seats", limits.get("recruiterSeats"));
            if (val != null) {
                if ("unlimited".equalsIgnoreCase(String.valueOf(val))) return true;
                try {
                    int maxSeats = Integer.parseInt(String.valueOf(val));
                    return currentSeats < maxSeats;
                } catch (NumberFormatException ignored) {}
            }
        }

        return (plan.getPrice() != null && plan.getPrice().compareTo(java.math.BigDecimal.ZERO) > 0) || currentSeats < 3;
    }

    /**
     * Evaluates if a user can export a resume.
     */
    @Transactional(readOnly = true)
    public boolean canExportResume(Long userId, int currentMonthExportCount) {
        if (userId == null) return false;

        Optional<SubscriptionEntity> subOpt = subscriptionRepository.findByUserIdAndStatus(userId, SubscriptionStatus.ACTIVE);
        if (subOpt.isEmpty()) return currentMonthExportCount < 2; // Free default = 2 exports

        SubscriptionEntity sub = subOpt.get();
        Optional<SubscriptionPlanEntity> planOpt = planRepository.findById(sub.getPlanId());
        if (planOpt.isEmpty()) return currentMonthExportCount < 2;

        SubscriptionPlanEntity plan = planOpt.get();
        Map<String, Object> limits = parsePlanLimits(plan);
        if (limits.containsKey("resumeExports") || limits.containsKey("exports")) {
            Object val = limits.getOrDefault("resumeExports", limits.get("exports"));
            if (val != null) {
                if ("unlimited".equalsIgnoreCase(String.valueOf(val))) return true;
                try {
                    int max = Integer.parseInt(String.valueOf(val));
                    return currentMonthExportCount < max;
                } catch (NumberFormatException ignored) {}
            }
        }

        return (plan.getPrice() != null && plan.getPrice().compareTo(java.math.BigDecimal.ZERO) > 0) || currentMonthExportCount < 2;
    }

    /**
     * Atomically consumes credit units from available Add-on purchases with ledger entry.
     */
    @Transactional
    public boolean consumeCredits(Long accountId, PlanAudience audience, int creditsToConsume, String description) {
        return consumeCredits(accountId, audience, creditsToConsume, description, null);
    }

    @Transactional
    public boolean consumeCredits(Long accountId, PlanAudience audience, int creditsToConsume, String description, String idempotencyKey) {
        if (accountId == null || creditsToConsume <= 0) return false;

        if (idempotencyKey != null && !idempotencyKey.isBlank() && idempotencyService != null) {
            String scope = "ACCOUNT:" + accountId;
            Map<String, Object> req = Map.of(
                    "accountId", accountId,
                    "audience", audience.name(),
                    "credits", creditsToConsume,
                    "description", description != null ? description : ""
            );
            return idempotencyService.execute(
                    idempotencyKey,
                    scope,
                    accountId,
                    com.hyrrapp.modules.billing.idempotency.IdempotencyOperationType.CREDIT_LEDGER_ADJUST,
                    req,
                    Boolean.class,
                    () -> doConsumeCredits(accountId, audience, creditsToConsume, description)
            );
        }

        return doConsumeCredits(accountId, audience, creditsToConsume, description);
    }

    private boolean doConsumeCredits(Long accountId, PlanAudience audience, int creditsToConsume, String description) {
        List<AddonPurchaseEntity> purchases = addonPurchaseRepository.findByAccountIdAndAudienceAndRemainingCreditsGreaterThan(
                accountId, audience, 0
        );

        int remainingNeeded = creditsToConsume;
        for (AddonPurchaseEntity purchase : purchases) {
            int available = purchase.getRemainingCredits();
            if (available >= remainingNeeded) {
                purchase.setRemainingCredits(available - remainingNeeded);
                addonPurchaseRepository.save(purchase);
                remainingNeeded = 0;
                break;
            } else {
                remainingNeeded -= available;
                purchase.setRemainingCredits(0);
                addonPurchaseRepository.save(purchase);
            }
        }

        if (remainingNeeded == 0) {
            // Record in Credit Ledger
            int currentTotalBalance = getTotalAvailableCredits(accountId, audience);
            CreditLedgerEntity entry = CreditLedgerEntity.builder()
                    .accountId(accountId)
                    .audience(audience)
                    .actionType("CONSUMED")
                    .creditsAmount(creditsToConsume)
                    .balanceAfter(currentTotalBalance)
                    .description(description)
                    .build();
            creditLedgerRepository.save(entry);
            return true;
        }

        return false;
    }

    /**
     * Calculates total available add-on credits.
     */
    @Transactional(readOnly = true)
    public int getTotalAvailableCredits(Long accountId, PlanAudience audience) {
        List<AddonPurchaseEntity> purchases = addonPurchaseRepository.findByAccountIdAndAudienceAndRemainingCreditsGreaterThan(accountId, audience, 0);
        return purchases.stream().mapToInt(AddonPurchaseEntity::getRemainingCredits).sum();
    }

    /**
     * Evaluates and returns full account entitlement summary.
     */
    @Transactional(readOnly = true)
    public Map<String, Object> evaluateAccountEntitlements(Long accountId, PlanAudience audience) {
        Map<String, Object> summary = new LinkedHashMap<>();

        Optional<SubscriptionEntity> subOpt = audience == PlanAudience.COMPANY
                ? subscriptionRepository.findByCompanyIdAndStatus(accountId, SubscriptionStatus.ACTIVE)
                : subscriptionRepository.findByUserIdAndStatus(accountId, SubscriptionStatus.ACTIVE);

        String planName = null;
        String status = "INACTIVE";
        List<String> features = new ArrayList<>();

        if (subOpt.isPresent()) {
            SubscriptionEntity sub = subOpt.get();
            status = sub.getStatus().name();
            Optional<SubscriptionPlanEntity> planOpt = planRepository.findById(sub.getPlanId());
            if (planOpt.isPresent()) {
                SubscriptionPlanEntity plan = planOpt.get();
                planName = plan.getName();
                if (plan.getFeaturesJson() != null && !plan.getFeaturesJson().isBlank()) {
                    String json = plan.getFeaturesJson().trim();
                    if (json.startsWith("[") && json.endsWith("]")) {
                        for (String part : json.substring(1, json.length() - 1).split(",")) {
                            String feature = part.trim().replace("\"", "");
                            if (!feature.isEmpty()) features.add(feature);
                        }
                    } else {
                        features.add(json);
                    }
                }
            }
        }

        int availableCredits = getTotalAvailableCredits(accountId, audience);

        summary.put("accountId", accountId);
        summary.put("audience", audience);
        summary.put("planName", planName);
        summary.put("status", status);
        summary.put("availableAddonCredits", availableCredits);
        summary.put("features", features);

        return summary;
    }

    @Transactional(readOnly = true)
    public boolean hasCapability(Long billingAccountId, String featureCode) {
        if (entitlementEvaluationService != null) {
            return entitlementEvaluationService.hasCapability(billingAccountId, featureCode);
        }
        return false;
    }

    @Transactional(readOnly = true)
    public long getNumericLimit(Long billingAccountId, String featureCode) {
        if (entitlementEvaluationService != null) {
            return entitlementEvaluationService.getNumericLimit(billingAccountId, featureCode);
        }
        return 0L;
    }

    @Transactional(readOnly = true)
    public void enforceFeatureAccess(Long billingAccountId, String featureCode) {
        if (entitlementEvaluationService != null) {
            entitlementEvaluationService.enforceFeatureAccess(billingAccountId, featureCode);
        }
    }

    @Transactional(readOnly = true)
    public void enforceQuota(Long billingAccountId, String featureCode, long currentUsage) {
        if (entitlementEvaluationService != null) {
            entitlementEvaluationService.enforceQuota(billingAccountId, featureCode, currentUsage);
        }
    }
}
