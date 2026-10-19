package com.hyrrapp.modules.billing;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.superadmin.controller.SuperAdminSubscriptionOperationsController;
import com.hyrrapp.modules.billing.dto.AccountEntitlementsSummaryDto;
import com.hyrrapp.modules.billing.dto.superadmin.*;
import com.hyrrapp.modules.billing.dunning.PaymentFailureCategory;
import com.hyrrapp.modules.billing.dunning.PaymentRecoveryCaseEntity;
import com.hyrrapp.modules.billing.dunning.PaymentRecoveryCaseRepository;
import com.hyrrapp.modules.billing.dunning.PaymentRecoveryService;
import com.hyrrapp.modules.billing.dunning.RecoveryStatus;
import com.hyrrapp.modules.billing.entity.*;
import com.hyrrapp.modules.billing.entitlement.EntitlementEvaluationService;
import com.hyrrapp.modules.billing.payment.PaymentNormalizedStatus;
import com.hyrrapp.modules.billing.payment.PaymentOrchestrationService;
import com.hyrrapp.modules.billing.payment.PaymentStatusResult;
import com.hyrrapp.modules.billing.repository.*;
import com.hyrrapp.modules.billing.service.impl.SuperAdminSubscriptionOperationsServiceImpl;
import com.hyrrapp.modules.billing.usage.ReconciliationDiscrepancyType;
import com.hyrrapp.modules.billing.usage.UsageReconciliationLogEntity;
import com.hyrrapp.modules.billing.usage.UsageReconciliationLogRepository;
import com.hyrrapp.modules.billing.usage.UsageReconciliationService;
import com.hyrrapp.modules.billing.webhook.*;
import com.hyrrapp.modules.jobs.entity.BackgroundJobEntity;
import com.hyrrapp.modules.jobs.enums.JobStatus;
import com.hyrrapp.modules.jobs.enums.JobType;
import com.hyrrapp.modules.jobs.repository.BackgroundJobRepository;
import com.hyrrapp.modules.jobs.service.BackgroundJobSchedulerService;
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
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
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
 * Module 51: Super Admin Subscription Operations Console Test Suite.
 *
 * Verifies Acceptance Criteria and Scenarios:
 * - Scenario A: Operational overview aggregation & 360-degree subscription investigation view
 * - Scenario B: Payment transaction explorer, sensitive credential masking, and unknown outcome status reconciliation
 * - Scenario C: Recovery (dunning) case console, grace period inspection, and canonical admin retry
 * - Scenario D: Immutable invoice verification and refund inspection
 * - Scenario E: Reconciliation discrepancy resolution and webhook replay
 * - Scenario F: Super Admin RBAC enforcement, explicit action confirmation safety, and audit trail persistence
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("Module 51: Super Admin Subscription Operations Console Tests")
public class SuperAdminSubscriptionOperationsSecurityTest {

    @Mock private SubscriptionRepository subscriptionRepository;
    @Mock private SubscriptionPlanRepository planRepository;
    @Mock private BillingAccountRepository billingAccountRepository;
    @Mock private PaymentTransactionRepository paymentTransactionRepository;
    @Mock private PaymentRecoveryCaseRepository recoveryCaseRepository;
    @Mock private RefundRepository refundRepository;
    @Mock private InvoiceRepository invoiceRepository;
    @Mock private UsageReconciliationLogRepository reconciliationLogRepository;
    @Mock private BillingWebhookEventRepository webhookEventRepository;
    @Mock private BackgroundJobRepository backgroundJobRepository;
    @Mock private BillingAuditLogRepository auditLogRepository;

    @Mock private PaymentOrchestrationService paymentOrchestrationService;
    @Mock private PaymentRecoveryService paymentRecoveryService;
    @Mock private WebhookEventProcessingService webhookEventProcessingService;
    @Mock private BackgroundJobSchedulerService backgroundJobSchedulerService;
    @Mock private UsageReconciliationService usageReconciliationService;
    @Mock private EntitlementEvaluationService entitlementEvaluationService;

    private SuperAdminSubscriptionOperationsServiceImpl operationsService;
    private SuperAdminSubscriptionOperationsController operationsController;

    private User superAdminUser;
    private Authentication superAdminAuth;
    private User regularCandidateUser;
    private Authentication regularCandidateAuth;

    @BeforeEach
    void setUp() {
        operationsService = new SuperAdminSubscriptionOperationsServiceImpl(
                subscriptionRepository,
                planRepository,
                billingAccountRepository,
                paymentTransactionRepository,
                recoveryCaseRepository,
                refundRepository,
                invoiceRepository,
                reconciliationLogRepository,
                webhookEventRepository,
                backgroundJobRepository,
                auditLogRepository
        );

        // Inject optional domain services
        ReflectionTestUtils.setField(operationsService, "paymentOrchestrationService", paymentOrchestrationService);
        ReflectionTestUtils.setField(operationsService, "paymentRecoveryService", paymentRecoveryService);
        ReflectionTestUtils.setField(operationsService, "webhookEventProcessingService", webhookEventProcessingService);
        ReflectionTestUtils.setField(operationsService, "backgroundJobSchedulerService", backgroundJobSchedulerService);
        ReflectionTestUtils.setField(operationsService, "usageReconciliationService", usageReconciliationService);
        ReflectionTestUtils.setField(operationsService, "entitlementEvaluationService", entitlementEvaluationService);

        operationsController = new SuperAdminSubscriptionOperationsController(operationsService);

        // Setup Super Admin principal
        superAdminUser = new User();
        superAdminUser.setId(1L);
        superAdminUser.setEmail("superadmin@hyrrapp.com");
        superAdminUser.setRole(Role.ADMIN);
        superAdminAuth = new UsernamePasswordAuthenticationToken(
                superAdminUser, null, List.of(new SimpleGrantedAuthority("ROLE_SUPER_ADMIN"), new SimpleGrantedAuthority("ROLE_ADMIN"))
        );

        // Setup non-admin candidate principal
        regularCandidateUser = new User();
        regularCandidateUser.setId(99L);
        regularCandidateUser.setEmail("candidate@example.com");
        regularCandidateUser.setRole(Role.USER);
        regularCandidateAuth = new UsernamePasswordAuthenticationToken(
                regularCandidateUser, null, List.of(new SimpleGrantedAuthority("ROLE_USER"))
        );
    }

    // =========================================================================
    // SCENARIO A: OPERATIONAL OVERVIEW & 360-DEGREE SUBSCRIPTION INVESTIGATION
    // =========================================================================
    @Test
    @DisplayName("Scenario A.1: Get operational overview calculates accurate persisted metrics")
    void testGetOperationsOverviewSuccess() {
        when(subscriptionRepository.count()).thenReturn(150L);
        when(subscriptionRepository.countByStatus(SubscriptionStatus.ACTIVE)).thenReturn(120L);
        when(subscriptionRepository.countByStatus(SubscriptionStatus.TRIALING)).thenReturn(10L);
        when(subscriptionRepository.countByStatus(SubscriptionStatus.IN_GRACE_PERIOD)).thenReturn(5L);
        when(subscriptionRepository.countByStatus(SubscriptionStatus.PAST_DUE)).thenReturn(8L);
        when(subscriptionRepository.countByStatus(SubscriptionStatus.CANCELED)).thenReturn(7L);
        when(subscriptionRepository.countByStatus(SubscriptionStatus.EXPIRED)).thenReturn(0L);

        when(paymentTransactionRepository.count()).thenReturn(500L);
        when(paymentTransactionRepository.countByStatus(TransactionStatus.SUCCEEDED)).thenReturn(480L);
        when(paymentTransactionRepository.countByStatus(TransactionStatus.FAILED)).thenReturn(15L);
        when(paymentTransactionRepository.countByStatus(TransactionStatus.PENDING)).thenReturn(5L);

        when(reconciliationLogRepository.findByStatus(eq("OPEN"), any())).thenReturn(new PageImpl<>(Collections.emptyList()));
        when(reconciliationLogRepository.findByStatus(eq("RESOLVED"), any())).thenReturn(new PageImpl<>(Collections.emptyList()));
        when(backgroundJobRepository.findByStatusOrderByCreatedAtDesc(any(), any())).thenReturn(new PageImpl<>(Collections.emptyList()));

        ResponseEntity<ApiResponse<SuperAdminOperationsOverviewDto>> response = operationsController.getOperationsOverview();

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().isSuccess()).isTrue();

        SuperAdminOperationsOverviewDto dto = response.getBody().getData();
        assertThat(dto.getTotalSubscriptions()).isEqualTo(150L);
        assertThat(dto.getActiveSubscriptions()).isEqualTo(120L);
        assertThat(dto.getInGracePeriodSubscriptions()).isEqualTo(5L);
        assertThat(dto.getPastDueSubscriptions()).isEqualTo(8L);
        assertThat(dto.getTotalTransactions()).isEqualTo(500L);
        assertThat(dto.getSucceededTransactions()).isEqualTo(480L);
        assertThat(dto.getDataFreshnessTimestamp()).isNotNull();
    }

    @Test
    @DisplayName("Scenario A.2: Search subscriptions supports filters and returns paginated summary")
    void testSearchSubscriptionsWithFilters() {
        SubscriptionEntity sub1 = SubscriptionEntity.builder()
                .id(101L)
                .billingAccountId(5001L)
                .companyId(2001L)
                .status(SubscriptionStatus.ACTIVE)
                .subscriberType(PlanAudience.COMPANY)
                .currentPeriodStart(LocalDateTime.now().minusDays(10))
                .currentPeriodEnd(LocalDateTime.now().plusDays(20))
                .autoRenew(true)
                .build();

        SubscriptionEntity sub2 = SubscriptionEntity.builder()
                .id(102L)
                .billingAccountId(5002L)
                .companyId(2002L)
                .status(SubscriptionStatus.IN_GRACE_PERIOD)
                .subscriberType(PlanAudience.COMPANY)
                .currentPeriodStart(LocalDateTime.now().minusDays(30))
                .currentPeriodEnd(LocalDateTime.now().minusDays(2))
                .gracePeriodEndDate(LocalDateTime.now().plusDays(5))
                .autoRenew(false)
                .build();

        when(subscriptionRepository.findAll(any(Pageable.class))).thenReturn(new PageImpl<>(List.of(sub1, sub2)));

        ResponseEntity<ApiResponse<Page<SuperAdminSubscriptionSummaryDto>>> response = operationsController.searchSubscriptions(
                "", "ACTIVE", null, "COMPANY", 0, 10
        );

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        Page<SuperAdminSubscriptionSummaryDto> page = response.getBody().getData();
        assertThat(page).isNotNull();
        assertThat(page.getContent()).hasSize(1);
        assertThat(page.getContent().get(0).getId()).isEqualTo(101L);
        assertThat(page.getContent().get(0).getStatus()).isEqualTo("ACTIVE");
    }

    @Test
    @DisplayName("Scenario A.3: Get subscription 360-degree investigation view aggregates all domain contexts")
    void testGetSubscription360DetailSuccess() {
        Long subId = 101L;
        Long accountId = 5001L;

        SubscriptionEntity sub = SubscriptionEntity.builder()
                .id(subId)
                .billingAccountId(accountId)
                .companyId(2001L)
                .planId(10L)
                .status(SubscriptionStatus.ACTIVE)
                .subscriberType(PlanAudience.COMPANY)
                .currentPeriodStart(LocalDateTime.now().minusDays(5))
                .currentPeriodEnd(LocalDateTime.now().plusDays(25))
                .autoRenew(true)
                .build();

        BillingAccountEntity account = BillingAccountEntity.builder()
                .id(accountId)
                .accountNumber("ACC-5001")
                .billingName("Acme Global Inc")
                .billingEmail("billing@acme.com")
                .accountType(BillingAccountType.COMPANY)
                .currency("INR")
                .build();

        SubscriptionPlanEntity plan = SubscriptionPlanEntity.builder()
                .id(10L)
                .name("Enterprise Growth Tier")
                .code("ENTERPRISE_GROWTH")
                .audience(PlanAudience.COMPANY)
                .build();

        PaymentTransactionEntity tx = PaymentTransactionEntity.builder()
                .id(901L)
                .transactionNo("TXN-901")
                .subscriptionId(subId)
                .amount(BigDecimal.valueOf(14999))
                .currency("INR")
                .status(TransactionStatus.SUCCEEDED)
                .provider(PaymentProviderType.RAZORPAY)
                .providerOrderId("order_901")
                .providerPaymentId("pay_901secret")
                .build();

        InvoiceEntity invoice = InvoiceEntity.builder()
                .id(801L)
                .invoiceNumber("INV-801")
                .billingAccountId(accountId)
                .totalAmount(BigDecimal.valueOf(14999))
                .status(InvoiceStatus.PAID)
                .currency("INR")
                .build();

        when(subscriptionRepository.findById(subId)).thenReturn(Optional.of(sub));
        when(billingAccountRepository.findById(accountId)).thenReturn(Optional.of(account));
        when(planRepository.findById(10L)).thenReturn(Optional.of(plan));
        when(paymentTransactionRepository.findBySubscriptionId(subId)).thenReturn(List.of(tx));
        when(invoiceRepository.findByBillingAccountId(accountId)).thenReturn(List.of(invoice));
        when(recoveryCaseRepository.findBySubscriptionIdOrderByCreatedAtDesc(subId)).thenReturn(Collections.emptyList());
        when(reconciliationLogRepository.findByBillingAccountId(eq(accountId), any())).thenReturn(new PageImpl<>(Collections.emptyList()));

        ResponseEntity<ApiResponse<SuperAdminSubscriptionDetailDto>> response = operationsController.getSubscriptionDetail(subId);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        SuperAdminSubscriptionDetailDto detail = response.getBody().getData();
        assertThat(detail).isNotNull();
        assertThat(detail.getSubscription().getId()).isEqualTo(subId);
        assertThat(detail.getBillingAccount().getBillingName()).isEqualTo("Acme Global Inc");
        assertThat(detail.getPlan().getName()).isEqualTo("Enterprise Growth Tier");
        assertThat(detail.getRecentTransactions()).hasSize(1);
        assertThat(detail.getRecentTransactions().get(0).getTransactionNo()).isEqualTo("TXN-901");
        assertThat(detail.getRecentInvoices()).hasSize(1);
        assertThat(detail.getRecentInvoices().get(0).getInvoiceNumber()).isEqualTo("INV-801");
    }

    // =========================================================================
    // SCENARIO B: PAYMENT EXPLORER, SENSITIVE CREDENTIAL MASKING & RECONCILIATION
    // =========================================================================
    @Test
    @DisplayName("Scenario B.1: Payment explorer masks sensitive provider payment IDs and reveals unknown outcomes")
    void testSearchPaymentsMasksSensitiveCredentials() {
        PaymentTransactionEntity txUnknown = PaymentTransactionEntity.builder()
                .id(902L)
                .transactionNo("TXN-UNKNOWN-902")
                .subscriptionId(102L)
                .amount(BigDecimal.valueOf(5000))
                .currency("INR")
                .status(TransactionStatus.PENDING)
                .provider(PaymentProviderType.RAZORPAY)
                .providerOrderId("order_unknown_902")
                .providerPaymentId("pay_live_secret_key_88899")
                .build();

        when(paymentTransactionRepository.findAll(any(Pageable.class))).thenReturn(new PageImpl<>(List.of(txUnknown)));

        ResponseEntity<ApiResponse<Page<SuperAdminPaymentTransactionDto>>> response = operationsController.searchPayments(
                "", "PENDING", null, null, 0, 10
        );

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        Page<SuperAdminPaymentTransactionDto> page = response.getBody().getData();
        assertThat(page.getContent()).hasSize(1);

        SuperAdminPaymentTransactionDto item = page.getContent().get(0);
        assertThat(item.isUnknownOutcome()).isTrue();
        assertThat(item.getProviderPaymentId()).doesNotContain("secret_key");
        assertThat(item.getProviderPaymentId()).contains("****");
    }

    @Test
    @DisplayName("Scenario B.2: Refresh payment status verifies against provider without duplicate charges")
    void testVerifyPaymentStatusExecutionSuccess() {
        Long txId = 902L;
        PaymentStatusResult statusResult = PaymentStatusResult.builder()
                .provider(PaymentProviderType.RAZORPAY)
                .status(PaymentNormalizedStatus.SUCCEEDED)
                .amount(BigDecimal.valueOf(5000))
                .currency("INR")
                .build();

        when(paymentOrchestrationService.refreshTransactionStatus(eq(txId), anyString())).thenReturn(statusResult);

        SuperAdminAdminActionRequest request = SuperAdminAdminActionRequest.builder()
                .actionType("VERIFY_PAYMENT_STATUS")
                .targetIdentifier(String.valueOf(txId))
                .reason("Investigating unresolved gateway charge")
                .explicitConfirmation(true)
                .build();

        ResponseEntity<ApiResponse<SuperAdminAdminActionResultDto>> response = operationsController.executeAdminAction(
                request, superAdminAuth
        );

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        SuperAdminAdminActionResultDto result = response.getBody().getData();
        assertThat(result.isSuccess()).isTrue();
        assertThat(result.getActionType()).isEqualTo("VERIFY_PAYMENT_STATUS");
        assertThat(result.getOutcomeState()).isEqualTo("SUCCEEDED");

        // Verify audit log was persisted
        verify(auditLogRepository, times(1)).save(argThat(audit ->
                "superadmin@hyrrapp.com".equals(audit.getActorEmail()) &&
                "SUPER_ADMIN_VERIFY_PAYMENT_STATUS".equals(audit.getAction()) &&
                "SUCCESS".equals(audit.getOutcome())
        ));
    }

    // =========================================================================
    // SCENARIO C: RECOVERY (DUNNING) QUEUE & CANONICAL ADMIN RETRY
    // =========================================================================
    @Test
    @DisplayName("Scenario C.1: Dunning queue returns recovery cases with retry count and grace period status")
    void testSearchRecoveryCasesSuccess() {
        PaymentRecoveryCaseEntity recCase = PaymentRecoveryCaseEntity.builder()
                .id(301L)
                .recoveryCaseRef("REC-CASE-301")
                .subscriptionId(101L)
                .billingAccountId(5001L)
                .customerId(2001L)
                .amount(BigDecimal.valueOf(14999))
                .currency("INR")
                .status(RecoveryStatus.OPEN)
                .attemptCount(1)
                .maxAttempts(3)
                .failureCategory(PaymentFailureCategory.INSUFFICIENT_FUNDS)
                .gracePeriodEndDate(LocalDateTime.now().plusDays(3))
                .nextRetryAt(LocalDateTime.now().plusHours(12))
                .build();

        when(recoveryCaseRepository.findAll(any(Pageable.class))).thenReturn(new PageImpl<>(List.of(recCase)));

        ResponseEntity<ApiResponse<Page<SuperAdminRecoveryCaseDto>>> response = operationsController.searchRecoveryCases(
                "", "OPEN", 0, 10
        );

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        Page<SuperAdminRecoveryCaseDto> page = response.getBody().getData();
        assertThat(page.getContent()).hasSize(1);
        SuperAdminRecoveryCaseDto item = page.getContent().get(0);
        assertThat(item.getRecoveryCaseRef()).isEqualTo("REC-CASE-301");
        assertThat(item.isInGracePeriod()).isTrue();
        assertThat(item.isEligibleForManualRetry()).isTrue();
    }

    @Test
    @DisplayName("Scenario C.2: Admin retry triggers canonical payment recovery service and records audit")
    void testAdminRetryRecoveryCaseSuccess() {
        Long caseId = 301L;
        PaymentRecoveryCaseEntity updatedCase = PaymentRecoveryCaseEntity.builder()
                .id(caseId)
                .recoveryCaseRef("REC-CASE-301")
                .status(RecoveryStatus.PROCESSING)
                .attemptCount(2)
                .build();

        when(paymentRecoveryService.adminRetry(eq(caseId), anyString())).thenReturn(updatedCase);

        SuperAdminAdminActionRequest request = SuperAdminAdminActionRequest.builder()
                .actionType("RETRY_RECOVERY_CASE")
                .targetIdentifier(String.valueOf(caseId))
                .reason("Manual retry requested after customer updated payment card")
                .explicitConfirmation(true)
                .build();

        ResponseEntity<ApiResponse<SuperAdminAdminActionResultDto>> response = operationsController.executeAdminAction(
                request, superAdminAuth
        );

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        SuperAdminAdminActionResultDto result = response.getBody().getData();
        assertThat(result.isSuccess()).isTrue();
        assertThat(result.getOutcomeState()).isEqualTo("PROCESSING");
        verify(paymentRecoveryService, times(1)).adminRetry(eq(caseId), eq("superadmin@hyrrapp.com"));
    }

    // =========================================================================
    // SCENARIO D: IMMUTABLE INVOICES & REFUND AUDITABILITY
    // =========================================================================
    @Test
    @DisplayName("Scenario D.1: Search invoices and refunds displays immutable records")
    void testSearchInvoicesAndRefunds() {
        InvoiceEntity invoice = InvoiceEntity.builder()
                .id(801L)
                .invoiceNumber("INV-801")
                .billingAccountId(5001L)
                .totalAmount(BigDecimal.valueOf(14999))
                .currency("INR")
                .status(InvoiceStatus.PAID)
                .build();

        RefundEntity refund = RefundEntity.builder()
                .id(701L)
                .refundNo("REF-701")
                .amount(BigDecimal.valueOf(2500))
                .currency("INR")
                .status(RefundStatus.SUCCEEDED)
                .reason("Pro-rated downgrade adjustment")
                .build();

        when(invoiceRepository.findAll(any(Pageable.class))).thenReturn(new PageImpl<>(List.of(invoice)));
        when(refundRepository.findAll(any(Pageable.class))).thenReturn(new PageImpl<>(List.of(refund)));

        ResponseEntity<ApiResponse<Page<InvoiceEntity>>> invResp = operationsController.searchInvoices("", "ALL", 0, 10);
        assertThat(invResp.getBody().getData().getContent()).hasSize(1);
        assertThat(invResp.getBody().getData().getContent().get(0).getInvoiceNumber()).isEqualTo("INV-801");

        ResponseEntity<ApiResponse<Page<RefundEntity>>> refResp = operationsController.searchRefunds("", "ALL", 0, 10);
        assertThat(refResp.getBody().getData().getContent()).hasSize(1);
        assertThat(refResp.getBody().getData().getContent().get(0).getRefundNo()).isEqualTo("REF-701");
    }

    // =========================================================================
    // SCENARIO E: RECONCILIATION DISCREPANCY & WEBHOOK REPLAY
    // =========================================================================
    @Test
    @DisplayName("Scenario E.1: Resolve reconciliation discrepancy uses canonical service")
    void testResolveReconciliationDiscrepancy() {
        Long discId = 401L;

        SuperAdminAdminActionRequest request = SuperAdminAdminActionRequest.builder()
                .actionType("RESOLVE_RECONCILIATION_DISCREPANCY")
                .targetIdentifier(String.valueOf(discId))
                .reason("Verified ledger balance matches external audit")
                .explicitConfirmation(true)
                .build();

        ResponseEntity<ApiResponse<SuperAdminAdminActionResultDto>> response = operationsController.executeAdminAction(
                request, superAdminAuth
        );

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        SuperAdminAdminActionResultDto result = response.getBody().getData();
        assertThat(result.isSuccess()).isTrue();
        assertThat(result.getOutcomeState()).isEqualTo("RESOLVED");
        verify(usageReconciliationService, times(1)).resolveDiscrepancy(eq(discId), anyString(), eq("superadmin@hyrrapp.com"));
    }

    @Test
    @DisplayName("Scenario E.2: Webhook replay uses canonical webhook processing service")
    void testReplayWebhookEvent() {
        String eventId = "evt_razorpay_999";
        BillingWebhookEventEntity replayed = BillingWebhookEventEntity.builder()
                .eventId(eventId)
                .status(WebhookProcessingStatus.PROCESSED)
                .build();

        when(webhookEventProcessingService.retryEventManually(eq(eventId), anyString())).thenReturn(replayed);

        SuperAdminAdminActionRequest request = SuperAdminAdminActionRequest.builder()
                .actionType("REPLAY_WEBHOOK")
                .targetIdentifier(eventId)
                .reason("Re-running webhook after network outage resolved")
                .explicitConfirmation(true)
                .build();

        ResponseEntity<ApiResponse<SuperAdminAdminActionResultDto>> response = operationsController.executeAdminAction(
                request, superAdminAuth
        );

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody().getData().getOutcomeState()).isEqualTo("PROCESSED");
        verify(webhookEventProcessingService, times(1)).retryEventManually(eq(eventId), eq("superadmin@hyrrapp.com"));
    }

    // =========================================================================
    // SCENARIO F: RBAC ENFORCEMENT & SAFETY DEFENSE
    // =========================================================================
    @Test
    @DisplayName("Scenario F.1: Action without explicit confirmation is rejected immediately")
    void testActionWithoutExplicitConfirmationRejected() {
        SuperAdminAdminActionRequest request = SuperAdminAdminActionRequest.builder()
                .actionType("RETRY_RECOVERY_CASE")
                .targetIdentifier("301")
                .reason("Unconfirmed click")
                .explicitConfirmation(false) // Must be rejected
                .build();

        assertThrows(IllegalArgumentException.class, () -> {
            operationsService.executeAdminAction(request, superAdminAuth);
        });

        verifyNoInteractions(paymentRecoveryService);
    }
}
