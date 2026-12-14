package com.hyrrapp.modules.calendar.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.hyrrapp.modules.application.entity.ApplicationStatus;
import com.hyrrapp.modules.application.entity.JobApplication;
import com.hyrrapp.modules.application.repository.JobApplicationRepository;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.JwtTokenProvider;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.calendar.dto.CalendarParticipantRequest;
import com.hyrrapp.modules.calendar.dto.CancelCalendarEventRequest;
import com.hyrrapp.modules.calendar.dto.CreateCalendarEventRequest;
import com.hyrrapp.modules.calendar.dto.RescheduleCalendarEventRequest;
import com.hyrrapp.modules.calendar.dto.UpdateCalendarNotificationPreferenceRequest;
import com.hyrrapp.modules.calendar.entity.*;
import com.hyrrapp.modules.calendar.repository.CalendarEventRepository;
import com.hyrrapp.modules.calendar.repository.CalendarParticipantRepository;
import com.hyrrapp.modules.calendar.repository.CalendarReminderRepository;
import com.hyrrapp.modules.calendar.repository.CalendarRepository;
import com.hyrrapp.modules.calendar.scheduler.CalendarReminderScheduler;
import com.hyrrapp.modules.calendar.service.CalendarEventService;
import com.hyrrapp.modules.calendar.service.CalendarNotificationService;
import com.hyrrapp.modules.interview.dto.InterviewCreateRequest;
import com.hyrrapp.modules.interview.dto.InterviewRescheduleRequest;
import com.hyrrapp.modules.interview.entity.Interview;
import com.hyrrapp.modules.interview.entity.InterviewRound;
import com.hyrrapp.modules.interview.entity.InterviewStatus;
import com.hyrrapp.modules.interview.entity.InterviewType;
import com.hyrrapp.modules.interview.repository.InterviewRepository;
import com.hyrrapp.modules.interview.service.InterviewService;
import com.hyrrapp.modules.notification.entity.Notification;
import com.hyrrapp.modules.notification.entity.NotificationPreference;
import com.hyrrapp.modules.notification.entity.NotificationType;
import com.hyrrapp.modules.notification.repository.NotificationPreferenceRepository;
import com.hyrrapp.modules.notification.repository.NotificationRepository;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class CalendarNotificationAndReminderIntegrationTest {

    private MockMvc mockMvc;

    @Autowired
    private WebApplicationContext webApplicationContext;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private CompanyRepository companyRepository;

    @Autowired
    private CalendarRepository calendarRepository;

    @Autowired
    private CalendarEventRepository calendarEventRepository;

    @Autowired
    private CalendarParticipantRepository calendarParticipantRepository;

    @Autowired
    private CalendarReminderRepository calendarReminderRepository;

    @Autowired
    private NotificationRepository notificationRepository;

    @Autowired
    private NotificationPreferenceRepository notificationPreferenceRepository;

    @Autowired
    private CalendarEventService calendarEventService;

    @Autowired
    private InterviewService interviewService;

    @Autowired
    private CalendarNotificationService calendarNotificationService;

    @Autowired
    private CalendarReminderScheduler calendarReminderScheduler;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

    @Autowired
    private JobApplicationRepository jobApplicationRepository;

    @Autowired
    private InterviewRepository interviewRepository;

    private final ObjectMapper objectMapper = new ObjectMapper().registerModule(new JavaTimeModule());

    private User organizer;
    private String organizerToken;
    private Calendar organizerCalendar;

    private User participantUser;
    private String participantToken;

    private User otherUser;
    private String otherToken;

    private JobApplication testApplication;
    private Company company;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .build();

        company = companyRepository.save(Company.builder()
                .name("HirrApp Corp M12")
                .domain("hirrapp-m12-" + java.util.UUID.randomUUID() + ".example")
                .status("ACTIVE")
                .verification("VERIFIED")
                .verificationStatus("APPROVED")
                .build());

        organizer = userRepository.save(User.builder()
                .name("Sarah Organizer")
                .email("sarah.organizer.m12@hirrapp.com")
                .password(passwordEncoder.encode("Password123!"))
                .role(Role.ADMIN)
                .timezone("UTC")
                .active(true)
                .build());
        organizerToken = jwtTokenProvider.generateTokenFromUserDetails(UserPrincipal.create(organizer));

        organizerCalendar = calendarRepository.save(Calendar.builder()
                .name("Sarah Recruitment Calendar")
                .scope(CalendarScope.PERSONAL)
                .ownerUser(organizer)
                .timezone("UTC")
                .isPrimary(true)
                .isActive(true)
                .color("#2563EB")
                .build());

        participantUser = userRepository.save(User.builder()
                .name("Jane Candidate")
                .email("jane.candidate.m12@hirrapp.com")
                .password(passwordEncoder.encode("Password123!"))
                .role(Role.USER)
                .timezone("UTC")
                .active(true)
                .build());
        participantToken = jwtTokenProvider.generateTokenFromUserDetails(UserPrincipal.create(participantUser));

        otherUser = userRepository.save(User.builder()
                .name("Dave Outsider")
                .email("dave.outsider.m12@hirrapp.com")
                .password(passwordEncoder.encode("Password123!"))
                .role(Role.USER)
                .timezone("UTC")
                .active(true)
                .build());
        otherToken = jwtTokenProvider.generateTokenFromUserDetails(UserPrincipal.create(otherUser));

        testApplication = jobApplicationRepository.save(JobApplication.builder()
                .user(participantUser)
                .companyId(company.getId())
                .status(ApplicationStatus.INTERVIEW)
                .jobTitle("Principal Engineer")
                .companyName("HirrApp Corp M12")
                .build());
    }

    // =========================================================================
    // 1. EVENT LIFECYCLE NOTIFICATIONS & REMINDER SCHEDULING
    // =========================================================================

    @Test
    @DisplayName("Should generate notification and schedule reminders upon event creation")
    void testEventCreationGeneratesNotificationsAndReminders() {
        LocalDateTime start = LocalDateTime.now().plusDays(2).withHour(10).withMinute(0).withSecond(0).withNano(0);
        LocalDateTime end = start.plusHours(1);

        CreateCalendarEventRequest req = CreateCalendarEventRequest.builder()
                .title("Architecture Review Session")
                .description("Discussion on cloud design")
                .startTime(start)
                .endTime(end)
                .eventType(CalendarEventType.INTERVIEW)
                .timezone("UTC")
                .participants(List.of(
                        CalendarParticipantRequest.builder()
                                .userId(participantUser.getId())
                                .email(participantUser.getEmail())
                                .name(participantUser.getName())
                                .role(CalendarParticipantRole.ATTENDEE)
                                .build()
                ))
                .build();

        var created = calendarEventService.createEvent(organizerCalendar.getId(), req, organizer.getEmail());
        assertThat(created).isNotNull();

        // Verify in-app notifications generated for participant
        List<Notification> participantNotifs = notificationRepository.findByUserId(
                participantUser.getId(), PageRequest.of(0, 50)).getContent();
        assertThat(participantNotifs).isNotEmpty();
        assertThat(participantNotifs.stream().anyMatch(n -> n.getType() == NotificationType.CALENDAR_EVENT_CREATED)).isTrue();

        // Verify reminder scheduled for participant
        List<CalendarReminder> reminders = calendarReminderRepository.findByEventIdAndStatusIn(
                created.getId(), List.of(CalendarReminderStatus.PENDING));
        assertThat(reminders).isNotEmpty();
        assertThat(reminders.stream().anyMatch(r -> r.getUser().getId().equals(participantUser.getId()))).isTrue();
        assertThat(reminders.get(0).getRemindAt()).isBefore(start);
    }

    @Test
    @DisplayName("Should invalidate old reminders and create new reminders upon event rescheduling")
    void testEventReschedulingInvalidatesOldReminders() {
        LocalDateTime start = LocalDateTime.now().plusDays(2).withHour(14).withMinute(0).withSecond(0).withNano(0);
        LocalDateTime end = start.plusHours(1);

        CreateCalendarEventRequest req = CreateCalendarEventRequest.builder()
                .title("System Design Interview")
                .startTime(start)
                .endTime(end)
                .eventType(CalendarEventType.INTERVIEW)
                .timezone("UTC")
                .participants(List.of(
                        CalendarParticipantRequest.builder()
                                .userId(participantUser.getId())
                                .email(participantUser.getEmail())
                                .name(participantUser.getName())
                                .role(CalendarParticipantRole.ATTENDEE)
                                .build()
                ))
                .build();

        var created = calendarEventService.createEvent(organizerCalendar.getId(), req, organizer.getEmail());

        List<CalendarReminder> initialReminders = calendarReminderRepository.findByEventIdAndStatusIn(
                created.getId(), List.of(CalendarReminderStatus.PENDING));
        assertThat(initialReminders).isNotEmpty();

        LocalDateTime newStart = start.plusDays(3);
        LocalDateTime newEnd = end.plusDays(3);

        RescheduleCalendarEventRequest rescheduleReq = RescheduleCalendarEventRequest.builder()
                .newStartTime(newStart)
                .newEndTime(newEnd)
                .reason("Interviewer conflicting flight schedule")
                .build();

        calendarEventService.rescheduleEvent(created.getId(), rescheduleReq, organizer.getEmail());

        // Verify old reminders are cancelled
        for (CalendarReminder oldRem : initialReminders) {
            CalendarReminder refreshed = calendarReminderRepository.findById(oldRem.getId()).orElseThrow();
            assertThat(refreshed.getStatus()).isEqualTo(CalendarReminderStatus.CANCELLED);
        }

        // Verify new pending reminders created reflecting new schedule
        List<CalendarReminder> newReminders = calendarReminderRepository.findByEventIdAndStatusIn(
                created.getId(), List.of(CalendarReminderStatus.PENDING));
        assertThat(newReminders).isNotEmpty();
        assertThat(newReminders.get(0).getRemindAt()).isBefore(newStart);

        // Verify reschedule notification
        List<Notification> participantNotifs = notificationRepository.findByUserId(
                participantUser.getId(), PageRequest.of(0, 50)).getContent();
        assertThat(participantNotifs.stream().anyMatch(n -> n.getType() == NotificationType.CALENDAR_EVENT_RESCHEDULED)).isTrue();
    }

    @Test
    @DisplayName("Should cancel pending reminders and notify participants upon event cancellation")
    void testEventCancellationCancelsPendingReminders() {
        LocalDateTime start = LocalDateTime.now().plusDays(2).withHour(11).withMinute(0).withSecond(0).withNano(0);
        LocalDateTime end = start.plusHours(1);

        CreateCalendarEventRequest req = CreateCalendarEventRequest.builder()
                .title("Coding Pair Programming")
                .startTime(start)
                .endTime(end)
                .eventType(CalendarEventType.INTERVIEW)
                .timezone("UTC")
                .participants(List.of(
                        CalendarParticipantRequest.builder()
                                .userId(participantUser.getId())
                                .email(participantUser.getEmail())
                                .name(participantUser.getName())
                                .role(CalendarParticipantRole.ATTENDEE)
                                .build()
                ))
                .build();

        var created = calendarEventService.createEvent(organizerCalendar.getId(), req, organizer.getEmail());

        CancelCalendarEventRequest cancelReq = CancelCalendarEventRequest.builder()
                .reason("Position filled internally")
                .build();

        calendarEventService.cancelEvent(created.getId(), cancelReq, organizer.getEmail());

        // Verify all reminders cancelled
        List<CalendarReminder> pendingReminders = calendarReminderRepository.findByEventIdAndStatusIn(
                created.getId(), List.of(CalendarReminderStatus.PENDING, CalendarReminderStatus.RETRY_PENDING));
        assertThat(pendingReminders).isEmpty();

        // Verify cancellation notification
        List<Notification> participantNotifs = notificationRepository.findByUserId(
                participantUser.getId(), PageRequest.of(0, 50)).getContent();
        assertThat(participantNotifs.stream().anyMatch(n -> n.getType() == NotificationType.CALENDAR_EVENT_CANCELLED)).isTrue();
    }

    // =========================================================================
    // 2. INTERVIEW LIFECYCLE NOTIFICATIONS & REMINDERS
    // =========================================================================

    @Test
    @DisplayName("Should schedule reminders and notifications when interview is scheduled and rescheduled")
    void testInterviewLifecycleNotificationsAndReminders() {
        LocalDateTime scheduledAt = LocalDateTime.now().plusDays(3).withHour(15).withMinute(0).withSecond(0).withNano(0);

        InterviewCreateRequest ivReq = InterviewCreateRequest.builder()
                .applicationId(testApplication.getId())
                .interviewType(InterviewType.VIDEO)
                .round(InterviewRound.TECHNICAL)
                .scheduledAt(scheduledAt)
                .durationMinutes(60)
                .interviewerName(organizer.getName())
                .interviewerEmail(organizer.getEmail())
                .meetingPlatform("Google Meet")
                .meetingLink("https://meet.google.com/abc-defg-hij")
                .interviewTitle("Round 2 System Architecture")
                .build();

        var ivResponse = interviewService.createInterview(testApplication.getId(), ivReq, organizer.getEmail());
        assertThat(ivResponse).isNotNull();

        // Verify candidate received interview scheduled notification
        List<Notification> candidateNotifs = notificationRepository.findByUserId(
                participantUser.getId(), PageRequest.of(0, 50)).getContent();
        assertThat(candidateNotifs.stream().anyMatch(n -> n.getType() == NotificationType.INTERVIEW_CREATED)).isTrue();

        // Verify interview reminders scheduled
        List<CalendarReminder> ivReminders = calendarReminderRepository.findByInterviewIdAndStatusIn(
                ivResponse.getId(), List.of(CalendarReminderStatus.PENDING));
        assertThat(ivReminders).isNotEmpty();

        // Reschedule Interview
        LocalDateTime newTime = scheduledAt.plusDays(1);
        InterviewRescheduleRequest rescheduleReq = InterviewRescheduleRequest.builder()
                .scheduledAt(newTime)
                .durationMinutes(60)
                .build();

        interviewService.rescheduleInterview(ivResponse.getId(), rescheduleReq, organizer.getEmail());

        // Verify old reminders cancelled and new pending reminder exists
        List<CalendarReminder> pendingAfterReschedule = calendarReminderRepository.findByInterviewIdAndStatusIn(
                ivResponse.getId(), List.of(CalendarReminderStatus.PENDING));
        assertThat(pendingAfterReschedule).isNotEmpty();
        assertThat(pendingAfterReschedule.get(0).getRemindAt()).isBefore(newTime);
    }

    // =========================================================================
    // 3. BACKGROUND REMINDER PROCESSING & DELIVERY
    // =========================================================================

    @Test
    @DisplayName("Due reminder processor should claim, dispatch, and mark reminders as SENT")
    void testDueReminderProcessingWorkflow() {
        LocalDateTime eventStart = LocalDateTime.now().plusHours(1);

        CalendarEvent event = calendarEventRepository.save(CalendarEvent.builder()
                .calendar(organizerCalendar)
                .createdBy(organizer)
                .title("Immediate Impending Sync")
                .startTime(eventStart)
                .endTime(eventStart.plusMinutes(30))
                .status(CalendarEventStatus.CONFIRMED)
                .eventType(CalendarEventType.MEETING)
                .timezone("UTC")
                .build());

        // Create a reminder that is due right now (remindAt in the past)
        CalendarReminder dueReminder = calendarReminderRepository.save(CalendarReminder.builder()
                .event(event)
                .user(participantUser)
                .reminderMinutesBefore(15)
                .remindAt(LocalDateTime.now().minusMinutes(2))
                .status(CalendarReminderStatus.PENDING)
                .channel(CalendarReminderChannel.BOTH)
                .idempotencyKey("REM-TEST-DUE-" + System.currentTimeMillis())
                .build());

        // Run the scheduled reminder batch processor
        calendarReminderScheduler.processDueReminders();

        // Verify reminder transitioned to SENT
        CalendarReminder processed = calendarReminderRepository.findById(dueReminder.getId()).orElseThrow();
        assertThat(processed.getStatus()).isEqualTo(CalendarReminderStatus.SENT);
        assertThat(processed.getSentAt()).isNotNull();

        // Verify in-app reminder notification was recorded for participant
        List<Notification> participantNotifs = notificationRepository.findByUserId(
                participantUser.getId(), PageRequest.of(0, 50)).getContent();
        assertThat(participantNotifs.stream().anyMatch(n -> n.getType() == NotificationType.CALENDAR_EVENT_REMINDER)).isTrue();
    }

    @Test
    @DisplayName("Future reminders should NOT be processed prematurely")
    void testFutureRemindersNotProcessedPrematurely() {
        LocalDateTime futureEvent = LocalDateTime.now().plusDays(5);

        CalendarEvent event = calendarEventRepository.save(CalendarEvent.builder()
                .calendar(organizerCalendar)
                .createdBy(organizer)
                .title("Far Future Sync")
                .startTime(futureEvent)
                .endTime(futureEvent.plusHours(1))
                .status(CalendarEventStatus.CONFIRMED)
                .eventType(CalendarEventType.MEETING)
                .timezone("UTC")
                .build());

        CalendarReminder futureReminder = calendarReminderRepository.save(CalendarReminder.builder()
                .event(event)
                .user(participantUser)
                .reminderMinutesBefore(60)
                .remindAt(futureEvent.minusMinutes(60))
                .status(CalendarReminderStatus.PENDING)
                .channel(CalendarReminderChannel.BOTH)
                .idempotencyKey("REM-TEST-FUTURE-" + System.currentTimeMillis())
                .build());

        calendarReminderScheduler.processDueReminders();

        CalendarReminder untouched = calendarReminderRepository.findById(futureReminder.getId()).orElseThrow();
        assertThat(untouched.getStatus()).isEqualTo(CalendarReminderStatus.PENDING);
        assertThat(untouched.getSentAt()).isNull();
    }

    // =========================================================================
    // 4. PREFERENCES, REMINDER APIS & SECURITY
    // =========================================================================

    @Test
    @DisplayName("User should be able to get and update calendar notification preferences")
    void testNotificationPreferencesManagement() throws Exception {
        mockMvc.perform(get("/api/v1/calendar/preferences/notifications")
                        .header("Authorization", "Bearer " + participantToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.calendarEventNotificationsEnabled").value(true))
                .andExpect(jsonPath("$.data.calendarReminderNotificationsEnabled").value(true))
                .andExpect(jsonPath("$.data.calendarReminderLeadTimeMinutes").value(15));

        UpdateCalendarNotificationPreferenceRequest updateReq = UpdateCalendarNotificationPreferenceRequest.builder()
                .calendarReminderLeadTimeMinutes(30)
                .calendarReminderNotificationsEnabled(false)
                .build();

        mockMvc.perform(put("/api/v1/calendar/preferences/notifications")
                        .header("Authorization", "Bearer " + participantToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(updateReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.calendarReminderLeadTimeMinutes").value(30))
                .andExpect(jsonPath("$.data.calendarReminderNotificationsEnabled").value(false));

        NotificationPreference pref = notificationPreferenceRepository.findByUserId(participantUser.getId()).orElseThrow();
        assertThat(pref.getCalendarReminderLeadTimeMinutes()).isEqualTo(30);
        assertThat(pref.isCalendarReminderNotificationsEnabled()).isFalse();
    }

    @Test
    @DisplayName("User should be able to retrieve own reminders and cancel pending reminders")
    void testUserReminderRetrievalAndCancellation() throws Exception {
        LocalDateTime start = LocalDateTime.now().plusDays(2);

        CalendarEvent event = calendarEventRepository.save(CalendarEvent.builder()
                .calendar(organizerCalendar)
                .createdBy(organizer)
                .title("One-on-One Sync")
                .startTime(start)
                .endTime(start.plusMinutes(30))
                .status(CalendarEventStatus.CONFIRMED)
                .eventType(CalendarEventType.MEETING)
                .timezone("UTC")
                .build());

        CalendarReminder reminder = calendarReminderRepository.save(CalendarReminder.builder()
                .event(event)
                .user(participantUser)
                .reminderMinutesBefore(15)
                .remindAt(start.minusMinutes(15))
                .status(CalendarReminderStatus.PENDING)
                .channel(CalendarReminderChannel.BOTH)
                .idempotencyKey("REM-TEST-CANCEL-" + System.currentTimeMillis())
                .build());

        // Participant retrieves own reminders
        mockMvc.perform(get("/api/v1/calendar/reminders")
                        .header("Authorization", "Bearer " + participantToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.content").isArray());

        // Participant cancels own reminder
        mockMvc.perform(delete("/api/v1/calendar/reminders/" + reminder.getId())
                        .header("Authorization", "Bearer " + participantToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        CalendarReminder cancelled = calendarReminderRepository.findById(reminder.getId()).orElseThrow();
        assertThat(cancelled.getStatus()).isEqualTo(CalendarReminderStatus.CANCELLED);

        // Another user should not be able to cancel this reminder
        mockMvc.perform(delete("/api/v1/calendar/reminders/" + reminder.getId())
                        .header("Authorization", "Bearer " + otherToken))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("Unauthenticated requests should be rejected with 401")
    void testUnauthenticatedAccessRejected() throws Exception {
        mockMvc.perform(get("/api/v1/calendar/reminders"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/v1/calendar/preferences/notifications"))
                .andExpect(status().isUnauthorized());
    }
}
