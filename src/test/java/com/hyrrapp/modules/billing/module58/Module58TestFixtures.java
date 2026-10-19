package com.hyrrapp.modules.billing.module58;

import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.billing.checkout.CheckoutOperationType;
import com.hyrrapp.modules.billing.checkout.CheckoutSessionEntity;
import com.hyrrapp.modules.billing.checkout.CheckoutStatus;
import com.hyrrapp.modules.billing.entity.*;
import com.hyrrapp.modules.billing.security.verification.PaymentVerificationOutcome;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Reusable test fixtures, builders, and mock helpers for Module 58 E2E verification.
 */
public final class Module58TestFixtures {

    public static final LocalDateTime BASE_TIME = LocalDateTime.of(2026, 10, 18, 12, 0, 0);

    private Module58TestFixtures() {}

    public static User createTestUser(Long id, String email, Role role, Long companyId) {
        return User.builder()
                .id(id)
                .email(email)
                .role(role)
                .firstName("Test")
                .lastName("User" + id)
                .active(true)
                .build();
    }

    public static Authentication createAuth(User user) {
        return new UsernamePasswordAuthenticationToken(
                user,
                null,
                List.of(new SimpleGrantedAuthority("ROLE_" + user.getRole().name()))
        );
    }

    public static BillingAccountEntity createBillingAccount(Long id, Long companyId, Long userId) {
        return BillingAccountEntity.builder()
                .id(id)
                .accountNumber("ACC-" + id)
                .companyId(companyId)
                .userId(userId)
                .accountType(companyId != null ? BillingAccountType.COMPANY : BillingAccountType.INDIVIDUAL)
                .billingEmail("billing-" + id + "@test.com")
                .billingName("Billing Account " + id)
                .currency("INR")
                .status(BillingAccountStatus.ACTIVE)
                .version(0L)
                .createdAt(BASE_TIME)
                .updatedAt(BASE_TIME)
                .build();
    }

    public static SubscriptionPlanEntity createPlan(Long id, String code, String name, BigDecimal price, PlanAudience audience) {
        return SubscriptionPlanEntity.builder()
                .id(id)
                .code(code)
                .name(name)
                .description("Test description for " + name)
                .price(price)
                .currency("INR")
                .billingInterval(BillingInterval.MONTHLY)
                .audience(audience)
                .status(PlanStatus.ACTIVE)
                .trialPeriodDays(14)
                .displayOrder(1)
                .createdAt(BASE_TIME)
                .updatedAt(BASE_TIME)
                .build();
    }

    public static SubscriptionEntity createSubscription(
            Long id,
            Long billingAccountId,
            Long companyId,
            Long planId,
            SubscriptionStatus status,
            BigDecimal price
    ) {
        return SubscriptionEntity.builder()
                .id(id)
                .billingAccountId(billingAccountId)
                .companyId(companyId)
                .planId(planId)
                .planVersionId(1L)
                .subscriberType(companyId != null ? PlanAudience.COMPANY : PlanAudience.INDIVIDUAL_USER)
                .status(status)
                .billingInterval(BillingInterval.MONTHLY)
                .currentPrice(price)
                .currency("INR")
                .startDate(BASE_TIME)
                .currentPeriodStart(BASE_TIME)
                .currentPeriodEnd(BASE_TIME.plusMonths(1))
                .autoRenew(true)
                .retryCount(0)
                .version(0L)
                .createdAt(BASE_TIME)
                .updatedAt(BASE_TIME)
                .build();
    }

    public static CheckoutSessionEntity createCheckoutSession(
            Long id,
            String sessionRef,
            Long billingAccountId,
            Long companyId,
            Long planId,
            BigDecimal amount,
            String providerOrderId
    ) {
        return CheckoutSessionEntity.builder()
                .id(id)
                .checkoutReference(sessionRef)
                .billingAccountId(billingAccountId)
                .companyId(companyId)
                .planId(planId)
                .planVersionId(1L)
                .planCode("PLAN_" + planId)
                .planName("Plan " + planId)
                .operationType(CheckoutOperationType.NEW_SUBSCRIPTION)
                .baseAmount(amount)
                .discountAmount(BigDecimal.ZERO)
                .prorationAmount(BigDecimal.ZERO)
                .taxAmount(BigDecimal.ZERO)
                .payableAmount(amount)
                .currency("INR")
                .billingInterval(BillingInterval.MONTHLY)
                .status(CheckoutStatus.PAYMENT_PENDING)
                .provider(PaymentProviderType.RAZORPAY)
                .providerOrderId(providerOrderId)
                .expiresAt(BASE_TIME.plusHours(2))
                .version(0L)
                .createdAt(BASE_TIME)
                .updatedAt(BASE_TIME)
                .build();
    }

    public static PaymentTransactionEntity createPaymentTransaction(
            Long id,
            String txNo,
            Long billingAccountId,
            Long subscriptionId,
            BigDecimal amount,
            String providerOrderId,
            String providerPaymentId,
            TransactionStatus status
    ) {
        return PaymentTransactionEntity.builder()
                .id(id)
                .transactionNo(txNo)
                .billingAccountId(billingAccountId)
                .subscriptionId(subscriptionId)
                .customerId(billingAccountId)
                .customerType(PlanAudience.COMPANY)
                .customerName("Company " + billingAccountId)
                .customerEmail("billing-" + billingAccountId + "@test.com")
                .transactionType(TransactionType.SUBSCRIPTION_PAYMENT)
                .amount(amount)
                .currency("INR")
                .status(status)
                .provider(PaymentProviderType.RAZORPAY)
                .providerOrderId(providerOrderId)
                .providerPaymentId(providerPaymentId)
                .verificationOutcome(status == TransactionStatus.SUCCEEDED
                        ? PaymentVerificationOutcome.VERIFIED_SUCCESS.name()
                        : null)
                .version(0L)
                .createdAt(BASE_TIME)
                .updatedAt(BASE_TIME)
                .build();
    }

    public static InvoiceEntity createInvoice(
            Long id,
            String invoiceNo,
            Long billingAccountId,
            Long companyId,
            Long subscriptionId,
            BigDecimal amount,
            InvoiceStatus status
    ) {
        return InvoiceEntity.builder()
                .id(id)
                .invoiceNumber(invoiceNo)
                .billingAccountId(billingAccountId)
                .companyId(companyId)
                .subscriptionId(subscriptionId)
                .customerName("Company " + billingAccountId)
                .customerEmail("billing-" + billingAccountId + "@test.com")
                .subtotal(amount)
                .taxAmount(BigDecimal.ZERO)
                .totalAmount(amount)
                .amountPaid(status == InvoiceStatus.PAID ? amount : BigDecimal.ZERO)
                .amountDue(status == InvoiceStatus.PAID ? BigDecimal.ZERO : amount)
                .currency("INR")
                .status(status)
                .invoiceDate(BASE_TIME)
                .dueDate(BASE_TIME.plusDays(14))
                .createdAt(BASE_TIME)
                .updatedAt(BASE_TIME)
                .build();
    }
}
