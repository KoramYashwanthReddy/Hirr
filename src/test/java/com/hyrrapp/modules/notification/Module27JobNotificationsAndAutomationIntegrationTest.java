package com.hyrrapp.modules.notification;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.JwtTokenProvider;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.automation.engine.ConditionEvaluator;
import com.hyrrapp.modules.automation.entity.AutomationRule;
import com.hyrrapp.modules.automation.enums.ActionType;
import com.hyrrapp.modules.automation.enums.EventType;
import com.hyrrapp.modules.automation.event.DomainEvent;
import com.hyrrapp.modules.calendar.entity.Calendar;
import com.hyrrapp.modules.calendar.entity.CalendarEvent;
import com.hyrrapp.modules.calendar.entity.CalendarEventStatus;
import com.hyrrapp.modules.calendar.entity.CalendarEventType;
import com.hyrrapp.modules.calendar.entity.CalendarReminder;
import com.hyrrapp.modules.calendar.entity.CalendarReminderChannel;
import com.hyrrapp.modules.calendar.entity.CalendarReminderStatus;
import com.hyrrapp.modules.calendar.entity.CalendarScope;
import com.hyrrapp.modules.calendar.repository.CalendarEventRepository;
import com.hyrrapp.modules.calendar.repository.CalendarReminderRepository;
import com.hyrrapp.modules.calendar.repository.CalendarRepository;
import com.hyrrapp.modules.calendar.scheduler.CalendarReminderScheduler;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.email.entity.EmailMessage;
import com.hyrrapp.modules.email.entity.EmailType;
import com.hyrrapp.modules.email.repository.EmailMessageRepository;
import com.hyrrapp.modules.email.template.EmailTemplateService;
import com.hyrrapp.modules.jobs.service.JobLifecycleScheduler;
import com.hyrrapp.modules.notification.dto.CreateNotificationCommand;
import com.hyrrapp.modules.notification.dto.NotificationResponse;
import com.hyrrapp.modules.notification.dto.UpdateNotificationPreferenceRequest;
import com.hyrrapp.modules.notification.entity.Notification;
import com.hyrrapp.modules.notification.entity.NotificationPreference;
import com.hyrrapp.modules.notification.entity.NotificationStatus;
import com.hyrrapp.modules.notification.entity.NotificationType;
import com.hyrrapp.modules.notification.entity.RelatedResourceType;
import com.hyrrapp.modules.notification.repository.NotificationPreferenceRepository;
import com.hyrrapp.modules.notification.repository.NotificationRepository;
import com.hyrrapp.modules.notification.service.NotificationEventConsumer;
import com.hyrrapp.modules.notification.service.NotificationService;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import com.hyrrapp.modules.user.entity.JobAlert;
import com.hyrrapp.modules.user.repository.JobAlertDeliveryRepository;
import com.hyrrapp.modules.user.repository.JobAlertRepository;
import com.hyrrapp.modules.user.service.JobAlertService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Production-grade integration test suite for MODULE 27:
 * - Job Notifications & Business Event Mapping
 * - Server-side Notification Preferences & Channel Filtering
 * - In-App Notification Center REST API & Idempotent Read Operations
 * - Scheduled Tasks: Job Closing Reminders, Expiration, Alert Evaluation, Interview Reminders
 * - Deterministic Rule Engine Condition Evaluator with strict allowlisting
 * - Email Delivery Abstraction & Template HTML Escaping
 * - Cross-user Security & Tenant Isolation
 */
@SpringBootTest
@ActiveProfiles("test")
public class Module27JobNotificationsAndAutomationIntegrationTest {

    private MockMvc mockMvc;

    @Autowired
    private WebApplicationContext webApplicationContext;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private CompanyRepository companyRepository;

    @Autowired
    private CompanyMemberRepository companyMemberRepository;

    @Autowired
    private JobPostingRepository jobPostingRepository;

    @Autowired
    private JobAlertRepository jobAlertRepository;

    @Autowired
    private JobAlertDeliveryRepository jobAlertDeliveryRepository;

    @Autowired
    private NotificationRepository notificationRepository;

    @Autowired
    private NotificationPreferenceRepository notificationPreferenceRepository;

    @Autowired
    private EmailMessageRepository emailMessageRepository;

    @Autowired
    private CalendarRepository calendarRepository;

    @Autowired
    private CalendarEventRepository calendarEventRepository;

    @Autowired
    private CalendarReminderRepository calendarReminderRepository;

    @Autowired
    private NotificationService notificationService;

    @Autowired
    private NotificationEventConsumer notificationEventConsumer;

    @Autowired
    private JobLifecycleScheduler jobLifecycleScheduler;

    @Autowired
    private CalendarReminderScheduler calendarReminderScheduler;

    @Autowired
    private JobAlertService jobAlertService;

    @Autowired
    private ConditionEvaluator conditionEvaluator;

    @Autowired
    private EmailTemplateService emailTemplateService;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

    @Autowired
    private ObjectMapper objectMapper;

    private User candidateUser;
    private User recruiterUser;
    private User unauthorizedUser;

    private String candidateToken;
    private String recruiterToken;
    private String unauthorizedToken;

    private Company testCompany;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders
                .webAppContextSetup(webApplicationContext)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .build();

        String suffix = UUID.randomUUID().toString().substring(0, 8);

        testCompany = companyRepository.save(Company.builder()
                .name("Acme Tech " + suffix)
                .domain(suffix + ".acmetech.com")
                .email("contact@" + suffix + ".acmetech.com")
                .industry("Technology")
                .build());

        candidateUser = userRepository.save(User.builder()
                .firstName("John")
                .lastName("Candidate")
                .email("candidate_" + suffix + "@domain.com")
                .password(passwordEncoder.encode("Password123!"))
                .role(Role.USER)
                .active(true)
                .build());

        UserPrincipal candidatePrincipal = UserPrincipal.create(candidateUser);
        UsernamePasswordAuthenticationToken candidateAuth =
                new UsernamePasswordAuthenticationToken(candidatePrincipal, null, candidatePrincipal.getAuthorities());
        candidateToken = jwtTokenProvider.generateToken(candidateAuth);

        recruiterUser = userRepository.save(User.builder()
                .firstName("Sarah")
                .lastName("Recruiter")
                .email("recruiter_" + suffix + "@domain.com")
                .password(passwordEncoder.encode("Password123!"))
                .role(Role.RECRUITER)
                .active(true)
                .build());

        CompanyMember recruiterMember = companyMemberRepository.save(CompanyMember.builder()
                .user(recruiterUser)
                .company(testCompany)
                .role(CompanyRole.RECRUITER)
                .status(CompanyMemberStatus.ACTIVE)
                .build());

        UserPrincipal recruiterPrincipal = UserPrincipal.create(recruiterUser, List.of(recruiterMember));
        UsernamePasswordAuthenticationToken recruiterAuth =
                new UsernamePasswordAuthenticationToken(recruiterPrincipal, null, recruiterPrincipal.getAuthorities());
        recruiterToken = jwtTokenProvider.generateToken(recruiterAuth);

        unauthorizedUser = userRepository.save(User.builder()
                .firstName("Eve")
                .lastName("Intruder")
                .email("intruder_" + suffix + "@domain.com")
                .password(passwordEncoder.encode("Password123!"))
                .role(Role.USER)
                .active(true)
                .build());

        UserPrincipal unauthorizedPrincipal = UserPrincipal.create(unauthorizedUser);
        UsernamePasswordAuthenticationToken unauthorizedAuth =
                new UsernamePasswordAuthenticationToken(unauthorizedPrincipal, null, unauthorizedPrincipal.getAuthorities());
        unauthorizedToken = jwtTokenProvider.generateToken(unauthorizedAuth);
    }

    // ─────────────────────────────────────────────────────────────────────────────
    // 1. DOMAIN EVENT CONSUMPTION & NOTIFICATION LIFECYCLE
    // ─────────────────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("Event Mapping: Job published event generates in-app notification and queued email")
    void testJobPublishedEvent_DispatchesNotificationAndEmail() {
        String eventId = UUID.randomUUID().toString();
        DomainEvent event = DomainEvent.builder()
                .eventId(eventId)
                .eventType(EventType.JOB_POSTING_PUBLISHED)
                .aggregateType("JOB_POSTING")
                .aggregateId(1001L)
                .userId(candidateUser.getId())
                .payload(Map.of(
                        "jobTitle", "Senior Software Engineer",
                        "company", testCompany.getName()
                ))
                .build();

        notificationEventConsumer.handleDomainEvent(event);

        List<Notification> notifs = notificationRepository.findByUserId(candidateUser.getId());
        assertThat(notifs).isNotEmpty();
        Notification latest = notifs.get(0);
        assertThat(latest.getType()).isEqualTo(NotificationType.JOB_PUBLISHED);
        assertThat(latest.getTitle()).isEqualTo("Job Posting Published");
        assertThat(latest.getMessage()).contains("Senior Software Engineer");
        assertThat(latest.getRelatedResourceType()).isEqualTo(RelatedResourceType.JOB);
        assertThat(latest.getStatus()).isEqualTo(NotificationStatus.UNREAD);

        // Verify email message was queued via EmailCommunicationService
        List<EmailMessage> emails = emailMessageRepository.findByRecipientEmailOrderByCreatedAtDesc(candidateUser.getEmail());
        assertThat(emails).isNotEmpty();
        EmailMessage email = emails.get(emails.size() - 1);
        assertThat(email.getEmailType()).isEqualTo(EmailType.JOB_PUBLISHED);
        assertThat(email.getSubject()).contains("Job Posting Published");
    }

    @Test
    @DisplayName("Event Mapping: Application withdrawn event notifies the assigned recruiter")
    void testApplicationWithdrawnEvent_NotifiesRecruiter() {
        String eventId = UUID.randomUUID().toString();
        DomainEvent event = DomainEvent.builder()
                .eventId(eventId)
                .eventType(EventType.APPLICATION_WITHDRAWN)
                .aggregateType("APPLICATION")
                .aggregateId(2002L)
                .userId(recruiterUser.getId())
                .payload(Map.of(
                        "jobTitle", "Lead Architect",
                        "company", testCompany.getName()
                ))
                .build();

        notificationEventConsumer.handleDomainEvent(event);

        List<Notification> notifs = notificationRepository.findByUserId(recruiterUser.getId());
        assertThat(notifs).isNotEmpty();
        Notification latest = notifs.get(0);
        assertThat(latest.getType()).isEqualTo(NotificationType.APPLICATION_WITHDRAWN);
        assertThat(latest.getTitle()).isEqualTo("Application Withdrawn");
        assertThat(latest.getMessage()).contains("Lead Architect");
    }

    @Test
    @DisplayName("Event Mapping: Recruiter assigned event notifies the recruiter with candidate details")
    void testRecruiterAssignedEvent_NotifiesRecruiter() {
        String eventId = UUID.randomUUID().toString();
        DomainEvent event = DomainEvent.builder()
                .eventId(eventId)
                .eventType(EventType.RECRUITER_ASSIGNED)
                .aggregateType("APPLICATION")
                .aggregateId(3003L)
                .userId(recruiterUser.getId())
                .payload(Map.of(
                        "jobTitle", "DevOps Specialist",
                        "candidateName", "John Candidate"
                ))
                .build();

        notificationEventConsumer.handleDomainEvent(event);

        List<Notification> notifs = notificationRepository.findByUserId(recruiterUser.getId());
        assertThat(notifs).isNotEmpty();
        Notification latest = notifs.get(0);
        assertThat(latest.getType()).isEqualTo(NotificationType.RECRUITER_ASSIGNED);
        assertThat(latest.getMessage()).contains("John Candidate");
    }

    @Test
    @DisplayName("Idempotency: Replaying the same domain event does not produce duplicate notifications")
    void testDomainEvent_IdempotentDeduplication() {
        String eventId = "fixed-event-id-" + UUID.randomUUID();
        DomainEvent event = DomainEvent.builder()
                .eventId(eventId)
                .eventType(EventType.JOB_POSTING_PUBLISHED)
                .aggregateType("JOB_POSTING")
                .aggregateId(5005L)
                .userId(candidateUser.getId())
                .payload(Map.of("jobTitle", "Staff Engineer"))
                .build();

        notificationEventConsumer.handleDomainEvent(event);
        notificationEventConsumer.handleDomainEvent(event); // Replay

        List<Notification> notifs = notificationRepository.findByUserId(candidateUser.getId());
        long count = notifs.stream()
                .filter(n -> ("notif-domain-" + eventId).equals(n.getIdempotencyKey()))
                .count();
        assertThat(count).isEqualTo(1);
    }

    // ─────────────────────────────────────────────────────────────────────────────
    // 2. SERVER-SIDE NOTIFICATION PREFERENCES & CHANNEL TOGGLING
    // ─────────────────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("Preferences: Disabling application notifications suppresses in-app and email delivery")
    void testPreferences_CategorySuppression() {
        notificationPreferenceRepository.save(NotificationPreference.builder()
                .user(candidateUser)
                .enabled(true)
                .applicationNotificationsEnabled(false) // Suppressed
                .inAppNotificationsEnabled(true)
                .emailNotificationsEnabled(true)
                .build());

        CreateNotificationCommand command = CreateNotificationCommand.builder()
                .userId(candidateUser.getId())
                .type(NotificationType.APPLICATION_CREATED)
                .title("Application Created")
                .message("Suppressed application test")
                .idempotencyKey("cmd-suppressed-" + UUID.randomUUID())
                .build();

        NotificationResponse response = notificationService.createNotification(command);
        assertThat(response).isNull();

        List<Notification> notifs = notificationRepository.findByUserId(candidateUser.getId());
        assertThat(notifs).isEmpty();
    }

    @Test
    @DisplayName("Preferences: In-app disabled but email enabled delivers email without in-app record")
    void testPreferences_InAppDisabledEmailEnabled() {
        notificationPreferenceRepository.save(NotificationPreference.builder()
                .user(candidateUser)
                .enabled(true)
                .generalNotificationsEnabled(true)
                .inAppNotificationsEnabled(false) // No in-app
                .emailNotificationsEnabled(true)  // Email active
                .build());

        CreateNotificationCommand command = CreateNotificationCommand.builder()
                .userId(candidateUser.getId())
                .type(NotificationType.JOB_ALERT)
                .title("Job Alert Matches")
                .message("5 new jobs matched your search")
                .idempotencyKey("cmd-email-only-" + UUID.randomUUID())
                .build();

        NotificationResponse response = notificationService.createNotification(command);
        assertThat(response).isNull(); // No in-app record returned

        List<Notification> notifs = notificationRepository.findByUserId(candidateUser.getId());
        assertThat(notifs).isEmpty();

        // But email was queued
        List<EmailMessage> emails = emailMessageRepository.findByRecipientEmailOrderByCreatedAtDesc(candidateUser.getEmail());
        assertThat(emails).isNotEmpty();
        EmailMessage email = emails.get(emails.size() - 1);
        assertThat(email.getEmailType()).isEqualTo(EmailType.JOB_ALERT);
    }

    // ─────────────────────────────────────────────────────────────────────────────
    // 3. IN-APP NOTIFICATION CENTER REST API & UNREAD COUNTS
    // ─────────────────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("Notification Center API: Paginated retrieval and unread count")
    void testNotificationCenterApi_FeedAndCount() throws Exception {
        // Create 3 unread notifications
        for (int i = 1; i <= 3; i++) {
            notificationRepository.save(Notification.builder()
                    .user(candidateUser)
                    .type(NotificationType.APPLICATION_STATUS_CHANGED)
                    .title("Status Change " + i)
                    .message("Application advanced to stage " + i)
                    .status(NotificationStatus.UNREAD)
                    .idempotencyKey("feed-test-" + i + "-" + UUID.randomUUID())
                    .build());
        }

        mockMvc.perform(get("/api/notifications")
                        .header("Authorization", "Bearer " + candidateToken)
                        .param("page", "0")
                        .param("size", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.content", hasSize(3)))
                .andExpect(jsonPath("$.data.totalElements").value(3));

        mockMvc.perform(get("/api/notifications/unread-count")
                        .header("Authorization", "Bearer " + candidateToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.count").value(3));
    }

    @Test
    @DisplayName("Notification Center API: Mark single notification as read is idempotent")
    void testNotificationCenterApi_MarkAsReadIdempotent() throws Exception {
        Notification notif = notificationRepository.save(Notification.builder()
                .user(candidateUser)
                .type(NotificationType.INTERVIEW_CREATED)
                .title("Interview Scheduled")
                .message("Technical interview with Acme")
                .status(NotificationStatus.UNREAD)
                .idempotencyKey("read-test-" + UUID.randomUUID())
                .build());

        // First mark as read
        mockMvc.perform(patch("/api/notifications/" + notif.getId() + "/read")
                        .header("Authorization", "Bearer " + candidateToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("READ"))
                .andExpect(jsonPath("$.data.readAt").isNotEmpty());

        // Second mark as read (idempotent, does not error)
        mockMvc.perform(patch("/api/notifications/" + notif.getId() + "/read")
                        .header("Authorization", "Bearer " + candidateToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("READ"));
    }

    @Test
    @DisplayName("Notification Center API: Mark all notifications as read")
    void testNotificationCenterApi_MarkAllAsRead() throws Exception {
        for (int i = 1; i <= 2; i++) {
            notificationRepository.save(Notification.builder()
                    .user(candidateUser)
                    .type(NotificationType.GENERAL)
                    .title("Notice " + i)
                    .message("General notice")
                    .status(NotificationStatus.UNREAD)
                    .idempotencyKey("mark-all-" + i + "-" + UUID.randomUUID())
                    .build());
        }

        mockMvc.perform(patch("/api/notifications/read-all")
                        .header("Authorization", "Bearer " + candidateToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.markedCount").value(2));

        mockMvc.perform(get("/api/notifications/unread-count")
                        .header("Authorization", "Bearer " + candidateToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.count").value(0));
    }

    @Test
    @DisplayName("Preferences API: Update preferences via PATCH /api/notification-preferences")
    void testNotificationPreferencesApi_Patch() throws Exception {
        UpdateNotificationPreferenceRequest req = new UpdateNotificationPreferenceRequest();
        req.setEnabled(true);
        req.setApplicationNotificationsEnabled(true);
        req.setApplicationStatusNotificationsEnabled(false);
        req.setInterviewNotificationsEnabled(true);
        req.setInterviewReminderNotificationsEnabled(true);
        req.setGeneralNotificationsEnabled(true);
        req.setEmailNotificationsEnabled(false); // Disable emails

        mockMvc.perform(patch("/api/notification-preferences")
                        .header("Authorization", "Bearer " + candidateToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.emailNotificationsEnabled").value(false))
                .andExpect(jsonPath("$.data.applicationStatusNotificationsEnabled").value(false));
    }

    // ─────────────────────────────────────────────────────────────────────────────
    // 4. SCHEDULED TASKS: JOB CLOSING REMINDERS & LIFECYCLE
    // ─────────────────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("Scheduler: Job closing reminders detected and dispatched with daily deduplication")
    void testJobClosingReminders_DispatchesDeduplicatedReminder() {
        LocalDateTime now = LocalDateTime.now();
        // Create an active job expiring in 2 days (within 3-day window)
        JobPosting job = jobPostingRepository.save(JobPosting.builder()
                .title("Closing Soon Role")
                .company(testCompany.getName())
                .companyId(testCompany.getId())
                .userId(recruiterUser.getId())
                .assignedRecruiterId(recruiterUser.getId())
                .status("ACTIVE")
                .expiresAt(now.plusDays(2))
                .build());

        int count1 = jobLifecycleScheduler.pollAndSendClosingReminders();
        assertThat(count1).isGreaterThanOrEqualTo(1);

        List<Notification> notifs = notificationRepository.findByUserId(recruiterUser.getId());
        assertThat(notifs).anyMatch(n -> n.getType() == NotificationType.JOB_CLOSING_SOON && n.getMessage().contains("Closing Soon Role"));

        // Running poller again immediately on the same day is deduplicated
        int count2 = jobLifecycleScheduler.pollAndSendClosingReminders();
        assertThat(count2).isEqualTo(0);
    }

    // ─────────────────────────────────────────────────────────────────────────────
    // 5. SCHEDULED TASKS: INTERVIEW REMINDERS & CANCELLATION SAFETY
    // ─────────────────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("Scheduler: Calendar reminder is delivered to candidate")
    void testCalendarReminder_EligibleDelivery() {
        LocalDateTime now = LocalDateTime.now();
        Calendar calendar = calendarRepository.save(Calendar.builder()
                .name("Interviews")
                .scope(CalendarScope.PERSONAL)
                .ownerUser(recruiterUser)
                .company(testCompany)
                .build());

        CalendarEvent event = calendarEventRepository.save(CalendarEvent.builder()
                .calendar(calendar)
                .createdBy(recruiterUser)
                .eventType(CalendarEventType.INTERVIEW)
                .title("Final Round Interview")
                .status(CalendarEventStatus.CONFIRMED)
                .startTime(now.plusMinutes(10))
                .endTime(now.plusMinutes(40))
                .build());

        CalendarReminder reminder = calendarReminderRepository.save(CalendarReminder.builder()
                .event(event)
                .user(candidateUser)
                .channel(CalendarReminderChannel.IN_APP)
                .status(CalendarReminderStatus.PENDING)
                .remindAt(now.minusMinutes(1)) // Due
                .scheduleVersion(0)
                .retryCount(0)
                .idempotencyKey("rem-test-" + UUID.randomUUID())
                .build());

        int processed = calendarReminderScheduler.processReminders();
        assertThat(processed).isGreaterThanOrEqualTo(1);

        CalendarReminder updated = calendarReminderRepository.findById(reminder.getId()).orElseThrow();
        assertThat(updated.getStatus()).isEqualTo(CalendarReminderStatus.SENT);
        assertThat(updated.getSentAt()).isNotNull();

        List<Notification> notifs = notificationRepository.findByUserId(candidateUser.getId());
        assertThat(notifs).anyMatch(n -> n.getType() == NotificationType.CALENDAR_EVENT_REMINDER && n.getMessage().contains("Final Round Interview"));
    }

    @Test
    @DisplayName("Scheduler: Cancelled interview reminders are safely marked CANCELLED without delivery")
    void testCalendarReminder_CancelledEventSkipped() {
        LocalDateTime now = LocalDateTime.now();
        Calendar calendar = calendarRepository.save(Calendar.builder()
                .name("Interviews")
                .scope(CalendarScope.PERSONAL)
                .ownerUser(recruiterUser)
                .company(testCompany)
                .build());

        CalendarEvent cancelledEvent = calendarEventRepository.save(CalendarEvent.builder()
                .calendar(calendar)
                .createdBy(recruiterUser)
                .eventType(CalendarEventType.INTERVIEW)
                .title("Cancelled Technical Screen")
                .status(CalendarEventStatus.CANCELLED) // CANCELLED
                .startTime(now.plusMinutes(10))
                .endTime(now.plusMinutes(40))
                .build());

        CalendarReminder reminder = calendarReminderRepository.save(CalendarReminder.builder()
                .event(cancelledEvent)
                .user(candidateUser)
                .channel(CalendarReminderChannel.IN_APP)
                .status(CalendarReminderStatus.PENDING)
                .remindAt(now.minusMinutes(1)) // Due
                .scheduleVersion(0)
                .retryCount(0)
                .idempotencyKey("rem-test-" + UUID.randomUUID())
                .build());

        int processed = calendarReminderScheduler.processReminders();
        CalendarReminder updated = calendarReminderRepository.findById(reminder.getId()).orElseThrow();
        assertThat(updated.getStatus()).isEqualTo(CalendarReminderStatus.CANCELLED);

        // No reminder notification delivered
        List<Notification> notifs = notificationRepository.findByUserId(candidateUser.getId());
        assertThat(notifs).noneMatch(n -> n.getMessage() != null && n.getMessage().contains("Cancelled Technical Screen"));
    }

    // ─────────────────────────────────────────────────────────────────────────────
    // 6. DETERMINISTIC RULE-BASED AUTOMATION (CONDITION EVALUATOR)
    // ─────────────────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("Rule Automation: Whitelisted condition evaluation succeeds deterministically")
    void testConditionEvaluator_WhitelistedFields() {
        String conditionsJson = "[{\"field\":\"jobStatus\",\"operator\":\"EQUALS\",\"value\":\"ACTIVE\"}," +
                                "{\"field\":\"durationMinutes\",\"operator\":\"GREATER_THAN\",\"value\":\"30\"}]";

        List<String> errors = conditionEvaluator.validate(conditionsJson);
        assertThat(errors).isEmpty();

        Map<String, Object> matchingPayload = Map.of(
                "jobStatus", "ACTIVE",
                "durationMinutes", 45
        );
        boolean matched = conditionEvaluator.evaluate(conditionsJson, matchingPayload);
        assertThat(matched).isTrue();

        Map<String, Object> nonMatchingPayload = Map.of(
                "jobStatus", "ACTIVE",
                "durationMinutes", 20
        );
        boolean notMatched = conditionEvaluator.evaluate(conditionsJson, nonMatchingPayload);
        assertThat(notMatched).isFalse();
    }

    @Test
    @DisplayName("Rule Security: Non-whitelisted fields or unallowed operators are rejected")
    void testConditionEvaluator_RejectsMaliciousOrNonWhitelisted() {
        String maliciousConditions = "[{\"field\":\"systemPassword\",\"operator\":\"EXEC_SQL\",\"value\":\"DROP TABLE\"}]";
        List<String> errors = conditionEvaluator.validate(maliciousConditions);
        assertThat(errors).isNotEmpty();

        boolean evaluated = conditionEvaluator.evaluate(maliciousConditions, Map.of("systemPassword", "foo"));
        assertThat(evaluated).isFalse();
    }

    // ─────────────────────────────────────────────────────────────────────────────
    // 7. SECURITY & PRIVACY: TENANT ISOLATION & XSS PROTECTION
    // ─────────────────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("Security: Unauthorized user cannot read or mark another user's notification")
    void testSecurity_CrossUserAccessForbidden() throws Exception {
        Notification notif = notificationRepository.save(Notification.builder()
                .user(candidateUser)
                .type(NotificationType.APPLICATION_CREATED)
                .title("Confidential Application")
                .message("Private applicant details")
                .status(NotificationStatus.UNREAD)
                .idempotencyKey("cross-user-" + UUID.randomUUID())
                .build());

        // Unauthorized user attempts GET
        mockMvc.perform(get("/api/notifications/" + notif.getId())
                        .header("Authorization", "Bearer " + unauthorizedToken))
                .andExpect(status().isNotFound());

        // Unauthorized user attempts PATCH read
        mockMvc.perform(patch("/api/notifications/" + notif.getId() + "/read")
                        .header("Authorization", "Bearer " + unauthorizedToken))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("Security: HTML injection in email notification templates is strictly escaped")
    void testSecurity_TemplateEscapesHtmlInjection() {
        String xssPayload = "<script>alert('pwned')</script>";
        Map<String, Object> variables = Map.of(
                "name", "Attacker " + xssPayload,
                "message", "Malicious content " + xssPayload
        );

        String rendered = emailTemplateService.render(EmailType.GENERAL, variables);
        assertThat(rendered).doesNotContain("<script>alert('pwned')</script>");
        assertThat(rendered).contains("&lt;script&gt;alert(&#x27;pwned&#x27;)&lt;/script&gt;");
    }
}
