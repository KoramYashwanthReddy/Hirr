package com.hyrrapp.modules.recommendation;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.common.exception.GlobalExceptionHandler;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.recommendation.controller.InterviewPrepRecommendationController;
import com.hyrrapp.modules.recommendation.dto.InterviewPrepOverviewDto;
import com.hyrrapp.modules.recommendation.dto.InterviewPrepRecommendationDto;
import com.hyrrapp.modules.recommendation.dto.InterviewPreparationDossierDto;
import com.hyrrapp.modules.recommendation.dto.request.UpdatePrepChecklistRequest;
import com.hyrrapp.modules.recommendation.enums.HiringActionPriority;
import com.hyrrapp.modules.recommendation.enums.InterviewPrepCategory;
import com.hyrrapp.modules.recommendation.service.InterviewPrepRecommendationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.core.MethodParameter;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.web.PageableHandlerMethodArgumentResolver;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;

import java.time.LocalDateTime;
import java.util.List;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Recommendation Engine - Module 20: Interview Preparation Recommendation Controller Tests")
class InterviewPrepRecommendationControllerTest {

    private MockMvc mockMvc;

    @Mock
    private InterviewPrepRecommendationService interviewPrepRecommendationService;

    private UserPrincipal testPrincipal;
    private ObjectMapper objectMapper;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        objectMapper.registerModule(new JavaTimeModule());

        testPrincipal = UserPrincipal.builder()
                .id(200L)
                .email("sarah@company.com")
                .role(Role.INTERVIEWER)
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_INTERVIEWER")))
                .build();

        InterviewPrepRecommendationController controller = new InterviewPrepRecommendationController(interviewPrepRecommendationService);

        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new GlobalExceptionHandler())
                .setCustomArgumentResolvers(
                        new PageableHandlerMethodArgumentResolver(),
                        new HandlerMethodArgumentResolver() {
                            @Override
                            public boolean supportsParameter(MethodParameter parameter) {
                                return parameter.getParameterType().equals(UserPrincipal.class);
                            }

                            @Override
                            public Object resolveArgument(MethodParameter parameter,
                                                          ModelAndViewContainer mavContainer,
                                                          NativeWebRequest webRequest,
                                                          WebDataBinderFactory binderFactory) {
                                return testPrincipal;
                            }
                        }
                )
                .build();
    }

    @Test
    @DisplayName("GET /api/v1/recommendations/interview-prep - Should return HTTP 200 with recommendations")
    void testGetRecommendations_Success() throws Exception {
        InterviewPrepRecommendationDto dto = InterviewPrepRecommendationDto.builder()
                .recommendationId("prep:interview:701")
                .prepCategory(InterviewPrepCategory.UPCOMING_INTERVIEW_PREPARATION)
                .priority(HiringActionPriority.HIGH)
                .title("Prepare for Technical Interview")
                .candidateName("Alex Engineer")
                .scheduledAt(LocalDateTime.now().plusHours(3))
                .actionUrl("/app/interviewer/interview-details/?id=701")
                .build();

        PageResponse<InterviewPrepRecommendationDto> pageResponse = PageResponse.of(
                new PageImpl<>(List.of(dto), PageRequest.of(0, 10), 1)
        );

        when(interviewPrepRecommendationService.getInterviewPrepRecommendations(any(), any()))
                .thenReturn(pageResponse);

        mockMvc.perform(get("/api/v1/recommendations/interview-prep")
                        .param("page", "0")
                        .param("size", "10")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.content[0].recommendationId").value("prep:interview:701"))
                .andExpect(jsonPath("$.data.content[0].candidateName").value("Alex Engineer"))
                .andExpect(jsonPath("$.data.content[0].priority").value("HIGH"));
    }

    @Test
    @DisplayName("GET /api/v1/recommendations/interview-prep/interviews/701 - Should return preparation dossier")
    void testGetPreparationDossier_Success() throws Exception {
        InterviewPreparationDossierDto dossier = InterviewPreparationDossierDto.builder()
                .interviewId(701L)
                .candidateName("Alex Engineer")
                .jobTitle("Senior Java Engineer")
                .roundType("TECHNICAL")
                .scheduledAt(LocalDateTime.now().plusHours(3))
                .meetingLink("https://meet.hirrapp.com/iv-701")
                .candidateSkills(List.of("Java", "Spring Boot", "PostgreSQL"))
                .checklistCompleted(false)
                .build();

        when(interviewPrepRecommendationService.getInterviewPreparationDossier(any(), eq(701L)))
                .thenReturn(dossier);

        mockMvc.perform(get("/api/v1/recommendations/interview-prep/interviews/701")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.interviewId").value(701))
                .andExpect(jsonPath("$.data.candidateName").value("Alex Engineer"))
                .andExpect(jsonPath("$.data.roundType").value("TECHNICAL"))
                .andExpect(jsonPath("$.data.checklistCompleted").value(false));
    }

    @Test
    @DisplayName("GET /api/v1/recommendations/interview-prep/overview - Should return KPI metrics")
    void testGetOverview_Success() throws Exception {
        InterviewPrepOverviewDto overview = InterviewPrepOverviewDto.builder()
                .upcomingInterviews(4)
                .todayInterviews(2)
                .pendingEvaluations(1)
                .overdueEvaluations(0)
                .prepNeeded(2)
                .completedInterviews(18)
                .build();

        when(interviewPrepRecommendationService.getInterviewPrepOverview(any()))
                .thenReturn(overview);

        mockMvc.perform(get("/api/v1/recommendations/interview-prep/overview")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.upcomingInterviews").value(4))
                .andExpect(jsonPath("$.data.pendingEvaluations").value(1))
                .andExpect(jsonPath("$.data.completedInterviews").value(18));
    }

    @Test
    @DisplayName("PATCH /api/v1/recommendations/interview-prep/interviews/701/checklist - Should update checklist")
    void testUpdateChecklist_Success() throws Exception {
        UpdatePrepChecklistRequest request = UpdatePrepChecklistRequest.builder()
                .reviewedCandidateProfile(true)
                .reviewedJobRequirements(true)
                .reviewedQuestions(true)
                .reviewedRubric(true)
                .notes("All competencies reviewed")
                .markCompleted(true)
                .build();

        InterviewPreparationDossierDto updated = InterviewPreparationDossierDto.builder()
                .interviewId(701L)
                .candidateName("Alex Engineer")
                .checklistCompleted(true)
                .reviewedCandidateProfile(true)
                .reviewedJobRequirements(true)
                .reviewedQuestions(true)
                .reviewedRubric(true)
                .build();

        when(interviewPrepRecommendationService.updatePrepChecklist(any(), eq(701L), any()))
                .thenReturn(updated);

        mockMvc.perform(patch("/api/v1/recommendations/interview-prep/interviews/701/checklist")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.checklistCompleted").value(true))
                .andExpect(jsonPath("$.data.reviewedCandidateProfile").value(true));
    }

    @Test
    @DisplayName("POST /api/v1/recommendations/interview-prep/{id}/dismiss - Should dismiss recommendation")
    void testDismissRecommendation_Success() throws Exception {
        mockMvc.perform(post("/api/v1/recommendations/interview-prep/prep:interview:701/dismiss")
                        .param("reason", "Preparation not needed")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        verify(interviewPrepRecommendationService).dismissRecommendation(any(), eq("prep:interview:701"), eq("Preparation not needed"));
    }

    @Test
    @DisplayName("GET /api/v1/recommendations/interview-prep/hiring-manager - Should return decision recommendations")
    void testGetHiringManagerDecisions_Success() throws Exception {
        InterviewPrepRecommendationDto dto = InterviewPrepRecommendationDto.builder()
                .recommendationId("hm:decision:app:501")
                .prepCategory(InterviewPrepCategory.HIRING_DECISION_REVIEW)
                .priority(HiringActionPriority.HIGH)
                .title("Hiring Decision Needed: Alex Engineer")
                .actionUrl("/app/hiring-manager/decisions/?applicationId=501")
                .build();

        PageResponse<InterviewPrepRecommendationDto> page = PageResponse.of(
                new PageImpl<>(List.of(dto), PageRequest.of(0, 10), 1)
        );

        when(interviewPrepRecommendationService.getHiringManagerDecisions(any(), eq(0), eq(10)))
                .thenReturn(page);

        mockMvc.perform(get("/api/v1/recommendations/interview-prep/hiring-manager")
                        .param("page", "0")
                        .param("size", "10")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.content[0].recommendationId").value("hm:decision:app:501"))
                .andExpect(jsonPath("$.data.content[0].title").value("Hiring Decision Needed: Alex Engineer"));
    }
}
