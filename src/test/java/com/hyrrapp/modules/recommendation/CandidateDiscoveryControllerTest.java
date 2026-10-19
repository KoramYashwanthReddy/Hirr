package com.hyrrapp.modules.recommendation;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.common.exception.GlobalExceptionHandler;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.recommendation.controller.CandidateDiscoveryController;
import com.hyrrapp.modules.recommendation.dto.CandidateRecommendationDto;
import com.hyrrapp.modules.recommendation.dto.request.CandidateDismissalRequest;
import com.hyrrapp.modules.recommendation.dto.response.CandidateDiscoveryContextDto;
import com.hyrrapp.modules.recommendation.service.CandidateDiscoveryService;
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
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;

import java.util.List;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Recommendation Engine - Module 17: Candidate Discovery Controller Tests")
class CandidateDiscoveryControllerTest {

    private MockMvc mockMvc;

    @Mock
    private CandidateDiscoveryService discoveryService;

    @Mock
    private com.hyrrapp.modules.recommendation.service.SimilarCandidateService similarCandidateService;

    private UserPrincipal recruiterPrincipal;
    private ObjectMapper objectMapper = new ObjectMapper();

    @BeforeEach
    void setUp() {
        recruiterPrincipal = UserPrincipal.builder()
                .id(100L)
                .email("recruiter@acme.com")
                .role(Role.RECRUITER)
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_RECRUITER")))
                .build();

        HandlerMethodArgumentResolver authPrincipalResolver = new HandlerMethodArgumentResolver() {
            @Override
            public boolean supportsParameter(MethodParameter parameter) {
                return parameter.getParameterType().isAssignableFrom(UserPrincipal.class);
            }

            @Override
            public Object resolveArgument(MethodParameter parameter,
                                          ModelAndViewContainer mavContainer,
                                          NativeWebRequest webRequest,
                                          WebDataBinderFactory binderFactory) {
                return recruiterPrincipal;
            }
        };

        CandidateDiscoveryController controller = new CandidateDiscoveryController(discoveryService, similarCandidateService, new com.hyrrapp.modules.recommendation.criteria.RecommendationSearchFilterValidator());

        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setCustomArgumentResolvers(authPrincipalResolver, new PageableHandlerMethodArgumentResolver())
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    @DisplayName("GET /api/v1/recommendations/candidates - Discovers and returns candidate recommendations")
    void discoverCandidates_Success() throws Exception {
        CandidateRecommendationDto c1 = CandidateRecommendationDto.builder()
                .id("201")
                .candidateId(201L)
                .fullName("Priya Sharma")
                .headline("Senior Backend Engineer")
                .location("Hyderabad")
                .compatibilityScore(88.5)
                .compatibilityLevel("EXCELLENT_MATCH")
                .verifiedSkills(List.of("Java", "Spring Boot", "Kafka"))
                .matchedSkills(List.of("Java", "Spring Boot"))
                .yearsOfExperience(5.0)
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

        when(discoveryService.discoverCandidates(any(UserPrincipal.class), any(), any(Pageable.class)))
                .thenReturn(page);

        mockMvc.perform(get("/api/v1/recommendations/candidates?jobId=1&location=Hyderabad&minScore=80.0&page=0&size=10")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.content.length()").value(1))
                .andExpect(jsonPath("$.data.content[0].candidateId").value(201))
                .andExpect(jsonPath("$.data.content[0].fullName").value("Priya Sharma"))
                .andExpect(jsonPath("$.data.content[0].compatibilityScore").value(88.5))
                .andExpect(jsonPath("$.data.content[0].compatibilityLevel").value("EXCELLENT_MATCH"));
    }

    @Test
    @DisplayName("GET /api/v1/recommendations/candidates/context - Returns recruiter discovery context")
    void getDiscoveryContext_Success() throws Exception {
        CandidateDiscoveryContextDto context = CandidateDiscoveryContextDto.builder()
                .companyId(10L)
                .companyName("Acme Corp")
                .companyDomain("acme.com")
                .userRole("RECRUITER")
                .activeJobCount(1L)
                .activeJobs(List.of(
                        CandidateDiscoveryContextDto.RequisitionSummaryDto.builder()
                                .id(1L)
                                .title("Staff Software Engineer")
                                .location("Remote")
                                .status("ACTIVE")
                                .build()
                ))
                .build();

        when(discoveryService.getDiscoveryContext(any(UserPrincipal.class)))
                .thenReturn(context);

        mockMvc.perform(get("/api/v1/recommendations/candidates/context")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.companyId").value(10))
                .andExpect(jsonPath("$.data.companyName").value("Acme Corp"))
                .andExpect(jsonPath("$.data.activeJobs.length()").value(1))
                .andExpect(jsonPath("$.data.activeJobs[0].title").value("Staff Software Engineer"));
    }

    @Test
    @DisplayName("GET /api/v1/recommendations/candidates/{candidateId} - Returns candidate detail evaluation")
    void getCandidateDetail_Success() throws Exception {
        CandidateRecommendationDto detail = CandidateRecommendationDto.builder()
                .id("201")
                .candidateId(201L)
                .fullName("Priya Sharma")
                .headline("Senior Backend Engineer")
                .compatibilityScore(92.0)
                .compatibilityLevel("EXCELLENT_MATCH")
                .matchExplanation("Excellent skills and experience alignment for Senior Java Developer.")
                .build();

        when(discoveryService.getCandidateDetail(any(UserPrincipal.class), eq(201L), eq(1L)))
                .thenReturn(detail);

        mockMvc.perform(get("/api/v1/recommendations/candidates/201?jobId=1")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.candidateId").value(201))
                .andExpect(jsonPath("$.data.compatibilityScore").value(92.0))
                .andExpect(jsonPath("$.data.matchExplanation").isNotEmpty());
    }

    @Test
    @DisplayName("POST /api/v1/recommendations/candidates/{candidateId}/dismiss - Dismisses candidate")
    void dismissCandidate_Success() throws Exception {
        CandidateDismissalRequest request = CandidateDismissalRequest.builder()
                .reason("NOT_A_FIT")
                .notes("Does not meet senior requirements")
                .jobId(1L)
                .build();

        doNothing().when(discoveryService).dismissCandidate(any(UserPrincipal.class), eq(201L), any());

        mockMvc.perform(post("/api/v1/recommendations/candidates/201/dismiss")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        verify(discoveryService).dismissCandidate(any(UserPrincipal.class), eq(201L), any());
    }

    @Test
    @DisplayName("DELETE /api/v1/recommendations/candidates/{candidateId}/dismiss - Reverts candidate dismissal")
    void undoDismissCandidate_Success() throws Exception {
        doNothing().when(discoveryService).undoDismissCandidate(any(UserPrincipal.class), eq(201L));

        mockMvc.perform(delete("/api/v1/recommendations/candidates/201/dismiss")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        verify(discoveryService).undoDismissCandidate(any(UserPrincipal.class), eq(201L));
    }

    @Test
    @DisplayName("GET /api/v1/recommendations/candidates/{candidateId}/similar - Retrieves similar candidates")
    void getSimilarCandidates_Success() throws Exception {
        com.hyrrapp.modules.recommendation.dto.SimilarCandidateDto sim = com.hyrrapp.modules.recommendation.dto.SimilarCandidateDto.builder()
                .id("202")
                .candidateId(202L)
                .fullName("Ananya Patel")
                .headline("Staff Backend Engineer")
                .similarityScore(88.5)
                .similarityLevel("HIGH_SIMILARITY")
                .scoreType("SIMILARITY")
                .sharedSkills(List.of("Java", "Spring Boot", "Microservices"))
                .sharedSkillsCount(3)
                .build();

        PageResponse<com.hyrrapp.modules.recommendation.dto.SimilarCandidateDto> pageResponse = PageResponse.<com.hyrrapp.modules.recommendation.dto.SimilarCandidateDto>builder()
                .content(List.of(sim))
                .page(0)
                .size(10)
                .totalElements(1)
                .totalPages(1)
                .first(true)
                .last(true)
                .build();

        when(similarCandidateService.getSimilarCandidates(any(UserPrincipal.class), eq(201L), any(Pageable.class)))
                .thenReturn(pageResponse);

        mockMvc.perform(get("/api/v1/recommendations/candidates/201/similar")
                        .param("page", "0")
                        .param("size", "10")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.content[0].candidateId").value(202))
                .andExpect(jsonPath("$.data.content[0].similarityScore").value(88.5))
                .andExpect(jsonPath("$.data.content[0].scoreType").value("SIMILARITY"));

        verify(similarCandidateService).getSimilarCandidates(any(UserPrincipal.class), eq(201L), any(Pageable.class));
    }

    @Test
    @DisplayName("GET /api/v1/recommendations/candidates/compare - Compares two candidates")
    void compareCandidates_Success() throws Exception {
        com.hyrrapp.modules.recommendation.dto.SimilarCandidateDto comparison = com.hyrrapp.modules.recommendation.dto.SimilarCandidateDto.builder()
                .id("202")
                .candidateId(202L)
                .referenceCandidateId(201L)
                .similarityScore(85.0)
                .similarityLevel("HIGH_SIMILARITY")
                .scoreType("SIMILARITY")
                .build();

        when(similarCandidateService.compareCandidates(any(UserPrincipal.class), eq(201L), eq(202L)))
                .thenReturn(comparison);

        mockMvc.perform(get("/api/v1/recommendations/candidates/compare")
                        .param("referenceCandidateId", "201")
                        .param("targetCandidateId", "202")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.candidateId").value(202))
                .andExpect(jsonPath("$.data.referenceCandidateId").value(201))
                .andExpect(jsonPath("$.data.scoreType").value("SIMILARITY"));

        verify(similarCandidateService).compareCandidates(any(UserPrincipal.class), eq(201L), eq(202L));
    }

    @Test
    @DisplayName("POST /api/v1/recommendations/candidates/{id}/save - Saves candidate to recruiter shortlist")
    void saveCandidate_Success() throws Exception {
        doNothing().when(discoveryService).saveCandidate(any(UserPrincipal.class), eq(201L), eq(101L));

        mockMvc.perform(post("/api/v1/recommendations/candidates/201/save")
                        .param("jobId", "101")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.message").value("Candidate saved to your shortlist"));

        verify(discoveryService).saveCandidate(any(UserPrincipal.class), eq(201L), eq(101L));
    }

    @Test
    @DisplayName("DELETE /api/v1/recommendations/candidates/{id}/save - Removes candidate from saved collection")
    void unsaveCandidate_Success() throws Exception {
        doNothing().when(discoveryService).unsaveCandidate(any(UserPrincipal.class), eq(201L));

        mockMvc.perform(delete("/api/v1/recommendations/candidates/201/save")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.message").value("Candidate removed from saved collection"));

        verify(discoveryService).unsaveCandidate(any(UserPrincipal.class), eq(201L));
    }

    @Test
    @DisplayName("GET /api/v1/recommendations/candidates/saved - Retrieves saved/shortlisted candidates")
    void getSavedCandidates_Success() throws Exception {
        CandidateRecommendationDto savedDto = CandidateRecommendationDto.builder()
                .id("201")
                .candidateId(201L)
                .fullName("Priya Sharma")
                .headline("Senior Backend Engineer")
                .isSaved(true)
                .compatibilityScore(92.0)
                .build();

        PageResponse<CandidateRecommendationDto> pageResponse = PageResponse.<CandidateRecommendationDto>builder()
                .content(List.of(savedDto))
                .page(0)
                .size(10)
                .totalElements(1)
                .totalPages(1)
                .first(true)
                .last(true)
                .build();

        when(discoveryService.getSavedCandidates(any(UserPrincipal.class), any(Pageable.class)))
                .thenReturn(pageResponse);

        mockMvc.perform(get("/api/v1/recommendations/candidates/saved")
                        .param("page", "0")
                        .param("size", "10")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.content[0].candidateId").value(201))
                .andExpect(jsonPath("$.data.content[0].isSaved").value(true));

        verify(discoveryService).getSavedCandidates(any(UserPrincipal.class), any(Pageable.class));
    }
}

