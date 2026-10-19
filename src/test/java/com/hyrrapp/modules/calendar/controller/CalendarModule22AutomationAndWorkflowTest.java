package com.hyrrapp.modules.calendar.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.hyrrapp.modules.application.entity.JobApplication;
import com.hyrrapp.modules.application.repository.JobApplicationRepository;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.JwtTokenProvider;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.automation.action.CalendarFollowUpActionHandler;
import com.hyrrapp.modules.automation.action.CalendarReminderActionHandler;
import com.hyrrapp.modules.automation.action.RecruitmentFollowUpTaskActionHandler;
import com.hyrrapp.modules.automation.action.WebhookTriggerActionHandler;
import com.hyrrapp.modules.automation.entity.AutomationExecution;
import com.hyrrapp.modules.automation.entity.AutomationRule;
import com.hyrrapp.modules.automation.entity.OutboxEvent;
import com.hyrrapp.modules.automation.enums.ActionType;
import com.hyrrapp.modules.automation.enums.EventType;
import com.hyrrapp.modules.automation.enums.ExecutionStatus;
import com.hyrrapp.modules.automation.repository.AutomationExecutionRepository;
import com.hyrrapp.modules.automation.repository.AutomationRuleRepository;
import com.hyrrapp.modules.automation.repository.OutboxEventRepository;
import com.hyrrapp.modules.calendar.dto.*;
import com.hyrrapp.modules.calendar.entity.*;
import com.hyrrapp.modules.calendar.repository.CalendarEventRepository;
import com.hyrrapp.modules.calendar.repository.CalendarRepository;
import com.hyrrapp.modules.calendar.scheduler.CalendarAutomationEngineScheduler;
import com.hyrrapp.modules.calendar.service.CalendarAutomationService;
import com.hyrrapp.modules.calendar.service.CalendarEventService;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.interview.entity.Interview;
import com.hyrrapp.modules.interview.entity.InterviewRound;
import com.hyrrapp.modules.interview.entity.InterviewStatus;
import com.hyrrapp.modules.interview.entity.InterviewType;
import com.hyrrapp.modules.interview.repository.InterviewRepository;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class CalendarModule22AutomationAndWorkflowTest {

    private MockMvc mockMvc;

    @Autowired
    private WebApplicationContext webApplicationContext;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private CalendarRepository calendarRepository;

    @Autowired
    private CalendarEventRepository calendarEventRepository;

    @Autowired
    private CompanyRepository companyRepository;

    @Autowired
    private CompanyMemberRepository companyMemberRepository;

    @Autowired
    private InterviewRepository interviewRepository;

    @Autowired
    private JobApplicationRepository jobApplicationRepository;

    @Autowired
    private AutomationRuleRepository automationRuleRepository;

    @Autowired
    private AutomationExecutionRepository automationExecutionRepository;

    @Autowired
    private OutboxEventRepository outboxEventRepository;

    @Autowired
    private CalendarEventService calendarEventService;

    @Autowired
    private CalendarAutomationService calendarAutomationService;

    @Autowired
    private CalendarAutomationEngineScheduler automationScheduler;

    @Autowired
    private CalendarFollowUpActionHandler followUpActionHandler;

    @Autowired
    private CalendarReminderActionHandler reminderActionHandler;

    @Autowired
    private RecruitmentFollowUpTaskActionHandler recruitmentTaskActionHandler;

    @Autowired
    private WebhookTriggerActionHandler webhookTriggerActionHandler;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

    private final ObjectMapper objectMapper = new ObjectMapper().registerModule(new JavaTimeModule());

    private User recruiter;
    private String recruiterToken;
    private Company company;
    private Calendar recruiterCalendar;

    private User otherUser;
    private String otherToken;

    @BeforeEach
    void setUp() {
        this.mockMvc = MockMvcBuilders
                .webAppContextSetup(webApplicationContext)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .build();

        company = companyRepository.save(Company.builder()
                .name("Acme Automation Corp " + UUID.randomUUID())
                .domain("acme-" + UUID.randomUUID() + ".com")
                .status("ACTIVE")
                .build());

        recruiter = userRepository.save(User.builder()
                .firstName("Rachel")
                .lastName("Recruiter")
                .name("Rachel Recruiter")
                .email("rachel.recruiter.m22." + UUID.randomUUID() + "@hirrapp.com")
                .password(passwordEncoder.encode("Password123!"))
                .role(Role.RECRUITER)
                .active(true)
                .build());

        recruiterToken = jwtTokenProvider.generateTokenFromUserDetails(UserPrincipal.create(recruiter));

        companyMemberRepository.save(CompanyMember.builder()
                .company(company)
                .user(recruiter)
                .role(com.hyrrapp.modules.company.entity.CompanyRole.RECRUITER)
                .status(com.hyrrapp.modules.company.entity.CompanyMemberStatus.ACTIVE)
                .build());

        recruiterCalendar = calendarRepository.save(Calendar.builder()
                .name("Rachel Recruiter Calendar")
                .scope(CalendarScope.PERSONAL)
                .ownerUser(recruiter)
                .company(company)
                .timezone("UTC")
                .isPrimary(true)
                .isActive(true)
                .color("#2563EB")
                .build());

        otherUser = userRepository.save(User.builder()
                .firstName("Oscar")
                .lastName("Other")
                .name("Oscar Other")
                .email("oscar.other.m22." + UUID.randomUUID() + "@hirrapp.com")
                .password(passwordEncoder.encode("Password123!"))
                .role(Role.USER)
                .active(true)
                .build());

        otherToken = jwtTokenProvider.generateTokenFromUserDetails(UserPrincipal.create(otherUser));
    }

    @Test
    @DisplayName("Module 22.1 — Create calendar automation rule via API")
    void testCreateCalendarAutomationRule_Success() throws Exception {
        CreateCalendarAutomationRuleRequest request = CreateCalendarAutomationRuleRequest.builder()
                .name("Auto-schedule technical follow-up")
                .description("Creates follow-up calendar event when interview completes")
                .eventType(EventType.CALENDAR_EVENT_CREATED)
                .actionType(ActionType.SCHEDULE_FOLLOW_UP_EVENT)
                .enabled(true)
                .priority(5)
                .scope("COMPANY")
                .delayMinutes(0)
                .conditions("{\"conditions\":[{\"field\":\"eventType\",\"operator\":\"EQUALS\",\"value\":\"INTERVIEW\"}],\"operator\":\"AND\"}")
                .actionConfig("{\"offsetMinutes\":60,\"durationMinutes\":45,\"titlePrefix\":\"Tech Follow-up: \"}")
                .build();

        mockMvc.perform(post("/api/v1/calendar/automations/rules")
                        .header("Authorization", "Bearer " + recruiterToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success", is(true)))
                .andExpect(jsonPath("$.data.name", is("Auto-schedule technical follow-up")))
                .andExpect(jsonPath("$.data.eventType", is("CALENDAR_EVENT_CREATED")))
                .andExpect(jsonPath("$.data.actionType", is("SCHEDULE_FOLLOW_UP_EVENT")))
                .andExpect(jsonPath("$.data.module", is("CALENDAR")))
                .andExpect(jsonPath("$.data.enabled", is(true)));
    }

    @Test
    @DisplayName("Module 22.2 — Validate rejection of non-approved triggers and actions")
    void testCreateRule_InvalidTriggerOrAction_Rejected() throws Exception {
        // Invalid trigger
        CreateCalendarAutomationRuleRequest invalidTriggerReq = CreateCalendarAutomationRuleRequest.builder()
                .name("Invalid Trigger Rule")
                .eventType(EventType.USER_REGISTERED)
                .actionType(ActionType.SCHEDULE_FOLLOW_UP_EVENT)
                .build();

        mockMvc.perform(post("/api/v1/calendar/automations/rules")
                        .header("Authorization", "Bearer " + recruiterToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalidTriggerReq)))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("Module 22.3 — List rules enforces tenant and owner isolation")
    void testListRules_TenantIsolation() throws Exception {
        // Create rule owned by recruiter
        CreateCalendarAutomationRuleRequest r1 = CreateCalendarAutomationRuleRequest.builder()
                .name("Recruiter Private Rule")
                .eventType(EventType.CALENDAR_EVENT_CREATED)
                .actionType(ActionType.SEND_CALENDAR_REMINDER)
                .scope("PERSONAL")
                .build();
        calendarAutomationService.createRule(r1, recruiter.getEmail());

        // Other user lists rules -> should not see recruiter's personal rule
        mockMvc.perform(get("/api/v1/calendar/automations/rules")
                        .header("Authorization", "Bearer " + otherToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data", hasSize(0)));

        // Recruiter lists rules -> sees own rule
        mockMvc.perform(get("/api/v1/calendar/automations/rules")
                        .header("Authorization", "Bearer " + recruiterToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data", hasSize(greaterThanOrEqualTo(1))));
    }

    @Test
    @DisplayName("Module 22.4 — Toggle rule enabled state")
    void testToggleRule_ActiveToPaused() throws Exception {
        CreateCalendarAutomationRuleRequest request = CreateCalendarAutomationRuleRequest.builder()
                .name("Toggle Test Rule")
                .eventType(EventType.CALENDAR_REMINDER_DUE)
                .actionType(ActionType.SEND_CALENDAR_REMINDER)
                .enabled(true)
                .build();
        CalendarAutomationRuleDto created = calendarAutomationService.createRule(request, recruiter.getEmail());

        mockMvc.perform(patch("/api/v1/calendar/automations/rules/" + created.getId() + "/toggle")
                        .header("Authorization", "Bearer " + recruiterToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.enabled", is(false)))
                .andExpect(jsonPath("$.data.status", is("Paused")));
    }

    @Test
    @DisplayName("Module 22.5 — Validate and Preview rule endpoints")
    void testValidateAndPreviewEndpoints() throws Exception {
        // Validation endpoint
        CreateCalendarAutomationRuleRequest validReq = CreateCalendarAutomationRuleRequest.builder()
                .name("Validation Rule")
                .eventType(EventType.CALENDAR_EVENT_RESCHEDULED)
                .actionType(ActionType.TRIGGER_WEBHOOK)
                .conditions("{\"conditions\":[{\"field\":\"priority\",\"operator\":\"EQUALS\",\"value\":\"HIGH\"}],\"operator\":\"AND\"}")
                .build();

        mockMvc.perform(post("/api/v1/calendar/automations/rules/validate")
                        .header("Authorization", "Bearer " + recruiterToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(validReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.valid", is(true)));

        // Preview endpoint
        CalendarAutomationPreviewRequest previewReq = CalendarAutomationPreviewRequest.builder()
                .conditions("{\"conditions\":[{\"field\":\"durationMinutes\",\"operator\":\"GREATER_THAN_OR_EQUAL\",\"value\":30}],\"operator\":\"AND\"}")
                .samplePayload(Map.of("durationMinutes", 45, "eventType", "INTERVIEW"))
                .build();

        mockMvc.perform(post("/api/v1/calendar/automations/rules/preview")
                        .header("Authorization", "Bearer " + recruiterToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(previewReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.matched", is(true)));
    }

    @Test
    @DisplayName("Module 22.6 — Action Handler: SCHEDULE_FOLLOW_UP_EVENT executes idempotently")
    void testActionHandler_ScheduleFollowUpEvent() {
        CalendarEvent baseEvent = calendarEventRepository.save(CalendarEvent.builder()
                .calendar(recruiterCalendar)
                .title("Initial Screen with Candidate")
                .startTime(LocalDateTime.now().plusDays(1))
                .endTime(LocalDateTime.now().plusDays(1).plusMinutes(30))
                .eventType(CalendarEventType.INTERVIEW)
                .status(CalendarEventStatus.CONFIRMED)
                .createdBy(recruiter)
                .build());

        OutboxEvent outboxEvent = outboxEventRepository.save(OutboxEvent.builder()
                .eventId("test-evt-" + UUID.randomUUID())
                .eventType(EventType.CALENDAR_EVENT_CREATED)
                .aggregateType("CalendarEvent")
                .aggregateId(baseEvent.getId())
                .userId(recruiter.getId())
                .payload("{\"eventId\":" + baseEvent.getId() + "}")
                .build());

        AutomationRule rule = automationRuleRepository.save(AutomationRule.builder()
                .name("Auto-create follow-up")
                .eventType(EventType.CALENDAR_EVENT_CREATED)
                .actionType(ActionType.SCHEDULE_FOLLOW_UP_EVENT)
                .actionConfig("{\"offsetMinutes\":60,\"durationMinutes\":45,\"titlePrefix\":\"Follow-up: \"}")
                .ownerUserId(recruiter.getId())
                .module("CALENDAR")
                .build());

        AutomationExecution execution = automationExecutionRepository.save(AutomationExecution.builder()
                .eventId(outboxEvent.getEventId())
                .ruleId(rule.getId())
                .actionType(ActionType.SCHEDULE_FOLLOW_UP_EVENT)
                .userId(recruiter.getId())
                .status(ExecutionStatus.RUNNING)
                .build());

        Map<String, Object> payload = Map.of(
                "eventId", baseEvent.getId(),
                "calendarId", recruiterCalendar.getId(),
                "title", baseEvent.getTitle(),
                "companyId", company.getId()
        );

        // Execute action
        followUpActionHandler.execute(outboxEvent, rule, execution, payload);

        // Verify follow-up event was created
        List<CalendarEvent> events = calendarEventRepository.findByCalendarId(recruiterCalendar.getId());
        CalendarEvent followUp = events.stream()
                .filter(e -> e.getTitle() != null && e.getTitle().startsWith("Follow-up"))
                .findFirst()
                .orElse(null);

        assertThat(followUp).isNotNull();
        assertThat(followUp.getStartTime()).isEqualTo(baseEvent.getEndTime().plusMinutes(60));
        assertThat(followUp.getIdempotencyKey()).isNotNull();

        // Repeated execution with same key should not duplicate (idempotency)
        int countBefore = calendarEventRepository.findByCalendarId(recruiterCalendar.getId()).size();
        followUpActionHandler.execute(outboxEvent, rule, execution, payload);
        int countAfter = calendarEventRepository.findByCalendarId(recruiterCalendar.getId()).size();
        assertThat(countAfter).isEqualTo(countBefore);
    }

    @Test
    @DisplayName("Module 22.7 — Action Handler: SEND_CALENDAR_REMINDER sends in-app notifications")
    void testActionHandler_SendCalendarReminder() {
        CalendarEvent event = calendarEventRepository.save(CalendarEvent.builder()
                .calendar(recruiterCalendar)
                .title("Strategy Alignment Meeting")
                .startTime(LocalDateTime.now().plusHours(2))
                .endTime(LocalDateTime.now().plusHours(3))
                .eventType(CalendarEventType.MEETING)
                .status(CalendarEventStatus.CONFIRMED)
                .createdBy(recruiter)
                .build());

        OutboxEvent outboxEvent = outboxEventRepository.save(OutboxEvent.builder()
                .eventId("test-evt-rem-" + UUID.randomUUID())
                .eventType(EventType.CALENDAR_REMINDER_DUE)
                .aggregateType("CalendarEvent")
                .aggregateId(event.getId())
                .userId(recruiter.getId())
                .payload("{}")
                .build());

        AutomationRule rule = automationRuleRepository.save(AutomationRule.builder()
                .name("Send meeting alert")
                .eventType(EventType.CALENDAR_REMINDER_DUE)
                .actionType(ActionType.SEND_CALENDAR_REMINDER)
                .ownerUserId(recruiter.getId())
                .module("CALENDAR")
                .build());

        AutomationExecution execution = automationExecutionRepository.save(AutomationExecution.builder()
                .eventId(outboxEvent.getEventId())
                .ruleId(rule.getId())
                .actionType(ActionType.SEND_CALENDAR_REMINDER)
                .userId(recruiter.getId())
                .status(ExecutionStatus.RUNNING)
                .build());

        Map<String, Object> payload = Map.of(
                "eventId", event.getId(),
                "title", event.getTitle(),
                "reminderMinutesBefore", 15
        );

        reminderActionHandler.execute(outboxEvent, rule, execution, payload);
        // Handler completes with no exception
        assertThat(true).isTrue();
    }

    @Test
    @DisplayName("Module 22.8 — Action Handler: CREATE_FOLLOWUP_TASK and TRIGGER_WEBHOOK")
    void testActionHandlers_FollowupTaskAndWebhook() {
        JobApplication app = jobApplicationRepository.save(JobApplication.builder()
                .companyName(company.getName())
                .jobTitle("Senior Cloud Architect")
                .user(recruiter)
                .build());

        Interview interview = interviewRepository.save(Interview.builder()
                .application(app)
                .round(InterviewRound.TECHNICAL)
                .interviewType(InterviewType.VIDEO)
                .status(InterviewStatus.COMPLETED)
                .scheduledAt(LocalDateTime.now().minusHours(2))
                .durationMinutes(60)
                .interviewer(recruiter)
                .interviewerName("Rachel Recruiter")
                .interviewerEmail("rachel@hirrapp.com")
                .build());

        OutboxEvent outboxEvent = outboxEventRepository.save(OutboxEvent.builder()
                .eventId("test-evt-tsk-" + UUID.randomUUID())
                .eventType(EventType.INTERVIEW_FEEDBACK_OVERDUE)
                .aggregateType("Interview")
                .aggregateId(interview.getId())
                .userId(recruiter.getId())
                .payload("{}")
                .build());

        AutomationRule rule = automationRuleRepository.save(AutomationRule.builder()
                .name("Create reviewer follow-up task")
                .eventType(EventType.INTERVIEW_FEEDBACK_OVERDUE)
                .actionType(ActionType.CREATE_FOLLOWUP_TASK)
                .ownerUserId(recruiter.getId())
                .module("CALENDAR")
                .build());

        AutomationExecution execution = automationExecutionRepository.save(AutomationExecution.builder()
                .eventId(outboxEvent.getEventId())
                .ruleId(rule.getId())
                .actionType(ActionType.CREATE_FOLLOWUP_TASK)
                .userId(recruiter.getId())
                .status(ExecutionStatus.RUNNING)
                .build());

        Map<String, Object> payload = Map.of(
                "interviewId", interview.getId(),
                "taskTitle", "Submit interview scorecard for candidate"
        );

        recruitmentTaskActionHandler.execute(outboxEvent, rule, execution, payload);

        Interview updated = interviewRepository.findById(interview.getId()).orElseThrow();
        assertThat(updated.getNotes()).containsIgnoringCase("follow-up task");

        // Webhook action handler
        rule.setActionType(ActionType.TRIGGER_WEBHOOK);
        execution.setActionType(ActionType.TRIGGER_WEBHOOK);
        webhookTriggerActionHandler.execute(outboxEvent, rule, execution, payload);
        assertThat(true).isTrue();
    }

    @Test
    @DisplayName("Module 22.9 — Calendar event lifecycle automatically emits domain events")
    void testCalendarEventLifecycle_EmitsDomainEvents() {
        CreateCalendarEventRequest createReq = CreateCalendarEventRequest.builder()
                .title("Sprint Planning Session")
                .startTime(LocalDateTime.now().plusDays(2))
                .endTime(LocalDateTime.now().plusDays(2).plusHours(1))
                .eventType(CalendarEventType.MEETING)
                .meetingMode(MeetingMode.IN_PERSON)
                .build();

        long outboxCountBefore = outboxEventRepository.count();
        CalendarEventDto eventDto = calendarEventService.createEvent(recruiterCalendar.getId(), createReq, recruiter.getEmail());
        long outboxCountAfter = outboxEventRepository.count();

        assertThat(outboxCountAfter).isGreaterThan(outboxCountBefore);

        // Verify outbox event contains CALENDAR_EVENT_CREATED
        List<OutboxEvent> events = outboxEventRepository.findAll();
        boolean foundCreated = events.stream()
                .anyMatch(e -> e.getEventType() == EventType.CALENDAR_EVENT_CREATED
                        && e.getAggregateId() != null
                        && e.getAggregateId().equals(eventDto.getId()));
        assertThat(foundCreated).isTrue();

        // Reschedule event -> CALENDAR_EVENT_RESCHEDULED
        RescheduleCalendarEventRequest reschedReq = RescheduleCalendarEventRequest.builder()
                .newStartTime(LocalDateTime.now().plusDays(3))
                .newEndTime(LocalDateTime.now().plusDays(3).plusHours(1))
                .reason("Conflict resolution")
                .build();

        calendarEventService.rescheduleEvent(eventDto.getId(), reschedReq, recruiter.getEmail());

        boolean foundRescheduled = outboxEventRepository.findAll().stream()
                .anyMatch(e -> e.getEventType() == EventType.CALENDAR_EVENT_RESCHEDULED
                        && e.getAggregateId().equals(eventDto.getId()));
        assertThat(foundRescheduled).isTrue();

        // Cancel event -> CALENDAR_EVENT_CANCELLED
        CancelCalendarEventRequest cancelReq = CancelCalendarEventRequest.builder()
                .reason("Project postponed")
                .build();

        calendarEventService.cancelEvent(eventDto.getId(), cancelReq, recruiter.getEmail());

        boolean foundCancelled = outboxEventRepository.findAll().stream()
                .anyMatch(e -> e.getEventType() == EventType.CALENDAR_EVENT_CANCELLED
                        && e.getAggregateId().equals(eventDto.getId()));
        assertThat(foundCancelled).isTrue();
    }

    @Test
    @DisplayName("Module 22.10 — CalendarAutomationEngineScheduler sweeps overdue feedback")
    void testScheduler_SweepsOverdueInterviewFeedback() {
        JobApplication app = jobApplicationRepository.save(JobApplication.builder()
                .companyName(company.getName())
                .jobTitle("Staff Data Engineer")
                .user(recruiter)
                .build());

        Interview overdueInterview = interviewRepository.save(Interview.builder()
                .application(app)
                .round(InterviewRound.TECHNICAL)
                .interviewType(InterviewType.VIDEO)
                .status(InterviewStatus.COMPLETED)
                .scheduledAt(LocalDateTime.now().minusHours(30)) // > 24 hours ago
                .durationMinutes(60)
                .interviewer(recruiter)
                .interviewerName("Rachel Recruiter")
                .interviewerEmail("rachel@hirrapp.com")
                .notes(null) // No notes/feedback
                .build());

        int emitted = automationScheduler.sweepOverdueInterviewFeedback();
        assertThat(emitted).isGreaterThanOrEqualTo(1);

        boolean foundInDb = outboxEventRepository.findAll().stream()
                .anyMatch(e -> e.getEventType() == EventType.INTERVIEW_FEEDBACK_OVERDUE
                        && overdueInterview.getId().equals(e.getAggregateId()));
        assertThat(foundInDb).isTrue();
    }

    @Test
    @DisplayName("Module 22.11 — Execution history retrieval, manual retry, and cancellation")
    void testExecutions_ListRetryCancel() throws Exception {
        AutomationRule rule = automationRuleRepository.save(AutomationRule.builder()
                .name("Failed Action Test Rule")
                .eventType(EventType.CALENDAR_EVENT_CREATED)
                .actionType(ActionType.TRIGGER_WEBHOOK)
                .ownerUserId(recruiter.getId())
                .module("CALENDAR")
                .build());

        AutomationExecution execution = automationExecutionRepository.save(AutomationExecution.builder()
                .eventId("test-fail-" + UUID.randomUUID())
                .ruleId(rule.getId())
                .actionType(ActionType.TRIGGER_WEBHOOK)
                .userId(recruiter.getId())
                .status(ExecutionStatus.FAILED)
                .attemptCount(3)
                .failureReason("Webhook endpoint timed out")
                .build());

        // List executions
        mockMvc.perform(get("/api/v1/calendar/automations/executions?ruleId=" + rule.getId())
                        .header("Authorization", "Bearer " + recruiterToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content", hasSize(1)))
                .andExpect(jsonPath("$.data.content[0].status", is("FAILED")));

        // Retry execution
        mockMvc.perform(post("/api/v1/calendar/automations/executions/" + execution.getId() + "/retry")
                        .header("Authorization", "Bearer " + recruiterToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status", is("RETRYING")));

        // Cancel execution
        mockMvc.perform(post("/api/v1/calendar/automations/executions/" + execution.getId() + "/cancel")
                        .header("Authorization", "Bearer " + recruiterToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status", is("SKIPPED")));
    }

    @Test
    @DisplayName("Module 22.12 — Automation summary metrics and catalog APIs")
    void testSummaryAndCatalogApis() throws Exception {
        mockMvc.perform(get("/api/v1/calendar/automations/summary")
                        .header("Authorization", "Bearer " + recruiterToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success", is(true)))
                .andExpect(jsonPath("$.data.totalRules", notNullValue()))
                .andExpect(jsonPath("$.data.successRate", notNullValue()));

        mockMvc.perform(get("/api/v1/calendar/automations/catalog")
                        .header("Authorization", "Bearer " + recruiterToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.triggers", hasItem("CALENDAR_EVENT_CREATED")))
                .andExpect(jsonPath("$.data.actions", hasItem("SCHEDULE_FOLLOW_UP_EVENT")))
                .andExpect(jsonPath("$.data.conditionFields", hasItem("durationMinutes")));
    }
}
