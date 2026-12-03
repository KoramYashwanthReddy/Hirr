package com.hyrrapp.modules.email.service;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.common.persistence.PostgresIdempotentInsert;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.email.dto.EmailProviderResult;
import com.hyrrapp.modules.email.config.EmailProperties;
import com.hyrrapp.modules.email.dto.EmailResponse;
import com.hyrrapp.modules.email.dto.SendEmailRequest;
import com.hyrrapp.modules.email.entity.EmailMessage;
import com.hyrrapp.modules.email.entity.EmailStatus;
import com.hyrrapp.modules.email.entity.EmailType;
import com.hyrrapp.modules.email.provider.EmailProvider;
import com.hyrrapp.modules.email.repository.EmailMessageRepository;
import com.hyrrapp.modules.email.service.impl.EmailCommunicationServiceImpl;
import com.hyrrapp.modules.email.template.EmailTemplateService;
import com.hyrrapp.modules.integration.vault.crypto.EncryptedPayload;
import com.hyrrapp.modules.integration.vault.crypto.VaultEncryptionService;
import com.hyrrapp.modules.notification.entity.NotificationPreference;
import com.hyrrapp.modules.notification.repository.NotificationPreferenceRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionStatus;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class EmailCommunicationServiceTest {

    @Mock
    private EmailMessageRepository emailMessageRepository;

    @Mock
    private EmailProvider emailProvider;

    @Mock
    private EmailTemplateService emailTemplateService;

    @Mock
    private UserRepository userRepository;

    @Mock
    private NotificationPreferenceRepository notificationPreferenceRepository;

    @Mock
    private EmailProperties emailProperties;

    @Mock
    private PlatformTransactionManager transactionManager;

    @Mock
    private TransactionStatus transactionStatus;

    @Mock
    private PostgresIdempotentInsert idempotentInsert;

    @Mock
    private VaultEncryptionService vaultEncryptionService;

    @InjectMocks
    private EmailCommunicationServiceImpl emailCommunicationService;

    private User testUser;

    @BeforeEach
    void setUp() {
        org.mockito.Mockito.lenient().when(transactionManager.getTransaction(any())).thenReturn(transactionStatus);
        testUser = User.builder()
                .id(1L)
                .name("Alice Smith")
                .firstName("Alice")
                .lastName("Smith")
                .email("alice@example.com")
                .role(Role.USER)
                .active(true)
                .build();
    }

    @Test
    @DisplayName("sendEmail: persists a QUEUED email without calling the provider")
    void testSendEmailSuccess() {
        SendEmailRequest request = SendEmailRequest.builder()
                .userId(1L)
                .recipientEmail("alice@example.com")
                .recipientName("Alice")
                .emailType(EmailType.APPLICATION_CREATED)
                .templateVariables(Map.of("company", "Google", "jobTitle", "Engineer"))
                .build();

        when(userRepository.findById(1L)).thenReturn(Optional.of(testUser));
        when(notificationPreferenceRepository.findByUserId(1L)).thenReturn(Optional.empty()); // default enabled
        when(emailTemplateService.getDefaultSubject(eq(EmailType.APPLICATION_CREATED), any()))
                .thenReturn("New Application: Google");
        when(emailTemplateService.render(eq(EmailType.APPLICATION_CREATED), any()))
                .thenReturn("<html>Rendered Google</html>");

        when(emailMessageRepository.saveAndFlush(any(EmailMessage.class))).thenAnswer(inv -> {
            EmailMessage msg = inv.getArgument(0);
            if (msg.getId() == null) {
                msg.setId(10L);
                msg.setCreatedAt(LocalDateTime.now());
            }
            return msg;
        });

        EmailResponse response = emailCommunicationService.sendEmail(request);

        assertThat(response).isNotNull();
        assertThat(response.getId()).isEqualTo(10L);
        assertThat(response.getStatus()).isEqualTo(EmailStatus.QUEUED);
        assertThat(response.getAttemptCount()).isZero();
        assertThat(response.getSentAt()).isNull();
        assertThat(response.getFailureReason()).isNull();
        verify(emailProvider, never()).send(any());
    }

    @Test
    @DisplayName("password reset email is encrypted in the outbox and decrypted only for delivery")
    void passwordResetEmailProtectsRecoveryTokenAtRest() {
        String rawBody = "<a href='https://app.example/reset#token=one-time-secret'>Reset password</a>";
        EncryptedPayload encrypted = new EncryptedPayload("ciphertext", "nonce", "key-v1", "AES/GCM/NoPadding");
        when(emailTemplateService.render(eq(EmailType.PASSWORD_RESET), any())).thenReturn(rawBody);
        String aad = "email:password-reset:rendered-body:v1:alice@example.com";
        when(vaultEncryptionService.encrypt(eq(rawBody), eq(aad)))
                .thenReturn(encrypted);
        when(emailMessageRepository.saveAndFlush(any(EmailMessage.class))).thenAnswer(invocation -> {
            EmailMessage message = invocation.getArgument(0);
            message.setId(42L);
            message.setCreatedAt(LocalDateTime.now());
            return message;
        });

        emailCommunicationService.sendEmail(SendEmailRequest.builder()
                .recipientEmail("alice@example.com")
                .emailType(EmailType.PASSWORD_RESET)
                .subject("Reset password")
                .build());

        // Inspect the entity passed to persistence, which is the same object returned by saveAndFlush.
        org.mockito.ArgumentCaptor<EmailMessage> storedCaptor = org.mockito.ArgumentCaptor.forClass(EmailMessage.class);
        verify(emailMessageRepository).saveAndFlush(storedCaptor.capture());
        EmailMessage persisted = storedCaptor.getValue();
        assertThat(persisted.getRenderedBody()).startsWith("vault:v1:");
        assertThat(persisted.getRenderedBody()).doesNotContain("one-time-secret");

        when(emailProperties.isEnabled()).thenReturn(true);
        when(emailMessageRepository.findReadyForDelivery(eq(List.of(EmailStatus.QUEUED, EmailStatus.RETRY_SCHEDULED)), eq(5), any(), any(), any()))
                .thenReturn(List.of(persisted));
        when(emailMessageRepository.saveAllAndFlush(any())).thenAnswer(invocation -> invocation.getArgument(0));
        when(emailMessageRepository.findById(42L)).thenReturn(Optional.of(persisted));
        when(vaultEncryptionService.decrypt(encrypted, aad)).thenReturn(rawBody);
        when(emailProvider.send(any(EmailMessage.class))).thenAnswer(invocation -> {
            EmailMessage delivered = invocation.getArgument(0);
            assertThat(delivered.getRenderedBody()).isEqualTo(rawBody);
            return EmailProviderResult.success("smtp-reset-42");
        });
        when(emailMessageRepository.save(any(EmailMessage.class))).thenAnswer(invocation -> invocation.getArgument(0));

        assertThat(emailCommunicationService.processQueuedEmails()).isEqualTo(1);
        assertThat(persisted.getRenderedBody()).startsWith("vault:v1:");
        verify(vaultEncryptionService).decrypt(encrypted, aad);
    }

    @Test
    @DisplayName("queued email: retries a failed provider attempt with a future retry time")
    void testQueuedEmailFailureSchedulesRetry() {
        SendEmailRequest request = SendEmailRequest.builder()
                .userId(1L)
                .recipientEmail("alice@example.com")
                .emailType(EmailType.WELCOME)
                .build();

        when(userRepository.findById(1L)).thenReturn(Optional.of(testUser));
        when(notificationPreferenceRepository.findByUserId(1L)).thenReturn(Optional.empty());
        when(emailTemplateService.getDefaultSubject(eq(EmailType.WELCOME), any())).thenReturn("Welcome");
        when(emailTemplateService.render(eq(EmailType.WELCOME), any())).thenReturn("<html>Welcome</html>");

        when(emailMessageRepository.saveAndFlush(any(EmailMessage.class))).thenAnswer(inv -> {
            EmailMessage msg = inv.getArgument(0);
            if (msg.getId() == null) {
                msg.setId(11L);
                msg.setCreatedAt(LocalDateTime.now());
            }
            return msg;
        });

        EmailResponse queued = emailCommunicationService.sendEmail(request);
        EmailMessage queuedEntity = EmailMessage.builder().id(11L).emailType(EmailType.WELCOME)
                .recipientEmail("alice@example.com").subject("Welcome").renderedBody("<html>Welcome</html>")
                .status(EmailStatus.QUEUED).attemptCount(0).createdAt(LocalDateTime.now()).build();
        when(emailProperties.isEnabled()).thenReturn(true);
        when(emailMessageRepository.findReadyForDelivery(eq(List.of(EmailStatus.QUEUED, EmailStatus.RETRY_SCHEDULED)), eq(5), any(), any(), any()))
                .thenReturn(List.of(queuedEntity));
        when(emailMessageRepository.saveAllAndFlush(any())).thenAnswer(inv -> inv.getArgument(0));
        when(emailMessageRepository.findById(11L)).thenReturn(Optional.of(queuedEntity));
        when(emailProvider.send(any(EmailMessage.class))).thenReturn(EmailProviderResult.failure("MailConnectException"));
        when(emailMessageRepository.save(any(EmailMessage.class))).thenAnswer(inv -> inv.getArgument(0));

        int processed = emailCommunicationService.processQueuedEmails();

        assertThat(queued.getStatus()).isEqualTo(EmailStatus.QUEUED);
        assertThat(processed).isEqualTo(1);
        assertThat(queuedEntity.getStatus()).isEqualTo(EmailStatus.RETRY_SCHEDULED);
        assertThat(queuedEntity.getFailureReason()).isEqualTo("PROVIDER_DELIVERY_FAILURE");
        assertThat(queuedEntity.getNextAttemptAt()).isAfter(LocalDateTime.now());
    }

    @Test
    @DisplayName("delivery worker: records provider acceptance as SENT")
    void testDeliveryWorkerRecordsProviderAcceptance() {
        EmailMessage queued = EmailMessage.builder().id(33L).emailType(EmailType.COMPANY_APPROVED)
                .recipientEmail("alice@example.com").subject("Approved").renderedBody("<p>Approved</p>")
                .status(EmailStatus.QUEUED).attemptCount(0).createdAt(LocalDateTime.now()).build();
        when(emailProperties.isEnabled()).thenReturn(true);
        when(emailMessageRepository.findReadyForDelivery(eq(List.of(EmailStatus.QUEUED, EmailStatus.RETRY_SCHEDULED)), eq(5), any(), any(), any()))
                .thenReturn(List.of(queued));
        when(emailMessageRepository.saveAllAndFlush(any())).thenAnswer(inv -> inv.getArgument(0));
        when(emailMessageRepository.findById(33L)).thenReturn(Optional.of(queued));
        when(emailProvider.send(queued)).thenReturn(EmailProviderResult.success("smtp-accepted-33"));
        when(emailMessageRepository.save(any(EmailMessage.class))).thenAnswer(inv -> inv.getArgument(0));

        assertThat(emailCommunicationService.processQueuedEmails()).isEqualTo(1);
        assertThat(queued.getStatus()).isEqualTo(EmailStatus.SENT);
        assertThat(queued.getProviderMessageId()).isEqualTo("smtp-accepted-33");
        assertThat(queued.getAttemptCount()).isEqualTo(1);
        assertThat(queued.getSentAt()).isNotNull();
    }

    @Test
    @DisplayName("delivery worker: stops after five failed provider attempts")
    void testDeliveryWorkerExhaustsRetries() {
        EmailMessage queued = EmailMessage.builder().id(34L).emailType(EmailType.GENERAL)
                .recipientEmail("alice@example.com").subject("Notice").renderedBody("<p>Notice</p>")
                .status(EmailStatus.RETRY_SCHEDULED).attemptCount(4).createdAt(LocalDateTime.now()).build();
        when(emailProperties.isEnabled()).thenReturn(true);
        when(emailMessageRepository.findReadyForDelivery(eq(List.of(EmailStatus.QUEUED, EmailStatus.RETRY_SCHEDULED)), eq(5), any(), any(), any()))
                .thenReturn(List.of(queued));
        when(emailMessageRepository.saveAllAndFlush(any())).thenAnswer(inv -> inv.getArgument(0));
        when(emailMessageRepository.findById(34L)).thenReturn(Optional.of(queued));
        when(emailProvider.send(queued)).thenReturn(EmailProviderResult.failure("MailConnectException"));
        when(emailMessageRepository.save(any(EmailMessage.class))).thenAnswer(inv -> inv.getArgument(0));

        emailCommunicationService.processQueuedEmails();

        assertThat(queued.getStatus()).isEqualTo(EmailStatus.FAILED);
        assertThat(queued.getAttemptCount()).isEqualTo(5);
        assertThat(queued.getNextAttemptAt()).isNull();
    }

    @Test
    @DisplayName("sendEmail: should return existing email without sending when idempotencyKey matches")
    void testSendEmailIdempotency() {
        SendEmailRequest request = SendEmailRequest.builder()
                .recipientEmail("alice@example.com")
                .emailType(EmailType.APPLICATION_CREATED)
                .idempotencyKey("app-created-101")
                .build();

        EmailMessage existing = EmailMessage.builder()
                .id(20L)
                .recipientEmail("alice@example.com")
                .emailType(EmailType.APPLICATION_CREATED)
                .status(EmailStatus.SENT)
                .idempotencyKey("app-created-101")
                .createdAt(LocalDateTime.now())
                .build();

        when(emailMessageRepository.findByIdempotencyKey("app-created-101")).thenReturn(Optional.of(existing));

        EmailResponse response = emailCommunicationService.sendEmail(request);

        assertThat(response.getId()).isEqualTo(20L);
        assertThat(response.getStatus()).isEqualTo(EmailStatus.SENT);
        verify(emailProvider, never()).send(any());
    }

    @Test
    @DisplayName("sendEmail: PostgreSQL conflict returns the winner and propagates unrelated persistence errors")
    void testSendEmailConflictAndPersistenceFailure() {
        SendEmailRequest request = SendEmailRequest.builder().userId(1L)
                .recipientEmail("alice@example.com").emailType(EmailType.GENERAL)
                .subject("Notice").templateVariables(Map.of())
                .idempotencyKey("tenant:9:event:77:user:1:email").build();
        EmailMessage existing = EmailMessage.builder().id(301L).user(testUser).emailType(EmailType.GENERAL)
                .recipientEmail("alice@example.com").subject("Notice").renderedBody("body")
                .status(EmailStatus.QUEUED).idempotencyKey(request.getIdempotencyKey())
                .createdAt(LocalDateTime.now()).build();

        when(userRepository.findById(1L)).thenReturn(Optional.of(testUser));
        when(notificationPreferenceRepository.findByUserId(1L)).thenReturn(Optional.empty());
        when(emailTemplateService.render(eq(EmailType.GENERAL), any())).thenReturn("body");
        when(idempotentInsert.email(any())).thenReturn(
                new PostgresIdempotentInsert.InsertResult(true, java.util.OptionalLong.empty()));
        when(emailMessageRepository.findByIdempotencyKey(request.getIdempotencyKey())).thenReturn(Optional.of(existing));

        EmailResponse response = emailCommunicationService.sendEmail(request);
        assertThat(response.getId()).isEqualTo(301L);
        verify(emailMessageRepository, never()).saveAndFlush(any());

        when(idempotentInsert.email(any())).thenThrow(new IllegalStateException("database unavailable"));
        assertThatThrownBy(() -> emailCommunicationService.sendEmail(
                SendEmailRequest.builder().userId(1L).recipientEmail("alice@example.com")
                        .emailType(EmailType.GENERAL).subject("Notice").templateVariables(Map.of())
                        .idempotencyKey("tenant:9:event:78:user:1:email").build()))
                .isInstanceOf(IllegalStateException.class).hasMessage("database unavailable");
    }

    @Test
    @DisplayName("sendEmail: should suppress email delivery when user notification preferences are disabled")
    void testSendEmailSuppressedByPreferences() {
        SendEmailRequest request = SendEmailRequest.builder()
                .userId(1L)
                .recipientEmail("alice@example.com")
                .emailType(EmailType.APPLICATION_STATUS_CHANGED)
                .build();

        NotificationPreference pref = NotificationPreference.builder()
                .enabled(true)
                .applicationStatusNotificationsEnabled(false)
                .build();

        when(userRepository.findById(1L)).thenReturn(Optional.of(testUser));
        when(notificationPreferenceRepository.findByUserId(1L)).thenReturn(Optional.of(pref));

        EmailResponse response = emailCommunicationService.sendEmail(request);

        assertThat(response).isNull();
        verify(emailMessageRepository, never()).save(any());
        verify(emailProvider, never()).send(any());
    }

    @Test
    @DisplayName("getEmails: should return paginated email history for user")
    void testGetEmails() {
        Pageable pageable = PageRequest.of(0, 10);
        EmailMessage message = EmailMessage.builder()
                .id(1L)
                .user(testUser)
                .emailType(EmailType.WELCOME)
                .recipientEmail("alice@example.com")
                .subject("Welcome")
                .status(EmailStatus.SENT)
                .createdAt(LocalDateTime.now())
                .build();

        when(userRepository.findByEmail("alice@example.com")).thenReturn(Optional.of(testUser));
        when(emailMessageRepository.findByUserId(1L, pageable))
                .thenReturn(new PageImpl<>(List.of(message), pageable, 1));

        PageResponse<EmailResponse> response = emailCommunicationService.getEmails("alice@example.com", pageable);

        assertThat(response.getContent()).hasSize(1);
        assertThat(response.getContent().get(0).getSubject()).isEqualTo("Welcome");
    }

    @Test
    @DisplayName("getEmailsByStatus: should return emails filtered by status")
    void testGetEmailsByStatus() {
        Pageable pageable = PageRequest.of(0, 10);
        EmailMessage message = EmailMessage.builder()
                .id(2L)
                .user(testUser)
                .emailType(EmailType.INTERVIEW_CREATED)
                .recipientEmail("alice@example.com")
                .subject("Interview")
                .status(EmailStatus.FAILED)
                .createdAt(LocalDateTime.now())
                .build();

        when(userRepository.findByEmail("alice@example.com")).thenReturn(Optional.of(testUser));
        when(emailMessageRepository.findByUserIdAndStatus(1L, EmailStatus.FAILED, pageable))
                .thenReturn(new PageImpl<>(List.of(message), pageable, 1));

        PageResponse<EmailResponse> response = emailCommunicationService.getEmailsByStatus("alice@example.com", EmailStatus.FAILED, pageable);

        assertThat(response.getContent()).hasSize(1);
        assertThat(response.getContent().get(0).getStatus()).isEqualTo(EmailStatus.FAILED);
    }

    @Test
    @DisplayName("getEmailById: should return email when owned by user")
    void testGetEmailByIdSuccess() {
        EmailMessage message = EmailMessage.builder()
                .id(5L)
                .user(testUser)
                .emailType(EmailType.GENERAL)
                .recipientEmail("alice@example.com")
                .subject("Note")
                .status(EmailStatus.SENT)
                .createdAt(LocalDateTime.now())
                .build();

        when(userRepository.findByEmail("alice@example.com")).thenReturn(Optional.of(testUser));
        when(emailMessageRepository.findByIdAndUserId(5L, 1L)).thenReturn(Optional.of(message));

        EmailResponse response = emailCommunicationService.getEmailById(5L, "alice@example.com");

        assertThat(response.getId()).isEqualTo(5L);
        assertThat(response.getSubject()).isEqualTo("Note");
    }

    @Test
    @DisplayName("getEmailById: should throw ResourceNotFoundException when not found or not owned")
    void testGetEmailByIdNotFound() {
        when(userRepository.findByEmail("alice@example.com")).thenReturn(Optional.of(testUser));
        when(emailMessageRepository.findByIdAndUserId(99L, 1L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> emailCommunicationService.getEmailById(99L, "alice@example.com"))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    @DisplayName("retryFailedEmail: requeues only the owner's failed email")
    void testRetryFailedEmailSuccess() {
        EmailMessage message = EmailMessage.builder()
                .id(7L)
                .user(testUser)
                .emailType(EmailType.WELCOME)
                .recipientEmail("alice@example.com")
                .subject("Welcome")
                .status(EmailStatus.FAILED)
                .attemptCount(1)
                .createdAt(LocalDateTime.now())
                .build();

        when(userRepository.findByEmail("alice@example.com")).thenReturn(Optional.of(testUser));
        when(emailMessageRepository.findByIdAndUserId(7L, 1L)).thenReturn(Optional.of(message));
        when(emailMessageRepository.save(any(EmailMessage.class))).thenAnswer(inv -> inv.getArgument(0));

        EmailResponse response = emailCommunicationService.retryFailedEmail(7L, "alice@example.com");

        assertThat(response.getStatus()).isEqualTo(EmailStatus.QUEUED);
        assertThat(response.getAttemptCount()).isEqualTo(1);
        verify(emailProvider, never()).send(any());
        assertThat(response.getFailureReason()).isNull();
    }

    @Test
    @DisplayName("retryFailedEmail: should skip retry if already SENT")
    void testRetryAlreadySentEmail() {
        EmailMessage message = EmailMessage.builder()
                .id(8L)
                .user(testUser)
                .status(EmailStatus.SENT)
                .providerMessageId("already-sent-id")
                .createdAt(LocalDateTime.now())
                .build();

        when(userRepository.findByEmail("alice@example.com")).thenReturn(Optional.of(testUser));
        when(emailMessageRepository.findByIdAndUserId(8L, 1L)).thenReturn(Optional.of(message));

        EmailResponse response = emailCommunicationService.retryFailedEmail(8L, "alice@example.com");

        assertThat(response.getStatus()).isEqualTo(EmailStatus.SENT);
        verify(emailProvider, never()).send(any());
    }

    @Test
    @DisplayName("retryFailedEmail: must not fall back to an unowned email record")
    void testRetryFailedEmailRejectsNonOwner() {
        when(userRepository.findByEmail("alice@example.com")).thenReturn(Optional.of(testUser));
        when(emailMessageRepository.findByIdAndUserId(99L, 1L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> emailCommunicationService.retryFailedEmail(99L, "alice@example.com"))
                .isInstanceOf(ResourceNotFoundException.class);

        verify(emailMessageRepository, never()).findById(99L);
        verify(emailProvider, never()).send(any());
    }

    @Test
    @DisplayName("support email retry is scoped to its ticket resource and returns to the durable queue")
    void retryFailedResourceEmailQueuesOnlyMatchingResource() {
        EmailMessage message = EmailMessage.builder().id(81L).user(testUser).emailType(EmailType.GENERAL)
                .recipientEmail("alice@example.com").subject("Support reply").relatedResourceType("SUPPORT_TICKET_REPLY")
                .relatedResourceId(44L).status(EmailStatus.FAILED).attemptCount(2)
                .failureReason("PROVIDER_DELIVERY_FAILURE").createdAt(LocalDateTime.now()).build();
        when(emailMessageRepository.findByIdAndRelatedResourceTypeAndRelatedResourceId(
                81L, "SUPPORT_TICKET_REPLY", 44L)).thenReturn(Optional.of(message));
        when(emailMessageRepository.save(any(EmailMessage.class))).thenAnswer(inv -> inv.getArgument(0));

        EmailResponse response = emailCommunicationService.retryFailedEmailForResource(
                81L, "SUPPORT_TICKET_REPLY", 44L);

        assertThat(response.getStatus()).isEqualTo(EmailStatus.QUEUED);
        assertThat(response.getAttemptCount()).isEqualTo(2);
        assertThat(response.getFailureReason()).isNull();
        verify(emailProvider, never()).send(any());
    }

    @Test
    @DisplayName("support email retry cannot cross ticket resource boundaries")
    void retryFailedResourceEmailRejectsOtherResource() {
        when(emailMessageRepository.findByIdAndRelatedResourceTypeAndRelatedResourceId(
                81L, "SUPPORT_TICKET_REPLY", 44L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> emailCommunicationService.retryFailedEmailForResource(
                81L, "SUPPORT_TICKET_REPLY", 44L)).isInstanceOf(ResourceNotFoundException.class);
        verify(emailMessageRepository, never()).findById(81L);
        verify(emailProvider, never()).send(any());
    }

    @Test
    @DisplayName("support delivery lookup is resource-scoped and bounded to the latest 100 records")
    void listsEmailsForResourceWithStableIdempotencyMetadata() {
        EmailMessage message = EmailMessage.builder().id(82L).emailType(EmailType.GENERAL)
                .recipientEmail("alice@example.com").subject("Support reply").relatedResourceType("SUPPORT_TICKET_REPLY")
                .relatedResourceId(44L).idempotencyKey("support-reply:HIRR-ABCD1234:MSG-82")
                .status(EmailStatus.QUEUED).attemptCount(0).createdAt(LocalDateTime.now()).build();
        when(emailMessageRepository.findByRelatedResourceTypeAndRelatedResourceIdOrderByCreatedAtDescIdDesc(
                eq("SUPPORT_TICKET_REPLY"), eq(44L), any(Pageable.class))).thenReturn(List.of(message));

        List<EmailResponse> responses = emailCommunicationService.getEmailsForResource("SUPPORT_TICKET_REPLY", 44L);

        assertThat(responses).hasSize(1);
        assertThat(responses.get(0).getIdempotencyKey()).isEqualTo("support-reply:HIRR-ABCD1234:MSG-82");
        verify(emailMessageRepository).findByRelatedResourceTypeAndRelatedResourceIdOrderByCreatedAtDescIdDesc(
                eq("SUPPORT_TICKET_REPLY"), eq(44L), eq(PageRequest.of(0, 100)));
    }
}
