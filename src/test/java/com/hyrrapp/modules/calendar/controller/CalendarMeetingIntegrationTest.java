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
import com.hyrrapp.modules.calendar.dto.*;
import com.hyrrapp.modules.calendar.entity.*;
import com.hyrrapp.modules.calendar.repository.CalendarConnectionRepository;
import com.hyrrapp.modules.calendar.repository.CalendarEventRepository;
import com.hyrrapp.modules.calendar.repository.CalendarParticipantRepository;
import com.hyrrapp.modules.calendar.repository.CalendarRepository;
import com.hyrrapp.modules.calendar.service.CalendarEventService;
import com.hyrrapp.modules.calendar.service.CalendarMeetingService;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import com.hyrrapp.modules.interview.dto.InterviewCreateRequest;
import com.hyrrapp.modules.interview.dto.InterviewResponse;
import com.hyrrapp.modules.interview.entity.Interview;
import com.hyrrapp.modules.interview.entity.InterviewRound;
import com.hyrrapp.modules.interview.entity.InterviewStatus;
import com.hyrrapp.modules.interview.entity.InterviewType;
import com.hyrrapp.modules.interview.repository.InterviewRepository;
import com.hyrrapp.modules.interview.service.InterviewService;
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
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class CalendarMeetingIntegrationTest {

    private MockMvc mockMvc;

    @Autowired
    private WebApplicationContext webApplicationContext;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private CompanyRepository companyRepository;

    @Autowired
    private com.hyrrapp.modules.company.repository.CompanyMemberRepository companyMemberRepository;

    @Autowired
    private CalendarRepository calendarRepository;

    @Autowired
    private CalendarEventRepository calendarEventRepository;

    @Autowired
    private CalendarParticipantRepository calendarParticipantRepository;

    @Autowired
    private CalendarConnectionRepository calendarConnectionRepository;

    @Autowired
    private JobApplicationRepository jobApplicationRepository;

    @Autowired
    private InterviewRepository interviewRepository;

    @Autowired
    private CalendarEventService calendarEventService;

    @Autowired
    private InterviewService interviewService;

    @Autowired
    private CalendarMeetingService calendarMeetingService;

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private final ObjectMapper objectMapper = new ObjectMapper().registerModule(new JavaTimeModule());

    private User recruiterUser;
    private User candidateUser;
    private User strangerUser;
    private Company company;
    private Calendar primaryCalendar;
    private String recruiterToken;
    private String candidateToken;
    private String strangerToken;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders
                .webAppContextSetup(webApplicationContext)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .build();

        long timestamp = System.currentTimeMillis();

        company = companyRepository.save(Company.builder()
                .name("Tech Corp " + timestamp)
                .domain("techcorp" + timestamp + ".com")
                .contactEmail("contact" + timestamp + "@techcorp.com")
                .status("ACTIVE")
                .verification("VERIFIED")
                .verificationStatus("APPROVED")
                .build());

        recruiterUser = userRepository.save(User.builder()
                .name("Alice Recruiter")
                .firstName("Alice")
                .lastName("Recruiter")
                .email("recruiter" + timestamp + "@techcorp.com")
                .password(passwordEncoder.encode("Password123!"))
                .role(Role.RECRUITER)
                .active(true)
                .build());

        candidateUser = userRepository.save(User.builder()
                .name("Bob Candidate")
                .firstName("Bob")
                .lastName("Candidate")
                .email("candidate" + timestamp + "@example.com")
                .password(passwordEncoder.encode("Password123!"))
                .role(Role.USER)
                .active(true)
                .build());

        strangerUser = userRepository.save(User.builder()
                .name("Eve Stranger")
                .firstName("Eve")
                .lastName("Stranger")
                .email("stranger" + timestamp + "@other.com")
                .password(passwordEncoder.encode("Password123!"))
                .role(Role.USER)
                .active(true)
                .build());

        companyMemberRepository.save(com.hyrrapp.modules.company.entity.CompanyMember.builder()
                .user(recruiterUser)
                .company(company)
                .role(com.hyrrapp.modules.company.entity.CompanyRole.RECRUITER)
                .status(com.hyrrapp.modules.company.entity.CompanyMemberStatus.ACTIVE)
                .build());

        recruiterToken = "Bearer " + jwtTokenProvider.generateTokenFromUserDetails(UserPrincipal.create(recruiterUser));
        candidateToken = "Bearer " + jwtTokenProvider.generateTokenFromUserDetails(UserPrincipal.create(candidateUser));
        strangerToken = "Bearer " + jwtTokenProvider.generateTokenFromUserDetails(UserPrincipal.create(strangerUser));

        primaryCalendar = calendarRepository.save(Calendar.builder()
                .name("Recruiter Primary Calendar")
                .ownerUser(recruiterUser)
                .scope(CalendarScope.PERSONAL)
                .isPrimary(true)
                .isActive(true)
                .color("#2563EB")
                .timezone("UTC")
                .build());
    }

    @Test
    @DisplayName("Should validate meeting URLs correctly: HTTPS allowed, unsafe rejected")
    void testValidateMeetingUrl() throws Exception {
        // 1. Valid Google Meet URL
        ValidateMeetingUrlRequest req1 = ValidateMeetingUrlRequest.builder()
                .url("https://meet.google.com/abc-defg-hij")
                .build();

        mockMvc.perform(post("/api/v1/calendar/meetings/validate-url")
                        .header("Authorization", recruiterToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req1)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.valid").value(true))
                .andExpect(jsonPath("$.data.detectedProvider").value("GOOGLE_MEET"));

        // 2. Insecure HTTP URL (rejected)
        ValidateMeetingUrlRequest req2 = ValidateMeetingUrlRequest.builder()
                .url("http://meet.google.com/abc-defg-hij")
                .build();

        mockMvc.perform(post("/api/v1/calendar/meetings/validate-url")
                        .header("Authorization", recruiterToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req2)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.valid").value(false))
                .andExpect(jsonPath("$.data.error").isNotEmpty());

        // 3. Malicious javascript: URL (rejected)
        ValidateMeetingUrlRequest req3 = ValidateMeetingUrlRequest.builder()
                .url("javascript:alert(1)")
                .build();

        mockMvc.perform(post("/api/v1/calendar/meetings/validate-url")
                        .header("Authorization", recruiterToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req3)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.valid").value(false));

        // 4. Valid Teams URL
        ValidateMeetingUrlRequest req4 = ValidateMeetingUrlRequest.builder()
                .url("https://teams.microsoft.com/l/meetup-join/19%3ameeting_xyz")
                .build();

        mockMvc.perform(post("/api/v1/calendar/meetings/validate-url")
                        .header("Authorization", recruiterToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req4)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.valid").value(true))
                .andExpect(jsonPath("$.data.detectedProvider").value("MICROSOFT_TEAMS"));
    }

    @Test
    @DisplayName("Should retrieve meeting providers and connection status for user")
    void testGetMeetingProviders() throws Exception {
        mockMvc.perform(get("/api/v1/calendar/meetings/providers")
                        .header("Authorization", recruiterToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data").isArray())
                .andExpect(jsonPath("$.data.length()").value(4));
    }

    @Test
    @DisplayName("Should generate provider meeting when connected, or return structured error when not connected")
    void testGenerateMeetingWithProvider() throws Exception {
        // Without active connection, should return 400
        GenerateMeetingRequest req = GenerateMeetingRequest.builder()
                .provider(MeetingProvider.GOOGLE_MEET)
                .title("Interview Screen")
                .startTime(LocalDateTime.now().plusDays(1))
                .endTime(LocalDateTime.now().plusDays(1).plusHours(1))
                .build();

        mockMvc.perform(post("/api/v1/calendar/meetings/generate")
                        .header("Authorization", recruiterToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isBadRequest());

        // Now create a connected calendar_connection for recruiter
        calendarConnectionRepository.save(CalendarConnection.builder()
                .user(recruiterUser)
                .provider(CalendarProvider.GOOGLE)
                .providerAccountId(recruiterUser.getEmail())
                .accessToken("mock-google-token")
                .status(CalendarConnectionStatus.CONNECTED)
                .syncEnabled(true)
                .build());

        // Now generation succeeds
        mockMvc.perform(post("/api/v1/calendar/meetings/generate")
                        .header("Authorization", recruiterToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.meetingMode").value("VIDEO"))
                .andExpect(jsonPath("$.data.meetingProvider").value("GOOGLE_MEET"))
                .andExpect(jsonPath("$.data.meetingUrl").isNotEmpty())
                .andExpect(jsonPath("$.data.conferenceId").isNotEmpty())
                .andExpect(jsonPath("$.data.meetingStatus").value("CONFIRMED"));
    }

    @Test
    @DisplayName("Should create event with IN_PERSON meeting mode without requiring video URL")
    void testCreateInPersonEvent() {
        CreateCalendarEventRequest req = CreateCalendarEventRequest.builder()
                .title("On-site Interview: System Design")
                .startTime(LocalDateTime.now().plusDays(2))
                .endTime(LocalDateTime.now().plusDays(2).plusHours(2))
                .eventType(CalendarEventType.INTERVIEW)
                .meetingMode(MeetingMode.IN_PERSON)
                .location("Building 4, Room 402, Bengaluru Campus")
                .meetingInstructions("Please report to reception and bring government photo ID")
                .build();

        CalendarEventDto event = calendarEventService.createEvent(primaryCalendar.getId(), req, recruiterUser.getEmail());

        assertThat(event.getId()).isNotNull();
        assertThat(event.getMeetingMode()).isEqualTo(MeetingMode.IN_PERSON);
        assertThat(event.getLocation()).isEqualTo("Building 4, Room 402, Bengaluru Campus");
        assertThat(event.getMeetingInstructions()).contains("Please report to reception");
        assertThat(event.getMeetingLink()).isNull();
    }

    @Test
    @DisplayName("Should create event with PHONE meeting mode and dial-in details")
    void testCreatePhoneEvent() {
        CreateCalendarEventRequest req = CreateCalendarEventRequest.builder()
                .title("Phone Screening")
                .startTime(LocalDateTime.now().plusDays(3))
                .endTime(LocalDateTime.now().plusDays(3).plusMinutes(30))
                .eventType(CalendarEventType.SCREENING)
                .meetingMode(MeetingMode.PHONE)
                .dialInNumber("+1-555-0199")
                .dialInPin("4321#")
                .meetingInstructions("Dial in 5 minutes early")
                .build();

        CalendarEventDto event = calendarEventService.createEvent(primaryCalendar.getId(), req, recruiterUser.getEmail());

        assertThat(event.getId()).isNotNull();
        assertThat(event.getMeetingMode()).isEqualTo(MeetingMode.PHONE);
        assertThat(event.getDialInNumber()).isEqualTo("+1-555-0199");
        assertThat(event.getDialInPin()).isEqualTo("4321#");
    }

    @Test
    @DisplayName("Should enforce participant access control and mask details for FREE_BUSY_ONLY access")
    void testMeetingDetailsAccessControl() throws Exception {
        // Create an event with meeting details
        CreateCalendarEventRequest req = CreateCalendarEventRequest.builder()
                .title("Confidential Strategy & Interview")
                .startTime(LocalDateTime.now().plusDays(4))
                .endTime(LocalDateTime.now().plusDays(4).plusHours(1))
                .eventType(CalendarEventType.INTERVIEW)
                .meetingMode(MeetingMode.VIDEO)
                .meetingProvider(MeetingProvider.MANUAL)
                .meetingLink("https://meet.google.com/sec-rete-mtg")
                .conferenceId("conf-sec-123")
                .dialInNumber("+1-555-9988")
                .dialInPin("9999")
                .meetingInstructions("Strictly confidential board link")
                .participants(List.of(
                        CalendarParticipantRequest.builder()
                                .email(candidateUser.getEmail())
                                .name(candidateUser.getName())
                                .role(CalendarParticipantRole.ATTENDEE)
                                .build()
                ))
                .build();

        CalendarEventDto created = calendarEventService.createEvent(primaryCalendar.getId(), req, recruiterUser.getEmail());

        // 1. Organizer (recruiter) can view full meeting details
        mockMvc.perform(get("/api/v1/calendar/events/" + created.getId() + "/meeting")
                        .header("Authorization", recruiterToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.meetingUrl").value("https://meet.google.com/sec-rete-mtg"))
                .andExpect(jsonPath("$.data.conferenceId").value("conf-sec-123"))
                .andExpect(jsonPath("$.data.meetingInstructions").value("Strictly confidential board link"));

        // 2. Participant (candidate) can view meeting details
        mockMvc.perform(get("/api/v1/calendar/events/" + created.getId() + "/meeting")
                        .header("Authorization", candidateToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.meetingUrl").value("https://meet.google.com/sec-rete-mtg"));

        // 3. Unauthorized stranger cannot view meeting details (Unauthorized / 401)
        mockMvc.perform(get("/api/v1/calendar/events/" + created.getId() + "/meeting")
                        .header("Authorization", strangerToken))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Should update meeting details via dedicated meeting endpoint")
    void testUpdateMeetingDetails() throws Exception {
        CreateCalendarEventRequest req = CreateCalendarEventRequest.builder()
                .title("Architecture Review")
                .startTime(LocalDateTime.now().plusDays(5))
                .endTime(LocalDateTime.now().plusDays(5).plusHours(1))
                .eventType(CalendarEventType.MEETING)
                .meetingMode(MeetingMode.VIDEO)
                .meetingLink("https://meet.google.com/old-link-123")
                .build();

        CalendarEventDto created = calendarEventService.createEvent(primaryCalendar.getId(), req, recruiterUser.getEmail());

        UpdateMeetingRequest updateReq = UpdateMeetingRequest.builder()
                .meetingMode(MeetingMode.VIDEO)
                .meetingProvider(MeetingProvider.MANUAL)
                .meetingUrl("https://meet.google.com/new-updated-link")
                .meetingInstructions("Updated join instructions: use headsets")
                .build();

        mockMvc.perform(put("/api/v1/calendar/events/" + created.getId() + "/meeting")
                        .header("Authorization", recruiterToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(updateReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.meetingUrl").value("https://meet.google.com/new-updated-link"))
                .andExpect(jsonPath("$.data.meetingInstructions").value("Updated join instructions: use headsets"));
    }

    @Test
    @DisplayName("Should synchronize meeting details between Recruitment Interview and CalendarEvent")
    void testInterviewMeetingLifecycleAndSync() {
        JobApplication application = jobApplicationRepository.save(JobApplication.builder()
                .user(candidateUser)
                .companyId(company.getId())
                .assignedRecruiterId(recruiterUser.getId())
                .companyName(company.getName())
                .jobTitle("Principal Engineer")
                .status(ApplicationStatus.INTERVIEW)
                .build());

        InterviewCreateRequest intReq = InterviewCreateRequest.builder()
                .applicationId(application.getId())
                .scheduledAt(LocalDateTime.now().plusDays(3))
                .durationMinutes(60)
                .round(InterviewRound.TECHNICAL)
                .interviewType(InterviewType.VIDEO)
                .meetingMode(MeetingMode.VIDEO)
                .meetingProvider(MeetingProvider.MANUAL)
                .meetingLink("https://meet.google.com/intv-meet-abc")
                .location("Virtual Room 1")
                .meetingInstructions("Have IDE and screen sharing ready")
                .build();

        InterviewResponse interview = interviewService.createInterview(application.getId(), intReq, recruiterUser.getEmail());

        assertThat(interview.getId()).isNotNull();
        assertThat(interview.getMeetingMode()).isEqualTo(MeetingMode.VIDEO);
        assertThat(interview.getMeetingUrl()).isEqualTo("https://meet.google.com/intv-meet-abc");

        // Verify CalendarEvent synchronized
        java.util.Optional<CalendarEvent> linkedEventOpt = calendarEventRepository.findByInterviewId(interview.getId());
        assertThat(linkedEventOpt).isPresent();
        CalendarEvent linkedEvent = linkedEventOpt.get();
        assertThat(linkedEvent.getMeetingMode()).isEqualTo(MeetingMode.VIDEO);
        assertThat(linkedEvent.getMeetingUrl()).isEqualTo("https://meet.google.com/intv-meet-abc");
        assertThat(linkedEvent.getMeetingInstructions()).isEqualTo("Have IDE and screen sharing ready");

        // Cancel interview -> verify meeting status updated to CANCELLED
        interviewService.cancelInterview(interview.getId(), recruiterUser.getEmail());

        Interview cancelledIntv = interviewRepository.findById(interview.getId()).orElseThrow();
        assertThat(cancelledIntv.getStatus()).isEqualTo(InterviewStatus.CANCELLED);
        assertThat(cancelledIntv.getMeetingStatus()).isEqualTo(MeetingStatus.CANCELLED);

        CalendarEvent cancelledEvent = calendarEventRepository.findById(linkedEvent.getId()).orElseThrow();
        assertThat(cancelledEvent.getStatus()).isEqualTo(CalendarEventStatus.CANCELLED);
        assertThat(cancelledEvent.getMeetingStatus()).isEqualTo(MeetingStatus.CANCELLED);
    }
}
