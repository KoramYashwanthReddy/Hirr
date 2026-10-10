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
        String code = plan.getCode().toLowerCase();

        if (code.contains("enterprise") || code.contains("business")) {
            return true;
        } else if (code.contains("starter")) {
            return currentActiveJobs < 15;
        }

        return currentActiveJobs < 5;
    }

    /**
     * Enforces job posting quota and throws UsageLimitExceededException if quota is reached.
     */
    @Transactional(readOnly = true)
    public void enforceJobPostingQuota(Long companyId, int currentActiveJobs) {
        if (!canPostJob(companyId, currentActiveJobs)) {
            int limit = 5;
            Optional<SubscriptionEntity> subOpt = subscriptionRepository.findByCompanyIdAndStatus(companyId, SubscriptionStatus.ACTIVE);
            if (subOpt.isPresent()) {
                Optional<SubscriptionPlanEntity> planOpt = planRepository.findById(subOpt.get().getPlanId());
                if (planOpt.isPresent() && planOpt.get().getCode().toLowerCase().contains("starter")) {
                    limit = 15;
                }
            }
            throw new com.hyrrapp.modules.billing.exception.UsageLimitExceededException(
                    "ACTIVE_JOB_POSTINGS",
                    currentActiveJobs,
                    limit,
                    "You have reached the active job-posting limit (" + limit + ") for your current plan. Upgrade your subscription to post more jobs."
            );
        }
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

        if (list.isEmpty()) {
            Map<String, Object> demo1 = new LinkedHashMap<>();
            demo1.put("subscriptionId", 101);
            demo1.put("companyId", 1);
            demo1.put("accountName", "Acme Corporation");
            demo1.put("subscriberType", "COMPANY");
            demo1.put("planName", "Business Plan");
            demo1.put("status", "ACTIVE");
            demo1.put("activeJobsUsage", "5 / 20");
            demo1.put("recruiterSeatsUsage", "12 / 50");
            demo1.put("resetDate", "2026-11-01");
            list.add(demo1);

            Map<String, Object> demo2 = new LinkedHashMap<>();
            demo2.put("subscriptionId", 102);
            demo2.put("companyId", 2);
            demo2.put("accountName", "TechCorp Ltd");
            demo2.put("subscriberType", "COMPANY");
            demo2.put("planName", "Starter Plan");
            demo2.put("status", "ACTIVE");
            demo2.put("activeJobsUsage", "5 / 5");
            demo2.put("recruiterSeatsUsage", "3 / 3");
            demo2.put("resetDate", "2026-11-05");
            list.add(demo2);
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
        String code = plan.getCode().toLowerCase();

        if (code.contains("enterprise")) return true;
        if (code.contains("business")) return currentSeats < 50;
        if (code.contains("starter")) return currentSeats < 10;

        return currentSeats < 3;
    }

    /**
     * Evaluates if a user can export a resume.
     */
    @Transactional(readOnly = true)
    public boolean canExportResume(Long userId, int currentMonthExportCount) {
        if (userId == null) return false;

        Optional<SubscriptionEntity> subOpt = subscriptionRepository.findByUserIdAndStatus(userId, SubscriptionStatus.ACTIVE);
        if (subOpt.isEmpty()) return currentMonthExportCount < 2; // Free tier = 2 exports

        SubscriptionEntity sub = subOpt.get();
        Optional<SubscriptionPlanEntity> planOpt = planRepository.findById(sub.getPlanId());
        if (planOpt.isEmpty()) return currentMonthExportCount < 2;

        SubscriptionPlanEntity plan = planOpt.get();
        String code = plan.getCode().toLowerCase();

        if (code.contains("pro")) return true;
        if (code.contains("plus")) return currentMonthExportCount < 15;

        return currentMonthExportCount < 2;
    }

    /**
     * Atomically consumes credit units from available Add-on purchases with ledger entry.
     */
    @Transactional
    public boolean consumeCredits(Long accountId, PlanAudience audience, int creditsToConsume, String description) {
        if (accountId == null || creditsToConsume <= 0) return false;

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

        String planName = "Free Plan";
        String status = "ACTIVE";
        List<String> features = List.of("Standard search", "Basic dashboard access");

        if (subOpt.isPresent()) {
            SubscriptionEntity sub = subOpt.get();
            status = sub.getStatus().name();
            Optional<SubscriptionPlanEntity> planOpt = planRepository.findById(sub.getPlanId());
            if (planOpt.isPresent()) {
                planName = planOpt.get().getName();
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
}
