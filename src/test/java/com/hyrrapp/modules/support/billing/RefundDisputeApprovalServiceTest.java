package com.hyrrapp.modules.support.billing;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.billing.entity.*;
import com.hyrrapp.modules.billing.refund.RefundApprovalService;
import com.hyrrapp.modules.billing.refund.RefundEligibilityService;
import com.hyrrapp.modules.billing.refund.RefundOrchestrationService;
import com.hyrrapp.modules.billing.refund.dto.RefundEligibilityResponseDto;
import com.hyrrapp.modules.billing.refund.dto.RefundResponseDto;
import com.hyrrapp.modules.billing.repository.PaymentTransactionRepository;
import com.hyrrapp.modules.support.billing.dto.*;
import com.hyrrapp.modules.support.billing.entity.*;
import com.hyrrapp.modules.support.billing.repository.*;
import com.hyrrapp.modules.support.billing.sanitizer.BillingSecretSanitizer;
import com.hyrrapp.modules.support.billing.service.SupportRefundAuditService;
import com.hyrrapp.modules.support.billing.service.impl.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class RefundDisputeApprovalServiceTest {

    @Mock
    private SupportRefundRequestRepository refundRequestRepository;

    @Mock
    private SupportRefundApprovalPolicyRepository approvalPolicyRepository;

    @Mock
    private SupportRefundApprovalRepository approvalRepository;

    @Mock
    private SupportPaymentDisputeRepository disputeRepository;

    @Mock
    private SupportRefundDisputeEvidenceRepository evidenceRepository;

    @Mock
    private SupportRefundDisputeNoteRepository noteRepository;

    @Mock
    private PaymentTransactionRepository transactionRepository;

    @Mock
    private com.hyrrapp.modules.billing.repository.InvoiceRepository invoiceRepository;

    @Mock
    private RefundEligibilityService eligibilityService;

    @Mock
    private RefundOrchestrationService refundOrchestrationService;

    @Mock
    private RefundApprovalService billingRefundApprovalService;

    @Mock
    private SupportRefundAuditService auditService;

    @Spy
    private BillingSecretSanitizer sanitizer = new BillingSecretSanitizer();

    @InjectMocks
    private SupportRefundRequestServiceImpl refundRequestService;

    @InjectMocks
    private SupportRefundApprovalServiceImpl refundApprovalService;

    @InjectMocks
    private SupportRefundExecutionServiceImpl refundExecutionService;

    @InjectMocks
    private SupportPaymentDisputeServiceImpl paymentDisputeService;

    private UserPrincipal agentPrincipal;
    private UserPrincipal approverPrincipal;
    private UserPrincipal managerPrincipal;
    private PaymentTransactionEntity testTransaction;
    private SupportRefundApprovalPolicyEntity tier1Policy;
    private SupportRefundApprovalPolicyEntity tier2Policy;

    @BeforeEach
    void setUp() {
        agentPrincipal = UserPrincipal.builder()
                .id(101L)
                .email("agent@hyrrapp.com")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_SUPPORT_AGENT")))
                .build();

        approverPrincipal = UserPrincipal.builder()
                .id(102L)
                .email("specialist@hyrrapp.com")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_BILLING_SUPPORT_SPECIALIST")))
                .build();

        managerPrincipal = UserPrincipal.builder()
                .id(103L)
                .email("manager@hyrrapp.com")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_SUPPORT_MANAGER")))
                .build();

        testTransaction = PaymentTransactionEntity.builder()
                .id(1L)
                .transactionNo("TXN-10001")
                .amount(new BigDecimal("99.99"))
                .currency("USD")
                .status(TransactionStatus.SUCCEEDED)
                .customerId(10L)
                .customerType(PlanAudience.INDIVIDUAL_USER)
                .customerName("Alice Walker")
                .customerEmail("alice@example.com")
                .build();

        tier1Policy = SupportRefundApprovalPolicyEntity.builder()
                .id(1L)
                .policyCode("POL-REFUND-TIER-1")
                .name("Tier 1 Standard Refund")
                .currency("USD")
                .minAmount(BigDecimal.ZERO)
                .maxAmount(new BigDecimal("100.00"))
                .requiredApprovalLevels(1)
                .requiredRole("ROLE_BILLING_SUPPORT_SPECIALIST")
                .separationOfDutiesEnforced(true)
                .active(true)
                .build();

        tier2Policy = SupportRefundApprovalPolicyEntity.builder()
                .id(2L)
                .policyCode("POL-REFUND-TIER-2")
                .name("Tier 2 Manager Review")
                .currency("USD")
                .minAmount(new BigDecimal("100.01"))
                .maxAmount(new BigDecimal("1000.00"))
                .requiredApprovalLevels(2)
                .requiredRole("ROLE_SUPPORT_MANAGER")
                .separationOfDutiesEnforced(true)
                .active(true)
                .build();
    }

    @Test
    @DisplayName("Test 1: createRefundRequest succeeds, matches Tier 1 policy, and sets AWAITING_APPROVAL")
    void testCreateRefundRequest_Success() {
        CreateSupportRefundRequest request = CreateSupportRefundRequest.builder()
                .transactionId(1L)
                .category("DUPLICATE_PAYMENT")
                .requestedAmount(new BigDecimal("49.99"))
                .customerReason("Customer billed twice 4111 1111 1111 1234")
                .internalNotes("Verified with payment gateway.")
                .build();

        when(refundRequestRepository.countByTransactionIdAndStatusNotIn(eq(1L), anyCollection())).thenReturn(0L);
        when(transactionRepository.findById(1L)).thenReturn(Optional.of(testTransaction));
        when(eligibilityService.evaluateEligibility(eq(1L), any(), any()))
                .thenReturn(RefundEligibilityResponseDto.builder()
                        .eligible(true)
                        .originalAmount(new BigDecimal("99.99"))
                        .remainingRefundableAmount(new BigDecimal("99.99"))
                        .currency("USD")
                        .build());
        when(approvalPolicyRepository.findByActiveTrueOrderByMinAmountAsc())
                .thenReturn(List.of(tier1Policy, tier2Policy));
        when(refundRequestRepository.save(any(SupportRefundRequestEntity.class)))
                .thenAnswer(inv -> {
                    SupportRefundRequestEntity e = inv.getArgument(0);
                    e.setId(10L);
                    return e;
                });

        RefundRequestResponse response = refundRequestService.createRefundRequest(request, agentPrincipal);

        assertNotNull(response);
        assertEquals("AWAITING_APPROVAL", response.getStatus());
        assertEquals("ELIGIBLE_FOR_REVIEW", response.getEligibilityOutcome());
        assertEquals("POL-REFUND-TIER-1", response.getApprovalPolicyCode());
        assertEquals(1, response.getRequiredApprovalLevels());
        assertEquals(new BigDecimal("49.99"), response.getRequestedAmount());
        assertFalse(response.getCustomerReason().contains("4111 1111 1111 1234"), "Card number must be sanitized");
        verify(auditService).logRefundEvent(eq(10L), isNull(), eq("REFUND_REQUEST_CREATED"), any(), eq("AWAITING_APPROVAL"), any(), any(), any(), any());
    }

    @Test
    @DisplayName("Test 2: createRefundRequest throws IllegalStateException when active duplicate exists")
    void testCreateRefundRequest_DuplicateActiveRequest_ThrowsException() {
        CreateSupportRefundRequest request = CreateSupportRefundRequest.builder()
                .transactionId(1L)
                .category("DUPLICATE_PAYMENT")
                .requestedAmount(new BigDecimal("49.99"))
                .build();

        when(refundRequestRepository.countByTransactionIdAndStatusNotIn(eq(1L), anyCollection())).thenReturn(1L);

        assertThrows(IllegalStateException.class, () ->
                refundRequestService.createRefundRequest(request, agentPrincipal));
    }

    @Test
    @DisplayName("Test 3: createRefundRequest with ineligible amount sets UNDER_INVESTIGATION")
    void testCreateRefundRequest_IneligibleAmount_SetsUnderInvestigation() {
        CreateSupportRefundRequest request = CreateSupportRefundRequest.builder()
                .transactionId(1L)
                .category("SERVICE_DISSATISFACTION")
                .requestedAmount(new BigDecimal("150.00"))
                .customerReason("Refund request exceeding balance")
                .build();

        when(refundRequestRepository.countByTransactionIdAndStatusNotIn(eq(1L), anyCollection())).thenReturn(0L);
        when(transactionRepository.findById(1L)).thenReturn(Optional.of(testTransaction));
        when(eligibilityService.evaluateEligibility(eq(1L), any(), any()))
                .thenReturn(RefundEligibilityResponseDto.builder()
                        .eligible(false)
                        .rejectionReasons(List.of("Requested amount exceeds remaining refundable balance"))
                        .build());
        when(approvalPolicyRepository.findByActiveTrueOrderByMinAmountAsc())
                .thenReturn(List.of(tier1Policy, tier2Policy));
        when(refundRequestRepository.save(any(SupportRefundRequestEntity.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        RefundRequestResponse response = refundRequestService.createRefundRequest(request, agentPrincipal);

        assertNotNull(response);
        assertEquals("UNDER_INVESTIGATION", response.getStatus());
        assertEquals("INELIGIBLE", response.getEligibilityOutcome());
        assertTrue(response.getEligibilityReasons().contains("exceeds remaining refundable balance"));
    }

    @Test
    @DisplayName("Test 4: submitApproval blocks self-approval (separation of duties violation)")
    void testSubmitApproval_SeparationOfDuties_RequesterCannotSelfApprove() {
        SupportRefundRequestEntity refundRequest = SupportRefundRequestEntity.builder()
                .id(1L)
                .refundRequestReference("RREQ-2026-0001")
                .requestedByUserId("101")
                .status("AWAITING_APPROVAL")
                .currentApprovalLevel(0)
                .requiredApprovalLevels(1)
                .requestedAmount(new BigDecimal("49.99"))
                .build();

        when(refundRequestRepository.findById(1L)).thenReturn(Optional.of(refundRequest));

        SubmitRefundApprovalRequest request = SubmitRefundApprovalRequest.builder()
                .decision("APPROVED")
                .decisionReason("Self approval attempt")
                .build();

        // Requester (101) attempts to approve
        assertThrows(SecurityException.class, () ->
                refundApprovalService.submitApproval(1L, request, agentPrincipal));
    }

    @Test
    @DisplayName("Test 5: submitApproval blocks duplicate level approval by same approver")
    void testSubmitApproval_SeparationOfDuties_ApproverCannotApproveMultipleLevels() {
        SupportRefundRequestEntity refundRequest = SupportRefundRequestEntity.builder()
                .id(2L)
                .refundRequestReference("RREQ-2026-0002")
                .requestedByUserId("101")
                .status("AWAITING_APPROVAL")
                .currentApprovalLevel(1)
                .requiredApprovalLevels(2)
                .requestedAmount(new BigDecimal("500.00"))
                .build();

        SupportRefundApprovalEntity priorApproval = SupportRefundApprovalEntity.builder()
                .id(1L)
                .refundRequestId(2L)
                .approverId("102")
                .approvalLevel(1)
                .decision("APPROVED")
                .build();

        when(refundRequestRepository.findById(2L)).thenReturn(Optional.of(refundRequest));
        when(approvalRepository.findByRefundRequestIdAndApproverId(2L, "102"))
                .thenReturn(Optional.of(priorApproval));

        SubmitRefundApprovalRequest request = SubmitRefundApprovalRequest.builder()
                .decision("APPROVED")
                .decisionReason("Second level approval attempt by same user")
                .build();

        assertThrows(SecurityException.class, () ->
                refundApprovalService.submitApproval(2L, request, approverPrincipal));
    }

    @Test
    @DisplayName("Test 6: submitApproval multi-level approval requires all levels before APPROVED status")
    void testSubmitApproval_MultiLevelApproval_RequiresAllLevelsBeforeApproved() {
        SupportRefundRequestEntity refundRequest = SupportRefundRequestEntity.builder()
                .id(3L)
                .refundRequestReference("RREQ-2026-0003")
                .requestedByUserId("101")
                .status("AWAITING_APPROVAL")
                .currentApprovalLevel(0)
                .requiredApprovalLevels(2)
                .requestedAmount(new BigDecimal("500.00"))
                .approvalPolicyId(2L)
                .build();

        when(refundRequestRepository.findById(3L)).thenReturn(Optional.of(refundRequest));
        when(approvalRepository.findByRefundRequestIdAndApproverId(eq(3L), anyString()))
                .thenReturn(Optional.empty());
        when(approvalPolicyRepository.findById(2L)).thenReturn(Optional.of(tier2Policy));
        when(approvalRepository.save(any(SupportRefundApprovalEntity.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        SubmitRefundApprovalRequest level1Request = SubmitRefundApprovalRequest.builder()
                .decision("APPROVED")
                .decisionReason("Level 1 specialist verification passed")
                .build();

        // Level 1 approval by Specialist 102
        RefundApprovalResponse level1Response = refundApprovalService.submitApproval(3L, level1Request, approverPrincipal);

        assertNotNull(level1Response);
        assertEquals(1, level1Response.getApprovalLevel());
        assertEquals("AWAITING_APPROVAL", refundRequest.getStatus(), "Should still be AWAITING_APPROVAL after level 1");
        assertNull(refundRequest.getApprovedAmount());

        // Level 2 approval by Manager 103
        SubmitRefundApprovalRequest level2Request = SubmitRefundApprovalRequest.builder()
                .decision("APPROVED")
                .decisionReason("Level 2 manager authorization granted")
                .build();

        RefundApprovalResponse level2Response = refundApprovalService.submitApproval(3L, level2Request, managerPrincipal);

        assertNotNull(level2Response);
        assertEquals(2, level2Response.getApprovalLevel());
        assertEquals("APPROVED", refundRequest.getStatus(), "Should be fully APPROVED after level 2");
        assertEquals(new BigDecimal("500.00"), refundRequest.getApprovedAmount());
    }

    @Test
    @DisplayName("Test 7: submitApproval with REJECTED transitions request to REJECTED")
    void testSubmitApproval_Rejection_TransitionsToRejected() {
        SupportRefundRequestEntity refundRequest = SupportRefundRequestEntity.builder()
                .id(4L)
                .refundRequestReference("RREQ-2026-0004")
                .requestedByUserId("101")
                .status("AWAITING_APPROVAL")
                .currentApprovalLevel(0)
                .requiredApprovalLevels(1)
                .requestedAmount(new BigDecimal("49.99"))
                .build();

        when(refundRequestRepository.findById(4L)).thenReturn(Optional.of(refundRequest));
        when(approvalRepository.findByRefundRequestIdAndApproverId(4L, "102")).thenReturn(Optional.empty());
        when(approvalRepository.save(any(SupportRefundApprovalEntity.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        SubmitRefundApprovalRequest request = SubmitRefundApprovalRequest.builder()
                .decision("REJECTED")
                .decisionReason("Customer dispute evidence refuted by logs")
                .build();

        RefundApprovalResponse response = refundApprovalService.submitApproval(4L, request, approverPrincipal);

        assertNotNull(response);
        assertEquals("REJECTED", response.getDecision());
        assertEquals("REJECTED", refundRequest.getStatus());
        assertEquals("Customer dispute evidence refuted by logs", refundRequest.getRejectionReason());
    }

    @Test
    @DisplayName("Test 8: executeRefund calls billing orchestration and sets SUCCEEDED")
    void testExecuteRefund_Success_CallsBillingOrchestration() {
        SupportRefundRequestEntity refundRequest = SupportRefundRequestEntity.builder()
                .id(5L)
                .refundRequestReference("RREQ-2026-0005")
                .transactionId(1L)
                .requestedAmount(new BigDecimal("49.99"))
                .approvedAmount(new BigDecimal("49.99"))
                .currency("USD")
                .status("APPROVED")
                .build();

        when(refundRequestRepository.findById(5L)).thenReturn(Optional.of(refundRequest));
        when(refundOrchestrationService.requestRefund(any(), anyLong(), anyString(), anyString()))
                .thenReturn(RefundResponseDto.builder()
                        .id(77L)
                        .refundNo("REF-77001")
                        .providerRefundId("re_test_gateway_123")
                        .status(RefundStatus.SUCCEEDED)
                        .build());
        when(refundRequestRepository.save(any(SupportRefundRequestEntity.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        ExecuteRefundRequestDto execDto = ExecuteRefundRequestDto.builder()
                .executionNotes("Executing authorized refund")
                .build();

        RefundExecutionResultDto result = refundExecutionService.executeRefund(5L, execDto, approverPrincipal);

        assertNotNull(result);
        assertEquals("SUCCEEDED", result.getStatus());
        assertEquals(77L, result.getFinancialRefundId());
        assertEquals("re_test_gateway_123", result.getProviderRefundId());
        assertEquals("SUCCEEDED", refundRequest.getStatus());
        assertNotNull(refundRequest.getExecutedAt());
        assertNotNull(refundRequest.getCompletedAt());
        verify(auditService).logRefundEvent(eq(5L), isNull(), eq("REFUND_EXECUTED"), eq("APPROVED"), eq("SUCCEEDED"), any(), any(), any(), any());
    }

    @Test
    @DisplayName("Test 9: executeRefund throws IllegalStateException when request is not APPROVED")
    void testExecuteRefund_NotApproved_ThrowsException() {
        SupportRefundRequestEntity refundRequest = SupportRefundRequestEntity.builder()
                .id(6L)
                .refundRequestReference("RREQ-2026-0006")
                .status("AWAITING_APPROVAL")
                .build();

        when(refundRequestRepository.findById(6L)).thenReturn(Optional.of(refundRequest));

        ExecuteRefundRequestDto execDto = ExecuteRefundRequestDto.builder().build();

        assertThrows(IllegalStateException.class, () ->
                refundExecutionService.executeRefund(6L, execDto, approverPrincipal));
    }

    @Test
    @DisplayName("Test 10: paymentDispute create and resolve lifecycle operates cleanly")
    void testPaymentDispute_CreateAndResolve_Success() {
        CreatePaymentDisputeRequest createReq = CreatePaymentDisputeRequest.builder()
                .transactionId(1L)
                .category("DUPLICATE_CHARGE")
                .priority("HIGH")
                .customerStatement("Duplicate charge of 49.99 on card 4111 1111 1111 1234")
                .disputedAmount(new BigDecimal("49.99"))
                .currency("USD")
                .build();

        when(disputeRepository.save(any(SupportPaymentDisputeEntity.class)))
                .thenAnswer(inv -> {
                    SupportPaymentDisputeEntity e = inv.getArgument(0);
                    e.setId(50L);
                    return e;
                });

        PaymentDisputeResponse created = paymentDisputeService.createDispute(createReq, agentPrincipal);

        assertNotNull(created);
        assertEquals("OPEN", created.getStatus());
        assertEquals("HIGH", created.getPriority());
        assertEquals(new BigDecimal("49.99"), created.getDisputedAmount());
        assertFalse(created.getCustomerStatement().contains("4111 1111 1111 1234"), "Statement must be sanitized");

        // Resolve dispute
        SupportPaymentDisputeEntity disputeEntity = SupportPaymentDisputeEntity.builder()
                .id(50L)
                .disputeReference("PDISP-2026-0001")
                .status("UNDER_INVESTIGATION")
                .disputedAmount(new BigDecimal("49.99"))
                .build();

        when(disputeRepository.findById(50L)).thenReturn(Optional.of(disputeEntity));

        ResolvePaymentDisputeRequest resolveReq = ResolvePaymentDisputeRequest.builder()
                .resolutionOutcome("REFUND_ISSUED")
                .resolutionSummary("Dispute validated; full refund approved and executed.")
                .build();

        PaymentDisputeResponse resolved = paymentDisputeService.resolveDispute(50L, resolveReq, approverPrincipal);

        assertNotNull(resolved);
        assertEquals("RESOLVED", resolved.getStatus());
        assertEquals("REFUND_ISSUED", resolved.getResolutionOutcome());
        assertEquals("REFUND_ISSUED", disputeEntity.getResolutionOutcome());
        assertNotNull(disputeEntity.getResolvedAt());
    }
}
