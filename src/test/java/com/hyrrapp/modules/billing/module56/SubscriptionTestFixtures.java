package com.hyrrapp.modules.billing.module56;

import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.billing.domain.model.BillingPeriod;
import com.hyrrapp.modules.billing.domain.model.CustomerReference;
import com.hyrrapp.modules.billing.domain.model.Money;
import com.hyrrapp.modules.billing.domain.model.SubscriptionAggregate;
import com.hyrrapp.modules.billing.entity.*;
import com.hyrrapp.modules.billing.security.verification.PaymentVerificationOutcome;
import com.hyrrapp.modules.superadmin.entity.Company;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Reusable, deterministic test fixtures and builders for Module 56
 * Subscription Domain & State-Machine Test Suite.
 */
public final class SubscriptionTestFixtures {

    private SubscriptionTestFixtures() {}

    public static final LocalDateTime BASE_TIME = LocalDateTime.of(2026, 3, 15, 10, 0, 0);

    public static SubscriptionPlanEntity createSamplePlan(Long planId, String code, PlanAudience audience, BigDecimal price) {
        return SubscriptionPlanEntity.builder()
                .id(planId)
                .code(code)
                .name(code.replace('_', ' ') + " Plan")
                .description("Sample plan for enterprise testing")
                .audience(audience)
                .billingInterval(BillingInterval.MONTHLY)
                .price(price)
                .currency("INR")
                .status(PlanStatus.ACTIVE)
                .trialPeriodDays(14)
                .displayOrder(1)
                .featuresJson("[\"Resume Search\", \"Direct Messaging\", \"Analytics\"]")
                .featureLimitsJson("{\"maxTeamMembers\": 10, \"monthlyJobPostings\": 25, \"directMessages\": 100}")
                .effectiveDate(BASE_TIME.minusMonths(1))
                .build();
    }

    public static SubscriptionEntity createSampleSubscription(Long id, Long companyId, Long userId, Long planId, SubscriptionStatus status) {
        PlanAudience audience = companyId != null ? PlanAudience.COMPANY : PlanAudience.INDIVIDUAL_USER;
        return SubscriptionEntity.builder()
                .id(id)
                .companyId(companyId)
                .userId(userId)
                .planId(planId)
                .subscriberType(audience)
                .status(status != null ? status : SubscriptionStatus.ACTIVE)
                .billingInterval(BillingInterval.MONTHLY)
                .currentPrice(BigDecimal.valueOf(4999))
                .currency("INR")
                .startDate(BASE_TIME)
                .currentPeriodStart(BASE_TIME)
                .currentPeriodEnd(BASE_TIME.plusMonths(1))
                .renewalDate(BASE_TIME.plusMonths(1))
                .nextBillingDate(BASE_TIME.plusMonths(1))
                .autoRenew(true)
                .paymentStatus("PAID")
                .retryCount(0)
                .billingAccountId(8800L)
                .intervalCount(1)
                .version(0L)
                .createdAt(BASE_TIME)
                .updatedAt(BASE_TIME)
                .build();
    }

    public static SubscriptionAggregate createSampleAggregate(Long id, Long tenantId, boolean isCompany, SubscriptionStatus status) {
        CustomerReference customerRef = isCompany
                ? CustomerReference.company(tenantId)
                : CustomerReference.individual(tenantId);

        return SubscriptionAggregate.builder()
                .id(id)
                .customer(customerRef)
                .planId(1L)
                .planCode("ENTERPRISE_GROWTH")
                .status(status != null ? status : SubscriptionStatus.ACTIVE)
                .billingPeriod(BillingPeriod.of(BASE_TIME, BASE_TIME.plusMonths(1)))
                .currentPrice(Money.of(BigDecimal.valueOf(4999), "INR"))
                .autoRenew(true)
                .paymentStatus("PAID")
                .retryCount(0)
                .createdAt(BASE_TIME)
                .updatedAt(BASE_TIME)
                .build();
    }

    public static PaymentTransactionEntity createVerifiedTransaction(Long txId, Long subId, BigDecimal amount, String currency) {
        return PaymentTransactionEntity.builder()
                .id(txId)
                .subscriptionId(subId)
                .transactionNo("TXN-TEST-" + txId)
                .customerId(100L)
                .customerType(PlanAudience.COMPANY)
                .transactionType(TransactionType.SUBSCRIPTION_PAYMENT)
                .amount(amount)
                .currency(currency != null ? currency : "INR")
                .status(TransactionStatus.SUCCEEDED)
                .provider(PaymentProviderType.RAZORPAY)
                .providerPaymentId("pay_test_" + txId)
                .providerOrderId("order_test_" + txId)
                .providerSignature("valid_signature_mock_hash_for_test")
                .verificationOutcome(PaymentVerificationOutcome.VERIFIED_SUCCESS.name())
                .createdAt(BASE_TIME)
                .build();
    }

    public static User createSampleUser(Long userId, String email, Role role) {
        return User.builder()
                .id(userId)
                .email(email)
                .name("Test User " + userId)
                .role(role != null ? role : Role.USER)
                .build();
    }

    public static Company createSampleCompany(Long companyId, String name, String domain) {
        return Company.builder()
                .id(companyId)
                .name(name)
                .domain(domain)
                .build();
    }
}
