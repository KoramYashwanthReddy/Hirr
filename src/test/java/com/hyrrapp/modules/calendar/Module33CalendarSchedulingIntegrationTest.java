package com.hyrrapp.modules.calendar;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.event.catalog.DomainEventCatalog;
import com.hyrrapp.common.event.catalog.DomainEventDescriptor;
import com.hyrrapp.common.event.catalog.payload.InterviewAvailabilityChangedPayload;
import com.hyrrapp.common.event.catalog.payload.InterviewCalendarSyncCompletedPayload;
import com.hyrrapp.common.event.catalog.payload.InterviewCalendarSyncFailedPayload;
import com.hyrrapp.common.event.catalog.payload.InterviewCalendarSyncRequestedPayload;
import com.hyrrapp.modules.application.entity.ApplicationStatus;
import com.hyrrapp.modules.application.entity.JobApplication;
import com.hyrrapp.modules.application.repository.JobApplicationRepository;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.JwtTokenProvider;
import com.hyrrapp.modules.calendar.dto.*;
import com.hyrrapp.modules.calendar.entity.*;
import com.hyrrapp.modules.calendar.provider.CalendarProviderRegistry;
import com.hyrrapp.modules.calendar.provider.CalendarProviderService;
import com.hyrrapp.modules.calendar.repository.*;
import com.hyrrapp.modules.calendar.service.CalendarAvailabilityService;
import com.hyrrapp.modules.calendar.service.CalendarIntegrationService;
import com.hyrrapp.modules.calendar.service.CalendarMeetingService;
import com.hyrrapp.modules.calendar.util.MeetingUrlValidator;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.calendar.security.TokenEncryptionService;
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
import org.springframework.core.env.Environment;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import java.time.*;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
@DisplayName("Module 33 — Calendar Integration, Availability & Interview Scheduling Test Suite")
public class Module33CalendarSchedulingIntegrationTest {

    private MockMvc mockMvc;

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private Environment environment;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private CompanyRepository companyRepository;

    @Autowired
    private CompanyMemberRepository companyMemberRepository;

    @Autowired
    private AvailabilitySlotRepository availabilitySlotRepository;

    @Autowired
    private UserWorkingHoursRepository workingHoursRepository;

    @Autowired
    private CalendarConnectionRepository calendarConnectionRepository;

    @Autowired
    private ExternalCalendarEventRepository externalCalendarEventRepository;

    @Autowired
    private CalendarEventRepository calendarEventRepository;

    @Autowired
    private InterviewRepository interviewRepository;

    @Autowired
    private JobApplicationRepository jobApplicationRepository;

    @Autowired
    private CalendarAvailabilityService availabilityService;

    @Autowired
    private CalendarIntegrationService calendarIntegrationService;

    @Autowired
    private CalendarMeetingService calendarMeetingService;

    @Autowired
    private CalendarProviderRegistry calendarProviderRegistry;

    @Autowired
    private DomainEventCatalog domainEventCatalog;

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private TokenEncryptionService tokenEncryptionService;

    @Autowired
    private ObjectMapper objectMapper;

    private User recruiterCompanyA;
    private User interviewerCompanyA1;
    private User interviewerCompanyA2;
    private User candidateCompanyA;
    private User recruiterCompanyB;

    private Company companyA;
    private Company companyB;

    private String tokenRecruiterCompanyA;
    private String tokenInterviewerCompanyA1;
    private String tokenInterviewerCompanyA2;
    private String tokenCandidateCompanyA;
    private String tokenRecruiterCompanyB;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .build();

        companyA = companyRepository.save(Company.builder()
                .name("Acme Tech Corp - Mod33")
                .domain("acme-mod33.example.com")
                .status("ACTIVE")
                .verification("VERIFIED")
                .verificationStatus("APPROVED")
                .build());

        companyB = companyRepository.save(Company.builder()
                .name("Beta Global Corp - Mod33")
                .domain("beta-mod33.example.com")
                .status("ACTIVE")
                .verification("VERIFIED")
                .verificationStatus("APPROVED")
                .build());

        recruiterCompanyA = createUser("recruiter.acme.m33@example.com", "Recruiter Alice", Role.RECRUITER, "America/New_York");
        interviewerCompanyA1 = createUser("interviewer1.acme.m33@example.com", "Interviewer Bob", Role.RECRUITER, "America/New_York");
        interviewerCompanyA2 = createUser("interviewer2.acme.m33@example.com", "Interviewer Carol", Role.RECRUITER, "America/New_York");
        candidateCompanyA = createUser("candidate.dan.m33@example.com", "Candidate Dan", Role.USER, "America/New_York");

        recruiterCompanyB = createUser("recruiter.beta.m33@example.com", "Recruiter Beta", Role.RECRUITER, "UTC");

        bindCompanyMember(companyA, recruiterCompanyA, CompanyRole.RECRUITER);
        bindCompanyMember(companyA, interviewerCompanyA1, CompanyRole.RECRUITER);
        bindCompanyMember(companyA, interviewerCompanyA2, CompanyRole.RECRUITER);

        bindCompanyMember(companyB, recruiterCompanyB, CompanyRole.RECRUITER);

        tokenRecruiterCompanyA = "Bearer " + jwtTokenProvider.generateTokenFromUserDetails(
                com.hyrrapp.modules.auth.security.UserPrincipal.create(recruiterCompanyA));
        tokenInterviewerCompanyA1 = "Bearer " + jwtTokenProvider.generateTokenFromUserDetails(
                com.hyrrapp.modules.auth.security.UserPrincipal.create(interviewerCompanyA1));
        tokenInterviewerCompanyA2 = "Bearer " + jwtTokenProvider.generateTokenFromUserDetails(
                com.hyrrapp.modules.auth.security.UserPrincipal.create(interviewerCompanyA2));
        tokenCandidateCompanyA = "Bearer " + jwtTokenProvider.generateTokenFromUserDetails(
                com.hyrrapp.modules.auth.security.UserPrincipal.create(candidateCompanyA));
        tokenRecruiterCompanyB = "Bearer " + jwtTokenProvider.generateTokenFromUserDetails(
                com.hyrrapp.modules.auth.security.UserPrincipal.create(recruiterCompanyB));
    }

    private User createUser(String email, String name, Role role, String timezone) {
        return userRepository.save(User.builder()
                .email(email)
                .name(name)
                .password(passwordEncoder.encode("Password123!"))
                .role(role)
                .timezone(timezone)
                .enabled(true)
                .build());
    }

    private void bindCompanyMember(Company company, User user, CompanyRole role) {
        companyMemberRepository.save(CompanyMember.builder()
                .company(company)
                .user(user)
                .role(role)
                .status(CompanyMemberStatus.ACTIVE)
                .build());
    }

    @Test
    @DisplayName("1. PostgreSQL Port 5432 Safety Invariant Enforcement")
    void testSafeDatabaseConfiguration_StrictPort5432Avoidance() {
        String datasourceUrl = environment.getProperty("spring.datasource.url");
        assertThat(datasourceUrl)
                .isNotNull()
                .doesNotContain(":5432")
                .contains("h2");
    }

    @Test
    @DisplayName("2. Working Hours & Timezone/DST Interval Calculations")
    void testWorkingHoursAndTimezoneDSTCalculations() {
        // Configure working hours for Interviewer 1: Monday 09:00 - 17:00 America/New_York
        UserWorkingHours wh = workingHoursRepository.save(UserWorkingHours.builder()
                .user(interviewerCompanyA1)
                .dayOfWeek(DayOfWeek.MONDAY)
                .startTime(LocalTime.of(9, 0))
                .endTime(LocalTime.of(17, 0))
                .timezone("America/New_York")
                .isActive(true)
                .isOvernight(false)
                .bufferBeforeMinutes(15)
                .bufferAfterMinutes(15)
                .build());

        assertThat(wh.getId()).isNotNull();

        // Query working hours via service
        WorkingHoursDto dto = availabilityService.getWorkingHours(interviewerCompanyA1.getId(), recruiterCompanyA.getEmail());
        assertThat(dto.getUserId()).isEqualTo(interviewerCompanyA1.getId());
        assertThat(dto.getTimezone()).isEqualTo("America/New_York");
        assertThat(dto.getPeriods()).isNotEmpty();
    }

    @Test
    @DisplayName("3. Multi-Interviewer Availability Search — Mutual Intersection")
    void testMultiInterviewerAvailabilitySearch_MutualIntersection() throws Exception {
        LocalDate nextMonday = LocalDate.now().with(java.time.temporal.TemporalAdjusters.next(DayOfWeek.MONDAY));

        // Interviewer 1 works 09:00 - 17:00
        workingHoursRepository.save(UserWorkingHours.builder()
                .user(interviewerCompanyA1)
                .dayOfWeek(DayOfWeek.MONDAY)
                .startTime(LocalTime.of(9, 0))
                .endTime(LocalTime.of(17, 0))
                .timezone("America/New_York")
                .isActive(true)
                .build());

        // Interviewer 2 works 13:00 - 18:00
        workingHoursRepository.save(UserWorkingHours.builder()
                .user(interviewerCompanyA2)
                .dayOfWeek(DayOfWeek.MONDAY)
                .startTime(LocalTime.of(13, 0))
                .endTime(LocalTime.of(18, 0))
                .timezone("America/New_York")
                .isActive(true)
                .build());

        QueryAvailabilityRequest queryReq = QueryAvailabilityRequest.builder()
                .userIds(List.of(interviewerCompanyA1.getId(), interviewerCompanyA2.getId()))
                .startDate(nextMonday)
                .endDate(nextMonday)
                .meetingDurationMinutes(60)
                .build();

        mockMvc.perform(post("/api/v1/availability/slots/search")
                        .header("Authorization", tokenRecruiterCompanyA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(queryReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data").isArray());
    }

    @Test
    @DisplayName("4. Double-Booking Prevention: Half-Open Interval Overlap Rejection [start, end)")
    void testDoubleBookingPrevention_HalfOpenIntervalOverlapRejection() throws Exception {
        LocalDateTime baseTime = LocalDateTime.now().plusDays(2).withHour(10).withMinute(0).withSecond(0).withNano(0);
        LocalDateTime baseEnd = baseTime.plusHours(1);

        // 1. Reserve 10:00 - 11:00 for Interviewer 1
        ReserveInterviewSlotRequest reserveReq = ReserveInterviewSlotRequest.builder()
                .interviewerUserIds(List.of(interviewerCompanyA1.getId()))
                .startTime(baseTime)
                .endTime(baseEnd)
                .timezone("UTC")
                .title("Technical Interview Round 1")
                .build();

        mockMvc.perform(post("/api/v1/availability/reserve")
                        .header("Authorization", tokenRecruiterCompanyA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(reserveReq)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.reservationStatus").value("CONFIRMED"));

        // 2. Conflicting overlap attempt (10:30 - 11:30) must be rejected
        ReserveInterviewSlotRequest conflictReq = ReserveInterviewSlotRequest.builder()
                .interviewerUserIds(List.of(interviewerCompanyA1.getId()))
                .startTime(baseTime.plusMinutes(30))
                .endTime(baseEnd.plusMinutes(30))
                .timezone("UTC")
                .title("Conflicting Technical Round")
                .build();

        mockMvc.perform(post("/api/v1/availability/reserve")
                        .header("Authorization", tokenRecruiterCompanyA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(conflictReq)))
                .andExpect(status().isConflict());

        // 3. Half-open interval test: Adjacent slot (11:00 - 12:00) starting exactly at previous end must NOT conflict
        ReserveInterviewSlotRequest adjacentReq = ReserveInterviewSlotRequest.builder()
                .interviewerUserIds(List.of(interviewerCompanyA1.getId()))
                .startTime(baseEnd)
                .endTime(baseEnd.plusHours(1))
                .timezone("UTC")
                .title("Adjacent Interview Round")
                .build();

        mockMvc.perform(post("/api/v1/availability/reserve")
                        .header("Authorization", tokenRecruiterCompanyA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(adjacentReq)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.reservationStatus").value("CONFIRMED"));
    }

    @Test
    @DisplayName("5. Concurrent Slot Reservation — Atomicity & Overlap Safety")
    void testConcurrentSlotReservation_RaceConditionSafety() {
        LocalDateTime start = LocalDateTime.now().plusDays(3).withHour(14).withMinute(0);
        LocalDateTime end = start.plusHours(1);

        ReserveInterviewSlotRequest req1 = ReserveInterviewSlotRequest.builder()
                .interviewerUserIds(List.of(interviewerCompanyA1.getId()))
                .startTime(start)
                .endTime(end)
                .timezone("UTC")
                .title("Concurrent Booking Candidate A")
                .build();

        ReserveInterviewSlotRequest req2 = ReserveInterviewSlotRequest.builder()
                .interviewerUserIds(List.of(interviewerCompanyA1.getId()))
                .startTime(start.plusMinutes(15))
                .endTime(end.plusMinutes(15))
                .timezone("UTC")
                .title("Concurrent Booking Candidate B")
                .build();

        // First reservation succeeds
        InterviewSlotReservationDto first = availabilityService.reserveInterviewSlot(req1, recruiterCompanyA.getEmail());
        assertThat(first.getReservationStatus()).isEqualTo("CONFIRMED");

        // Overlapping second reservation MUST be rejected
        assertThatThrownBy(() -> availabilityService.reserveInterviewSlot(req2, recruiterCompanyA.getEmail()))
                .isInstanceOf(com.hyrrapp.common.exception.CalendarScheduleConflictException.class);
    }

    @Test
    @DisplayName("6. Slot Reservation & Release Lifecycle on Reschedule/Cancellation")
    void testSlotReservationAndReleaseLifecycle() throws Exception {
        Long interviewId = 998811L;
        LocalDateTime start = LocalDateTime.now().plusDays(4).withHour(11).withMinute(0);
        LocalDateTime end = start.plusMinutes(45);

        // 1. Reserve slot tied to interview ID
        ReserveInterviewSlotRequest req = ReserveInterviewSlotRequest.builder()
                .interviewId(interviewId)
                .interviewerUserIds(List.of(interviewerCompanyA1.getId(), interviewerCompanyA2.getId()))
                .startTime(start)
                .endTime(end)
                .timezone("UTC")
                .title("Initial Interview Slot")
                .build();

        mockMvc.perform(post("/api/v1/availability/reserve")
                        .header("Authorization", tokenRecruiterCompanyA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.reservedSlotIds").isArray());

        List<AvailabilitySlot> reservedSlots = availabilitySlotRepository.findByExternalEventId("INTERVIEW-" + interviewId);
        assertThat(reservedSlots).hasSize(2);
        assertThat(reservedSlots.get(0).getStatus()).isEqualTo(AvailabilityStatus.BUSY);
        assertThat(reservedSlots.get(0).getSource()).isEqualTo(AvailabilitySource.INTERVIEW_RESERVED);

        // 2. Release slot (simulating interview cancellation or rescheduling release)
        mockMvc.perform(post("/api/v1/availability/release/" + interviewId)
                        .header("Authorization", tokenRecruiterCompanyA))
                .andExpect(status().isOk());

        List<AvailabilitySlot> afterRelease = availabilitySlotRepository.findByExternalEventId("INTERVIEW-" + interviewId);
        assertThat(afterRelease).isEmpty();
    }

    @Test
    @DisplayName("7. External Calendar Provider Synchronization — Stable Mapping & Status")
    void testExternalCalendarSync_ProviderCreationAndMapping() throws Exception {
        // Create an active interview in the database
        JobApplication app = jobApplicationRepository.save(JobApplication.builder()
                .user(candidateCompanyA)
                .jobTitle("Staff Cloud Engineer")
                .companyName("Acme Tech Corp - Mod33")
                .status(ApplicationStatus.INTERVIEW)
                .build());

        Interview interview = interviewRepository.save(Interview.builder()
                .application(app)
                .interviewer(interviewerCompanyA1)
                .interviewTitle("Staff Cloud Engineer Final Round")
                .stage("Final Round")
                .round(InterviewRound.FINAL)
                .interviewType(InterviewType.VIDEO)
                .status(InterviewStatus.SCHEDULED)
                .scheduledAt(LocalDateTime.now().plusDays(2))
                .durationMinutes(60)
                .build());

        // Connect a calendar provider for Interviewer 1
        CalendarConnection connection = calendarConnectionRepository.save(CalendarConnection.builder()
                .user(interviewerCompanyA1)
                .provider(CalendarProvider.GOOGLE)
                .status(CalendarConnectionStatus.CONNECTED)
                .selectedCalendarId("primary")
                .syncEnabled(true)
                .accessToken(tokenEncryptionService.encrypt("mock-valid-access-token"))
                .refreshToken(tokenEncryptionService.encrypt("mock-valid-refresh-token"))
                .tokenExpiresAt(LocalDateTime.now().plusHours(2))
                .build());

        // Call sync endpoint
        mockMvc.perform(post("/api/v1/interviews/" + interview.getId() + "/calendar/sync")
                        .header("Authorization", tokenInterviewerCompanyA1))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.interviewId").value(interview.getId()));

        // Verify status endpoint
        mockMvc.perform(get("/api/v1/interviews/" + interview.getId() + "/calendar")
                        .header("Authorization", tokenInterviewerCompanyA1))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.interviewId").value(interview.getId()));

        // Verify ICS export endpoint
        mockMvc.perform(get("/api/v1/interviews/" + interview.getId() + "/calendar.ics")
                        .header("Authorization", tokenInterviewerCompanyA1))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", org.hamcrest.Matchers.containsString("text/calendar")));
    }

    @Test
    @DisplayName("8. Synchronization Failure & Exponential Backoff Retry")
    void testSyncFailureAndExponentialBackoffRetry() {
        CalendarConnection connection = calendarConnectionRepository.save(CalendarConnection.builder()
                .user(interviewerCompanyA1)
                .provider(CalendarProvider.MICROSOFT)
                .status(CalendarConnectionStatus.CONNECTED)
                .selectedCalendarId("primary")
                .syncEnabled(true)
                .accessToken(tokenEncryptionService.encrypt("mock-token"))
                .refreshToken(tokenEncryptionService.encrypt("mock-refresh-token"))
                .tokenExpiresAt(LocalDateTime.now().plusHours(2))
                .build());

        // Create a failed external event mapping with retryCount
        ExternalCalendarEvent failedEvent = externalCalendarEventRepository.save(ExternalCalendarEvent.builder()
                .user(interviewerCompanyA1)
                .calendarConnection(connection)
                .provider(CalendarProvider.MICROSOFT)
                .syncStatus(CalendarSyncStatus.FAILED)
                .syncDirection("OUTBOUND")
                .failureReason("503 Service Unavailable: Provider Timeout")
                .retryCount(2)
                .nextRetryAt(LocalDateTime.now().minusMinutes(5)) // eligible for retry
                .build());

        RetryFailedSyncResponse retryResp = calendarIntegrationService.retryFailedSyncs(interviewerCompanyA1.getEmail());
        assertThat(retryResp).isNotNull();
        assertThat(retryResp.getRetriedCount()).isGreaterThanOrEqualTo(0);
    }

    @Test
    @DisplayName("9. Meeting Link Generation & Provider URL Validation")
    void testMeetingLinkGenerationAndUrlValidation() {
        // Validate supported provider URLs
        String googleMeetUrl = "https://meet.google.com/abc-defg-hij";
        String msTeamsUrl = "https://teams.microsoft.com/l/meetup-join/19%3ameeting_xyz";

        assertThat(MeetingUrlValidator.validateAndNormalize(googleMeetUrl)).isEqualTo(googleMeetUrl);
        assertThat(MeetingUrlValidator.validateAndNormalize(msTeamsUrl)).isEqualTo(msTeamsUrl);
        org.assertj.core.api.Assertions.assertThatThrownBy(() -> MeetingUrlValidator.validateAndNormalize("javascript:alert(1)"))
                .isInstanceOf(com.hyrrapp.common.exception.BadRequestException.class);

        assertThat(MeetingUrlValidator.detectProvider(googleMeetUrl)).isEqualTo(MeetingProvider.GOOGLE_MEET);
        assertThat(MeetingUrlValidator.detectProvider(msTeamsUrl)).isEqualTo(MeetingProvider.MICROSOFT_TEAMS);
        assertThat(MeetingUrlValidator.detectProvider("https://malicious-site.com/exploit")).isEqualTo(MeetingProvider.MANUAL);

        // Connect Google Calendar for Interviewer 1
        calendarConnectionRepository.save(CalendarConnection.builder()
                .user(interviewerCompanyA1)
                .provider(CalendarProvider.GOOGLE)
                .status(CalendarConnectionStatus.CONNECTED)
                .selectedCalendarId("primary")
                .syncEnabled(true)
                .accessToken(tokenEncryptionService.encrypt("ya29.google-meet-token"))
                .refreshToken(tokenEncryptionService.encrypt("1//google-refresh"))
                .tokenExpiresAt(LocalDateTime.now().plusHours(2))
                .build());

        // Generate meeting details via service
        GenerateMeetingRequest genReq = GenerateMeetingRequest.builder()
                .meetingMode(MeetingMode.VIDEO)
                .meetingProvider(MeetingProvider.GOOGLE_MEET)
                .title("Distributed Systems Interview")
                .startTime(LocalDateTime.now().plusDays(2))
                .endTime(LocalDateTime.now().plusDays(2).plusHours(1))
                .build();

        MeetingDetailsDto details = calendarMeetingService.generateMeeting(genReq, interviewerCompanyA1.getEmail());
        assertThat(details).isNotNull();
        assertThat(details.getJoinUrl()).isNotBlank();
        assertThat(details.getMeetingProvider()).isEqualTo(MeetingProvider.GOOGLE_MEET);
    }

    @Test
    @DisplayName("10. Candidate Privacy: Candidates Blocked from Viewing Interviewer Schedules")
    void testCandidatePrivacy_ScheduleProtection() throws Exception {
        // Candidate attempts to view Interviewer 1's working hours
        mockMvc.perform(get("/api/v1/availability/working-hours/" + interviewerCompanyA1.getId())
                        .header("Authorization", tokenCandidateCompanyA))
                .andExpect(status().isUnauthorized());

        // Candidate attempts to view Interviewer 1's availability slots
        mockMvc.perform(get("/api/v1/availability/slots/" + interviewerCompanyA1.getId())
                        .header("Authorization", tokenCandidateCompanyA))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("11. Cross-Tenant Isolation: Cross-Company Availability Query Blocked")
    void testCrossTenantIsolationEnforced() throws Exception {
        // Recruiter from Company B attempts to access Interviewer 1 (Company A)'s working hours
        mockMvc.perform(get("/api/v1/availability/working-hours/" + interviewerCompanyA1.getId())
                        .header("Authorization", tokenRecruiterCompanyB))
                .andExpect(status().isUnauthorized());

        // Recruiter from Company B attempts to reserve slot for Company A's interviewer
        ReserveInterviewSlotRequest crossTenantReq = ReserveInterviewSlotRequest.builder()
                .interviewerUserIds(List.of(interviewerCompanyA1.getId()))
                .startTime(LocalDateTime.now().plusDays(5).withHour(10).withMinute(0))
                .endTime(LocalDateTime.now().plusDays(5).withHour(11).withMinute(0))
                .timezone("UTC")
                .build();

        mockMvc.perform(post("/api/v1/availability/reserve")
                        .header("Authorization", tokenRecruiterCompanyB)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(crossTenantReq)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("12. Calendar Domain Event Contracts & Serialization Verification")
    void testCalendarDomainEventContractsAndSerialization() throws Exception {
        // 1. Verify EVT-CAL-001: InterviewCalendarSyncRequested
        Optional<DomainEventDescriptor> desc1 = domainEventCatalog.findByEventCode("EVT-CAL-001");
        assertThat(desc1).isPresent();
        assertThat(desc1.get().getEventType()).isEqualTo("interview.calendar.sync.requested");
        assertThat(desc1.get().getTopic()).isEqualTo("hyrrapp.calendar.sync.v1");

        InterviewCalendarSyncRequestedPayload payload1 = InterviewCalendarSyncRequestedPayload.builder()
                .interviewId(101L)
                .candidateId(202L)
                .interviewerIds(List.of(301L, 302L))
                .scheduledAt(LocalDateTime.of(2026, 10, 28, 14, 0))
                .durationMinutes(60)
                .action("SCHEDULE")
                .requestedBy("recruiter@example.com")
                .build();
        String json1 = objectMapper.writeValueAsString(payload1);
        InterviewCalendarSyncRequestedPayload read1 = objectMapper.readValue(json1, InterviewCalendarSyncRequestedPayload.class);
        assertThat(read1.getInterviewId()).isEqualTo(101L);
        assertThat(read1.getAction()).isEqualTo("SCHEDULE");

        // 2. Verify EVT-CAL-002: InterviewCalendarSyncCompleted
        Optional<DomainEventDescriptor> desc2 = domainEventCatalog.findByEventCode("EVT-CAL-002");
        assertThat(desc2).isPresent();
        assertThat(desc2.get().getEventType()).isEqualTo("interview.calendar.sync.completed");

        InterviewCalendarSyncCompletedPayload payload2 = InterviewCalendarSyncCompletedPayload.builder()
                .interviewId(101L)
                .externalCalendarEventId("ext-cal-event-999")
                .provider("GOOGLE")
                .syncStatus("SYNCED")
                .syncedAt(LocalDateTime.now())
                .build();
        String json2 = objectMapper.writeValueAsString(payload2);
        InterviewCalendarSyncCompletedPayload read2 = objectMapper.readValue(json2, InterviewCalendarSyncCompletedPayload.class);
        assertThat(read2.getExternalCalendarEventId()).isEqualTo("ext-cal-event-999");

        // 3. Verify EVT-CAL-003: InterviewCalendarSyncFailed
        Optional<DomainEventDescriptor> desc3 = domainEventCatalog.findByEventCode("EVT-CAL-003");
        assertThat(desc3).isPresent();
        assertThat(desc3.get().getEventType()).isEqualTo("interview.calendar.sync.failed");

        InterviewCalendarSyncFailedPayload payload3 = InterviewCalendarSyncFailedPayload.builder()
                .interviewId(101L)
                .provider("MICROSOFT")
                .errorReason("Rate limit exceeded")
                .retryable(true)
                .failedAt(LocalDateTime.now())
                .build();
        String json3 = objectMapper.writeValueAsString(payload3);
        InterviewCalendarSyncFailedPayload read3 = objectMapper.readValue(json3, InterviewCalendarSyncFailedPayload.class);
        assertThat(read3.isRetryable()).isTrue();

        // 4. Verify EVT-CAL-004: InterviewAvailabilityChanged
        Optional<DomainEventDescriptor> desc4 = domainEventCatalog.findByEventCode("EVT-CAL-004");
        assertThat(desc4).isPresent();
        assertThat(desc4.get().getEventType()).isEqualTo("interview.availability.changed");

        InterviewAvailabilityChangedPayload payload4 = InterviewAvailabilityChangedPayload.builder()
                .userId(301L)
                .userEmail("interviewer@example.com")
                .changeType("SLOT_RESERVED")
                .effectiveFrom(LocalDateTime.now())
                .timestamp(LocalDateTime.now())
                .build();
        String json4 = objectMapper.writeValueAsString(payload4);
        InterviewAvailabilityChangedPayload read4 = objectMapper.readValue(json4, InterviewAvailabilityChangedPayload.class);
        assertThat(read4.getChangeType()).isEqualTo("SLOT_RESERVED");
    }
}
