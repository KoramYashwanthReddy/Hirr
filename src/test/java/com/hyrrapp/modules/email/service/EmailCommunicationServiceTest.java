package com.hyrrapp.modules.email.service;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.email.dto.EmailProviderResult;
import com.hyrrapp.modules.email.dto.EmailResponse;
import com.hyrrapp.modules.email.dto.SendEmailRequest;
import com.hyrrapp.modules.email.entity.EmailMessage;
import com.hyrrapp.modules.email.entity.EmailStatus;
import com.hyrrapp.modules.email.entity.EmailType;
import com.hyrrapp.modules.email.provider.EmailProvider;
import com.hyrrapp.modules.email.repository.EmailMessageRepository;
import com.hyrrapp.modules.email.service.impl.EmailCommunicationServiceImpl;
import com.hyrrapp.modules.email.template.EmailTemplateService;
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

    @InjectMocks
    private EmailCommunicationServiceImpl emailCommunicationService;

    private User testUser;

    @BeforeEach
    void setUp() {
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
    @DisplayName("sendEmail: should render template, persist QUEUED, deliver via provider, and update to SENT")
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

        when(emailMessageRepository.save(any(EmailMessage.class))).thenAnswer(inv -> {
            EmailMessage msg = inv.getArgument(0);
            if (msg.getId() == null) {
                msg.setId(10L);
                msg.setCreatedAt(LocalDateTime.now());
            }
            return msg;
        });

        when(emailProvider.send(any(EmailMessage.class)))
                .thenReturn(EmailProviderResult.success("smtp-msg-123"));

        EmailResponse response = emailCommunicationService.sendEmail(request);

        assertThat(response).isNotNull();
        assertThat(response.getId()).isEqualTo(10L);
        assertThat(response.getStatus()).isEqualTo(EmailStatus.SENT);
        assertThat(response.getProviderMessageId()).isEqualTo("smtp-msg-123");
        assertThat(response.getAttemptCount()).isEqualTo(1);
        assertThat(response.getSentAt()).isNotNull();
        assertThat(response.getFailureReason()).isNull();
    }

    @Test
    @DisplayName("sendEmail: should record FAILED status when provider delivery fails")
    void testSendEmailFailure() {
        SendEmailRequest request = SendEmailRequest.builder()
                .userId(1L)
                .recipientEmail("alice@example.com")
                .emailType(EmailType.WELCOME)
                .build();

        when(userRepository.findById(1L)).thenReturn(Optional.of(testUser));
        when(notificationPreferenceRepository.findByUserId(1L)).thenReturn(Optional.empty());
        when(emailTemplateService.getDefaultSubject(eq(EmailType.WELCOME), any())).thenReturn("Welcome");
        when(emailTemplateService.render(eq(EmailType.WELCOME), any())).thenReturn("<html>Welcome</html>");

        when(emailMessageRepository.save(any(EmailMessage.class))).thenAnswer(inv -> {
            EmailMessage msg = inv.getArgument(0);
            if (msg.getId() == null) {
                msg.setId(11L);
                msg.setCreatedAt(LocalDateTime.now());
            }
            return msg;
        });

        when(emailProvider.send(any(EmailMessage.class)))
                .thenReturn(EmailProviderResult.failure("SMTP timeout"));

        EmailResponse response = emailCommunicationService.sendEmail(request);

        assertThat(response).isNotNull();
        assertThat(response.getStatus()).isEqualTo(EmailStatus.FAILED);
        assertThat(response.getFailureReason()).isEqualTo("SMTP timeout");
        assertThat(response.getFailedAt()).isNotNull();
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
    @DisplayName("retryFailedEmail: should retry failed email and update to SENT when provider succeeds")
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
        when(emailProvider.send(any(EmailMessage.class)))
                .thenReturn(EmailProviderResult.success("retry-msg-id-777"));
        when(emailMessageRepository.save(any(EmailMessage.class))).thenAnswer(inv -> inv.getArgument(0));

        EmailResponse response = emailCommunicationService.retryFailedEmail(7L, "alice@example.com");

        assertThat(response.getStatus()).isEqualTo(EmailStatus.SENT);
        assertThat(response.getAttemptCount()).isEqualTo(2);
        assertThat(response.getProviderMessageId()).isEqualTo("retry-msg-id-777");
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
}
