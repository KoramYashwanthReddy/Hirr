package com.hyrrapp.interview;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.interview.dto.*;
import com.hyrrapp.interview.entity.*;
import com.hyrrapp.interview.repository.*;
import com.hyrrapp.interview.security.InterviewJwtTokenProvider;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.env.Environment;
import org.springframework.http.MediaType;
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.lang.reflect.Field;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(classes = InterviewServiceApplication.class)
@ActiveProfiles("test")
@DisplayName("Module 32 — Interview Service Foundation, Lifecycle & Evaluation Test Suite")
class Module32InterviewServiceExtractionTest {

    @Autowired
    private WebApplicationContext context;

    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private Environment environment;

    @Autowired
    private InterviewRepository interviewRepository;

    @Autowired
    private InterviewParticipantRepository participantRepository;

    @Autowired
    private InterviewEvaluationRepository evaluationRepository;

    @Autowired
    private InterviewStatusHistoryRepository statusHistoryRepository;

    @Autowired
    private InterviewOutboxEventRepository outboxEventRepository;

    @Autowired
    private InterviewJwtTokenProvider jwtTokenProvider;

    private String tokenCompanyA_Recruiter;
    private String tokenCompanyA_Interviewer1;
    private String tokenCompanyA_Interviewer2;
    private String tokenCompanyA_Candidate;
    private String tokenCompanyB_Recruiter;

    private static final Long COMPANY_A = 100L;
    private static final Long COMPANY_B = 200L;
    private static final Long WORKSPACE_A = 10L;
    private static final Long CANDIDATE_USER_ID = 501L;
    private static final Long INTERVIEWER_1_USER_ID = 601L;
    private static final Long INTERVIEWER_2_USER_ID = 602L;

    @BeforeEach
    void setUp() {
        this.mockMvc = MockMvcBuilders.webAppContextSetup(context)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .build();

        evaluationRepository.deleteAll();
        participantRepository.deleteAll();
        statusHistoryRepository.deleteAll();
        outboxEventRepository.deleteAll();
        interviewRepository.deleteAll();

        tokenCompanyA_Recruiter = "Bearer " + jwtTokenProvider.generateToken(
                101L, "recruiter.a@companya.com", "RECRUITER", COMPANY_A, WORKSPACE_A
        );
        tokenCompanyA_Interviewer1 = "Bearer " + jwtTokenProvider.generateToken(
                INTERVIEWER_1_USER_ID, "interviewer1@companya.com", "INTERVIEWER", COMPANY_A, WORKSPACE_A
        );
        tokenCompanyA_Interviewer2 = "Bearer " + jwtTokenProvider.generateToken(
                INTERVIEWER_2_USER_ID, "interviewer2@companya.com", "INTERVIEWER", COMPANY_A, WORKSPACE_A
        );
        tokenCompanyA_Candidate = "Bearer " + jwtTokenProvider.generateToken(
                CANDIDATE_USER_ID, "candidate@example.com", "CANDIDATE", null, null
        );
        tokenCompanyB_Recruiter = "Bearer " + jwtTokenProvider.generateToken(
                201L, "recruiter.b@companyb.com", "RECRUITER", COMPANY_B, 20L
        );
    }

    @Test
    @DisplayName("Safety Rule: Verify PostgreSQL port 5432 is NEVER used")
    void testPostgresPort5432IsNeverUsed() {
        String datasourceUrl = environment.getProperty("spring.datasource.url");
        assertThat(datasourceUrl).isNotNull();
        assertThat(datasourceUrl).contains("h2:mem");
        assertThat(datasourceUrl).doesNotContain("5432");
        assertThat(datasourceUrl).doesNotContain("localhost:5432");
    }

    @Test
    @DisplayName("1. Interview Creation and Participant Assignment")
    void testInterviewCreationAndParticipantAssignment() throws Exception {
        LocalDateTime futureTime = LocalDateTime.now().plusDays(2).withNano(0);

        InterviewCreateRequest req = InterviewCreateRequest.builder()
                .applicationId(1001L)
                .jobId(501L)
                .candidateId(CANDIDATE_USER_ID)
                .workspaceId(WORKSPACE_A)
                .round(InterviewRound.TECHNICAL_ROUND_1)
                .interviewType(InterviewType.VIDEO)
                .interviewTitle("Senior Backend Engineer - Technical Round 1")
                .description("Deep-dive Java concurrency, Spring Boot microservices, Kafka outbox")
                .scheduledAt(futureTime)
                .durationMinutes(60)
                .timezone("America/New_York")
                .meetingPlatform("Google Meet")
                .participants(List.of(
                        InterviewParticipantRequest.builder()
                                .userId(INTERVIEWER_1_USER_ID)
                                .name("Lead Interviewer")
                                .email("interviewer1@companya.com")
                                .role(ParticipantRole.LEAD_INTERVIEWER)
                                .build()
                ))
                .build();

        String responseJson = mockMvc.perform(post("/api/v1/interviews")
                        .header("Authorization", tokenCompanyA_Recruiter)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.status").value("SCHEDULED"))
                .andExpect(jsonPath("$.data.round").value("TECHNICAL_ROUND_1"))
                .andExpect(jsonPath("$.data.companyId").value(COMPANY_A))
                .andExpect(jsonPath("$.data.participants[0].userId").value(INTERVIEWER_1_USER_ID))
                .andReturn().getResponse().getContentAsString();

        InterviewResponse created = objectMapper.readTree(responseJson).get("data")
                .traverse(objectMapper).readValueAs(InterviewResponse.class);
        assertThat(created.getId()).isNotNull();

        // Verify status history audit
        List<InterviewStatusHistory> history = statusHistoryRepository.findByInterviewIdOrderByChangedAtAsc(created.getId());
        assertThat(history).hasSize(1);
        assertThat(history.get(0).getNewStatus()).isEqualTo(InterviewStatus.SCHEDULED);

        // Verify transactional outbox event
        List<InterviewOutboxEvent> events = outboxEventRepository.findByPublishedFalseOrderByCreatedAtAsc();
        assertThat(events).anyMatch(e -> "interview.scheduled.v1".equals(e.getEventType()) &&
                String.valueOf(created.getId()).equals(e.getAggregateId()));
    }

    @Test
    @DisplayName("2. Valid Lifecycle State Transitions (SCHEDULED -> CONFIRMED -> IN_PROGRESS -> COMPLETED)")
    void testValidLifecycleStateTransitions() throws Exception {
        Interview interview = createTestInterview(InterviewStatus.SCHEDULED);

        // 1. Confirm
        mockMvc.perform(post("/api/v1/interviews/" + interview.getId() + "/confirm")
                        .header("Authorization", tokenCompanyA_Recruiter))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("CONFIRMED"));

        // 2. Start (IN_PROGRESS)
        mockMvc.perform(post("/api/v1/interviews/" + interview.getId() + "/start")
                        .header("Authorization", tokenCompanyA_Recruiter))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("IN_PROGRESS"));

        // 3. Complete (COMPLETED)
        mockMvc.perform(post("/api/v1/interviews/" + interview.getId() + "/complete")
                        .header("Authorization", tokenCompanyA_Recruiter))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("COMPLETED"));

        // Verify audit status history
        List<InterviewStatusHistory> history = statusHistoryRepository.findByInterviewIdOrderByChangedAtAsc(interview.getId());
        assertThat(history).extracting(InterviewStatusHistory::getNewStatus)
                .containsExactly(InterviewStatus.SCHEDULED, InterviewStatus.CONFIRMED, InterviewStatus.IN_PROGRESS, InterviewStatus.COMPLETED);
    }

    @Test
    @DisplayName("3. Invalid Lifecycle State Transition Rejection")
    void testInvalidLifecycleStateTransitionRejection() throws Exception {
        Interview interview = createTestInterview(InterviewStatus.COMPLETED);

        // Cannot start an already completed interview
        mockMvc.perform(post("/api/v1/interviews/" + interview.getId() + "/start")
                        .header("Authorization", tokenCompanyA_Recruiter))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("INVALID_STATE_TRANSITION"));

        // Cannot confirm an already completed interview
        mockMvc.perform(post("/api/v1/interviews/" + interview.getId() + "/confirm")
                        .header("Authorization", tokenCompanyA_Recruiter))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("INVALID_STATE_TRANSITION"));
    }

    @Test
    @DisplayName("4. Reschedule and Cancel Lifecycle")
    void testRescheduleAndCancelLifecycle() throws Exception {
        Interview interview = createTestInterview(InterviewStatus.SCHEDULED);
        LocalDateTime newTime = LocalDateTime.now().plusDays(4).withNano(0);

        // 1. Reschedule
        InterviewRescheduleRequest rescheduleReq = InterviewRescheduleRequest.builder()
                .newScheduledAt(newTime)
                .durationMinutes(90)
                .reason("Candidate requested reschedule due to conflict")
                .build();

        mockMvc.perform(post("/api/v1/interviews/" + interview.getId() + "/reschedule")
                        .header("Authorization", tokenCompanyA_Recruiter)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(rescheduleReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("RESCHEDULED"))
                .andExpect(jsonPath("$.data.durationMinutes").value(90));

        // 2. Cancel
        InterviewCancelRequest cancelReq = InterviewCancelRequest.builder()
                .reason("Position filled internally")
                .build();

        mockMvc.perform(post("/api/v1/interviews/" + interview.getId() + "/cancel")
                        .header("Authorization", tokenCompanyA_Recruiter)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(cancelReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("CANCELLED"));
    }

    @Test
    @DisplayName("5. Interviewer Assignment and Removal Controls")
    void testInterviewerAssignmentAndRemoval() throws Exception {
        Interview interview = createTestInterview(InterviewStatus.SCHEDULED);

        // 1. Assign second interviewer
        InterviewParticipantRequest assignReq = InterviewParticipantRequest.builder()
                .userId(INTERVIEWER_2_USER_ID)
                .name("Co-Interviewer")
                .email("interviewer2@companya.com")
                .role(ParticipantRole.CO_INTERVIEWER)
                .build();

        mockMvc.perform(post("/api/v1/interviews/" + interview.getId() + "/participants")
                        .header("Authorization", tokenCompanyA_Recruiter)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(assignReq)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.userId").value(INTERVIEWER_2_USER_ID))
                .andExpect(jsonPath("$.data.role").value("CO_INTERVIEWER"));

        assertThat(participantRepository.findByInterviewId(interview.getId())).hasSize(2);

        // 2. Remove interviewer
        mockMvc.perform(delete("/api/v1/interviews/" + interview.getId() + "/participants/" + INTERVIEWER_2_USER_ID)
                        .header("Authorization", tokenCompanyA_Recruiter))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        assertThat(participantRepository.findByInterviewId(interview.getId())).hasSize(1);
    }

    @Test
    @DisplayName("6. Interview Feedback and Evaluation Submission")
    void testEvaluationSubmissionAndTamperProtection() throws Exception {
        Interview interview = createTestInterview(InterviewStatus.IN_PROGRESS);

        InterviewEvaluationRequest evalReq = InterviewEvaluationRequest.builder()
                .technicalScore(5)
                .communicationScore(4)
                .problemSolvingScore(4)
                .systemDesignScore(5)
                .recommendation(EvaluationRecommendation.STRONG_HIRE)
                .feedback("Excellent grasp of distributed systems, Kafka partitions, and Java 21.")
                .strengths("Deep concurrency knowledge, clear architectural communication.")
                .areasOfImprovement("Can elaborate more on zero-downtime database cutovers.")
                .isDraft(false)
                .build();

        // 1. Assigned Interviewer 1 submits evaluation
        mockMvc.perform(post("/api/v1/interviews/" + interview.getId() + "/evaluations")
                        .header("Authorization", tokenCompanyA_Interviewer1)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(evalReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.evaluationStatus").value("SUBMITTED"))
                .andExpect(jsonPath("$.data.overallScore").value(4.5))
                .andExpect(jsonPath("$.data.recommendation").value("STRONG_HIRE"));

        // 2. Tamper Protection: Attempt to overwrite submitted evaluation should fail
        mockMvc.perform(post("/api/v1/interviews/" + interview.getId() + "/evaluations")
                        .header("Authorization", tokenCompanyA_Interviewer1)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(evalReq)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("INVALID_STATE_TRANSITION"));
    }

    @Test
    @DisplayName("7. Multi-Tenant Isolation: Cross-company access is strictly forbidden (HTTP 403)")
    void testCrossTenantIsolationEnforced() throws Exception {
        Interview interviewA = createTestInterview(InterviewStatus.SCHEDULED);

        // Recruiter from Company B attempts to read Company A's interview
        mockMvc.perform(get("/api/v1/interviews/" + interviewA.getId())
                        .header("Authorization", tokenCompanyB_Recruiter))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("FORBIDDEN"));

        // Recruiter from Company B attempts to cancel Company A's interview
        InterviewCancelRequest cancelReq = InterviewCancelRequest.builder().reason("Malicious cancel").build();
        mockMvc.perform(post("/api/v1/interviews/" + interviewA.getId() + "/cancel")
                        .header("Authorization", tokenCompanyB_Recruiter)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(cancelReq)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("FORBIDDEN"));
    }

    @Test
    @DisplayName("8. Privacy: Candidate cannot view internal interviewer evaluations (HTTP 403)")
    void testCandidateCannotViewInternalEvaluations() throws Exception {
        Interview interview = createTestInterview(InterviewStatus.SCHEDULED);

        // Candidate attempts to view evaluations
        mockMvc.perform(get("/api/v1/interviews/" + interview.getId() + "/evaluations")
                        .header("Authorization", tokenCompanyA_Candidate))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("FORBIDDEN"));
    }

    @Test
    @DisplayName("9. Concurrency Control: Optimistic locking on concurrent interview updates")
    void testOptimisticLockingOnConcurrentInterviewUpdates() {
        Interview interview = createTestInterview(InterviewStatus.SCHEDULED);
        assertThat(interview.getVersion()).isNotNull();

        Interview firstCopy = interviewRepository.findById(interview.getId()).orElseThrow();
        Interview secondCopy = interviewRepository.findById(interview.getId()).orElseThrow();

        firstCopy.setNotes("First concurrent update");
        interviewRepository.saveAndFlush(firstCopy);

        secondCopy.setNotes("Conflicting concurrent update");
        assertThatThrownBy(() -> interviewRepository.saveAndFlush(secondCopy))
                .isInstanceOf(org.springframework.orm.ObjectOptimisticLockingFailureException.class);
    }

    @Test
    @DisplayName("10. Internal S2S Authentication on /internal/v1/interviews/**")
    void testInternalS2SHmacAuthentication() throws Exception {
        Interview interview = createTestInterview(InterviewStatus.SCHEDULED);

        // Missing key
        mockMvc.perform(get("/internal/v1/interviews/" + interview.getId()))
                .andExpect(status().isUnauthorized());

        // Invalid key
        mockMvc.perform(get("/internal/v1/interviews/" + interview.getId())
                        .header("X-Internal-Service-Key", "invalid-key")
                        .header("X-Caller-Service", "gateway"))
                .andExpect(status().isUnauthorized());

        // Valid S2S call
        mockMvc.perform(get("/internal/v1/interviews/" + interview.getId())
                        .header("X-Internal-Service-Key", "internal-service-secret-key-min-32-chars-long")
                        .header("X-Caller-Service", "gateway"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(interview.getId()));
    }

    @Test
    @DisplayName("11. Architecture Invariant: Zero Cross-Domain JPA Coupling in Interview Domain")
    void testZeroCrossServiceJpaCouplingReflection() {
        Class<?>[] entityClasses = {
                Interview.class,
                InterviewParticipant.class,
                InterviewEvaluation.class,
                InterviewStatusHistory.class,
                InterviewOutboxEvent.class
        };

        for (Class<?> clazz : entityClasses) {
            for (Field field : clazz.getDeclaredFields()) {
                String typeName = field.getType().getName();
                assertThat(typeName)
                        .as("Entity " + clazz.getSimpleName() + " field " + field.getName() + " must not reference external User entity")
                        .doesNotContain("com.hyrrapp.modules.auth.entity.User");
                assertThat(typeName)
                        .as("Entity " + clazz.getSimpleName() + " field " + field.getName() + " must not reference external JobApplication entity")
                        .doesNotContain("com.hyrrapp.modules.application.entity.JobApplication");
                assertThat(typeName)
                        .as("Entity " + clazz.getSimpleName() + " field " + field.getName() + " must not reference external Company entity")
                        .doesNotContain("com.hyrrapp.modules.company.entity.Company");
                assertThat(typeName)
                        .as("Entity " + clazz.getSimpleName() + " field " + field.getName() + " must not reference external CalendarEvent entity")
                        .doesNotContain("com.hyrrapp.modules.calendar.entity.CalendarEvent");
            }
        }
    }

    private Interview createTestInterview(InterviewStatus status) {
        Interview interview = Interview.builder()
                .companyId(COMPANY_A)
                .workspaceId(WORKSPACE_A)
                .applicationId(1001L)
                .jobId(501L)
                .candidateId(CANDIDATE_USER_ID)
                .round(InterviewRound.TECHNICAL_ROUND_1)
                .interviewType(InterviewType.VIDEO)
                .status(status)
                .interviewTitle("Senior Engineer Interview")
                .description("Technical round")
                .scheduledAt(LocalDateTime.now().plusDays(1).withNano(0))
                .durationMinutes(60)
                .timezone("UTC")
                .meetingPlatform("Google Meet")
                .build();

        Interview saved = interviewRepository.save(interview);

        InterviewParticipant leadInterviewer = InterviewParticipant.builder()
                .interview(saved)
                .userId(INTERVIEWER_1_USER_ID)
                .name("Interviewer 1")
                .email("interviewer1@companya.com")
                .role(ParticipantRole.LEAD_INTERVIEWER)
                .status(ParticipantStatus.INVITED)
                .assignedAt(LocalDateTime.now())
                .build();
        participantRepository.save(leadInterviewer);
        saved.getParticipants().add(leadInterviewer);

        InterviewStatusHistory history = InterviewStatusHistory.builder()
                .interview(saved)
                .previousStatus(null)
                .newStatus(status)
                .changedByUserId(101L)
                .reason("Test setup")
                .changedAt(LocalDateTime.now())
                .build();
        statusHistoryRepository.save(history);
        saved.getStatusHistory().add(history);

        return saved;
    }
}
