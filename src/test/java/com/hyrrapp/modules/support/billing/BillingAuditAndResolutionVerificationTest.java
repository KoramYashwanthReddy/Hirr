package com.hyrrapp.modules.support.billing;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.billing.entity.*;
import com.hyrrapp.modules.billing.repository.InvoiceRepository;
import com.hyrrapp.modules.billing.repository.PaymentTransactionRepository;
import com.hyrrapp.modules.billing.repository.SubscriptionRepository;
import com.hyrrapp.modules.support.authorization.security.SupportSecurityEvaluator;
import com.hyrrapp.modules.support.authorization.service.SupportAuthorizationService;
import com.hyrrapp.modules.support.billing.dto.*;
import com.hyrrapp.modules.support.billing.entity.*;
import com.hyrrapp.modules.support.billing.repository.*;
import com.hyrrapp.modules.support.billing.sanitizer.BillingSecretSanitizer;
import com.hyrrapp.modules.support.billing.service.BillingConsolidatedAuditService;
import com.hyrrapp.modules.support.billing.service.impl.BillingReportingServiceImpl;
import com.hyrrapp.modules.support.billing.service.impl.BillingResolutionVerificationServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
public class BillingAuditAndResolutionVerificationTest {

    @Mock
    private SupportCaseVerificationRepository verificationRepository;

    @Mock
    private SupportCaseVerificationCheckRepository checkRepository;

    @Mock
    private SupportBillingCaseRepository billingCaseRepository;

    @Mock
    private SupportRefundRequestRepository refundRequestRepository;

    @Mock
    private SupportPaymentDisputeRepository paymentDisputeRepository;

    @Mock
    private SupportPlanChangeRequestRepository planChangeRequestRepository;

    @Mock
    private SupportSubscriptionDiscrepancyRepository discrepancyRepository;

    @Mock
    private PaymentTransactionRepository paymentTransactionRepository;

    @Mock
    private InvoiceRepository invoiceRepository;

    @Mock
    private SubscriptionRepository subscriptionRepository;

    @Mock
    private BillingConsolidatedAuditService auditService;

    @Mock
    private SupportAuthorizationService authorizationService;

    private BillingSecretSanitizer sanitizer;
    private SupportSecurityEvaluator securityEvaluator;
    private BillingResolutionVerificationServiceImpl verificationService;
    private BillingReportingServiceImpl reportingService;

    private UserPrincipal specialistUser;
    private UserPrincipal managerUser;
    private UserPrincipal auditorUser;

    @BeforeEach
    void setUp() {
        sanitizer = new BillingSecretSanitizer();
        securityEvaluator = new SupportSecurityEvaluator(authorizationService);

        verificationService = new BillingResolutionVerificationServiceImpl(
                verificationRepository,
                checkRepository,
                billingCaseRepository,
                refundRequestRepository,
                paymentDisputeRepository,
                planChangeRequestRepository,
                discrepancyRepository,
                paymentTransactionRepository,
                invoiceRepository,
                subscriptionRepository,
                auditService,
                sanitizer,
                securityEvaluator
        );

        reportingService = new BillingReportingServiceImpl(
                billingCaseRepository,
                verificationRepository,
                refundRequestRepository,
                paymentDisputeRepository,
                discrepancyRepository,
                paymentTransactionRepository,
                sanitizer,
                securityEvaluator,
                auditService
        );

        specialistUser = UserPrincipal.builder()
                .id(101L)
                .email("agent.specialist@hyrrapp.com")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_BILLING_SUPPORT_SPECIALIST")))
                .build();

        managerUser = UserPrincipal.builder()
                .id(102L)
                .email("support.manager@hyrrapp.com")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_SUPPORT_MANAGER")))
                .build();

        auditorUser = UserPrincipal.builder()
                .id(103L)
                .email("quality.auditor@hyrrapp.com")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_SUPPORT_AUDITOR")))
                .build();

        setSecurityContext(specialistUser);
    }

    private void setSecurityContext(UserPrincipal principal) {
        UsernamePasswordAuthenticationToken auth = new UsernamePasswordAuthenticationToken(
                principal, null, principal.getAuthorities());
        SecurityContextHolder.getContext().setAuthentication(auth);
    }

    @Test
    @DisplayName("Test 1: Submit resolution creates pending verification record and logs audit")
    void testSubmitCaseResolution_Success() {
        SupportBillingCaseEntity billingCase = SupportBillingCaseEntity.builder()
                .id(1L)
                .caseReference("BC-2026-0001")
                .category("PAYMENT_FAILURE")
                .status("IN_PROGRESS")
                .transactionId(501L)
                .build();

        when(billingCaseRepository.findById(1L)).thenReturn(Optional.of(billingCase));
        when(verificationRepository.findTopByBillingCaseIdOrderByAttemptNumberDesc(1L)).thenReturn(Optional.empty());
        when(verificationRepository.save(any(SupportCaseVerificationEntity.class))).thenAnswer(inv -> {
            SupportCaseVerificationEntity entity = inv.getArgument(0);
            entity.setId(10L);
            return entity;
        });

        SubmitCaseResolutionRequest request = SubmitCaseResolutionRequest.builder()
                .resolutionCategory("PAYMENT_CONFIRMED")
                .resolutionSummary("Customer updated card details and payment retry completed successfully.")
                .transactionId(501L)
                .build();

        CaseResolutionResponse response = verificationService.submitResolution(1L, request, specialistUser);

        assertNotNull(response);
        assertEquals("BC-2026-0001", response.getCaseReference());
        assertEquals("PENDING", response.getVerificationStatus());
        assertEquals(1, response.getAttemptNumber());
        assertEquals("101", response.getSubmittedById());

        verify(billingCaseRepository).save(billingCase);
        assertEquals("PENDING_VERIFICATION", billingCase.getStatus());
        verify(auditService).recordAuditEvent(eq(1L), eq("BC-2026-0001"), eq(10L), eq("RESOLUTION_SUBMITTED"),
                any(), eq("PENDING_VERIFICATION"), eq("101"), any(), any(), any());
    }

    @Test
    @DisplayName("Test 2: Separation of Duties prevents submitting agent from verifying their own resolution")
    void testVerifyCaseResolution_PreventsSelfVerification_SeparationOfDuties() {
        SupportCaseVerificationEntity verification = SupportCaseVerificationEntity.builder()
                .id(10L)
                .verificationReference("BVR-2026-00010")
                .billingCaseId(1L)
                .submittedById("101")
                .submittedByName("agent.specialist@hyrrapp.com")
                .verificationStatus("PENDING")
                .attemptNumber(1)
                .build();

        when(verificationRepository.findById(10L)).thenReturn(Optional.of(verification));

        // Authenticated user is 101 (the submitter)
        setSecurityContext(specialistUser);

        AccessDeniedException ex = assertThrows(AccessDeniedException.class, () ->
                verificationService.verifyResolution(1L, 10L, specialistUser));

        assertTrue(ex.getMessage().contains("Separation of duties violation"));
        verify(checkRepository, never()).saveAll(any());
    }

    @Test
    @DisplayName("Test 3: Authoritative payment transaction status check succeeds when status is SUCCEEDED")
    void testVerifyCaseResolution_AuthoritativePaymentStatusCheck_Pass() {
        setSecurityContext(managerUser); // Independent verifier 102

        SupportCaseVerificationEntity verification = SupportCaseVerificationEntity.builder()
                .id(10L)
                .verificationReference("BVR-2026-00010")
                .billingCaseId(1L)
                .caseReference("BC-2026-0001")
                .caseCategory("PAYMENT_FAILURE")
                .resolutionSummary("Retried payment succeeded on payment gateway.")
                .submittedById("101")
                .submittedByName("agent.specialist@hyrrapp.com")
                .relatedTransactionId(501L)
                .verificationStatus("PENDING")
                .build();

        SupportBillingCaseEntity billingCase = SupportBillingCaseEntity.builder()
                .id(1L)
                .caseReference("BC-2026-0001")
                .category("PAYMENT_FAILURE")
                .status("PENDING_VERIFICATION")
                .transactionId(501L)
                .build();

        PaymentTransactionEntity transaction = PaymentTransactionEntity.builder()
                .id(501L)
                .transactionNo("TXN-501-SUCCESS")
                .amount(new BigDecimal("49.99"))
                .currency("USD")
                .status(TransactionStatus.SUCCEEDED)
                .build();

        when(verificationRepository.findById(10L)).thenReturn(Optional.of(verification));
        when(billingCaseRepository.findById(1L)).thenReturn(Optional.of(billingCase));
        when(paymentTransactionRepository.findById(501L)).thenReturn(Optional.of(transaction));
        when(checkRepository.saveAll(any())).thenAnswer(inv -> inv.getArgument(0));
        when(verificationRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        CaseResolutionResponse response = verificationService.verifyResolution(1L, 10L, managerUser);

        assertEquals("VERIFIED", response.getVerificationStatus());
        assertEquals("CONFIRMED_SUCCESSFUL", response.getVerificationOutcome());
        assertEquals("RESOLVED", billingCase.getStatus());
        verify(auditService).recordAuditEvent(eq(1L), eq("BC-2026-0001"), eq(10L), eq("VERIFICATION_SUCCEEDED"),
                any(), eq("VERIFIED"), eq("102"), any(), any(), any());
    }

    @Test
    @DisplayName("Test 4: Authoritative payment transaction status check fails when status is not SUCCEEDED")
    void testVerifyCaseResolution_AuthoritativePaymentStatusCheck_Fail() {
        setSecurityContext(managerUser);

        SupportCaseVerificationEntity verification = SupportCaseVerificationEntity.builder()
                .id(11L)
                .verificationReference("BVR-2026-00011")
                .billingCaseId(2L)
                .caseReference("BC-2026-0002")
                .caseCategory("PAYMENT_FAILURE")
                .resolutionSummary("Attempted retry.")
                .submittedById("101")
                .relatedTransactionId(502L)
                .verificationStatus("PENDING")
                .build();

        SupportBillingCaseEntity billingCase = SupportBillingCaseEntity.builder()
                .id(2L)
                .caseReference("BC-2026-0002")
                .category("PAYMENT_FAILURE")
                .status("PENDING_VERIFICATION")
                .transactionId(502L)
                .build();

        PaymentTransactionEntity transaction = PaymentTransactionEntity.builder()
                .id(502L)
                .transactionNo("TXN-502-FAILED")
                .amount(new BigDecimal("99.99"))
                .currency("USD")
                .status(TransactionStatus.FAILED)
                .build();

        when(verificationRepository.findById(11L)).thenReturn(Optional.of(verification));
        when(billingCaseRepository.findById(2L)).thenReturn(Optional.of(billingCase));
        when(paymentTransactionRepository.findById(502L)).thenReturn(Optional.of(transaction));
        when(checkRepository.saveAll(any())).thenAnswer(inv -> inv.getArgument(0));
        when(verificationRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        CaseResolutionResponse response = verificationService.verifyResolution(2L, 11L, managerUser);

        assertEquals("FAILED", response.getVerificationStatus());
        assertEquals("UNVERIFIED_FAILED", response.getVerificationOutcome());
        assertEquals("VERIFICATION_FAILED", billingCase.getStatus());
        assertNotNull(response.getFailureReason());
        verify(auditService).recordAuditEvent(eq(2L), eq("BC-2026-0002"), eq(11L), eq("VERIFICATION_FAILED"),
                any(), eq("VERIFICATION_FAILED"), eq("102"), any(), any(), any());
    }

    @Test
    @DisplayName("Test 5: Authoritative refund check passes when refund status is SUCCEEDED on gateway")
    void testVerifyCaseResolution_AuthoritativeRefundExecutionCheck_Pass() {
        setSecurityContext(managerUser);

        SupportCaseVerificationEntity verification = SupportCaseVerificationEntity.builder()
                .id(12L)
                .verificationReference("BVR-2026-00012")
                .billingCaseId(3L)
                .caseReference("BC-2026-0003")
                .caseCategory("REFUND_REQUEST")
                .resolutionSummary("Refund processed.")
                .submittedById("101")
                .relatedRefundId(801L)
                .verificationStatus("PENDING")
                .build();

        SupportBillingCaseEntity billingCase = SupportBillingCaseEntity.builder()
                .id(3L)
                .caseReference("BC-2026-0003")
                .category("REFUND_REQUEST")
                .status("PENDING_VERIFICATION")
                .build();

        SupportRefundRequestEntity refund = SupportRefundRequestEntity.builder()
                .id(801L)
                .refundRequestReference("REF-801")
                .status("SUCCEEDED")
                .requestedAmount(new BigDecimal("35.00"))
                .build();

        when(verificationRepository.findById(12L)).thenReturn(Optional.of(verification));
        when(billingCaseRepository.findById(3L)).thenReturn(Optional.of(billingCase));
        when(refundRequestRepository.findById(801L)).thenReturn(Optional.of(refund));
        when(checkRepository.saveAll(any())).thenAnswer(inv -> inv.getArgument(0));
        when(verificationRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        CaseResolutionResponse response = verificationService.verifyResolution(3L, 12L, managerUser);

        assertEquals("VERIFIED", response.getVerificationStatus());
        assertEquals("CONFIRMED_SUCCESSFUL", response.getVerificationOutcome());
        assertEquals("RESOLVED", billingCase.getStatus());
    }

    @Test
    @DisplayName("Test 6: Authoritative refund check fails when refund is only APPROVED and not SUCCEEDED on gateway")
    void testVerifyCaseResolution_AuthoritativeRefundExecutionCheck_FailWhenOnlyApproved() {
        setSecurityContext(managerUser);

        SupportCaseVerificationEntity verification = SupportCaseVerificationEntity.builder()
                .id(13L)
                .verificationReference("BVR-2026-00013")
                .billingCaseId(4L)
                .caseReference("BC-2026-0004")
                .caseCategory("REFUND_REQUEST")
                .resolutionSummary("Refund approved by manager.")
                .submittedById("101")
                .relatedRefundId(802L)
                .verificationStatus("PENDING")
                .build();

        SupportBillingCaseEntity billingCase = SupportBillingCaseEntity.builder()
                .id(4L)
                .caseReference("BC-2026-0004")
                .category("REFUND_REQUEST")
                .status("PENDING_VERIFICATION")
                .build();

        SupportRefundRequestEntity refund = SupportRefundRequestEntity.builder()
                .id(802L)
                .refundRequestReference("REF-802")
                .status("APPROVED") // Not yet SUCCEEDED on gateway
                .requestedAmount(new BigDecimal("75.00"))
                .build();

        when(verificationRepository.findById(13L)).thenReturn(Optional.of(verification));
        when(billingCaseRepository.findById(4L)).thenReturn(Optional.of(billingCase));
        when(refundRequestRepository.findById(802L)).thenReturn(Optional.of(refund));
        when(checkRepository.saveAll(any())).thenAnswer(inv -> inv.getArgument(0));
        when(verificationRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        CaseResolutionResponse response = verificationService.verifyResolution(4L, 13L, managerUser);

        assertEquals("FAILED", response.getVerificationStatus());
        assertEquals("UNVERIFIED_FAILED", response.getVerificationOutcome());
        assertEquals("VERIFICATION_FAILED", billingCase.getStatus());
    }

    @Test
    @DisplayName("Test 7: Subscription health check succeeds when subscription is ACTIVE")
    void testVerifyCaseResolution_SubscriptionHealthCheck_Pass() {
        setSecurityContext(managerUser);

        SupportCaseVerificationEntity verification = SupportCaseVerificationEntity.builder()
                .id(14L)
                .verificationReference("BVR-2026-00014")
                .billingCaseId(5L)
                .caseReference("BC-2026-0005")
                .caseCategory("SUBSCRIPTION_ACCESS")
                .resolutionSummary("Restored subscription access.")
                .submittedById("101")
                .relatedSubscriptionId(901L)
                .verificationStatus("PENDING")
                .build();

        SupportBillingCaseEntity billingCase = SupportBillingCaseEntity.builder()
                .id(5L)
                .caseReference("BC-2026-0005")
                .category("SUBSCRIPTION_ACCESS")
                .subscriptionId(901L)
                .status("PENDING_VERIFICATION")
                .build();

        SubscriptionEntity sub = SubscriptionEntity.builder()
                .id(901L)
                .status(SubscriptionStatus.ACTIVE)
                .build();

        when(verificationRepository.findById(14L)).thenReturn(Optional.of(verification));
        when(billingCaseRepository.findById(5L)).thenReturn(Optional.of(billingCase));
        when(subscriptionRepository.findById(901L)).thenReturn(Optional.of(sub));
        when(planChangeRequestRepository.findBySubscriptionIdOrderByCreatedAtDesc(901L)).thenReturn(List.of());
        when(checkRepository.saveAll(any())).thenAnswer(inv -> inv.getArgument(0));
        when(verificationRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        CaseResolutionResponse response = verificationService.verifyResolution(5L, 14L, managerUser);

        assertEquals("VERIFIED", response.getVerificationStatus());
        assertEquals("CONFIRMED_SUCCESSFUL", response.getVerificationOutcome());
    }

    @Test
    @DisplayName("Test 8: Request reverification increments attempt number and logs audit")
    void testRequestReverification_IncrementsAttemptNumber_PreservesHistory() {
        SupportCaseVerificationEntity previous = SupportCaseVerificationEntity.builder()
                .id(10L)
                .verificationReference("BVR-2026-00010")
                .billingCaseId(1L)
                .attemptNumber(1)
                .resolutionSummary("Initial fix.")
                .verificationStatus("FAILED")
                .build();

        SupportBillingCaseEntity billingCase = SupportBillingCaseEntity.builder()
                .id(1L)
                .caseReference("BC-2026-0001")
                .status("VERIFICATION_FAILED")
                .build();

        when(verificationRepository.findById(10L)).thenReturn(Optional.of(previous));
        when(billingCaseRepository.findById(1L)).thenReturn(Optional.of(billingCase));
        when(verificationRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        RequestReverificationRequest request = RequestReverificationRequest.builder()
                .reverificationReason("Customer verified updated billing address and completed 3D secure.")
                .newEvidenceNotes("Gateway token txn_9901")
                .transactionId(501L)
                .build();

        CaseResolutionResponse response = verificationService.requestReverification(1L, 10L, request, specialistUser);

        assertEquals(2, response.getAttemptNumber());
        assertEquals("PENDING", response.getVerificationStatus());
        verify(auditService).recordAuditEvent(eq(1L), any(), any(), eq("REVERIFICATION_REQUESTED"), any(), any(), any(), any(), any(), any());
    }

    @Test
    @DisplayName("Test 9: Reopen case transitions status to REOPENED and updates verification outcome")
    void testReopenCaseAfterFailedVerification_TransitionsStatusAndAudits() {
        setSecurityContext(managerUser);

        SupportBillingCaseEntity billingCase = SupportBillingCaseEntity.builder()
                .id(1L)
                .caseReference("BC-2026-0001")
                .status("VERIFICATION_FAILED")
                .resolutionOutcome("FAILED")
                .build();

        SupportCaseVerificationEntity verification = SupportCaseVerificationEntity.builder()
                .id(10L)
                .billingCaseId(1L)
                .attemptNumber(1)
                .verificationStatus("FAILED")
                .build();

        when(billingCaseRepository.findById(1L)).thenReturn(Optional.of(billingCase));
        when(billingCaseRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(verificationRepository.findTopByBillingCaseIdOrderByAttemptNumberDesc(1L)).thenReturn(Optional.of(verification));

        ReopenBillingCaseRequest request = ReopenBillingCaseRequest.builder()
                .reason("Customer payment gateway transaction did not clear after 48 hours")
                .notes("Reassign to senior tier 2 engineer")
                .build();

        BillingCaseResponse response = verificationService.reopenCaseAfterFailedVerification(1L, request, managerUser);

        assertEquals("REOPENED", response.getStatus());
        assertEquals("REOPENED_FOR_INVESTIGATION", verification.getVerificationOutcome());
        verify(auditService).recordAuditEvent(eq(1L), eq("BC-2026-0001"), isNull(), eq("CASE_REOPENED_FAILED_VERIFICATION"),
                eq("VERIFICATION_FAILED"), eq("REOPENED"), eq("102"), any(), any(), any());
    }

    @Test
    @DisplayName("Test 10: Export CSV sanitizes formula injection prefixes and blocks auditor role")
    void testExportReportCsv_SanitizesFormulaInjection_AndBlocksAuditors() {
        // 1. Verify formula injection sanitization with manager user
        setSecurityContext(managerUser);

        when(billingCaseRepository.count()).thenReturn(10L);
        when(billingCaseRepository.countByStatus("OPEN")).thenReturn(2L);
        when(billingCaseRepository.countByStatus("IN_PROGRESS")).thenReturn(3L);
        when(verificationRepository.countByVerificationStatus("VERIFIED")).thenReturn(4L);

        byte[] csvBytes = reportingService.exportReportToCsv(new ReportFilterDto(), "OPERATIONAL_SUMMARY", managerUser);
        assertNotNull(csvBytes);
        String csv = new String(csvBytes, StandardCharsets.UTF_8);
        assertTrue(csv.contains("Operational Metric,Count"));
        assertTrue(csv.contains("Total Cases Created"));

        // Test sanitizer directly for formula injection prefixes (=, +, -, @)
        String maliciousFormula = "=cmd|'/C calc'!A0";
        String sanitizedFormula = sanitizer.sanitizeCsvField(maliciousFormula);
        assertTrue(sanitizedFormula.startsWith("'="), "Formula prefix '=' must be prepended with a single quote");

        String maliciousPlus = "+12345";
        assertTrue(sanitizer.sanitizeCsvField(maliciousPlus).startsWith("'+"));

        String maliciousAt = "@SUM(A1:A10)";
        assertTrue(sanitizer.sanitizeCsvField(maliciousAt).startsWith("'@"));

        // 2. Verify Auditor Zero-Mutation Guard blocks export for auditor-only principal
        setSecurityContext(auditorUser);

        AccessDeniedException ex = assertThrows(AccessDeniedException.class, () ->
                reportingService.exportReportToCsv(new ReportFilterDto(), "OPERATIONAL_SUMMARY", auditorUser));
        assertTrue(ex.getMessage().contains("Auditors are restricted to read-only views"));
    }
}
