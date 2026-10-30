package com.hyrrapp.modules.recruitment;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.DuplicateResourceException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.modules.application.entity.ApplicationStatus;
import com.hyrrapp.modules.application.entity.JobApplication;
import com.hyrrapp.modules.application.repository.JobApplicationRepository;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.company.service.CompanyAccessPolicyService;
import com.hyrrapp.modules.email.dto.EmailResponse;
import com.hyrrapp.modules.email.dto.SendEmailRequest;
import com.hyrrapp.modules.email.service.EmailCommunicationService;
import com.hyrrapp.modules.interview.entity.Interview;
import com.hyrrapp.modules.interview.entity.InterviewRound;
import com.hyrrapp.modules.interview.entity.InterviewStatus;
import com.hyrrapp.modules.interview.event.InterviewCancelledEvent;
import com.hyrrapp.modules.interview.event.InterviewRescheduledEvent;
import com.hyrrapp.modules.interview.event.InterviewScheduledEvent;
import com.hyrrapp.modules.interview.repository.InterviewRepository;
import com.hyrrapp.modules.notification.dto.NotificationResponse;
import com.hyrrapp.modules.notification.entity.NotificationPreference;
import com.hyrrapp.modules.notification.entity.NotificationStatus;
import com.hyrrapp.modules.notification.repository.NotificationPreferenceRepository;
import com.hyrrapp.modules.notification.service.NotificationService;
import com.hyrrapp.modules.recruitment.dto.*;
import com.hyrrapp.modules.recruitment.entity.*;
import com.hyrrapp.modules.recruitment.enums.*;
import com.hyrrapp.modules.recruitment.listener.RecruitmentCommunicationEventListener;
import com.hyrrapp.modules.recruitment.repository.*;
import com.hyrrapp.modules.recruitment.service.RecruitmentTemplateEngine;
import com.hyrrapp.modules.recruitment.service.impl.RecruitmentCommunicationServiceImpl;
import com.hyrrapp.modules.recruitment.service.impl.RecruitmentTemplateEngineImpl;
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
import org.springframework.beans.factory.ObjectProvider;

import java.time.LocalDateTime;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("Module 28: Candidate, Recruiter & Interview Communication Management Tests")
class RecruitmentCommunicationManagementTest {

    @Mock
    private RecruitmentCommunicationRepository communicationRepository;
    @Mock
    private RecruitmentCommunicationDeliveryAttemptRepository deliveryAttemptRepository;
    @Mock
    private RecruitmentCommunicationTemplateRepository templateRepository;
    @Mock
    private JobApplicationRepository jobApplicationRepository;
    @Mock
    private InterviewRepository interviewRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private NotificationPreferenceRepository notificationPreferenceRepository;
    @Mock
    private CompanyAccessPolicyService companyAccessPolicyService;
    @Mock
    private ObjectProvider<NotificationService> notificationServiceProvider;
    @Mock
    private ObjectProvider<EmailCommunicationService> emailCommunicationServiceProvider;
    @Mock
    private NotificationService notificationService;
    @Mock
    private EmailCommunicationService emailCommunicationService;

    private RecruitmentTemplateEngine templateEngine;
    private RecruitmentCommunicationServiceImpl communicationService;
    private RecruitmentCommunicationEventListener communicationEventListener;

    private User recruiter;
    private User candidate;
    private JobApplication application;
    private Interview interview;
    private RecruitmentCommunicationTemplate interviewTemplate;

    private final Long COMPANY_ID = 100L;
    private final String RECRUITER_EMAIL = "recruiter@acme.com";
    private final String CANDIDATE_EMAIL = "alice.smith@example.com";

    @BeforeEach
    void setUp() {
        when(notificationServiceProvider.getIfAvailable()).thenReturn(notificationService);
        when(emailCommunicationServiceProvider.getIfAvailable()).thenReturn(emailCommunicationService);

        templateEngine = new RecruitmentTemplateEngineImpl(templateRepository);
        communicationService = new RecruitmentCommunicationServiceImpl(
                communicationRepository,
                deliveryAttemptRepository,
                templateRepository,
                jobApplicationRepository,
                interviewRepository,
                userRepository,
                notificationPreferenceRepository,
                companyAccessPolicyService,
                templateEngine,
                notificationServiceProvider,
                emailCommunicationServiceProvider
        );

        communicationEventListener = new RecruitmentCommunicationEventListener(communicationService);

        recruiter = User.builder()
                .id(1L)
                .email(RECRUITER_EMAIL)
                .name("Sarah Recruiter")
                .role(Role.RECRUITER)
                .build();

        candidate = User.builder()
                .id(2L)
                .email(CANDIDATE_EMAIL)
                .name("Alice Smith")
                .role(Role.USER)
                .build();

        application = JobApplication.builder()
                .id(200L)
                .companyId(COMPANY_ID)
                .companyName("Acme Corp")
                .user(candidate)
                .jobTitle("Senior Backend Engineer")
                .status(ApplicationStatus.INTERVIEW)
                .build();

        interview = Interview.builder()
                .id(300L)
                .companyId(COMPANY_ID)
                .application(application)
                .interviewer(recruiter)
                .interviewTitle("Technical Architecture Interview")
                .scheduledAt(LocalDateTime.now().plusDays(2))
                .durationMinutes(60)
                .status(InterviewStatus.SCHEDULED)
                .round(InterviewRound.TECHNICAL)
                .meetingLink("https://meet.acme.com/tech-interview")
                .build();

        interviewTemplate = RecruitmentCommunicationTemplate.builder()
                .id(10L)
                .companyId(COMPANY_ID)
                .templateKey("INTERVIEW_INVITATION")
                .templateName("Interview Invitation")
                .category(CommunicationCategory.INTERVIEW_INVITATION)
                .channel(CommunicationChannel.BOTH)
                .subjectTemplate("Interview Invitation: {{jobTitle}} at {{companyName}}")
                .bodyTemplate("Hello {{candidateName}}, you are invited for an interview on {{interviewDate}} at {{interviewTime}}. Meeting link: {{meetingLink}}")
                .supportedVariables("candidateName,jobTitle,companyName,interviewDate,interviewTime,meetingLink")
                .version(1)
                .isActive(true)
                .isSystemDefault(true)
                .build();

        when(userRepository.findByEmail(RECRUITER_EMAIL)).thenReturn(Optional.of(recruiter));
        when(userRepository.findByEmail(CANDIDATE_EMAIL)).thenReturn(Optional.of(candidate));
        when(userRepository.findById(2L)).thenReturn(Optional.of(candidate));
        when(jobApplicationRepository.findById(200L)).thenReturn(Optional.of(application));
        when(interviewRepository.findById(300L)).thenReturn(Optional.of(interview));

        when(templateRepository.findByTemplateKeyAndCompanyId("INTERVIEW_INVITATION", COMPANY_ID))
                .thenReturn(Optional.of(interviewTemplate));
        when(templateRepository.findByTemplateKeyAndIsSystemDefaultTrue("INTERVIEW_INVITATION"))
                .thenReturn(Optional.of(interviewTemplate));

        RecruitmentCommunicationTemplate statusTemplate = RecruitmentCommunicationTemplate.builder()
                .id(20L)
                .companyId(COMPANY_ID)
                .templateKey("APP_STATUS_UPDATE")
                .templateName("Application Status Update")
                .category(CommunicationCategory.APPLICATION_STATUS)
                .channel(CommunicationChannel.BOTH)
                .subjectTemplate("Status Update: {{jobTitle}} at {{companyName}}")
                .bodyTemplate("Hello {{candidateName}}, your application status has changed to {{status}}.")
                .supportedVariables("candidateName,companyName,jobTitle,status,notes")
                .version(1)
                .isActive(true)
                .isSystemDefault(true)
                .build();

        when(templateRepository.findByTemplateKeyAndCompanyId("APP_STATUS_UPDATE", COMPANY_ID))
                .thenReturn(Optional.of(statusTemplate));
        when(templateRepository.findByTemplateKeyAndIsSystemDefaultTrue("APP_STATUS_UPDATE"))
                .thenReturn(Optional.of(statusTemplate));

        when(notificationService.createNotification(any())).thenReturn(
                NotificationResponse.builder().id(999L).status(NotificationStatus.UNREAD).build());

        when(emailCommunicationService.sendEmail(any(SendEmailRequest.class))).thenReturn(
                EmailResponse.builder().id(888L).providerMessageId("MSG-PROVIDER-888").build());
    }

    @Nested
    @DisplayName("1. Template Engine & Rendering Tests")
    class TemplateEngineTests {

        @Test
        @DisplayName("Safely renders template variables with HTML escaping")
        void rendersVariablesSafely() {
            String template = "Dear {{candidateName}}, welcome to {{companyName}}! Role: {{jobTitle}}.";
            Map<String, Object> vars = Map.of(
                    "candidateName", "<script>alert('xss')</script>Alice",
                    "companyName", "Acme & Co",
                    "jobTitle", "Lead Developer"
            );

            String rendered = templateEngine.render(template, vars);

            assertThat(rendered).contains("&lt;script&gt;alert(&#x27;xss&#x27;)&lt;/script&gt;Alice");
            assertThat(rendered).contains("Acme &amp; Co");
            assertThat(rendered).contains("Lead Developer");
            assertThat(rendered).doesNotContain("<script>");
        }

        @Test
        @DisplayName("Replaces missing variables with empty string gracefully")
        void handlesMissingVariables() {
            String template = "Hello {{candidateName}}, your score is {{score}}.";
            Map<String, Object> vars = Map.of("candidateName", "Bob");

            String rendered = templateEngine.render(template, vars);

            assertThat(rendered).isEqualTo("Hello Bob, your score is .");
        }

        @Test
        @DisplayName("Previews template with given variables")
        void previewsTemplate() {
            TemplatePreviewResponse preview = templateEngine.previewTemplate("INTERVIEW_INVITATION", COMPANY_ID, Map.of(
                    "candidateName", "Alice",
                    "jobTitle", "Java Architect",
                    "companyName", "HyrrApp",
                    "interviewDate", "Nov 1, 2026",
                    "interviewTime", "10:00 AM",
                    "meetingLink", "https://meet.hyrrapp.com/123"
            ));

            assertThat(preview.getSubject()).isEqualTo("Interview Invitation: Java Architect at HyrrApp");
            assertThat(preview.getRenderedBody()).contains("Hello Alice, you are invited for an interview on Nov 1, 2026 at 10:00 AM.");
        }
    }

    @Nested
    @DisplayName("2. Recruiter Sending Communications")
    class RecruiterSendingTests {

        @Test
        @DisplayName("Recruiter successfully sends communication using a template")
        void sendsCommunicationWithTemplate() {
            SendRecruitmentCommunicationRequest request = SendRecruitmentCommunicationRequest.builder()
                    .applicationId(200L)
                    .candidateId(2L)
                    .relatedInterviewId(300L)
                    .templateKey("INTERVIEW_INVITATION")
                    .category(CommunicationCategory.INTERVIEW_INVITATION)
                    .channel(CommunicationChannel.BOTH)
                    .idempotencyKey("idemp-req-101")
                    .build();

            when(communicationRepository.save(any(RecruitmentCommunication.class))).thenAnswer(invocation -> {
                RecruitmentCommunication comm = invocation.getArgument(0);
                comm.setId(500L);
                comm.setDeliveryAttempts(new ArrayList<>());
                return comm;
            });

            RecruitmentCommunicationDto result = communicationService.sendCommunication(COMPANY_ID, request, RECRUITER_EMAIL);

            assertThat(result).isNotNull();
            assertThat(result.getId()).isEqualTo(500L);
            assertThat(result.getRecipientEmail()).isEqualTo(CANDIDATE_EMAIL);
            assertThat(result.getSubject()).contains("Senior Backend Engineer");
            assertThat(result.getContent()).contains("Alice Smith");
            assertThat(result.getDeliveryStatus()).isEqualTo(CommunicationDeliveryStatus.DELIVERED);

            verify(companyAccessPolicyService).enforceRecruitmentAccess(COMPANY_ID, RECRUITER_EMAIL, "VIEW_APPLICATIONS");
            verify(notificationService).createNotification(any());
            verify(emailCommunicationService).sendEmail(any(SendEmailRequest.class));
            verify(deliveryAttemptRepository, atLeast(2)).save(any(RecruitmentCommunicationDeliveryAttempt.class));
        }

        @Test
        @DisplayName("Recruiter successfully sends custom communication without template")
        void sendsCustomCommunication() {
            SendRecruitmentCommunicationRequest request = SendRecruitmentCommunicationRequest.builder()
                    .applicationId(200L)
                    .candidateId(2L)
                    .category(CommunicationCategory.GENERAL_CORRESPONDENCE)
                    .channel(CommunicationChannel.EMAIL)
                    .customSubject("Update on your interview schedule")
                    .customMessage("We would like to connect briefly tomorrow before the panel.")
                    .build();

            when(communicationRepository.save(any(RecruitmentCommunication.class))).thenAnswer(invocation -> {
                RecruitmentCommunication comm = invocation.getArgument(0);
                comm.setId(501L);
                return comm;
            });

            RecruitmentCommunicationDto result = communicationService.sendCommunication(COMPANY_ID, request, RECRUITER_EMAIL);

            assertThat(result.getSubject()).isEqualTo("Update on your interview schedule");
            assertThat(result.getContent()).isEqualTo("We would like to connect briefly tomorrow before the panel.");
            verify(emailCommunicationService).sendEmail(any(SendEmailRequest.class));
            verify(notificationService, never()).createNotification(any());
        }

        @Test
        @DisplayName("Idempotency deduplication returns existing communication without double-dispatch")
        void handlesDuplicateIdempotentRequest() {
            RecruitmentCommunication existing = RecruitmentCommunication.builder()
                    .id(555L)
                    .companyId(COMPANY_ID)
                    .applicationId(200L)
                    .candidateId(2L)
                    .recipientUserId(2L)
                    .recipientEmail(CANDIDATE_EMAIL)
                    .idempotencyKey("idemp-req-duplicate")
                    .subject("Existing Subject")
                    .content("Existing Content")
                    .category(CommunicationCategory.GENERAL_CORRESPONDENCE)
                    .deliveryStatus(CommunicationDeliveryStatus.SENT)
                    .build();

            when(communicationRepository.findByIdempotencyKey("idemp-req-duplicate")).thenReturn(Optional.of(existing));

            SendRecruitmentCommunicationRequest request = SendRecruitmentCommunicationRequest.builder()
                    .applicationId(200L)
                    .candidateId(2L)
                    .category(CommunicationCategory.GENERAL_CORRESPONDENCE)
                    .customSubject("Existing Subject")
                    .customMessage("Existing Content")
                    .idempotencyKey("idemp-req-duplicate")
                    .build();

            RecruitmentCommunicationDto result = communicationService.sendCommunication(COMPANY_ID, request, RECRUITER_EMAIL);

            assertThat(result.getId()).isEqualTo(555L);
            verify(communicationRepository, never()).save(any());
            verify(emailCommunicationService, never()).sendEmail(any());
            verify(notificationService, never()).createNotification(any());
        }
    }

    @Nested
    @DisplayName("3. Notification Preferences & Mandatory Safeguards")
    class NotificationPreferencesTests {

        @Test
        @DisplayName("Respects candidate opt-out for general communications")
        void respectsGeneralOptOut() {
            NotificationPreference optOutPref = NotificationPreference.builder()
                    .user(candidate)
                    .enabled(false)
                    .inAppNotificationsEnabled(false)
                    .emailNotificationsEnabled(false)
                    .build();

            when(notificationPreferenceRepository.findByUserId(2L)).thenReturn(Optional.of(optOutPref));

            SendRecruitmentCommunicationRequest request = SendRecruitmentCommunicationRequest.builder()
                    .applicationId(200L)
                    .candidateId(2L)
                    .category(CommunicationCategory.GENERAL_CORRESPONDENCE)
                    .channel(CommunicationChannel.BOTH)
                    .customSubject("Optional networking webinar")
                    .customMessage("Join our engineering culture open house.")
                    .build();

            when(communicationRepository.save(any(RecruitmentCommunication.class))).thenAnswer(i -> {
                RecruitmentCommunication c = i.getArgument(0);
                c.setId(601L);
                return c;
            });

            RecruitmentCommunicationDto result = communicationService.sendCommunication(COMPANY_ID, request, RECRUITER_EMAIL);

            assertThat(result.getDeliveryStatus()).isEqualTo(CommunicationDeliveryStatus.CANCELLED);
            assertThat(result.getFailureReason()).contains("opted out");
            verify(emailCommunicationService, never()).sendEmail(any());
            verify(notificationService, never()).createNotification(any());
        }

        @Test
        @DisplayName("Mandatory compliance communications bypass candidate opt-out")
        void mandatoryCommunicationsBypassOptOut() {
            NotificationPreference optOutPref = NotificationPreference.builder()
                    .user(candidate)
                    .enabled(false)
                    .inAppNotificationsEnabled(false)
                    .emailNotificationsEnabled(false)
                    .build();

            when(notificationPreferenceRepository.findByUserId(2L)).thenReturn(Optional.of(optOutPref));

            SendRecruitmentCommunicationRequest request = SendRecruitmentCommunicationRequest.builder()
                    .applicationId(200L)
                    .candidateId(2L)
                    .category(CommunicationCategory.OFFER_NOTIFICATION)
                    .channel(CommunicationChannel.BOTH)
                    .customSubject("Official Offer of Employment")
                    .customMessage("Your formal employment offer is ready for review.")
                    .build();

            when(communicationRepository.save(any(RecruitmentCommunication.class))).thenAnswer(i -> {
                RecruitmentCommunication c = i.getArgument(0);
                c.setId(602L);
                return c;
            });

            RecruitmentCommunicationDto result = communicationService.sendCommunication(COMPANY_ID, request, RECRUITER_EMAIL);

            assertThat(result.getDeliveryStatus()).isEqualTo(CommunicationDeliveryStatus.DELIVERED);
            verify(emailCommunicationService).sendEmail(any());
            verify(notificationService).createNotification(any());
        }
    }

    @Nested
    @DisplayName("4. Multi-Tenant and Access Security")
    class SecurityTests {

        @Test
        @DisplayName("Throws UnauthorizedException when recruiter has no access to target company")
        void rejectsUnauthorizedRecruiter() {
            doThrow(new UnauthorizedException("Access denied to tenant"))
                    .when(companyAccessPolicyService).enforceRecruitmentAccess(999L, RECRUITER_EMAIL, "VIEW_APPLICATIONS");

            SendRecruitmentCommunicationRequest request = SendRecruitmentCommunicationRequest.builder()
                    .applicationId(200L)
                    .candidateId(2L)
                    .category(CommunicationCategory.GENERAL_CORRESPONDENCE)
                    .customSubject("Test")
                    .customMessage("Test")
                    .build();

            assertThatThrownBy(() -> communicationService.sendCommunication(999L, request, RECRUITER_EMAIL))
                    .isInstanceOf(UnauthorizedException.class);
        }

        @Test
        @DisplayName("Candidate cannot access another candidate's communications")
        void preventsCandidateCrossAccess() {
            RecruitmentCommunication comm = RecruitmentCommunication.builder()
                    .id(700L)
                    .companyId(COMPANY_ID)
                    .candidateId(99L) // belongs to someone else
                    .recipientEmail("other@example.com")
                    .recipientUserId(99L)
                    .build();

            when(communicationRepository.findById(700L)).thenReturn(Optional.of(comm));

            assertThatThrownBy(() -> communicationService.markAsRead(700L, CANDIDATE_EMAIL))
                    .isInstanceOf(UnauthorizedException.class)
                    .hasMessageContaining("Access denied");
        }
    }

    @Nested
    @DisplayName("5. Resend and Delivery Tracking")
    class ResendAndTrackingTests {

        @Test
        @DisplayName("Recruiter can trigger explicit resend of communication")
        void recruiterCanResend() {
            RecruitmentCommunication comm = RecruitmentCommunication.builder()
                    .id(800L)
                    .companyId(COMPANY_ID)
                    .candidateId(2L)
                    .recipientUserId(2L)
                    .recipientEmail(CANDIDATE_EMAIL)
                    .category(CommunicationCategory.INTERVIEW_INVITATION)
                    .channel(CommunicationChannel.EMAIL)
                    .subject("Interview Invitation")
                    .content("Please confirm your interview")
                    .deliveryStatus(CommunicationDeliveryStatus.FAILED)
                    .retryCount(1)
                    .maxRetries(3)
                    .build();

            when(communicationRepository.findById(800L)).thenReturn(Optional.of(comm));
            when(communicationRepository.findByIdAndCompanyId(800L, COMPANY_ID)).thenReturn(Optional.of(comm));
            when(communicationRepository.save(any(RecruitmentCommunication.class))).thenAnswer(i -> i.getArgument(0));

            RecruitmentCommunicationDto result = communicationService.resendCommunication(COMPANY_ID, 800L, RECRUITER_EMAIL);

            assertThat(result.getRetryCount()).isEqualTo(2);
            assertThat(result.getDeliveryStatus()).isEqualTo(CommunicationDeliveryStatus.DELIVERED);
            verify(emailCommunicationService).sendEmail(any(SendEmailRequest.class));

            ArgumentCaptor<RecruitmentCommunicationDeliveryAttempt> attemptCaptor =
                    ArgumentCaptor.forClass(RecruitmentCommunicationDeliveryAttempt.class);
            verify(deliveryAttemptRepository).save(attemptCaptor.capture());
            assertThat(attemptCaptor.getValue().getIsResend()).isTrue();
        }

        @Test
        @DisplayName("Throws BadRequestException when max retries exceeded on resend")
        void failsWhenMaxRetriesExceeded() {
            RecruitmentCommunication comm = RecruitmentCommunication.builder()
                    .id(801L)
                    .companyId(COMPANY_ID)
                    .candidateId(2L)
                    .recipientUserId(2L)
                    .recipientEmail(CANDIDATE_EMAIL)
                    .category(CommunicationCategory.INTERVIEW_INVITATION)
                    .retryCount(3)
                    .maxRetries(3)
                    .build();

            when(communicationRepository.findById(801L)).thenReturn(Optional.of(comm));
            when(communicationRepository.findByIdAndCompanyId(801L, COMPANY_ID)).thenReturn(Optional.of(comm));

            assertThatThrownBy(() -> communicationService.resendCommunication(COMPANY_ID, 801L, RECRUITER_EMAIL))
                    .isInstanceOf(BadRequestException.class)
                    .hasMessageContaining("Maximum retry attempts exceeded");
        }
    }

    @Nested
    @DisplayName("6. Candidate Portal Operations")
    class CandidatePortalTests {

        @Test
        @DisplayName("Candidate marks communication as read")
        void marksCommunicationAsRead() {
            RecruitmentCommunication comm = RecruitmentCommunication.builder()
                    .id(900L)
                    .companyId(COMPANY_ID)
                    .candidateId(2L)
                    .recipientUserId(2L)
                    .recipientEmail(CANDIDATE_EMAIL)
                    .category(CommunicationCategory.INTERVIEW_INVITATION)
                    .readAt(null)
                    .build();

            when(communicationRepository.findById(900L)).thenReturn(Optional.of(comm));
            when(communicationRepository.save(any())).thenAnswer(i -> i.getArgument(0));

            RecruitmentCommunicationDto result = communicationService.markAsRead(900L, CANDIDATE_EMAIL);

            assertThat(result.getReadAt()).isNotNull();
        }

        @Test
        @DisplayName("Candidate replies to recruiter communication, creating child thread message")
        void candidateRepliesToCommunication() {
            RecruitmentCommunication parent = RecruitmentCommunication.builder()
                    .id(901L)
                    .companyId(COMPANY_ID)
                    .applicationId(200L)
                    .candidateId(2L)
                    .senderUserId(1L)
                    .senderName("Sarah Recruiter")
                    .recipientUserId(2L)
                    .recipientEmail(CANDIDATE_EMAIL)
                    .category(CommunicationCategory.INTERVIEW_INVITATION)
                    .subject("Interview Invitation")
                    .content("Please confirm your availability")
                    .channel(CommunicationChannel.BOTH)
                    .build();

            when(communicationRepository.findById(901L)).thenReturn(Optional.of(parent));
            when(communicationRepository.save(any())).thenAnswer(i -> {
                RecruitmentCommunication reply = i.getArgument(0);
                reply.setId(902L);
                return reply;
            });

            CandidateReplyRequest replyRequest = CandidateReplyRequest.builder()
                    .message("I confirm my availability for Friday 10 AM.")
                    .build();

            RecruitmentCommunicationDto reply = communicationService.replyToCommunication(901L, replyRequest, CANDIDATE_EMAIL);

            assertThat(reply.getId()).isEqualTo(902L);
            assertThat(reply.getSenderType()).isEqualTo(CommunicationSenderType.CANDIDATE);
            assertThat(reply.getSubject()).isEqualTo("Re: Interview Invitation");
            assertThat(reply.getContent()).isEqualTo("I confirm my availability for Friday 10 AM.");
            verify(notificationService).createNotification(any());
        }
    }

    @Nested
    @DisplayName("7. Event-Driven Lifecycle Integration")
    class LifecycleEventTests {

        @Test
        @DisplayName("Handles InterviewScheduledEvent successfully")
        void handlesInterviewScheduledEvent() {
            when(communicationRepository.save(any(RecruitmentCommunication.class))).thenAnswer(i -> {
                RecruitmentCommunication c = i.getArgument(0);
                c.setId(1001L);
                return c;
            });

            InterviewScheduledEvent event = new InterviewScheduledEvent(
                    300L,
                    RECRUITER_EMAIL
            );

            communicationEventListener.onInterviewScheduled(event);

            verify(communicationRepository, atLeastOnce()).save(any(RecruitmentCommunication.class));
            verify(emailCommunicationService).sendEmail(any(SendEmailRequest.class));
            verify(notificationService).createNotification(any());
        }

        @Test
        @DisplayName("Handles ApplicationStatusEvent and notifies candidate")
        void handlesApplicationStatusEvent() {
            when(communicationRepository.save(any(RecruitmentCommunication.class))).thenAnswer(i -> {
                RecruitmentCommunication c = i.getArgument(0);
                c.setId(1002L);
                return c;
            });

            communicationService.handleApplicationStatusEvent(200L, "APPLIED", "INTERVIEW", "Review commenced by engineering team.");

            verify(communicationRepository, atLeastOnce()).save(any(RecruitmentCommunication.class));
            verify(emailCommunicationService).sendEmail(any(SendEmailRequest.class));
            verify(notificationService).createNotification(any());
        }
    }
}
