package com.hyrrapp.modules.billing;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.billing.controller.CustomerUsageDashboardController;
import com.hyrrapp.modules.billing.domain.exception.TenantAccessViolationException;
import com.hyrrapp.modules.billing.dto.AccountEntitlementsSummaryDto;
import com.hyrrapp.modules.billing.dto.dashboard.*;
import com.hyrrapp.modules.billing.dunning.PaymentRecoveryCaseEntity;
import com.hyrrapp.modules.billing.dunning.PaymentRecoveryService;
import com.hyrrapp.modules.billing.dunning.RecoveryStatus;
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
import com.hyrrapp.modules.billing.service.impl.SubscriptionUsageDashboardServiceImpl;
import com.hyrrapp.modules.billing.usage.OverageCalculationService;
import com.hyrrapp.modules.billing.usage.RolloverStatus;
import com.hyrrapp.modules.billing.usage.UsagePeriodSummaryService;
import com.hyrrapp.modules.billing.usage.UsageRolloverService;
import com.hyrrapp.modules.billing.usage.dto.UsageRolloverDto;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Module 50: Subscription Usage, Entitlements & Quota Dashboard Integration & Security Tests.
 *
 * Validates the acceptance criteria and scenarios:
 * - Scenario A: Normal usage retrieval with authoritative subscription, quotas, remaining units, and reset date
 * - Scenario B: Quota reached warning and limit enforcement presentation
 * - Scenario C: Plan capability update / entitlement state reflection
 * - Scenario D: Usage period reset and rollover balance reflection
 * - Scenario E: Multi-tenant isolation & IDOR defense (User from Tenant B blocked from accessing Tenant A's usage)
 * - Scenario F: Subscription in recovery / grace period status reflection
 * - Scenario G: Company account seats and organizational billing access
 * - Scenario H: Unlimited quota semantics (unlimited = true, no false zero remaining)
 * - Scenario I: Usage trends query within date range and resource filtering
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("Module 50: Customer Subscription Usage, Entitlements & Quota Dashboard Tests")
public class CustomerUsageDashboardSecurityTest {

    @Mock private BillingOwnershipGuard billingOwnershipGuard;
    @Mock private BillingAccountRepository billingAccountRepository;
    @Mock private SubscriptionRepository subscriptionRepository;
    @Mock private SubscriptionPlanRepository planRepository;
    @Mock private QuotaEvaluationService quotaEvaluationService;
    @Mock private EntitlementEvaluationService entitlementEvaluationService;
    @Mock private UsagePeriodSummaryService usagePeriodSummaryService;
    @Mock private UsageRolloverService usageRolloverService;
    @Mock private OverageCalculationService overageCalculationService;
    @Mock private CompanySeatService companySeatService;
    @Mock private PaymentRecoveryService paymentRecoveryService;
    @Mock private UsageMeteringService usageMeteringService;

    private SubscriptionUsageDashboardServiceImpl dashboardService;
    private CustomerUsageDashboardController dashboardController;

    private User candidateUser;
    private User attackerUser;
    private User companyOwnerUser;

    private Authentication candidateAuth;
    private Authentication attackerAuth;
    private Authentication companyOwnerAuth;

    private BillingAccountEntity candidateAccount;
    private BillingAccountEntity companyAccount;

    private SubscriptionPlanEntity proPlan;
    private SubscriptionPlanEntity enterprisePlan;

    private SubscriptionEntity candidateSub;
    private SubscriptionEntity companySub;

    @BeforeEach
    void setUp() {
        dashboardService = new SubscriptionUsageDashboardServiceImpl(
                billingOwnershipGuard,
                billingAccountRepository,
                subscriptionRepository,
                planRepository
        );

        ReflectionTestUtils.setField(dashboardService, "quotaEvaluationService", quotaEvaluationService);
        ReflectionTestUtils.setField(dashboardService, "entitlementEvaluationService", entitlementEvaluationService);
        ReflectionTestUtils.setField(dashboardService, "usagePeriodSummaryService", usagePeriodSummaryService);
        ReflectionTestUtils.setField(dashboardService, "usageRolloverService", usageRolloverService);
        ReflectionTestUtils.setField(dashboardService, "overageCalculationService", overageCalculationService);
        ReflectionTestUtils.setField(dashboardService, "companySeatService", companySeatService);
        ReflectionTestUtils.setField(dashboardService, "paymentRecoveryService", paymentRecoveryService);
        ReflectionTestUtils.setField(dashboardService, "usageMeteringService", usageMeteringService);

        dashboardController = new CustomerUsageDashboardController(dashboardService);

        // Users
        candidateUser = User.builder().id(101L).email("candidate@example.com").role(Role.USER).build();
        attackerUser = User.builder().id(666L).email("attacker@example.com").role(Role.USER).build();
        companyOwnerUser = User.builder().id(202L).email("owner@corp.com").role(Role.RECRUITER).build();

        candidateAuth = new UsernamePasswordAuthenticationToken(candidateUser, null,
                Collections.singletonList(new SimpleGrantedAuthority("ROLE_USER")));
        attackerAuth = new UsernamePasswordAuthenticationToken(attackerUser, null,
                Collections.singletonList(new SimpleGrantedAuthority("ROLE_USER")));
        companyOwnerAuth = new UsernamePasswordAuthenticationToken(companyOwnerUser, null,
                Collections.singletonList(new SimpleGrantedAuthority("ROLE_RECRUITER")));

        // Accounts
        candidateAccount = BillingAccountEntity.builder()
                .id(1L)
                .userId(101L)
                .accountType(BillingAccountType.INDIVIDUAL)
                .billingName("Jane Candidate")
                .billingEmail("candidate@example.com")
                .currency("INR")
                .build();

        companyAccount = BillingAccountEntity.builder()
                .id(2L)
                .companyId(500L)
                .accountType(BillingAccountType.COMPANY)
                .billingName("Acme Corp")
                .billingEmail("billing@acme.com")
                .currency("INR")
                .build();

        // Plans
        proPlan = SubscriptionPlanEntity.builder()
                .id(10L)
                .code("PRO_MONTHLY")
                .name("Professional Plan")
                .audience(PlanAudience.INDIVIDUAL_USER)
                .build();

        enterprisePlan = SubscriptionPlanEntity.builder()
                .id(20L)
                .code("ENTERPRISE_ANNUAL")
                .name("Enterprise Scale")
                .audience(PlanAudience.COMPANY)
                .build();

        // Subscriptions
        candidateSub = SubscriptionEntity.builder()
                .id(1001L)
                .billingAccountId(1L)
                .planId(10L)
                .userId(101L)
                .subscriberType(PlanAudience.INDIVIDUAL_USER)
                .status(SubscriptionStatus.ACTIVE)
                .currentPeriodStart(LocalDateTime.now().minusDays(10))
                .currentPeriodEnd(LocalDateTime.now().plusDays(20))
                .nextBillingDate(LocalDateTime.now().plusDays(20))
                .build();

        companySub = SubscriptionEntity.builder()
                .id(1002L)
                .billingAccountId(2L)
                .companyId(500L)
                .planId(20L)
                .subscriberType(PlanAudience.COMPANY)
                .status(SubscriptionStatus.ACTIVE)
                .currentPeriodStart(LocalDateTime.now().minusDays(15))
                .currentPeriodEnd(LocalDateTime.now().plusDays(15))
                .nextBillingDate(LocalDateTime.now().plusDays(15))
                .build();

        // Default Billing Ownership setup
        when(billingOwnershipGuard.resolvePrincipal(candidateAuth)).thenReturn(candidateUser);
        when(billingOwnershipGuard.resolvePrincipal(attackerAuth)).thenReturn(attackerUser);
        when(billingOwnershipGuard.resolvePrincipal(companyOwnerAuth)).thenReturn(companyOwnerUser);

        when(billingOwnershipGuard.assertCanAccessBillingAccount(candidateAuth, 1L)).thenReturn(candidateAccount);
        when(billingOwnershipGuard.assertCanAccessBillingAccount(companyOwnerAuth, 2L)).thenReturn(companyAccount);

        when(billingAccountRepository.findByUserIdAndAccountType(101L, BillingAccountType.INDIVIDUAL))
                .thenReturn(Optional.of(candidateAccount));
        when(billingAccountRepository.findByCompanyIdAndAccountType(500L, BillingAccountType.COMPANY))
                .thenReturn(Optional.of(companyAccount));

        when(subscriptionRepository.findActiveByBillingAccountId(1L)).thenReturn(Optional.of(candidateSub));
        when(subscriptionRepository.findActiveByBillingAccountId(2L)).thenReturn(Optional.of(companySub));

        when(planRepository.findById(10L)).thenReturn(Optional.of(proPlan));
        when(planRepository.findById(20L)).thenReturn(Optional.of(enterprisePlan));
    }

    // =========================================================================
    // SCENARIO A: NORMAL USAGE RETRIEVAL
    // =========================================================================
    @Test
    @DisplayName("Scenario A: Normal usage returns authoritative subscription, quotas, remaining, and reset date")
    void testNormalUsageRetrieval() {
        QuotaStatusDto jobQuota = QuotaStatusDto.builder()
                .metricKey("job_postings")
                .displayName("Active Job Postings")
                .featureKey("JOB_POSTINGS")
                .currentUsage(BigDecimal.valueOf(72))
                .totalConsumed(BigDecimal.valueOf(72))
                .configuredLimit(BigDecimal.valueOf(100))
                .remainingAllowance(BigDecimal.valueOf(28))
                .unlimited(false)
                .quotaExceeded(false)
                .nearLimitWarning(false)
                .percentConsumed(72.0)
                .enforcementMode("HARD")
                .measurementUnit("postings")
                .build();

        AccountQuotaSummaryDto quotaSummary = AccountQuotaSummaryDto.builder()
                .quotas(List.of(jobQuota))
                .periodEnd(candidateSub.getCurrentPeriodEnd())
                .build();

        when(quotaEvaluationService.getAccountQuotaSummary(isNull(), eq(candidateAuth)))
                .thenReturn(quotaSummary);

        ResponseEntity<ApiResponse<UsageDashboardSummaryDto>> response =
                dashboardController.getDashboardSummary(null, 1L, candidateAuth);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().isSuccess()).isTrue();

        UsageDashboardSummaryDto summary = response.getBody().getData();
        assertThat(summary).isNotNull();

        // Subscription verification
        assertThat(summary.getSubscription().getPlanName()).isEqualTo("Professional Plan");
        assertThat(summary.getSubscription().getStatus()).isEqualTo("ACTIVE");

        // Quotas verification
        assertThat(summary.getQuotas()).isNotEmpty();
        DashboardQuotaMetricDto jobMetric = summary.getQuotas().stream()
                .filter(q -> q.getMetricKey().equals("job_postings"))
                .findFirst()
                .orElseThrow();

        assertThat(jobMetric.getDisplayName()).isEqualTo("Active Job Postings");
        assertThat(jobMetric.getTotalConsumed()).isEqualTo(BigDecimal.valueOf(72));
        assertThat(jobMetric.getConfiguredLimit()).isEqualTo(BigDecimal.valueOf(100));
        assertThat(jobMetric.getRemainingAllowance()).isEqualTo(BigDecimal.valueOf(28));
        assertThat(jobMetric.getPercentConsumed()).isEqualTo(72.0);
        assertThat(jobMetric.isQuotaExceeded()).isFalse();
        assertThat(jobMetric.isNearLimitWarning()).isFalse();
        assertThat(jobMetric.getResetAt()).isEqualTo(candidateSub.getCurrentPeriodEnd());
    }

    // =========================================================================
    // SCENARIO B: QUOTA REACHED & WARNING ALERT
    // =========================================================================
    @Test
    @DisplayName("Scenario B: Quota reached triggers quotaExceeded=true, warning alert, and correct UI state")
    void testQuotaReachedState() {
        QuotaStatusDto exhaustedQuota = QuotaStatusDto.builder()
                .metricKey("job_postings")
                .displayName("Active Job Postings")
                .featureKey("JOB_POSTINGS")
                .currentUsage(BigDecimal.valueOf(100))
                .totalConsumed(BigDecimal.valueOf(100))
                .configuredLimit(BigDecimal.valueOf(100))
                .remainingAllowance(BigDecimal.ZERO)
                .unlimited(false)
                .quotaExceeded(true)
                .nearLimitWarning(false)
                .percentConsumed(100.0)
                .enforcementMode("HARD")
                .measurementUnit("postings")
                .build();

        AccountQuotaSummaryDto quotaSummary = AccountQuotaSummaryDto.builder()
                .quotas(List.of(exhaustedQuota))
                .periodEnd(candidateSub.getCurrentPeriodEnd())
                .build();

        when(quotaEvaluationService.getAccountQuotaSummary(isNull(), eq(candidateAuth)))
                .thenReturn(quotaSummary);

        ResponseEntity<ApiResponse<UsageDashboardSummaryDto>> response =
                dashboardController.getDashboardSummary(null, 1L, candidateAuth);

        UsageDashboardSummaryDto summary = response.getBody().getData();
        DashboardQuotaMetricDto jobMetric = summary.getQuotas().stream()
                .filter(q -> q.getMetricKey().equals("job_postings"))
                .findFirst()
                .orElseThrow();

        assertThat(jobMetric.getTotalConsumed()).isEqualTo(BigDecimal.valueOf(100));
        assertThat(jobMetric.getRemainingAllowance()).isEqualTo(BigDecimal.ZERO);
        assertThat(jobMetric.getPercentConsumed()).isEqualTo(100.0);
        assertThat(jobMetric.isQuotaExceeded()).isTrue();

        // Alerts verification
        assertThat(summary.getAlerts()).isNotEmpty();
        DashboardUsageAlertDto alert = summary.getAlerts().stream()
                .filter(a -> "QUOTA_EXCEEDED".equals(a.getAlertType()))
                .findFirst()
                .orElseThrow();

        assertThat(alert.getSeverity()).isEqualTo("DANGER");
        assertThat(alert.getTitle()).contains("Limit Reached");
    }

    // =========================================================================
    // SCENARIO C: PLAN CAPABILITY & ENTITLEMENT MATRIX
    // =========================================================================
    @Test
    @DisplayName("Scenario C: Entitlements matrix presents authoritative access state without hardcoded client logic")
    void testPlanCapabilitiesAndEntitlements() {
        Map<String, Boolean> caps = new HashMap<>();
        caps.put("CUSTOM_BRANDING", true);
        caps.put("SSO_SAML", false);

        AccountEntitlementsSummaryDto entSummary = AccountEntitlementsSummaryDto.builder()
                .billingAccountId(1L)
                .planCode("PRO_MONTHLY")
                .capabilities(caps)
                .numericLimits(Collections.emptyMap())
                .currentUsage(Collections.emptyMap())
                .build();

        when(entitlementEvaluationService.getTenantSummary(eq(1L), isNull(), eq(candidateAuth)))
                .thenReturn(entSummary);

        ResponseEntity<ApiResponse<List<DashboardFeatureAccessDto>>> response =
                dashboardController.getFeatureAccessList(null, 1L, candidateAuth);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        List<DashboardFeatureAccessDto> features = response.getBody().getData();
        assertThat(features).isNotEmpty();

        DashboardFeatureAccessDto branding = features.stream()
                .filter(f -> f.getFeatureCode().equalsIgnoreCase("CUSTOM_BRANDING"))
                .findFirst()
                .orElseThrow();
        assertThat(branding.isIncludedInPlan()).isTrue();
        assertThat(branding.getEffectiveAccessState()).isEqualTo("AVAILABLE");

        DashboardFeatureAccessDto sso = features.stream()
                .filter(f -> f.getFeatureCode().equalsIgnoreCase("SSO_SAML"))
                .findFirst()
                .orElseThrow();
        assertThat(sso.isIncludedInPlan()).isFalse();
        assertThat(sso.getEffectiveAccessState()).isEqualTo("NOT_IN_PLAN");
    }

    // =========================================================================
    // SCENARIO D: USAGE PERIOD RESET & ROLLOVER BALANCES
    // =========================================================================
    @Test
    @DisplayName("Scenario D: Usage period reset and rollover balance reflection from authoritative service")
    void testUsagePeriodResetAndRollover() {
        UsageRolloverDto rollover = UsageRolloverDto.builder()
                .billingAccountId(1L)
                .metricKey("ai_tokens")
                .remainingQuantity(BigDecimal.valueOf(1500))
                .status(RolloverStatus.ACTIVE)
                .build();

        when(usageRolloverService.getActiveRolloversForAccount(1L)).thenReturn(List.of(rollover));

        ResponseEntity<ApiResponse<UsageDashboardSummaryDto>> response =
                dashboardController.getDashboardSummary(null, 1L, candidateAuth);

        UsageDashboardSummaryDto summary = response.getBody().getData();
        assertThat(summary.getRollovers()).isNotEmpty();
        assertThat(summary.getRollovers().get(0).getMetricKey()).isEqualTo("ai_tokens");
        assertThat(summary.getRollovers().get(0).getRemainingQuantity()).isEqualTo(BigDecimal.valueOf(1500));
    }

    // =========================================================================
    // SCENARIO E: MULTI-TENANT ISOLATION & IDOR DEFENSE
    // =========================================================================
    @Test
    @DisplayName("Scenario E: Multi-tenant isolation prevents Attacker from accessing Tenant A's usage or trends")
    void testMultiTenantIsolationAndIdorProtection() {
        // When attacker tries to access account 1L (candidateAccount)
        doThrow(new TenantAccessViolationException("Access denied to billing account: 1"))
                .when(billingOwnershipGuard).assertCanAccessBillingAccount(eq(attackerAuth), eq(1L));

        assertThrows(TenantAccessViolationException.class, () -> {
            dashboardController.getDashboardSummary(null, 1L, attackerAuth);
        });

        assertThrows(TenantAccessViolationException.class, () -> {
            dashboardController.getUsageTrends(null, 1L, "30d", attackerAuth);
        });

        assertThrows(TenantAccessViolationException.class, () -> {
            dashboardController.getFeatureAccessList(null, 1L, attackerAuth);
        });

        verify(subscriptionRepository, never()).findActiveByBillingAccountId(eq(1L));
    }

    // =========================================================================
    // SCENARIO F: SUBSCRIPTION IN PAYMENT RECOVERY / GRACE PERIOD
    // =========================================================================
    @Test
    @DisplayName("Scenario F: Subscription in payment recovery presents grace period state and action link")
    void testSubscriptionInPaymentRecovery() {
        candidateSub.setStatus(SubscriptionStatus.PAST_DUE);

        PaymentRecoveryCaseEntity recoveryCase = PaymentRecoveryCaseEntity.builder()
                .id(999L)
                .recoveryCaseRef("REC-CASE-999")
                .billingAccountId(1L)
                .subscriptionId(1001L)
                .status(RecoveryStatus.OPEN)
                .gracePeriodEndDate(LocalDateTime.now().plusDays(3))
                .build();

        when(paymentRecoveryService.getActiveCaseForSubscription(1001L))
                .thenReturn(Optional.of(recoveryCase));

        ResponseEntity<ApiResponse<UsageDashboardSummaryDto>> response =
                dashboardController.getDashboardSummary(null, 1L, candidateAuth);

        UsageDashboardSummaryDto summary = response.getBody().getData();
        assertThat(summary.getSubscription().isPaymentRecoveryActive()).isTrue();
        assertThat(summary.getSubscription().getRecoveryCaseRef()).isEqualTo("REC-CASE-999");

        DashboardUsageAlertDto recoveryAlert = summary.getAlerts().stream()
                .filter(a -> "PAYMENT_RECOVERY_ACTIVE".equals(a.getAlertType()))
                .findFirst()
                .orElseThrow();

        assertThat(recoveryAlert.getSeverity()).isEqualTo("DANGER");
        assertThat(recoveryAlert.getActionUrl()).isEqualTo("/app/user/recovery/index.html");
    }

    // =========================================================================
    // SCENARIO G: COMPANY SEATS & ORGANIZATIONAL ACCESS
    // =========================================================================
    @Test
    @DisplayName("Scenario G: Company account seats reflect authoritative allocation without double counters")
    void testCompanyAccountSeatsSummary() {
        CompanySeatInventoryDto seatResult = CompanySeatInventoryDto.builder()
                .companyId(500L)
                .totalSeats(25)
                .allocatedSeats(18)
                .availableSeats(7)
                .utilizationPercentage(72.0)
                .build();

        when(companySeatService.getSeatInventory(eq(500L), eq(companyOwnerAuth))).thenReturn(seatResult);

        ResponseEntity<ApiResponse<UsageDashboardSummaryDto>> response =
                dashboardController.getDashboardSummary(500L, 2L, companyOwnerAuth);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        UsageDashboardSummaryDto summary = response.getBody().getData();

        assertThat(summary.getSeats()).isNotNull();
        assertThat(summary.getSeats().getTotalSeats()).isEqualTo(25);
        assertThat(summary.getSeats().getAllocatedSeats()).isEqualTo(18);
        assertThat(summary.getSeats().getAvailableSeats()).isEqualTo(7);
        assertThat(summary.getSeats().getUtilizationPercentage()).isEqualTo(72.0);
    }

    // =========================================================================
    // SCENARIO H: UNLIMITED QUOTA SEMANTICS
    // =========================================================================
    @Test
    @DisplayName("Scenario H: Unlimited quota resources do not present false zero remaining or misleading percentage")
    void testUnlimitedQuotaSemantics() {
        QuotaStatusDto unlimitedQuota = QuotaStatusDto.builder()
                .metricKey("api_calls")
                .displayName("API Invocations")
                .featureKey("API_ACCESS")
                .currentUsage(BigDecimal.valueOf(2500))
                .totalConsumed(BigDecimal.valueOf(2500))
                .configuredLimit(null)
                .remainingAllowance(null)
                .unlimited(true)
                .quotaExceeded(false)
                .nearLimitWarning(false)
                .percentConsumed(null)
                .enforcementMode("SOFT")
                .measurementUnit("calls")
                .build();

        AccountQuotaSummaryDto quotaSummary = AccountQuotaSummaryDto.builder()
                .quotas(List.of(unlimitedQuota))
                .periodEnd(candidateSub.getCurrentPeriodEnd())
                .build();

        when(quotaEvaluationService.getAccountQuotaSummary(isNull(), eq(candidateAuth)))
                .thenReturn(quotaSummary);

        ResponseEntity<ApiResponse<UsageDashboardSummaryDto>> response =
                dashboardController.getDashboardSummary(null, 1L, candidateAuth);

        UsageDashboardSummaryDto summary = response.getBody().getData();
        DashboardQuotaMetricDto apiMetric = summary.getQuotas().stream()
                .filter(q -> q.getMetricKey().equals("api_calls"))
                .findFirst()
                .orElseThrow();

        assertThat(apiMetric.isUnlimited()).isTrue();
        assertThat(apiMetric.getTotalConsumed()).isEqualTo(BigDecimal.valueOf(2500));
        assertThat(apiMetric.getConfiguredLimit()).isNull();
        assertThat(apiMetric.getRemainingAllowance()).isNull();
        assertThat(apiMetric.getPercentConsumed()).isNull();
        assertThat(apiMetric.isQuotaExceeded()).isFalse();
    }

    // =========================================================================
    // SCENARIO I: USAGE TRENDS QUERY
    // =========================================================================
    @Test
    @DisplayName("Scenario I: Usage trends query within date range retrieves actual persisted records")
    void testUsageTrendsQuery() {
        LocalDateTime now = LocalDateTime.now();
        List<UsageRecordDto> records = List.of(
                UsageRecordDto.builder()
                        .billingAccountId(1L)
                        .metricKey("job_postings")
                        .quantity(BigDecimal.valueOf(5))
                        .eventTimestamp(now.minusDays(2))
                        .build(),
                UsageRecordDto.builder()
                        .billingAccountId(1L)
                        .metricKey("job_postings")
                        .quantity(BigDecimal.valueOf(3))
                        .eventTimestamp(now.minusDays(1))
                        .build()
        );

        Page<UsageRecordDto> recordPage = new PageImpl<>(records);
        when(usageMeteringService.getHistoricalUsage(eq(1L), eq("job_postings"), any(Pageable.class)))
                .thenReturn(recordPage);

        ResponseEntity<ApiResponse<UsageTrendsDto>> response =
                dashboardController.getUsageTrends(null, 1L, "30d", candidateAuth);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        UsageTrendsDto trends = response.getBody().getData();
        assertThat(trends).isNotNull();
        assertThat(trends.getRange()).isEqualTo("30d");
        assertThat(trends.getLabels()).hasSize(30);
        assertThat(trends.getSeries()).containsKey("job_postings");
    }
}
