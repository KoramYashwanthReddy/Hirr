package com.hyrrapp.modules.billing;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.email.dto.EmailResponse;
import com.hyrrapp.modules.email.dto.SendEmailRequest;
import com.hyrrapp.modules.email.entity.EmailMessage;
import com.hyrrapp.modules.email.entity.EmailStatus;
import com.hyrrapp.modules.email.entity.EmailType;
import com.hyrrapp.modules.email.repository.EmailMessageRepository;
import com.hyrrapp.modules.email.service.EmailCommunicationService;
import com.hyrrapp.modules.billing.entity.*;
import com.hyrrapp.modules.billing.repository.SubscriptionPlanRepository;
import com.hyrrapp.modules.billing.service.BillingNotificationService;
import com.hyrrapp.modules.billing.service.impl.BillingNotificationServiceImpl;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import com.hyrrapp.modules.superadmin.service.SuperAdminAuditLogService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class BillingNotificationTest {

    @Mock
    private EmailCommunicationService emailCommunicationService;

    @Mock
    private EmailMessageRepository emailMessageRepository;

    @Mock
    private SuperAdminAuditLogService auditLogService;

    @Mock
    private CompanyRepository companyRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private SubscriptionPlanRepository subscriptionPlanRepository;

    @Mock
    private com.hyrrapp.modules.billing.repository.SubscriptionRepository subscriptionRepository;

    private BillingNotificationService billingNotificationService;

    @BeforeEach
    void setUp() {
        billingNotificationService = new BillingNotificationServiceImpl(
                emailCommunicationService,
                emailMessageRepository,
                auditLogService,
                companyRepository,
                userRepository,
                subscriptionPlanRepository,
                subscriptionRepository
        );
    }

    @Test
    @DisplayName("Should send payment confirmation notification with correct variables")
    void testSendPaymentConfirmationNotification() {
        PaymentTransactionEntity tx = PaymentTransactionEntity.builder()
                .id(101L)
                .transactionNo("TXN-101")
                .providerPaymentId("pay_mock123")
                .customerEmail("billing@example.com")
                .customerName("Acme Corp")
                .amount(new BigDecimal("6999.00"))
                .currency("INR")
                .customerType(PlanAudience.COMPANY)
                .build();

        InvoiceEntity invoice = InvoiceEntity.builder()
                .id(201L)
                .invoiceNumber("INV-20261010-1001")
                .totalAmount(new BigDecimal("8258.82"))
                .currency("INR")
                .build();

        billingNotificationService.sendPaymentConfirmationNotification(tx, invoice);

        ArgumentCaptor<SendEmailRequest> captor = ArgumentCaptor.forClass(SendEmailRequest.class);
        verify(emailCommunicationService).sendEmail(captor.capture());

        SendEmailRequest req = captor.getValue();
        assertNotNull(req);
        assertEquals("billing@example.com", req.getRecipientEmail());
        assertEquals(EmailType.PAYMENT_CONFIRMATION, req.getEmailType());
        assertEquals("INV-20261010-1001", req.getTemplateVariables().get("invoice_number"));
        assertEquals("6999.00", req.getTemplateVariables().get("amount"));
    }

    @Test
    @DisplayName("Should send payment failure notification with failure reason")
    void testSendPaymentFailedNotification() {
        PaymentTransactionEntity tx = PaymentTransactionEntity.builder()
                .id(102L)
                .customerEmail("user@example.com")
                .customerName("Jane Doe")
                .amount(new BigDecimal("2499.00"))
                .currency("INR")
                .customerType(PlanAudience.INDIVIDUAL_USER)
                .build();

        billingNotificationService.sendPaymentFailedNotification(tx, "Card expired");

        ArgumentCaptor<SendEmailRequest> captor = ArgumentCaptor.forClass(SendEmailRequest.class);
        verify(emailCommunicationService).sendEmail(captor.capture());

        SendEmailRequest req = captor.getValue();
        assertEquals("user@example.com", req.getRecipientEmail());
        assertEquals(EmailType.PAYMENT_FAILED, req.getEmailType());
        assertEquals("Card expired", req.getTemplateVariables().get("failure_reason"));
    }

    @Test
    @DisplayName("Should calculate notification dashboard statistics accurately")
    void testGetBillingNotificationStats() {
        when(emailMessageRepository.count()).thenReturn(100L);
        when(emailMessageRepository.countByStatusIn(anyList())).thenReturn(85L).thenReturn(10L);
        when(emailMessageRepository.countByStatus(EmailStatus.FAILED)).thenReturn(5L);

        EmailMessage sampleMsg = EmailMessage.builder()
                .id(1L)
                .recipientEmail("test@example.com")
                .emailType(EmailType.PAYMENT_CONFIRMATION)
                .status(EmailStatus.SENT)
                .createdAt(LocalDateTime.now())
                .build();

        Page<EmailMessage> page = new PageImpl<>(List.of(sampleMsg));
        when(emailMessageRepository.findAll(any(Pageable.class))).thenReturn(page);

        Map<String, Object> stats = billingNotificationService.getBillingNotificationStats();

        assertEquals(100L, stats.get("totalNotifications"));
        assertEquals(85L, stats.get("acceptedDelivered"));
        assertEquals(10L, stats.get("pendingProcessing"));
        assertEquals(5L, stats.get("failed"));
        assertNotNull(stats.get("recentActivity"));
    }

    @Test
    @DisplayName("Should retry failed billing notification and record audit log")
    void testRetryBillingNotification() {
        EmailMessage msg = EmailMessage.builder()
                .id(50L)
                .recipientEmail("failed@example.com")
                .emailType(EmailType.RENEWAL_FAILED)
                .status(EmailStatus.FAILED)
                .build();

        when(emailMessageRepository.findById(50L)).thenReturn(Optional.of(msg));

        EmailResponse response = EmailResponse.builder()
                .id(50L)
                .recipientEmail("failed@example.com")
                .status(EmailStatus.SENT)
                .build();

        when(emailCommunicationService.retryFailedEmail(50L, "failed@example.com")).thenReturn(response);

        EmailResponse result = billingNotificationService.retryBillingNotification(50L, "admin@hyrrapp.com");

        assertNotNull(result);
        assertEquals(EmailStatus.SENT, result.getStatus());
        verify(auditLogService).logAction(eq(1L), eq("admin@hyrrapp.com"), eq(50L), eq("failed@example.com"), eq("RETRY_BILLING_NOTIFICATION"), anyString());
    }

    @Test
    @DisplayName("Should process scheduled retries for failed retryable notifications")
    void testProcessScheduledRetries() {
        EmailMessage failedMsg = EmailMessage.builder()
                .id(77L)
                .recipientEmail("retry@example.com")
                .status(EmailStatus.FAILED)
                .attemptCount(1)
                .build();

        when(emailMessageRepository.findByStatusInAndAttemptCountLessThan(anyList(), eq(3), any(Pageable.class)))
                .thenReturn(List.of(failedMsg));

        EmailResponse retryResponse = EmailResponse.builder()
                .id(77L)
                .status(EmailStatus.SENT)
                .build();

        when(emailCommunicationService.retryFailedEmail(77L, "retry@example.com")).thenReturn(retryResponse);

        Map<String, Object> summary = billingNotificationService.processScheduledRetries();

        assertEquals(1, summary.get("attempted"));
        assertEquals(1, summary.get("succeeded"));
        assertEquals(0, summary.get("failed"));
    }
}
