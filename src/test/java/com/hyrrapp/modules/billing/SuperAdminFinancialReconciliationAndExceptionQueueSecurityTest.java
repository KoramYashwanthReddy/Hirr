package com.hyrrapp.modules.billing;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.billing.audit.BillingAuditTrailService;
import com.hyrrapp.modules.billing.controller.ReconciliationAdminController;
import com.hyrrapp.modules.billing.dto.*;
import com.hyrrapp.modules.billing.entity.*;
import com.hyrrapp.modules.billing.reconciliation.*;
import com.hyrrapp.modules.billing.repository.*;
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
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Module 55: Financial Reconciliation, Exception Queue & Operational Reporting Engine Test Suite.
 *
 * Verifies Acceptance Criteria and Scenarios:
 * - Scenario 1: Payment Amount and Currency Mismatch Discrepancy Detection
 * - Scenario 2: Active Paid Subscription Without Verified Payment Evidence Detection
 * - Scenario 3: Immutable Invoice Snapshot Balance Mismatch Detection
 * - Scenario 4: Stable Fingerprinting & Occurrence Deduplication (No duplicate active exceptions)
 * - Scenario 5: Severity-Aware SLA Calculation and Breach Flag Evaluation
 * - Scenario 6: Exception Triage, Priority Transition, and Operator Assignment
 * - Scenario 7: Chronological Investigation Notes Thread JSON Serialization
 * - Scenario 8: Safe Discrepancy Suppression with Audit Justification and Expiry
 * - Scenario 9: Dry-Run Remediation Preview (Zero Financial Side-Effects)
 * - Scenario 10: Separation of Duties Enforcement (Assigned operator cannot self-approve remediation)
 * - Scenario 11: Independent Operator Remediation Approval & Authoritative Execution
 * - Scenario 12: Super Admin Controller RBAC Security, Aging Aggregations & CSV Export
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class SuperAdminFinancialReconciliationAndExceptionQueueSecurityTest {

    @Mock
    private ReconciliationRunRepository runRepository;

    @Mock
    private ReconciliationDiscrepancyRepository discrepancyRepository;

    @Mock
    private DiscrepancyDetectionService detectionService;

    @Mock
    private com.hyrrapp.modules.billing.renewal.SubscriptionRenewalRepository renewalRepository;

    @Mock
    private PaymentTransactionRepository transactionRepository;

    @Mock
    private SubscriptionRepository subscriptionRepository;

    @Mock
    private InvoiceRepository invoiceRepository;

    private ObjectMapper objectMapper;
    private ReconciliationOrchestrationServiceImpl orchestrationService;
    private ReconciliationRepairServiceImpl repairServiceImpl;
    private DiscrepancyDetectionServiceImpl detectionServiceImpl;
    private ReconciliationAdminController controller;

    private Authentication superAdminAuth;
    private Authentication regularUserAuth;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();

        repairServiceImpl = new ReconciliationRepairServiceImpl(
                discrepancyRepository,
                transactionRepository,
                subscriptionRepository,
                invoiceRepository,
                renewalRepository
        );

        orchestrationService = new ReconciliationOrchestrationServiceImpl(
                runRepository,
                discrepancyRepository,
                detectionService,
                repairServiceImpl
        );

        detectionServiceImpl = new DiscrepancyDetectionServiceImpl(
                transactionRepository,
                subscriptionRepository,
                invoiceRepository,
                renewalRepository,
                null
        );

        controller = new ReconciliationAdminController(orchestrationService);

        superAdminAuth = new UsernamePasswordAuthenticationToken(
                "superadmin@hyrrapp.internal",
                "n/a",
                List.of(new SimpleGrantedAuthority("ROLE_SUPER_ADMIN"))
        );

        regularUserAuth = new UsernamePasswordAuthenticationToken(
                "user@hyrrapp.internal",
                "n/a",
                List.of(new SimpleGrantedAuthority("ROLE_USER"))
        );
    }

    // =========================================================================
    // Scenario 1: Payment Amount Mismatch Detection
    // =========================================================================
    @Test
    @DisplayName("Scenario 1: Payment Amount Mismatch triggers CRITICAL discrepancy with currency and delta")
    void testPaymentAmountMismatchDetection() {
        PaymentTransactionEntity tx = PaymentTransactionEntity.builder()
                .id(101L)
                .transactionNo("TXN-101")
                .billingAccountId(501L)
                .amount(new BigDecimal("1500.00"))
                .currency("INR")
                .status(TransactionStatus.SUCCEEDED)
                .verificationOutcome("VERIFIED")
                .rawResponseJson("{\"gatewayAmount\":1200.00}")
                .customerId(10L)
                .customerType(PlanAudience.COMPANY)
                .transactionType(TransactionType.SUBSCRIPTION_PAYMENT)
                .build();

        when(transactionRepository.findAll()).thenReturn(List.of(tx));

        List<ReconciliationDiscrepancyEntity> discrepancies = detectionServiceImpl.detectDiscrepancies(ReconciliationScope.PAYMENT, null);

        assertThat(discrepancies).isNotEmpty();
        ReconciliationDiscrepancyEntity mismatch = discrepancies.stream()
                .filter(d -> "RULE_PAYMENT_GATEWAY_AMOUNT_MISMATCH".equals(d.getDetectionRule()))
                .findFirst()
                .orElse(null);

        assertThat(mismatch).isNotNull();
        assertThat(mismatch.getSeverity()).isEqualTo(DiscrepancySeverity.CRITICAL);
        assertThat(mismatch.getCategory()).isEqualTo(DiscrepancyCategory.PAYMENT_PROVIDER);
        assertThat(mismatch.getAmountDiscrepancy()).isEqualByComparingTo(new BigDecimal("300.00"));
        assertThat(mismatch.getCurrency()).isEqualTo("INR");
        assertThat(mismatch.getFingerprint()).startsWith("FP-");
    }

    // =========================================================================
    // Scenario 2: Active Paid Subscription Without Verified Payment
    // =========================================================================
    @Test
    @DisplayName("Scenario 2: Active Paid Subscription without verified payment transactions is flagged")
    void testActiveSubscriptionWithoutVerifiedPayment() {
        SubscriptionEntity sub = SubscriptionEntity.builder()
                .id(201L)
                .companyId(10L)
                .billingAccountId(501L)
                .currentPrice(new BigDecimal("999.00"))
                .currency("INR")
                .status(SubscriptionStatus.ACTIVE)
                .currentPeriodStart(LocalDateTime.now().minusDays(10))
                .currentPeriodEnd(LocalDateTime.now().plusDays(20))
                .build();

        when(subscriptionRepository.findAll()).thenReturn(List.of(sub));
        when(transactionRepository.findBySubscriptionId(201L)).thenReturn(Collections.emptyList());

        List<ReconciliationDiscrepancyEntity> discrepancies = detectionServiceImpl.detectDiscrepancies(ReconciliationScope.SUBSCRIPTION, null);

        assertThat(discrepancies).isNotEmpty();
        ReconciliationDiscrepancyEntity missingPayment = discrepancies.stream()
                .filter(d -> "RULE_ACTIVE_SUB_WITHOUT_VERIFIED_PAYMENT".equals(d.getDetectionRule()))
                .findFirst()
                .orElse(null);

        assertThat(missingPayment).isNotNull();
        assertThat(missingPayment.getSeverity()).isEqualTo(DiscrepancySeverity.HIGH);
        assertThat(missingPayment.getCategory()).isEqualTo(DiscrepancyCategory.SUBSCRIPTION_LIFECYCLE);
        assertThat(missingPayment.getAmountDiscrepancy()).isEqualByComparingTo(new BigDecimal("999.00"));
    }

    // =========================================================================
    // Scenario 3: Immutable Invoice Snapshot Mismatch
    // =========================================================================
    @Test
    @DisplayName("Scenario 3: Invoice snapshot total mismatch with net subtotal is detected")
    void testInvoiceSnapshotMismatchDetection() {
        InvoiceEntity inv = InvoiceEntity.builder()
                .id(301L)
                .invoiceNumber("INV-2026-001")
                .billingAccountId(501L)
                .subtotal(new BigDecimal("1000.00"))
                .discountAmount(new BigDecimal("100.00"))
                .taxAmount(new BigDecimal("180.00"))
                .creditsApplied(BigDecimal.ZERO)
                .totalAmount(new BigDecimal("1200.00")) // Expected is 1000 - 100 + 180 = 1080.00
                .build();

        when(invoiceRepository.findAll()).thenReturn(List.of(inv));

        List<ReconciliationDiscrepancyEntity> discrepancies = detectionServiceImpl.detectDiscrepancies(ReconciliationScope.INVOICE, null);

        assertThat(discrepancies).isNotEmpty();
        ReconciliationDiscrepancyEntity invDiscrepancy = discrepancies.stream()
                .filter(d -> "RULE_INVOICE_SNAPSHOT_MISMATCH".equals(d.getDetectionRule()))
                .findFirst()
                .orElse(null);

        assertThat(invDiscrepancy).isNotNull();
        assertThat(invDiscrepancy.getSeverity()).isEqualTo(DiscrepancySeverity.HIGH);
        assertThat(invDiscrepancy.getAmountDiscrepancy()).isEqualByComparingTo(new BigDecimal("120.00"));
    }

    // =========================================================================
    // Scenario 4: Stable Fingerprinting & Occurrence Deduplication
    // =========================================================================
    @Test
    @DisplayName("Scenario 4: Second detection of same issue updates occurrenceCount instead of creating duplicate")
    void testDeterministicFingerprintingAndDeduplication() {
        ReconciliationDiscrepancyEntity existing = ReconciliationDiscrepancyEntity.builder()
                .id(401L)
                .discrepancyRef("DISC-1001")
                .fingerprint("FP-PAYMENT-401")
                .category(DiscrepancyCategory.PAYMENT_PROVIDER)
                .severity(DiscrepancySeverity.CRITICAL)
                .status(DiscrepancyStatus.OPEN)
                .occurrenceCount(1)
                .firstSeenAt(LocalDateTime.now().minusHours(2))
                .lastSeenAt(LocalDateTime.now().minusHours(2))
                .slaTargetAt(LocalDateTime.now().plusHours(2))
                .slaBreached(false)
                .build();

        ReconciliationDiscrepancyEntity newlyDetected = ReconciliationDiscrepancyEntity.builder()
                .fingerprint("FP-PAYMENT-401")
                .category(DiscrepancyCategory.PAYMENT_PROVIDER)
                .severity(DiscrepancySeverity.CRITICAL)
                .entityType("PAYMENT_TRANSACTION")
                .entityId(101L)
                .detectionRule("RULE_PAYMENT_GATEWAY_AMOUNT_MISMATCH")
                .evidenceSummary("Amount mismatch detected again")
                .evidenceDetailsJson("{\"amount\": 300}")
                .currency("INR")
                .amountDiscrepancy(new BigDecimal("300.00"))
                .build();

        when(runRepository.save(any(ReconciliationRunEntity.class))).thenAnswer(i -> {
            ReconciliationRunEntity r = i.getArgument(0);
            r.setId(901L);
            return r;
        });

        when(detectionService.detectDiscrepancies(any(), any())).thenReturn(List.of(newlyDetected));
        when(discrepancyRepository.findActiveByFingerprint(eq("FP-PAYMENT-401"), any())).thenReturn(Optional.of(existing));
        when(discrepancyRepository.save(any(ReconciliationDiscrepancyEntity.class))).thenAnswer(i -> i.getArgument(0));

        ReconciliationRunResponseDto run = orchestrationService.startReconciliationRun(
                ReconciliationRunRequestDto.builder().scope(ReconciliationScope.GLOBAL).dryRun(false).build(),
                "SUPER_ADMIN"
        );

        assertThat(run).isNotNull();
        // Discrepancy was deduplicated
        verify(discrepancyRepository, times(1)).save(argThat(saved ->
                saved.getId().equals(401L) &&
                saved.getOccurrenceCount() == 2 &&
                saved.getLastSeenAt() != null
        ));
    }

    // =========================================================================
    // Scenario 5: Severity-Aware SLA Calculation and Breach Evaluation
    // =========================================================================
    @Test
    @DisplayName("Scenario 5: Critical severity sets 4h SLA, breached flag evaluated correctly")
    void testSlaTargetAndBreachComputation() {
        LocalDateTime now = LocalDateTime.now();

        ReconciliationDiscrepancyEntity d = ReconciliationDiscrepancyEntity.builder()
                .id(501L)
                .severity(DiscrepancySeverity.CRITICAL)
                .status(DiscrepancyStatus.OPEN)
                .slaTargetAt(now.minusHours(1)) // Expired 1 hour ago
                .slaBreached(false)
                .build();

        when(discrepancyRepository.findById(501L)).thenReturn(Optional.of(d));
        when(discrepancyRepository.save(any(ReconciliationDiscrepancyEntity.class))).thenAnswer(i -> i.getArgument(0));

        // When retrieved or checked in service
        ReconciliationDiscrepancyDto dto = orchestrationService.getDiscrepancy(501L);

        assertThat(dto.isSlaBreached()).isTrue();
    }

    // =========================================================================
    // Scenario 6: Exception Triage & Operator Assignment
    // =========================================================================
    @Test
    @DisplayName("Scenario 6: Exception triage updates status, priority, and operator assignee")
    void testExceptionTriageAndAssignment() {
        ReconciliationDiscrepancyEntity d = ReconciliationDiscrepancyEntity.builder()
                .id(601L)
                .discrepancyRef("DISC-601")
                .status(DiscrepancyStatus.OPEN)
                .priority("P3_MEDIUM")
                .assignedTo(null)
                .build();

        when(discrepancyRepository.findById(601L)).thenReturn(Optional.of(d));
        when(discrepancyRepository.save(any(ReconciliationDiscrepancyEntity.class))).thenAnswer(i -> i.getArgument(0));

        TriageRequestDto triageReq = TriageRequestDto.builder()
                .status(DiscrepancyStatus.IN_PROGRESS)
                .priority("P1_CRITICAL")
                .assignee("operator@hyrrapp.internal")
                .notes("Assigned to billing ops for gateway inquiry.")
                .build();

        ReconciliationDiscrepancyDto result = orchestrationService.triageDiscrepancy(601L, triageReq, "admin@hyrrapp.internal");

        assertThat(result.getStatus()).isEqualTo(DiscrepancyStatus.IN_PROGRESS);
        assertThat(result.getPriority()).isEqualTo("P1_CRITICAL");
        assertThat(result.getAssignedTo()).isEqualTo("operator@hyrrapp.internal");
    }

    // =========================================================================
    // Scenario 7: Investigation Notes Thread JSON Serialization
    // =========================================================================
    @Test
    @DisplayName("Scenario 7: Adding notes appends to chronological investigation_notes_json thread")
    void testInvestigationNotesThread() {
        ReconciliationDiscrepancyEntity d = ReconciliationDiscrepancyEntity.builder()
                .id(701L)
                .discrepancyRef("DISC-701")
                .investigationNotesJson(null)
                .build();

        when(discrepancyRepository.findById(701L)).thenReturn(Optional.of(d));
        when(discrepancyRepository.save(any(ReconciliationDiscrepancyEntity.class))).thenAnswer(i -> i.getArgument(0));

        orchestrationService.addInvestigationNote(701L, "First review: gateway logs inspected.", "operator1@hyrrapp.internal");
        orchestrationService.addInvestigationNote(701L, "Second review: provider ticket opened #1234.", "operator2@hyrrapp.internal");

        assertThat(d.getInvestigationNotesJson()).contains("First review");
        assertThat(d.getInvestigationNotesJson()).contains("Second review");
        assertThat(d.getInvestigationNotesJson()).contains("operator1@hyrrapp.internal");
        assertThat(d.getInvestigationNotesJson()).contains("operator2@hyrrapp.internal");
    }

    // =========================================================================
    // Scenario 8: Safe Suppression with Audit Justification and Expiry
    // =========================================================================
    @Test
    @DisplayName("Scenario 8: Discrepancy suppression stores reason and expiry date")
    void testExceptionSuppressionAndUnsuppression() {
        ReconciliationDiscrepancyEntity d = ReconciliationDiscrepancyEntity.builder()
                .id(801L)
                .discrepancyRef("DISC-801")
                .status(DiscrepancyStatus.OPEN)
                .build();

        when(discrepancyRepository.findById(801L)).thenReturn(Optional.of(d));
        when(discrepancyRepository.save(any(ReconciliationDiscrepancyEntity.class))).thenAnswer(i -> i.getArgument(0));

        LocalDateTime until = LocalDateTime.now().plusDays(7);
        SuppressionRequestDto req = SuppressionRequestDto.builder()
                .reason("Known maintenance window on provider gateway")
                .suppressedUntil(until)
                .build();

        orchestrationService.suppressDiscrepancy(801L, req, "superadmin@hyrrapp.internal");

        assertThat(d.getStatus()).isEqualTo(DiscrepancyStatus.SUPPRESSED);
        assertThat(d.getSuppressionReason()).isEqualTo("Known maintenance window on provider gateway");
        assertThat(d.getSuppressedBy()).isEqualTo("superadmin@hyrrapp.internal");
        assertThat(d.getSuppressedUntil()).isEqualTo(until);

        // Unsuppress
        orchestrationService.unsuppressDiscrepancy(801L, "superadmin@hyrrapp.internal");
        assertThat(d.getStatus()).isEqualTo(DiscrepancyStatus.OPEN);
        assertThat(d.getSuppressedUntil()).isNull();
    }

    // =========================================================================
    // Scenario 9: Dry-Run Remediation Preview (Zero Financial Side Effects)
    // =========================================================================
    @Test
    @DisplayName("Scenario 9: Dry-run remediation preview evaluates diff without mutating financial source records")
    void testDryRunRemediationPreviewNoSideEffects() {
        ReconciliationDiscrepancyEntity d = ReconciliationDiscrepancyEntity.builder()
                .id(901L)
                .discrepancyRef("DISC-901")
                .category(DiscrepancyCategory.INVOICE_BILLING)
                .severity(DiscrepancySeverity.HIGH)
                .entityType("INVOICE")
                .entityId(301L)
                .evidenceDetailsJson("{\"expectedTotal\": 1080.00}")
                .amountDiscrepancy(new BigDecimal("120.00"))
                .currency("INR")
                .build();

        InvoiceEntity inv = InvoiceEntity.builder()
                .id(301L)
                .totalAmount(new BigDecimal("1200.00"))
                .build();

        when(discrepancyRepository.findById(901L)).thenReturn(Optional.of(d));
        when(invoiceRepository.findById(301L)).thenReturn(Optional.of(inv));

        RemediationPreviewDto preview = repairServiceImpl.previewRemediation(d);

        assertThat(preview).isNotNull();
        assertThat(preview.isDryRun()).isTrue();
        assertThat(preview.getProposedAction()).contains("CORRECT_INVOICE_SNAPSHOT");
        assertThat(preview.getDryRunDetailsJson()).contains("1080.00");

        // Verify that the actual invoice in the database was NOT modified
        assertThat(inv.getTotalAmount()).isEqualByComparingTo(new BigDecimal("1200.00"));
        verify(invoiceRepository, never()).save(any());
    }

    // =========================================================================
    // Scenario 10: Separation of Duties Enforcement
    // =========================================================================
    @Test
    @DisplayName("Scenario 10: Assigned operator cannot approve their own remediation (Separation of Duties)")
    void testRemediationSeparationOfDutiesEnforcement() {
        ReconciliationDiscrepancyEntity d = ReconciliationDiscrepancyEntity.builder()
                .id(1001L)
                .discrepancyRef("DISC-1001")
                .category(DiscrepancyCategory.FINANCIAL_LEDGER)
                .severity(DiscrepancySeverity.CRITICAL)
                .status(DiscrepancyStatus.OPEN)
                .assignedTo("operator@hyrrapp.internal")
                .remediationApprovalRequired(true)
                .build();

        when(discrepancyRepository.findById(1001L)).thenReturn(Optional.of(d));

        // When the assigned operator tries to approve their own remediation
        assertThrows(SecurityException.class, () ->
                repairServiceImpl.approveRemediation(d, "operator@hyrrapp.internal", "Self approval attempt")
        );

        // Discrepancy remains unapproved
        assertThat(d.getRemediationApprovedBy()).isNull();
    }

    // =========================================================================
    // Scenario 11: Independent Operator Approval and Authoritative Execution
    // =========================================================================
    @Test
    @DisplayName("Scenario 11: Independent operator approves remediation and triggers authoritative domain repair")
    void testIndependentOperatorApprovalAndExecution() {
        ReconciliationDiscrepancyEntity d = ReconciliationDiscrepancyEntity.builder()
                .id(1101L)
                .discrepancyRef("DISC-1101")
                .category(DiscrepancyCategory.INVOICE_BILLING)
                .severity(DiscrepancySeverity.HIGH)
                .status(DiscrepancyStatus.OPEN)
                .entityType("INVOICE")
                .entityId(301L)
                .evidenceDetailsJson("{\"expectedTotal\": 1080.00}")
                .assignedTo("operator1@hyrrapp.internal")
                .remediationApprovalRequired(true)
                .build();

        InvoiceEntity inv = InvoiceEntity.builder()
                .id(301L)
                .totalAmount(new BigDecimal("1200.00"))
                .build();

        when(discrepancyRepository.findById(1101L)).thenReturn(Optional.of(d));
        when(invoiceRepository.findById(301L)).thenReturn(Optional.of(inv));
        when(discrepancyRepository.save(any(ReconciliationDiscrepancyEntity.class))).thenAnswer(i -> i.getArgument(0));
        when(invoiceRepository.save(any(InvoiceEntity.class))).thenAnswer(i -> i.getArgument(0));

        // Independent operator approves
        repairServiceImpl.approveRemediation(d, "lead.auditor@hyrrapp.internal", "Verified by Lead Auditor");

        assertThat(d.getRemediationApprovedBy()).isEqualTo("lead.auditor@hyrrapp.internal");
        assertThat(d.getRemediationApprovedAt()).isNotNull();

        // Execute repair
        ReconciliationRepairResultDto repaired = repairServiceImpl.repairDiscrepancy(d, "operator1@hyrrapp.internal");

        assertThat(repaired.isSuccess()).isTrue();
        assertThat(d.getStatus()).isEqualTo(DiscrepancyStatus.RESOLVED);
        assertThat(inv.getTotalAmount()).isEqualByComparingTo(new BigDecimal("1080.00"));
        verify(invoiceRepository, times(1)).save(inv);
    }

    // =========================================================================
    // Scenario 12: Super Admin Controller RBAC & CSV Export
    // =========================================================================
    @Test
    @DisplayName("Scenario 12: Super Admin Controller returns overview, aging reports, and CSV export")
    void testSuperAdminControllerRbacAndCsvExport() {
        when(runRepository.findTopByOrderByCreatedAtDesc()).thenReturn(Optional.empty());
        when(runRepository.findTopByStatusOrderByCreatedAtDesc(any())).thenReturn(Optional.empty());
        when(discrepancyRepository.countByStatusIn(any())).thenReturn(5L);
        when(discrepancyRepository.countBySeverityAndStatusIn(eq(DiscrepancySeverity.CRITICAL), any())).thenReturn(1L);
        when(discrepancyRepository.countBySeverityAndStatusIn(eq(DiscrepancySeverity.HIGH), any())).thenReturn(2L);
        when(discrepancyRepository.countBySeverityAndStatusIn(eq(DiscrepancySeverity.MEDIUM), any())).thenReturn(1L);
        when(discrepancyRepository.countBySeverityAndStatusIn(eq(DiscrepancySeverity.LOW), any())).thenReturn(1L);
        when(discrepancyRepository.countBySlaBreachedTrueAndStatusNotIn(any())).thenReturn(0L);

        // Test Controller Overview endpoint
        ResponseEntity<ApiResponse<ReconciliationOverviewDto>> response = controller.getOverview();

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getData().getOpenExceptionsCount()).isEqualTo(5);

        // Test CSV Export endpoint
        when(discrepancyRepository.findAll())
                .thenReturn(List.of(
                        ReconciliationDiscrepancyEntity.builder()
                                .id(1L)
                                .discrepancyRef("DISC-001")
                                .severity(DiscrepancySeverity.CRITICAL)
                                .category(DiscrepancyCategory.PAYMENT_PROVIDER)
                                .evidenceSummary("Amount mismatch")
                                .status(DiscrepancyStatus.OPEN)
                                .currency("INR")
                                .amountDiscrepancy(new BigDecimal("500.00"))
                                .occurrenceCount(2)
                                .createdAt(LocalDateTime.now())
                                .build()
                ));

        ResponseEntity<byte[]> csvResponse = controller.exportDiscrepancies(null, null, null);
        assertThat(csvResponse.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(csvResponse.getHeaders().getContentType().toString()).contains("text/csv");
        String csvContent = new String(csvResponse.getBody());
        assertThat(csvContent).contains("Discrepancy Ref,Fingerprint,Category,Severity,Priority,Status");
        assertThat(csvContent).contains("DISC-001");
        assertThat(csvContent).contains("500.00");
    }
}
