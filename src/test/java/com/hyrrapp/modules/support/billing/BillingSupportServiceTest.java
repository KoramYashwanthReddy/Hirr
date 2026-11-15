package com.hyrrapp.modules.support.billing;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.billing.entity.PaymentTransactionEntity;
import com.hyrrapp.modules.billing.repository.PaymentTransactionRepository;
import com.hyrrapp.modules.billing.entitlement.SubscriptionEntitlementRepository;
import com.hyrrapp.modules.billing.repository.SubscriptionPlanRepository;
import com.hyrrapp.modules.billing.repository.SubscriptionRepository;
import com.hyrrapp.modules.support.billing.dto.*;
import com.hyrrapp.modules.support.billing.entity.*;
import com.hyrrapp.modules.support.billing.repository.*;
import com.hyrrapp.modules.support.billing.sanitizer.BillingSecretSanitizer;
import com.hyrrapp.modules.support.billing.service.impl.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class BillingSupportServiceTest {

    @Mock
    private SupportBillingCaseRepository caseRepository;

    @Mock
    private SupportBillingInvestigationRepository investigationRepository;

    @Mock
    private SupportBillingRefundInquiryRepository refundInquiryRepository;

    @Mock
    private SupportBillingEscalationRepository escalationRepository;

    @Mock
    private SupportBillingInternalNoteRepository noteRepository;

    @Mock
    private SupportBillingCommunicationRepository communicationRepository;

    @Mock
    private SupportBillingCaseEventRepository eventRepository;

    @Mock
    private PaymentTransactionRepository paymentTransactionRepository;

    @Mock
    private SubscriptionRepository subscriptionRepository;

    @Mock
    private SubscriptionPlanRepository subscriptionPlanRepository;

    @Mock
    private SubscriptionEntitlementRepository entitlementRepository;

    @Spy
    private BillingSecretSanitizer sanitizer = new BillingSecretSanitizer();

    @Spy
    private ObjectMapper objectMapper = new ObjectMapper();

    @InjectMocks
    private BillingSupportCaseServiceImpl caseService;

    @InjectMocks
    private BillingInvestigationServiceImpl investigationService;

    @InjectMocks
    private BillingRefundInquiryServiceImpl refundInquiryService;

    @InjectMocks
    private BillingEscalationServiceImpl escalationService;

    @InjectMocks
    private BillingCommunicationServiceImpl communicationService;

    private UserPrincipal specialistPrincipal;
    private UserPrincipal auditorPrincipal;

    @BeforeEach
    void setUp() {
        specialistPrincipal = UserPrincipal.builder()
                .id(101L)
                .email("billing_specialist@hyrrapp.com")
                .firstName("Billing")
                .lastName("Specialist")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_BILLING_SUPPORT_SPECIALIST")))
                .build();

        auditorPrincipal = UserPrincipal.builder()
                .id(202L)
                .email("support_auditor@hyrrapp.com")
                .firstName("Support")
                .lastName("Auditor")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_SUPPORT_AUDITOR")))
                .build();
    }

    @Test
    @DisplayName("Create Billing Case - Success with Secret & Card Sanitization")
    void testCreateBillingCaseSuccess() {
        CreateBillingCaseRequest request = CreateBillingCaseRequest.builder()
                .category("PAYMENT_FAILURE")
                .title("Charge failed for card 4111111111111111 with token eyJhbGciOi.eyJzdWIi.signature")
                .summary("Customer reported error with CVV: 123 and secret=\"mySuperSecretKey\"")
                .priority("HIGH")
                .severity("HIGH")
                .userId(1001L)
                .companyId(5001L)
                .subscriptionId(3001L)
                .transactionId(9001L)
                .build();

        when(caseRepository.count()).thenReturn(0L);
        when(caseRepository.save(any(SupportBillingCaseEntity.class))).thenAnswer(inv -> {
            SupportBillingCaseEntity e = inv.getArgument(0);
            e.setId(1L);
            e.setCreatedAt(LocalDateTime.now());
            e.setUpdatedAt(LocalDateTime.now());
            return e;
        });

        BillingCaseResponse response = caseService.createCase(request, specialistPrincipal);

        assertNotNull(response);
        assertNotNull(response.getCaseId());
        assertTrue(response.getCaseId().startsWith("BCASE-"));
        assertTrue(response.getCaseReference().startsWith("BC-"));
        assertEquals("OPEN", response.getStatus());

        // Verify credit card and secrets are sanitized
        assertTrue(response.getTitle().contains("****-****-****-1111"));
        assertTrue(response.getTitle().contains("[REDACTED_JWT]"));
        assertTrue(response.getSummary().contains("[REDACTED_CVV]"));
        assertTrue(response.getSummary().contains("[REDACTED]"));

        verify(caseRepository).save(any(SupportBillingCaseEntity.class));
        verify(eventRepository).save(any(SupportBillingCaseEventEntity.class));
    }

    @Test
    @DisplayName("Create Billing Case - Auditor Zero-Mutation Guard Blocks Auditor")
    void testCreateBillingCaseAuditorBlocked() {
        CreateBillingCaseRequest request = CreateBillingCaseRequest.builder()
                .category("PAYMENT_FAILURE")
                .title("Auditor attempted case creation")
                .build();

        assertThrows(AccessDeniedException.class, () -> caseService.createCase(request, auditorPrincipal));
        verify(caseRepository, never()).save(any());
    }

    @Test
    @DisplayName("Assign Case - Success transitions to ASSIGNED")
    void testAssignBillingCaseSuccess() {
        SupportBillingCaseEntity entity = SupportBillingCaseEntity.builder()
                .id(1L)
                .caseId("BCASE-2026-0001")
                .caseReference("BC-ABC12345")
                .status("OPEN")
                .title("Renewal issue")
                .category("SUBSCRIPTION_RENEWAL_ISSUE")
                .createdById("101")
                .createdByName("Specialist")
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();

        when(caseRepository.findById(1L)).thenReturn(Optional.of(entity));
        when(caseRepository.save(any(SupportBillingCaseEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        AssignBillingCaseRequest assignReq = AssignBillingCaseRequest.builder()
                .specialistId("spec-505")
                .specialistName("Alex Specialist")
                .teamId("team-billing")
                .teamName("Billing Specialists")
                .build();

        BillingCaseResponse response = caseService.assignCase(1L, assignReq, specialistPrincipal);

        assertNotNull(response);
        assertEquals("ASSIGNED", response.getStatus());
        assertEquals("spec-505", response.getAssignedSpecialistId());
        assertEquals("Alex Specialist", response.getAssignedSpecialistName());
        verify(eventRepository).save(any(SupportBillingCaseEventEntity.class));
    }

    @Test
    @DisplayName("Transition Status - Valid transition succeeds")
    void testTransitionStatusSuccess() {
        SupportBillingCaseEntity entity = SupportBillingCaseEntity.builder()
                .id(1L)
                .caseId("BCASE-2026-0001")
                .status("ASSIGNED")
                .title("Test Case")
                .build();

        when(caseRepository.findById(1L)).thenReturn(Optional.of(entity));
        when(caseRepository.save(any(SupportBillingCaseEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        TransitionBillingCaseRequest req = TransitionBillingCaseRequest.builder()
                .targetStatus("INVESTIGATING")
                .reason("Beginning transaction reconciliation")
                .build();

        BillingCaseResponse response = caseService.transitionStatus(1L, req, specialistPrincipal);
        assertEquals("INVESTIGATING", response.getStatus());
    }

    @Test
    @DisplayName("Transition Status - Invalid lifecycle transition throws BadRequestException")
    void testTransitionStatusInvalidLifecycle() {
        SupportBillingCaseEntity entity = SupportBillingCaseEntity.builder()
                .id(1L)
                .caseId("BCASE-2026-0001")
                .status("RESOLVED")
                .title("Resolved Case")
                .build();

        when(caseRepository.findById(1L)).thenReturn(Optional.of(entity));

        TransitionBillingCaseRequest req = TransitionBillingCaseRequest.builder()
                .targetStatus("INVESTIGATING")
                .build();

        assertThrows(BadRequestException.class, () -> caseService.transitionStatus(1L, req, specialistPrincipal));
    }

    @Test
    @DisplayName("Resolve Case - Success with Outcome and Sanitized Notes")
    void testResolveBillingCaseSuccess() {
        SupportBillingCaseEntity entity = SupportBillingCaseEntity.builder()
                .id(1L)
                .caseId("BCASE-2026-0001")
                .status("INVESTIGATING")
                .title("Payment discrepancy")
                .build();

        when(caseRepository.findById(1L)).thenReturn(Optional.of(entity));
        when(caseRepository.save(any(SupportBillingCaseEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        ResolveBillingCaseRequest req = ResolveBillingCaseRequest.builder()
                .outcome("PAYMENT_STATUS_CLARIFIED")
                .notes("Explained authorization hold for card 5500000000000004 with secret=\"topSecret\"")
                .build();

        BillingCaseResponse response = caseService.resolveCase(1L, req, specialistPrincipal);

        assertEquals("RESOLVED", response.getStatus());
        assertEquals("PAYMENT_STATUS_CLARIFIED", response.getResolutionOutcome());
        assertTrue(response.getResolutionNotes().contains("****-****-****-0004"));
        assertTrue(response.getResolutionNotes().contains("[REDACTED]"));
        assertNotNull(response.getResolvedAt());
    }

    @Test
    @DisplayName("Reopen Case - Success from RESOLVED to REOPENED")
    void testReopenBillingCaseSuccess() {
        SupportBillingCaseEntity entity = SupportBillingCaseEntity.builder()
                .id(1L)
                .caseId("BCASE-2026-0001")
                .status("RESOLVED")
                .title("Closed Case")
                .build();

        when(caseRepository.findById(1L)).thenReturn(Optional.of(entity));
        when(caseRepository.save(any(SupportBillingCaseEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        ReopenBillingCaseRequest req = ReopenBillingCaseRequest.builder()
                .reason("Customer reported charge recurred on card 4111111111111111")
                .notes("Reopening for secondary gateway audit")
                .build();

        BillingCaseResponse response = caseService.reopenCase(1L, req, specialistPrincipal);

        assertEquals("REOPENED", response.getStatus());
        verify(eventRepository).save(any(SupportBillingCaseEventEntity.class));
    }

    @Test
    @DisplayName("Refund Inquiry - Validation fails when requested amount exceeds transaction amount")
    void testRefundInquiryExceedsTransactionAmount() {
        SupportBillingCaseEntity caseEntity = SupportBillingCaseEntity.builder()
                .id(1L)
                .status("INVESTIGATING")
                .build();

        when(caseRepository.findById(1L)).thenReturn(Optional.of(caseEntity));

        PaymentTransactionEntity tx = PaymentTransactionEntity.builder()
                .id(9001L)
                .transactionNo("TXN-100")
                .amount(new BigDecimal("100.00"))
                .build();

        when(paymentTransactionRepository.findById(9001L)).thenReturn(Optional.of(tx));

        CreateRefundInquiryRequest req = CreateRefundInquiryRequest.builder()
                .transactionId(9001L)
                .requestedAmount(new BigDecimal("250.00")) // Exceeds 100.00
                .refundReason("Customer dissatisfaction")
                .build();

        assertThrows(BadRequestException.class, () -> refundInquiryService.createRefundInquiry(1L, req, specialistPrincipal));
    }

    @Test
    @DisplayName("Refund Inquiry - Review Escalate to Finance transitions Case to AWAITING_FINANCIAL_ACTION")
    void testRefundInquiryReviewEscalateToFinance() {
        SupportBillingRefundInquiryEntity inq = SupportBillingRefundInquiryEntity.builder()
                .id(10L)
                .inquiryReference("BRFINQ-2026-0001")
                .caseId(1L)
                .inquiryStatus("SUBMITTED")
                .requestedAmount(new BigDecimal("50.00"))
                .build();

        SupportBillingCaseEntity caseEntity = SupportBillingCaseEntity.builder()
                .id(1L)
                .status("INVESTIGATING")
                .build();

        when(refundInquiryRepository.findById(10L)).thenReturn(Optional.of(inq));
        when(refundInquiryRepository.save(any(SupportBillingRefundInquiryEntity.class))).thenAnswer(inv -> inv.getArgument(0));
        when(caseRepository.findById(1L)).thenReturn(Optional.of(caseEntity));
        when(caseRepository.save(any(SupportBillingCaseEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        ReviewRefundInquiryRequest req = ReviewRefundInquiryRequest.builder()
                .reviewAction("ESCALATE_TO_FINANCE")
                .notes("Eligible under 14-day money-back guarantee")
                .escalationReference("FIN-ESC-001")
                .build();

        RefundInquiryResponse response = refundInquiryService.reviewRefundInquiry(10L, req, specialistPrincipal);

        assertEquals("ESCALATED_TO_FINANCE", response.getInquiryStatus());
        assertEquals("FIN-ESC-001", response.getFinancialEscalationReference());
        assertEquals("AWAITING_FINANCIAL_ACTION", caseEntity.getStatus());
    }

    @Test
    @DisplayName("Billing Secret Sanitizer - Comprehensive PCI-DSS & Credential Redaction")
    void testBillingSecretSanitizerCardMasking() {
        String input = "Customer used Visa 4111 1111 1111 1111 and Mastercard 5105105105105100 with cvv: 456. " +
                "Header Authorization: Bearer eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.eyJzdWIiOiIxMjM0NTY3ODkwIiwibmFtZSI6IkpvaG4gRG9lIiwiaWF0IjoxNTE2MjM5MDIyfQ.SflKxwRJSMeKKF2QT4fwpMeJf36POk6yJV_adQssw5c " +
                "and password=\"P@ssw0rd123!\".";

        String sanitized = sanitizer.sanitize(input);

        assertFalse(sanitized.contains("4111 1111 1111 1111"));
        assertFalse(sanitized.contains("5105105105105100"));
        assertFalse(sanitized.contains("456"));
        assertFalse(sanitized.contains("P@ssw0rd123!"));
        assertTrue(sanitized.contains("****-****-****-1111"));
        assertTrue(sanitized.contains("****-****-****-5100"));
        assertTrue(sanitized.contains("[REDACTED_CVV]"));
        assertTrue(sanitized.contains("[REDACTED_JWT]"));
        assertTrue(sanitized.contains("[REDACTED]"));
    }
}
