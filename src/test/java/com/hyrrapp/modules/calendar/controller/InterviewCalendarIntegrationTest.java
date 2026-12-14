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
import com.hyrrapp.modules.calendar.dto.CreateCalendarEventRequest;
import com.hyrrapp.modules.calendar.entity.Calendar;
import com.hyrrapp.modules.calendar.entity.CalendarEvent;
import com.hyrrapp.modules.calendar.entity.CalendarEventStatus;
import com.hyrrapp.modules.calendar.entity.CalendarEventType;
import com.hyrrapp.modules.calendar.entity.CalendarParticipant;
import com.hyrrapp.modules.calendar.entity.CalendarScope;
import com.hyrrapp.modules.calendar.repository.CalendarEventRepository;
import com.hyrrapp.modules.calendar.repository.CalendarParticipantRepository;
import com.hyrrapp.modules.calendar.repository.CalendarRepository;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.interview.dto.InterviewCreateRequest;
import com.hyrrapp.modules.interview.dto.InterviewRescheduleRequest;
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
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class InterviewCalendarIntegrationTest {

    private MockMvc mockMvc;

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private CompanyRepository companyRepository;

    @Autowired
    private CompanyMemberRepository companyMemberRepository;

    @Autowired
    private JobApplicationRepository jobApplicationRepository;

    @Autowired
    private InterviewRepository interviewRepository;

    @Autowired
    private CalendarRepository calendarRepository;

    @Autowired
    private CalendarEventRepository calendarEventRepository;

    @Autowired
    private CalendarParticipantRepository calendarParticipantRepository;

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private ObjectMapper objectMapper;

    private Company companyA;
    private Company companyB;
    private User recruiterUser;
    private User otherRecruiterUser;
    private User candidateUser;
    private Calendar recruiterCalendar;
    private JobApplication applicationA;
    private JobApplication applicationB;
    private String recruiterToken;
    private String otherRecruiterToken;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .build();

        objectMapper = new ObjectMapper();
        objectMapper.registerModule(new JavaTimeModule());

        companyA = companyRepository.save(Company.builder()
                .name("Acme Corporation")
                .domain("acme.com")
                .status("ACTIVE")
                .verification("VERIFIED")
                .verificationStatus("APPROVED")
                .build());

        companyB = companyRepository.save(Company.builder()
                .name("Beta Global Inc")
                .domain("beta.com")
                .status("ACTIVE")
                .verification("VERIFIED")
                .verificationStatus("APPROVED")
                .build());

        recruiterUser = userRepository.save(User.builder()
                .name("Alex Recruiter")
                .email("alex.recruiter@acme.com")
                .password(passwordEncoder.encode("Password123!"))
                .role(Role.RECRUITER)
                .enabled(true)
                .build());

        companyMemberRepository.save(CompanyMember.builder()
                .company(companyA)
                .user(recruiterUser)
                .role(CompanyRole.RECRUITER)
                .status(CompanyMemberStatus.ACTIVE)
                .build());

        otherRecruiterUser = userRepository.save(User.builder()
                .name("Bob Recruiter")
                .email("bob.recruiter@beta.com")
                .password(passwordEncoder.encode("Password123!"))
                .role(Role.RECRUITER)
                .enabled(true)
                .build());

        companyMemberRepository.save(CompanyMember.builder()
                .company(companyB)
                .user(otherRecruiterUser)
                .role(CompanyRole.RECRUITER)
                .status(CompanyMemberStatus.ACTIVE)
                .build());

        candidateUser = userRepository.save(User.builder()
                .name("Jane Candidate")
                .email("jane.candidate@example.com")
                .password(passwordEncoder.encode("Password123!"))
                .role(Role.USER)
                .enabled(true)
                .build());

        recruiterCalendar = calendarRepository.save(Calendar.builder()
                .name("Alex Recruiter Calendar")
                .ownerUser(recruiterUser)
                .scope(CalendarScope.PERSONAL)
                .isPrimary(true)
                .isActive(true)
                .build());

        applicationA = jobApplicationRepository.save(JobApplication.builder()
                .user(candidateUser)
                .companyId(companyA.getId())
                .assignedRecruiterId(recruiterUser.getId())
                .companyName(companyA.getName())
                .jobTitle("Principal Software Engineer")
                .status(ApplicationStatus.INTERVIEW)
                .build());

        applicationB = jobApplicationRepository.save(JobApplication.builder()
                .user(candidateUser)
                .companyId(companyB.getId())
                .assignedRecruiterId(otherRecruiterUser.getId())
                .companyName(companyB.getName())
                .jobTitle("Data Scientist")
                .status(ApplicationStatus.INTERVIEW)
                .build());

        recruiterToken = "Bearer " + jwtTokenProvider.generateTokenFromUserDetails(UserPrincipal.create(recruiterUser));
        otherRecruiterToken = "Bearer " + jwtTokenProvider.generateTokenFromUserDetails(UserPrincipal.create(otherRecruiterUser));
    }

    @Test
    @DisplayName("Module 07: Scheduling interview creates authoritative Interview and linked CalendarEvent")
    void testScheduleInterviewCreatesLinkedCalendarEvent() throws Exception {
        LocalDateTime scheduledTime = LocalDateTime.now().plusDays(2).withHour(11).withMinute(0).withSecond(0).withNano(0);

        InterviewCreateRequest request = InterviewCreateRequest.builder()
                .applicationId(applicationA.getId())
                .round(InterviewRound.TECHNICAL)
                .interviewType(InterviewType.VIDEO)
                .scheduledAt(scheduledTime)
                .durationMinutes(60)
                .interviewTitle("Technical Architecture Interview")
                .interviewerName(recruiterUser.getName())
                .interviewerEmail(recruiterUser.getEmail())
                .location("Virtual Room 1")
                .meetingLink("https://meet.google.com/xyz-tech-101")
                .build();

        mockMvc.perform(post("/api/interviews")
                        .header("Authorization", recruiterToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.round").value("TECHNICAL"))
                .andExpect(jsonPath("$.data.interviewTitle").value("Technical Architecture Interview"))
                .andExpect(jsonPath("$.data.calendarEventId").isNotEmpty());

        List<Interview> interviews = interviewRepository.findByApplicationIdOrderByScheduledAtAsc(applicationA.getId());
        assertThat(interviews).hasSize(1);
        Interview interview = interviews.get(0);
        assertThat(interview.getInterviewTitle()).isEqualTo("Technical Architecture Interview");
        assertThat(interview.getStatus()).isEqualTo(InterviewStatus.SCHEDULED);

        CalendarEvent event = calendarEventRepository.findByInterviewId(interview.getId()).orElseThrow();
        assertThat(event.getTitle()).isEqualTo("Technical Architecture Interview");
        assertThat(event.getEventType()).isEqualTo(CalendarEventType.INTERVIEW);
        assertThat(event.getStatus()).isEqualTo(CalendarEventStatus.SCHEDULED);
        assertThat(event.getStartTime()).isEqualTo(scheduledTime);
        assertThat(event.getEndTime()).isEqualTo(scheduledTime.plusMinutes(60));
        assertThat(event.getCalendar().getId()).isEqualTo(recruiterCalendar.getId());

        List<CalendarParticipant> participants = calendarParticipantRepository.findByEventId(event.getId());
        assertThat(participants).anyMatch(p -> p.getEmail().equalsIgnoreCase(candidateUser.getEmail()));
    }

    @Test
    @DisplayName("Module 07: Rescheduling interview synchronizes linked CalendarEvent times")
    void testRescheduleInterviewUpdatesCalendarEvent() throws Exception {
        LocalDateTime scheduledTime = LocalDateTime.now().plusDays(1).withHour(10).withMinute(0).withSecond(0).withNano(0);

        InterviewCreateRequest request = InterviewCreateRequest.builder()
                .applicationId(applicationA.getId())
                .round(InterviewRound.TECHNICAL)
                .interviewType(InterviewType.TECHNICAL_ROUND)
                .scheduledAt(scheduledTime)
                .durationMinutes(45)
                .interviewTitle("Initial Screening")
                .build();

        mockMvc.perform(post("/api/interviews")
                        .header("Authorization", recruiterToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated());

        Interview interview = interviewRepository.findByApplicationIdOrderByScheduledAtAsc(applicationA.getId()).get(0);
        LocalDateTime newTime = scheduledTime.plusDays(3).withHour(15).withMinute(0);

        InterviewRescheduleRequest rescheduleRequest = InterviewRescheduleRequest.builder()
                .scheduledAt(newTime)
                .durationMinutes(90)
                .build();

        mockMvc.perform(post("/api/interviews/" + interview.getId() + "/reschedule")
                        .header("Authorization", recruiterToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(rescheduleRequest)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        CalendarEvent event = calendarEventRepository.findByInterviewId(interview.getId()).orElseThrow();
        assertThat(event.getStartTime()).isEqualTo(newTime);
        assertThat(event.getEndTime()).isEqualTo(newTime.plusMinutes(90));
    }

    @Test
    @DisplayName("Module 07: Cancelling interview updates CalendarEvent to CANCELLED and preserves audit records")
    void testCancelInterviewMarksCalendarEventCancelled() throws Exception {
        LocalDateTime scheduledTime = LocalDateTime.now().plusDays(2).withHour(14).withMinute(0).withSecond(0).withNano(0);

        InterviewCreateRequest request = InterviewCreateRequest.builder()
                .applicationId(applicationA.getId())
                .round(InterviewRound.HR)
                .interviewType(InterviewType.HR_ROUND)
                .scheduledAt(scheduledTime)
                .durationMinutes(30)
                .interviewTitle("HR Cultural Fit")
                .build();

        mockMvc.perform(post("/api/interviews")
                        .header("Authorization", recruiterToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated());

        Interview interview = interviewRepository.findByApplicationIdOrderByScheduledAtAsc(applicationA.getId()).get(0);

        mockMvc.perform(post("/api/interviews/" + interview.getId() + "/cancel")
                        .header("Authorization", recruiterToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("CANCELLED"));

        Interview updatedInterview = interviewRepository.findById(interview.getId()).orElseThrow();
        assertThat(updatedInterview.getStatus()).isEqualTo(InterviewStatus.CANCELLED);

        CalendarEvent event = calendarEventRepository.findByInterviewId(interview.getId()).orElseThrow();
        assertThat(event.getStatus()).isEqualTo(CalendarEventStatus.CANCELLED);
    }

    @Test
    @DisplayName("Module 07: Completing interview synchronizes COMPLETED status to CalendarEvent")
    void testCompleteInterviewCompletesCalendarEvent() throws Exception {
        LocalDateTime scheduledTime = LocalDateTime.now().plusDays(1).withHour(9).withMinute(0).withSecond(0).withNano(0);

        InterviewCreateRequest request = InterviewCreateRequest.builder()
                .applicationId(applicationA.getId())
                .round(InterviewRound.FINAL)
                .interviewType(InterviewType.PANEL_INTERVIEW)
                .scheduledAt(scheduledTime)
                .durationMinutes(60)
                .interviewTitle("Executive Final Round")
                .build();

        mockMvc.perform(post("/api/interviews")
                        .header("Authorization", recruiterToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated());

        Interview interview = interviewRepository.findByApplicationIdOrderByScheduledAtAsc(applicationA.getId()).get(0);

        mockMvc.perform(post("/api/interviews/" + interview.getId() + "/complete")
                        .header("Authorization", recruiterToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("COMPLETED"));

        CalendarEvent event = calendarEventRepository.findByInterviewId(interview.getId()).orElseThrow();
        assertThat(event.getStatus()).isEqualTo(CalendarEventStatus.COMPLETED);
    }

    @Test
    @DisplayName("Module 07: Creating calendar event with applicationId creates authoritative Interview and maps recruitment fields")
    void testCreateCalendarEventWithApplicationIdCreatesInterview() throws Exception {
        LocalDateTime start = LocalDateTime.now().plusDays(3).withHour(16).withMinute(0).withSecond(0).withNano(0);
        LocalDateTime end = start.plusHours(1);

        CreateCalendarEventRequest req = CreateCalendarEventRequest.builder()
                .title("Managerial Discussion")
                .eventType(CalendarEventType.INTERVIEW)
                .startTime(start)
                .endTime(end)
                .applicationId(applicationA.getId())
                .location("Meeting Room 4")
                .meetingLink("https://meet.google.com/mgr-disc-444")
                .build();

        mockMvc.perform(post("/api/v1/calendars/" + recruiterCalendar.getId() + "/events")
                        .header("Authorization", recruiterToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.applicationId").value(applicationA.getId()))
                .andExpect(jsonPath("$.data.candidateName").value("Jane Candidate"))
                .andExpect(jsonPath("$.data.candidateEmail").value("jane.candidate@example.com"))
                .andExpect(jsonPath("$.data.jobTitle").value("Principal Software Engineer"))
                .andExpect(jsonPath("$.data.companyName").value("Acme Corporation"));

        List<Interview> interviews = interviewRepository.findByApplicationIdOrderByScheduledAtAsc(applicationA.getId());
        assertThat(interviews).hasSize(1);
        Interview createdInterview = interviews.get(0);
        assertThat(createdInterview.getInterviewTitle()).isEqualTo("Managerial Discussion");
        assertThat(createdInterview.getLocation()).isEqualTo("Meeting Room 4");
    }

    @Test
    @DisplayName("Module 07: Calendar event range query returns recruitment metadata")
    void testCalendarRangeQueryReturnsRecruitmentDetails() throws Exception {
        LocalDateTime start = LocalDateTime.now().plusDays(1).withHour(13).withMinute(0).withSecond(0).withNano(0);

        InterviewCreateRequest request = InterviewCreateRequest.builder()
                .applicationId(applicationA.getId())
                .round(InterviewRound.TECHNICAL)
                .interviewType(InterviewType.TECHNICAL_ROUND)
                .scheduledAt(start)
                .durationMinutes(60)
                .interviewTitle("Backend Architecture Review")
                .build();

        mockMvc.perform(post("/api/interviews")
                        .header("Authorization", recruiterToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated());

        String startStr = start.minusHours(1).toString();
        String endStr = start.plusHours(2).toString();

        mockMvc.perform(get("/api/v1/calendars/" + recruiterCalendar.getId() + "/events")
                        .header("Authorization", recruiterToken)
                        .param("start", startStr)
                        .param("end", endStr))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.content[0].applicationId").value(applicationA.getId()))
                .andExpect(jsonPath("$.data.content[0].candidateName").value("Jane Candidate"))
                .andExpect(jsonPath("$.data.content[0].jobTitle").value("Principal Software Engineer"))
                .andExpect(jsonPath("$.data.content[0].companyName").value("Acme Corporation"));
    }

    @Test
    @DisplayName("Module 07: Cross-company interview scheduling is rejected with Not Found (tenant-isolated)")
    void testCrossCompanyInterviewSchedulingRejected() throws Exception {
        LocalDateTime scheduledTime = LocalDateTime.now().plusDays(2).withHour(11).withMinute(0);

        // otherRecruiterUser belongs to companyB ("Beta Global Inc"), but applicationA belongs to companyA ("Acme Corporation")
        InterviewCreateRequest request = InterviewCreateRequest.builder()
                .applicationId(applicationA.getId())
                .round(InterviewRound.TECHNICAL)
                .interviewType(InterviewType.TECHNICAL_ROUND)
                .scheduledAt(scheduledTime)
                .durationMinutes(60)
                .interviewTitle("Unauthorized Attempt")
                .build();

        mockMvc.perform(post("/api/interviews")
                        .header("Authorization", otherRecruiterToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isNotFound());
    }
}
