package com.hyrrapp.modules.interviewer;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.hyrrapp.common.exception.GlobalExceptionHandler;
import com.hyrrapp.config.redis.CacheInvalidationService;
import com.hyrrapp.modules.application.entity.JobApplication;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.interview.dto.InterviewEvaluationRequest;
import com.hyrrapp.modules.interview.entity.EvaluationRecommendation;
import com.hyrrapp.modules.interview.entity.Interview;
import com.hyrrapp.modules.interview.entity.InterviewEvaluation;
import com.hyrrapp.modules.interview.entity.InterviewRound;
import com.hyrrapp.modules.interview.entity.InterviewStatus;
import com.hyrrapp.modules.interview.entity.InterviewType;
import com.hyrrapp.modules.interview.repository.InterviewEvaluationRepository;
import com.hyrrapp.modules.interview.repository.InterviewRepository;
import com.hyrrapp.modules.interviewer.controller.InterviewerController;
import com.hyrrapp.modules.recommendation.dto.InterviewPreparationDossierDto;
import com.hyrrapp.modules.recommendation.dto.request.UpdatePrepChecklistRequest;
import com.hyrrapp.modules.recommendation.service.InterviewPrepRecommendationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.core.MethodParameter;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.web.PageableHandlerMethodArgumentResolver;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Module 34: Interviewer Recommendations & Preparation Workspace Controller Tests")
class InterviewerControllerTest {

    private MockMvc mockMvc;

    @Mock
    private InterviewRepository interviewRepository;

    @Mock
    private InterviewEvaluationRepository interviewEvaluationRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private CacheInvalidationService cacheInvalidationService;

    @Mock
    private InterviewPrepRecommendationService prepRecommendationService;

    private UserPrincipal testPrincipal;
    private User testUser;
    private ObjectMapper objectMapper;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        objectMapper.registerModule(new JavaTimeModule());

        testPrincipal = UserPrincipal.builder()
                .id(100L)
                .email("interviewer@hirrapp.com")
                .role(Role.INTERVIEWER)
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_INTERVIEWER")))
                .build();

        testUser = User.builder()
                .id(100L)
                .email("interviewer@hirrapp.com")
                .name("Interviewer Dev")
                .role(Role.INTERVIEWER)
                .build();

        HandlerMethodArgumentResolver principalResolver = new HandlerMethodArgumentResolver() {
            @Override
            public boolean supportsParameter(MethodParameter parameter) {
                return parameter.getParameterType().isAssignableFrom(UserPrincipal.class);
            }

            @Override
            public Object resolveArgument(MethodParameter parameter,
                                          ModelAndViewContainer mavContainer,
                                          NativeWebRequest webRequest,
                                          WebDataBinderFactory binderFactory) {
                return testPrincipal;
            }
        };

        InterviewerController controller = new InterviewerController(
                interviewRepository,
                interviewEvaluationRepository,
                userRepository,
                cacheInvalidationService,
                prepRecommendationService
        );

        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setCustomArgumentResolvers(principalResolver, new PageableHandlerMethodArgumentResolver())
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    @DisplayName("GET /api/interviewer/dashboard returns calculated KPIs and immediate schedules")
    void testGetDashboardOverview() throws Exception {
        when(userRepository.findById(100L)).thenReturn(Optional.of(testUser));
        when(interviewRepository.findAll()).thenReturn(Collections.emptyList());

        mockMvc.perform(get("/api/interviewer/dashboard")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.kpis.todayInterviews").value(0))
                .andExpect(jsonPath("$.data.kpis.pendingEvaluations").value(0));
    }

    @Test
    @DisplayName("GET /api/interviewer/interviews returns paginated assigned slate with search and filter")
    void testGetMyInterviews() throws Exception {
        when(userRepository.findById(100L)).thenReturn(Optional.of(testUser));

        JobApplication app = JobApplication.builder()
                .id(50L)
                .user(User.builder().id(20L).name("Candidate Alpha").email("cand@hirrapp.com").build())
                .jobTitle("Senior Software Engineer")
                .build();

        Interview iv = Interview.builder()
                .id(201L)
                .application(app)
                .interviewer(testUser)
                .round(InterviewRound.TECHNICAL)
                .interviewType(InterviewType.VIDEO)
                .status(InterviewStatus.SCHEDULED)
                .scheduledAt(LocalDateTime.now().plusDays(1))
                .durationMinutes(45)
                .build();

        when(interviewRepository.findAll(any(Specification.class), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(iv)));

        mockMvc.perform(get("/api/interviewer/interviews")
                        .param("page", "0")
                        .param("size", "10")
                        .param("filter", "upcoming")
                        .param("search", "Candidate")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.content[0].id").value(201))
                .andExpect(jsonPath("$.data.content[0].candidateName").value("Candidate Alpha"))
                .andExpect(jsonPath("$.data.content[0].jobTitle").value("Senior Software Engineer"));
    }

    @Test
    @DisplayName("GET /api/interviewer/interviews/{id}/prep-dossier delegates to InterviewPrepRecommendationService")
    void testGetPreparationDossier() throws Exception {
        InterviewPreparationDossierDto dossier = InterviewPreparationDossierDto.builder()
                .interviewId(201L)
                .candidateName("Candidate Alpha")
                .jobTitle("Senior Software Engineer")
                .candidateSkills(List.of("Java 21", "Spring Boot", "PostgreSQL"))
                .yearsOfExperience(4.5)
                .reviewedCandidateProfile(true)
                .reviewedJobRequirements(true)
                .build();

        when(prepRecommendationService.getInterviewPreparationDossier(any(UserPrincipal.class), eq(201L))).thenReturn(dossier);

        mockMvc.perform(get("/api/interviewer/interviews/201/prep-dossier")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.interviewId").value(201))
                .andExpect(jsonPath("$.data.candidateName").value("Candidate Alpha"))
                .andExpect(jsonPath("$.data.candidateSkills[0]").value("Java 21"));
    }

    @Test
    @DisplayName("PATCH /api/interviewer/interviews/{id}/checklist updates preparation checklist state")
    void testUpdatePrepChecklist() throws Exception {
        InterviewPreparationDossierDto updatedDossier = InterviewPreparationDossierDto.builder()
                .interviewId(201L)
                .reviewedCandidateProfile(true)
                .reviewedJobRequirements(true)
                .reviewedQuestions(true)
                .reviewedRubric(true)
                .checklistNotes("Discuss memory leak mitigation patterns")
                .build();

        when(prepRecommendationService.updatePrepChecklist(any(UserPrincipal.class), eq(201L), any(UpdatePrepChecklistRequest.class)))
                .thenReturn(updatedDossier);

        UpdatePrepChecklistRequest req = UpdatePrepChecklistRequest.builder()
                .reviewedCandidateProfile(true)
                .reviewedJobRequirements(true)
                .reviewedQuestions(true)
                .reviewedRubric(true)
                .notes("Discuss memory leak mitigation patterns")
                .build();

        mockMvc.perform(patch("/api/interviewer/interviews/201/checklist")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.reviewedQuestions").value(true))
                .andExpect(jsonPath("$.data.checklistNotes").value("Discuss memory leak mitigation patterns"));
    }

    @Test
    @DisplayName("POST /api/interviewer/interviews/{id}/evaluation submits evaluation scorecard")
    void testSubmitEvaluation() throws Exception {
        when(userRepository.findById(100L)).thenReturn(Optional.of(testUser));

        JobApplication app = JobApplication.builder()
                .id(50L)
                .user(User.builder().id(20L).name("Candidate Alpha").email("cand@hirrapp.com").build())
                .jobTitle("Senior Software Engineer")
                .build();

        Interview iv = Interview.builder()
                .id(201L)
                .application(app)
                .interviewer(testUser)
                .status(InterviewStatus.SCHEDULED)
                .build();

        when(interviewRepository.findById(201L)).thenReturn(Optional.of(iv));
        when(interviewEvaluationRepository.existsByInterviewIdAndInterviewerId(201L, 100L)).thenReturn(false);

        InterviewEvaluation savedEval = InterviewEvaluation.builder()
                .id(701L)
                .interview(iv)
                .interviewer(testUser)
                .technicalScore(4)
                .communicationScore(5)
                .problemSolvingScore(4)
                .systemDesignScore(4)
                .recommendation(EvaluationRecommendation.STRONG_HIRE)
                .feedback("Excellent technical depth and systematic architecture approach.")
                .overallScore(BigDecimal.valueOf(4.25))
                .build();

        when(interviewEvaluationRepository.save(any(InterviewEvaluation.class))).thenReturn(savedEval);

        InterviewEvaluationRequest req = InterviewEvaluationRequest.builder()
                .technicalScore(4)
                .communicationScore(5)
                .problemSolvingScore(4)
                .systemDesignScore(4)
                .recommendation(EvaluationRecommendation.STRONG_HIRE)
                .feedback("Excellent technical depth and systematic architecture approach.")
                .build();

        mockMvc.perform(post("/api/interviewer/interviews/201/evaluation")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.id").value(701))
                .andExpect(jsonPath("$.data.overallScore").value(4.25))
                .andExpect(jsonPath("$.data.recommendation").value("STRONG_HIRE"));
    }

    @Test
    @DisplayName("POST /api/interviewer/evaluations/{id}/submit legacy endpoint routes to evaluation submission")
    void testSubmitEvaluationLegacy() throws Exception {
        when(userRepository.findById(100L)).thenReturn(Optional.of(testUser));

        JobApplication app = JobApplication.builder()
                .id(50L)
                .user(User.builder().id(20L).name("Candidate Alpha").email("cand@hirrapp.com").build())
                .jobTitle("Senior Software Engineer")
                .build();

        Interview iv = Interview.builder()
                .id(201L)
                .application(app)
                .interviewer(testUser)
                .status(InterviewStatus.SCHEDULED)
                .build();

        when(interviewRepository.findById(201L)).thenReturn(Optional.of(iv));
        when(interviewEvaluationRepository.existsByInterviewIdAndInterviewerId(201L, 100L)).thenReturn(false);

        InterviewEvaluation savedEval = InterviewEvaluation.builder()
                .id(702L)
                .interview(iv)
                .interviewer(testUser)
                .technicalScore(5)
                .communicationScore(4)
                .problemSolvingScore(5)
                .systemDesignScore(5)
                .recommendation(EvaluationRecommendation.STRONG_HIRE)
                .feedback("Exceptional candidate.")
                .overallScore(BigDecimal.valueOf(4.75))
                .build();

        when(interviewEvaluationRepository.save(any(InterviewEvaluation.class))).thenReturn(savedEval);

        InterviewEvaluationRequest req = InterviewEvaluationRequest.builder()
                .technicalScore(5)
                .communicationScore(4)
                .problemSolvingScore(5)
                .systemDesignScore(5)
                .recommendation(EvaluationRecommendation.STRONG_HIRE)
                .feedback("Exceptional candidate.")
                .build();

        mockMvc.perform(post("/api/interviewer/evaluations/201/submit")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.id").value(702));
    }
}
