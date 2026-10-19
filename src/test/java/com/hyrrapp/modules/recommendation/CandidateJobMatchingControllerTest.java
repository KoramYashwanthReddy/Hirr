package com.hyrrapp.modules.recommendation;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.common.exception.GlobalExceptionHandler;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.recommendation.controller.CandidateJobMatchingController;
import com.hyrrapp.modules.recommendation.dto.CandidateRecommendationDto;
import com.hyrrapp.modules.recommendation.dto.response.JobCompatibilityResponseDto;
import com.hyrrapp.modules.recommendation.service.CandidateJobMatchingService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.core.MethodParameter;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableHandlerMethodArgumentResolver;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;

import java.util.List;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
@DisplayName("Recommendation Engine - Module 16: Candidate-to-Job Matching Controller Tests")
class CandidateJobMatchingControllerTest {

    private MockMvc mockMvc;

    @Mock
    private CandidateJobMatchingService candidateJobMatchingService;

    private UserPrincipal candidatePrincipal;
    private UserPrincipal recruiterPrincipal;
    private UserPrincipal currentPrincipal;

    @BeforeEach
    void setUp() {
        candidatePrincipal = UserPrincipal.builder()
                .id(100L)
                .email("candidate@hirrapp.com")
                .role(Role.USER)
                .enabled(true)
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_USER")))
                .build();

        recruiterPrincipal = UserPrincipal.builder()
                .id(200L)
                .email("recruiter@hirrapp.com")
                .role(Role.RECRUITER)
                .enabled(true)
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_RECRUITER")))
                .build();

        currentPrincipal = candidatePrincipal;

        HandlerMethodArgumentResolver authPrincipalResolver = new HandlerMethodArgumentResolver() {
            @Override
            public boolean supportsParameter(MethodParameter parameter) {
                return parameter.hasParameterAnnotation(AuthenticationPrincipal.class)
                        && parameter.getParameterType().isAssignableFrom(UserPrincipal.class);
            }

            @Override
            public Object resolveArgument(MethodParameter parameter,
                                          ModelAndViewContainer mavContainer,
                                          NativeWebRequest webRequest,
                                          WebDataBinderFactory binderFactory) {
                return currentPrincipal;
            }
        };

        CandidateJobMatchingController controller = new CandidateJobMatchingController(candidateJobMatchingService);

        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setCustomArgumentResolvers(authPrincipalResolver, new PageableHandlerMethodArgumentResolver())
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    @DisplayName("GET /api/v1/recommendations/match/jobs/{jobId} - Evaluates candidate compatibility with job")
    void getJobCompatibility_Success() throws Exception {
        currentPrincipal = candidatePrincipal;

        JobCompatibilityResponseDto responseDto = JobCompatibilityResponseDto.builder()
                .jobId(1L)
                .jobTitle("Senior Java Backend Engineer")
                .companyName("Acme Corp")
                .compatibilityScore(86.5)
                .compatibilityLevel("HIGH")
                .requiredSkillsCoverage(90.0)
                .matchedRequiredSkills(List.of("Java", "Spring Boot", "PostgreSQL"))
                .missingRequiredSkills(List.of("Kubernetes"))
                .keyStrengths(List.of("Strong Java alignment", "Verified tenure"))
                .overallExplanation("Your listed Java and Spring Boot skills align with the core requirements.")
                .build();

        when(candidateJobMatchingService.evaluateJobCompatibility(any(UserPrincipal.class), eq(1L)))
                .thenReturn(responseDto);

        mockMvc.perform(get("/api/v1/recommendations/match/jobs/1")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.jobId").value(1))
                .andExpect(jsonPath("$.data.compatibilityScore").value(86.5))
                .andExpect(jsonPath("$.data.compatibilityLevel").value("HIGH"))
                .andExpect(jsonPath("$.data.matchedRequiredSkills[0]").value("Java"))
                .andExpect(jsonPath("$.data.missingRequiredSkills[0]").value("Kubernetes"));
    }

    @Test
    @DisplayName("GET /api/v1/recommendations/match/jobs - Returns ranked compatible jobs for candidate")
    void getCandidateJobMatches_Success() throws Exception {
        currentPrincipal = candidatePrincipal;

        JobCompatibilityResponseDto match1 = JobCompatibilityResponseDto.builder()
                .jobId(1L)
                .jobTitle("Senior Java Engineer")
                .compatibilityScore(88.0)
                .compatibilityLevel("HIGH")
                .build();

        JobCompatibilityResponseDto match2 = JobCompatibilityResponseDto.builder()
                .jobId(2L)
                .jobTitle("Fullstack Engineer")
                .compatibilityScore(72.0)
                .compatibilityLevel("MEDIUM")
                .build();

        PageResponse<JobCompatibilityResponseDto> page = PageResponse.<JobCompatibilityResponseDto>builder()
                .content(List.of(match1, match2))
                .page(0)
                .size(10)
                .totalElements(2)
                .totalPages(1)
                .first(true)
                .last(true)
                .build();

        when(candidateJobMatchingService.getCompatibleJobsForCandidate(any(UserPrincipal.class), any(Pageable.class)))
                .thenReturn(page);

        mockMvc.perform(get("/api/v1/recommendations/match/jobs?page=0&size=10")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.content.length()").value(2))
                .andExpect(jsonPath("$.data.content[0].jobId").value(1))
                .andExpect(jsonPath("$.data.content[0].compatibilityScore").value(88.0))
                .andExpect(jsonPath("$.data.content[1].jobId").value(2))
                .andExpect(jsonPath("$.data.totalElements").value(2));
    }

    @Test
    @DisplayName("GET /api/v1/recommendations/match/jobs/{jobId}/candidates - Recruiter candidate discovery")
    void getJobCandidatesMatch_Success() throws Exception {
        currentPrincipal = recruiterPrincipal;

        CandidateRecommendationDto c1 = CandidateRecommendationDto.builder()
                .id("301")
                .candidateId(301L)
                .fullName("Arun Kumar")
                .headline("Lead Java Engineer")
                .compatibilityScore(91.5)
                .compatibilityLevel("HIGH")
                .matchedSkillsCount(5)
                .missingSkillsCount(0)
                .matchExplanation("91.5% compatible with zero critical skill gaps")
                .build();

        PageResponse<CandidateRecommendationDto> page = PageResponse.<CandidateRecommendationDto>builder()
                .content(List.of(c1))
                .page(0)
                .size(10)
                .totalElements(1)
                .totalPages(1)
                .first(true)
                .last(true)
                .build();

        when(candidateJobMatchingService.getCompatibleCandidatesForJob(any(UserPrincipal.class), eq(1L), any(Pageable.class)))
                .thenReturn(page);

        mockMvc.perform(get("/api/v1/recommendations/match/jobs/1/candidates?page=0&size=10")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.content.length()").value(1))
                .andExpect(jsonPath("$.data.content[0].candidateId").value(301))
                .andExpect(jsonPath("$.data.content[0].compatibilityScore").value(91.5))
                .andExpect(jsonPath("$.data.content[0].compatibilityLevel").value("HIGH"));
    }
    @Test
    @DisplayName("GET /api/v1/recommendations/match/jobs/{jobId}/candidates/{candidateId} - Recruiter candidate breakdown")
    void getCandidateJobMatchDetail_Success() throws Exception {
        currentPrincipal = recruiterPrincipal;

        CandidateRecommendationDto candidateDto = CandidateRecommendationDto.builder()
                .id("305")
                .candidateId(305L)
                .fullName("Rohit Verma")
                .compatibilityScore(82.0)
                .compatibilityLevel("HIGH")
                .matchExplanation("Verified experience and required skill alignment.")
                .build();

        when(candidateJobMatchingService.evaluateCandidateForJob(any(UserPrincipal.class), eq(1L), eq(305L)))
                .thenReturn(candidateDto);

        mockMvc.perform(get("/api/v1/recommendations/match/jobs/1/candidates/305")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.candidateId").value(305))
                .andExpect(jsonPath("$.data.compatibilityScore").value(82.0));
    }
}
