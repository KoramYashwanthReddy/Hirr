package com.hyrrapp.modules.company.service;

import com.hyrrapp.modules.company.config.InvitationProperties;
import com.hyrrapp.modules.company.entity.ActivationStatus;
import com.hyrrapp.modules.company.entity.CompanyInvitation;
import com.hyrrapp.modules.company.entity.InvitationStatus;
import com.hyrrapp.modules.company.entity.RoleActivationProfile;
import com.hyrrapp.modules.company.repository.CompanyInvitationRepository;
import com.hyrrapp.modules.company.repository.RoleActivationProfileRepository;
import com.hyrrapp.modules.email.service.EmailCommunicationService;
import com.hyrrapp.modules.notification.service.NotificationService;
import com.hyrrapp.modules.superadmin.entity.Company;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class InvitationAutomationSchedulerTest {

    @Mock
    private CompanyInvitationRepository invitationRepository;

    @Mock
    private RoleActivationProfileRepository roleActivationProfileRepository;

    @Mock
    private EmailCommunicationService emailCommunicationService;

    @Mock
    private NotificationService notificationService;

    @Mock
    private com.hyrrapp.modules.auth.repository.UserRepository userRepository;

    @Mock
    private InvitationProperties invitationProperties;

    @Captor
    private ArgumentCaptor<CompanyInvitation> invitationCaptor;

    private InvitationAutomationScheduler scheduler;

    @BeforeEach
    void setUp() {
        lenient().when(invitationProperties.getReminderDays()).thenReturn(3);
        lenient().when(invitationProperties.getExpiringWarningHours()).thenReturn(24);
        lenient().when(invitationProperties.getAppBaseUrl()).thenReturn("http://localhost:8080");

        InvitationProperties.RoleActivation roleProps = new InvitationProperties.RoleActivation();
        lenient().when(invitationProperties.getRoleActivation()).thenReturn(roleProps);

        scheduler = new InvitationAutomationScheduler(
                invitationRepository,
                roleActivationProfileRepository,
                emailCommunicationService,
                notificationService,
                userRepository,
                invitationProperties
        );
    }

    @Test
    @DisplayName("processReminders: should send reminder email for eligible pending invitations")
    void testProcessReminders() {
        Company company = Company.builder().id(1L).name("Acme Corp").build();
        CompanyInvitation invitation = CompanyInvitation.builder()
                .id(10L)
                .company(company)
                .email("candidate@acme.com")
                .fullName("Candidate One")
                .token("token-123")
                .status(InvitationStatus.PENDING)
                .expiresAt(LocalDateTime.now().plusDays(4))
                .createdAt(LocalDateTime.now().minusDays(4))
                .build();

        when(invitationRepository.findAllByStatusAndCreatedAtBeforeAndReminderSentAtIsNull(eq(InvitationStatus.PENDING), any()))
                .thenReturn(List.of(invitation));

        scheduler.processReminders();

        verify(emailCommunicationService, times(1)).sendEmail(any());
        verify(invitationRepository, times(1)).save(invitationCaptor.capture());

        CompanyInvitation saved = invitationCaptor.getValue();
        assertThat(saved.getReminderSentAt()).isNotNull();
        assertThat(saved.getLastEmailSentAt()).isNotNull();
    }

    @Test
    @DisplayName("processExpiringSoon: should send expiring warning email")
    void testProcessExpiringSoon() {
        Company company = Company.builder().id(1L).name("Acme Corp").build();
        CompanyInvitation invitation = CompanyInvitation.builder()
                .id(11L)
                .company(company)
                .email("candidate2@acme.com")
                .token("token-456")
                .status(InvitationStatus.PENDING)
                .expiresAt(LocalDateTime.now().plusHours(12))
                .createdAt(LocalDateTime.now().minusDays(6))
                .build();

        when(invitationRepository.findAllByStatusAndExpiresAtBeforeAndExpiringSoonSentAtIsNull(eq(InvitationStatus.PENDING), any()))
                .thenReturn(List.of(invitation));

        scheduler.processExpiringSoon();

        verify(emailCommunicationService, times(1)).sendEmail(any());
        verify(invitationRepository, times(1)).save(invitationCaptor.capture());

        CompanyInvitation saved = invitationCaptor.getValue();
        assertThat(saved.getExpiringSoonSentAt()).isNotNull();
    }

    @Test
    @DisplayName("processExpirations: should transition overdue invitations to EXPIRED")
    void testProcessExpirations() {
        Company company = Company.builder().id(1L).name("Acme Corp").build();
        CompanyInvitation invitation = CompanyInvitation.builder()
                .id(12L)
                .company(company)
                .email("candidate3@acme.com")
                .token("token-789")
                .status(InvitationStatus.PENDING)
                .expiresAt(LocalDateTime.now().minusHours(1))
                .createdAt(LocalDateTime.now().minusDays(8))
                .build();

        when(invitationRepository.findAllByStatusAndExpiresAtBefore(eq(InvitationStatus.PENDING), any()))
                .thenReturn(List.of(invitation));

        scheduler.processExpirations();

        verify(emailCommunicationService, times(1)).sendEmail(any());
        verify(invitationRepository, times(1)).save(invitationCaptor.capture());

        CompanyInvitation saved = invitationCaptor.getValue();
        assertThat(saved.getStatus()).isEqualTo(InvitationStatus.EXPIRED);
    }
}
