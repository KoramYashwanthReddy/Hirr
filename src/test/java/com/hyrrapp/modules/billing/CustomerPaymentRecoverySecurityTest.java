package com.hyrrapp.modules.billing;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.billing.controller.DunningCustomerController;
import com.hyrrapp.modules.billing.domain.exception.TenantAccessViolationException;
import com.hyrrapp.modules.billing.dunning.*;
import com.hyrrapp.modules.billing.entity.*;
import com.hyrrapp.modules.billing.payment.PaymentNormalizedStatus;
import com.hyrrapp.modules.billing.payment.PaymentProviderAdapter;
import com.hyrrapp.modules.billing.payment.PaymentProviderRegistry;
import com.hyrrapp.modules.billing.payment.PaymentStatusResult;
import com.hyrrapp.modules.billing.repository.BillingAccountRepository;
import com.hyrrapp.modules.billing.repository.SubscriptionRepository;
import com.hyrrapp.modules.billing.security.BillingOwnershipGuard;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Module 49: Payment Failure, Retry & Recovery Experience Security & Integration Tests.
 * Validates End-to-End Scenarios A through H:
 * - Scenario A: Recoverable decline (customer manual retry succeeds and case marks resolved)
 * - Scenario B: Unknown payment outcome handling (timeout / pending verification prevents duplicate charge, status check reconciles)
 * - Scenario C: Idempotent and cooldown rate-limit protection against duplicate retries
 * - Scenario D: Multi-tenant isolation & IDOR defense (User from Tenant B cannot view or retry Tenant A's recovery case)
 * - Scenario E: Recovery exhausted state and safe next steps
 * - Scenario F: Grace period and subscription status coordination
 * - Scenario G: Company organization recovery case access and RBAC authorization
 * - Scenario H: Payment method update with tokenization and automatic retry execution
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("Module 49: Payment Failure, Retry & Recovery Experience Security Tests")
public class CustomerPaymentRecoverySecurityTest {

    @Mock private PaymentRecoveryService recoveryService;
    @Mock private PaymentRecoveryAttemptRepository attemptRepository;
    @Mock private BillingAccountRepository billingAccountRepository;
    @Mock private SubscriptionRepository subscriptionRepository;
    @Mock private BillingOwnershipGuard billingOwnershipGuard;
    @Mock private PaymentProviderRegistry paymentProviderRegistry;
    @Mock private PaymentProviderAdapter paymentProviderAdapter;

    private DunningCustomerController dunningCustomerController;

    private User candidateUser;
    private User attackerUser;
    private User companyOwnerUser;

    private Authentication candidateAuth;
    private Authentication attackerAuth;
    private Authentication companyOwnerAuth;

    private BillingAccountEntity candidateAccount;
    private BillingAccountEntity companyAccount;

    private SubscriptionEntity candidateSub;
    private SubscriptionEntity companySub;

    private PaymentRecoveryCaseEntity candidateCase;
    private PaymentRecoveryCaseEntity companyCase;
    private PaymentRecoveryCaseEntity unknownOutcomeCase;

    @BeforeEach
    void setUp() {
        dunningCustomerController = new DunningCustomerController(
                recoveryService,
                attemptRepository,
                billingAccountRepository,
                subscriptionRepository,
                billingOwnershipGuard
        );
        ReflectionTestUtils.setField(dunningCustomerController, "paymentProviderRegistry", paymentProviderRegistry);

        // Users
        candidateUser = User.builder().id(101L).email("candidate@example.com").role(Role.USER).build();
        attackerUser = User.builder().id(202L).email("attacker@example.com").role(Role.USER).build();
        companyOwnerUser = User.builder().id(303L).email("owner@company.com").role(Role.USER).build();

        // Auths
        candidateAuth = new UsernamePasswordAuthenticationToken(candidateUser.getEmail(), null, List.of(new SimpleGrantedAuthority("ROLE_USER")));
        attackerAuth = new UsernamePasswordAuthenticationToken(attackerUser.getEmail(), null, List.of(new SimpleGrantedAuthority("ROLE_USER")));
        companyOwnerAuth = new UsernamePasswordAuthenticationToken(companyOwnerUser.getEmail(), null, List.of(new SimpleGrantedAuthority("ROLE_USER")));

        when(billingOwnershipGuard.resolvePrincipal(candidateAuth)).thenReturn(candidateUser);
        when(billingOwnershipGuard.resolvePrincipal(attackerAuth)).thenReturn(attackerUser);
        when(billingOwnershipGuard.resolvePrincipal(companyOwnerAuth)).thenReturn(companyOwnerUser);

        when(billingOwnershipGuard.isPlatformAdmin(any())).thenReturn(false);

        // Accounts
        candidateAccount = BillingAccountEntity.builder()
                .id(11L)
                .userId(101L)
                .accountType(BillingAccountType.INDIVIDUAL)
                .build();

        companyAccount = BillingAccountEntity.builder()
                .id(22L)
                .companyId(500L)
                .accountType(BillingAccountType.COMPANY)
                .build();

        when(billingAccountRepository.findByUserIdAndAccountType(101L, BillingAccountType.INDIVIDUAL)).thenReturn(Optional.of(candidateAccount));
        when(billingAccountRepository.findByCompanyIdAndAccountType(500L, BillingAccountType.COMPANY)).thenReturn(Optional.of(companyAccount));

        // Subscriptions
        candidateSub = SubscriptionEntity.builder()
                .id(1001L)
                .billingAccountId(11L)
                .userId(101L)
                .status(SubscriptionStatus.IN_GRACE_PERIOD)
                .gracePeriodEndDate(LocalDateTime.now().plusDays(5))
                .build();

        companySub = SubscriptionEntity.builder()
                .id(2002L)
                .billingAccountId(22L)
                .companyId(500L)
                .status(SubscriptionStatus.IN_GRACE_PERIOD)
                .gracePeriodEndDate(LocalDateTime.now().plusDays(6))
                .build();

        when(subscriptionRepository.findActiveByBillingAccountId(11L)).thenReturn(Optional.of(candidateSub));
        when(subscriptionRepository.findByUserId(101L)).thenReturn(List.of(candidateSub));

        when(subscriptionRepository.findActiveByBillingAccountId(22L)).thenReturn(Optional.of(companySub));
        when(subscriptionRepository.findByCompanyId(500L)).thenReturn(List.of(companySub));

        // Recovery Cases
        candidateCase = PaymentRecoveryCaseEntity.builder()
                .id(901L)
                .recoveryCaseRef("REC-CASE-101")
                .subscriptionId(1001L)
                .billingAccountId(11L)
                .customerId(101L)
                .customerType(PlanAudience.INDIVIDUAL_USER)
                .status(RecoveryStatus.OPEN)
                .failureCategory(PaymentFailureCategory.CONFIRMED_PAYMENT_DECLINED)
                .amount(new BigDecimal("499.00"))
                .currency("INR")
                .attemptCount(1)
                .maxAttempts(3)
                .firstFailedAt(LocalDateTime.now().minusDays(1))
                .recoveryDeadline(LocalDateTime.now().plusDays(6))
                .gracePeriodEndDate(LocalDateTime.now().plusDays(5))
                .customerSafeMessage("Card was declined by issuing bank.")
                .provider(PaymentProviderType.RAZORPAY)
                .build();

        companyCase = PaymentRecoveryCaseEntity.builder()
                .id(902L)
                .recoveryCaseRef("REC-CASE-500")
                .subscriptionId(2002L)
                .billingAccountId(22L)
                .customerId(500L)
                .customerType(PlanAudience.COMPANY)
                .status(RecoveryStatus.OPEN)
                .failureCategory(PaymentFailureCategory.INSUFFICIENT_FUNDS)
                .amount(new BigDecimal("4999.00"))
                .currency("INR")
                .attemptCount(1)
                .maxAttempts(3)
                .firstFailedAt(LocalDateTime.now().minusDays(1))
                .recoveryDeadline(LocalDateTime.now().plusDays(7))
                .gracePeriodEndDate(LocalDateTime.now().plusDays(6))
                .customerSafeMessage("Insufficient funds in corporate debit account.")
                .provider(PaymentProviderType.RAZORPAY)
                .build();

        unknownOutcomeCase = PaymentRecoveryCaseEntity.builder()
                .id(903L)
                .recoveryCaseRef("REC-CASE-TIMEOUT")
                .subscriptionId(1001L)
                .billingAccountId(11L)
                .customerId(101L)
                .customerType(PlanAudience.INDIVIDUAL_USER)
                .status(RecoveryStatus.OUTCOME_PENDING)
                .failureCategory(PaymentFailureCategory.UNKNOWN_PAYMENT_OUTCOME)
                .amount(new BigDecimal("499.00"))
                .currency("INR")
                .attemptCount(1)
                .maxAttempts(3)
                .firstFailedAt(LocalDateTime.now().minusMinutes(30))
                .recoveryDeadline(LocalDateTime.now().plusDays(7))
                .gracePeriodEndDate(LocalDateTime.now().plusDays(5))
                .providerOrderId("order_live_9981")
                .providerPaymentId("pay_live_timeout_123")
                .customerSafeMessage("Payment confirmation is pending with your financial institution.")
                .provider(PaymentProviderType.RAZORPAY)
                .build();

        when(recoveryService.getCaseById(901L)).thenReturn(candidateCase);
        when(recoveryService.getCaseById(902L)).thenReturn(companyCase);
        when(recoveryService.getCaseById(903L)).thenReturn(unknownOutcomeCase);

        when(paymentProviderRegistry.getAdapter(PaymentProviderType.RAZORPAY)).thenReturn(paymentProviderAdapter);
    }

    @Test
    @DisplayName("Scenario A: Recoverable decline — Customer manual retry succeeds and case marks resolved")
    void scenarioA_recoverableDecline_customerRetrySucceeds_caseResolved() {
        PaymentRecoveryCaseEntity recoveredCase = PaymentRecoveryCaseEntity.builder()
                .id(901L)
                .recoveryCaseRef("REC-CASE-101")
                .subscriptionId(1001L)
                .customerId(101L)
                .customerType(PlanAudience.INDIVIDUAL_USER)
                .status(RecoveryStatus.RECOVERED)
                .amount(new BigDecimal("499.00"))
                .attemptCount(2)
                .maxAttempts(3)
                .customerSafeMessage("Payment successfully recovered. Subscription is active.")
                .build();

        when(recoveryService.customerRetry(eq(901L), eq(101L), eq(candidateUser.getEmail()))).thenReturn(recoveredCase);

        ResponseEntity<ApiResponse<PaymentRecoveryCaseDto>> response = dunningCustomerController.retryRecoveryCase(
                901L, null, candidateAuth
        );

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getData().getStatus()).isEqualTo("RECOVERED");
        assertThat(response.getBody().getData().getAttemptCount()).isEqualTo(2);

        verify(recoveryService, times(1)).customerRetry(901L, 101L, candidateUser.getEmail());
    }

    @Test
    @DisplayName("Scenario B: Unknown payment outcome — Status check reconciles with provider without duplicate charge")
    void scenarioB_unknownPaymentOutcome_timeout_preventsBlindRetry_checkStatusReconciles() {
        // Provider status query returns SUCCEEDED
        PaymentStatusResult statusResult = PaymentStatusResult.builder()
                .providerOrderId("order_live_9981")
                .providerPaymentId("pay_live_timeout_123")
                .status(PaymentNormalizedStatus.SUCCEEDED)
                .amount(new BigDecimal("499.00"))
                .currency("INR")
                .build();

        when(paymentProviderAdapter.getPaymentStatus("order_live_9981", "pay_live_timeout_123")).thenReturn(statusResult);

        PaymentRecoveryCaseEntity reconciledCase = PaymentRecoveryCaseEntity.builder()
                .id(903L)
                .recoveryCaseRef("REC-CASE-TIMEOUT")
                .subscriptionId(1001L)
                .customerId(101L)
                .customerType(PlanAudience.INDIVIDUAL_USER)
                .status(RecoveryStatus.RECOVERED)
                .amount(new BigDecimal("499.00"))
                .customerSafeMessage("Payment verified and reconciled. Subscription active.")
                .build();

        when(recoveryService.reconcileCase(eq(903L), eq("MARK_PAID"), eq("pay_live_timeout_123"), anyString(), eq(candidateUser.getEmail())))
                .thenReturn(reconciledCase);

        ResponseEntity<ApiResponse<PaymentRecoveryCaseDto>> response = dunningCustomerController.checkRecoveryStatus(
                903L, candidateAuth
        );

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getData().getStatus()).isEqualTo("RECOVERED");

        // Verified that reconcileCase was called and NO customerRetry second charge was made
        verify(recoveryService, times(1)).reconcileCase(eq(903L), eq("MARK_PAID"), eq("pay_live_timeout_123"), anyString(), eq(candidateUser.getEmail()));
        verify(recoveryService, never()).customerRetry(anyLong(), anyLong(), anyString());
    }

    @Test
    @DisplayName("Scenario C: Idempotent & Cooldown rate limit — Immediate retry blocked if policy rejects")
    void scenarioC_cooldownAndRateLimiting_preventDuplicateAndSpamRetries() {
        when(recoveryService.customerRetry(eq(901L), eq(101L), eq(candidateUser.getEmail())))
                .thenThrow(new IllegalStateException("Immediate retry is not allowed at this time. Please wait for the cooldown window or update your payment method."));

        IllegalStateException ex = assertThrows(IllegalStateException.class, () ->
                dunningCustomerController.retryRecoveryCase(901L, null, candidateAuth)
        );

        assertThat(ex.getMessage()).contains("cooldown window");
    }

    @Test
    @DisplayName("Payment-method recovery rejects an empty request before invoking the recovery service")
    void paymentMethodRecoveryRejectsEmptyInstrument() {
        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class, () ->
                dunningCustomerController.updatePaymentMethodAndRetry(901L, new CustomerRetryRequest(), candidateAuth)
        );

        assertThat(ex.getMessage()).contains("tokenized payment method or mandate ID");
        verify(recoveryService, never()).updatePaymentMethodAndRetry(anyLong(), anyLong(), any(), any(), any());
    }

    @Test
    @DisplayName("Scenario D: Multi-tenant isolation & IDOR defense — User cannot access or retry another customer's case")
    void scenarioD_tenantIsolation_userCannotAccessOrRetryAnotherCustomersCase() {
        // Attacker attempts to view candidate's recovery case details
        SecurityException viewEx = assertThrows(SecurityException.class, () ->
                dunningCustomerController.getRecoveryCaseDetails(901L, attackerAuth)
        );
        assertThat(viewEx.getMessage()).contains("Access denied");

        // Attacker attempts to view candidate's recovery attempts history
        SecurityException histEx = assertThrows(SecurityException.class, () ->
                dunningCustomerController.getRecoveryAttempts(901L, attackerAuth)
        );
        assertThat(histEx.getMessage()).contains("Access denied");

        // Attacker attempts to initiate retry on candidate's recovery case
        SecurityException retryEx = assertThrows(SecurityException.class, () ->
                dunningCustomerController.retryRecoveryCase(901L, null, attackerAuth)
        );
        assertThat(retryEx.getMessage()).contains("Access denied");

        // Verify recovery service was never called on behalf of attacker
        verify(recoveryService, never()).customerRetry(anyLong(), anyLong(), anyString());
    }

    @Test
    @DisplayName("Scenario E: Recovery exhausted — Maximum retry attempts reached and terminal state displayed")
    void scenarioE_recoveryExhausted_maxAttemptsReached_transitionsToFinalFailure() {
        PaymentRecoveryCaseEntity exhaustedCase = PaymentRecoveryCaseEntity.builder()
                .id(904L)
                .recoveryCaseRef("REC-CASE-EXHAUSTED")
                .subscriptionId(1001L)
                .customerId(101L)
                .customerType(PlanAudience.INDIVIDUAL_USER)
                .status(RecoveryStatus.FINAL_FAILURE)
                .failureCategory(PaymentFailureCategory.CONFIRMED_PAYMENT_DECLINED)
                .attemptCount(3)
                .maxAttempts(3)
                .customerSafeMessage("All retry attempts exhausted. Subscription is past due.")
                .build();

        when(recoveryService.getCaseById(904L)).thenReturn(exhaustedCase);

        ResponseEntity<ApiResponse<PaymentRecoveryCaseDto>> response = dunningCustomerController.getRecoveryCaseDetails(
                904L, candidateAuth
        );

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getData().getStatus()).isEqualTo("FINAL_FAILURE");
        assertThat(response.getBody().getData().getAttemptCount()).isEqualTo(3);
        assertThat(response.getBody().getData().getMaxAttempts()).isEqualTo(3);
    }

    @Test
    @DisplayName("Scenario F: Grace period & subscription status coordination — Displays active grace period deadlines")
    void scenarioF_gracePeriodAndSubscriptionCancellation_preservesLifecycle() {
        CustomerRecoverySummaryDto summaryDto = CustomerRecoverySummaryDto.builder()
                .hasActiveRecoveryCase(true)
                .recoveryCaseId(901L)
                .recoveryCaseRef("REC-CASE-101")
                .subscriptionId(1001L)
                .status("OPEN")
                .failureCategory("CONFIRMED_PAYMENT_DECLINED")
                .customerSafeMessage("Card was declined by issuing bank.")
                .amount(new BigDecimal("499.00"))
                .currency("INR")
                .attemptCount(1)
                .maxAttempts(3)
                .attemptsRemaining(2)
                .gracePeriodEndDate(LocalDateTime.now().plusDays(5))
                .canRetryNow(true)
                .build();

        when(recoveryService.getCustomerSummary(1001L, 101L)).thenReturn(summaryDto);

        ResponseEntity<ApiResponse<CustomerRecoverySummaryDto>> response = dunningCustomerController.getActiveRecoveryCase(candidateAuth);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        CustomerRecoverySummaryDto data = response.getBody().getData();
        assertThat(data.isHasActiveRecoveryCase()).isTrue();
        assertThat(data.getAttemptsRemaining()).isEqualTo(2);
        assertThat(data.isCanRetryNow()).isTrue();
        assertThat(data.getGracePeriodEndDate()).isNotNull();
    }

    @Test
    @DisplayName("Scenario G: Company organization recovery — Allowed for Company Owner, blocked for unauthorized user")
    void scenarioG_companyOrganizationRecovery_permittedForOwnerAndAdmin_forbiddenForNonMember() {
        // Company Owner accessing company recovery case: assertCompanyAccess passes
        doNothing().when(billingOwnershipGuard).assertCompanyAccess(companyOwnerAuth, 500L);

        CustomerRecoverySummaryDto companySummary = CustomerRecoverySummaryDto.builder()
                .hasActiveRecoveryCase(true)
                .recoveryCaseId(902L)
                .subscriptionId(2002L)
                .status("OPEN")
                .amount(new BigDecimal("4999.00"))
                .currency("INR")
                .canRetryNow(true)
                .build();

        when(recoveryService.getCustomerSummary(2002L, 500L)).thenReturn(companySummary);

        ResponseEntity<ApiResponse<CustomerRecoverySummaryDto>> response = dunningCustomerController.getActiveRecoveryCase(
                500L, companyOwnerAuth
        );

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getData().getRecoveryCaseId()).isEqualTo(902L);
        assertThat(response.getBody().getData().getAmount()).isEqualByComparingTo("4999.00");

        // Attacker attempting to access company 500's recovery case: assertCompanyBillingPermission throws TenantAccessViolationException
        doThrow(new TenantAccessViolationException("Access denied: You are not an active member of this company"))
                .when(billingOwnershipGuard).assertCompanyBillingPermission(eq(attackerAuth), eq(500L), any());

        TenantAccessViolationException ex = assertThrows(TenantAccessViolationException.class, () ->
                dunningCustomerController.getActiveRecoveryCase(500L, attackerAuth)
        );
        assertThat(ex.getMessage()).contains("You are not an active member");

        // Attacker attempting to view company recovery case details directly
        TenantAccessViolationException directEx = assertThrows(TenantAccessViolationException.class, () ->
                dunningCustomerController.getRecoveryCaseDetails(902L, attackerAuth)
        );
        assertThat(directEx.getMessage()).contains("You are not an active member");
    }

    @Test
    @DisplayName("Scenario H: Payment method update & retry — Updates token and re-evaluates retry attempt")
    void scenarioH_paymentMethodUpdateAndRetry_updatesTokenAndReevaluates() {
        CustomerRetryRequest request = new CustomerRetryRequest();
        request.setPaymentMethodToken("tok_live_visa_4242");
        request.setMandateId("man_live_debit_9901");

        PaymentRecoveryCaseEntity updatedCase = PaymentRecoveryCaseEntity.builder()
                .id(901L)
                .recoveryCaseRef("REC-CASE-101")
                .subscriptionId(1001L)
                .customerId(101L)
                .customerType(PlanAudience.INDIVIDUAL_USER)
                .status(RecoveryStatus.RECOVERED)
                .amount(new BigDecimal("499.00"))
                .attemptCount(2)
                .customerSafeMessage("Payment successfully recovered. Subscription is active.")
                .build();

        when(recoveryService.updatePaymentMethodAndRetry(
                eq(901L), eq(101L), eq("tok_live_visa_4242"), eq("man_live_debit_9901"), eq(candidateUser.getEmail())
        )).thenReturn(updatedCase);

        ResponseEntity<ApiResponse<PaymentRecoveryCaseDto>> response = dunningCustomerController.updatePaymentMethodAndRetry(
                901L, request, candidateAuth
        );

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getData().getStatus()).isEqualTo("RECOVERED");

        verify(recoveryService, times(1)).updatePaymentMethodAndRetry(
                901L, 101L, "tok_live_visa_4242", "man_live_debit_9901", candidateUser.getEmail()
        );
    }
}
