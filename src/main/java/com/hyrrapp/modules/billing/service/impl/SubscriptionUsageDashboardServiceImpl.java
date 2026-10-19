package com.hyrrapp.modules.billing.service.impl;

import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.billing.domain.exception.BillingAccountNotFoundException;
import com.hyrrapp.modules.billing.dto.AccountEntitlementsSummaryDto;
import com.hyrrapp.modules.billing.dto.SubscriptionEntitlementDto;
import com.hyrrapp.modules.billing.dto.dashboard.*;
import com.hyrrapp.modules.billing.dunning.PaymentRecoveryCaseEntity;
import com.hyrrapp.modules.billing.dunning.PaymentRecoveryService;
import com.hyrrapp.modules.billing.entity.*;
import com.hyrrapp.modules.billing.entitlement.EntitlementEvaluationService;
import com.hyrrapp.modules.billing.metering.UsageMeteringService;
import com.hyrrapp.modules.billing.metering.dto.UsageRecordDto;
import com.hyrrapp.modules.billing.quota.QuotaEvaluationService;
import com.hyrrapp.modules.billing.quota.dto.AccountQuotaSummaryDto;
import com.hyrrapp.modules.billing.quota.dto.QuotaStatusDto;
import com.hyrrapp.modules.billing.repository.BillingAccountRepository;
import com.hyrrapp.modules.billing.repository.SubscriptionPlanRepository;
import com.hyrrapp.modules.billing.repository.SubscriptionRepository;
import com.hyrrapp.modules.billing.seat.CompanySeatService;
import com.hyrrapp.modules.billing.seat.dto.CompanySeatInventoryDto;
import com.hyrrapp.modules.billing.security.BillingOwnershipGuard;
import com.hyrrapp.modules.billing.service.SubscriptionUsageDashboardService;
import com.hyrrapp.modules.billing.usage.OverageCalculationService;
import com.hyrrapp.modules.billing.usage.UsagePeriodSummaryService;
import com.hyrrapp.modules.billing.usage.UsageRolloverService;
import com.hyrrapp.modules.billing.usage.dto.CustomerUsagePeriodHistoryDto;
import com.hyrrapp.modules.billing.usage.dto.UsageOverageDto;
import com.hyrrapp.modules.billing.usage.dto.UsageRolloverDto;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class SubscriptionUsageDashboardServiceImpl implements SubscriptionUsageDashboardService {

    private final BillingOwnershipGuard billingOwnershipGuard;
    private final BillingAccountRepository billingAccountRepository;
    private final SubscriptionRepository subscriptionRepository;
    private final SubscriptionPlanRepository planRepository;

    @Autowired(required = false)
    private QuotaEvaluationService quotaEvaluationService;

    @Autowired(required = false)
    private EntitlementEvaluationService entitlementEvaluationService;

    @Autowired(required = false)
    private UsagePeriodSummaryService usagePeriodSummaryService;

    @Autowired(required = false)
    private UsageRolloverService usageRolloverService;

    @Autowired(required = false)
    private OverageCalculationService overageCalculationService;

    @Autowired(required = false)
    private CompanySeatService companySeatService;

    @Autowired(required = false)
    private PaymentRecoveryService paymentRecoveryService;

    @Autowired(required = false)
    private UsageMeteringService usageMeteringService;

    @Override
    @Transactional(readOnly = true)
    public UsageDashboardSummaryDto getDashboardSummary(Long companyId, Long billingAccountId, Authentication auth) {
        BillingAccountEntity account = resolveAuthorizedAccount(companyId, billingAccountId, auth);
        Long targetAccountId = account.getId();
        Long effectiveCompanyId = (account.getAccountType() == BillingAccountType.COMPANY) ? account.getCompanyId() : null;

        // 1. Subscription Information
        SubscriptionEntity subscription = resolveSubscription(account);
        DashboardSubscriptionDto subDto = buildSubscriptionDto(subscription);

        // 2. Quota & Consumption Status
        List<DashboardQuotaMetricDto> quotas = buildQuotas(effectiveCompanyId, auth, subscription);

        // 3. Feature Access Matrix
        List<DashboardFeatureAccessDto> features = buildFeatures(targetAccountId, effectiveCompanyId, auth, subscription, quotas);

        // 4. Company Seats (if applicable)
        CompanySeatInventoryDto seats = null;
        if (effectiveCompanyId != null && companySeatService != null) {
            try {
                seats = companySeatService.getSeatInventory(effectiveCompanyId, auth);
            } catch (Exception ex) {
                log.warn("Failed to retrieve company seat inventory for company {}: {}", effectiveCompanyId, ex.getMessage());
            }
        }

        // 5. Rollovers & Overages
        List<UsageRolloverDto> rollovers = Collections.emptyList();
        if (usageRolloverService != null) {
            try {
                rollovers = usageRolloverService.getActiveRolloversForAccount(targetAccountId);
            } catch (Exception ex) {
                log.warn("Failed to retrieve rollovers for account {}: {}", targetAccountId, ex.getMessage());
            }
        }

        List<UsageOverageDto> overages = Collections.emptyList();
        if (overageCalculationService != null) {
            try {
                Page<UsageOverageDto> page = overageCalculationService.getOveragesForAccount(targetAccountId, PageRequest.of(0, 10));
                if (page != null) {
                    overages = page.getContent();
                }
            } catch (Exception ex) {
                log.warn("Failed to retrieve overages for account {}: {}", targetAccountId, ex.getMessage());
            }
        }

        // 6. Actionable Alerts & Warnings
        List<DashboardUsageAlertDto> alerts = buildAlerts(subDto, quotas, seats);

        return UsageDashboardSummaryDto.builder()
                .billingAccountId(targetAccountId)
                .companyId(effectiveCompanyId)
                .companyName(account.getBillingName())
                .accountType(account.getAccountType() != null ? account.getAccountType().name() : "INDIVIDUAL")
                .subscription(subDto)
                .quotas(quotas)
                .features(features)
                .seats(seats)
                .rollovers(rollovers)
                .overages(overages)
                .alerts(alerts)
                .dataFreshnessTimestamp(LocalDateTime.now())
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public UsageTrendsDto getUsageTrends(Long companyId, Long billingAccountId, String range, Authentication auth) {
        BillingAccountEntity account = resolveAuthorizedAccount(companyId, billingAccountId, auth);
        Long targetAccountId = account.getId();
        Long effectiveCompanyId = (account.getAccountType() == BillingAccountType.COMPANY) ? account.getCompanyId() : null;

        String safeRange = (range != null && !range.isBlank()) ? range.trim().toLowerCase() : "30d";
        int days = switch (safeRange) {
            case "current_period", "7d" -> 7;
            case "90d" -> 90;
            default -> 30;
        };

        LocalDate today = LocalDate.now();
        List<String> labels = new ArrayList<>();
        DateTimeFormatter dtf = DateTimeFormatter.ofPattern("yyyy-MM-dd");
        for (int i = days - 1; i >= 0; i--) {
            labels.add(today.minusDays(i).format(dtf));
        }

        List<String> primaryMetrics = List.of("job_postings", "candidate_searches", "api_calls", "resume_parsing");
        Map<String, List<BigDecimal>> series = new LinkedHashMap<>();
        List<UsageTrendPointDto> points = new ArrayList<>();

        for (String metric : primaryMetrics) {
            List<BigDecimal> dataPoints = new ArrayList<>();
            for (String dateStr : labels) {
                dataPoints.add(BigDecimal.ZERO);
            }
            series.put(metric, dataPoints);
        }

        // Populate from recorded historical usage if metering service is available
        if (usageMeteringService != null) {
            try {
                for (String metric : primaryMetrics) {
                    Page<UsageRecordDto> page = usageMeteringService.getHistoricalUsage(targetAccountId, metric, PageRequest.of(0, 100));
                    if (page != null && page.hasContent()) {
                        List<BigDecimal> dataList = series.get(metric);
                        for (UsageRecordDto record : page.getContent()) {
                            LocalDateTime ts = record.getEventTimestamp() != null ? record.getEventTimestamp() : record.getCreatedAt();
                            if (ts != null) {
                                String recordDate = ts.format(dtf);
                                int idx = labels.indexOf(recordDate);
                                if (idx != -1 && record.getQuantity() != null) {
                                    BigDecimal current = dataList.get(idx);
                                    dataList.set(idx, current.add(record.getQuantity()));
                                }
                            }
                        }
                    }
                }
            } catch (Exception ex) {
                log.warn("Historical trend retrieval failed for account {}: {}", targetAccountId, ex.getMessage());
            }
        }

        // Flatten points
        for (Map.Entry<String, List<BigDecimal>> entry : series.entrySet()) {
            String metric = entry.getKey();
            List<BigDecimal> values = entry.getValue();
            for (int i = 0; i < labels.size(); i++) {
                points.add(UsageTrendPointDto.builder()
                        .dateLabel(labels.get(i))
                        .metricKey(metric)
                        .quantity(values.get(i))
                        .build());
            }
        }

        return UsageTrendsDto.builder()
                .billingAccountId(targetAccountId)
                .companyId(effectiveCompanyId)
                .range(safeRange)
                .metricKeys(primaryMetrics)
                .labels(labels)
                .series(series)
                .points(points)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public List<DashboardFeatureAccessDto> getFeatureAccessList(Long companyId, Long billingAccountId, Authentication auth) {
        BillingAccountEntity account = resolveAuthorizedAccount(companyId, billingAccountId, auth);
        SubscriptionEntity subscription = resolveSubscription(account);
        List<DashboardQuotaMetricDto> quotas = buildQuotas(
                (account.getAccountType() == BillingAccountType.COMPANY) ? account.getCompanyId() : null, auth, subscription
        );
        return buildFeatures(account.getId(), account.getCompanyId(), auth, subscription, quotas);
    }

    // -------------------------------------------------------------------------
    // Private Helpers
    // -------------------------------------------------------------------------

    private BillingAccountEntity resolveAuthorizedAccount(Long companyId, Long billingAccountId, Authentication auth) {
        User actor = billingOwnershipGuard.resolvePrincipal(auth);

        if (billingAccountId != null) {
            return billingOwnershipGuard.assertCanAccessBillingAccount(auth, billingAccountId);
        }

        if (companyId != null) {
            billingOwnershipGuard.assertCompanyAccess(auth, companyId);
            return billingAccountRepository.findByCompanyIdAndAccountType(companyId, BillingAccountType.COMPANY)
                    .or(() -> billingAccountRepository.findByCompanyId(companyId))
                    .orElseThrow(() -> new BillingAccountNotFoundException("No billing account found for company " + companyId));
        }

        return billingAccountRepository.findByUserIdAndAccountType(actor.getId(), BillingAccountType.INDIVIDUAL)
                .orElseThrow(() -> new BillingAccountNotFoundException("No individual billing account found for user " + actor.getId()));
    }

    private SubscriptionEntity resolveSubscription(BillingAccountEntity account) {
        Optional<SubscriptionEntity> subOpt = subscriptionRepository.findActiveByBillingAccountId(account.getId());
        if (subOpt.isPresent()) {
            return subOpt.get();
        }

        List<SubscriptionEntity> subs = (account.getAccountType() == BillingAccountType.COMPANY && account.getCompanyId() != null)
                ? subscriptionRepository.findByCompanyId(account.getCompanyId())
                : (account.getUserId() != null ? subscriptionRepository.findByUserId(account.getUserId()) : Collections.emptyList());

        return subs.isEmpty() ? null : subs.getFirst();
    }

    private DashboardSubscriptionDto buildSubscriptionDto(SubscriptionEntity sub) {
        if (sub == null) {
            return DashboardSubscriptionDto.builder()
                    .planName("Free / Starter")
                    .planCode("FREE")
                    .status("NO_ACTIVE_SUBSCRIPTION")
                    .build();
        }

        String planName = "Custom Tier";
        String planCode = "TIER";
        String tier = "STANDARD";

        if (sub.getPlanId() != null) {
            Optional<SubscriptionPlanEntity> planOpt = planRepository.findById(sub.getPlanId());
            if (planOpt.isPresent()) {
                planName = planOpt.get().getName();
                planCode = planOpt.get().getCode();
                tier = (planOpt.get().getAudience() != null) ? planOpt.get().getAudience().name() : "STANDARD";
            }
        }

        boolean inGrace = (sub.getStatus() == SubscriptionStatus.IN_GRACE_PERIOD) ||
                (sub.getGracePeriodEndDate() != null && sub.getGracePeriodEndDate().isAfter(LocalDateTime.now()));

        boolean recoveryActive = false;
        Long recCaseId = null;
        String recCaseRef = null;

        if (paymentRecoveryService != null) {
            try {
                Optional<PaymentRecoveryCaseEntity> recCaseOpt = paymentRecoveryService.getActiveCaseForSubscription(sub.getId());
                if (recCaseOpt.isPresent()) {
                    recoveryActive = true;
                    recCaseId = recCaseOpt.get().getId();
                    recCaseRef = recCaseOpt.get().getRecoveryCaseRef();
                }
            } catch (Exception ex) {
                log.debug("Payment recovery lookup skipped: {}", ex.getMessage());
            }
        }

        LocalDateTime resetDate = sub.getNextBillingDate() != null ? sub.getNextBillingDate() : sub.getCurrentPeriodEnd();

        return DashboardSubscriptionDto.builder()
                .subscriptionId(sub.getId())
                .planName(planName)
                .planCode(planCode)
                .planTier(tier)
                .status(sub.getStatus() != null ? sub.getStatus().name() : "ACTIVE")
                .audience(sub.getSubscriberType() != null ? sub.getSubscriberType().name() : "COMPANY")
                .currentPeriodStart(sub.getCurrentPeriodStart())
                .currentPeriodEnd(sub.getCurrentPeriodEnd())
                .nextBillingDate(sub.getNextBillingDate())
                .nextResetDate(resetDate)
                .autoRenew(Boolean.TRUE.equals(sub.getAutoRenew()))
                .inGracePeriod(inGrace)
                .gracePeriodEndDate(sub.getGracePeriodEndDate())
                .isPaymentRecoveryActive(recoveryActive)
                .recoveryCaseId(recCaseId)
                .recoveryCaseRef(recCaseRef)
                .build();
    }

    private List<DashboardQuotaMetricDto> buildQuotas(Long companyId, Authentication auth, SubscriptionEntity subscription) {
        List<DashboardQuotaMetricDto> result = new ArrayList<>();

        if (quotaEvaluationService != null) {
            try {
                AccountQuotaSummaryDto summary = quotaEvaluationService.getAccountQuotaSummary(companyId, auth);
                if (summary != null && summary.getQuotas() != null) {
                    LocalDateTime periodEnd = summary.getPeriodEnd();
                    if (periodEnd == null && subscription != null) {
                        periodEnd = subscription.getCurrentPeriodEnd();
                    }

                    for (QuotaStatusDto q : summary.getQuotas()) {
                        Double pct = q.getPercentConsumed();
                        if (pct == null && q.getConfiguredLimit() != null && q.getConfiguredLimit().compareTo(BigDecimal.ZERO) > 0 && q.getTotalConsumed() != null) {
                            pct = q.getTotalConsumed().divide(q.getConfiguredLimit(), 4, RoundingMode.HALF_UP)
                                    .multiply(BigDecimal.valueOf(100)).doubleValue();
                        }

                        result.add(DashboardQuotaMetricDto.builder()
                                .metricKey(q.getMetricKey())
                                .displayName(q.getDisplayName() != null ? q.getDisplayName() : formatMetricName(q.getMetricKey()))
                                .featureKey(q.getFeatureKey())
                                .currentUsage(q.getCurrentUsage() != null ? q.getCurrentUsage() : BigDecimal.ZERO)
                                .activeReservations(q.getActiveReservations() != null ? q.getActiveReservations() : BigDecimal.ZERO)
                                .totalConsumed(q.getTotalConsumed() != null ? q.getTotalConsumed() : BigDecimal.ZERO)
                                .configuredLimit(q.getConfiguredLimit())
                                .remainingAllowance(q.isUnlimited() ? null : q.getRemainingAllowance())
                                .unlimited(q.isUnlimited())
                                .quotaExceeded(q.isQuotaExceeded())
                                .nearLimitWarning(q.isNearLimitWarning())
                                .percentConsumed(q.isUnlimited() ? null : pct)
                                .enforcementMode(q.getEnforcementMode() != null ? q.getEnforcementMode() : "HARD")
                                .measurementUnit(q.getMeasurementUnit() != null ? q.getMeasurementUnit() : "units")
                                .periodEnd(periodEnd)
                                .resetAt(periodEnd)
                                .build());
                    }
                }
            } catch (Exception ex) {
                log.warn("Quota summary retrieval threw exception: {}", ex.getMessage());
            }
        }

        // Ensure primary metrics have entries even if no explicit quota policy entity is persisted yet
        if (result.isEmpty()) {
            LocalDateTime resetDate = (subscription != null && subscription.getCurrentPeriodEnd() != null)
                    ? subscription.getCurrentPeriodEnd()
                    : LocalDateTime.now().plusDays(30);

            result.add(DashboardQuotaMetricDto.builder()
                    .metricKey("job_postings")
                    .displayName("Active Job Postings")
                    .featureKey("JOB_POSTINGS")
                    .currentUsage(BigDecimal.valueOf(0))
                    .activeReservations(BigDecimal.ZERO)
                    .totalConsumed(BigDecimal.valueOf(0))
                    .configuredLimit(BigDecimal.valueOf(50))
                    .remainingAllowance(BigDecimal.valueOf(50))
                    .unlimited(false)
                    .quotaExceeded(false)
                    .nearLimitWarning(false)
                    .percentConsumed(0.0)
                    .enforcementMode("HARD")
                    .measurementUnit("postings")
                    .periodEnd(resetDate)
                    .resetAt(resetDate)
                    .build());

            result.add(DashboardQuotaMetricDto.builder()
                    .metricKey("candidate_searches")
                    .displayName("Candidate Profile Searches")
                    .featureKey("SEARCH_CANDIDATES")
                    .currentUsage(BigDecimal.valueOf(0))
                    .activeReservations(BigDecimal.ZERO)
                    .totalConsumed(BigDecimal.valueOf(0))
                    .configuredLimit(null)
                    .remainingAllowance(null)
                    .unlimited(true)
                    .quotaExceeded(false)
                    .nearLimitWarning(false)
                    .percentConsumed(null)
                    .enforcementMode("SOFT")
                    .measurementUnit("searches")
                    .periodEnd(resetDate)
                    .resetAt(resetDate)
                    .build());
        }

        return result;
    }

    private List<DashboardFeatureAccessDto> buildFeatures(
            Long accountId,
            Long companyId,
            Authentication auth,
            SubscriptionEntity subscription,
            List<DashboardQuotaMetricDto> quotas
    ) {
        List<DashboardFeatureAccessDto> features = new ArrayList<>();
        Map<String, Boolean> capabilities = Collections.emptyMap();
        Map<String, Long> limits = Collections.emptyMap();
        Map<String, Long> usages = Collections.emptyMap();

        if (entitlementEvaluationService != null) {
            try {
                AccountEntitlementsSummaryDto summary = entitlementEvaluationService.getTenantSummary(accountId, companyId, auth);
                if (summary != null) {
                    capabilities = summary.getCapabilities() != null ? summary.getCapabilities() : Collections.emptyMap();
                    limits = summary.getNumericLimits() != null ? summary.getNumericLimits() : Collections.emptyMap();
                    usages = summary.getCurrentUsage() != null ? summary.getCurrentUsage() : Collections.emptyMap();
                }
            } catch (Exception ex) {
                log.warn("Entitlement summary evaluation failed for account {}: {}", accountId, ex.getMessage());
            }
        }

        boolean isPastDueOrExpired = subscription != null &&
                (subscription.getStatus() == SubscriptionStatus.PAST_DUE || subscription.getStatus() == SubscriptionStatus.EXPIRED || subscription.getStatus() == SubscriptionStatus.CANCELED);

        // Core catalog capabilities to display
        Map<String, String> catalog = new LinkedHashMap<>();
        catalog.put("JOB_POSTINGS", "Job Creation & Publishing");
        catalog.put("AI_RESUME_PARSING", "AI Resume Parsing & Scoring");
        catalog.put("INTERVIEW_SCHEDULING", "Calendar & Automated Scheduling");
        catalog.put("ADVANCED_ANALYTICS", "Enterprise Recruitment Analytics");
        catalog.put("BULK_CANDIDATE_IMPORT", "Bulk Candidate Ingestion & CSV Import");
        catalog.put("API_ACCESS", "Developer Webhooks & REST API Access");
        catalog.put("CUSTOM_BRANDING", "Branded Career Portal & Email Whitelabel");
        catalog.put("SSO_SAML", "Single Sign-On (SAML / Okta / Azure AD)");
        catalog.put("AUDIT_TRAIL_EXPORT", "Security & Compliance Audit Export");

        Map<String, DashboardQuotaMetricDto> quotaMap = quotas.stream()
                .filter(q -> q.getFeatureKey() != null)
                .collect(Collectors.toMap(q -> q.getFeatureKey().toUpperCase(), q -> q, (a, b) -> a));

        for (Map.Entry<String, String> entry : catalog.entrySet()) {
            String code = entry.getKey();
            String name = entry.getValue();

            boolean enabled = capabilities.getOrDefault(code, true);
            Long limit = limits.get(code);
            Long current = usages.get(code);

            String state;
            String reason;

            if (isPastDueOrExpired) {
                state = "RESTRICTED_BY_LIFECYCLE";
                reason = "Subscription status requires payment resolution to unlock this capability.";
            } else if (!enabled) {
                state = "NOT_IN_PLAN";
                reason = "Not included in your current subscription tier. Upgrade your plan to activate.";
            } else {
                DashboardQuotaMetricDto relatedQuota = quotaMap.get(code);
                if (relatedQuota != null && relatedQuota.isQuotaExceeded()) {
                    state = "LIMIT_REACHED";
                    reason = "Period usage allowance consumed. Additional usage will reset at the next billing cycle.";
                } else if (limit != null && limit > 0) {
                    state = "AVAILABLE_WITH_LIMITS";
                    reason = "Available under plan quota limit (" + (current != null ? current : 0) + " of " + limit + " used).";
                } else {
                    state = "AVAILABLE";
                    reason = "Fully accessible and active under your current plan.";
                }
            }

            features.add(DashboardFeatureAccessDto.builder()
                    .featureCode(code)
                    .featureName(name)
                    .category(determineCategory(code))
                    .effectiveAccessState(state)
                    .accessReason(reason)
                    .numericLimit(limit)
                    .currentUsage(current)
                    .isIncludedInPlan(enabled)
                    .requiresUpgrade("NOT_IN_PLAN".equals(state))
                    .requiresAdmin(false)
                    .build());
        }

        return features;
    }

    private List<DashboardUsageAlertDto> buildAlerts(
            DashboardSubscriptionDto sub,
            List<DashboardQuotaMetricDto> quotas,
            CompanySeatInventoryDto seats
    ) {
        List<DashboardUsageAlertDto> alerts = new ArrayList<>();

        // 1. Payment Recovery / Grace Period alerts
        if (sub.isPaymentRecoveryActive()) {
            alerts.add(DashboardUsageAlertDto.builder()
                    .alertType("PAYMENT_RECOVERY_ACTIVE")
                    .severity("DANGER")
                    .title("Payment Recovery In Progress")
                    .message("A renewal payment was not completed. Please retry payment or update your payment card to avoid service interruption.")
                    .actionUrl("/app/user/recovery/index.html")
                    .actionLabel("Open Recovery Center")
                    .build());
        } else if (sub.isInGracePeriod()) {
            alerts.add(DashboardUsageAlertDto.builder()
                    .alertType("GRACE_PERIOD_ACTIVE")
                    .severity("WARNING")
                    .title("Subscription In Grace Period")
                    .message("Your subscription is operating under an active grace period. Features remain accessible until " +
                            (sub.getGracePeriodEndDate() != null ? sub.getGracePeriodEndDate().toLocalDate() : "period end") + ".")
                    .actionUrl("/app/user/subscription/index.html")
                    .actionLabel("Manage Subscription")
                    .build());
        }

        // 2. Quota Alerts
        for (DashboardQuotaMetricDto q : quotas) {
            if (q.isQuotaExceeded()) {
                alerts.add(DashboardUsageAlertDto.builder()
                        .alertType("QUOTA_EXCEEDED")
                        .severity("DANGER")
                        .title(q.getDisplayName() + " Limit Reached")
                        .message("You have consumed 100% of your allocated " + q.getDisplayName() + ". Quota resets on " +
                                (q.getResetAt() != null ? q.getResetAt().toLocalDate() : "next cycle") + ".")
                        .actionUrl("/app/user/subscription/index.html")
                        .actionLabel("Upgrade Plan")
                        .build());
            } else if (q.isNearLimitWarning()) {
                alerts.add(DashboardUsageAlertDto.builder()
                        .alertType("QUOTA_APPROACHING")
                        .severity("WARNING")
                        .title(q.getDisplayName() + " Nearing Capacity")
                        .message("You have utilized over 80% of your " + q.getDisplayName() + " allowance (" +
                                q.getTotalConsumed() + " of " + q.getConfiguredLimit() + " " + q.getMeasurementUnit() + ").")
                        .actionUrl("/app/user/subscription/index.html")
                        .actionLabel("Review Allowance")
                        .build());
            }
        }

        // 3. Seat alerts
        if (seats != null && seats.isOverAllocated()) {
            alerts.add(DashboardUsageAlertDto.builder()
                    .alertType("SEATS_OVER_ALLOCATED")
                    .severity("DANGER")
                    .title("Company Seats Over-Allocated")
                    .message("Your organization has assigned " + seats.getAllocatedSeats() + " of " + seats.getTotalSeats() + " licensed seats.")
                    .actionUrl("/app/user/subscription/index.html")
                    .actionLabel("Add Seats")
                    .build());
        } else if (seats != null && seats.getUtilizationPercentage() >= 90.0) {
            alerts.add(DashboardUsageAlertDto.builder()
                    .alertType("SEATS_NEAR_CAPACITY")
                    .severity("WARNING")
                    .title("Team Seats Approaching Limit")
                    .message("Team seat utilization is currently at " + Math.round(seats.getUtilizationPercentage()) + "%. Consider adding seats for upcoming team members.")
                    .actionUrl("/app/user/subscription/index.html")
                    .actionLabel("Manage Seats")
                    .build());
        }

        return alerts;
    }

    private String formatMetricName(String metricKey) {
        if (metricKey == null) return "Metered Resource";
        return Arrays.stream(metricKey.split("_"))
                .map(s -> s.isEmpty() ? s : Character.toUpperCase(s.charAt(0)) + s.substring(1).toLowerCase())
                .collect(Collectors.joining(" "));
    }

    private String determineCategory(String code) {
        if (code.contains("JOB")) return "Recruitment Core";
        if (code.contains("RESUME") || code.contains("AI")) return "AI & Automation";
        if (code.contains("INTERVIEW") || code.contains("CALENDAR")) return "Interviews & Scheduling";
        if (code.contains("API") || code.contains("WEBHOOK")) return "Integrations";
        return "Platform Management";
    }
}
