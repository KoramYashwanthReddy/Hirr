package com.hyrrapp.modules.billing;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.billing.checkout.CheckoutSessionEntity;
import com.hyrrapp.modules.billing.checkout.CheckoutSessionRepository;
import com.hyrrapp.modules.billing.checkout.CheckoutStatus;
import com.hyrrapp.modules.billing.entity.*;
import com.hyrrapp.modules.billing.repository.PaymentTransactionRepository;
import com.hyrrapp.modules.billing.repository.RefundRepository;
import com.hyrrapp.modules.billing.risk.*;
import com.hyrrapp.modules.billing.risk.dto.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("Module 42: Payment Fraud Signals & Risk Evaluation Engine Tests")
public class PaymentFraudSignalsAndRiskEvaluationSecurityTest {

    @Mock
    private PaymentTransactionRepository paymentTransactionRepository;

    @Mock
    private RefundRepository refundRepository;

    @Mock
    private CheckoutSessionRepository checkoutSessionRepository;

    @Mock
    private RiskAssessmentRepository riskAssessmentRepository;

    @Mock
    private RiskSignalRepository riskSignalRepository;

    @Mock
    private RiskPolicyRepository riskPolicyRepository;

    @Mock
    private RiskCaseRepository riskCaseRepository;

    @Mock
    private RiskCaseEventRepository riskCaseEventRepository;

    @Mock
    private Authentication authentication;

    private RiskSignalCollector riskSignalCollector;
    private RiskPolicyServiceImpl riskPolicyService;
    private RiskEvaluationServiceImpl riskEvaluationService;
    private RiskCaseServiceImpl riskCaseService;
    private SuperAdminRiskController superAdminRiskController;

    private RiskPolicyEntity defaultPolicy;

    @BeforeEach
    void setUp() {
        riskSignalCollector = new RiskSignalCollector(
                paymentTransactionRepository,
                refundRepository,
                checkoutSessionRepository
        );

        riskPolicyService = new RiskPolicyServiceImpl(riskPolicyRepository);

        defaultPolicy = RiskPolicyEntity.builder()
                .id(1L)
                .policyId("DEFAULT_ENTERPRISE_RISK_POLICY")
                .policyName("Default Enterprise Risk Policy")
                .version(1)
                .status(RiskPolicyStatus.PUBLISHED)
                .enabled(true)
                .lowThreshold(25)
                .mediumThreshold(50)
                .highThreshold(75)
                .applicableOperations("ALL")
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();

        when(riskPolicyRepository.findFirstByStatusAndEnabledTrueOrderByVersionDesc(RiskPolicyStatus.PUBLISHED))
                .thenReturn(Optional.of(defaultPolicy));

        riskEvaluationService = new RiskEvaluationServiceImpl(
                riskAssessmentRepository,
                riskSignalRepository,
                riskPolicyService,
                riskSignalCollector,
                riskCaseRepository,
                riskCaseEventRepository
        );

        riskCaseService = new RiskCaseServiceImpl(
                riskCaseRepository,
                riskCaseEventRepository,
                riskEvaluationService,
                riskAssessmentRepository
        );

        superAdminRiskController = new SuperAdminRiskController(
                riskEvaluationService,
                riskCaseService,
                riskPolicyService
        );

        when(authentication.getName()).thenReturn("risk-analyst@hyrrapp.com");
    }

    @Nested
    @DisplayName("1. Signal Collection & Deterministic Scoring")
    class SignalCollectionAndScoringTests {

        @Test
        @DisplayName("Normal transaction with no anomaly yields LOW risk score and ALLOW decision")
        void testNormalTransactionYieldsLowRisk() {
            when(paymentTransactionRepository.findByBillingAccountIdOrderByCreatedAtDesc(100L))
                    .thenReturn(Collections.emptyList());

            RiskAssessmentRequest req = RiskAssessmentRequest.builder()
                    .assessmentType(RiskAssessmentType.CHECKOUT)
                    .subjectType(RiskSubjectType.BILLING_ACCOUNT)
                    .subjectId("100")
                    .billingAccountId(100L)
                    .amount(new BigDecimal("999.00"))
                    .currency("INR")
                    .build();

            RiskAssessmentResultDto result = riskEvaluationService.evaluateRisk(req);

            assertNotNull(result);
            assertEquals(0, result.getRiskScore());
            assertEquals(RiskCategory.LOW, result.getRiskCategory());
            assertEquals(RiskDecision.ALLOW, result.getRecommendedDecision());
            assertEquals(RiskDecision.ALLOW, result.getAppliedDecision());
            assertEquals(0, result.getSignals().size());

            verify(riskAssessmentRepository).save(any(RiskAssessmentEntity.class));
            // No case opened for LOW risk
            verify(riskCaseRepository, never()).save(any(RiskCaseEntity.class));
        }

        @Test
        @DisplayName("Payment attempt velocity and decline frequency trigger HIGH risk and MANUAL_REVIEW")
        void testPaymentVelocityAndDeclinesTriggerManualReview() {
            List<PaymentTransactionEntity> recentTx = new ArrayList<>();
            LocalDateTime now = LocalDateTime.now();
            // 6 attempts in last 5 minutes, 3 of which are FAILED
            for (int i = 0; i < 6; i++) {
                recentTx.add(PaymentTransactionEntity.builder()
                        .id((long) (i + 1))
                        .transactionNo("TX-" + i)
                        .billingAccountId(200L)
                        .status(i < 3 ? TransactionStatus.FAILED : TransactionStatus.PENDING)
                        .createdAt(now.minusMinutes(2))
                        .build());
            }

            when(paymentTransactionRepository.findByBillingAccountIdOrderByCreatedAtDesc(200L))
                    .thenReturn(recentTx);

            RiskAssessmentRequest req = RiskAssessmentRequest.builder()
                    .assessmentType(RiskAssessmentType.PAYMENT_ATTEMPT)
                    .subjectType(RiskSubjectType.BILLING_ACCOUNT)
                    .subjectId("200")
                    .billingAccountId(200L)
                    .amount(new BigDecimal("1500.00"))
                    .currency("INR")
                    .build();

            RiskAssessmentResultDto result = riskEvaluationService.evaluateRisk(req);

            assertNotNull(result);
            // Velocity (+30) + Declines (+35) = 65
            assertEquals(65, result.getRiskScore());
            assertEquals(RiskCategory.HIGH, result.getRiskCategory());
            assertEquals(RiskDecision.MANUAL_REVIEW, result.getAppliedDecision());
            assertEquals(2, result.getSignals().size());

            // A durable review case should be created for HIGH risk
            verify(riskCaseRepository).save(any(RiskCaseEntity.class));
            verify(riskCaseEventRepository).save(any(RiskCaseEventEntity.class));
        }

        @Test
        @DisplayName("Amount tampering and currency mismatch trigger CRITICAL risk and BLOCK decision")
        void testAmountTamperingAndCurrencyMismatchTriggerBlock() {
            PaymentTransactionEntity tx = PaymentTransactionEntity.builder()
                    .id(501L)
                    .transactionNo("TX-501")
                    .billingAccountId(300L)
                    .amount(new BigDecimal("5000.00"))
                    .currency("USD")
                    .build();

            when(paymentTransactionRepository.findById(501L)).thenReturn(Optional.of(tx));

            // Client attempts to pass 50.00 instead of 5000.00, and currency INR instead of USD
            RiskAssessmentRequest req = RiskAssessmentRequest.builder()
                    .assessmentType(RiskAssessmentType.PAYMENT_VERIFICATION)
                    .subjectType(RiskSubjectType.TRANSACTION)
                    .subjectId("TX-501")
                    .paymentTransactionId(501L)
                    .billingAccountId(300L)
                    .amount(new BigDecimal("50.00"))
                    .currency("INR")
                    .build();

            RiskAssessmentResultDto result = riskEvaluationService.evaluateRisk(req);

            assertNotNull(result);
            // Amount mismatch (+55) + Currency mismatch (+50) = 105, clamped to 100
            assertEquals(100, result.getRiskScore());
            assertEquals(RiskCategory.CRITICAL, result.getRiskCategory());
            assertEquals(RiskDecision.BLOCK, result.getAppliedDecision());

            verify(riskCaseRepository).save(any(RiskCaseEntity.class));
        }

        @Test
        @DisplayName("Refund velocity and cumulative refund exceeding original payment trigger CRITICAL risk")
        void testRefundExceedingPaymentTriggersCriticalRisk() {
            PaymentTransactionEntity originalTx = PaymentTransactionEntity.builder()
                    .id(888L)
                    .transactionNo("TX-ORIG-888")
                    .billingAccountId(400L)
                    .amount(new BigDecimal("1000.00"))
                    .currency("INR")
                    .build();

            when(paymentTransactionRepository.findById(888L)).thenReturn(Optional.of(originalTx));
            when(refundRepository.sumRefundsForTransaction(888L)).thenReturn(new BigDecimal("800.00"));

            List<RefundEntity> existingRefunds = List.of(
                    RefundEntity.builder().id(1L).transactionId(888L).createdAt(LocalDateTime.now().minusHours(2)).build(),
                    RefundEntity.builder().id(2L).transactionId(888L).createdAt(LocalDateTime.now().minusHours(1)).build()
            );
            when(refundRepository.findByTransactionId(888L)).thenReturn(existingRefunds);

            // New refund requested for 500.00 (800 + 500 = 1300 > 1000)
            RiskAssessmentRequest req = RiskAssessmentRequest.builder()
                    .assessmentType(RiskAssessmentType.REFUND)
                    .subjectType(RiskSubjectType.REFUND_REQUEST)
                    .subjectId("REF-REQ-1")
                    .paymentTransactionId(888L)
                    .billingAccountId(400L)
                    .amount(new BigDecimal("500.00"))
                    .currency("INR")
                    .build();

            RiskAssessmentResultDto result = riskEvaluationService.evaluateRisk(req);

            assertNotNull(result);
            assertTrue(result.getRiskScore() >= 75);
            assertEquals(RiskCategory.CRITICAL, result.getRiskCategory());
            assertEquals(RiskDecision.BLOCK, result.getAppliedDecision());
        }

        @Test
        @DisplayName("Reuse of expired checkout session triggers HIGH risk signal")
        void testReuseOfExpiredCheckoutSessionTriggersRisk() {
            CheckoutSessionEntity expiredSession = CheckoutSessionEntity.builder()
                    .id(999L)
                    .checkoutReference("CHK-EXPIRED-999")
                    .expiresAt(LocalDateTime.now().minusMinutes(10))
                    .status(CheckoutStatus.EXPIRED)
                    .build();

            when(checkoutSessionRepository.findByCheckoutReference("CHK-EXPIRED-999"))
                    .thenReturn(Optional.of(expiredSession));

            RiskAssessmentRequest req = RiskAssessmentRequest.builder()
                    .assessmentType(RiskAssessmentType.CHECKOUT)
                    .subjectType(RiskSubjectType.CHECKOUT_SESSION)
                    .subjectId("CHK-EXPIRED-999")
                    .billingAccountId(500L)
                    .build();

            RiskAssessmentResultDto result = riskEvaluationService.evaluateRisk(req);

            assertNotNull(result);
            assertEquals(40, result.getRiskScore());
            assertEquals(RiskCategory.MEDIUM, result.getRiskCategory());
            assertEquals(RiskDecision.REQUIRE_ADDITIONAL_VERIFICATION, result.getAppliedDecision());
        }
    }

    @Nested
    @DisplayName("2. Risk Policy Lifecycle & Threshold Invariants")
    class PolicyLifecycleTests {

        @Test
        @DisplayName("Create valid risk policy in DRAFT status")
        void testCreatePolicyValid() {
            CreateRiskPolicyRequest req = CreateRiskPolicyRequest.builder()
                    .policyId("STRICT_HIGH_SECURITY_POLICY")
                    .policyName("Strict High Security Policy")
                    .lowThreshold(15)
                    .mediumThreshold(35)
                    .highThreshold(60)
                    .build();

            when(riskPolicyRepository.existsByPolicyId("STRICT_HIGH_SECURITY_POLICY")).thenReturn(false);
            when(riskPolicyRepository.save(any(RiskPolicyEntity.class))).thenAnswer(i -> i.getArgument(0));

            RiskPolicyDto dto = riskPolicyService.createPolicy(req, authentication);

            assertNotNull(dto);
            assertEquals("STRICT_HIGH_SECURITY_POLICY", dto.getPolicyId());
            assertEquals(RiskPolicyStatus.DRAFT, dto.getStatus());
            assertEquals(15, dto.getLowThreshold());
            assertEquals(35, dto.getMediumThreshold());
            assertEquals(60, dto.getHighThreshold());
        }

        @Test
        @DisplayName("Reject policy creation with invalid threshold order (low >= med or med >= high)")
        void testRejectInvalidThresholdOrder() {
            CreateRiskPolicyRequest req = CreateRiskPolicyRequest.builder()
                    .policyId("INVALID_POLICY")
                    .policyName("Invalid Order Policy")
                    .lowThreshold(50)
                    .mediumThreshold(40) // invalid
                    .highThreshold(70)
                    .build();

            assertThrows(IllegalArgumentException.class, () -> riskPolicyService.createPolicy(req, authentication));
        }

        @Test
        @DisplayName("Publishing policy sets status to PUBLISHED and updates publisher info")
        void testPublishPolicy() {
            RiskPolicyEntity policy = RiskPolicyEntity.builder()
                    .policyId("TEST_POLICY")
                    .status(RiskPolicyStatus.DRAFT)
                    .lowThreshold(20)
                    .mediumThreshold(40)
                    .highThreshold(70)
                    .build();

            when(riskPolicyRepository.findByPolicyId("TEST_POLICY")).thenReturn(Optional.of(policy));
            when(riskPolicyRepository.save(any(RiskPolicyEntity.class))).thenAnswer(i -> i.getArgument(0));

            RiskPolicyDto published = riskPolicyService.publishPolicy("TEST_POLICY", authentication);

            assertEquals(RiskPolicyStatus.PUBLISHED, published.getStatus());
            assertEquals("risk-analyst@hyrrapp.com", published.getPublishedBy());
            assertTrue(published.getEnabled());
        }

        @Test
        @DisplayName("Retiring policy sets status to RETIRED and disables it")
        void testRetirePolicy() {
            RiskPolicyEntity policy = RiskPolicyEntity.builder()
                    .policyId("OLD_POLICY")
                    .status(RiskPolicyStatus.PUBLISHED)
                    .enabled(true)
                    .build();

            when(riskPolicyRepository.findByPolicyId("OLD_POLICY")).thenReturn(Optional.of(policy));
            when(riskPolicyRepository.save(any(RiskPolicyEntity.class))).thenAnswer(i -> i.getArgument(0));

            RiskPolicyDto retired = riskPolicyService.retirePolicy("OLD_POLICY", authentication);

            assertEquals(RiskPolicyStatus.RETIRED, retired.getStatus());
            assertFalse(retired.getEnabled());
        }
    }

    @Nested
    @DisplayName("3. Manual Review & Case Management Workflow")
    class ReviewCaseManagementTests {

        @Test
        @DisplayName("Assign reviewer updates assigned reviewer and transitions OPEN status to IN_REVIEW")
        void testAssignReviewerTransitionsStatus() {
            RiskCaseEntity riskCase = RiskCaseEntity.builder()
                    .caseId("CASE-101")
                    .assessmentId("RISK-101")
                    .status(RiskCaseStatus.OPEN)
                    .severity(RiskCategory.HIGH)
                    .createdAt(LocalDateTime.now())
                    .updatedAt(LocalDateTime.now())
                    .build();

            when(riskCaseRepository.findByCaseId("CASE-101")).thenReturn(Optional.of(riskCase));
            when(riskCaseRepository.save(any(RiskCaseEntity.class))).thenAnswer(i -> i.getArgument(0));

            AssignReviewerRequest req = AssignReviewerRequest.builder()
                    .assignedReviewer("senior-investigator@hyrrapp.com")
                    .notes("Taking ownership of payment attempt anomaly")
                    .build();

            RiskCaseDto updated = riskCaseService.assignReviewer("CASE-101", req, authentication);

            assertEquals("senior-investigator@hyrrapp.com", updated.getAssignedReviewer());
            assertEquals(RiskCaseStatus.IN_REVIEW, updated.getStatus());

            verify(riskCaseEventRepository).save(argThat(e ->
                    "ASSIGNED".equals(e.getEventType()) && "IN_REVIEW".equals(e.getNewStatus())));
        }

        @Test
        @DisplayName("Escalating case sets status to ESCALATED and severity to CRITICAL")
        void testEscalateCase() {
            RiskCaseEntity riskCase = RiskCaseEntity.builder()
                    .caseId("CASE-102")
                    .status(RiskCaseStatus.IN_REVIEW)
                    .severity(RiskCategory.HIGH)
                    .build();

            when(riskCaseRepository.findByCaseId("CASE-102")).thenReturn(Optional.of(riskCase));
            when(riskCaseRepository.save(any(RiskCaseEntity.class))).thenAnswer(i -> i.getArgument(0));

            EscalateCaseRequest req = EscalateCaseRequest.builder()
                    .reason("Identified coordinated card-testing pattern across multiple orders")
                    .notes("Needs immediate review by Lead Fraud Architect")
                    .build();

            RiskCaseDto escalated = riskCaseService.escalateCase("CASE-102", req, authentication);

            assertEquals(RiskCaseStatus.ESCALATED, escalated.getStatus());
            assertEquals(RiskCategory.CRITICAL, escalated.getSeverity());

            verify(riskCaseEventRepository).save(argThat(e -> "ESCALATED".equals(e.getEventType())));
        }

        @Test
        @DisplayName("Resolving case sets resolution, resolvedBy, and resolvedAt")
        void testResolveCase() {
            RiskCaseEntity riskCase = RiskCaseEntity.builder()
                    .caseId("CASE-103")
                    .status(RiskCaseStatus.IN_REVIEW)
                    .severity(RiskCategory.HIGH)
                    .build();

            when(riskCaseRepository.findByCaseId("CASE-103")).thenReturn(Optional.of(riskCase));
            when(riskCaseRepository.save(any(RiskCaseEntity.class))).thenAnswer(i -> i.getArgument(0));

            ResolveCaseRequest req = ResolveCaseRequest.builder()
                    .resolution(RiskCaseResolution.CONFIRM_FRAUD_BLOCK)
                    .resolutionReason("Confirmed unauthorized card usage with issuing bank")
                    .notes("Permanent transaction block upheld")
                    .build();

            RiskCaseDto resolved = riskCaseService.resolveCase("CASE-103", req, authentication);

            assertEquals(RiskCaseStatus.RESOLVED, resolved.getStatus());
            assertEquals(RiskCaseResolution.CONFIRM_FRAUD_BLOCK, resolved.getResolution());
            assertEquals("risk-analyst@hyrrapp.com", resolved.getResolvedBy());
            assertNotNull(resolved.getResolvedAt());

            verify(riskCaseEventRepository).save(argThat(e -> "RESOLVED".equals(e.getEventType())));
        }

        @Test
        @DisplayName("Dismissing false positive transitions case to DISMISSED")
        void testDismissFalsePositive() {
            RiskCaseEntity riskCase = RiskCaseEntity.builder()
                    .caseId("CASE-104")
                    .status(RiskCaseStatus.IN_REVIEW)
                    .severity(RiskCategory.HIGH)
                    .build();

            when(riskCaseRepository.findByCaseId("CASE-104")).thenReturn(Optional.of(riskCase));
            when(riskCaseRepository.save(any(RiskCaseEntity.class))).thenAnswer(i -> i.getArgument(0));

            ResolveCaseRequest req = ResolveCaseRequest.builder()
                    .resolution(RiskCaseResolution.DISMISS_FALSE_POSITIVE)
                    .resolutionReason("Legitimate user entered billing address with minor typo, verified via KYC")
                    .build();

            RiskCaseDto dismissed = riskCaseService.resolveCase("CASE-104", req, authentication);

            assertEquals(RiskCaseStatus.DISMISSED, dismissed.getStatus());
            assertEquals(RiskCaseResolution.DISMISS_FALSE_POSITIVE, dismissed.getResolution());
        }
    }

    @Nested
    @DisplayName("4. Super Admin Controller Endpoints")
    class SuperAdminControllerTests {

        @Test
        @DisplayName("GET /overview returns aggregated risk metrics")
        void testGetOverview() {
            when(riskAssessmentRepository.count()).thenReturn(100L);
            when(riskAssessmentRepository.countByRiskCategory(RiskCategory.LOW)).thenReturn(80L);
            when(riskAssessmentRepository.countByRiskCategory(RiskCategory.MEDIUM)).thenReturn(10L);
            when(riskAssessmentRepository.countByRiskCategory(RiskCategory.HIGH)).thenReturn(7L);
            when(riskAssessmentRepository.countByRiskCategory(RiskCategory.CRITICAL)).thenReturn(3L);

            when(riskAssessmentRepository.countByAppliedDecision(RiskDecision.BLOCK)).thenReturn(3L);
            when(riskAssessmentRepository.countByAppliedDecision(RiskDecision.MANUAL_REVIEW)).thenReturn(7L);

            when(riskCaseRepository.countByStatus(RiskCaseStatus.OPEN)).thenReturn(4L);
            when(riskCaseRepository.countByStatus(RiskCaseStatus.IN_REVIEW)).thenReturn(3L);
            when(riskCaseRepository.countByStatus(RiskCaseStatus.ESCALATED)).thenReturn(1L);
            when(riskCaseRepository.countByStatus(RiskCaseStatus.RESOLVED)).thenReturn(2L);

            ResponseEntity<ApiResponse<RiskOverviewMetricsDto>> response = superAdminRiskController.getRiskOverview();

            assertNotNull(response);
            assertTrue(response.getBody().isSuccess());
            RiskOverviewMetricsDto metrics = response.getBody().getData();
            assertEquals(100L, metrics.getTotalAssessments());
            assertEquals(80L, metrics.getAssessmentsLow());
            assertEquals(3L, metrics.getAssessmentsCritical());
            assertEquals(3L, metrics.getBlocksApplied());
            assertEquals(4L, metrics.getCasesOpen());
        }

        @Test
        @DisplayName("POST /assessments/evaluate executes end-to-end evaluation via controller")
        void testEvaluateRiskViaController() {
            when(paymentTransactionRepository.findByBillingAccountIdOrderByCreatedAtDesc(999L))
                    .thenReturn(Collections.emptyList());

            RiskAssessmentRequest req = RiskAssessmentRequest.builder()
                    .assessmentType(RiskAssessmentType.CHECKOUT)
                    .subjectType(RiskSubjectType.BILLING_ACCOUNT)
                    .subjectId("999")
                    .billingAccountId(999L)
                    .amount(new BigDecimal("1200.00"))
                    .currency("INR")
                    .build();

            ResponseEntity<ApiResponse<RiskAssessmentResultDto>> response = superAdminRiskController.evaluateRisk(req);

            assertNotNull(response);
            assertTrue(response.getBody().isSuccess());
            assertEquals(RiskDecision.ALLOW, response.getBody().getData().getAppliedDecision());
        }
    }
}
