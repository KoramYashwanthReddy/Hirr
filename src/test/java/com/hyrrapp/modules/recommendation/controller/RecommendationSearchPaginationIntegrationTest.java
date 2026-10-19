package com.hyrrapp.modules.recommendation.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.common.exception.GlobalExceptionHandler;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.follow.service.NetworkDiscoveryService;
import com.hyrrapp.modules.recommendation.criteria.RecommendationSearchFilterValidator;
import com.hyrrapp.modules.recommendation.dto.CandidateRecommendationDto;
import com.hyrrapp.modules.recommendation.dto.JobRecommendationDto;
import com.hyrrapp.modules.recommendation.dto.request.CandidateDiscoveryFilterRequest;
import com.hyrrapp.modules.recommendation.dto.request.JobRecommendationRequest;
import com.hyrrapp.modules.recommendation.enums.RecommendationSortField;
import com.hyrrapp.modules.recommendation.service.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.core.MethodParameter;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableHandlerMethodArgumentResolver;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;

import java.math.BigDecimal;
import java.util.Collections;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Module 30: Recommendation Search, Filtering, Sorting & Pagination Integration Tests")
class RecommendationSearchPaginationIntegrationTest {

    private MockMvc mockMvc;

    @Mock
    private JobRecommendationService jobRecommendationService;
    @Mock
    private NetworkDiscoveryService networkDiscoveryService;
    @Mock
    private SimilarJobRecommendationService similarJobRecommendationService;
    @Mock
    private CompanyRecommendationService companyRecommendationService;
    @Mock
    private PeopleRecommendationService peopleRecommendationService;
    @Mock
    private SkillGapRecommendationService skillGapService;
    @Mock
    private CandidateDiscoveryService candidateDiscoveryService;
    @Mock
    private SimilarCandidateService similarCandidateService;
    @Mock
    private com.hyrrapp.modules.recommendation.service.RecommendationPersistenceService persistenceService;
    @Mock
    private com.hyrrapp.modules.superadmin.repository.JobPostingRepository jobPostingRepository;
    @Mock
    private com.hyrrapp.modules.recommendation.mapper.RecommendationMapper recommendationMapper;

    private UserPrincipal testUser;
    private UserPrincipal testRecruiter;

    @BeforeEach
    void setUp() {
        testUser = UserPrincipal.builder()
                .id(42L)
                .email("user@hyrrapp.com")
                .role(Role.USER)
                .enabled(true)
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_USER")))
                .build();

        testRecruiter = UserPrincipal.builder()
                .id(101L)
                .email("recruiter@techcorp.com")
                .role(Role.RECRUITER)
                .enabled(true)
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_RECRUITER")))
                .build();

        RecommendationSearchFilterValidator validator = new RecommendationSearchFilterValidator();

        RecommendationFeedController feedController = new RecommendationFeedController(
                jobRecommendationService,
                networkDiscoveryService,
                similarJobRecommendationService,
                companyRecommendationService,
                peopleRecommendationService,
                skillGapService,
                validator,
                persistenceService,
                jobPostingRepository,
                recommendationMapper
        );

        CandidateDiscoveryController discoveryController = new CandidateDiscoveryController(
                candidateDiscoveryService,
                similarCandidateService,
                validator
        );

        HandlerMethodArgumentResolver principalResolver = new HandlerMethodArgumentResolver() {
            @Override
            public boolean supportsParameter(MethodParameter parameter) {
                return parameter.hasParameterAnnotation(AuthenticationPrincipal.class)
                        || parameter.getParameterType().isAssignableFrom(UserPrincipal.class);
            }

            @Override
            public Object resolveArgument(MethodParameter parameter,
                                          ModelAndViewContainer mavContainer,
                                          NativeWebRequest webRequest,
                                          WebDataBinderFactory binderFactory) {
                String path = webRequest.getDescription(false);
                if (path.contains("candidates")) {
                    return testRecruiter;
                }
                return testUser;
            }
        };

        mockMvc = MockMvcBuilders.standaloneSetup(feedController, discoveryController)
                .setCustomArgumentResolvers(principalResolver, new PageableHandlerMethodArgumentResolver())
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    @DisplayName("GET /api/v1/recommendations/jobs with search query, filters, sorting and bounded pagination")
    void shouldSearchAndFilterJobsWithBoundedPagination() throws Exception {
        PageResponse<JobRecommendationDto> mockResponse = PageResponse.of(
                new PageImpl<>(Collections.emptyList(), Pageable.ofSize(20), 0));
        when(jobRecommendationService.getRecommendedJobs(any(), any(), any()))
                .thenReturn(mockResponse);

        mockMvc.perform(get("/api/v1/recommendations/jobs")
                        .param("q", "Spring Cloud")
                        .param("location", "Hyderabad")
                        .param("employmentType", "FULL_TIME")
                        .param("minimumSalary", "80000")
                        .param("maximumSalary", "150000")
                        .param("minScore", "75")
                        .param("sort", "SALARY_DESC")
                        .param("page", "1")
                        .param("size", "25"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        ArgumentCaptor<JobRecommendationRequest> reqCaptor = ArgumentCaptor.forClass(JobRecommendationRequest.class);
        ArgumentCaptor<Pageable> pageableCaptor = ArgumentCaptor.forClass(Pageable.class);

        verify(jobRecommendationService).getRecommendedJobs(any(), reqCaptor.capture(), pageableCaptor.capture());

        JobRecommendationRequest req = reqCaptor.getValue();
        assertThat(req.getQuery()).isEqualTo("Spring Cloud");
        assertThat(req.getLocation()).isEqualTo("Hyderabad");
        assertThat(req.getEmploymentType()).isEqualTo("FULL_TIME");
        assertThat(req.getMinSalary()).isEqualByComparingTo(new BigDecimal("80000"));
        assertThat(req.getMaxSalary()).isEqualByComparingTo(new BigDecimal("150000"));
        assertThat(req.getCriteria().getMinMatchScore()).isEqualTo(75);
        assertThat(req.getCriteria().getSort()).isEqualTo(RecommendationSortField.SALARY_DESC);

        Pageable p = pageableCaptor.getValue();
        assertThat(p.getPageNumber()).isEqualTo(1);
        assertThat(p.getPageSize()).isEqualTo(25);
    }

    @Test
    @DisplayName("GET /api/v1/recommendations/jobs should clamp oversized page size to maximum 50")
    void shouldClampOversizedPageSize() throws Exception {
        PageResponse<JobRecommendationDto> mockResponse = PageResponse.of(
                new PageImpl<>(Collections.emptyList(), Pageable.ofSize(50), 0));
        when(jobRecommendationService.getRecommendedJobs(any(), any(), any()))
                .thenReturn(mockResponse);

        mockMvc.perform(get("/api/v1/recommendations/jobs")
                        .param("size", "500")
                        .param("page", "-3"))
                .andExpect(status().isOk());

        ArgumentCaptor<Pageable> pageableCaptor = ArgumentCaptor.forClass(Pageable.class);
        verify(jobRecommendationService).getRecommendedJobs(any(), any(), pageableCaptor.capture());

        Pageable p = pageableCaptor.getValue();
        assertThat(p.getPageNumber()).isEqualTo(0);
        assertThat(p.getPageSize()).isEqualTo(50);
    }

    @Test
    @DisplayName("GET /api/v1/recommendations/jobs should reject minimum salary exceeding maximum salary")
    void shouldRejectInvalidSalaryRange() throws Exception {
        mockMvc.perform(get("/api/v1/recommendations/jobs")
                        .param("minimumSalary", "200000")
                        .param("maximumSalary", "100000"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Minimum salary cannot exceed maximum salary"));
    }

    @Test
    @DisplayName("GET /api/v1/recommendations/jobs should reject invalid match score (> 100)")
    void shouldRejectInvalidMatchScore() throws Exception {
        mockMvc.perform(get("/api/v1/recommendations/jobs")
                        .param("minScore", "125"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Match score threshold must be between 0 and 100"));
    }

    @Test
    @DisplayName("GET /api/v1/recommendations/jobs should reject unsupported sort fields")
    void shouldRejectInvalidSortField() throws Exception {
        mockMvc.perform(get("/api/v1/recommendations/jobs")
                        .param("sort", "malicious_column_injection"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Unsupported sort field: malicious_column_injection"));
    }

    @Test
    @DisplayName("GET /api/v1/recommendations/candidates should validate experience range and bounded pagination")
    void shouldSearchAndValidateCandidates() throws Exception {
        PageResponse<CandidateRecommendationDto> mockResponse = PageResponse.of(
                new PageImpl<>(Collections.emptyList(), Pageable.ofSize(15), 0));
        when(candidateDiscoveryService.discoverCandidates(any(), any(), any()))
                .thenReturn(mockResponse);

        mockMvc.perform(get("/api/v1/recommendations/candidates")
                        .param("query", "Full Stack")
                        .param("minExperience", "3.0")
                        .param("maxExperience", "8.0")
                        .param("minScore", "80")
                        .param("sortBy", "EXPERIENCE")
                        .param("sortDirection", "DESC")
                        .param("page", "0")
                        .param("size", "15"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        ArgumentCaptor<CandidateDiscoveryFilterRequest> reqCaptor = ArgumentCaptor.forClass(CandidateDiscoveryFilterRequest.class);
        verify(candidateDiscoveryService).discoverCandidates(any(), reqCaptor.capture(), any());

        CandidateDiscoveryFilterRequest filter = reqCaptor.getValue();
        assertThat(filter.getQuery()).isEqualTo("Full Stack");
        assertThat(filter.getMinExperience()).isEqualTo(3.0);
        assertThat(filter.getMaxExperience()).isEqualTo(8.0);
        assertThat(filter.getSortBy()).isEqualTo("EXPERIENCE");
    }

    @Test
    @DisplayName("GET /api/v1/recommendations/candidates should reject minimum experience exceeding maximum")
    void shouldRejectInvalidExperienceRange() throws Exception {
        mockMvc.perform(get("/api/v1/recommendations/candidates")
                        .param("minExperience", "10.0")
                        .param("maxExperience", "2.0"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Minimum experience cannot exceed maximum experience"));
    }
}
